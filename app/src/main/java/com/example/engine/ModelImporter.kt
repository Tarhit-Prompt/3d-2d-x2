package com.example.engine

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.example.model.Vec3
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class ImportedModelResult(
    val name: String,
    val meshData: MeshData,
    val textureKey: String?
)

object ModelImporter {
    private const val MAX_GLB_TEXTURE_DIM = 2048

    fun loadCameraRigFromAssets(context: Context, assetName: String = "camera_3d_model/video_camera.glb"): Boolean {
        return try {
            val bytes = context.assets.open(assetName).use { it.readBytes() }
            val parts = parseGlbPartsWithColors(bytes)
            if (parts.isEmpty()) return false

            // Compute unified bounding box across all sub-parts so materials stay perfectly aligned
            var minX = Float.POSITIVE_INFINITY
            var minY = Float.POSITIVE_INFINITY
            var minZ = Float.POSITIVE_INFINITY
            var maxX = Float.NEGATIVE_INFINITY
            var maxY = Float.NEGATIVE_INFINITY
            var maxZ = Float.NEGATIVE_INFINITY
            for ((mesh, _) in parts) {
                val p = mesh.positions
                var i = 0
                while (i < p.size) {
                    minX = min(minX, p[i]); maxX = max(maxX, p[i])
                    minY = min(minY, p[i + 1]); maxY = max(maxY, p[i + 1])
                    minZ = min(minZ, p[i + 2]); maxZ = max(maxZ, p[i + 2])
                    i += 3
                }
            }
            val cx = (minX + maxX) * 0.5f
            val cy = (minY + maxY) * 0.5f
            val cz = (minZ + maxZ) * 0.5f
            val maxSpan = max(0.001f, max(maxX - minX, max(maxY - minY, maxZ - minZ)))
            val scale = 0.95f / maxSpan

            val rigParts = parts.mapIndexed { idx, (mesh, color) ->
                val pos = mesh.positions.copyOf()
                var i = 0
                while (i < pos.size) {
                    pos[i] = (pos[i] - cx) * scale
                    pos[i + 1] = (pos[i + 1] - cy) * scale
                    pos[i + 2] = (pos[i + 2] - cz) * scale
                    i += 3
                }
                val scaledMesh = mesh.copy(
                    positions = pos,
                    minBounds = Vec3((minX - cx) * scale, (minY - cy) * scale, (minZ - cz) * scale),
                    maxBounds = Vec3((maxX - cx) * scale, (maxY - cy) * scale, (maxZ - cz) * scale)
                )
                CameraRigPart(
                    key = "camera_rig_glb_part_$idx",
                    mesh = scaledMesh,
                    baseColor = color
                )
            }
            AssetRegistry.cameraRigParts = rigParts
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun loadGrassModelsFromAssets(context: Context): Boolean {
        val assetConfigs = listOf(
            "models/grass_1_lawn.glb" to 0.24f,
            "models/grass_3_broadleaf_clump.glb" to 0.30f
        )
        val loadedGroups = ArrayList<List<CameraRigPart>>(assetConfigs.size)
        for ((idx, pair) in assetConfigs.withIndex()) {
            val (assetPath, targetHeight) = pair
            try {
                val bytes = context.assets.open(assetPath).use { it.readBytes() }
                val parts = parseGlbPartsWithColors(bytes)
                if (parts.isEmpty()) continue

                var minX = Float.POSITIVE_INFINITY
                var minY = Float.POSITIVE_INFINITY
                var minZ = Float.POSITIVE_INFINITY
                var maxX = Float.NEGATIVE_INFINITY
                var maxY = Float.NEGATIVE_INFINITY
                var maxZ = Float.NEGATIVE_INFINITY
                for ((mesh, _) in parts) {
                    val p = mesh.positions
                    var i = 0
                    while (i < p.size) {
                        minX = min(minX, p[i]); maxX = max(maxX, p[i])
                        minY = min(minY, p[i + 1]); maxY = max(maxY, p[i + 1])
                        minZ = min(minZ, p[i + 2]); maxZ = max(maxZ, p[i + 2])
                        i += 3
                    }
                }
                val cx = (minX + maxX) * 0.5f
                val cz = (minZ + maxZ) * 0.5f
                val height = max(0.001f, maxY - minY)
                val scale = targetHeight / height

                val normalized = parts.mapIndexed { pIdx, (mesh, color) ->
                    val pos = mesh.positions.copyOf()
                    var i = 0
                    while (i < pos.size) {
                        pos[i] = (pos[i] - cx) * scale
                        pos[i + 1] = (pos[i + 1] - minY) * scale
                        pos[i + 2] = (pos[i + 2] - cz) * scale
                        i += 3
                    }
                    val scaledMesh = mesh.copy(
                        positions = pos,
                        minBounds = Vec3((minX - cx) * scale, 0f, (minZ - cz) * scale),
                        maxBounds = Vec3((maxX - cx) * scale, (maxY - minY) * scale, (maxZ - cz) * scale)
                    )
                    CameraRigPart(
                        key = "builtin_grass_${idx}_part_$pIdx",
                        mesh = scaledMesh,
                        baseColor = color
                    )
                }
                loadedGroups.add(normalized)
            } catch (_: Throwable) {
                // Skip individual missing/corrupt grass model gracefully
            }
        }
        AssetRegistry.grassParts = loadedGroups
        return loadedGroups.isNotEmpty()
    }

    fun loadEnvironmentTexturesFromAssets(context: Context): Boolean {
        val entries = listOf(
            "images/coc_grass_grid_ground.jpg" to AssetRegistry.KEY_TEX_COC_GRASS_GRID,
            "images/natural_grass_ground.jpg" to AssetRegistry.KEY_TEX_NATURAL_GRASS
        )
        var loadedAny = false
        val maxDim = 1024
        for ((assetPath, key) in entries) {
            try {
                val bytes = context.assets.open(assetPath).use { it.readBytes() }
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                var sampleSize = 1
                while (bounds.outWidth / sampleSize > maxDim || bounds.outHeight / sampleSize > maxDim) {
                    sampleSize *= 2
                }
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
                    inScaled = false
                    inPremultiplied = true
                }
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                if (bmp != null) {
                    AssetRegistry.putBitmap(key, bmp)
                    loadedAny = true
                }
            } catch (_: Throwable) {
                // Graceful procedural fallback if asset missing
            }
        }
        return loadedAny
    }

    private fun parseGlbPartsWithColors(bytes: ByteArray): List<Pair<MeshData, FloatArray>> {
        if (bytes.size < 20) return emptyList()
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        if (bb.getInt(0) != 0x46546C67) return emptyList()
        val totalLen = bb.getInt(8).coerceAtMost(bytes.size)

        var offset = 12
        var jsonStr: String? = null
        var binChunk: ByteArray? = null
        while (offset + 8 <= totalLen) {
            val chunkLen = bb.getInt(offset)
            val chunkType = bb.getInt(offset + 4)
            offset += 8
            if (chunkLen < 0 || offset + chunkLen > bytes.size) break
            when (chunkType) {
                0x4E4F534A -> jsonStr = String(bytes, offset, chunkLen, Charsets.UTF_8)
                0x004E4942 -> binChunk = bytes.copyOfRange(offset, offset + chunkLen)
            }
            offset += chunkLen
        }
        val json = jsonStr ?: return emptyList()
        val root = JSONObject(json)
        val buffers = if (binChunk != null) listOf(binChunk) else emptyList()
        val bufferViews = root.optJSONArray("bufferViews") ?: return emptyList()
        val accessors = root.optJSONArray("accessors") ?: return emptyList()
        val meshesArr = root.optJSONArray("meshes") ?: return emptyList()
        val materialsArr = root.optJSONArray("materials")

        // Extract optional embedded baseColor texture (used by textured GLB camera rigs like video_camera_v2.glb)
        var embeddedTexKey: String? = null
        val imagesArr = root.optJSONArray("images")
        if (imagesArr != null && imagesArr.length() > 0) {
            val imgObj = imagesArr.getJSONObject(0)
            val imgBytes: ByteArray? = when {
                imgObj.has("uri") && imgObj.optString("uri").startsWith("data:") ->
                    decodeDataUri(imgObj.getString("uri"))
                imgObj.has("bufferView") && binChunk != null -> {
                    val bv = bufferViews.getJSONObject(imgObj.getInt("bufferView"))
                    val bOffset = bv.optInt("byteOffset", 0)
                    val bLen = bv.optInt("byteLength", 0)
                    if (bOffset >= 0 && bLen > 0 && bOffset + bLen <= binChunk.size) {
                        binChunk.copyOfRange(bOffset, bOffset + bLen)
                    } else null
                }
                else -> null
            }
            if (imgBytes != null) {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(imgBytes, 0, imgBytes.size, bounds)
                var sampleSize = 1
                while (bounds.outWidth / sampleSize > MAX_GLB_TEXTURE_DIM ||
                    bounds.outHeight / sampleSize > MAX_GLB_TEXTURE_DIM
                ) {
                    sampleSize *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
                    inScaled = false
                    inPremultiplied = true
                }
                val bmp = BitmapFactory.decodeByteArray(imgBytes, 0, imgBytes.size, decodeOpts)
                if (bmp != null) {
                    val key = "camera_rig_glb_tex_${System.nanoTime()}"
                    AssetRegistry.putBitmap(key, bmp)
                    embeddedTexKey = key
                }
            }
        }

        val result = ArrayList<Pair<MeshData, FloatArray>>()
        for (m in 0 until meshesArr.length()) {
            val prims = meshesArr.getJSONObject(m).optJSONArray("primitives") ?: continue
            for (pIdx in 0 until prims.length()) {
                val prim = prims.getJSONObject(pIdx)
                if (prim.optInt("mode", 4) != 4) continue
                val attrs = prim.optJSONObject("attributes") ?: continue
                val posAccIdx = attrs.optInt("POSITION", -1)
                if (posAccIdx < 0) continue

                val pos = readFloatAccessor(posAccIdx, 3, buffers, bufferViews, accessors) ?: continue
                val vCount = pos.size / 3
                val norm = if (attrs.has("NORMAL")) {
                    readFloatAccessor(attrs.getInt("NORMAL"), 3, buffers, bufferViews, accessors)
                        ?: FloatArray(vCount * 3)
                } else FloatArray(vCount * 3)
                val uv = if (attrs.has("TEXCOORD_0")) {
                    readFloatAccessor(attrs.getInt("TEXCOORD_0"), 2, buffers, bufferViews, accessors)
                        ?: FloatArray(vCount * 2)
                } else FloatArray(vCount * 2)
                val idx = if (prim.has("indices")) {
                    readIntIndices(prim.getInt("indices"), buffers, bufferViews, accessors)
                        ?: IntArray(vCount) { it }
                } else IntArray(vCount) { it }
                if (!attrs.has("NORMAL")) {
                    recomputeNormals(pos, norm, idx)
                }

                // Use exact white tint when a baseColorTexture is bound so texture colors stay faithful
                var r = if (embeddedTexKey != null) 1f else 0.25f
                var g = if (embeddedTexKey != null) 1f else 0.27f
                var b = if (embeddedTexKey != null) 1f else 0.30f
                var a = 1f
                var partTexKey: String? = null
                val matIdx = prim.optInt("material", -1)
                if (materialsArr != null && matIdx in 0 until materialsArr.length()) {
                    val pbr = materialsArr.getJSONObject(matIdx).optJSONObject("pbrMetallicRoughness")
                    if (pbr?.has("baseColorTexture") == true && embeddedTexKey != null) {
                        partTexKey = embeddedTexKey
                        r = 1f; g = 1f; b = 1f; a = 1f
                    }
                    val factor = pbr?.optJSONArray("baseColorFactor")
                    if (factor != null && factor.length() >= 3) {
                        r *= if (partTexKey != null) factor.optDouble(0, 1.0).toFloat().coerceIn(0f, 1f)
                             else linearToDisplay(factor.optDouble(0, 0.25).toFloat())
                        g *= if (partTexKey != null) factor.optDouble(1, 1.0).toFloat().coerceIn(0f, 1f)
                             else linearToDisplay(factor.optDouble(1, 0.27).toFloat())
                        b *= if (partTexKey != null) factor.optDouble(2, 1.0).toFloat().coerceIn(0f, 1f)
                             else linearToDisplay(factor.optDouble(2, 0.30).toFloat())
                        a = factor.optDouble(3, 1.0).toFloat().coerceIn(0f, 1f)
                    }
                } else if (embeddedTexKey != null) {
                    partTexKey = embeddedTexKey
                }
                result.add(
                    MeshData(pos, norm, uv, idx, Vec3(), Vec3(), partTexKey) to floatArrayOf(r, g, b, a)
                )
            }
        }
        return result
    }

    private fun linearToDisplay(c: Float): Float {
        val clamped = c.coerceIn(0f, 1f)
        return Math.pow(clamped.toDouble(), 1.0 / 2.2).toFloat().coerceIn(0f, 1f)
    }

    fun importModel(
        context: Context,
        uri: Uri,
        targetSize: Float = 2.4f
    ): ImportedModelResult? {
        return try {
            val rawName = ImageAssetLoader.queryDisplayName(context, uri) ?: "Imported Model"
            val lower = rawName.lowercase()
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return null
            if (bytes.isEmpty()) return null

            val mesh: MeshData? = when {
                lower.endsWith(".glb") || isGlbMagic(bytes) -> parseGlb(bytes)
                lower.endsWith(".gltf") || bytes.firstOrNull()?.toInt()?.toChar() == '{' -> parseGltfJson(bytes)
                else -> parseObj(bytes)
            }

            val parsed = mesh ?: return null
            val normalized = normalizeToGround(parsed, targetSize)
            val texKey = normalized.textureKey
            val cleanName = rawName.substringBeforeLast('.').ifBlank { "3D Model" }
            ImportedModelResult(cleanName, normalized, texKey)
        } catch (_: Throwable) {
            null
        }
    }

    private fun isGlbMagic(bytes: ByteArray): Boolean {
        if (bytes.size < 12) return false
        return bytes[0] == 'g'.code.toByte() &&
            bytes[1] == 'l'.code.toByte() &&
            bytes[2] == 'T'.code.toByte() &&
            bytes[3] == 'F'.code.toByte()
    }

    private fun parseObj(bytes: ByteArray): MeshData? {
        val rawPos = ArrayList<Float>()
        val rawTex = ArrayList<Float>()
        val rawNorm = ArrayList<Float>()

        val outPos = ArrayList<Float>()
        val outTex = ArrayList<Float>()
        val outNorm = ArrayList<Float>()
        val outIdx = ArrayList<Int>()
        val vertMap = HashMap<String, Int>()

        val reader = BufferedReader(InputStreamReader(bytes.inputStream()))
        reader.forEachLine { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#")) return@forEachLine
            val tokens = line.split(Regex("\\s+"))
            when (tokens[0]) {
                "v" -> if (tokens.size >= 4) {
                    rawPos.add(tokens[1].toFloatOrNull() ?: 0f)
                    rawPos.add(tokens[2].toFloatOrNull() ?: 0f)
                    rawPos.add(tokens[3].toFloatOrNull() ?: 0f)
                }
                "vt" -> if (tokens.size >= 3) {
                    rawTex.add(tokens[1].toFloatOrNull() ?: 0f)
                    rawTex.add(1f - (tokens[2].toFloatOrNull() ?: 0f))
                }
                "vn" -> if (tokens.size >= 4) {
                    rawNorm.add(tokens[1].toFloatOrNull() ?: 0f)
                    rawNorm.add(tokens[2].toFloatOrNull() ?: 0f)
                    rawNorm.add(tokens[3].toFloatOrNull() ?: 0f)
                }
                "f" -> if (tokens.size >= 4) {
                    val faceVerts = ArrayList<Int>(tokens.size - 1)
                    val vCount = rawPos.size / 3
                    val vtCount = rawTex.size / 2
                    val vnCount = rawNorm.size / 3

                    for (i in 1 until tokens.size) {
                        val key = tokens[i]
                        val existing = vertMap[key]
                        if (existing != null) {
                            faceVerts.add(existing)
                        } else {
                            val parts = key.split("/")
                            val viRaw = parts.getOrNull(0)?.toIntOrNull() ?: continue
                            val vi = if (viRaw < 0) vCount + viRaw else viRaw - 1
                            if (vi < 0 || vi >= vCount) continue

                            val vtiRaw = parts.getOrNull(1)?.toIntOrNull()
                            val vti = when {
                                vtiRaw == null -> -1
                                vtiRaw < 0 -> vtCount + vtiRaw
                                else -> vtiRaw - 1
                            }

                            val vniRaw = parts.getOrNull(2)?.toIntOrNull()
                            val vni = when {
                                vniRaw == null -> -1
                                vniRaw < 0 -> vnCount + vniRaw
                                else -> vniRaw - 1
                            }

                            val newIdx = outPos.size / 3
                            outPos.add(rawPos[vi * 3])
                            outPos.add(rawPos[vi * 3 + 1])
                            outPos.add(rawPos[vi * 3 + 2])

                            if (vti in 0 until vtCount) {
                                outTex.add(rawTex[vti * 2])
                                outTex.add(rawTex[vti * 2 + 1])
                            } else {
                                outTex.add(0f); outTex.add(0f)
                            }

                            if (vni in 0 until vnCount) {
                                outNorm.add(rawNorm[vni * 3])
                                outNorm.add(rawNorm[vni * 3 + 1])
                                outNorm.add(rawNorm[vni * 3 + 2])
                            } else {
                                outNorm.add(0f); outNorm.add(1f); outNorm.add(0f)
                            }

                            vertMap[key] = newIdx
                            faceVerts.add(newIdx)
                        }
                    }

                    // Fan triangulate convex/arbitrary polygon faces
                    for (i in 1 until faceVerts.size - 1) {
                        outIdx.add(faceVerts[0])
                        outIdx.add(faceVerts[i])
                        outIdx.add(faceVerts[i + 1])
                    }
                }
            }
        }

        if (outPos.isEmpty() || outIdx.isEmpty()) return null
        val posArr = outPos.toFloatArray()
        val normArr = outNorm.toFloatArray()
        val idxArr = outIdx.toIntArray()
        if (rawNorm.isEmpty()) {
            recomputeNormals(posArr, normArr, idxArr)
        }
        return MeshData(
            positions = posArr,
            normals = normArr,
            uvs = outTex.toFloatArray(),
            indices = idxArr,
            minBounds = Vec3(),
            maxBounds = Vec3()
        )
    }

    private fun parseGlb(bytes: ByteArray): MeshData? {
        if (bytes.size < 20) return null
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val magic = bb.getInt(0)
        if (magic != 0x46546C67) return null
        val totalLen = bb.getInt(8).coerceAtMost(bytes.size)

        var offset = 12
        var jsonStr: String? = null
        var binChunk: ByteArray? = null

        while (offset + 8 <= totalLen) {
            val chunkLen = bb.getInt(offset)
            val chunkType = bb.getInt(offset + 4)
            offset += 8
            if (chunkLen < 0 || offset + chunkLen > bytes.size) break
            when (chunkType) {
                0x4E4F534A -> jsonStr = String(bytes, offset, chunkLen, Charsets.UTF_8)
                0x004E4942 -> binChunk = bytes.copyOfRange(offset, offset + chunkLen)
            }
            offset += chunkLen
        }

        val json = jsonStr ?: return null
        return parseGltfCore(JSONObject(json), binChunk)
    }

    private fun parseGltfJson(bytes: ByteArray): MeshData? {
        val json = JSONObject(String(bytes, Charsets.UTF_8))
        return parseGltfCore(json, null)
    }

    private fun parseGltfCore(root: JSONObject, glbBin: ByteArray?): MeshData? {
        val buffersArr = root.optJSONArray("buffers")
        val buffers = ArrayList<ByteArray>()
        if (buffersArr != null) {
            for (i in 0 until buffersArr.length()) {
                val bufObj = buffersArr.getJSONObject(i)
                val uri = bufObj.optString("uri", "")
                val data = when {
                    uri.startsWith("data:") -> decodeDataUri(uri)
                    i == 0 && glbBin != null -> glbBin
                    else -> null
                }
                buffers.add(data ?: ByteArray(0))
            }
        } else if (glbBin != null) {
            buffers.add(glbBin)
        }

        val bufferViews = root.optJSONArray("bufferViews") ?: return null
        val accessors = root.optJSONArray("accessors") ?: return null
        val meshesArr = root.optJSONArray("meshes") ?: return null

        // Extract optional embedded baseColor texture from images[0]
        var embeddedTexKey: String? = null
        val imagesArr = root.optJSONArray("images")
        if (imagesArr != null && imagesArr.length() > 0) {
            val imgObj = imagesArr.getJSONObject(0)
            val imgBytes: ByteArray? = when {
                imgObj.has("uri") && imgObj.optString("uri").startsWith("data:") ->
                    decodeDataUri(imgObj.getString("uri"))
                imgObj.has("bufferView") -> {
                    val bv = bufferViews.getJSONObject(imgObj.getInt("bufferView"))
                    val bIdx = bv.optInt("buffer", 0)
                    val bOffset = bv.optInt("byteOffset", 0)
                    val bLen = bv.optInt("byteLength", 0)
                    val src = buffers.getOrNull(bIdx)
                    if (src != null && bOffset + bLen <= src.size) {
                        src.copyOfRange(bOffset, bOffset + bLen)
                    } else null
                }
                else -> null
            }
            if (imgBytes != null) {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(imgBytes, 0, imgBytes.size, bounds)
                var sampleSize = 1
                while (bounds.outWidth / sampleSize > MAX_GLB_TEXTURE_DIM ||
                    bounds.outHeight / sampleSize > MAX_GLB_TEXTURE_DIM
                ) {
                    sampleSize *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
                    inScaled = false
                    inPremultiplied = true
                }
                val bmp = BitmapFactory.decodeByteArray(imgBytes, 0, imgBytes.size, decodeOpts)
                if (bmp != null) {
                    val key = "glb_tex_${System.nanoTime()}"
                    AssetRegistry.putBitmap(key, bmp)
                    embeddedTexKey = key
                }
            }
        }

        val parts = ArrayList<MeshData>()
        for (m in 0 until meshesArr.length()) {
            val prims = meshesArr.getJSONObject(m).optJSONArray("primitives") ?: continue
            for (pIdx in 0 until prims.length()) {
                val prim = prims.getJSONObject(pIdx)
                val mode = prim.optInt("mode", 4)
                if (mode != 4) continue // TRIANGLES
                val attrs = prim.optJSONObject("attributes") ?: continue
                val posAccIdx = attrs.optInt("POSITION", -1)
                if (posAccIdx < 0) continue

                val pos = readFloatAccessor(posAccIdx, 3, buffers, bufferViews, accessors) ?: continue
                val vCount = pos.size / 3
                val norm = if (attrs.has("NORMAL")) {
                    readFloatAccessor(attrs.getInt("NORMAL"), 3, buffers, bufferViews, accessors)
                        ?: FloatArray(vCount * 3)
                } else FloatArray(vCount * 3)

                val uv = if (attrs.has("TEXCOORD_0")) {
                    readFloatAccessor(attrs.getInt("TEXCOORD_0"), 2, buffers, bufferViews, accessors)
                        ?: FloatArray(vCount * 2)
                } else FloatArray(vCount * 2)

                val idx = if (prim.has("indices")) {
                    readIntIndices(prim.getInt("indices"), buffers, bufferViews, accessors)
                        ?: IntArray(vCount) { it }
                } else IntArray(vCount) { it }

                if (!attrs.has("NORMAL")) {
                    recomputeNormals(pos, norm, idx)
                }

                parts.add(MeshData(pos, norm, uv, idx, Vec3(), Vec3(), embeddedTexKey))
            }
        }

        if (parts.isEmpty()) return null
        val merged = MeshFactory.mergeParts(parts)
        return merged.copy(textureKey = embeddedTexKey)
    }

    private fun decodeDataUri(uri: String): ByteArray? {
        val comma = uri.indexOf(',')
        if (comma < 0) return null
        return runCatching { Base64.decode(uri.substring(comma + 1), Base64.DEFAULT) }.getOrNull()
    }

    private fun readFloatAccessor(
        accIdx: Int,
        components: Int,
        buffers: List<ByteArray>,
        bufferViews: org.json.JSONArray,
        accessors: org.json.JSONArray
    ): FloatArray? {
        val acc = accessors.getJSONObject(accIdx)
        val bvIdx = acc.optInt("bufferView", -1)
        if (bvIdx < 0) return null
        val bv = bufferViews.getJSONObject(bvIdx)
        val buf = buffers.getOrNull(bv.optInt("buffer", 0)) ?: return null
        val count = acc.getInt("count")
        val stride = bv.optInt("byteStride", components * 4).coerceAtLeast(components * 4)
        val offset = bv.optInt("byteOffset", 0) + acc.optInt("byteOffset", 0)

        val out = FloatArray(count * components)
        val bb = ByteBuffer.wrap(buf).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until count) {
            val base = offset + i * stride
            if (base + components * 4 > buf.size) break
            for (c in 0 until components) {
                out[i * components + c] = bb.getFloat(base + c * 4)
            }
        }
        return out
    }

    private fun readIntIndices(
        accIdx: Int,
        buffers: List<ByteArray>,
        bufferViews: org.json.JSONArray,
        accessors: org.json.JSONArray
    ): IntArray? {
        val acc = accessors.getJSONObject(accIdx)
        val bvIdx = acc.optInt("bufferView", -1)
        if (bvIdx < 0) return null
        val bv = bufferViews.getJSONObject(bvIdx)
        val buf = buffers.getOrNull(bv.optInt("buffer", 0)) ?: return null
        val count = acc.getInt("count")
        val compType = acc.getInt("componentType")
        val offset = bv.optInt("byteOffset", 0) + acc.optInt("byteOffset", 0)
        val bb = ByteBuffer.wrap(buf).order(ByteOrder.LITTLE_ENDIAN)
        val out = IntArray(count)
        for (i in 0 until count) {
            out[i] = when (compType) {
                5121 -> buf.getOrNull(offset + i)?.toInt()?.and(0xFF) ?: 0 // UNSIGNED_BYTE
                5123 -> if (offset + i * 2 + 2 <= buf.size) bb.getShort(offset + i * 2).toInt() and 0xFFFF else 0 // UNSIGNED_SHORT
                5125 -> if (offset + i * 4 + 4 <= buf.size) bb.getInt(offset + i * 4) else 0 // UNSIGNED_INT
                else -> 0
            }
        }
        return out
    }

    private fun recomputeNormals(pos: FloatArray, norm: FloatArray, idx: IntArray) {
        norm.fill(0f)
        for (i in idx.indices step 3) {
            if (i + 2 >= idx.size) break
            val i0 = idx[i] * 3
            val i1 = idx[i + 1] * 3
            val i2 = idx[i + 2] * 3
            if (i0 + 2 >= pos.size || i1 + 2 >= pos.size || i2 + 2 >= pos.size) continue

            val ax = pos[i1] - pos[i0]
            val ay = pos[i1 + 1] - pos[i0 + 1]
            val az = pos[i1 + 2] - pos[i0 + 2]
            val bx = pos[i2] - pos[i0]
            val by = pos[i2 + 1] - pos[i0 + 1]
            val bz = pos[i2 + 2] - pos[i0 + 2]

            val nx = ay * bz - az * by
            val ny = az * bx - ax * bz
            val nz = ax * by - ay * bx

            norm[i0] += nx; norm[i0 + 1] += ny; norm[i0 + 2] += nz
            norm[i1] += nx; norm[i1 + 1] += ny; norm[i1 + 2] += nz
            norm[i2] += nx; norm[i2 + 1] += ny; norm[i2 + 2] += nz
        }
        for (i in norm.indices step 3) {
            val len = sqrt(norm[i] * norm[i] + norm[i + 1] * norm[i + 1] + norm[i + 2] * norm[i + 2])
            if (len > 1e-6f) {
                norm[i] /= len; norm[i + 1] /= len; norm[i + 2] /= len
            } else {
                norm[i] = 0f; norm[i + 1] = 1f; norm[i + 2] = 0f
            }
        }
    }

    private fun normalizeToGround(mesh: MeshData, targetSize: Float): MeshData {
        val pos = mesh.positions.copyOf()
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var minZ = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var maxZ = Float.NEGATIVE_INFINITY

        for (i in pos.indices step 3) {
            val x = pos[i]; val y = pos[i + 1]; val z = pos[i + 2]
            minX = min(minX, x); minY = min(minY, y); minZ = min(minZ, z)
            maxX = max(maxX, x); maxY = max(maxY, y); maxZ = max(maxZ, z)
        }

        val cx = (minX + maxX) * 0.5f
        val cz = (minZ + maxZ) * 0.5f
        val maxSpan = max(0.001f, max(maxX - minX, max(maxY - minY, maxZ - minZ)))
        val scale = targetSize / maxSpan

        for (i in pos.indices step 3) {
            pos[i] = (pos[i] - cx) * scale
            pos[i + 1] = (pos[i + 1] - minY) * scale // sits flush on Y=0
            pos[i + 2] = (pos[i + 2] - cz) * scale
        }

        val newMin = Vec3((minX - cx) * scale, 0f, (minZ - cz) * scale)
        val newMax = Vec3((maxX - cx) * scale, (maxY - minY) * scale, (maxZ - cz) * scale)
        return mesh.copy(positions = pos, minBounds = newMin, maxBounds = newMax)
    }
}
