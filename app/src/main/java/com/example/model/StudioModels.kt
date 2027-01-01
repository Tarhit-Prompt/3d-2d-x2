package com.example.model

import kotlin.math.max
import kotlin.math.min

data class Vec3(
    val x: Float = 0f,
    val y: Float = 0f,
    val z: Float = 0f
) {
    operator fun plus(other: Vec3) = Vec3(x + other.x, y + other.y, z + other.z)
    operator fun minus(other: Vec3) = Vec3(x - other.x, y - other.y, z - other.z)
    operator fun times(s: Float) = Vec3(x * s, y * s, z * s)
}

data class Transform3D(
    val position: Vec3 = Vec3(0f, 0f, 0f),
    val rotationDeg: Vec3 = Vec3(0f, 0f, 0f),
    val scale: Vec3 = Vec3(1f, 1f, 1f)
)

enum class ObjectType(val label: String) {
    CUBE("Cube"),
    SPHERE("Sphere"),
    CYLINDER("Cylinder"),
    CONE("Cone"),
    TORUS("Torus"),
    PLANE("Plane"),
    IMAGE_2D("2D Image"),
    MODEL_3D("3D Model")
}

data class LayerGroup(
    val id: String,
    val name: String,
    val expanded: Boolean = true,
    val visible: Boolean = true,
    val locked: Boolean = false
)

enum class FollowCameraMode(val label: String, val shortLabel: String) {
    OFF("Off", "Off"),
    UPRIGHT_Y("Upright (Y)", "Y-Follow"),
    FULL_SCREEN("Screen Lock", "Screen")
}

enum class ThreeDShadowPreset(val label: String) {
    ATTACHED("Attached"),
    EXTRUDED_PROJECTION("Shape"),
    FLOOR_LINE("Floor Line")
}

data class ThreeDShadowConfig(
    val enabled: Boolean = false,
    val preset: ThreeDShadowPreset = ThreeDShadowPreset.ATTACHED,
    val opacity: Float = 0.65f,       // 0f..1f (0..100%)
    val stretch: Float = 1.15f,       // 0.15f..3.50f (15..350%)
    val expand: Float = 0.10f,        // 0f..2.0f (0..200%)
    val hardness: Float = 0.55f,      // 0f..1f (0..100%)
    val blur: Float = 18f,            // 0f..100f
    val angleDeg: Float = 35f,        // 0f..360f
    val distance: Float = 0f,         // 0f..700f (mapped to world units in 3D space)
    val offsetX: Float = 0f,          // -500f..500f
    val offsetY: Float = 0f,          // -500f..500f
    val autoColor: Boolean = true,
    val manualColorArgb: Long = 0xFF000000
)

data class SceneObject(
    val id: String,
    val name: String,
    val type: ObjectType,
    val transform: Transform3D = Transform3D(),
    val colorArgb: Long = 0xFFE4E4E7,
    val opacity: Float = 1.0f,
    val visible: Boolean = true,
    val locked: Boolean = false,
    val castShadow: Boolean = true,
    val threeDShadow: ThreeDShadowConfig = ThreeDShadowConfig(),
    val followCameraMode: FollowCameraMode = FollowCameraMode.OFF,
    val groupId: String? = null,
    val textureKey: String? = null,
    val meshKey: String? = null,
    val aspectRatio: Float = 1f,
    val localBoundsMin: Vec3 = Vec3(-0.5f, 0f, -0.5f),
    val localBoundsMax: Vec3 = Vec3(0.5f, 1f, 0.5f)
) {
    fun worldCenter(): Vec3 {
        val localMid = Vec3(
            (localBoundsMin.x + localBoundsMax.x) * 0.5f * transform.scale.x,
            (localBoundsMin.y + localBoundsMax.y) * 0.5f * transform.scale.y,
            (localBoundsMin.z + localBoundsMax.z) * 0.5f * transform.scale.z
        )
        return transform.position + localMid
    }

    fun worldRadius(): Float {
        val dx = (localBoundsMax.x - localBoundsMin.x) * 0.5f * kotlin.math.abs(transform.scale.x)
        val dy = (localBoundsMax.y - localBoundsMin.y) * 0.5f * kotlin.math.abs(transform.scale.y)
        val dz = (localBoundsMax.z - localBoundsMin.z) * 0.5f * kotlin.math.abs(transform.scale.z)
        return max(0.35f, kotlin.math.sqrt(dx * dx + dy * dy + dz * dz))
    }
}

enum class TransformTool {
    NONE, MOVE, ROTATE, SCALE
}

enum class ActiveSheet {
    NONE, MOVE, ROTATE, SCALE, CAMERA, CAMERA_ANGLE, CAMERA_MOVEMENT, AUTO_FOCUS, LIGHT, ENVIRONMENT, ADD_ASSET, CAMERA_PREVIEW, SETTINGS, SHADOW_3D
}

enum class CameraSheetTab {
    ANGLE, MOVEMENT
}

enum class CameraControlTarget {
    VIEWPORT, SCENE_CAMERA
}

enum class EnvironmentMode(val label: String) {
    DEFAULT("Default"),
    NATURAL("Natural"),
    GRASS_GRID("Grass Grid"),
    CUSTOM_MODEL("Import Model")
}

enum class NaturalSkyboxMode(val label: String, val subtitle: String, val index: Int) {
    DAYLIGHT("Daylight", "Crisp azure sky & bright clouds", 0),
    SUNSET("Sunset", "Golden amber dusk & violet horizon", 1),
    OVERCAST("Overcast", "Soft silver cloud cover & mist", 2),
    MIDNIGHT("Midnight", "Starlit cosmos, moon & cool haze", 3)
}

enum class CameraAspectRatio(val label: String, val ratio: Float?) {
    RATIO_16_9("16:9", 16f / 9f),
    RATIO_9_16("9:16", 9f / 16f),
    RATIO_1_1("1:1", 1f),
    RATIO_4_3("4:3", 4f / 3f),
    RATIO_3_4("3:4", 3f / 4f),
    FREE("Free Mode", null)
}

enum class CameraAnglePreset(
    val label: String,
    val azimuthDeg: Float,
    val elevationDeg: Float,
    val distance: Float,
    val fovDeg: Float,
    val rollDeg: Float = 0f
) {
    FRONT("Front", 0f, 8f, 6.5f, 45f),
    BACK("Back", 180f, 8f, 6.5f, 45f),
    LEFT("Left", -90f, 8f, 6.5f, 45f),
    RIGHT("Right", 90f, 8f, 6.5f, 45f),
    THREE_QUARTER("3/4 Hero", 38f, 20f, 6.2f, 45f),
    HERO_LOW("Hero Low 3/4", 32f, -12f, 4.8f, 54f),
    EYE_LEVEL("Eye Level", 0f, 2f, 5.8f, 45f),
    LOW_ANGLE("Low Angle", 28f, -14f, 5.2f, 52f),
    WORMS_EYE("Worm's Eye", 15f, -38f, 4.4f, 60f),
    HIGH_ANGLE("High Angle", 38f, 52f, 7.2f, 45f),
    BIRDS_EYE("Bird's Eye", 25f, 74f, 9.5f, 48f),
    TOP("Top-Down 90°", 0f, 88f, 7.5f, 45f),
    BOTTOM("Bottom", 0f, -75f, 7.5f, 45f),
    ISOMETRIC("Isometric", 45f, 35.264f, 7.5f, 40f),
    EXTREME_WIDE("Extreme Wide", 34f, 18f, 15.0f, 62f),
    WIDE_SHOT("Wide Shot", 30f, 14f, 10.5f, 54f),
    MEDIUM_WIDE("Medium Wide", 26f, 12f, 7.8f, 46f),
    MEDIUM("Medium Shot", 18f, 10f, 5.4f, 42f),
    MEDIUM_CLOSE("Medium Close", 12f, 8f, 3.8f, 36f),
    CLOSE_UP("Close-Up", 10f, 6f, 2.7f, 32f),
    EXTREME_CLOSE("Macro Close", 6f, 4f, 1.8f, 28f),
    OVER_SHOULDER("Over Shoulder", 142f, 12f, 4.2f, 44f),
    DUTCH_TILT("Dutch Left", 35f, 16f, 6.0f, 48f, -15f),
    DUTCH_RIGHT("Dutch Right", -35f, 16f, 6.0f, 48f, 15f)
}

enum class MovementCategory(val label: String) {
    ORBIT("Orbit"),
    DOLLY("Dolly & Zoom"),
    PAN_TRACK("Pan & Track"),
    AERIAL("Aerial & Crane"),
    CINEMATIC("Cinematic")
}

enum class CameraMovementPreset(
    val label: String,
    val category: MovementCategory
) {
    ORBIT_360("360° Orbit", MovementCategory.ORBIT),
    ORBIT_LEFT("Orbit Left", MovementCategory.ORBIT),
    ORBIT_RIGHT("Orbit Right", MovementCategory.ORBIT),
    ARC_SHOT("Arc Shot", MovementCategory.ORBIT),
    CINEMATIC_ORBIT("Cinematic Orbit", MovementCategory.ORBIT),
    TURNTABLE("Slow Turntable", MovementCategory.ORBIT),

    DOLLY_IN("Dolly In", MovementCategory.DOLLY),
    DOLLY_OUT("Dolly Out", MovementCategory.DOLLY),
    SLOW_PUSH("Slow Push-In", MovementCategory.DOLLY),
    PULL_BACK("Pull-Back Reveal", MovementCategory.DOLLY),
    DOLLY_ZOOM("Dolly Zoom (Vertigo)", MovementCategory.DOLLY),
    CRASH_ZOOM("Crash Zoom", MovementCategory.DOLLY),

    PAN_LEFT("Pan Left", MovementCategory.PAN_TRACK),
    PAN_RIGHT("Pan Right", MovementCategory.PAN_TRACK),
    WHIP_PAN("Whip Pan", MovementCategory.PAN_TRACK),
    TRACK_LEFT("Track Left", MovementCategory.PAN_TRACK),
    TRACK_RIGHT("Track Right", MovementCategory.PAN_TRACK),
    TILT_UP("Tilt Up", MovementCategory.PAN_TRACK),
    TILT_DOWN("Tilt Down", MovementCategory.PAN_TRACK),
    PEDESTAL_UP("Pedestal Rise", MovementCategory.PAN_TRACK),

    DRONE_CRANE("Drone Crane", MovementCategory.AERIAL),
    DRONE_RISE("Drone Ascend", MovementCategory.AERIAL),
    DRONE_DIVE("Drone Dive", MovementCategory.AERIAL),
    SPIRAL_UP("Spiral Up", MovementCategory.AERIAL),
    SPIRAL_DOWN("Spiral Down", MovementCategory.AERIAL),

    FPV_SWOOP("FPV Swoop", MovementCategory.CINEMATIC),
    FIGURE_EIGHT("Figure-8 Drift", MovementCategory.CINEMATIC),
    HANDHELD_DRIFT("Handheld Sway", MovementCategory.CINEMATIC)
}

data class CameraRigState(
    val azimuthDeg: Float = 38f,
    val elevationDeg: Float = 26f,
    val distance: Float = 7.2f,
    val fovDeg: Float = 45f,
    val panX: Float = 0f,
    val panY: Float = 0.6f,
    val panZ: Float = 0f,
    val rollDeg: Float = 0f,
    val dofEnabled: Boolean = false,
    val apertureFStop: Float = 2.8f,
    val focusDistance: Float = 0f // 0f = Auto focus on target/selected subject
)

enum class RecordingMode(val label: String, val subtitle: String) {
    FRAME_BY_FRAME("Frame-by-Frame", "Exact offline render · Zero frame drop"),
    LIVE("Live Record", "Real-time MediaCodec surface capture")
}

enum class RecordingFps(val value: Int, val label: String) {
    FPS_30(30, "30 FPS"),
    FPS_60(60, "60 FPS")
}

data class CameraRecordingState(
    val mode: RecordingMode = RecordingMode.FRAME_BY_FRAME,
    val fps: RecordingFps = RecordingFps.FPS_30,
    val isRecording: Boolean = false,
    val isFinalizing: Boolean = false,
    val progress: Float = 0f,
    val currentFrame: Int = 0,
    val totalFrames: Int = 0,
    val elapsedSec: Float = 0f,
    val lastSavedLabel: String? = null,
    val errorMessage: String? = null
)

data class CameraAnimationState(
    val isPlaying: Boolean = false,
    val loop: Boolean = true,
    val durationSec: Float = 4.0f,
    val speedMultiplier: Float = 1.0f,
    val preset: CameraMovementPreset = CameraMovementPreset.ORBIT_360,
    val subjectTracking: Boolean = true,
    val progress: Float = 0f,
    val pauseRemainingSec: Float = 0f,
    val startTimeNs: Long = 0L
)

data class LightSettings(
    val autoMode: Boolean = true,
    val azimuthDeg: Float = 45f,
    val elevationDeg: Float = 54f,
    val intensity: Float = 1.25f,
    val colorTempK: Float = 5600f,
    val distance: Float = 12f
) {
    fun computeRgb(): FloatArray {
        // Kelvin to approximate linear RGB tint (2700K warm -> 6500K neutral -> 10000K cool)
        val temp = colorTempK.coerceIn(2500f, 10000f) / 100f
        val r: Float
        val g: Float
        val b: Float
        if (temp <= 66f) {
            r = 1f
            g = ((99.4708f * kotlin.math.ln(temp) - 161.11957f) / 255f).coerceIn(0f, 1f)
            b = if (temp <= 19f) 0f else ((138.5177f * kotlin.math.ln(temp - 10f) - 305.0448f) / 255f).coerceIn(0f, 1f)
        } else {
            r = ((329.69873f * Math.pow((temp - 60f).toDouble(), -0.13320476).toFloat()) / 255f).coerceIn(0f, 1f)
            g = ((288.12216f * Math.pow((temp - 60f).toDouble(), -0.07551485).toFloat()) / 255f).coerceIn(0f, 1f)
            b = 1f
        }
        return floatArrayOf(r, g, b)
    }
}

data class RenderSettings(
    val showGrid: Boolean = true,
    val snapToGrid: Boolean = false,
    val gridStep: Float = 0.5f,
    val rotationSnapDeg: Float = 15f,
    val showSceneCameraObject: Boolean = true,
    val image2dShadows: Boolean = false,
    val object3dShadows: Boolean = true,
    val unlockedFps: Boolean = true,
    val antiAliasing: Boolean = true
)

data class StudioUiState(
    val objects: List<SceneObject> = emptyList(),
    val layerGroups: List<LayerGroup> = emptyList(),
    val soloLayerId: String? = null,
    val selectedIds: Set<String> = emptySet(),
    val multiSelectMode: Boolean = false,
    val sceneCameraSelected: Boolean = false,
    val activeTool: TransformTool = TransformTool.MOVE,
    val activeSheet: ActiveSheet = ActiveSheet.NONE,
    val cameraSheetTab: CameraSheetTab = CameraSheetTab.ANGLE,
    val cameraControlTarget: CameraControlTarget = CameraControlTarget.VIEWPORT,
    val layersPanelOpen: Boolean = false,
    val menuPanelOpen: Boolean = false,
    val gestureGuideOpen: Boolean = false,
    val creditsDialogOpen: Boolean = false,
    val handToolEnabled: Boolean = false,
    val workspaceFullscreen: Boolean = false,
    val cameraPreviewFullscreen: Boolean = false,
    val previewOverlayTab: CameraSheetTab? = null,
    val editorCamera: CameraRigState = CameraRigState(),
    val sceneCamera: CameraRigState = CameraRigState(
        azimuthDeg = 25f,
        elevationDeg = 18f,
        distance = 6.0f,
        fovDeg = 45f,
        panY = 0.7f
    ),
    val cameraAnimation: CameraAnimationState = CameraAnimationState(),
    val recording: CameraRecordingState = CameraRecordingState(),
    val selectedAspectRatio: CameraAspectRatio = CameraAspectRatio.RATIO_16_9,
    val freeAspectRatio: Float = 1.5f,
    val environmentMode: EnvironmentMode = EnvironmentMode.DEFAULT,
    val naturalSkyboxMode: NaturalSkyboxMode = NaturalSkyboxMode.DAYLIGHT,
    val fogDensity: Float = 0.28f,
    val grassQuantity: Float = 0.45f,
    val customEnvironmentName: String? = null,
    val customEnvironmentMeshKey: String? = null,
    val lightSettings: LightSettings = LightSettings(),
    val renderSettings: RenderSettings = RenderSettings(),
    val canUndoTransform: Boolean = false,
    val canRedoTransform: Boolean = false,
    val undoTransformLabel: String? = null,
    val redoTransformLabel: String? = null,
    val statusBanner: String? = null
) {
    fun effectiveAspectRatio(): Float {
        return selectedAspectRatio.ratio ?: freeAspectRatio.coerceIn(0.4f, 2.5f)
    }

    fun isEffectivelyVisible(obj: SceneObject): Boolean {
        if (!obj.visible) return false
        val group = obj.groupId?.let { gid -> layerGroups.find { it.id == gid } }
        if (group != null && !group.visible) return false
        val solo = soloLayerId
        if (solo != null && obj.id != solo && obj.groupId != solo) return false
        return true
    }

    fun isEffectivelyLocked(obj: SceneObject): Boolean {
        if (obj.locked) return true
        val group = obj.groupId?.let { gid -> layerGroups.find { it.id == gid } }
        return group?.locked == true
    }

    fun combinedSelectionCenter(): Vec3? {
        val selected = objects.filter { it.id in selectedIds && isEffectivelyVisible(it) }
        if (selected.isEmpty()) return null
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var minZ = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var maxZ = Float.NEGATIVE_INFINITY
        for (obj in selected) {
            val c = obj.worldCenter()
            val r = obj.worldRadius()
            minX = min(minX, c.x - r * 0.5f)
            minY = min(minY, c.y - r * 0.5f)
            minZ = min(minZ, c.z - r * 0.5f)
            maxX = max(maxX, c.x + r * 0.5f)
            maxY = max(maxY, c.y + r * 0.5f)
            maxZ = max(maxZ, c.z + r * 0.5f)
        }
        return Vec3((minX + maxX) * 0.5f, (minY + maxY) * 0.5f, (minZ + maxZ) * 0.5f)
    }
}
