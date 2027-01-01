package com.example.engine

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.view.TextureView
import com.example.model.StudioUiState
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Live secondary OpenGL ES 3.0 feed rendered on a TextureView for the Camera Preview Popup.
 * Renders directly from the Scene Camera with VSync pacing, smooth camera interpolation,
 * and true aspect-ratio cropping with pure black bars.
 */
class GLTexturePreviewView(
    context: Context,
    private val stateProvider: () -> StudioUiState
) : TextureView(context), TextureView.SurfaceTextureListener {

    private var renderThread: PreviewRenderThread? = null

    init {
        isOpaque = true
        surfaceTextureListener = this
    }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        renderThread?.shutdown()
        renderThread = PreviewRenderThread(surface, width, height).also { it.start() }
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
        renderThread?.updateSize(width, height)
    }

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        renderThread?.shutdownAsync()
        renderThread = null
        // Return false so this thread owns SurfaceTexture release after EGL teardown (zero flicker, zero UI stall)
        return false
    }

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        renderThread?.setPaused(visibility != VISIBLE)
    }

    private inner class PreviewRenderThread(
        private val surfaceTexture: SurfaceTexture,
        @Volatile private var w: Int,
        @Volatile private var h: Int
    ) : Thread("CameraPreviewGL") {

        private val running = AtomicBoolean(true)
        private val paused = AtomicBoolean(false)
        private val cameraSmoother = CameraRigSmoother()

        fun updateSize(newW: Int, newH: Int) {
            w = newW.coerceAtLeast(1)
            h = newH.coerceAtLeast(1)
        }

        fun setPaused(shouldPause: Boolean) {
            paused.set(shouldPause)
        }

        fun shutdown() {
            running.set(false)
            interrupt()
            runCatching { join(200) }
        }

        fun shutdownAsync() {
            running.set(false)
            interrupt()
        }

        override fun run() {
            var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
            var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
            var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE
            val core = StudioGLCore(shadowSize = 512)

            try {
                eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
                val version = IntArray(2)
                EGL14.eglInitialize(eglDisplay, version, 0, version, 1)

                val attribs = intArrayOf(
                    EGL14.EGL_RENDERABLE_TYPE, 0x0040 /* EGL_OPENGL_ES3_BIT_KHR */,
                    EGL14.EGL_RED_SIZE, 8,
                    EGL14.EGL_GREEN_SIZE, 8,
                    EGL14.EGL_BLUE_SIZE, 8,
                    EGL14.EGL_ALPHA_SIZE, 8,
                    EGL14.EGL_DEPTH_SIZE, 24,
                    EGL14.EGL_NONE
                )
                val configs = arrayOfNulls<EGLConfig>(1)
                val num = IntArray(1)
                if (!EGL14.eglChooseConfig(eglDisplay, attribs, 0, configs, 0, 1, num, 0) || num[0] == 0) {
                    val fallback = intArrayOf(
                        EGL14.EGL_RENDERABLE_TYPE, 4,
                        EGL14.EGL_RED_SIZE, 8,
                        EGL14.EGL_GREEN_SIZE, 8,
                        EGL14.EGL_BLUE_SIZE, 8,
                        EGL14.EGL_ALPHA_SIZE, 8,
                        EGL14.EGL_DEPTH_SIZE, 16,
                        EGL14.EGL_NONE
                    )
                    EGL14.eglChooseConfig(eglDisplay, fallback, 0, configs, 0, 1, num, 0)
                }
                val cfg = configs[0] ?: return

                val ctxAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE)
                eglContext = EGL14.eglCreateContext(eglDisplay, cfg, EGL14.EGL_NO_CONTEXT, ctxAttribs, 0)
                val surfAttribs = intArrayOf(EGL14.EGL_NONE)
                eglSurface = EGL14.eglCreateWindowSurface(eglDisplay, cfg, surfaceTexture, surfAttribs, 0)

                if (!EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) return
                runCatching { EGL14.eglSwapInterval(eglDisplay, 1) }
                core.initGL()

                var lastFrameNs = System.nanoTime()

                while (running.get()) {
                    if (paused.get()) {
                        runCatching { sleep(80L) }
                        lastFrameNs = System.nanoTime()
                        continue
                    }
                    val frameStartNs = System.nanoTime()
                    val dtSec = ((frameStartNs - lastFrameNs) / 1_000_000_000.0).toFloat().coerceIn(0.001f, 0.05f)
                    lastFrameNs = frameStartNs

                    val state = stateProvider()
                    val curW = w.coerceAtLeast(1)
                    val curH = h.coerceAtLeast(1)
                    val targetRig = CameraMath.applyAnimation(
                        base = state.sceneCamera,
                        anim = state.cameraAnimation,
                        trackingTarget = state.combinedSelectionCenter(),
                        nowNs = frameStartNs
                    )
                    val smoothedRig = cameraSmoother.step(
                        target = targetRig,
                        dtSec = dtSec,
                        stiffness = if (state.cameraAnimation.isPlaying) 28f else 22f,
                        preserveExactContinuousAzimuth = state.cameraAnimation.isPlaying
                    )
                    val precomputedCam = CameraMath.compute(smoothedRig, state.effectiveAspectRatio())

                    core.renderFrame(
                        state = state,
                        surfaceW = curW,
                        surfaceH = curH,
                        isPreviewFeed = true,
                        activeGizmoHandle = GizmoHandle.NONE,
                        precomputedCam = precomputedCam,
                        nowNs = frameStartNs
                    )
                    EGL14.eglSwapBuffers(eglDisplay, eglSurface)

                    // Frame-pace popup preview (~30 FPS idle, ~45 FPS animating) so it never starves main viewport GPU
                    val targetFrameNs = if (state.cameraAnimation.isPlaying) 16_666_666L else 33_333_333L
                    val elapsedNs = System.nanoTime() - frameStartNs
                    val sleepMs = (targetFrameNs - elapsedNs) / 1_000_000L
                    if (sleepMs > 1L) {
                        runCatching { sleep(sleepMs) }
                    }
                }
            } catch (_: Throwable) {
                // Safe teardown on lifecycle exit
            } finally {
                runCatching { core.release() }
                if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
                    EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                    if (eglSurface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(eglDisplay, eglSurface)
                    if (eglContext != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(eglDisplay, eglContext)
                    EGL14.eglTerminate(eglDisplay)
                }
                runCatching { surfaceTexture.release() }
            }
        }
    }
}
