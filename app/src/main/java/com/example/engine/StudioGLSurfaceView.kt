package com.example.engine

import android.content.Context
import android.graphics.SurfaceTexture
import android.hardware.display.DisplayManager
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Choreographer
import android.view.Display
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.Surface
import android.view.TextureView
import com.example.model.ActiveSheet
import com.example.model.CameraControlTarget
import com.example.model.StudioUiState
import com.example.model.TransformTool
import com.example.model.Vec3
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.math.hypot
import kotlin.math.roundToInt

interface ViewportInteractionListener {
    fun onOrbitDelta(dAzimuth: Float, dElevation: Float)
    fun onPanDelta(dRight: Float, dUp: Float)
    fun onZoomFactor(scaleFactor: Float)
    fun onTapViewport(touchX: Float, touchY: Float, viewW: Float, viewH: Float, ray: Ray?)
    fun onDoubleTapResetView()
    fun onGizmoDragStart(handle: GizmoHandle) {}
    fun onGizmoDrag(handle: GizmoHandle, dX: Float, dY: Float, viewW: Float, viewH: Float, vpMatrix: FloatArray, camEye: Vec3)
    fun onGizmoDragEnd() {}
    fun onFpsSample(fps: Int, displayRefreshHz: Int)
}

/**
 * Hardware-composited OpenGL ES 3.0 Viewport backed by TextureView + EGL14.
 * Driven in exact Choreographer VSync lockstep matching the phone's real display refresh rate
 * (60/90/120/144/240Hz) with frame-rate-independent CameraRigSmoother interpolation.
 */
class StudioGLSurfaceView(
    context: Context,
    private val stateProvider: () -> StudioUiState,
    private val listener: ViewportInteractionListener
) : TextureView(context), TextureView.SurfaceTextureListener {

    private var renderThread: ViewportRenderThread? = null
    private var activeSurfaceTexture: SurfaceTexture? = null
    private var surfaceW = 1
    private var surfaceH = 1
    private val isPaused = AtomicBoolean(false)

    private val displayManager = context.getSystemService(DisplayManager::class.java)
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var activeDisplayHz: Int = 60

    @Volatile
    private var maxSupportedHz: Float = 60f

    @Volatile
    private var lastComputedCam: ComputedCamera? = null

    private var activeGizmoHandle = GizmoHandle.NONE
    private var lastTouchX = 0f
    private var lastTouchY = 0f
    private var downTouchX = 0f
    private var downTouchY = 0f
    private var hasMovedSignificantly = false
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat().coerceAtLeast(18f)
    private var lastPinchDist = 0f
    private var lastMidX = 0f
    private var lastMidY = 0f
    private var isMultiTouch = false
    private var justDoubleTapped = false

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit
        override fun onDisplayChanged(displayId: Int) {
            refreshDisplayMetrics()
        }
    }

    private val gestureDetector = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                // Only reset view on double-tap when the Hand Tool is enabled
                if (!stateProvider().handToolEnabled) {
                    return false
                }
                justDoubleTapped = true
                activeGizmoHandle = GizmoHandle.NONE
                listener.onDoubleTapResetView()
                return true
            }
        }
    )

    init {
        isOpaque = true
        surfaceTextureListener = this
        refreshDisplayMetrics()
    }

    private fun refreshDisplayMetrics() {
        runCatching {
            val d = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display ?: displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
            } else {
                displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
            } ?: return
            val mode = d.mode
            activeDisplayHz = mode.refreshRate.roundToInt().coerceIn(30, 240)
            val best = d.supportedModes
                .filter {
                    it.physicalWidth == mode.physicalWidth &&
                        it.physicalHeight == mode.physicalHeight
                }
                .maxByOrNull { it.refreshRate }
                ?: d.supportedModes.maxByOrNull { it.refreshRate }
            maxSupportedHz = (best?.refreshRate ?: mode.refreshRate).coerceIn(30f, 240f)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        displayManager?.registerDisplayListener(displayListener, mainHandler)
        refreshDisplayMetrics()
    }

    override fun onDetachedFromWindow() {
        displayManager?.unregisterDisplayListener(displayListener)
        super.onDetachedFromWindow()
    }

    fun onResume() {
        refreshDisplayMetrics()
        isPaused.set(false)
        renderThread?.setPaused(false)
        val tex = activeSurfaceTexture
        if (tex != null && renderThread == null) {
            renderThread = ViewportRenderThread(tex, surfaceW, surfaceH).also { it.start() }
        }
    }

    fun onPause() {
        isPaused.set(true)
        renderThread?.setPaused(true)
    }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        refreshDisplayMetrics()
        activeSurfaceTexture = surface
        surfaceW = width.coerceAtLeast(1)
        surfaceH = height.coerceAtLeast(1)
        renderThread?.shutdown()
        renderThread = ViewportRenderThread(surface, surfaceW, surfaceH).also {
            it.setPaused(isPaused.get())
            it.start()
        }
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
        surfaceW = width.coerceAtLeast(1)
        surfaceH = height.coerceAtLeast(1)
        renderThread?.updateSize(surfaceW, surfaceH)
    }

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        renderThread?.shutdown()
        renderThread = null
        activeSurfaceTexture = null
        return true
    }

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val state = stateProvider()
        if (state.cameraPreviewFullscreen) {
            return true
        }

        val action = event.actionMasked
        val count = event.pointerCount
        if (action == MotionEvent.ACTION_DOWN) {
            justDoubleTapped = false
        }

        gestureDetector.onTouchEvent(event)

        when (action) {
            MotionEvent.ACTION_DOWN -> {
                lastTouchX = event.x
                lastTouchY = event.y
                downTouchX = event.x
                downTouchY = event.y
                hasMovedSignificantly = false
                isMultiTouch = false

                val cam = lastComputedCam
                val lookingThroughSceneCam = state.cameraPreviewFullscreen || state.cameraControlTarget == CameraControlTarget.SCENE_CAMERA
                val camSelected = !lookingThroughSceneCam && state.sceneCameraSelected && state.renderSettings.showSceneCameraObject
                val gizmoCenter = if (camSelected) {
                    CameraMath.computeEye(
                        CameraMath.applyAnimation(state.sceneCamera, state.cameraAnimation, state.combinedSelectionCenter())
                    )
                } else {
                    state.combinedSelectionCenter()
                }
                val effectiveTool = if (camSelected && state.activeTool == TransformTool.SCALE) {
                    TransformTool.NONE
                } else {
                    state.activeTool
                }
                activeGizmoHandle = if (!state.handToolEnabled && !justDoubleTapped && cam != null && gizmoCenter != null && effectiveTool != TransformTool.NONE) {
                    val ray = Raycaster.screenToRay(event.x, event.y, width.toFloat(), height.toFloat(), cam.viewProjMatrix)
                    if (ray != null) {
                        Raycaster.hitTestGizmo(ray, gizmoCenter, cam.eye, effectiveTool)
                    } else GizmoHandle.NONE
                } else {
                    GizmoHandle.NONE
                }
                if (activeGizmoHandle != GizmoHandle.NONE) {
                    listener.onGizmoDragStart(activeGizmoHandle)
                }
                return true
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                if (count >= 2) {
                    isMultiTouch = true
                    if (activeGizmoHandle != GizmoHandle.NONE) {
                        listener.onGizmoDragEnd()
                        activeGizmoHandle = GizmoHandle.NONE
                    }
                    lastPinchDist = pinchDistance(event)
                    lastMidX = (event.getX(0) + event.getX(1)) * 0.5f
                    lastMidY = (event.getY(0) + event.getY(1)) * 0.5f
                }
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (justDoubleTapped) {
                    return true
                }
                if (count >= 2) {
                    isMultiTouch = true
                    val dist = pinchDistance(event)
                    val midX = (event.getX(0) + event.getX(1)) * 0.5f
                    val midY = (event.getY(0) + event.getY(1)) * 0.5f

                    if (dist > 2f) {
                        if (lastPinchDist > 2f) {
                            val ratio = lastPinchDist / dist
                            if (ratio.isFinite() && ratio > 0f) {
                                listener.onZoomFactor(ratio.coerceIn(0.35f, 2.8f))
                            }
                        }
                        lastPinchDist = dist
                    }
                    val dx = midX - lastMidX
                    val dy = midY - lastMidY
                    listener.onPanDelta(dx, dy)
                    lastMidX = midX
                    lastMidY = midY
                } else if (!isMultiTouch) {
                    if (!hasMovedSignificantly) {
                        if (hypot(event.x - downTouchX, event.y - downTouchY) > touchSlop) {
                            hasMovedSignificantly = true
                            // Re-anchor so crossing touch slop never produces a sudden jump
                            lastTouchX = event.x
                            lastTouchY = event.y
                        }
                        return true
                    }

                    val dx = event.x - lastTouchX
                    val dy = event.y - lastTouchY
                    if (activeGizmoHandle != GizmoHandle.NONE) {
                        val cam = lastComputedCam
                        if (cam != null) {
                            listener.onGizmoDrag(
                                activeGizmoHandle,
                                dx.coerceIn(-80f, 80f),
                                dy.coerceIn(-80f, 80f),
                                width.toFloat(),
                                height.toFloat(),
                                cam.viewProjMatrix,
                                cam.eye
                            )
                        }
                    } else if (state.handToolEnabled) {
                        listener.onPanDelta(dx, dy)
                    } else {
                        listener.onOrbitDelta(-dx * 0.34f, dy * 0.30f)
                    }
                    lastTouchX = event.x
                    lastTouchY = event.y
                }
                return true
            }

            MotionEvent.ACTION_POINTER_UP -> {
                lastPinchDist = 0f
                if (count <= 2) {
                    isMultiTouch = false
                    val remainIdx = if (event.actionIndex == 0) 1 else 0
                    if (remainIdx < count) {
                        lastTouchX = event.getX(remainIdx)
                        lastTouchY = event.getY(remainIdx)
                    }
                }
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                lastPinchDist = 0f
                if (!state.handToolEnabled && !justDoubleTapped && !isMultiTouch && !hasMovedSignificantly && activeGizmoHandle == GizmoHandle.NONE && action == MotionEvent.ACTION_UP) {
                    val cam = lastComputedCam
                    val ray = if (cam != null) {
                        Raycaster.screenToRay(event.x, event.y, width.toFloat(), height.toFloat(), cam.viewProjMatrix)
                    } else null
                    listener.onTapViewport(event.x, event.y, width.toFloat(), height.toFloat(), ray)
                }
                if (activeGizmoHandle != GizmoHandle.NONE) {
                    listener.onGizmoDragEnd()
                }
                justDoubleTapped = false
                activeGizmoHandle = GizmoHandle.NONE
                isMultiTouch = false
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun pinchDistance(e: MotionEvent): Float {
        if (e.pointerCount < 2) return 0f
        return hypot(e.getX(0) - e.getX(1), e.getY(0) - e.getY(1))
    }

    private inner class ViewportRenderThread(
        private val surfaceTexture: SurfaceTexture,
        @Volatile private var w: Int,
        @Volatile private var h: Int
    ) : Thread("StudioViewportGL") {

        private val running = AtomicBoolean(true)
        private val paused = AtomicBoolean(false)
        private val vsyncLock = ReentrantLock()
        private val vsyncCondition = vsyncLock.newCondition()
        private var vsyncPending = false
        private var vsyncTimestampNs = 0L
        private var choreographerActive = false
        private val cameraSmoother = CameraRigSmoother()

        private val frameCallback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                vsyncLock.withLock {
                    vsyncPending = true
                    vsyncTimestampNs = frameTimeNanos
                    vsyncCondition.signalAll()
                    if (running.get() && !paused.get()) {
                        Choreographer.getInstance().postFrameCallback(this)
                    } else {
                        choreographerActive = false
                    }
                }
            }
        }

        private fun ensureChoreographerScheduled() {
            mainHandler.post {
                vsyncLock.withLock {
                    if (running.get() && !paused.get() && !choreographerActive) {
                        choreographerActive = true
                        Choreographer.getInstance().postFrameCallback(frameCallback)
                    }
                }
            }
        }

        private fun stopChoreographer() {
            mainHandler.post {
                vsyncLock.withLock {
                    choreographerActive = false
                    runCatching { Choreographer.getInstance().removeFrameCallback(frameCallback) }
                }
            }
        }

        fun updateSize(newW: Int, newH: Int) {
            w = newW.coerceAtLeast(1)
            h = newH.coerceAtLeast(1)
        }

        fun setPaused(shouldPause: Boolean) {
            paused.set(shouldPause)
            vsyncLock.withLock { vsyncCondition.signalAll() }
            if (shouldPause) {
                stopChoreographer()
            } else {
                ensureChoreographerScheduled()
            }
        }

        fun shutdown() {
            running.set(false)
            stopChoreographer()
            vsyncLock.withLock { vsyncCondition.signalAll() }
            runCatching { join(500) }
        }

        private fun awaitNextVsync(): Long {
            vsyncLock.withLock {
                if (!vsyncPending && running.get() && !paused.get()) {
                    runCatching { vsyncCondition.await(34L, TimeUnit.MILLISECONDS) }
                }
                val ts = if (vsyncPending) vsyncTimestampNs else System.nanoTime()
                vsyncPending = false
                return ts
            }
        }

        override fun run() {
            var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
            var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
            var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE
            var frameRateSurface: Surface? = null
            val core = StudioGLCore(shadowSize = 1024)

            try {
                eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
                val version = IntArray(2)
                if (!EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) return

                val cfg = chooseEglConfig(eglDisplay) ?: return
                val ctxAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE)
                eglContext = EGL14.eglCreateContext(eglDisplay, cfg, EGL14.EGL_NO_CONTEXT, ctxAttribs, 0)
                if (eglContext == EGL14.EGL_NO_CONTEXT) return

                val surfAttribs = intArrayOf(EGL14.EGL_NONE)
                eglSurface = EGL14.eglCreateWindowSurface(eglDisplay, cfg, surfaceTexture, surfAttribs, 0)
                if (eglSurface == EGL14.EGL_NO_SURFACE) return

                if (!EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) return
                runCatching { EGL14.eglSwapInterval(eglDisplay, 1) }

                frameRateSurface = runCatching { Surface(surfaceTexture) }.getOrNull()
                core.initGL()

                var frameCount = 0
                var vsyncTick = 0L
                var fpsWindowStartNs = System.nanoTime()
                var lastFrameNs = fpsWindowStartNs
                var lastUnlockedSetting: Boolean? = null
                var lastControlTarget: CameraControlTarget? = null

                if (!paused.get()) {
                    ensureChoreographerScheduled()
                }

                while (running.get()) {
                    if (paused.get()) {
                        vsyncLock.withLock {
                            while (running.get() && paused.get()) {
                                runCatching { vsyncCondition.await(250L, TimeUnit.MILLISECONDS) }
                            }
                        }
                        val resetNs = System.nanoTime()
                        fpsWindowStartNs = resetNs
                        lastFrameNs = resetNs
                        frameCount = 0
                        continue
                    }

                    val vsyncNs = awaitNextVsync()
                    if (!running.get() || paused.get()) continue
                    vsyncTick++

                    val state = stateProvider()
                    // Pause background viewport rendering while Camera Preview Popup or Recording runs
                    // so GPU bandwidth & FPS stay fully dedicated to preview/encoding.
                    // (cameraPreviewFullscreen renders through this main surface, so it stays active.)
                    val suspendBgViewport = state.activeSheet == ActiveSheet.CAMERA_PREVIEW ||
                        state.recording.isRecording ||
                        state.recording.isFinalizing
                    if (suspendBgViewport) {
                        val nowBg = System.nanoTime()
                        fpsWindowStartNs = nowBg
                        lastFrameNs = nowBg
                        frameCount = 0
                        lastControlTarget = null
                        try { Thread.sleep(32L) } catch (_: InterruptedException) {}
                        continue
                    }
                    val unlocked = state.renderSettings.unlockedFps
                    if (lastUnlockedSetting != unlocked) {
                        lastUnlockedSetting = unlocked
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            val targetHz = if (unlocked) maxSupportedHz else 60f
                            runCatching {
                                frameRateSurface?.setFrameRate(
                                    targetHz,
                                    Surface.FRAME_RATE_COMPATIBILITY_FIXED_SOURCE,
                                    Surface.CHANGE_FRAME_RATE_ALWAYS
                                )
                            }
                        }
                    }

                    val displayHz = activeDisplayHz
                    if (!unlocked && displayHz > 75 && (vsyncTick and 1L) != 0L) {
                        continue
                    }

                    val nowNs = if (vsyncNs > 0L) vsyncNs else System.nanoTime()
                    val dtSec = ((nowNs - lastFrameNs) / 1_000_000_000.0).toFloat().coerceIn(0.001f, 0.05f)
                    lastFrameNs = nowNs

                    val curW = w.coerceAtLeast(1)
                    val curH = h.coerceAtLeast(1)
                    val useSceneCam = state.cameraPreviewFullscreen || state.cameraControlTarget == CameraControlTarget.SCENE_CAMERA
                    val renderTargetKey = if (useSceneCam) CameraControlTarget.SCENE_CAMERA else CameraControlTarget.VIEWPORT
                    val aspect = if (state.cameraPreviewFullscreen) {
                        state.effectiveAspectRatio()
                    } else {
                        curW.toFloat() / curH.toFloat()
                    }

                    val targetBase = if (useSceneCam) {
                        state.sceneCamera
                    } else {
                        state.editorCamera
                    }
                    val targetRig = CameraMath.applyAnimation(
                        base = targetBase,
                        anim = state.cameraAnimation,
                        trackingTarget = state.combinedSelectionCenter(),
                        nowNs = nowNs
                    )

                    val smoothedRig = if (lastControlTarget != renderTargetKey) {
                        lastControlTarget = renderTargetKey
                        cameraSmoother.snapTo(targetRig)
                    } else {
                        cameraSmoother.step(
                            target = targetRig,
                            dtSec = dtSec,
                            stiffness = if (state.cameraAnimation.isPlaying) 28f else 22f,
                            preserveExactContinuousAzimuth = state.cameraAnimation.isPlaying
                        )
                    }

                    val cam = CameraMath.compute(smoothedRig, aspect)
                    lastComputedCam = cam

                    core.renderFrame(
                        state = state,
                        surfaceW = curW,
                        surfaceH = curH,
                        isPreviewFeed = false,
                        activeGizmoHandle = activeGizmoHandle,
                        precomputedCam = cam,
                        nowNs = nowNs
                    )

                    EGL14.eglSwapBuffers(eglDisplay, eglSurface)

                    frameCount++
                    val sampleNowNs = System.nanoTime()
                    val elapsedNs = sampleNowNs - fpsWindowStartNs
                    if (elapsedNs >= 500_000_000L) {
                        val measuredFps = ((frameCount * 1_000_000_000.0) / elapsedNs)
                            .roundToInt()
                            .coerceAtLeast(1)
                        listener.onFpsSample(measuredFps, displayHz)
                        frameCount = 0
                        fpsWindowStartNs = sampleNowNs
                    }
                }
            } catch (_: Throwable) {
                // Safe teardown on lifecycle exit
            } finally {
                stopChoreographer()
                runCatching { core.release() }
                runCatching { frameRateSurface?.release() }
                if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
                    EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                    if (eglSurface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(eglDisplay, eglSurface)
                    if (eglContext != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(eglDisplay, eglContext)
                    EGL14.eglTerminate(eglDisplay)
                }
            }
        }

        private fun chooseEglConfig(display: EGLDisplay): EGLConfig? {
            val es3Flag = 0x0040 // EGL_OPENGL_ES3_BIT_KHR
            val msaaAttribs = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, es3Flag,
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_DEPTH_SIZE, 24,
                EGL14.EGL_SAMPLE_BUFFERS, 1,
                EGL14.EGL_SAMPLES, 4,
                EGL14.EGL_CONFIG_CAVEAT, EGL14.EGL_NONE,
                EGL14.EGL_NONE
            )
            val stdEs3Attribs = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, es3Flag,
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_DEPTH_SIZE, 24,
                EGL14.EGL_NONE
            )
            val fallbackAttribs = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, 4, // EGL_OPENGL_ES2_BIT
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_DEPTH_SIZE, 16,
                EGL14.EGL_NONE
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val num = IntArray(1)
            if (EGL14.eglChooseConfig(display, msaaAttribs, 0, configs, 0, 1, num, 0) && num[0] > 0 && configs[0] != null) {
                return configs[0]
            }
            if (EGL14.eglChooseConfig(display, stdEs3Attribs, 0, configs, 0, 1, num, 0) && num[0] > 0 && configs[0] != null) {
                return configs[0]
            }
            if (EGL14.eglChooseConfig(display, fallbackAttribs, 0, configs, 0, 1, num, 0) && num[0] > 0 && configs[0] != null) {
                return configs[0]
            }
            return null
        }
    }
}
