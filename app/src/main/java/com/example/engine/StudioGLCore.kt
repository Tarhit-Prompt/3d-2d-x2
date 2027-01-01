package com.example.engine

import android.graphics.Bitmap
import android.opengl.GLES30
import android.opengl.GLUtils
import android.opengl.Matrix
import com.example.model.ActiveSheet
import com.example.model.CameraControlTarget
import com.example.model.EnvironmentMode
import com.example.model.FollowCameraMode
import com.example.model.LightSettings
import com.example.model.NaturalSkyboxMode
import com.example.model.ObjectType
import com.example.model.SceneObject
import com.example.model.StudioUiState
import com.example.model.TransformTool
import com.example.model.Vec3
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

class StudioGLCore(private val shadowSize: Int = 2048) {

    private data class GpuMesh(
        val vbo: Int,
        val ebo: Int,
        val indexCount: Int
    )

    private class LitUniforms(prog: Int) {
        val uModel = GLES30.glGetUniformLocation(prog, "uModel")
        val uMVP = GLES30.glGetUniformLocation(prog, "uMVP")
        val uNormalMatrix = GLES30.glGetUniformLocation(prog, "uNormalMatrix")
        val uLightMVP = GLES30.glGetUniformLocation(prog, "uLightMVP")
        val uBaseColor = GLES30.glGetUniformLocation(prog, "uBaseColor")
        val uCameraPos = GLES30.glGetUniformLocation(prog, "uCameraPos")
        val uLightDir = GLES30.glGetUniformLocation(prog, "uLightDir")
        val uLightColor = GLES30.glGetUniformLocation(prog, "uLightColor")
        val uLightIntensity = GLES30.glGetUniformLocation(prog, "uLightIntensity")
        val uAmbientSky = GLES30.glGetUniformLocation(prog, "uAmbientSky")
        val uAmbientGround = GLES30.glGetUniformLocation(prog, "uAmbientGround")
        val uApplyFog = GLES30.glGetUniformLocation(prog, "uApplyFog")
        val uFogDensity = GLES30.glGetUniformLocation(prog, "uFogDensity")
        val uFogColor = GLES30.glGetUniformLocation(prog, "uFogColor")
        val uEnableShadows = GLES30.glGetUniformLocation(prog, "uEnableShadows")
        val uDoubleSided = GLES30.glGetUniformLocation(prog, "uDoubleSided")
        val uIsSelected = GLES30.glGetUniformLocation(prog, "uIsSelected")
        val uUnlitImage = GLES30.glGetUniformLocation(prog, "uUnlitImage")
        val uPremultiplied = GLES30.glGetUniformLocation(prog, "uPremultiplied")
        val uShadowMap = GLES30.glGetUniformLocation(prog, "uShadowMap")
        val uTexture = GLES30.glGetUniformLocation(prog, "uTexture")
        val uUseTexture = GLES30.glGetUniformLocation(prog, "uUseTexture")
    }

    private class SkyUniforms(prog: Int) {
        val uMVP = GLES30.glGetUniformLocation(prog, "uMVP")
        val uSunDir = GLES30.glGetUniformLocation(prog, "uSunDir")
        val uSkyboxMode = GLES30.glGetUniformLocation(prog, "uSkyboxMode")
        val uFogDensity = GLES30.glGetUniformLocation(prog, "uFogDensity")
        val uFogColor = GLES30.glGetUniformLocation(prog, "uFogColor")
    }

    private class GroundUniforms(prog: Int) {
        val uMVP = GLES30.glGetUniformLocation(prog, "uMVP")
        val uLightMVP = GLES30.glGetUniformLocation(prog, "uLightMVP")
        val uCameraPos = GLES30.glGetUniformLocation(prog, "uCameraPos")
        val uLightDir = GLES30.glGetUniformLocation(prog, "uLightDir")
        val uLightColor = GLES30.glGetUniformLocation(prog, "uLightColor")
        val uLightIntensity = GLES30.glGetUniformLocation(prog, "uLightIntensity")
        val uEnableShadows = GLES30.glGetUniformLocation(prog, "uEnableShadows")
        val uSkyboxMode = GLES30.glGetUniformLocation(prog, "uSkyboxMode")
        val uFogDensity = GLES30.glGetUniformLocation(prog, "uFogDensity")
        val uFogColor = GLES30.glGetUniformLocation(prog, "uFogColor")
        val uSkyAmbientColor = GLES30.glGetUniformLocation(prog, "uSkyAmbientColor")
        val uShadowMap = GLES30.glGetUniformLocation(prog, "uShadowMap")
        val uUseGroundTex = GLES30.glGetUniformLocation(prog, "uUseGroundTex")
        val uGroundTex = GLES30.glGetUniformLocation(prog, "uGroundTex")
        val uIsGrassGrid = GLES30.glGetUniformLocation(prog, "uIsGrassGrid")
    }

    private class DofUniforms(prog: Int) {
        val uSceneColor = GLES30.glGetUniformLocation(prog, "uSceneColor")
        val uSceneDepth = GLES30.glGetUniformLocation(prog, "uSceneDepth")
        val uResolution = GLES30.glGetUniformLocation(prog, "uResolution")
        val uNear = GLES30.glGetUniformLocation(prog, "uNear")
        val uFar = GLES30.glGetUniformLocation(prog, "uFar")
        val uFocusDist = GLES30.glGetUniformLocation(prog, "uFocusDist")
        val uApertureStrength = GLES30.glGetUniformLocation(prog, "uApertureStrength")
        val uMaxBlurPx = GLES30.glGetUniformLocation(prog, "uMaxBlurPx")
    }

    private var shadowProgram = 0
    private var threeDShadowProgram = 0
    private var tdsMvpLoc = -1
    private var tdsColorLoc = -1
    private var tdsUseTexLoc = -1
    private var tdsTexLoc = -1
    private var tdsHardnessLoc = -1
    private var tdsBlurLoc = -1
    private var tdsUvScaleLoc = -1
    private var tdsUvOffsetLoc = -1
    private var shadowBlurProgram = 0
    private var sbSourceLoc = -1
    private var sbDirLoc = -1
    private var sbSigmaLoc = -1
    private var sbPadLoc = -1
    private var sbExtractLoc = -1
    private var sbFboA = 0
    private var sbTexA = 0
    private var sbFboB = 0
    private var sbTexB = 0
    private var sbQuadVbo = 0
    private var lastAssetRegistryVersion = -1L
    private val maxBlurredShadowCache = 24
    private val blurredShadowCache = LinkedHashMap<String, Int>(16, 0.75f, true)
    private val blurredShadowTexKey = HashMap<String, String>()
    private val prevFboBuf = IntArray(1)
    private val prevViewportBuf = IntArray(4)
    private val tempShadowMat = FloatArray(16)
    private val tempShadowProj = FloatArray(16)
    private val tempShadowColor = FloatArray(4)
    private val bboxVerts = FloatArray(24 * 3) // 12 edges * 2 verts * xyz
    private val bboxColor = floatArrayOf(0.306f, 0.549f, 1.0f, 0.92f) // TZ accent blue #4E8CFF
    private val bboxBuffer: java.nio.FloatBuffer = java.nio.ByteBuffer
        .allocateDirect(24 * 3 * 4)
        .order(java.nio.ByteOrder.nativeOrder())
        .asFloatBuffer()
    private var bboxVbo = 0
    private val tempBboxCorners = FloatArray(8 * 3)
    private val tempBboxXs = FloatArray(2)
    private val tempBboxYs = FloatArray(2)
    private val tempBboxZs = FloatArray(2)
    private val bboxEdges = intArrayOf(
        0, 1, 2, 3, 4, 5, 6, 7,
        0, 2, 1, 3, 4, 6, 5, 7,
        0, 4, 1, 5, 2, 6, 3, 7
    )
    private val tempSingleId = IntArray(1)
    private val tempBboxCornerIn = FloatArray(4)
    private val tempBboxCornerOut = FloatArray(4)
    private var shadowLightMvpLoc = -1
    private var litProgram = 0
    private var litUniforms: LitUniforms? = null
    private var gridProgram = 0
    private var gridMvpLoc = -1
    private var gridCamLoc = -1
    private var gizmoProgram = 0
    private var gizmoMvpLoc = -1
    private var gizmoColorLoc = -1
    private var spaceBgProgram = 0

    private var skyProgram = 0
    private var skyUniforms: SkyUniforms? = null
    private var naturalGroundProgram = 0
    private var groundUniforms: GroundUniforms? = null
    private var dofProgram = 0
    private var dofUniforms: DofUniforms? = null

    private var shadowFbo = 0
    private var shadowDepthTex = 0
    private var lastShadowCacheKey: Int = 0
    private var shadowMapValid: Boolean = false

    private var dofFbo = 0
    private var dofColorTex = 0
    private var dofDepthTex = 0
    private var dofFboW = 0
    private var dofFboH = 0

    private var gridVbo = 0
    private var dynamicLineVbo = 0
    private var ringVbo = 0
    private var spaceQuadVbo = 0
    private var ringVertexCount = 0
    private var maxAnisotropy = 1f

    private val gpuMeshes = HashMap<String, GpuMesh>()
    private val gpuTextures = HashMap<String, Int>()
    private val gpuTexturePremultiplied = HashMap<String, Boolean>()
    private val frustumEdges = intArrayOf(
        0, 1, 0, 2, 0, 3, 0, 4,
        1, 2, 2, 3, 3, 4, 4, 1
    )

    // Reusable pre-allocated math & GL buffers (zero per-frame heap churn)
    private val tempMvp = FloatArray(16)
    private val tempModel = FloatArray(16)
    private val tempLightMvp = FloatArray(16)
    private val tempLightVP = FloatArray(16)
    private val tempLightView = FloatArray(16)
    private val tempLightProj = FloatArray(16)
    private val tempIdentity = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }
    private val tempSkyModel = FloatArray(16)
    private val tempCamWorld = FloatArray(16)
    private val tempLookAt = FloatArray(16)
    private val tempOuterM = FloatArray(16)
    private val tempInv = FloatArray(16)
    private val tempNormalMat = FloatArray(9)
    private val tempBaseColor = FloatArray(4)

    private val frustumLocalCorners = arrayOf(
        floatArrayOf(0f, 0f, 0f, 1f),
        floatArrayOf(0f, 0f, 0f, 1f),
        floatArrayOf(0f, 0f, 0f, 1f),
        floatArrayOf(0f, 0f, 0f, 1f),
        floatArrayOf(0f, 0f, 0f, 1f)
    )
    private val frustumWorldCorners = Array(5) { FloatArray(4) }
    private val reusableLineVerts = FloatArray(64)
    private val reusableLineBuf: FloatBuffer = ByteBuffer
        .allocateDirect(64 * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()

    private val visibleOpaque = ArrayList<SceneObject>(32)
    private val visibleTransparent = ArrayList<SceneObject>(16)

    // Pre-allocated color constants
    private val studioDefaultLightColor = floatArrayOf(1.0f, 0.98f, 0.95f)
    private val customEnvBaseColor = floatArrayOf(0.86f, 0.86f, 0.88f, 1f)
    private val camRigBaseColor = floatArrayOf(0.77f, 0.78f, 0.80f, 1f)
    private val frustumLineColor = floatArrayOf(0.82f, 0.84f, 0.88f, 0.55f)
    private val lightRayLineColor = floatArrayOf(0.91f, 0.91f, 0.93f, 0.85f)
    private val lightRayBulbColor = floatArrayOf(0.95f, 0.95f, 0.96f, 1f)

    private val gizmoRedActive = floatArrayOf(1f, 0.45f, 0.45f, 1f)
    private val gizmoRedNormal = floatArrayOf(0.898f, 0.282f, 0.302f, 1f)
    private val gizmoGreenActive = floatArrayOf(0.55f, 1f, 0.68f, 1f)
    private val gizmoGreenNormal = floatArrayOf(0.290f, 0.871f, 0.502f, 1f)
    private val gizmoBlueActive = floatArrayOf(0.52f, 0.74f, 1f, 1f)
    private val gizmoBlueNormal = floatArrayOf(0.310f, 0.490f, 0.953f, 1f)
    private val gizmoNeutralActive = floatArrayOf(0.95f, 0.95f, 0.96f, 1f)
    private val gizmoNeutralNormal = floatArrayOf(0.77f, 0.78f, 0.80f, 0.95f)

    private data class AtmosphereColors(
        val skyboxIndex: Int,
        val fogColor: FloatArray,
        val ambientSky: FloatArray,
        val ambientGround: FloatArray,
        val autoLightColor: FloatArray,
        val autoLightIntensity: Float
    )

    private val atmosDaylight = AtmosphereColors(
        skyboxIndex = 0,
        fogColor = floatArrayOf(0.70f, 0.84f, 0.95f),
        ambientSky = floatArrayOf(0.56f, 0.74f, 0.94f),
        ambientGround = floatArrayOf(0.25f, 0.34f, 0.22f),
        autoLightColor = floatArrayOf(1.0f, 0.98f, 0.95f),
        autoLightIntensity = 1.25f
    )
    private val atmosSunset = AtmosphereColors(
        skyboxIndex = 1,
        fogColor = floatArrayOf(0.94f, 0.54f, 0.30f),
        ambientSky = floatArrayOf(0.76f, 0.48f, 0.46f),
        ambientGround = floatArrayOf(0.24f, 0.16f, 0.12f),
        autoLightColor = floatArrayOf(1.0f, 0.72f, 0.44f),
        autoLightIntensity = 1.18f
    )
    private val atmosOvercast = AtmosphereColors(
        skyboxIndex = 2,
        fogColor = floatArrayOf(0.68f, 0.73f, 0.77f),
        ambientSky = floatArrayOf(0.62f, 0.67f, 0.72f),
        ambientGround = floatArrayOf(0.22f, 0.27f, 0.21f),
        autoLightColor = floatArrayOf(0.88f, 0.91f, 0.95f),
        autoLightIntensity = 0.95f
    )
    private val atmosMidnight = AtmosphereColors(
        skyboxIndex = 3,
        fogColor = floatArrayOf(0.09f, 0.14f, 0.24f),
        ambientSky = floatArrayOf(0.18f, 0.26f, 0.44f),
        ambientGround = floatArrayOf(0.07f, 0.11f, 0.12f),
        autoLightColor = floatArrayOf(0.58f, 0.72f, 0.96f),
        autoLightIntensity = 0.68f
    )

    fun initGL() {
        shadowProgram = StudioShaders.linkProgram(StudioShaders.SHADOW_VERTEX, StudioShaders.SHADOW_FRAGMENT)
        shadowLightMvpLoc = GLES30.glGetUniformLocation(shadowProgram, "uLightMVP")

        threeDShadowProgram = StudioShaders.linkProgram(StudioShaders.THREE_D_SHADOW_VERTEX, StudioShaders.THREE_D_SHADOW_FRAGMENT)
        tdsMvpLoc = GLES30.glGetUniformLocation(threeDShadowProgram, "uMVP")
        tdsColorLoc = GLES30.glGetUniformLocation(threeDShadowProgram, "uShadowColor")
        tdsUseTexLoc = GLES30.glGetUniformLocation(threeDShadowProgram, "uUseTexture")
        tdsTexLoc = GLES30.glGetUniformLocation(threeDShadowProgram, "uTexture")
        tdsHardnessLoc = GLES30.glGetUniformLocation(threeDShadowProgram, "uHardness")
        tdsBlurLoc = GLES30.glGetUniformLocation(threeDShadowProgram, "uBlur")
        tdsUvScaleLoc = GLES30.glGetUniformLocation(threeDShadowProgram, "uUvScale")
        tdsUvOffsetLoc = GLES30.glGetUniformLocation(threeDShadowProgram, "uUvOffset")
        shadowBlurProgram = StudioShaders.linkProgram(StudioShaders.SHADOW_BLUR_VERTEX, StudioShaders.SHADOW_BLUR_FRAGMENT)
        sbSourceLoc = GLES30.glGetUniformLocation(shadowBlurProgram, "uSource")
        sbDirLoc = GLES30.glGetUniformLocation(shadowBlurProgram, "uDirection")
        sbSigmaLoc = GLES30.glGetUniformLocation(shadowBlurProgram, "uSigma")
        sbPadLoc = GLES30.glGetUniformLocation(shadowBlurProgram, "uPad")
        sbExtractLoc = GLES30.glGetUniformLocation(shadowBlurProgram, "uExtractAlpha")
        sbFboA = 0; sbTexA = 0; sbFboB = 0; sbTexB = 0; sbQuadVbo = 0
        blurredShadowCache.clear()
        blurredShadowTexKey.clear()
        lastAssetRegistryVersion = -1L

        litProgram = StudioShaders.linkProgram(StudioShaders.LIT_VERTEX, StudioShaders.LIT_FRAGMENT)
        litUniforms = LitUniforms(litProgram)

        gridProgram = StudioShaders.linkProgram(StudioShaders.GRID_VERTEX, StudioShaders.GRID_FRAGMENT)
        gridMvpLoc = GLES30.glGetUniformLocation(gridProgram, "uMVP")
        gridCamLoc = GLES30.glGetUniformLocation(gridProgram, "uCameraPos")

        gizmoProgram = StudioShaders.linkProgram(StudioShaders.GIZMO_VERTEX, StudioShaders.GIZMO_FRAGMENT)
        gizmoMvpLoc = GLES30.glGetUniformLocation(gizmoProgram, "uMVP")
        gizmoColorLoc = GLES30.glGetUniformLocation(gizmoProgram, "uColor")

        spaceBgProgram = StudioShaders.linkProgram(StudioShaders.SPACE_BG_VERTEX, StudioShaders.SPACE_BG_FRAGMENT)

        skyProgram = 0
        skyUniforms = null
        naturalGroundProgram = 0
        groundUniforms = null
        dofProgram = 0
        dofUniforms = null
        shadowFbo = 0
        shadowDepthTex = 0

        val exts = GLES30.glGetString(GLES30.GL_EXTENSIONS) ?: ""
        if (exts.contains("GL_EXT_texture_filter_anisotropic")) {
            val maxAniso = FloatArray(1)
            GLES30.glGetFloatv(0x84FF /* GL_MAX_TEXTURE_MAX_ANISOTROPY_EXT */, maxAniso, 0)
            maxAnisotropy = maxAniso[0].coerceIn(1f, 16f)
        }

        initStaticBuffers()
        dofFbo = 0
        dofColorTex = 0
        dofDepthTex = 0
        dofFboW = 0
        dofFboH = 0
        gpuMeshes.clear()
        gpuTextures.clear()
        gpuTexturePremultiplied.clear()
    }

    private fun ensureShadowFbo(): Boolean {
        if (shadowFbo != 0) return true
        initShadowFbo()
        return shadowFbo != 0
    }

    private fun ensureSkyUniforms(): SkyUniforms {
        val current = skyUniforms
        if (skyProgram != 0 && current != null) return current
        skyProgram = StudioShaders.linkProgram(StudioShaders.SKY_VERTEX, StudioShaders.SKY_FRAGMENT)
        return SkyUniforms(skyProgram).also { skyUniforms = it }
    }

    private fun ensureGroundUniforms(): GroundUniforms {
        val current = groundUniforms
        if (naturalGroundProgram != 0 && current != null) return current
        naturalGroundProgram = StudioShaders.linkProgram(StudioShaders.NATURAL_GROUND_VERTEX, StudioShaders.NATURAL_GROUND_FRAGMENT)
        return GroundUniforms(naturalGroundProgram).also { groundUniforms = it }
    }

    private fun ensureDofUniforms(): DofUniforms {
        val current = dofUniforms
        if (dofProgram != 0 && current != null) return current
        dofProgram = StudioShaders.linkProgram(StudioShaders.DOF_BOKEH_VERTEX, StudioShaders.DOF_BOKEH_FRAGMENT)
        return DofUniforms(dofProgram).also { dofUniforms = it }
    }

    private fun initShadowFbo() {
        val fbos = IntArray(1)
        val texs = IntArray(1)
        GLES30.glGenFramebuffers(1, fbos, 0)
        GLES30.glGenTextures(1, texs, 0)
        shadowFbo = fbos[0]
        shadowDepthTex = texs[0]

        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, shadowDepthTex)
        GLES30.glTexImage2D(
            GLES30.GL_TEXTURE_2D, 0, GLES30.GL_DEPTH_COMPONENT24,
            shadowSize, shadowSize, 0,
            GLES30.GL_DEPTH_COMPONENT, GLES30.GL_UNSIGNED_INT, null
        )
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, shadowFbo)
        GLES30.glFramebufferTexture2D(
            GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT,
            GLES30.GL_TEXTURE_2D, shadowDepthTex, 0
        )
        GLES30.glDrawBuffers(1, intArrayOf(GLES30.GL_NONE), 0)
        GLES30.glReadBuffer(GLES30.GL_NONE)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
    }

    private fun initStaticBuffers() {
        val g = 34f
        val gridVerts = floatArrayOf(
            -g, 0f, g,
            g, 0f, g,
            g, 0f, -g,
            -g, 0f, g,
            g, 0f, -g,
            -g, 0f, -g
        )
        val vbos = IntArray(4)
        GLES30.glGenBuffers(4, vbos, 0)
        gridVbo = vbos[0]
        dynamicLineVbo = vbos[1]
        spaceQuadVbo = vbos[2]
        ringVbo = vbos[3]

        val fb = ByteBuffer.allocateDirect(gridVerts.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        fb.put(gridVerts).position(0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, gridVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, gridVerts.size * 4, fb, GLES30.GL_STATIC_DRAW)

        // Pre-allocate dynamic line VBO storage once (avoids per-frame buffer reallocation)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, dynamicLineVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, 64 * 4, null, GLES30.GL_STREAM_DRAW)

        val spaceQuadVerts = floatArrayOf(
            -1f, -1f,
            1f, -1f,
            1f, 1f,
            -1f, -1f,
            1f, 1f,
            -1f, 1f
        )
        val sqFb = ByteBuffer.allocateDirect(spaceQuadVerts.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        sqFb.put(spaceQuadVerts).position(0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, spaceQuadVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, spaceQuadVerts.size * 4, sqFb, GLES30.GL_STATIC_DRAW)

        // Upload unit circle ring points once to dedicated static VBO
        val segs = 72
        ringVertexCount = segs
        val ringData = FloatArray(segs * 3)
        for (i in 0 until segs) {
            val a = (i.toFloat() / segs) * (2f * PI.toFloat())
            ringData[i * 3] = cos(a)
            ringData[i * 3 + 1] = sin(a)
            ringData[i * 3 + 2] = 0f
        }
        val ringBuf = ByteBuffer.allocateDirect(ringData.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(ringData).position(0)
        }
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, ringVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, ringData.size * 4, ringBuf, GLES30.GL_STATIC_DRAW)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
    }

    private fun resolveAtmosphere(state: StudioUiState): AtmosphereColors {
        return when (state.naturalSkyboxMode) {
            NaturalSkyboxMode.SUNSET -> atmosSunset
            NaturalSkyboxMode.OVERCAST -> atmosOvercast
            NaturalSkyboxMode.MIDNIGHT -> atmosMidnight
            NaturalSkyboxMode.DAYLIGHT -> atmosDaylight
        }
    }

    fun renderFrame(
        state: StudioUiState,
        surfaceW: Int,
        surfaceH: Int,
        isPreviewFeed: Boolean,
        activeGizmoHandle: GizmoHandle,
        precomputedCam: ComputedCamera? = null,
        nowNs: Long = 0L
    ) {
        if (surfaceW <= 0 || surfaceH <= 0) return

        val isNatural = state.environmentMode == EnvironmentMode.NATURAL || state.environmentMode == EnvironmentMode.GRASS_GRID
        val atmos = resolveAtmosphere(state)
        val fogDensity = if (isNatural) state.fogDensity.coerceIn(0f, 1f) else 0f

        val lightDir = computeLightDir(state.lightSettings)
        val lightColor = if (state.lightSettings.autoMode) {
            if (isNatural) atmos.autoLightColor else studioDefaultLightColor
        } else {
            state.lightSettings.computeRgb()
        }
        val lightIntensity = if (state.lightSettings.autoMode) {
            if (isNatural) atmos.autoLightIntensity else 1.25f
        } else {
            state.lightSettings.intensity
        }

        // Always clear scissor state before shadow pass and main viewport calculations
        GLES30.glDisable(GLES30.GL_SCISSOR_TEST)

        val lookingThroughSceneCam = isPreviewFeed || state.cameraPreviewFullscreen ||
            state.cameraControlTarget == CameraControlTarget.SCENE_CAMERA
        val cropMode = isPreviewFeed || state.cameraPreviewFullscreen
        val vpX: Int
        val vpY: Int
        val vpW: Int
        val vpH: Int
        val renderAspect: Float

        if (cropMode) {
            val targetRatio = state.effectiveAspectRatio()
            val surfaceAspect = surfaceW.toFloat() / surfaceH.toFloat()
            if (surfaceAspect > targetRatio) {
                vpH = surfaceH
                vpW = (surfaceH * targetRatio).roundToInt().coerceIn(1, surfaceW)
                vpX = (surfaceW - vpW) / 2
                vpY = 0
            } else {
                vpW = surfaceW
                vpH = (surfaceW / targetRatio).roundToInt().coerceIn(1, surfaceH)
                vpX = 0
                vpY = (surfaceH - vpH) / 2
            }
            renderAspect = targetRatio
        } else {
            vpX = 0; vpY = 0; vpW = surfaceW; vpH = surfaceH
            renderAspect = surfaceW.toFloat() / surfaceH.toFloat()
        }

        if (AssetRegistry.version != lastAssetRegistryVersion) {
            pruneUnusedGpuResources()
            lastAssetRegistryVersion = AssetRegistry.version
        }
        val trackingTarget = state.combinedSelectionCenter()
        val cam = if (precomputedCam != null) {
            precomputedCam
        } else {
            val effectiveRig = if (lookingThroughSceneCam) {
                CameraMath.applyAnimation(state.sceneCamera, state.cameraAnimation, trackingTarget, nowNs)
            } else {
                CameraMath.applyAnimation(state.editorCamera, state.cameraAnimation, trackingTarget, nowNs)
            }
            CameraMath.compute(effectiveRig, renderAspect)
        }
        val effectiveRig = cam.rig

        val lDist = state.lightSettings.distance.coerceIn(6f, 30f)
        Matrix.setLookAtM(
            tempLightView, 0,
            lightDir.x * lDist, lightDir.y * lDist, lightDir.z * lDist,
            0f, 0f, 0f,
            0f, 1f, 0f
        )
        Matrix.orthoM(tempLightProj, 0, -10f, 10f, -10f, 10f, 0.5f, 42f)
        Matrix.multiplyMM(tempLightVP, 0, tempLightProj, 0, tempLightView, 0)

        if (state.renderSettings.object3dShadows) {
            val shadowKey = computeShadowCacheKey(state, lightDir, lDist, cam)
            if (!shadowMapValid || shadowKey != lastShadowCacheKey) {
                renderShadowPass(state, tempLightVP, cam)
                lastShadowCacheKey = shadowKey
                shadowMapValid = true
            }
        } else {
            shadowMapValid = false
        }

        val dofTargetW = (vpW / 2).coerceAtLeast(1)
        val dofTargetH = (vpH / 2).coerceAtLeast(1)
        val useDof = effectiveRig.dofEnabled && ensureDofFbo(dofTargetW, dofTargetH)

        if (cropMode && !useDof) {
            GLES30.glDisable(GLES30.GL_SCISSOR_TEST)
            GLES30.glViewport(0, 0, surfaceW, surfaceH)
            GLES30.glClearColor(0f, 0f, 0f, 1f)
            GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

            GLES30.glEnable(GLES30.GL_SCISSOR_TEST)
            GLES30.glScissor(vpX, vpY, vpW, vpH)
        }

        if (useDof) {
            GLES30.glDisable(GLES30.GL_SCISSOR_TEST)
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, dofFbo)
            GLES30.glViewport(0, 0, dofTargetW, dofTargetH)
        } else {
            GLES30.glViewport(vpX, vpY, vpW, vpH)
        }

        if (isNatural) {
            GLES30.glClearColor(atmos.fogColor[0], atmos.fogColor[1], atmos.fogColor[2], 1f)
        } else {
            GLES30.glClearColor(0.0745f, 0.0745f, 0.0863f, 1f)
        }
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        if (!isNatural) {
            drawSpaceBackground()
        }

        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthFunc(GLES30.GL_LEQUAL)

        if (isNatural) {
            drawSkyDome(cam, lightDir, atmos.skyboxIndex, fogDensity, atmos.fogColor)
            drawNaturalGround(
                cam = cam,
                lightVP = tempLightVP,
                lightDir = lightDir,
                lightColor = lightColor,
                lightIntensity = lightIntensity,
                enableShadows = state.renderSettings.object3dShadows,
                atmos = atmos,
                fogDensity = fogDensity,
                isGrassGrid = state.environmentMode == EnvironmentMode.GRASS_GRID
            )
            if (state.grassQuantity > 0.01f && AssetRegistry.grassParts.isNotEmpty()) {
                drawScatteredGrass(
                    cam = cam,
                    lightVP = tempLightVP,
                    lightDir = lightDir,
                    lightColor = lightColor,
                    lightIntensity = lightIntensity,
                    atmos = atmos,
                    fogDensity = fogDensity,
                    quantity = state.grassQuantity
                )
            }
        } else if (state.environmentMode == EnvironmentMode.CUSTOM_MODEL && state.customEnvironmentMeshKey != null) {
            val envMesh = AssetRegistry.meshes[state.customEnvironmentMeshKey]
            if (envMesh != null) {
                drawMeshObject(
                    meshKey = state.customEnvironmentMeshKey,
                    mesh = envMesh,
                    modelMatrix = tempIdentity,
                    cam = cam,
                    lightVP = tempLightVP,
                    lightDir = lightDir,
                    lightColor = lightColor,
                    lightIntensity = lightIntensity,
                    baseColor = customEnvBaseColor,
                    textureKey = envMesh.textureKey,
                    enableShadows = state.renderSettings.object3dShadows,
                    doubleSided = false,
                    isSelected = false,
                    unlitImage = false,
                    isNatural = false,
                    atmos = atmos,
                    fogDensity = 0f
                )
            }
        }

        // Partition visible objects without heap allocations
        visibleOpaque.clear()
        visibleTransparent.clear()
        for (i in 0 until state.objects.size) {
            val obj = state.objects[i]
            if (!state.isEffectivelyVisible(obj) || obj.opacity <= 0.01f) continue
            if (obj.opacity >= 0.999f && obj.type != ObjectType.IMAGE_2D) {
                visibleOpaque.add(obj)
            } else {
                visibleTransparent.add(obj)
            }
        }

        // Render per-object 3D Shadows (TZ Photo Editor 3D Shadow tool ported into OpenGL 3D space)
        for (i in 0 until state.objects.size) {
            val obj = state.objects[i]
            if (!state.isEffectivelyVisible(obj) || !obj.threeDShadow.enabled || obj.threeDShadow.opacity <= 0.01f || obj.opacity <= 0.01f) continue
            drawThreeDShadowForObject(obj, cam, isNatural)
        }

        for (i in 0 until visibleOpaque.size) {
            drawSceneObjectItem(visibleOpaque[i], state, cam, lightDir, lightColor, lightIntensity, cropMode, isNatural, atmos, fogDensity)
        }
        for (i in 0 until visibleTransparent.size) {
            drawSceneObjectItem(visibleTransparent[i], state, cam, lightDir, lightColor, lightIntensity, cropMode, isNatural, atmos, fogDensity)
        }

        if (!lookingThroughSceneCam && state.renderSettings.showSceneCameraObject) {
            drawSceneCameraVisual(state, cam, tempLightVP, lightDir, lightColor, lightIntensity, atmos, fogDensity, nowNs)
        }

        if (state.renderSettings.showGrid && !isNatural) {
            drawInfiniteGrid(cam)
        }

        if (useDof) {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
            if (cropMode) {
                GLES30.glDisable(GLES30.GL_SCISSOR_TEST)
                GLES30.glViewport(0, 0, surfaceW, surfaceH)
                GLES30.glClearColor(0f, 0f, 0f, 1f)
                GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
                GLES30.glEnable(GLES30.GL_SCISSOR_TEST)
                GLES30.glScissor(vpX, vpY, vpW, vpH)
            }
            GLES30.glViewport(vpX, vpY, vpW, vpH)
            val resolvedFocusDist = when {
                effectiveRig.focusDistance > 0.05f -> effectiveRig.focusDistance
                trackingTarget != null -> {
                    val dx = cam.eye.x - trackingTarget.x
                    val dy = cam.eye.y - trackingTarget.y
                    val dz = cam.eye.z - trackingTarget.z
                    max(0.5f, sqrt(dx * dx + dy * dy + dz * dz))
                }
                else -> effectiveRig.distance
            }
            drawDofComposite(
                vpW = vpW,
                vpH = vpH,
                focusDistance = resolvedFocusDist,
                apertureFStop = effectiveRig.apertureFStop
            )
        }

        if (!cropMode) {
            val camSelected = !lookingThroughSceneCam && state.sceneCameraSelected && state.renderSettings.showSceneCameraObject
            val gizmoCenter = if (camSelected) {
                CameraMath.computeEye(CameraMath.applyAnimation(state.sceneCamera, state.cameraAnimation, trackingTarget, nowNs))
            } else {
                trackingTarget
            }
            val effectiveTool = if (camSelected && state.activeTool == TransformTool.SCALE) {
                TransformTool.NONE
            } else {
                state.activeTool
            }
            // TZ-style crisp blue wireframe selection Bounding Box around selected 2D/3D objects
            for (i in 0 until state.objects.size) {
                val obj = state.objects[i]
                if (obj.id in state.selectedIds && state.isEffectivelyVisible(obj)) {
                    drawSelectionBoundingBox(obj, cam)
                }
            }
            if (gizmoCenter != null && effectiveTool != TransformTool.NONE) {
                drawTransformGizmo(gizmoCenter, cam, effectiveTool, activeGizmoHandle)
            }
            if (state.activeSheet == ActiveSheet.LIGHT && !state.lightSettings.autoMode) {
                drawLightDirectionRay(lightDir, state.lightSettings.distance, cam)
            }
        }

        if (cropMode) {
            GLES30.glDisable(GLES30.GL_SCISSOR_TEST)
        }
    }

    private fun ensureShadowBlurResources(): Boolean {
        if (sbFboA != 0 && sbFboB != 0 && sbTexA != 0 && sbTexB != 0 && sbQuadVbo != 0) return true
        val size = 256
        val fbos = IntArray(2)
        val texs = IntArray(2)
        GLES30.glGenFramebuffers(2, fbos, 0)
        GLES30.glGenTextures(2, texs, 0)
        for (i in 0 until 2) {
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texs[i])
            GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA, size, size, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fbos[i])
            GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, texs[i], 0)
        }
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        sbFboA = fbos[0]; sbTexA = texs[0]
        sbFboB = fbos[1]; sbTexB = texs[1]

        val quad = floatArrayOf(
            // x, y, u, v
            -1f, -1f, 0f, 0f,
             1f, -1f, 1f, 0f,
            -1f,  1f, 0f, 1f,
             1f,  1f, 1f, 1f
        )
        val buf = java.nio.ByteBuffer.allocateDirect(quad.size * 4)
            .order(java.nio.ByteOrder.nativeOrder()).asFloatBuffer()
        buf.put(quad).position(0)
        val vbos = IntArray(1)
        GLES30.glGenBuffers(1, vbos, 0)
        sbQuadVbo = vbos[0]
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, sbQuadVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, quad.size * 4, buf, GLES30.GL_STATIC_DRAW)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        return true
    }

    private fun getBlurredShadowTexture(srcTexId: Int, texKey: String, blurNorm: Float, hardnessNorm: Float, pad: Float): Int {
        if (shadowBlurProgram == 0 || !ensureShadowBlurResources()) return srcTexId
        val sigma = (blurNorm * 14.5f * (1f - hardnessNorm * 0.72f)).coerceIn(0f, 14.5f)
        val cacheKey = "${texKey}_${(sigma * 10f).toInt()}_${(pad * 100f).toInt()}"
        blurredShadowCache[cacheKey]?.let { return it }

        val size = 256
        // Reuse existing texture if cache is full (LRU eviction) to keep VRAM strictly bounded
        val outTexId: Int
        if (blurredShadowCache.size >= maxBlurredShadowCache) {
            val lru = blurredShadowCache.entries.iterator().next()
            outTexId = lru.value
            blurredShadowTexKey.remove(lru.key)
            blurredShadowCache.remove(lru.key)
        } else {
            val texs = IntArray(1)
            GLES30.glGenTextures(1, texs, 0)
            outTexId = texs[0]
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, outTexId)
            GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA, size, size, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        }

        GLES30.glGetIntegerv(GLES30.GL_FRAMEBUFFER_BINDING, prevFboBuf, 0)
        GLES30.glGetIntegerv(GLES30.GL_VIEWPORT, prevViewportBuf, 0)

        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glViewport(0, 0, size, size)
        GLES30.glUseProgram(shadowBlurProgram)
        GLES30.glUniform1f(sbSigmaLoc, sigma)
        GLES30.glUniform1f(sbPadLoc, pad)
        GLES30.glUniform1i(sbSourceLoc, 0)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, sbQuadVbo)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 4 * 4, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, 4 * 4, 2 * 4)

        // Pass 1: Extract padded alpha & horizontal Gaussian blur -> sbFboA
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, sbFboA)
        GLES30.glClearColor(0f, 0f, 0f, 0f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, srcTexId)
        GLES30.glUniform1i(sbExtractLoc, 1)
        GLES30.glUniform2f(sbDirLoc, 1f / size.toFloat(), 0f)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)

        // Pass 2: Vertical Gaussian blur -> dedicated cached output texture via sbFboB
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, sbFboB)
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, outTexId, 0)
        GLES30.glClearColor(0f, 0f, 0f, 0f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, sbTexA)
        GLES30.glUniform1i(sbExtractLoc, 0)
        GLES30.glUniform2f(sbDirLoc, 0f, 1f / size.toFloat())
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)

        GLES30.glDisableVertexAttribArray(0)
        GLES30.glDisableVertexAttribArray(1)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)

        // Restore exact previous FBO (screen or dofFbo) and viewport
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, prevFboBuf[0])
        GLES30.glViewport(prevViewportBuf[0], prevViewportBuf[1], prevViewportBuf[2], prevViewportBuf[3])
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)

        blurredShadowCache[cacheKey] = outTexId
        blurredShadowTexKey[cacheKey] = texKey
        return outTexId
    }

    private fun pruneUnusedGpuResources() {
        val h = tempSingleId
        val pair = IntArray(2)
        val meshIter = gpuMeshes.entries.iterator()
        while (meshIter.hasNext()) {
            val (k, gpu) = meshIter.next()
            if (k.startsWith("builtin_") || k.startsWith("__tz_")) continue
            if (!AssetRegistry.meshes.containsKey(k)) {
                pair[0] = gpu.vbo
                pair[1] = gpu.ebo
                GLES30.glDeleteBuffers(2, pair, 0)
                meshIter.remove()
            }
        }
        val texIter = gpuTextures.entries.iterator()
        while (texIter.hasNext()) {
            val (k, texId) = texIter.next()
            val bmp = AssetRegistry.bitmaps[k]
            if (bmp == null || bmp.isRecycled) {
                h[0] = texId
                GLES30.glDeleteTextures(1, h, 0)
                gpuTexturePremultiplied.remove(k)
                texIter.remove()
            }
        }
        val blurIter = blurredShadowCache.entries.iterator()
        while (blurIter.hasNext()) {
            val (cacheKey, blurTexId) = blurIter.next()
            val srcKey = blurredShadowTexKey[cacheKey]
            val bmp = if (srcKey != null) AssetRegistry.bitmaps[srcKey] else null
            if (srcKey == null || bmp == null || bmp.isRecycled) {
                h[0] = blurTexId
                GLES30.glDeleteTextures(1, h, 0)
                blurredShadowTexKey.remove(cacheKey)
                blurIter.remove()
            }
        }
    }

    private fun drawThreeDShadowForObject(
        obj: SceneObject,
        cam: ComputedCamera,
        isNatural: Boolean
    ) {
        if (threeDShadowProgram == 0) return
        val cfg = obj.threeDShadow
        val mKey = obj.meshKey ?: AssetRegistry.keyForPrimitive(obj.type)
        val mesh = AssetRegistry.meshes[mKey] ?: return
        val gpu = ensureGpuMesh(mKey, mesh)

        val quadKey = "__tz_soft_shadow_quad__"
        val quadMesh = AssetRegistry.meshes[quadKey] ?: MeshFactory.createPlane(1.0f).also {
            AssetRegistry.meshes[quadKey] = it
        }

        // Rotate 3D shadow direction smoothly with follow-camera objects so shadow stays
        // naturally anchored behind the subject's feet instead of shearing sideways
        val followYawDeg = if (obj.followCameraMode != com.example.model.FollowCameraMode.OFF) {
            Math.toDegrees(
                kotlin.math.atan2(
                    (cam.eye.x - obj.transform.position.x).toDouble(),
                    (cam.eye.z - obj.transform.position.z).toDouble()
                )
            ).toFloat()
        } else {
            0f
        }
        val rad = Math.toRadians((cfg.angleDeg + followYawDeg).toDouble())
        val dirX = kotlin.math.sin(rad).toFloat()
        val dirZ = -kotlin.math.cos(rad).toFloat()

        val distWorld = (cfg.distance / 700f) * 2.8f
        val offXWorld = (cfg.offsetX / 500f) * 2.5f
        val offZWorld = (cfg.offsetY / 500f) * 2.5f

        val baseY = if (cfg.preset == com.example.model.ThreeDShadowPreset.ATTACHED) {
            (obj.transform.position.y.coerceAtLeast(0f)) + 0.008f
        } else {
            0.012f
        }

        val effectiveStretch = when (cfg.preset) {
            com.example.model.ThreeDShadowPreset.ATTACHED -> cfg.stretch.coerceIn(0.15f, 3.5f)
            com.example.model.ThreeDShadowPreset.EXTRUDED_PROJECTION -> (cfg.stretch * 1.45f).coerceIn(0.25f, 4.5f)
            com.example.model.ThreeDShadowPreset.FLOOR_LINE -> (cfg.stretch * 0.28f).coerceIn(0.10f, 1.2f)
        }
        val blurNorm = (cfg.blur / 100f).coerceIn(0f, 1f)
        val hardnessNorm = cfg.hardness.coerceIn(0f, 1f)
        val expandScale = 1.0f + cfg.expand.coerceIn(0f, 2.0f) * 0.65f
        val skew = when (cfg.preset) {
            com.example.model.ThreeDShadowPreset.FLOOR_LINE -> 0.22f
            com.example.model.ThreeDShadowPreset.EXTRUDED_PROJECTION -> 0.95f * effectiveStretch
            com.example.model.ThreeDShadowPreset.ATTACHED -> 0.72f * effectiveStretch
        }

        val baseAlpha = (cfg.opacity.coerceIn(0f, 1f) * obj.opacity.coerceIn(0f, 1f)).coerceIn(0f, 0.92f)
        if (cfg.autoColor) {
            tempShadowColor[0] = if (isNatural) 0.04f else 0.015f
            tempShadowColor[1] = if (isNatural) 0.05f else 0.015f
            tempShadowColor[2] = if (isNatural) 0.09f else 0.025f
        } else {
            val c = cfg.manualColorArgb
            tempShadowColor[0] = ((c shr 16) and 0xFF) / 255f
            tempShadowColor[1] = ((c shr 8) and 0xFF) / 255f
            tempShadowColor[2] = (c and 0xFF) / 255f
        }
        tempShadowColor[3] = baseAlpha

        val texKey = obj.textureKey ?: mesh.textureKey
        val gpuTexId = if (texKey != null) ensureGpuTexture(texKey, repeat = false) else 0
        val useTex = (obj.type == ObjectType.IMAGE_2D && gpuTexId != 0)
        val pad = 0.22f
        val blurredTexId = if (useTex) {
            getBlurredShadowTexture(gpuTexId, texKey ?: obj.id, blurNorm, hardnessNorm, pad)
        } else 0

        GLES30.glUseProgram(threeDShadowProgram)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glDepthMask(false)
        GLES30.glEnable(GLES30.GL_POLYGON_OFFSET_FILL)
        GLES30.glPolygonOffset(-1.5f, -2.0f)

        GLES30.glUniform4fv(tdsColorLoc, 1, tempShadowColor, 0)
        GLES30.glUniform1f(tdsHardnessLoc, hardnessNorm)
        GLES30.glUniform1f(tdsBlurLoc, blurNorm)

        if (useTex) {
            // Single quad draw sampling our cached 2-pass separable Gaussian blurred FBO (silky-smooth, 0 banding!)
            buildModelMatrix(obj, cam, tempModel)
            val padScale = 1f / (1f - 2f * pad)
            GLES30.glUniform2f(tdsUvScaleLoc, 1f, 1f)
            GLES30.glUniform2f(tdsUvOffsetLoc, 0f, 0f)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, blurredTexId)
            GLES30.glUniform1i(tdsTexLoc, 0)
            GLES30.glUniform1i(tdsUseTexLoc, 1)

            val px = obj.transform.position.x + dirX * distWorld + offXWorld
            val pz = obj.transform.position.z + dirZ * distWorld + offZWorld
            val totalScale = expandScale * padScale
            tempShadowProj[0] = totalScale; tempShadowProj[4] = dirX * skew; tempShadowProj[8] = 0f;         tempShadowProj[12] = px - obj.transform.position.x * totalScale - obj.transform.position.y * dirX * skew
            tempShadowProj[1] = 0f;         tempShadowProj[5] = 0.004f;      tempShadowProj[9] = 0f;         tempShadowProj[13] = baseY
            tempShadowProj[2] = 0f;         tempShadowProj[6] = dirZ * skew; tempShadowProj[10] = totalScale; tempShadowProj[14] = pz - obj.transform.position.z * totalScale - obj.transform.position.y * dirZ * skew
            tempShadowProj[3] = 0f;         tempShadowProj[7] = 0f;          tempShadowProj[11] = 0f;         tempShadowProj[15] = 1f

            Matrix.multiplyMM(tempShadowMat, 0, tempShadowProj, 0, tempModel, 0)
            Matrix.multiplyMM(tempMvp, 0, cam.viewProjMatrix, 0, tempShadowMat, 0)
            GLES30.glUniformMatrix4fv(tdsMvpLoc, 1, false, tempMvp, 0)

            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, gpu.vbo)
            GLES30.glEnableVertexAttribArray(0)
            GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 8 * 4, 0)
            GLES30.glEnableVertexAttribArray(2)
            GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, 8 * 4, 6 * 4)
            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, gpu.ebo)
            GLES30.glDrawElements(GLES30.GL_TRIANGLES, gpu.indexCount, GLES30.GL_UNSIGNED_INT, 0)
        } else {
            val quadGpu = ensureGpuMesh(quadKey, quadMesh)
            GLES30.glUniform1i(tdsUseTexLoc, 0)
            GLES30.glUniform2f(tdsUvScaleLoc, 1f, 1f)
            GLES30.glUniform2f(tdsUvOffsetLoc, 0f, 0f)

            val halfW = (mesh.maxBounds.x - mesh.minBounds.x).coerceAtLeast(0.6f) * obj.transform.scale.x
            val halfD = (mesh.maxBounds.z - mesh.minBounds.z).coerceAtLeast(0.6f) * obj.transform.scale.z
            val radiusBase = (kotlin.math.max(halfW, halfD) * 1.45f) * expandScale * (1f + blurNorm * 0.65f)
            val lengthScale = radiusBase * (0.85f + effectiveStretch * 0.55f)
            val shiftMag = distWorld + (effectiveStretch - 0.5f).coerceAtLeast(0f) * 0.45f

            val sx = obj.transform.position.x + dirX * shiftMag + offXWorld
            val sz = obj.transform.position.z + dirZ * shiftMag + offZWorld

            Matrix.setIdentityM(tempShadowMat, 0)
            Matrix.translateM(tempShadowMat, 0, sx, baseY, sz)
            Matrix.rotateM(tempShadowMat, 0, -cfg.angleDeg, 0f, 1f, 0f)
            val zScale = if (cfg.preset == com.example.model.ThreeDShadowPreset.FLOOR_LINE) radiusBase * 0.35f else lengthScale
            Matrix.scaleM(tempShadowMat, 0, radiusBase, 1f, zScale)
            Matrix.multiplyMM(tempMvp, 0, cam.viewProjMatrix, 0, tempShadowMat, 0)
            GLES30.glUniformMatrix4fv(tdsMvpLoc, 1, false, tempMvp, 0)

            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, quadGpu.vbo)
            GLES30.glEnableVertexAttribArray(0)
            GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 8 * 4, 0)
            GLES30.glEnableVertexAttribArray(2)
            GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, 8 * 4, 6 * 4)
            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, quadGpu.ebo)
            GLES30.glDrawElements(GLES30.GL_TRIANGLES, quadGpu.indexCount, GLES30.GL_UNSIGNED_INT, 0)
        }

        GLES30.glDisableVertexAttribArray(0)
        GLES30.glDisableVertexAttribArray(2)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0)
        GLES30.glDisable(GLES30.GL_POLYGON_OFFSET_FILL)
        GLES30.glDepthMask(true)
        GLES30.glDisable(GLES30.GL_BLEND)
    }

    private fun drawSelectionBoundingBox(obj: SceneObject, cam: ComputedCamera) {
        if (gizmoProgram == 0) return
        if (bboxVbo == 0) {
            GLES30.glGenBuffers(1, tempSingleId, 0)
            bboxVbo = tempSingleId[0]
        }
        buildModelMatrix(obj, cam, tempModel)
        val min = obj.localBoundsMin
        val max = obj.localBoundsMax
        val pad = 0.03f
        tempBboxXs[0] = min.x - pad
        tempBboxXs[1] = max.x + pad
        tempBboxYs[0] = min.y - pad
        tempBboxYs[1] = max.y + pad
        tempBboxZs[0] = min.z - pad
        tempBboxZs[1] = max.z + pad

        var ci = 0
        for (zi in 0..1) {
            for (yi in 0..1) {
                for (xi in 0..1) {
                    tempBboxCornerIn[0] = tempBboxXs[xi]
                    tempBboxCornerIn[1] = tempBboxYs[yi]
                    tempBboxCornerIn[2] = tempBboxZs[zi]
                    tempBboxCornerIn[3] = 1f
                    Matrix.multiplyMV(tempBboxCornerOut, 0, tempModel, 0, tempBboxCornerIn, 0)
                    tempBboxCorners[ci * 3] = tempBboxCornerOut[0]
                    tempBboxCorners[ci * 3 + 1] = tempBboxCornerOut[1]
                    tempBboxCorners[ci * 3 + 2] = tempBboxCornerOut[2]
                    ci++
                }
            }
        }

        // 12 wireframe cube edges (TZ accent blue #4E8CFF)
        var vi = 0
        for (e in bboxEdges.indices) {
            val idx = bboxEdges[e] * 3
            bboxVerts[vi++] = tempBboxCorners[idx]
            bboxVerts[vi++] = tempBboxCorners[idx + 1]
            bboxVerts[vi++] = tempBboxCorners[idx + 2]
        }
        bboxBuffer.clear()
        bboxBuffer.put(bboxVerts)
        bboxBuffer.position(0)

        GLES30.glUseProgram(gizmoProgram)
        GLES30.glUniformMatrix4fv(gizmoMvpLoc, 1, false, cam.viewProjMatrix, 0)
        GLES30.glUniform4fv(gizmoColorLoc, 1, bboxColor, 0)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glLineWidth(3.0f)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, bboxVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, bboxVerts.size * 4, bboxBuffer, GLES30.GL_DYNAMIC_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 3 * 4, 0)
        GLES30.glDrawArrays(GLES30.GL_LINES, 0, 24)

        GLES30.glDisableVertexAttribArray(0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glLineWidth(1.0f)
        GLES30.glDisable(GLES30.GL_BLEND)
    }

    private fun drawSceneObjectItem(
        obj: SceneObject,
        state: StudioUiState,
        cam: ComputedCamera,
        lightDir: Vec3,
        lightColor: FloatArray,
        lightIntensity: Float,
        cropMode: Boolean,
        isNatural: Boolean,
        atmos: AtmosphereColors,
        fogDensity: Float
    ) {
        val mKey = obj.meshKey ?: AssetRegistry.keyForPrimitive(obj.type)
        val mesh = AssetRegistry.meshes[mKey] ?: return
        buildModelMatrix(obj, cam, tempModel)
        val alpha = obj.opacity.coerceIn(0f, 1f)
        val isImage = obj.type == ObjectType.IMAGE_2D
        if (isImage) {
            tempBaseColor[0] = 1f; tempBaseColor[1] = 1f; tempBaseColor[2] = 1f; tempBaseColor[3] = alpha
        } else {
            val argb = obj.colorArgb
            tempBaseColor[0] = ((argb shr 16) and 0xFF) / 255f
            tempBaseColor[1] = ((argb shr 8) and 0xFF) / 255f
            tempBaseColor[2] = (argb and 0xFF) / 255f
            tempBaseColor[3] = alpha
        }
        val isSelected = !cropMode && (obj.id in state.selectedIds)

        drawMeshObject(
            meshKey = mKey,
            mesh = mesh,
            modelMatrix = tempModel,
            cam = cam,
            lightVP = tempLightVP,
            lightDir = lightDir,
            lightColor = lightColor,
            lightIntensity = lightIntensity,
            baseColor = tempBaseColor,
            textureKey = obj.textureKey ?: mesh.textureKey,
            enableShadows = state.renderSettings.object3dShadows,
            doubleSided = isImage || obj.type == ObjectType.PLANE || alpha < 0.999f,
            isSelected = isSelected,
            unlitImage = isImage,
            isNatural = isNatural,
            atmos = atmos,
            fogDensity = fogDensity,
            forceBlend = alpha < 0.999f
        )
    }

    private fun computeShadowCacheKey(
        state: StudioUiState,
        lightDir: Vec3,
        lDist: Float,
        cam: ComputedCamera
    ): Int {
        var h = 17
        h = 31 * h + lightDir.x.toBits()
        h = 31 * h + lightDir.y.toBits()
        h = 31 * h + lightDir.z.toBits()
        h = 31 * h + lDist.toBits()
        h = 31 * h + if (state.renderSettings.image2dShadows) 1 else 0
        h = 31 * h + state.objects.size
        var hasFollowObj = false
        for (i in 0 until state.objects.size) {
            val o = state.objects[i]
            h = 31 * h + o.id.hashCode()
            h = 31 * h + if (state.isEffectivelyVisible(o)) 1 else 0
            h = 31 * h + if (o.castShadow) 1 else 0
            h = 31 * h + o.transform.hashCode()
            if (o.followCameraMode != FollowCameraMode.OFF) {
                hasFollowObj = true
            }
        }
        if (hasFollowObj) {
            // Re-render shadows when billboarded objects rotate toward camera
            h = 31 * h + (cam.eye.x * 20f).toInt()
            h = 31 * h + (cam.eye.z * 20f).toInt()
        }
        return h
    }

    private fun renderShadowPass(state: StudioUiState, lightVP: FloatArray, cam: ComputedCamera) {
        if (!ensureShadowFbo()) return
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, shadowFbo)
        GLES30.glViewport(0, 0, shadowSize, shadowSize)
        GLES30.glDisable(GLES30.GL_SCISSOR_TEST)
        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glColorMask(false, false, false, false)
        GLES30.glDepthMask(true)
        GLES30.glClearDepthf(1.0f)
        GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthFunc(GLES30.GL_LEQUAL)
        GLES30.glEnable(GLES30.GL_POLYGON_OFFSET_FILL)
        GLES30.glPolygonOffset(2.0f, 4.0f)

        GLES30.glUseProgram(shadowProgram)

        for (i in 0 until state.objects.size) {
            val obj = state.objects[i]
            if (!state.isEffectivelyVisible(obj) || !obj.castShadow || obj.opacity < 0.08f) continue
            if (obj.type == ObjectType.IMAGE_2D && !state.renderSettings.image2dShadows) continue
            val mKey = obj.meshKey ?: AssetRegistry.keyForPrimitive(obj.type)
            val mesh = AssetRegistry.meshes[mKey] ?: continue
            val gpu = ensureGpuMesh(mKey, mesh)
            buildModelMatrix(obj, cam, tempModel)
            Matrix.multiplyMM(tempLightMvp, 0, lightVP, 0, tempModel, 0)
            GLES30.glUniformMatrix4fv(shadowLightMvpLoc, 1, false, tempLightMvp, 0)

            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, gpu.vbo)
            GLES30.glEnableVertexAttribArray(0)
            GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 8 * 4, 0)
            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, gpu.ebo)
            GLES30.glDrawElements(GLES30.GL_TRIANGLES, gpu.indexCount, GLES30.GL_UNSIGNED_INT, 0)
        }

        GLES30.glDisableVertexAttribArray(0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0)
        GLES30.glDisable(GLES30.GL_POLYGON_OFFSET_FILL)
        GLES30.glColorMask(true, true, true, true)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
    }

    private fun drawSpaceBackground() {
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthMask(false)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glDisable(GLES30.GL_BLEND)

        GLES30.glUseProgram(spaceBgProgram)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, spaceQuadVbo)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 2 * 4, 0)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 6)

        GLES30.glDisableVertexAttribArray(0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glDepthMask(true)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
    }

    private fun drawSkyDome(
        cam: ComputedCamera,
        lightDir: Vec3,
        skyboxIndex: Int,
        fogDensity: Float,
        fogColor: FloatArray
    ) {
        val skyMesh = AssetRegistry.meshes[AssetRegistry.KEY_SKY_DOME] ?: return
        val gpu = ensureGpuMesh(AssetRegistry.KEY_SKY_DOME, skyMesh)

        val u = ensureSkyUniforms()
        GLES30.glDepthMask(false)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glUseProgram(skyProgram)

        Matrix.setIdentityM(tempSkyModel, 0)
        Matrix.translateM(tempSkyModel, 0, cam.eye.x, cam.eye.y - 65f, cam.eye.z)
        Matrix.scaleM(tempSkyModel, 0, 130f, 130f, 130f)
        Matrix.multiplyMM(tempMvp, 0, cam.viewProjMatrix, 0, tempSkyModel, 0)

        GLES30.glUniformMatrix4fv(u.uMVP, 1, false, tempMvp, 0)
        GLES30.glUniform3f(u.uSunDir, lightDir.x, lightDir.y, lightDir.z)
        GLES30.glUniform1i(u.uSkyboxMode, skyboxIndex)
        GLES30.glUniform1f(u.uFogDensity, fogDensity)
        GLES30.glUniform3fv(u.uFogColor, 1, fogColor, 0)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, gpu.vbo)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 8 * 4, 0)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, gpu.ebo)
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, gpu.indexCount, GLES30.GL_UNSIGNED_INT, 0)

        GLES30.glDisableVertexAttribArray(0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0)
        GLES30.glDepthMask(true)
    }

    private fun drawNaturalGround(
        cam: ComputedCamera,
        lightVP: FloatArray,
        lightDir: Vec3,
        lightColor: FloatArray,
        lightIntensity: Float,
        enableShadows: Boolean,
        atmos: AtmosphereColors,
        fogDensity: Float,
        isGrassGrid: Boolean
    ) {
        val groundMesh = AssetRegistry.meshes[AssetRegistry.KEY_NATURAL_GROUND] ?: return
        val gpu = ensureGpuMesh(AssetRegistry.KEY_NATURAL_GROUND, groundMesh)
        val u = ensureGroundUniforms()

        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glUseProgram(naturalGroundProgram)

        GLES30.glUniformMatrix4fv(u.uMVP, 1, false, cam.viewProjMatrix, 0)
        GLES30.glUniformMatrix4fv(u.uLightMVP, 1, false, lightVP, 0)
        GLES30.glUniform3f(u.uCameraPos, cam.eye.x, cam.eye.y, cam.eye.z)
        GLES30.glUniform3f(u.uLightDir, lightDir.x, lightDir.y, lightDir.z)
        GLES30.glUniform3fv(u.uLightColor, 1, lightColor, 0)
        GLES30.glUniform1f(u.uLightIntensity, lightIntensity)
        GLES30.glUniform1i(u.uEnableShadows, if (enableShadows) 1 else 0)
        GLES30.glUniform1i(u.uSkyboxMode, atmos.skyboxIndex)
        GLES30.glUniform1f(u.uFogDensity, fogDensity)
        GLES30.glUniform3fv(u.uFogColor, 1, atmos.fogColor, 0)
        GLES30.glUniform3fv(u.uSkyAmbientColor, 1, atmos.ambientSky, 0)

        val gndTexKey = if (isGrassGrid) AssetRegistry.KEY_TEX_COC_GRASS_GRID else AssetRegistry.KEY_TEX_NATURAL_GRASS
        val gndTexId = ensureGpuTexture(gndTexKey, repeat = true)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, shadowDepthTex)
        GLES30.glUniform1i(u.uShadowMap, 1)

        if (u.uIsGrassGrid >= 0) {
            GLES30.glUniform1i(u.uIsGrassGrid, if (isGrassGrid) 1 else 0)
        }
        if (gndTexId != 0 && u.uUseGroundTex >= 0 && u.uGroundTex >= 0) {
            GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, gndTexId)
            GLES30.glUniform1i(u.uGroundTex, 2)
            GLES30.glUniform1i(u.uUseGroundTex, 1)
        } else if (u.uUseGroundTex >= 0) {
            GLES30.glUniform1i(u.uUseGroundTex, 0)
        }
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, gpu.vbo)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 8 * 4, 0)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, gpu.ebo)
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, gpu.indexCount, GLES30.GL_UNSIGNED_INT, 0)

        GLES30.glDisableVertexAttribArray(0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0)
    }


    // Precomputed deterministic scatter table for the 3 grass GLB models (x, z, yawDeg, scale, typeIdx)
    private val grassScatterStride = 5
    private val grassScatterMaxCount = 60
    private val grassScatterTable: FloatArray by lazy {
        val out = FloatArray(grassScatterMaxCount * grassScatterStride)
        val rng = java.util.Random(31415926L)
        for (i in 0 until grassScatterMaxCount) {
            val angle = rng.nextDouble() * Math.PI * 2.0
            // Concentrated around hero/viewable zone, extending naturally out to ~18m
            val rNorm = Math.sqrt(rng.nextDouble())
            val radius = (0.8 + rNorm * 12.2).toFloat()
            val x = (Math.cos(angle) * radius).toFloat()
            val z = (Math.sin(angle) * radius).toFloat()
            val yaw = rng.nextFloat() * 360f
            val scale = 0.72f + rng.nextFloat() * 0.68f
            val typeIdx = i % 2
            val base = i * grassScatterStride
            out[base] = x
            out[base + 1] = z
            out[base + 2] = yaw
            out[base + 3] = scale
            out[base + 4] = typeIdx.toFloat()
        }
        out
    }
    private val tempGrassModel = FloatArray(16)

    private fun drawScatteredGrass(
        cam: ComputedCamera,
        lightVP: FloatArray,
        lightDir: Vec3,
        lightColor: FloatArray,
        lightIntensity: Float,
        atmos: AtmosphereColors,
        fogDensity: Float,
        quantity: Float
    ) {
        val groups = AssetRegistry.grassParts
        if (groups.isEmpty()) return
        val count = (quantity.coerceIn(0f, 1f) * grassScatterMaxCount).toInt().coerceIn(0, grassScatterMaxCount)
        if (count <= 0) return

        for (i in 0 until count) {
            val base = i * grassScatterStride
            val gx = grassScatterTable[base]
            val gz = grassScatterTable[base + 1]
            // Fast distance cull beyond visible meadow area to keep 120 FPS silky smooth
            val dx = gx - cam.eye.x
            val dz = gz - cam.eye.z
            if (dx * dx + dz * dz > 225f) continue

            val yaw = grassScatterTable[base + 2]
            val sc = grassScatterTable[base + 3]
            val typeIdx = grassScatterTable[base + 4].toInt() % groups.size
            val parts = groups[typeIdx]

            Matrix.setIdentityM(tempGrassModel, 0)
            Matrix.translateM(tempGrassModel, 0, gx, 0f, gz)
            Matrix.rotateM(tempGrassModel, 0, yaw, 0f, 1f, 0f)
            Matrix.scaleM(tempGrassModel, 0, sc, sc, sc)

            for (p in 0 until parts.size) {
                val part = parts[p]
                drawMeshObject(
                    meshKey = part.key,
                    mesh = part.mesh,
                    modelMatrix = tempGrassModel,
                    cam = cam,
                    lightVP = lightVP,
                    lightDir = lightDir,
                    lightColor = lightColor,
                    lightIntensity = lightIntensity,
                    baseColor = part.baseColor,
                    textureKey = part.mesh.textureKey,
                    enableShadows = false, // Strictly NO extra shadows on grass models
                    doubleSided = true,
                    isSelected = false,
                    unlitImage = false,
                    isNatural = true,
                    atmos = atmos,
                    fogDensity = fogDensity
                )
            }
        }
    }

    private fun drawSceneCameraVisual(
        state: StudioUiState,
        cam: ComputedCamera,
        lightVP: FloatArray,
        lightDir: Vec3,
        lightColor: FloatArray,
        lightIntensity: Float,
        atmos: AtmosphereColors,
        fogDensity: Float,
        nowNs: Long
    ) {
        val sc = CameraMath.applyAnimation(state.sceneCamera, state.cameraAnimation, state.combinedSelectionCenter(), nowNs)
        val scComputed = CameraMath.compute(sc, state.effectiveAspectRatio())

        Matrix.setLookAtM(
            tempLookAt, 0,
            scComputed.eye.x, scComputed.eye.y, scComputed.eye.z,
            scComputed.target.x, scComputed.target.y, scComputed.target.z,
            scComputed.up.x, scComputed.up.y, scComputed.up.z
        )
        Matrix.invertM(tempCamWorld, 0, tempLookAt, 0)

        val glbParts = AssetRegistry.cameraRigParts
        if (glbParts.isNotEmpty()) {
            for (i in 0 until glbParts.size) {
                val part = glbParts[i]
                drawMeshObject(
                    meshKey = part.key,
                    mesh = part.mesh,
                    modelMatrix = tempCamWorld,
                    cam = cam,
                    lightVP = lightVP,
                    lightDir = lightDir,
                    lightColor = lightColor,
                    lightIntensity = lightIntensity,
                    baseColor = part.baseColor,
                    textureKey = part.mesh.textureKey,
                    enableShadows = false,
                    doubleSided = false,
                    isSelected = state.sceneCameraSelected,
                    unlitImage = false,
                    isNatural = state.environmentMode == EnvironmentMode.NATURAL || state.environmentMode == EnvironmentMode.GRASS_GRID,
                    atmos = atmos,
                    fogDensity = fogDensity
                )
            }
        } else {
            val rigMesh = AssetRegistry.meshes[AssetRegistry.KEY_CAMERA_RIG] ?: return
            drawMeshObject(
                meshKey = AssetRegistry.KEY_CAMERA_RIG,
                mesh = rigMesh,
                modelMatrix = tempCamWorld,
                cam = cam,
                lightVP = lightVP,
                lightDir = lightDir,
                lightColor = lightColor,
                lightIntensity = lightIntensity,
                baseColor = camRigBaseColor,
                textureKey = null,
                enableShadows = false,
                doubleSided = false,
                isSelected = state.sceneCameraSelected,
                unlitImage = false,
                isNatural = state.environmentMode == EnvironmentMode.NATURAL || state.environmentMode == EnvironmentMode.GRASS_GRID,
                atmos = atmos,
                fogDensity = fogDensity
            )
        }

        val fLen = 1.15f
        val halfH = fLen * tan(Math.toRadians(sc.fovDeg * 0.5)).toFloat()
        val halfW = halfH * state.effectiveAspectRatio()

        // 0 = apex (already 0,0,0,1)
        frustumLocalCorners[1][0] = -halfW; frustumLocalCorners[1][1] = halfH; frustumLocalCorners[1][2] = -fLen
        frustumLocalCorners[2][0] = halfW; frustumLocalCorners[2][1] = halfH; frustumLocalCorners[2][2] = -fLen
        frustumLocalCorners[3][0] = halfW; frustumLocalCorners[3][1] = -halfH; frustumLocalCorners[3][2] = -fLen
        frustumLocalCorners[4][0] = -halfW; frustumLocalCorners[4][1] = -halfH; frustumLocalCorners[4][2] = -fLen

        for (i in 0..4) {
            Matrix.multiplyMV(frustumWorldCorners[i], 0, tempCamWorld, 0, frustumLocalCorners[i], 0)
        }

        var out = 0
        for (idx in frustumEdges) {
            val c = frustumWorldCorners[idx]
            reusableLineVerts[out++] = c[0]
            reusableLineVerts[out++] = c[1]
            reusableLineVerts[out++] = c[2]
        }
        drawLineArray(reusableLineVerts, out, cam.viewProjMatrix, frustumLineColor, 2.2f)
    }

    private fun drawMeshObject(
        meshKey: String,
        mesh: MeshData,
        modelMatrix: FloatArray,
        cam: ComputedCamera,
        lightVP: FloatArray,
        lightDir: Vec3,
        lightColor: FloatArray,
        lightIntensity: Float,
        baseColor: FloatArray,
        textureKey: String?,
        enableShadows: Boolean,
        doubleSided: Boolean,
        isSelected: Boolean,
        unlitImage: Boolean,
        isNatural: Boolean,
        atmos: AtmosphereColors,
        fogDensity: Float,
        repeatTexture: Boolean = false,
        forceBlend: Boolean = false
    ) {
        val u = litUniforms ?: return
        val gpu = ensureGpuMesh(meshKey, mesh)
        Matrix.multiplyMM(tempMvp, 0, cam.viewProjMatrix, 0, modelMatrix, 0)
        computeNormalMatrix(modelMatrix, tempNormalMat)

        if (doubleSided) {
            GLES30.glDisable(GLES30.GL_CULL_FACE)
        } else {
            GLES30.glEnable(GLES30.GL_CULL_FACE)
            GLES30.glCullFace(GLES30.GL_BACK)
        }

        GLES30.glUseProgram(litProgram)
        GLES30.glUniformMatrix4fv(u.uModel, 1, false, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(u.uMVP, 1, false, tempMvp, 0)
        GLES30.glUniformMatrix3fv(u.uNormalMatrix, 1, false, tempNormalMat, 0)
        GLES30.glUniformMatrix4fv(u.uLightMVP, 1, false, lightVP, 0)

        GLES30.glUniform4fv(u.uBaseColor, 1, baseColor, 0)
        GLES30.glUniform3f(u.uCameraPos, cam.eye.x, cam.eye.y, cam.eye.z)
        GLES30.glUniform3f(u.uLightDir, lightDir.x, lightDir.y, lightDir.z)
        GLES30.glUniform3fv(u.uLightColor, 1, lightColor, 0)
        GLES30.glUniform1f(u.uLightIntensity, lightIntensity)

        if (isNatural) {
            GLES30.glUniform3fv(u.uAmbientSky, 1, atmos.ambientSky, 0)
            GLES30.glUniform3fv(u.uAmbientGround, 1, atmos.ambientGround, 0)
        } else {
            GLES30.glUniform3f(u.uAmbientSky, 0.42f, 0.45f, 0.52f)
            GLES30.glUniform3f(u.uAmbientGround, 0.14f, 0.14f, 0.17f)
        }

        GLES30.glUniform1i(u.uApplyFog, if (isNatural) 1 else 0)
        GLES30.glUniform1f(u.uFogDensity, fogDensity)
        GLES30.glUniform3fv(u.uFogColor, 1, atmos.fogColor, 0)

        GLES30.glUniform1i(u.uEnableShadows, if (enableShadows) 1 else 0)
        GLES30.glUniform1i(u.uDoubleSided, if (doubleSided) 1 else 0)
        GLES30.glUniform1i(u.uIsSelected, if (isSelected) 1 else 0)
        GLES30.glUniform1i(u.uUnlitImage, if (unlitImage) 1 else 0)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, shadowDepthTex)
        GLES30.glUniform1i(u.uShadowMap, 1)

        val texId = if (textureKey != null) ensureGpuTexture(textureKey, repeatTexture) else 0
        val isPremulTex = texId != 0 && textureKey != null && (gpuTexturePremultiplied[textureKey] == true)
        if (texId != 0) {
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
            GLES30.glUniform1i(u.uTexture, 0)
            GLES30.glUniform1i(u.uUseTexture, 1)
            GLES30.glUniform1i(u.uPremultiplied, if (isPremulTex) 1 else 0)
        } else {
            GLES30.glUniform1i(u.uUseTexture, 0)
            GLES30.glUniform1i(u.uPremultiplied, 0)
        }

        if (texId != 0 || forceBlend) {
            GLES30.glEnable(GLES30.GL_BLEND)
            if (isPremulTex) {
                GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA)
            } else {
                GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
            }
        } else {
            GLES30.glDisable(GLES30.GL_BLEND)
        }

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, gpu.vbo)
        val stride = 8 * 4
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 3 * 4)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, stride, 6 * 4)

        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, gpu.ebo)
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, gpu.indexCount, GLES30.GL_UNSIGNED_INT, 0)

        GLES30.glDisableVertexAttribArray(0)
        GLES30.glDisableVertexAttribArray(1)
        GLES30.glDisableVertexAttribArray(2)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0)
        GLES30.glDisable(GLES30.GL_BLEND)
    }

    private fun drawInfiniteGrid(cam: ComputedCamera) {
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glDepthMask(false)
        GLES30.glDisable(GLES30.GL_CULL_FACE)

        GLES30.glUseProgram(gridProgram)
        GLES30.glUniformMatrix4fv(gridMvpLoc, 1, false, cam.viewProjMatrix, 0)
        GLES30.glUniform3f(gridCamLoc, cam.eye.x, cam.eye.y, cam.eye.z)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, gridVbo)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 3 * 4, 0)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 6)

        GLES30.glDisableVertexAttribArray(0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glDepthMask(true)
        GLES30.glDisable(GLES30.GL_BLEND)
    }

    private fun drawTransformGizmo(
        center: Vec3,
        cam: ComputedCamera,
        tool: TransformTool,
        activeHandle: GizmoHandle
    ) {
        val scale = Raycaster.gizmoScaleForCamera(center, cam.eye)
        GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
        GLES30.glDisable(GLES30.GL_CULL_FACE)

        val red = if (activeHandle == GizmoHandle.AXIS_X) gizmoRedActive else gizmoRedNormal
        val green = if (activeHandle == GizmoHandle.AXIS_Y) gizmoGreenActive else gizmoGreenNormal
        val blue = if (activeHandle == GizmoHandle.AXIS_Z) gizmoBlueActive else gizmoBlueNormal
        val neutralRing = if (activeHandle == GizmoHandle.CENTER_FREE || activeHandle == GizmoHandle.SCREEN_RING)
            gizmoNeutralActive else gizmoNeutralNormal

        if (tool == TransformTool.MOVE || tool == TransformTool.SCALE) {
            val len = 1.2f * scale
            reusableLineVerts[0] = center.x; reusableLineVerts[1] = center.y; reusableLineVerts[2] = center.z
            reusableLineVerts[3] = center.x + len; reusableLineVerts[4] = center.y; reusableLineVerts[5] = center.z
            drawLineArray(reusableLineVerts, 6, cam.viewProjMatrix, red, 6f)

            reusableLineVerts[3] = center.x; reusableLineVerts[4] = center.y + len; reusableLineVerts[5] = center.z
            drawLineArray(reusableLineVerts, 6, cam.viewProjMatrix, green, 6f)

            reusableLineVerts[3] = center.x; reusableLineVerts[4] = center.y; reusableLineVerts[5] = center.z + len
            drawLineArray(reusableLineVerts, 6, cam.viewProjMatrix, blue, 6f)

            val tipMeshKey = if (tool == TransformTool.MOVE) AssetRegistry.keyForPrimitive(ObjectType.CONE)
            else AssetRegistry.keyForPrimitive(ObjectType.CUBE)
            val tipScale = 0.16f * scale

            drawGizmoPrimitive(tipMeshKey, center.x + len, center.y, center.z, 0f, 0f, -90f, tipScale, cam.viewProjMatrix, red)
            drawGizmoPrimitive(tipMeshKey, center.x, center.y + len, center.z, 0f, 0f, 0f, tipScale, cam.viewProjMatrix, green)
            drawGizmoPrimitive(tipMeshKey, center.x, center.y, center.z + len, 90f, 0f, 0f, tipScale, cam.viewProjMatrix, blue)

            val centerMeshKey = if (tool == TransformTool.MOVE) AssetRegistry.keyForPrimitive(ObjectType.SPHERE)
            else AssetRegistry.keyForPrimitive(ObjectType.CUBE)
            drawGizmoPrimitive(centerMeshKey, center.x, center.y, center.z, 0f, 0f, 0f, 0.20f * scale, cam.viewProjMatrix, neutralRing)
        } else if (tool == TransformTool.ROTATE) {
            val r = 1.05f * scale
            drawRing(center, r, 0f, 90f, 0f, cam.viewProjMatrix, red, 5f)
            drawRing(center, r, 90f, 0f, 0f, cam.viewProjMatrix, green, 5f)
            drawRing(center, r, 0f, 0f, 0f, cam.viewProjMatrix, blue, 5f)

            Matrix.setLookAtM(
                tempLookAt, 0,
                cam.eye.x, cam.eye.y, cam.eye.z,
                center.x, center.y, center.z,
                cam.up.x, cam.up.y, cam.up.z
            )
            Matrix.invertM(tempCamWorld, 0, tempLookAt, 0)
            tempCamWorld[12] = center.x
            tempCamWorld[13] = center.y
            tempCamWorld[14] = center.z
            Matrix.scaleM(tempOuterM, 0, tempCamWorld, 0, r * 1.18f, r * 1.18f, r * 1.18f)
            drawRingMatrix(tempOuterM, cam.viewProjMatrix, neutralRing, 4.5f)
        }
    }

    private fun drawLightDirectionRay(lightDir: Vec3, distance: Float, cam: ComputedCamera) {
        val d = distance.coerceIn(3f, 16f) * 0.45f
        val sx = lightDir.x * d
        val sy = lightDir.y * d
        val sz = lightDir.z * d
        reusableLineVerts[0] = sx; reusableLineVerts[1] = sy; reusableLineVerts[2] = sz
        reusableLineVerts[3] = 0f; reusableLineVerts[4] = 0f; reusableLineVerts[5] = 0f
        drawLineArray(reusableLineVerts, 6, cam.viewProjMatrix, lightRayLineColor, 4f)
        drawGizmoPrimitive(
            AssetRegistry.keyForPrimitive(ObjectType.SPHERE),
            sx, sy, sz, 0f, 0f, 0f, 0.28f,
            cam.viewProjMatrix,
            lightRayBulbColor
        )
    }

    private fun drawGizmoPrimitive(
        meshKey: String,
        px: Float, py: Float, pz: Float,
        rx: Float, ry: Float, rz: Float,
        scale: Float,
        vp: FloatArray,
        color: FloatArray
    ) {
        val mesh = AssetRegistry.meshes[meshKey] ?: return
        val gpu = ensureGpuMesh(meshKey, mesh)
        Matrix.setIdentityM(tempModel, 0)
        Matrix.translateM(tempModel, 0, px, py, pz)
        if (rx != 0f) Matrix.rotateM(tempModel, 0, rx, 1f, 0f, 0f)
        if (ry != 0f) Matrix.rotateM(tempModel, 0, ry, 0f, 1f, 0f)
        if (rz != 0f) Matrix.rotateM(tempModel, 0, rz, 0f, 0f, 1f)
        Matrix.scaleM(tempModel, 0, scale, scale, scale)
        Matrix.translateM(tempModel, 0, 0f, -0.5f, 0f)
        Matrix.multiplyMM(tempMvp, 0, vp, 0, tempModel, 0)

        GLES30.glUseProgram(gizmoProgram)
        GLES30.glUniformMatrix4fv(gizmoMvpLoc, 1, false, tempMvp, 0)
        GLES30.glUniform4fv(gizmoColorLoc, 1, color, 0)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, gpu.vbo)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 8 * 4, 0)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, gpu.ebo)
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, gpu.indexCount, GLES30.GL_UNSIGNED_INT, 0)
        GLES30.glDisableVertexAttribArray(0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0)
    }

    private fun drawRing(
        center: Vec3,
        radius: Float,
        rx: Float, ry: Float, rz: Float,
        vp: FloatArray,
        color: FloatArray,
        width: Float
    ) {
        Matrix.setIdentityM(tempModel, 0)
        Matrix.translateM(tempModel, 0, center.x, center.y, center.z)
        if (rx != 0f) Matrix.rotateM(tempModel, 0, rx, 1f, 0f, 0f)
        if (ry != 0f) Matrix.rotateM(tempModel, 0, ry, 0f, 1f, 0f)
        if (rz != 0f) Matrix.rotateM(tempModel, 0, rz, 0f, 0f, 1f)
        Matrix.scaleM(tempModel, 0, radius, radius, radius)
        drawRingMatrix(tempModel, vp, color, width)
    }

    private fun drawRingMatrix(model: FloatArray, vp: FloatArray, color: FloatArray, width: Float) {
        if (ringVbo == 0 || ringVertexCount <= 0) return
        Matrix.multiplyMM(tempMvp, 0, vp, 0, model, 0)
        GLES30.glUseProgram(gizmoProgram)
        GLES30.glUniformMatrix4fv(gizmoMvpLoc, 1, false, tempMvp, 0)
        GLES30.glUniform4fv(gizmoColorLoc, 1, color, 0)
        GLES30.glLineWidth(width)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, ringVbo)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 3 * 4, 0)
        GLES30.glDrawArrays(GLES30.GL_LINE_LOOP, 0, ringVertexCount)
        GLES30.glDisableVertexAttribArray(0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
    }

    private fun drawLineArray(verts: FloatArray, floatCount: Int, vp: FloatArray, color: FloatArray, width: Float) {
        reusableLineBuf.clear()
        reusableLineBuf.put(verts, 0, floatCount)
        reusableLineBuf.position(0)

        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glUseProgram(gizmoProgram)
        GLES30.glUniformMatrix4fv(gizmoMvpLoc, 1, false, vp, 0)
        GLES30.glUniform4fv(gizmoColorLoc, 1, color, 0)
        GLES30.glLineWidth(width)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, dynamicLineVbo)
        GLES30.glBufferSubData(GLES30.GL_ARRAY_BUFFER, 0, floatCount * 4, reusableLineBuf)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 3 * 4, 0)
        GLES30.glDrawArrays(GLES30.GL_LINES, 0, floatCount / 3)
        GLES30.glDisableVertexAttribArray(0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glDisable(GLES30.GL_BLEND)
    }

    private fun ensureGpuMesh(key: String, mesh: MeshData): GpuMesh {
        val existing = gpuMeshes[key]
        if (existing != null) return existing

        val bufs = IntArray(2)
        GLES30.glGenBuffers(2, bufs, 0)
        val vbo = bufs[0]
        val ebo = bufs[1]

        val vData = mesh.buildInterleavedBuffer()
        val iData = mesh.buildIndexBuffer()

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, vData.capacity() * 4, vData, GLES30.GL_STATIC_DRAW)

        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ebo)
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, iData.capacity() * 4, iData, GLES30.GL_STATIC_DRAW)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0)

        val created = GpuMesh(vbo, ebo, mesh.indexCount)
        gpuMeshes[key] = created
        return created
    }

    private fun ensureGpuTexture(key: String, repeat: Boolean): Int {
        val existing = gpuTextures[key]
        if (existing != null) return existing
        val bmp: Bitmap = AssetRegistry.bitmaps[key] ?: return 0
        if (bmp.isRecycled) return 0

        val texs = IntArray(1)
        GLES30.glGenTextures(1, texs, 0)
        val texId = texs[0]
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        val wrap = if (repeat) GLES30.GL_REPEAT else GLES30.GL_CLAMP_TO_EDGE
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, wrap)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, wrap)
        if (maxAnisotropy > 1f) {
            GLES30.glTexParameterf(GLES30.GL_TEXTURE_2D, 0x84FE /* GL_TEXTURE_MAX_ANISOTROPY_EXT */, maxAnisotropy)
        }
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bmp, 0)
        GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)

        gpuTextures[key] = texId
        gpuTexturePremultiplied[key] = bmp.hasAlpha() && bmp.isPremultiplied
        return texId
    }

    private fun buildModelMatrix(obj: SceneObject, cam: ComputedCamera, out: FloatArray) {
        val t = obj.transform
        Matrix.setIdentityM(out, 0)
        Matrix.translateM(out, 0, t.position.x, t.position.y, t.position.z)

        when (obj.followCameraMode) {
            FollowCameraMode.OFF -> {
                Matrix.rotateM(out, 0, t.rotationDeg.y, 0f, 1f, 0f)
                Matrix.rotateM(out, 0, t.rotationDeg.x, 1f, 0f, 0f)
                Matrix.rotateM(out, 0, t.rotationDeg.z, 0f, 0f, 1f)
            }
            FollowCameraMode.UPRIGHT_Y -> {
                val dx = cam.eye.x - t.position.x
                val dz = cam.eye.z - t.position.z
                val yawDeg = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
                Matrix.rotateM(out, 0, yawDeg + t.rotationDeg.y, 0f, 1f, 0f)
                Matrix.rotateM(out, 0, t.rotationDeg.x, 1f, 0f, 0f)
                Matrix.rotateM(out, 0, t.rotationDeg.z, 0f, 0f, 1f)
            }
            FollowCameraMode.FULL_SCREEN -> {
                val midY = (obj.localBoundsMin.y + obj.localBoundsMax.y) * 0.5f * t.scale.y
                val dx = cam.eye.x - t.position.x
                val dy = cam.eye.y - (t.position.y + midY)
                val dz = cam.eye.z - t.position.z
                val horizDist = max(0.0001f, hypot(dx.toDouble(), dz.toDouble()).toFloat())
                val yawDeg = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
                val pitchDeg = -Math.toDegrees(atan2(dy.toDouble(), horizDist.toDouble())).toFloat()

                Matrix.translateM(out, 0, 0f, midY, 0f)
                Matrix.rotateM(out, 0, yawDeg, 0f, 1f, 0f)
                Matrix.rotateM(out, 0, pitchDeg, 1f, 0f, 0f)
                Matrix.translateM(out, 0, 0f, -midY, 0f)

                Matrix.rotateM(out, 0, t.rotationDeg.y, 0f, 1f, 0f)
                Matrix.rotateM(out, 0, t.rotationDeg.x, 1f, 0f, 0f)
                Matrix.rotateM(out, 0, t.rotationDeg.z, 0f, 0f, 1f)
            }
        }

        Matrix.scaleM(out, 0, t.scale.x, t.scale.y, t.scale.z)
    }

    private fun computeNormalMatrix(model: FloatArray, out3: FloatArray) {
        if (Matrix.invertM(tempInv, 0, model, 0)) {
            out3[0] = tempInv[0]; out3[1] = tempInv[4]; out3[2] = tempInv[8]
            out3[3] = tempInv[1]; out3[4] = tempInv[5]; out3[5] = tempInv[9]
            out3[6] = tempInv[2]; out3[7] = tempInv[6]; out3[8] = tempInv[10]
        } else {
            out3[0] = 1f; out3[1] = 0f; out3[2] = 0f
            out3[3] = 0f; out3[4] = 1f; out3[5] = 0f
            out3[6] = 0f; out3[7] = 0f; out3[8] = 1f
        }
    }

    private fun computeLightDir(light: LightSettings): Vec3 {
        val az = Math.toRadians((if (light.autoMode) 45f else light.azimuthDeg).toDouble())
        val el = Math.toRadians((if (light.autoMode) 54f else light.elevationDeg).coerceIn(5f, 89f).toDouble())
        val cosEl = cos(el).toFloat()
        return Vec3(
            cosEl * sin(az).toFloat(),
            sin(el).toFloat(),
            cosEl * cos(az).toFloat()
        )
    }

    private fun ensureDofFbo(w: Int, h: Int): Boolean {
        if (w <= 0 || h <= 0) return false
        if (dofFbo != 0 && dofFboW == w && dofFboH == h) return true

        releaseDofFbo()

        val fbos = IntArray(1)
        val texs = IntArray(2)
        GLES30.glGenFramebuffers(1, fbos, 0)
        GLES30.glGenTextures(2, texs, 0)
        dofFbo = fbos[0]
        dofColorTex = texs[0]
        dofDepthTex = texs[1]

        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, dofColorTex)
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, w, h, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)

        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, dofDepthTex)
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_DEPTH_COMPONENT24, w, h, 0, GLES30.GL_DEPTH_COMPONENT, GLES30.GL_UNSIGNED_INT, null)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, dofFbo)
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, dofColorTex, 0)
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT, GLES30.GL_TEXTURE_2D, dofDepthTex, 0)
        val status = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)

        if (status != GLES30.GL_FRAMEBUFFER_COMPLETE) {
            releaseDofFbo()
            return false
        }
        dofFboW = w
        dofFboH = h
        return true
    }

    private fun drawDofComposite(
        vpW: Int,
        vpH: Int,
        focusDistance: Float,
        apertureFStop: Float
    ) {
        val normBlur = (1.2f / apertureFStop.coerceIn(1.2f, 16.0f))
        val apertureStrength = normBlur * 2.5f
        val densityScale = (vpH / 1080f).coerceIn(0.65f, 2.2f)
        val maxBlurPx = (2.2f + normBlur * 18.0f) * densityScale

        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthMask(false)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glDisable(GLES30.GL_BLEND)

        val u = ensureDofUniforms()
        GLES30.glUseProgram(dofProgram)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, dofColorTex)
        GLES30.glUniform1i(u.uSceneColor, 0)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, dofDepthTex)
        GLES30.glUniform1i(u.uSceneDepth, 1)

        GLES30.glUniform2f(u.uResolution, vpW.toFloat(), vpH.toFloat())
        GLES30.glUniform1f(u.uNear, 0.05f)
        GLES30.glUniform1f(u.uFar, 400f)
        GLES30.glUniform1f(u.uFocusDist, max(0.5f, focusDistance))
        GLES30.glUniform1f(u.uApertureStrength, apertureStrength)
        GLES30.glUniform1f(u.uMaxBlurPx, maxBlurPx)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, spaceQuadVbo)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 2 * 4, 0)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 6)

        GLES30.glDisableVertexAttribArray(0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glDepthMask(true)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
    }

    private fun releaseDofFbo() {
        val h = IntArray(1)
        if (dofFbo != 0) { h[0] = dofFbo; GLES30.glDeleteFramebuffers(1, h, 0) }
        if (dofColorTex != 0) { h[0] = dofColorTex; GLES30.glDeleteTextures(1, h, 0) }
        if (dofDepthTex != 0) { h[0] = dofDepthTex; GLES30.glDeleteTextures(1, h, 0) }
        dofFbo = 0
        dofColorTex = 0
        dofDepthTex = 0
        dofFboW = 0
        dofFboH = 0
    }

    private fun deleteProgramSafe(program: Int): Int {
        if (program != 0) GLES30.glDeleteProgram(program)
        return 0
    }

    fun release() {
        val h = IntArray(1)
        if (shadowFbo != 0) { h[0] = shadowFbo; GLES30.glDeleteFramebuffers(1, h, 0); shadowFbo = 0 }
        if (sbFboA != 0) { h[0] = sbFboA; GLES30.glDeleteFramebuffers(1, h, 0) }
        if (sbFboB != 0) { h[0] = sbFboB; GLES30.glDeleteFramebuffers(1, h, 0) }
        if (sbTexA != 0) { h[0] = sbTexA; GLES30.glDeleteTextures(1, h, 0) }
        if (sbTexB != 0) { h[0] = sbTexB; GLES30.glDeleteTextures(1, h, 0) }
        if (sbQuadVbo != 0) { h[0] = sbQuadVbo; GLES30.glDeleteBuffers(1, h, 0) }
        blurredShadowCache.values.forEach {
            h[0] = it
            GLES30.glDeleteTextures(1, h, 0)
        }
        blurredShadowCache.clear()
        blurredShadowTexKey.clear()
        if (bboxVbo != 0) { h[0] = bboxVbo; GLES30.glDeleteBuffers(1, h, 0); bboxVbo = 0 }
        sbFboA = 0; sbFboB = 0; sbTexA = 0; sbTexB = 0; sbQuadVbo = 0; lastAssetRegistryVersion = -1L
        if (shadowDepthTex != 0) { h[0] = shadowDepthTex; GLES30.glDeleteTextures(1, h, 0); shadowDepthTex = 0 }
        if (gridVbo != 0 || dynamicLineVbo != 0 || spaceQuadVbo != 0 || ringVbo != 0) {
            GLES30.glDeleteBuffers(4, intArrayOf(gridVbo, dynamicLineVbo, spaceQuadVbo, ringVbo), 0)
            gridVbo = 0
            dynamicLineVbo = 0
            spaceQuadVbo = 0
            ringVbo = 0
        }
        releaseDofFbo()
        val pair = IntArray(2)
        gpuMeshes.values.forEach {
            pair[0] = it.vbo; pair[1] = it.ebo
            GLES30.glDeleteBuffers(2, pair, 0)
        }
        gpuTextures.values.forEach {
            h[0] = it
            GLES30.glDeleteTextures(1, h, 0)
        }
        gpuMeshes.clear()
        gpuTextures.clear()
        gpuTexturePremultiplied.clear()
        shadowProgram = deleteProgramSafe(shadowProgram)
        threeDShadowProgram = deleteProgramSafe(threeDShadowProgram)
        shadowBlurProgram = deleteProgramSafe(shadowBlurProgram)
        litProgram = deleteProgramSafe(litProgram)
        gridProgram = deleteProgramSafe(gridProgram)
        gizmoProgram = deleteProgramSafe(gizmoProgram)
        spaceBgProgram = deleteProgramSafe(spaceBgProgram)
        skyProgram = deleteProgramSafe(skyProgram)
        naturalGroundProgram = deleteProgramSafe(naturalGroundProgram)
        dofProgram = deleteProgramSafe(dofProgram)
    }
}
