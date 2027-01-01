package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaScannerConnection
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.view.Surface
import com.example.model.RecordingFps
import com.example.model.RecordingMode
import com.example.model.StudioUiState
import java.io.File
import java.io.FileInputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.locks.LockSupport
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Pure Android OpenGL ES 3.0 -> MediaCodec (H.264) -> MediaMuxer MP4 recorder.
 *
 * Supports two dedicated modes without needing an external FFmpeg binary:
 *  1. [RecordingMode.FRAME_BY_FRAME]: Deterministic offline step-by-step render across the
 *     active camera movement duration (0% -> 100%). Zero dropped frames, zero jitter.
 *  2. [RecordingMode.LIVE]: Real-time MediaCodec input Surface capture paced at 30 FPS or 60 FPS
 *     with monotonic presentation timestamps.
 */
object CameraVideoRecorder {

    private const val MIME_TYPE = MediaFormat.MIMETYPE_VIDEO_AVC
    private const val EGL_RECORDABLE_ANDROID = 0x3142
    private const val EGL_OPENGL_ES3_BIT_KHR = 0x0040
    private const val DRAIN_TIMEOUT_US = 10_000L

    data class ProgressUpdate(
        val currentFrame: Int,
        val totalFrames: Int,
        val progress: Float,
        val elapsedSec: Float
    )

    interface Listener {
        fun onProgress(update: ProgressUpdate)
        fun onFinalizing()
        fun onComplete(savedDisplayName: String)
        fun onCancelled()
        fun onError(message: String)
    }

    /**
     * Computes encoder-friendly dimensions (multiples of 16) matching [aspectRatio]
     * with the longest edge capped near [maxDim].
     */
    fun computeOutputSize(aspectRatio: Float, maxDim: Int = 1280): Pair<Int, Int> {
        val ratio = aspectRatio.coerceIn(0.4f, 2.5f)
        val rawW: Int
        val rawH: Int
        if (ratio >= 1f) {
            rawW = maxDim
            rawH = (maxDim / ratio).roundToInt()
        } else {
            rawH = maxDim
            rawW = (maxDim * ratio).roundToInt()
        }
        val alignedW = align16(rawW).coerceIn(256, 1920)
        val alignedH = align16(rawH).coerceIn(256, 1920)
        return alignedW to alignedH
    }

    private fun align16(value: Int): Int {
        val rounded = ((value + 8) / 16) * 16
        return max(16, rounded)
    }

    private fun computeBitrate(width: Int, height: Int, fps: Int): Int {
        val pixels = width.toLong() * height.toLong()
        val base = if (fps >= 60) 12_000_000 else 8_000_000
        val scale = (pixels.toDouble() / (1280.0 * 720.0)).coerceIn(0.6, 2.0)
        return (base * scale).roundToInt().coerceIn(3_000_000, 20_000_000)
    }

    private fun buildFileName(mode: RecordingMode, fps: RecordingFps): String {
        val modeTag = if (mode == RecordingMode.FRAME_BY_FRAME) "FBF" else "LIVE"
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return "Studio3D2D_${modeTag}_${fps.value}fps_$stamp.mp4"
    }

    class Session internal constructor(
        private val stopRequested: AtomicBoolean,
        private val cancelRequested: AtomicBoolean,
        private val worker: Thread,
        val mode: RecordingMode
    ) {
        fun stop() {
            stopRequested.set(true)
        }

        fun cancel() {
            cancelRequested.set(true)
            stopRequested.set(true)
        }

        fun isAlive(): Boolean = worker.isAlive
    }

    fun startFrameByFrame(
        context: Context,
        snapshotState: StudioUiState,
        fps: RecordingFps,
        listener: Listener
    ): Session {
        val stopFlag = AtomicBoolean(false)
        val cancelFlag = AtomicBoolean(false)
        val appCtx = context.applicationContext

        val thread = Thread({
            val fileName = buildFileName(RecordingMode.FRAME_BY_FRAME, fps)
            val tempFile = File(appCtx.cacheDir, "tmp_$fileName")
            val durationSec = snapshotState.cameraAnimation.durationSec.coerceIn(0.5f, 30f)
            val totalFrames = (durationSec * fps.value).roundToInt().coerceAtLeast(2)
            val (width, height) = computeOutputSize(snapshotState.effectiveAspectRatio())
            val frameStepNs = 1_000_000_000L / fps.value.toLong()
            val trackingTarget = snapshotState.combinedSelectionCenter()
            val renderAnim = snapshotState.cameraAnimation.copy(
                isPlaying = true,
                loop = false,
                startTimeNs = 0L,
                pauseRemainingSec = 0f
            )

            var encoderSession: EncoderSurfaceSession? = null
            var core: StudioGLCore? = null
            val wallStartNs = System.nanoTime()

            try {
                encoderSession = EncoderSurfaceSession.create(
                    outputPath = tempFile.absolutePath,
                    width = width,
                    height = height,
                    fps = fps.value,
                    bitrate = computeBitrate(width, height, fps.value)
                )
                core = StudioGLCore(shadowSize = 1024).also { it.initGL() }

                for (frameIndex in 0 until totalFrames) {
                    if (cancelFlag.get() || stopFlag.get()) {
                        encoderSession.abort()
                        tempFile.delete()
                        listener.onCancelled()
                        return@Thread
                    }

                    val progress = frameIndex.toFloat() / (totalFrames - 1).toFloat()
                    val frameAnim = renderAnim.copy(progress = progress)
                    val frameRig = CameraMath.applyAnimation(
                        base = snapshotState.sceneCamera,
                        anim = frameAnim,
                        trackingTarget = trackingTarget,
                        nowNs = 0L
                    )
                    val cam = CameraMath.compute(frameRig, width.toFloat() / height.toFloat())
                    val ptsNs = frameIndex * frameStepNs

                    core.renderFrame(
                        state = snapshotState.copy(cameraAnimation = frameAnim),
                        surfaceW = width,
                        surfaceH = height,
                        isPreviewFeed = true,
                        activeGizmoHandle = GizmoHandle.NONE,
                        precomputedCam = cam,
                        nowNs = ptsNs
                    )

                    encoderSession.swapAndDrain(ptsNs)

                    val elapsedSec = ((System.nanoTime() - wallStartNs) / 1_000_000_000.0).toFloat()
                    listener.onProgress(
                        ProgressUpdate(
                            currentFrame = frameIndex + 1,
                            totalFrames = totalFrames,
                            progress = (frameIndex + 1).toFloat() / totalFrames.toFloat(),
                            elapsedSec = elapsedSec
                        )
                    )
                }

                listener.onFinalizing()
                encoderSession.finish()
                val savedName = publishVideoToMovies(appCtx, tempFile, fileName, RecordingMode.FRAME_BY_FRAME)
                listener.onComplete(savedName)
            } catch (t: Throwable) {
                runCatching { encoderSession?.abort() }
                runCatching { tempFile.delete() }
                if (cancelFlag.get()) {
                    listener.onCancelled()
                } else {
                    listener.onError(t.message ?: "Frame-by-frame recording failed")
                }
            } finally {
                runCatching { core?.release() }
                runCatching { encoderSession?.release() }
                runCatching { if (tempFile.exists()) tempFile.delete() }
            }
        }, "StudioFrameByFrameRecorder").apply {
            priority = Thread.NORM_PRIORITY
            start()
        }

        return Session(stopFlag, cancelFlag, thread, RecordingMode.FRAME_BY_FRAME)
    }

    fun startLive(
        context: Context,
        stateProvider: () -> StudioUiState,
        fps: RecordingFps,
        listener: Listener
    ): Session {
        val stopFlag = AtomicBoolean(false)
        val cancelFlag = AtomicBoolean(false)
        val appCtx = context.applicationContext

        val thread = Thread({
            val initialState = stateProvider()
            val fileName = buildFileName(RecordingMode.LIVE, fps)
            val tempFile = File(appCtx.cacheDir, "tmp_$fileName")
            val (width, height) = computeOutputSize(initialState.effectiveAspectRatio())
            val targetFrameNs = 1_000_000_000L / fps.value.toLong()

            var encoderSession: EncoderSurfaceSession? = null
            var core: StudioGLCore? = null
            val smoother = CameraRigSmoother()
            var frameCount = 0

            try {
                encoderSession = EncoderSurfaceSession.create(
                    outputPath = tempFile.absolutePath,
                    width = width,
                    height = height,
                    fps = fps.value,
                    bitrate = computeBitrate(width, height, fps.value)
                )
                core = StudioGLCore(shadowSize = 512).also { it.initGL() }

                val recordStartNs = System.nanoTime()
                var lastFrameNs = recordStartNs

                while (!stopFlag.get() && !cancelFlag.get()) {
                    val frameStartNs = System.nanoTime()
                    val dtSec = ((frameStartNs - lastFrameNs) / 1_000_000_000.0).toFloat()
                        .coerceIn(0.001f, 0.05f)
                    lastFrameNs = frameStartNs

                    val state = stateProvider()
                    val targetRig = CameraMath.applyAnimation(
                        base = state.sceneCamera,
                        anim = state.cameraAnimation,
                        trackingTarget = state.combinedSelectionCenter(),
                        nowNs = frameStartNs
                    )
                    val smoothedRig = smoother.step(
                        target = targetRig,
                        dtSec = dtSec,
                        stiffness = if (state.cameraAnimation.isPlaying) 65f else 28f,
                        preserveExactContinuousAzimuth = state.cameraAnimation.isPlaying
                    )
                    val cam = CameraMath.compute(smoothedRig, width.toFloat() / height.toFloat())
                    val ptsNs = (frameStartNs - recordStartNs).coerceAtLeast(frameCount * targetFrameNs)

                    core.renderFrame(
                        state = state,
                        surfaceW = width,
                        surfaceH = height,
                        isPreviewFeed = true,
                        activeGizmoHandle = GizmoHandle.NONE,
                        precomputedCam = cam,
                        nowNs = frameStartNs
                    )

                    encoderSession.swapAndDrain(ptsNs)
                    frameCount++

                    val elapsedSec = ((frameStartNs - recordStartNs) / 1_000_000_000.0).toFloat()
                    listener.onProgress(
                        ProgressUpdate(
                            currentFrame = frameCount,
                            totalFrames = 0,
                            progress = 0f,
                            elapsedSec = elapsedSec
                        )
                    )

                    val frameElapsedNs = System.nanoTime() - frameStartNs
                    val remainingNs = targetFrameNs - frameElapsedNs
                    if (remainingNs > 500_000L) {
                        LockSupport.parkNanos(remainingNs)
                    }
                }

                if (cancelFlag.get() || frameCount < 2) {
                    encoderSession.abort()
                    tempFile.delete()
                    listener.onCancelled()
                    return@Thread
                }

                listener.onFinalizing()
                encoderSession.finish()
                val savedName = publishVideoToMovies(appCtx, tempFile, fileName, RecordingMode.LIVE)
                listener.onComplete(savedName)
            } catch (t: Throwable) {
                runCatching { encoderSession?.abort() }
                runCatching { tempFile.delete() }
                if (cancelFlag.get()) {
                    listener.onCancelled()
                } else {
                    listener.onError(t.message ?: "Live recording failed")
                }
            } finally {
                runCatching { core?.release() }
                runCatching { encoderSession?.release() }
                runCatching { if (tempFile.exists()) tempFile.delete() }
            }
        }, "StudioLiveRecorder").apply {
            priority = Thread.MAX_PRIORITY - 1
            start()
        }

        return Session(stopFlag, cancelFlag, thread, RecordingMode.LIVE)
    }

    /**
     * Resolves the dedicated subfolder for each recording mode:
     *  - Frame-by-Frame -> Movies/3D & 2D Studio/Videos/video v1
     *  - Live Record    -> Movies/3D & 2D Studio/Videos/video v2
     */
    fun relativeVideoFolder(mode: RecordingMode): String {
        val subFolder = if (mode == RecordingMode.FRAME_BY_FRAME) "video v1" else "video v2"
        return "${Environment.DIRECTORY_MOVIES}/3D & 2D Studio/Videos/$subFolder"
    }

    private fun publishVideoToMovies(
        context: Context,
        tempFile: File,
        displayName: String,
        mode: RecordingMode
    ): String {
        check(tempFile.exists() && tempFile.length() > 0L) {
            "Encoded video file is empty"
        }
        val relFolder = relativeVideoFolder(mode)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val nowSec = System.currentTimeMillis() / 1000L
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Video.Media.TITLE, displayName.removeSuffix(".mp4"))
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "$relFolder/")
                put(MediaStore.Video.Media.DATE_ADDED, nowSec)
                put(MediaStore.Video.Media.DATE_MODIFIED, nowSec)
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Could not create MediaStore entry for video")
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(tempFile).use { input ->
                        input.copyTo(out)
                    }
                    out.flush()
                } ?: throw IllegalStateException("Could not open MediaStore output stream")

                val doneValues = ContentValues().apply {
                    put(MediaStore.Video.Media.IS_PENDING, 0)
                    put(MediaStore.Video.Media.DATE_MODIFIED, System.currentTimeMillis() / 1000L)
                }
                resolver.update(uri, doneValues, null, null)
            } catch (t: Throwable) {
                runCatching { resolver.delete(uri, null, null) }
                throw t
            }
            return "$relFolder/$displayName"
        } else {
            val subFolder = if (mode == RecordingMode.FRAME_BY_FRAME) "video v1" else "video v2"
            val publicRoot = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
            val targetDir = runCatching {
                File(publicRoot, "3D & 2D Studio/Videos/$subFolder").apply { mkdirs() }
            }.getOrNull()?.takeIf { it.exists() && it.canWrite() }
                ?: File(context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir,
                    "3D & 2D Studio/Videos/$subFolder").apply { mkdirs() }

            val dest = File(targetDir, displayName)
            tempFile.copyTo(dest, overwrite = true)
            runCatching {
                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(dest.absolutePath),
                    arrayOf("video/mp4"),
                    null
                )
            }
            return "$relFolder/$displayName"
        }
    }

    /**
     * Encapsulates EGL14 context + Surface + MediaCodec + MediaMuxer lifecycle on a single GL thread.
     */
    private class EncoderSurfaceSession private constructor(
        private val eglDisplay: EGLDisplay,
        private val eglContext: EGLContext,
        private val eglSurface: EGLSurface,
        private val inputSurface: Surface,
        private val encoder: MediaCodec,
        private val muxer: MediaMuxer
    ) {
        private val bufferInfo = MediaCodec.BufferInfo()
        private var trackIndex = -1
        private var muxerStarted = false
        private var finished = false
        private var encoderReleased = false
        private var muxerReleased = false

        fun swapAndDrain(ptsNs: Long) {
            EGLExt.eglPresentationTimeANDROID(eglDisplay, eglSurface, ptsNs)
            EGL14.eglSwapBuffers(eglDisplay, eglSurface)
            drainEncoder(endOfStream = false)
        }

        fun finish() {
            if (finished) return
            finished = true
            drainEncoder(endOfStream = true)
            // CRITICAL: stop & release encoder and muxer BEFORE publishVideoToMovies copies tempFile,
            // otherwise the MP4 moov atom & buffered tail bytes are not yet flushed to disk!
            if (!encoderReleased) {
                encoderReleased = true
                runCatching { encoder.stop() }
                runCatching { encoder.release() }
            }
            if (!muxerReleased) {
                muxerReleased = true
                val wasStarted = muxerStarted
                try {
                    if (wasStarted) {
                        muxer.stop()
                    } else {
                        throw IllegalStateException("Video encoder produced no frames")
                    }
                } finally {
                    muxerStarted = false
                    runCatching { muxer.release() }
                }
            }
        }

        fun abort() {
            finished = true
        }

        private fun drainEncoder(endOfStream: Boolean) {
            if (endOfStream) {
                runCatching { encoder.signalEndOfInputStream() }
            }

            var eosRetries = 0
            val maxEosRetries = 250 // up to ~2.5s safety cap so finalizing can never hang forever
            while (true) {
                val status = encoder.dequeueOutputBuffer(bufferInfo, DRAIN_TIMEOUT_US)
                when {
                    status == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                        if (!endOfStream) break
                        eosRetries++
                        if (eosRetries >= maxEosRetries) break
                    }

                    status == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        if (muxerStarted) {
                            throw IllegalStateException("MediaCodec output format changed twice")
                        }
                        val format = encoder.outputFormat
                        trackIndex = muxer.addTrack(format)
                        muxer.start()
                        muxerStarted = true
                    }

                    status >= 0 -> {
                        val encodedData = encoder.getOutputBuffer(status)
                            ?: throw IllegalStateException("encoderOutputBuffer $status was null")

                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                            bufferInfo.size = 0
                        }

                        if (bufferInfo.size != 0) {
                            if (!muxerStarted) {
                                throw IllegalStateException("Muxer has not started")
                            }
                            encodedData.position(bufferInfo.offset)
                            encodedData.limit(bufferInfo.offset + bufferInfo.size)
                            muxer.writeSampleData(trackIndex, encodedData, bufferInfo)
                        }

                        encoder.releaseOutputBuffer(status, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            break
                        }
                    }
                }
            }
        }

        fun release() {
            if (!encoderReleased) {
                encoderReleased = true
                runCatching { encoder.stop() }
                runCatching { encoder.release() }
            }
            runCatching { inputSurface.release() }
            if (!muxerReleased) {
                muxerReleased = true
                if (muxerStarted) {
                    runCatching { muxer.stop() }
                    muxerStarted = false
                }
                runCatching { muxer.release() }
            }
            if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
                runCatching {
                    EGL14.eglMakeCurrent(
                        eglDisplay,
                        EGL14.EGL_NO_SURFACE,
                        EGL14.EGL_NO_SURFACE,
                        EGL14.EGL_NO_CONTEXT
                    )
                }
                if (eglSurface != EGL14.EGL_NO_SURFACE) {
                    runCatching { EGL14.eglDestroySurface(eglDisplay, eglSurface) }
                }
                if (eglContext != EGL14.EGL_NO_CONTEXT) {
                    runCatching { EGL14.eglDestroyContext(eglDisplay, eglContext) }
                }
                runCatching { EGL14.eglTerminate(eglDisplay) }
            }
        }

        companion object {
            fun create(
                outputPath: String,
                width: Int,
                height: Int,
                fps: Int,
                bitrate: Int
            ): EncoderSurfaceSession {
                val format = MediaFormat.createVideoFormat(MIME_TYPE, width, height).apply {
                    setInteger(
                        MediaFormat.KEY_COLOR_FORMAT,
                        MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface
                    )
                    setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
                    setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                    setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
                }

                val encoder = MediaCodec.createEncoderByType(MIME_TYPE)
                encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                val inputSurface = encoder.createInputSurface()
                encoder.start()

                val muxer = MediaMuxer(outputPath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

                val eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
                check(eglDisplay != EGL14.EGL_NO_DISPLAY) { "Unable to get EGL14 display" }

                val version = IntArray(2)
                check(EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) {
                    "Unable to initialize EGL14"
                }

                val configs = arrayOfNulls<EGLConfig>(1)
                val numConfigs = IntArray(1)
                val es3Attribs = intArrayOf(
                    EGL14.EGL_RENDERABLE_TYPE, EGL_OPENGL_ES3_BIT_KHR,
                    EGL14.EGL_RED_SIZE, 8,
                    EGL14.EGL_GREEN_SIZE, 8,
                    EGL14.EGL_BLUE_SIZE, 8,
                    EGL14.EGL_ALPHA_SIZE, 8,
                    EGL14.EGL_DEPTH_SIZE, 24,
                    EGL_RECORDABLE_ANDROID, 1,
                    EGL14.EGL_NONE
                )
                if (!EGL14.eglChooseConfig(eglDisplay, es3Attribs, 0, configs, 0, 1, numConfigs, 0) ||
                    numConfigs[0] == 0
                ) {
                    val fallbackAttribs = intArrayOf(
                        EGL14.EGL_RENDERABLE_TYPE, 4,
                        EGL14.EGL_RED_SIZE, 8,
                        EGL14.EGL_GREEN_SIZE, 8,
                        EGL14.EGL_BLUE_SIZE, 8,
                        EGL14.EGL_ALPHA_SIZE, 8,
                        EGL14.EGL_DEPTH_SIZE, 16,
                        EGL_RECORDABLE_ANDROID, 1,
                        EGL14.EGL_NONE
                    )
                    EGL14.eglChooseConfig(eglDisplay, fallbackAttribs, 0, configs, 0, 1, numConfigs, 0)
                }
                val eglConfig = configs[0] ?: throw IllegalStateException("No recordable EGLConfig found")

                val ctxAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE)
                val eglContext = EGL14.eglCreateContext(
                    eglDisplay,
                    eglConfig,
                    EGL14.EGL_NO_CONTEXT,
                    ctxAttribs,
                    0
                )
                check(eglContext != EGL14.EGL_NO_CONTEXT) { "Failed to create EGL3 context" }

                val surfaceAttribs = intArrayOf(EGL14.EGL_NONE)
                val eglSurface = EGL14.eglCreateWindowSurface(
                    eglDisplay,
                    eglConfig,
                    inputSurface,
                    surfaceAttribs,
                    0
                )
                check(eglSurface != EGL14.EGL_NO_SURFACE) { "Failed to create EGL window surface" }

                check(EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) {
                    "Failed to make EGL recording context current"
                }

                return EncoderSurfaceSession(
                    eglDisplay = eglDisplay,
                    eglContext = eglContext,
                    eglSurface = eglSurface,
                    inputSurface = inputSurface,
                    encoder = encoder,
                    muxer = muxer
                )
            }
        }
    }
}
