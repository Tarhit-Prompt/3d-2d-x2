package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.provider.OpenableColumns
import kotlin.math.max

data class LoadedImageAsset(
    val displayName: String,
    val bitmap: Bitmap,
    val aspectRatio: Float
)

object ImageAssetLoader {
    private const val MAX_GPU_TEXTURE_DIM = 1024

    fun loadHighResImage(context: Context, uri: Uri): LoadedImageAsset? {
        return try {
            val resolver = context.contentResolver
            val name = queryDisplayName(context, uri) ?: "Image"

            // Read bounds first without allocating pixels
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }

            val rawW = boundsOpts.outWidth
            val rawH = boundsOpts.outHeight
            if (rawW <= 0 || rawH <= 0) return null

            // Preserve crisp resolution up to smooth mobile-friendly 1024px GPU texture cap (4x less VRAM)
            var sampleSize = 1
            while (rawW / sampleSize > MAX_GPU_TEXTURE_DIM || rawH / sampleSize > MAX_GPU_TEXTURE_DIM) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
                inScaled = false
                inPremultiplied = true
            }

            val decoded = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return null

            val exifRotation = resolver.openInputStream(uri)?.use { stream ->
                runCatching {
                    val exif = ExifInterface(stream)
                    when (exif.getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )) {
                        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                        else -> 0f
                    }
                }.getOrDefault(0f)
            } ?: 0f

            val finalBitmap = if (exifRotation != 0f) {
                val m = Matrix().apply { postRotate(exifRotation) }
                val rotated = Bitmap.createBitmap(
                    decoded, 0, 0, decoded.width, decoded.height, m, true
                )
                if (rotated !== decoded) decoded.recycle()
                rotated
            } else {
                decoded
            }

            if (finalBitmap.hasAlpha() && !finalBitmap.isPremultiplied) {
                runCatching { finalBitmap.setPremultiplied(true) }
            }
            val aspect = finalBitmap.width.toFloat() / max(1, finalBitmap.height).toFloat()
            LoadedImageAsset(name, finalBitmap, aspect)
        } catch (_: Throwable) {
            null
        }
    }

    fun queryDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        }.getOrNull()
    }
}
