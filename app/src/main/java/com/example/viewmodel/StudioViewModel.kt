package com.example.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.engine.AssetRegistry
import com.example.engine.MeshFactory
import com.example.engine.CameraMath
import com.example.model.RecordingMode
import com.example.model.RecordingFps
import com.example.engine.CameraVideoRecorder
import com.example.engine.GizmoHandle
import com.example.engine.ImageAssetLoader
import com.example.engine.ModelImporter
import com.example.engine.Ray
import com.example.engine.Raycaster
import com.example.model.ActiveSheet
import com.example.model.CameraAnglePreset
import com.example.model.CameraAspectRatio
import com.example.model.CameraControlTarget
import com.example.model.CameraMovementPreset
import com.example.model.CameraRigState
import com.example.model.CameraSheetTab
import com.example.model.EnvironmentMode
import com.example.model.FollowCameraMode
import com.example.model.LayerGroup
import com.example.model.LightSettings
import com.example.model.NaturalSkyboxMode
import com.example.model.ObjectType
import com.example.model.RenderSettings
import com.example.model.SceneObject
import com.example.model.StudioUiState
import com.example.model.Transform3D
import com.example.model.TransformTool
import com.example.model.Vec3
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.cos
import kotlin.math.round
import kotlin.math.sin

class StudioViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(createInitialState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    private val _fpsFlow = MutableStateFlow(0)
    val fpsFlow: StateFlow<Int> = _fpsFlow.asStateFlow()

    private val _displayRefreshHzFlow = MutableStateFlow(60)
    val displayRefreshHzFlow: StateFlow<Int> = _displayRefreshHzFlow.asStateFlow()

    private var animationJob: Job? = null
    private var statusClearJob: Job? = null

    private data class TransformUndoStep(
        val label: String,
        val before: Map<String, Transform3D>,
        val after: Map<String, Transform3D>
    )

    private val undoStack = ArrayDeque<TransformUndoStep>()
    private val redoStack = ArrayDeque<TransformUndoStep>()
    private val maxHistorySize = 60

    private var activeTransformSessionBefore: Map<String, Transform3D>? = null
    private var activeTransformSessionLabel: String = "Transform"
    private var dragAccumMove: Vec3 = Vec3()
    private var dragAccumRot: Vec3 = Vec3()
    private var dragAccumScale: Vec3 = Vec3()

    private fun createInitialState(): StudioUiState {
        val starterCube = SceneObject(
            id = "starter_cube",
            name = "Studio Cube",
            type = ObjectType.CUBE,
            transform = Transform3D(position = Vec3(0f, 0f, 0f)),
            colorArgb = 0xFFE4E4E7,
            localBoundsMin = Vec3(-0.5f, 0f, -0.5f),
            localBoundsMax = Vec3(0.5f, 1f, 0.5f)
        )
        return StudioUiState(
            objects = listOf(starterCube),
            selectedIds = setOf(starterCube.id),
            activeTool = TransformTool.MOVE
        )
    }

    fun showStatus(message: String) {
        _uiState.update { it.copy(statusBanner = message) }
        statusClearJob?.cancel()
        statusClearJob = viewModelScope.launch {
            delay(2800)
            _uiState.update { it.copy(statusBanner = null) }
        }
    }

    fun updateFps(fps: Int) {
        val clamped = fps.coerceAtLeast(0)
        if (_fpsFlow.value != clamped) {
            _fpsFlow.value = clamped
        }
    }

    fun updateDisplayRefreshHz(hz: Int) {
        val clamped = hz.coerceIn(30, 240)
        if (_displayRefreshHzFlow.value != clamped) {
            _displayRefreshHzFlow.value = clamped
        }
    }

    // --- Toolbar & Panel Controls ---

    fun toggleTransformTool(tool: TransformTool) {
        _uiState.update { s ->
            val next = if (s.activeTool == tool) TransformTool.NONE else tool
            s.copy(activeTool = next, activeSheet = ActiveSheet.NONE)
        }
    }

    fun openBottomSheet(sheet: ActiveSheet) {
        _uiState.update { s ->
            val next = if (s.activeSheet == sheet) ActiveSheet.NONE else sheet
            s.copy(
                activeSheet = next,
                layersPanelOpen = false,
                menuPanelOpen = false
            )
        }
    }

    fun closeBottomSheet() {
        _uiState.update { it.copy(activeSheet = ActiveSheet.NONE) }
    }

    fun setCameraSheetTab(tab: CameraSheetTab) {
        _uiState.update { it.copy(cameraSheetTab = tab) }
    }

    fun setCameraControlTarget(target: CameraControlTarget) {
        _uiState.update { s ->
            s.copy(
                cameraControlTarget = target,
                sceneCameraSelected = if (target == CameraControlTarget.SCENE_CAMERA) false else s.sceneCameraSelected
            )
        }
    }

    fun toggleLayersPanel() {
        _uiState.update { s ->
            s.copy(
                layersPanelOpen = !s.layersPanelOpen,
                menuPanelOpen = false,
                activeSheet = ActiveSheet.NONE
            )
        }
    }

    fun closeLayersPanel() {
        _uiState.update { it.copy(layersPanelOpen = false) }
    }

    fun toggleMenuPanel() {
        _uiState.update { s ->
            s.copy(
                menuPanelOpen = !s.menuPanelOpen,
                layersPanelOpen = false,
                activeSheet = ActiveSheet.NONE
            )
        }
    }

    fun closeMenuPanel() {
        _uiState.update { it.copy(menuPanelOpen = false) }
    }

    fun toggleWorkspaceFullscreen() {
        _uiState.update { it.copy(workspaceFullscreen = !it.workspaceFullscreen) }
    }

    fun openCameraPreviewPopup() {
        _uiState.update {
            it.copy(
                activeSheet = ActiveSheet.CAMERA_PREVIEW,
                layersPanelOpen = false,
                menuPanelOpen = false
            )
        }
    }

    fun enterFullscreenPreview() {
        _uiState.update {
            it.copy(
                cameraPreviewFullscreen = true,
                activeSheet = ActiveSheet.NONE,
                previewOverlayTab = null,
                layersPanelOpen = false,
                menuPanelOpen = false
            )
        }
    }

    fun exitFullscreenPreview() {
        _uiState.update {
            it.copy(
                cameraPreviewFullscreen = false,
                previewOverlayTab = null
            )
        }
    }

    fun togglePreviewOverlayTab(tab: CameraSheetTab) {
        _uiState.update { s ->
            s.copy(previewOverlayTab = if (s.previewOverlayTab == tab) null else tab)
        }
    }

    fun setGestureGuideOpen(open: Boolean) {
        _uiState.update { it.copy(gestureGuideOpen = open, menuPanelOpen = false) }
    }

    fun setCreditsDialogOpen(open: Boolean) {
        _uiState.update { it.copy(creditsDialogOpen = open, menuPanelOpen = false) }
    }

    // --- Viewport Camera & Touch Gestures ---

    fun orbitActiveCamera(dAzimuth: Float, dElevation: Float) {
        _uiState.update { s ->
            if (s.cameraControlTarget == CameraControlTarget.SCENE_CAMERA) {
                s.copy(
                    sceneCamera = s.sceneCamera.copy(
                        azimuthDeg = s.sceneCamera.azimuthDeg + dAzimuth,
                        elevationDeg = (s.sceneCamera.elevationDeg + dElevation).coerceIn(-86f, 86f)
                    )
                )
            } else {
                s.copy(
                    editorCamera = s.editorCamera.copy(
                        azimuthDeg = s.editorCamera.azimuthDeg + dAzimuth,
                        elevationDeg = (s.editorCamera.elevationDeg + dElevation).coerceIn(-86f, 86f)
                    )
                )
            }
        }
    }

    fun panActiveCamera(dxScreen: Float, dyScreen: Float) {
        _uiState.update { s ->
            val rig = if (s.cameraControlTarget == CameraControlTarget.SCENE_CAMERA) s.sceneCamera else s.editorCamera
            val speed = rig.distance * 0.0014f
            val azRad = Math.toRadians(rig.azimuthDeg.toDouble())
            val rightX = cos(azRad).toFloat()
            val rightZ = -sin(azRad).toFloat()
            val next = rig.copy(
                panX = rig.panX - rightX * dxScreen * speed,
                panY = (rig.panY + dyScreen * speed).coerceIn(-12f, 20f),
                panZ = rig.panZ - rightZ * dxScreen * speed
            )
            if (s.cameraControlTarget == CameraControlTarget.SCENE_CAMERA) {
                s.copy(sceneCamera = next)
            } else {
                s.copy(editorCamera = next)
            }
        }
    }

    fun toggleHandTool() {
        _uiState.update { s ->
            s.copy(handToolEnabled = !s.handToolEnabled)
        }
    }

    fun setHandToolEnabled(enabled: Boolean) {
        _uiState.update { s ->
            s.copy(handToolEnabled = enabled)
        }
    }

    fun zoomActiveCamera(scaleFactor: Float) {
        if (!scaleFactor.isFinite() || scaleFactor <= 0f) return
        val safeFactor = scaleFactor.coerceIn(0.25f, 4.0f)
        _uiState.update { s ->
            val rig = if (s.cameraControlTarget == CameraControlTarget.SCENE_CAMERA) s.sceneCamera else s.editorCamera
            val currentDist = if (rig.distance.isFinite() && rig.distance > 0.05f) rig.distance else 7.2f
            val nextDist = (currentDist * safeFactor).coerceIn(0.25f, 180f)
            val next = rig.copy(distance = nextDist)
            if (s.cameraControlTarget == CameraControlTarget.SCENE_CAMERA) {
                s.copy(sceneCamera = next)
            } else {
                s.copy(editorCamera = next)
            }
        }
    }

    fun resetViewToNormal() {
        stopMovement()
        _uiState.update { s ->
            if (s.cameraControlTarget == CameraControlTarget.SCENE_CAMERA) {
                s.copy(
                    sceneCamera = CameraRigState(
                        azimuthDeg = 25f,
                        elevationDeg = 18f,
                        distance = 6.0f,
                        fovDeg = 45f,
                        panY = 0.7f
                    )
                )
            } else {
                s.copy(editorCamera = CameraRigState())
            }
        }
    }

    fun handleViewportTap(ray: Ray?) {
        if (ray == null) return
        val s = _uiState.value
        val visibleObjs = s.objects.filter { s.isEffectivelyVisible(it) }
        val hit = Raycaster.hitTestObjects(ray, visibleObjs)
        val hitObjDist = hit?.let {
            Raycaster.hitTestSphere(ray, it.worldCenter(), it.worldRadius() * 1.08f)
        } ?: Float.POSITIVE_INFINITY

        val hitCamDist = if (s.renderSettings.showSceneCameraObject && !s.cameraPreviewFullscreen) {
            val scRig = CameraMath.applyAnimation(s.sceneCamera, s.cameraAnimation, s.combinedSelectionCenter())
            val camEye = CameraMath.computeEye(scRig)
            Raycaster.hitTestSphere(ray, camEye, 0.58f) ?: Float.POSITIVE_INFINITY
        } else {
            Float.POSITIVE_INFINITY
        }

        if (hitCamDist < hitObjDist && hitCamDist.isFinite()) {
            val prevCenter = if (s.cameraAnimation.subjectTracking) s.combinedSelectionCenter() else null
            _uiState.update { cur ->
                val lockedEditor = if (prevCenter != null) {
                    cur.editorCamera.copy(panX = prevCenter.x, panY = prevCenter.y, panZ = prevCenter.z)
                } else cur.editorCamera
                val lockedScene = if (prevCenter != null) {
                    cur.sceneCamera.copy(panX = prevCenter.x, panY = prevCenter.y, panZ = prevCenter.z)
                } else cur.sceneCamera
                cur.copy(
                    sceneCameraSelected = true,
                    selectedIds = emptySet(),
                    editorCamera = lockedEditor,
                    sceneCamera = lockedScene
                )
            }
        } else if (hit != null) {
            if (s.multiSelectMode) {
                toggleObjectSelection(hit.id)
            } else {
                _uiState.update { it.copy(sceneCameraSelected = false, selectedIds = setOf(hit.id)) }
            }
        } else if (!s.multiSelectMode) {
            val prevCenter = if (s.cameraAnimation.subjectTracking) s.combinedSelectionCenter() else null
            _uiState.update { cur ->
                val lockedEditor = if (prevCenter != null) {
                    cur.editorCamera.copy(panX = prevCenter.x, panY = prevCenter.y, panZ = prevCenter.z)
                } else cur.editorCamera
                val lockedScene = if (prevCenter != null) {
                    cur.sceneCamera.copy(panX = prevCenter.x, panY = prevCenter.y, panZ = prevCenter.z)
                } else cur.sceneCamera
                cur.copy(
                    sceneCameraSelected = false,
                    selectedIds = emptySet(),
                    editorCamera = lockedEditor,
                    sceneCamera = lockedScene
                )
            }
        }
    }

    private fun computeScreenSpaceFreeMoveDelta(
        targetPos: Vec3,
        camEye: Vec3,
        rig: CameraRigState,
        dx: Float,
        dy: Float,
        viewH: Float
    ): Vec3 {
        val safeDx = dx.coerceIn(-80f, 80f)
        val safeDy = dy.coerceIn(-80f, 80f)
        val ox = targetPos.x - camEye.x
        val oy = targetPos.y - camEye.y
        val oz = targetPos.z - camEye.z
        val distToCam = kotlin.math.sqrt(ox * ox + oy * oy + oz * oz).coerceIn(0.4f, 60f)
        val halfFovTan = kotlin.math.tan(Math.toRadians(rig.fovDeg.coerceIn(12f, 110f) * 0.5)).toFloat()
        val worldPerPx = (2f * distToCam * halfFovTan) / viewH.coerceAtLeast(320f)
        val az = Math.toRadians(rig.azimuthDeg.toDouble())
        val el = Math.toRadians(rig.elevationDeg.coerceIn(-86f, 86f).toDouble())
        val rightX = cos(az).toFloat()
        val rightZ = -sin(az).toFloat()
        val sinEl = sin(el).toFloat()
        val cosEl = cos(el).toFloat()
        val upX = -sin(az).toFloat() * sinEl
        val upY = cosEl
        val upZ = -cos(az).toFloat() * sinEl
        return Vec3(
            x = (rightX * safeDx - upX * safeDy) * worldPerPx,
            y = (-upY * safeDy) * worldPerPx,
            z = (rightZ * safeDx - upZ * safeDy) * worldPerPx
        )
    }

    private fun cleanFloat(v: Float): Float = if (kotlin.math.abs(v) < 1e-5f) 0f else v

    private fun snapValue(v: Float, step: Float): Float {
        val s = step.coerceAtLeast(0.01f)
        return cleanFloat(round(v / s) * s)
    }

    private fun syncUndoState() {
        _uiState.update { s ->
            s.copy(
                canUndoTransform = undoStack.isNotEmpty(),
                canRedoTransform = redoStack.isNotEmpty(),
                undoTransformLabel = undoStack.lastOrNull()?.label,
                redoTransformLabel = redoStack.lastOrNull()?.label
            )
        }
    }

    private fun pushTransformUndoStep(label: String, before: Map<String, Transform3D>, after: Map<String, Transform3D>) {
        if (before.isEmpty() || after.isEmpty()) return
        val changed = before.any { (id, prev) -> after[id] != null && after[id] != prev }
        if (!changed) return

        undoStack.addLast(TransformUndoStep(label, before, after))
        while (undoStack.size > maxHistorySize) {
            undoStack.removeFirst()
        }
        redoStack.clear()
        syncUndoState()
    }

    private fun clearTransformHistory() {
        undoStack.clear()
        redoStack.clear()
        activeTransformSessionBefore = null
        dragAccumMove = Vec3()
        dragAccumRot = Vec3()
        dragAccumScale = Vec3()
        syncUndoState()
    }

    fun beginGizmoTransform(handle: GizmoHandle = GizmoHandle.CENTER_FREE) {
        val s = _uiState.value
        if (s.sceneCameraSelected) {
            if (s.cameraAnimation.isPlaying) stopMovement()
            activeTransformSessionBefore = null
            return
        }
        val editable = s.objects.filter { it.id in s.selectedIds && !s.isEffectivelyLocked(it) }
        if (editable.isEmpty()) {
            activeTransformSessionBefore = null
            return
        }
        activeTransformSessionBefore = editable.associate { it.id to it.transform }
        activeTransformSessionLabel = when (s.activeTool) {
            TransformTool.MOVE -> "Move"
            TransformTool.ROTATE -> "Rotate"
            TransformTool.SCALE -> "Scale"
            TransformTool.NONE -> "Transform"
        }
        dragAccumMove = Vec3()
        dragAccumRot = Vec3()
        dragAccumScale = Vec3()
    }

    fun endGizmoTransform() {
        val before = activeTransformSessionBefore ?: return
        val label = activeTransformSessionLabel
        activeTransformSessionBefore = null
        dragAccumMove = Vec3()
        dragAccumRot = Vec3()
        dragAccumScale = Vec3()

        val after = _uiState.value.objects
            .filter { it.id in before.keys }
            .associate { it.id to it.transform }
        pushTransformUndoStep(label, before, after)
    }

    fun undoTransform() {
        if (activeTransformSessionBefore != null) endGizmoTransform()
        val step = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(step)
        _uiState.update { s ->
            val restoredIds = step.before.keys.filter { id -> s.objects.any { it.id == id } }.toSet()
            s.copy(
                objects = s.objects.map { obj ->
                    val prev = step.before[obj.id]
                    if (prev != null) obj.copy(transform = prev) else obj
                },
                selectedIds = if (restoredIds.isNotEmpty()) restoredIds else s.selectedIds,
                canUndoTransform = undoStack.isNotEmpty(),
                canRedoTransform = redoStack.isNotEmpty(),
                undoTransformLabel = undoStack.lastOrNull()?.label,
                redoTransformLabel = redoStack.lastOrNull()?.label
            )
        }
        showStatus("Undid ${step.label}")
    }

    fun redoTransform() {
        if (activeTransformSessionBefore != null) endGizmoTransform()
        val step = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(step)
        _uiState.update { s ->
            val restoredIds = step.after.keys.filter { id -> s.objects.any { it.id == id } }.toSet()
            s.copy(
                objects = s.objects.map { obj ->
                    val next = step.after[obj.id]
                    if (next != null) obj.copy(transform = next) else obj
                },
                selectedIds = if (restoredIds.isNotEmpty()) restoredIds else s.selectedIds,
                canUndoTransform = undoStack.isNotEmpty(),
                canRedoTransform = redoStack.isNotEmpty(),
                undoTransformLabel = undoStack.lastOrNull()?.label,
                redoTransformLabel = redoStack.lastOrNull()?.label
            )
        }
        showStatus("Redid ${step.label}")
    }

    fun handleGizmoDrag(
        handle: GizmoHandle,
        dx: Float,
        dy: Float,
        viewW: Float,
        viewH: Float,
        vpMatrix: FloatArray,
        camEye: Vec3
    ) {
        val s = _uiState.value
        if (s.sceneCameraSelected && !s.cameraPreviewFullscreen) {
            val scRig = s.sceneCamera
            val eye = CameraMath.computeEye(scRig)
            when (s.activeTool) {
                TransformTool.MOVE -> {
                    val sens = 0.012f
                    val delta = when (handle) {
                        GizmoHandle.AXIS_X -> Vec3(
                            Raycaster.projectScreenDeltaToAxis(eye, Vec3(1f, 0f, 0f), dx, dy, viewW, viewH, vpMatrix, sens),
                            0f, 0f
                        )
                        GizmoHandle.AXIS_Y -> Vec3(
                            0f,
                            Raycaster.projectScreenDeltaToAxis(eye, Vec3(0f, 1f, 0f), dx, dy, viewW, viewH, vpMatrix, sens),
                            0f
                        )
                        GizmoHandle.AXIS_Z -> Vec3(
                            0f, 0f,
                            Raycaster.projectScreenDeltaToAxis(eye, Vec3(0f, 0f, 1f), dx, dy, viewW, viewH, vpMatrix, sens)
                        )
                        GizmoHandle.CENTER_FREE -> {
                            computeScreenSpaceFreeMoveDelta(
                                targetPos = eye,
                                camEye = camEye,
                                rig = s.editorCamera,
                                dx = dx,
                                dy = dy,
                                viewH = viewH
                            )
                        }
                        else -> Vec3()
                    }
                    _uiState.update { curr ->
                        curr.copy(
                            sceneCamera = curr.sceneCamera.copy(
                                panX = curr.sceneCamera.panX + delta.x,
                                panY = curr.sceneCamera.panY + delta.y,
                                panZ = curr.sceneCamera.panZ + delta.z
                            )
                        )
                    }
                }
                TransformTool.ROTATE -> {
                    val rotAmount = (dx - dy) * 0.35f
                    val dAz = if (handle == GizmoHandle.AXIS_Y) rotAmount else 0f
                    val dEl = if (handle == GizmoHandle.AXIS_X) rotAmount else 0f
                    val dRoll = if (handle == GizmoHandle.AXIS_Z || handle == GizmoHandle.SCREEN_RING) rotAmount else 0f
                    _uiState.update { curr ->
                        val base = curr.sceneCamera
                        val curEye = CameraMath.computeEye(base)
                        curr.copy(
                            sceneCamera = CameraMath.rigWithFixedEye(
                                eye = curEye,
                                azimuthDeg = base.azimuthDeg + dAz,
                                elevationDeg = base.elevationDeg + dEl,
                                rollDeg = base.rollDeg + dRoll,
                                base = base
                            )
                        )
                    }
                }
                else -> Unit
            }
            return
        }
        val center = s.combinedSelectionCenter() ?: return
        val selected = s.objects.filter { it.id in s.selectedIds && !s.isEffectivelyLocked(it) }
        if (selected.isEmpty()) return

        if (activeTransformSessionBefore == null) {
            beginGizmoTransform(handle)
        }
        val baseMap = activeTransformSessionBefore ?: return

        val snap = s.renderSettings.snapToGrid
        val gridStep = s.renderSettings.gridStep.coerceIn(0.05f, 10f)
        val rotSnapDeg = s.renderSettings.rotationSnapDeg.coerceIn(1f, 90f)
        val scaleStep = 0.25f

        when (s.activeTool) {
            TransformTool.MOVE -> {
                val sens = 0.012f
                val delta = when (handle) {
                    GizmoHandle.AXIS_X -> Vec3(
                        Raycaster.projectScreenDeltaToAxis(center, Vec3(1f, 0f, 0f), dx, dy, viewW, viewH, vpMatrix, sens),
                        0f, 0f
                    )
                    GizmoHandle.AXIS_Y -> Vec3(
                        0f,
                        Raycaster.projectScreenDeltaToAxis(center, Vec3(0f, 1f, 0f), dx, dy, viewW, viewH, vpMatrix, sens),
                        0f
                    )
                    GizmoHandle.AXIS_Z -> Vec3(
                        0f, 0f,
                        Raycaster.projectScreenDeltaToAxis(center, Vec3(0f, 0f, 1f), dx, dy, viewW, viewH, vpMatrix, sens)
                    )
                    GizmoHandle.CENTER_FREE -> {
                        val activeRig = if (s.cameraControlTarget == CameraControlTarget.SCENE_CAMERA) s.sceneCamera else s.editorCamera
                        computeScreenSpaceFreeMoveDelta(
                            targetPos = center,
                            camEye = camEye,
                            rig = activeRig,
                            dx = dx,
                            dy = dy,
                            viewH = viewH
                        )
                    }
                    else -> Vec3()
                }
                dragAccumMove = dragAccumMove + delta
                _uiState.update { curr ->
                    curr.copy(
                        objects = curr.objects.map { obj ->
                            val startT = baseMap[obj.id]
                            if (startT != null && obj.id in curr.selectedIds && !curr.isEffectivelyLocked(obj)) {
                                val raw = startT.position + dragAccumMove
                                val nextPos = if (snap) {
                                    Vec3(
                                        x = if (handle == GizmoHandle.AXIS_X || handle == GizmoHandle.CENTER_FREE) snapValue(raw.x, gridStep) else raw.x,
                                        y = if (handle == GizmoHandle.AXIS_Y || handle == GizmoHandle.CENTER_FREE) snapValue(raw.y, gridStep) else raw.y,
                                        z = if (handle == GizmoHandle.AXIS_Z || handle == GizmoHandle.CENTER_FREE) snapValue(raw.z, gridStep) else raw.z
                                    )
                                } else raw
                                obj.copy(transform = obj.transform.copy(position = nextPos))
                            } else obj
                        }
                    )
                }
            }

            TransformTool.ROTATE -> {
                val rotAmount = (dx - dy) * 0.45f
                val dRot = when (handle) {
                    GizmoHandle.AXIS_X -> Vec3(rotAmount, 0f, 0f)
                    GizmoHandle.AXIS_Y -> Vec3(0f, rotAmount, 0f)
                    GizmoHandle.AXIS_Z, GizmoHandle.SCREEN_RING -> Vec3(0f, 0f, rotAmount)
                    else -> Vec3(0f, rotAmount, 0f)
                }
                dragAccumRot = dragAccumRot + dRot
                _uiState.update { curr ->
                    curr.copy(
                        objects = curr.objects.map { obj ->
                            val startT = baseMap[obj.id]
                            if (startT != null && obj.id in curr.selectedIds && !curr.isEffectivelyLocked(obj)) {
                                val raw = startT.rotationDeg + dragAccumRot
                                val nextRot = if (snap) {
                                    Vec3(
                                        x = if (handle == GizmoHandle.AXIS_X) snapValue(raw.x, rotSnapDeg) else raw.x,
                                        y = if (handle == GizmoHandle.AXIS_Y) snapValue(raw.y, rotSnapDeg) else raw.y,
                                        z = if (handle == GizmoHandle.AXIS_Z || handle == GizmoHandle.SCREEN_RING) snapValue(raw.z, rotSnapDeg) else raw.z
                                    )
                                } else raw
                                obj.copy(transform = obj.transform.copy(rotationDeg = nextRot))
                            } else obj
                        }
                    )
                }
            }

            TransformTool.SCALE -> {
                val scaleDelta = when (handle) {
                    GizmoHandle.AXIS_X -> Vec3(
                        Raycaster.projectScreenDeltaToAxis(center, Vec3(1f, 0f, 0f), dx, dy, viewW, viewH, vpMatrix, 0.01f),
                        0f, 0f
                    )
                    GizmoHandle.AXIS_Y -> Vec3(
                        0f,
                        Raycaster.projectScreenDeltaToAxis(center, Vec3(0f, 1f, 0f), dx, dy, viewW, viewH, vpMatrix, 0.01f),
                        0f
                    )
                    GizmoHandle.AXIS_Z -> Vec3(
                        0f, 0f,
                        Raycaster.projectScreenDeltaToAxis(center, Vec3(0f, 0f, 1f), dx, dy, viewW, viewH, vpMatrix, 0.01f)
                    )
                    GizmoHandle.CENTER_FREE -> {
                        val u = (dx - dy) * 0.008f
                        Vec3(u, u, u)
                    }
                    else -> Vec3()
                }
                dragAccumScale = dragAccumScale + scaleDelta
                _uiState.update { curr ->
                    curr.copy(
                        objects = curr.objects.map { obj ->
                            val startT = baseMap[obj.id]
                            if (startT != null && obj.id in curr.selectedIds && !curr.isEffectivelyLocked(obj)) {
                                val raw = startT.scale + dragAccumScale
                                fun maybeScaleSnap(v: Float, activeAxis: Boolean): Float {
                                    val c = v.coerceIn(0.1f, 25f)
                                    return if (snap && activeAxis) snapValue(c, scaleStep).coerceIn(0.25f, 25f) else c
                                }
                                obj.copy(
                                    transform = obj.transform.copy(
                                        scale = Vec3(
                                            maybeScaleSnap(raw.x, handle == GizmoHandle.AXIS_X || handle == GizmoHandle.CENTER_FREE),
                                            maybeScaleSnap(raw.y, handle == GizmoHandle.AXIS_Y || handle == GizmoHandle.CENTER_FREE),
                                            maybeScaleSnap(raw.z, handle == GizmoHandle.AXIS_Z || handle == GizmoHandle.CENTER_FREE)
                                        )
                                    )
                                )
                            } else obj
                        }
                    )
                }
            }

            TransformTool.NONE -> Unit
        }
    }

    // --- Object & Layers Management ---

    fun spawnNatureProp(kind: String) {
        val (label, meshKey, color, meshProvider) = when (kind.lowercase()) {
            "grass" -> NaturePropSpec(
                label = "Grass Cluster",
                meshKey = "nature_grass_tuft",
                color = 0xFF3E8E41L,
                meshProvider = { MeshFactory.createGrassTuft() }
            )
            "stone" -> NaturePropSpec(
                label = "Stone Rock",
                meshKey = "nature_organic_stone",
                color = 0xFF8A8F98L,
                meshProvider = { MeshFactory.createOrganicStone() }
            )
            "tree" -> NaturePropSpec(
                label = "Stylized Tree",
                meshKey = "nature_stylized_tree",
                color = 0xFF2E6F40L,
                meshProvider = { MeshFactory.createStylizedTree() }
            )
            else -> return
        }
        val mesh = AssetRegistry.meshes.getOrPut(meshKey) { meshProvider() }
        val existingCount = _uiState.value.objects.count { it.meshKey == meshKey }
        val spreadIndex = existingCount % 8
        val radius = 1.6f + (existingCount / 8) * 1.1f
        val angle = spreadIndex * (kotlin.math.PI.toFloat() / 4f)
        val posX = kotlin.math.cos(angle) * radius
        val posZ = kotlin.math.sin(angle) * radius
        val obj = SceneObject(
            id = UUID.randomUUID().toString(),
            name = "$label ${existingCount + 1}",
            type = ObjectType.MODEL_3D,
            transform = Transform3D(
                position = Vec3(posX, 0f, posZ),
                rotationDeg = Vec3(0f, (spreadIndex * 47f) % 360f, 0f),
                scale = when (kind.lowercase()) {
                    "grass" -> Vec3(1.1f, 1.0f, 1.1f)
                    "stone" -> Vec3(1.0f, 0.9f, 1.0f)
                    else -> Vec3(1.0f, 1.0f, 1.0f)
                }
            ),
            colorArgb = color,
            meshKey = meshKey,
            localBoundsMin = mesh.minBounds,
            localBoundsMax = mesh.maxBounds
        )
        _uiState.update {
            it.copy(
                objects = it.objects + obj,
                sceneCameraSelected = false,
                selectedIds = setOf(obj.id)
            )
        }
        showStatus("Added ${obj.name}")
    }

    private data class NaturePropSpec(
        val label: String,
        val meshKey: String,
        val color: Long,
        val meshProvider: () -> com.example.engine.MeshData
    )

    private fun computeSideBySideSpawnPosition(
        existingObjects: List<SceneObject>,
        newBoundsMin: Vec3,
        gap: Float = 0.45f
    ): Vec3 {
        if (existingObjects.isEmpty()) return Vec3(0f, 0f, 0f)
        val rightmostEdge = existingObjects.maxOfOrNull { existing ->
            val scaledMaxX = maxOf(
                existing.localBoundsMin.x * existing.transform.scale.x,
                existing.localBoundsMax.x * existing.transform.scale.x
            )
            existing.transform.position.x + scaledMaxX
        } ?: 0f
        return Vec3(rightmostEdge + gap - newBoundsMin.x, 0f, 0f)
    }

    fun addPrimitive(type: ObjectType) {
        val mesh = AssetRegistry.meshes[AssetRegistry.keyForPrimitive(type)]
        val boundsMin = mesh?.minBounds ?: Vec3(-0.5f, 0f, -0.5f)
        val boundsMax = mesh?.maxBounds ?: Vec3(0.5f, 1f, 0.5f)
        val palette = listOf(0xFFE8E9ECL, 0xFFC4C6CCL, 0xFF4F7DF3L, 0xFF4ADE80L, 0xFFE5484DL)
        var addedName = ""

        _uiState.update { state ->
            val count = state.objects.count { it.type == type } + 1
            val color = palette[state.objects.size % palette.size]
            val spawnPos = computeSideBySideSpawnPosition(state.objects, boundsMin)
            val obj = SceneObject(
                id = UUID.randomUUID().toString(),
                name = "${type.label} $count",
                type = type,
                transform = Transform3D(position = spawnPos),
                colorArgb = color,
                localBoundsMin = boundsMin,
                localBoundsMax = boundsMax
            )
            addedName = obj.name
            state.copy(
                objects = state.objects + obj,
                sceneCameraSelected = false,
                selectedIds = setOf(obj.id),
                activeSheet = ActiveSheet.NONE
            )
        }
        showStatus("Added $addedName")
    }

    fun import2DImage(context: Context, uri: Uri) {
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                ImageAssetLoader.loadHighResImage(context, uri)
            }
            if (loaded == null) {
                showStatus("Failed to load 2D image")
                return@launch
            }
            val texKey = "img_${System.nanoTime()}"
            AssetRegistry.putBitmap(texKey, loaded.bitmap)
            val meshKey = AssetRegistry.ensureImageQuadMesh(loaded.aspectRatio)
            val mesh = AssetRegistry.meshes[meshKey] ?: run {
                showStatus("Failed to prepare 2D image mesh")
                return@launch
            }
            var importedName = ""

            _uiState.update { state ->
                val spawnPos = computeSideBySideSpawnPosition(state.objects, mesh.minBounds)
                val obj = SceneObject(
                    id = UUID.randomUUID().toString(),
                    name = loaded.displayName.substringBeforeLast('.').ifBlank { "2D Image" },
                    type = ObjectType.IMAGE_2D,
                    transform = Transform3D(position = spawnPos), // side-by-side & bottom edge strictly flush on Y=0
                    colorArgb = 0xFFFFFFFF,
                    castShadow = true, // Controlled globally by renderSettings.image2dShadows (false by default)
                    textureKey = texKey,
                    meshKey = meshKey,
                    aspectRatio = loaded.aspectRatio,
                    localBoundsMin = mesh.minBounds,
                    localBoundsMax = mesh.maxBounds
                )
                importedName = obj.name
                state.copy(
                    objects = state.objects + obj,
                    sceneCameraSelected = false,
                    selectedIds = setOf(obj.id),
                    activeSheet = ActiveSheet.NONE
                )
            }
            showStatus("Imported $importedName (${loaded.bitmap.width}×${loaded.bitmap.height})")
        }
    }

    fun import3DModelAsObject(context: Context, uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                ModelImporter.importModel(context, uri, targetSize = 2.4f)
            }
            if (result == null) {
                showStatus("Unsupported or invalid 3D model (.glb/.gltf/.obj)")
                return@launch
            }
            val meshKey = "model_${System.nanoTime()}"
            AssetRegistry.putMesh(meshKey, result.meshData)
            var importedName = ""

            _uiState.update { state ->
                val spawnPos = computeSideBySideSpawnPosition(state.objects, result.meshData.minBounds)
                val obj = SceneObject(
                    id = UUID.randomUUID().toString(),
                    name = result.name,
                    type = ObjectType.MODEL_3D,
                    transform = Transform3D(position = spawnPos), // side-by-side, never overlapping previous objects
                    colorArgb = 0xFFE4E4E7,
                    textureKey = result.textureKey,
                    meshKey = meshKey,
                    localBoundsMin = result.meshData.minBounds,
                    localBoundsMax = result.meshData.maxBounds
                )
                importedName = obj.name
                state.copy(
                    objects = state.objects + obj,
                    sceneCameraSelected = false,
                    selectedIds = setOf(obj.id),
                    activeSheet = ActiveSheet.NONE
                )
            }
            showStatus("Imported 3D model: $importedName")
        }
    }

    fun import3DModelAsEnvironment(context: Context, uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                ModelImporter.importModel(context, uri, targetSize = 14.0f)
            }
            if (result == null) {
                showStatus("Failed to load 3D environment model")
                return@launch
            }
            val meshKey = "env_${System.nanoTime()}"
            AssetRegistry.putMesh(meshKey, result.meshData)
            _uiState.update {
                it.copy(
                    environmentMode = EnvironmentMode.CUSTOM_MODEL,
                    customEnvironmentName = result.name,
                    customEnvironmentMeshKey = meshKey,
                    activeSheet = ActiveSheet.NONE
                )
            }
            showStatus("Environment set: ${result.name}")
        }
    }

    fun setEnvironmentMode(mode: EnvironmentMode) {
        _uiState.update { it.copy(environmentMode = mode) }
    }

    fun setNaturalSkyboxMode(mode: NaturalSkyboxMode) {
        _uiState.update {
            val nextEnv = if (it.environmentMode == EnvironmentMode.GRASS_GRID) {
                EnvironmentMode.GRASS_GRID
            } else {
                EnvironmentMode.NATURAL
            }
            it.copy(
                environmentMode = nextEnv,
                naturalSkyboxMode = mode
            )
        }
        showStatus("Skybox: ${mode.label}")
    }

    fun setGrassQuantity(quantity: Float) {
        val clamped = quantity.coerceIn(0f, 1f)
        _uiState.update { it.copy(grassQuantity = clamped) }
    }

    fun setFogDensity(density: Float) {
        val clamped = density.coerceIn(0f, 1f)
        _uiState.update { it.copy(fogDensity = clamped) }
    }

    fun adjustFogDensity(delta: Float) {
        _uiState.update { s ->
            val next = (s.fogDensity + delta).coerceIn(0f, 1f)
            s.copy(fogDensity = next)
        }
    }

    fun setObjectFollowCameraMode(id: String, mode: FollowCameraMode) {
        _uiState.update { s ->
            s.copy(
                objects = s.objects.map { obj ->
                    if (obj.id == id && !s.isEffectivelyLocked(obj)) {
                        obj.copy(followCameraMode = mode)
                    } else obj
                }
            )
        }
    }

    fun setSelectedFollowCameraMode(mode: FollowCameraMode) {
        _uiState.update { s ->
            if (s.selectedIds.isEmpty()) return@update s
            s.copy(
                objects = s.objects.map { obj ->
                    if (obj.id in s.selectedIds && !s.isEffectivelyLocked(obj)) {
                        obj.copy(followCameraMode = mode)
                    } else obj
                }
            )
        }
        showStatus(
            when (mode) {
                FollowCameraMode.OFF -> "Auto-Focus disabled for selection"
                FollowCameraMode.UPRIGHT_Y -> "Auto-Focus: Upright camera follow"
                FollowCameraMode.FULL_SCREEN -> "Auto-Focus: Full screen follow"
            }
        )
    }

    fun setGlobal2DFollowCamera(mode: FollowCameraMode) {
        _uiState.update { s ->
            s.copy(
                objects = s.objects.map { obj ->
                    if (obj.type == ObjectType.IMAGE_2D && !s.isEffectivelyLocked(obj)) {
                        obj.copy(followCameraMode = mode)
                    } else obj
                }
            )
        }
        showStatus(
            if (mode == FollowCameraMode.OFF) "2D Auto-Focus turned off"
            else "All 2D images now follow camera (${mode.shortLabel})"
        )
    }

    fun setGlobalAllFollowCamera(mode: FollowCameraMode) {
        _uiState.update { s ->
            s.copy(
                objects = s.objects.map { obj ->
                    if (!s.isEffectivelyLocked(obj)) {
                        obj.copy(followCameraMode = mode)
                    } else obj
                }
            )
        }
        showStatus(
            if (mode == FollowCameraMode.OFF) "Auto-Focus cleared for all objects"
            else "All 3D & 2D objects follow camera (${mode.shortLabel})"
        )
    }

    fun toggleMultiSelectMode() {
        _uiState.update { it.copy(multiSelectMode = !it.multiSelectMode) }
    }

    fun selectSingleObject(id: String) {
        _uiState.update { it.copy(sceneCameraSelected = false, selectedIds = setOf(id)) }
    }

    fun toggleObjectSelection(id: String) {
        _uiState.update { s ->
            val next = if (id in s.selectedIds) s.selectedIds - id else s.selectedIds + id
            s.copy(sceneCameraSelected = false, selectedIds = next)
        }
    }

    fun selectAllObjects() {
        _uiState.update { s -> s.copy(sceneCameraSelected = false, selectedIds = s.objects.map { it.id }.toSet()) }
    }

    fun clearSelection() {
        _uiState.update { it.copy(sceneCameraSelected = false, selectedIds = emptySet()) }
    }

    fun invertSelection() {
        _uiState.update { s ->
            val next = s.objects.map { it.id }.filterNot { it in s.selectedIds }.toSet()
            s.copy(selectedIds = next)
        }
    }

    fun toggleObjectVisibility(id: String) {
        _uiState.update { s ->
            s.copy(objects = s.objects.map { if (it.id == id) it.copy(visible = !it.visible) else it })
        }
    }

    fun toggleObjectLock(id: String) {
        _uiState.update { s ->
            s.copy(objects = s.objects.map { if (it.id == id) it.copy(locked = !it.locked) else it })
        }
    }

    fun toggleSoloLayer(id: String) {
        _uiState.update { s ->
            val next = if (s.soloLayerId == id) null else id
            s.copy(soloLayerId = next)
        }
    }

    fun setSelectedLayersOpacity(opacity: Float) {
        val clamped = opacity.coerceIn(0f, 1f)
        _uiState.update { s ->
            if (s.selectedIds.isEmpty()) return@update s
            s.copy(
                objects = s.objects.map { obj ->
                    if (obj.id in s.selectedIds && !s.isEffectivelyLocked(obj)) {
                        obj.copy(opacity = clamped)
                    } else obj
                }
            )
        }
    }

    fun setSelectedLayersColor(colorArgb: Long) {
        _uiState.update { s ->
            if (s.selectedIds.isEmpty()) return@update s
            s.copy(
                objects = s.objects.map { obj ->
                    if (obj.id in s.selectedIds && !s.isEffectivelyLocked(obj) && obj.type != ObjectType.IMAGE_2D) {
                        obj.copy(colorArgb = colorArgb)
                    } else obj
                }
            )
        }
    }

    fun updateSelectedThreeDShadow(transform: (com.example.model.ThreeDShadowConfig) -> com.example.model.ThreeDShadowConfig) {
        _uiState.update { s ->
            if (s.selectedIds.isEmpty()) return@update s
            s.copy(
                objects = s.objects.map { obj ->
                    if (obj.id in s.selectedIds && !s.isEffectivelyLocked(obj)) {
                        obj.copy(threeDShadow = transform(obj.threeDShadow))
                    } else obj
                }
            )
        }
    }

    fun resetSelectedThreeDShadow() {
        updateSelectedThreeDShadow { com.example.model.ThreeDShadowConfig() }
    }

    fun setSelectedCastShadow(castShadow: Boolean) {
        _uiState.update { s ->
            if (s.selectedIds.isEmpty()) return@update s
            s.copy(
                objects = s.objects.map { obj ->
                    if (obj.id in s.selectedIds && !s.isEffectivelyLocked(obj)) {
                        obj.copy(castShadow = castShadow)
                    } else obj
                }
            )
        }
    }

    fun renameObject(id: String, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        _uiState.update { s ->
            s.copy(objects = s.objects.map { if (it.id == id) it.copy(name = clean) else it })
        }
    }

    /** Moves a layer higher in the Photoshop stack (towards the end of objects list = rendered later / shown at top of Layers list) */
    fun moveLayerUp(id: String) {
        _uiState.update { s ->
            val list = s.objects.toMutableList()
            val idx = list.indexOfFirst { it.id == id }
            if (idx != -1 && idx < list.lastIndex) {
                val item = list.removeAt(idx)
                list.add(idx + 1, item)
            }
            s.copy(objects = list)
        }
    }

    /** Moves a layer lower in the Photoshop stack (towards index 0 = shown lower in Layers list) */
    fun moveLayerDown(id: String) {
        _uiState.update { s ->
            val list = s.objects.toMutableList()
            val idx = list.indexOfFirst { it.id == id }
            if (idx > 0) {
                val item = list.removeAt(idx)
                list.add(idx - 1, item)
            }
            s.copy(objects = list)
        }
    }

    fun createGroupFromSelection() {
        _uiState.update { s ->
            val groupNum = s.layerGroups.size + 1
            val group = LayerGroup(
                id = "grp_${UUID.randomUUID().toString().take(8)}",
                name = "Group $groupNum",
                expanded = true
            )
            val updatedObjs = if (s.selectedIds.isNotEmpty()) {
                s.objects.map { obj ->
                    if (obj.id in s.selectedIds) obj.copy(groupId = group.id) else obj
                }
            } else {
                s.objects
            }
            s.copy(layerGroups = listOf(group) + s.layerGroups, objects = updatedObjs)
        }
        showStatus("Layer group created")
    }

    fun toggleGroupExpanded(groupId: String) {
        _uiState.update { s ->
            s.copy(layerGroups = s.layerGroups.map { if (it.id == groupId) it.copy(expanded = !it.expanded) else it })
        }
    }

    fun toggleGroupVisibility(groupId: String) {
        _uiState.update { s ->
            s.copy(layerGroups = s.layerGroups.map { if (it.id == groupId) it.copy(visible = !it.visible) else it })
        }
    }

    fun toggleGroupLock(groupId: String) {
        _uiState.update { s ->
            s.copy(layerGroups = s.layerGroups.map { if (it.id == groupId) it.copy(locked = !it.locked) else it })
        }
    }

    fun renameGroup(groupId: String, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        _uiState.update { s ->
            s.copy(layerGroups = s.layerGroups.map { if (it.id == groupId) it.copy(name = clean) else it })
        }
    }

    fun selectGroupChildren(groupId: String) {
        _uiState.update { s ->
            val childIds = s.objects.filter { it.groupId == groupId }.map { it.id }.toSet()
            s.copy(selectedIds = childIds)
        }
    }

    fun assignObjectToGroup(objectId: String, groupId: String?) {
        _uiState.update { s ->
            s.copy(objects = s.objects.map { if (it.id == objectId) it.copy(groupId = groupId) else it })
        }
    }

    fun ungroup(groupId: String) {
        _uiState.update { s ->
            s.copy(
                layerGroups = s.layerGroups.filterNot { it.id == groupId },
                objects = s.objects.map { if (it.groupId == groupId) it.copy(groupId = null) else it },
                soloLayerId = if (s.soloLayerId == groupId) null else s.soloLayerId
            )
        }
        showStatus("Group ungrouped")
    }

    fun duplicateObject(id: String) {
        val src = _uiState.value.objects.find { it.id == id } ?: return
        val copy = src.copy(
            id = UUID.randomUUID().toString(),
            name = "${src.name} Copy",
            transform = src.transform.copy(
                position = src.transform.position + Vec3(0.8f, 0f, 0.8f)
            )
        )
        _uiState.update {
            it.copy(objects = it.objects + copy, selectedIds = setOf(copy.id))
        }
        showStatus("Duplicated ${src.name}")
    }

    private fun pruneAssetsForState(s: StudioUiState) {
        val meshKeys = HashSet<String>()
        val texKeys = HashSet<String>()
        s.customEnvironmentMeshKey?.let { meshKeys.add(it) }
        for (obj in s.objects) {
            obj.meshKey?.let { meshKeys.add(it) }
            obj.textureKey?.let { texKeys.add(it) }
        }
        AssetRegistry.pruneUnusedAssets(meshKeys, texKeys)
    }

    fun deleteObject(id: String) {
        var nextState: StudioUiState? = null
        _uiState.update { s ->
            val updated = s.copy(
                objects = s.objects.filterNot { it.id == id },
                selectedIds = s.selectedIds - id,
                soloLayerId = if (s.soloLayerId == id) null else s.soloLayerId
            )
            nextState = updated
            updated
        }
        nextState?.let { pruneAssetsForState(it) }
    }

    fun deleteSelectedLayers() {
        var nextState: StudioUiState? = null
        _uiState.update { s ->
            val removable = s.objects.filter { it.id in s.selectedIds && !s.isEffectivelyLocked(it) }.map { it.id }.toSet()
            if (removable.isEmpty()) return@update s
            val updated = s.copy(
                objects = s.objects.filterNot { it.id in removable },
                selectedIds = s.selectedIds - removable,
                soloLayerId = if (s.soloLayerId in removable) null else s.soloLayerId
            )
            nextState = updated
            updated
        }
        nextState?.let { pruneAssetsForState(it) }
    }

    fun commitInspectorTransform() {
        endGizmoTransform()
    }

    fun updateSelectedTransform(transform: Transform3D, previewOnly: Boolean = false) {
        val s = _uiState.value
        val firstId = s.selectedIds.firstOrNull() ?: return
        val target = s.objects.find { it.id == firstId && !s.isEffectivelyLocked(it) } ?: return

        if (previewOnly) {
            if (activeTransformSessionBefore == null) {
                activeTransformSessionBefore = mapOf(target.id to target.transform)
                activeTransformSessionLabel = "Inspector Edit"
            }
        } else {
            pushTransformUndoStep(
                label = "Edit Transform",
                before = mapOf(target.id to target.transform),
                after = mapOf(target.id to transform)
            )
        }

        _uiState.update { curr ->
            curr.copy(
                objects = curr.objects.map {
                    if (it.id == firstId && !curr.isEffectivelyLocked(it)) it.copy(transform = transform) else it
                }
            )
        }
    }

    fun resetSelectedTransform() {
        val s = _uiState.value
        val editable = s.objects.filter { it.id in s.selectedIds && !s.isEffectivelyLocked(it) }
        if (editable.isEmpty()) return
        val before = editable.associate { it.id to it.transform }
        val after = editable.associate { it.id to Transform3D() }
        _uiState.update { curr ->
            curr.copy(
                objects = curr.objects.map { obj ->
                    if (obj.id in after) obj.copy(transform = Transform3D()) else obj
                }
            )
        }
        pushTransformUndoStep("Reset Transform", before, after)
        showStatus("Transform reset")
    }

    fun snapSelectedToGround() {
        val s = _uiState.value
        val editable = s.objects.filter { it.id in s.selectedIds && !s.isEffectivelyLocked(it) }
        if (editable.isEmpty()) return
        val before = editable.associate { it.id to it.transform }
        val after = editable.associate { obj ->
            val groundOffset = -obj.localBoundsMin.y * obj.transform.scale.y
            obj.id to obj.transform.copy(position = obj.transform.position.copy(y = groundOffset))
        }
        _uiState.update { curr ->
            curr.copy(
                objects = curr.objects.map { obj ->
                    val nextT = after[obj.id]
                    if (nextT != null) obj.copy(transform = nextT) else obj
                }
            )
        }
        pushTransformUndoStep("Snap to Ground", before, after)
        showStatus("Snapped to ground (Y = 0)")
    }

    fun snapSelectedToGrid() {
        val s = _uiState.value
        val editable = s.objects.filter { it.id in s.selectedIds && !s.isEffectivelyLocked(it) }
        if (editable.isEmpty()) return
        val gridStep = s.renderSettings.gridStep.coerceIn(0.05f, 10f)
        val rotStep = s.renderSettings.rotationSnapDeg.coerceIn(1f, 90f)
        val before = editable.associate { it.id to it.transform }
        val after = editable.associate { obj ->
            val t = obj.transform
            obj.id to t.copy(
                position = Vec3(
                    snapValue(t.position.x, gridStep),
                    snapValue(t.position.y, gridStep),
                    snapValue(t.position.z, gridStep)
                ),
                rotationDeg = Vec3(
                    snapValue(t.rotationDeg.x, rotStep),
                    snapValue(t.rotationDeg.y, rotStep),
                    snapValue(t.rotationDeg.z, rotStep)
                )
            )
        }
        _uiState.update { curr ->
            curr.copy(
                objects = curr.objects.map { obj ->
                    val nextT = after[obj.id]
                    if (nextT != null) obj.copy(transform = nextT) else obj
                }
            )
        }
        pushTransformUndoStep("Align to Grid", before, after)
        showStatus("Aligned to ${gridStep}m grid & ${rotStep.toInt()}° angle")
    }

    // --- Camera Angle & Movement ---

    fun applyCameraAnglePreset(preset: CameraAnglePreset, forceSceneCam: Boolean = false) {
        _uiState.update { s ->
            val useScene = forceSceneCam || s.cameraControlTarget == CameraControlTarget.SCENE_CAMERA || s.cameraPreviewFullscreen || s.activeSheet == ActiveSheet.CAMERA_PREVIEW
            val base = if (useScene) s.sceneCamera else s.editorCamera
            val updated = base.copy(
                azimuthDeg = preset.azimuthDeg,
                elevationDeg = preset.elevationDeg,
                distance = preset.distance,
                fovDeg = preset.fovDeg,
                rollDeg = preset.rollDeg
            )
            if (useScene) s.copy(sceneCamera = updated) else s.copy(editorCamera = updated)
        }
    }

    fun updateCameraRig(forceSceneCam: Boolean = false, transform: (CameraRigState) -> CameraRigState) {
        _uiState.update { s ->
            val useScene = forceSceneCam || s.cameraControlTarget == CameraControlTarget.SCENE_CAMERA || s.cameraPreviewFullscreen || s.activeSheet == ActiveSheet.CAMERA_PREVIEW
            if (useScene) s.copy(sceneCamera = transform(s.sceneCamera))
            else s.copy(editorCamera = transform(s.editorCamera))
        }
    }

    fun setDofEnabled(enabled: Boolean, forceSceneCam: Boolean = false) {
        updateCameraRig(forceSceneCam) { it.copy(dofEnabled = enabled) }
        showStatus(if (enabled) "Depth of Field (Bokeh) ON" else "Depth of Field OFF")
    }

    fun setApertureFStop(fStop: Float, forceSceneCam: Boolean = false) {
        updateCameraRig(forceSceneCam) { it.copy(apertureFStop = fStop.coerceIn(1.2f, 16.0f)) }
    }

    fun setFocusDistance(focusDist: Float, forceSceneCam: Boolean = false) {
        updateCameraRig(forceSceneCam) {
            it.copy(focusDistance = if (focusDist <= 0.05f) 0f else focusDist.coerceIn(0.8f, 30.0f))
        }
    }

    fun focusActiveCameraOnSubject(forceSceneCam: Boolean = false) {
        val s = _uiState.value
        val useScene = forceSceneCam || s.cameraControlTarget == CameraControlTarget.SCENE_CAMERA || s.cameraPreviewFullscreen || s.activeSheet == ActiveSheet.CAMERA_PREVIEW
        val selectedVisible = s.objects.filter { it.id in s.selectedIds && s.isEffectivelyVisible(it) }
        val targetObj = selectedVisible.firstOrNull() ?: s.objects.firstOrNull { s.isEffectivelyVisible(it) }
        val focusCenter = when {
            selectedVisible.isNotEmpty() -> s.combinedSelectionCenter() ?: Vec3(0f, 0.5f, 0f)
            targetObj != null -> targetObj.worldCenter()
            else -> Vec3(0f, 0.5f, 0f)
        }
        val radius = when {
            targetObj != null -> targetObj.worldRadius().coerceIn(0.45f, 12f)
            else -> 1.0f
        }
        val currentRig = if (useScene) s.sceneCamera else s.editorCamera
        val halfFovRad = Math.toRadians(currentRig.fovDeg.coerceIn(18f, 95f) * 0.5)
        val sinHalf = kotlin.math.sin(halfFovRad).toFloat().coerceAtLeast(0.15f)
        val idealDist = (radius / sinHalf * 1.45f).coerceIn(1.6f, 28f)
        _uiState.update { curr ->
            val rig = if (useScene) curr.sceneCamera else curr.editorCamera
            val next = rig.copy(
                panX = focusCenter.x,
                panY = focusCenter.y,
                panZ = focusCenter.z,
                distance = idealDist,
                focusDistance = 0f
            )
            if (useScene) {
                curr.copy(sceneCamera = next, sceneCameraSelected = false)
            } else {
                curr.copy(editorCamera = next)
            }
        }
    }

    fun selectMovementPreset(preset: CameraMovementPreset) {
        val reanchorNs = if (_uiState.value.cameraAnimation.isPlaying) System.nanoTime() else 0L
        _uiState.update { s ->
            s.copy(
                cameraAnimation = s.cameraAnimation.copy(
                    preset = preset,
                    progress = 0f,
                    pauseRemainingSec = 0f,
                    startTimeNs = reanchorNs
                )
            )
        }
    }

    fun setMovementLoop(loop: Boolean) {
        val nowNs = System.nanoTime()
        _uiState.update { s ->
            val anim = s.cameraAnimation
            val nextStartNs = if (anim.isPlaying && anim.startTimeNs > 0L) {
                val resolved = CameraMath.resolveAnimationAt(anim, nowNs)
                nowNs - (resolved.progress * anim.durationSec.coerceAtLeast(0.5f) * 1_000_000_000.0).toLong()
            } else {
                anim.startTimeNs
            }
            s.copy(cameraAnimation = anim.copy(loop = loop, startTimeNs = nextStartNs))
        }
    }

    fun setMovementDuration(sec: Float) {
        val clampedDur = sec.coerceIn(0.5f, 600.0f)
        val nowNs = System.nanoTime()
        _uiState.update { s ->
            val anim = s.cameraAnimation
            val nextStartNs = if (anim.isPlaying && anim.startTimeNs > 0L) {
                val resolved = CameraMath.resolveAnimationAt(anim, nowNs)
                val spd = anim.speedMultiplier.coerceIn(0.25f, 3.0f)
                nowNs - (resolved.progress * clampedDur / spd * 1_000_000_000.0).toLong()
            } else {
                anim.startTimeNs
            }
            s.copy(cameraAnimation = anim.copy(durationSec = clampedDur, startTimeNs = nextStartNs))
        }
    }

    fun setMovementSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.25f, 3.0f)
        val nowNs = System.nanoTime()
        _uiState.update { s ->
            val anim = s.cameraAnimation
            val nextStartNs = if (anim.isPlaying && anim.startTimeNs > 0L) {
                val resolved = CameraMath.resolveAnimationAt(anim, nowNs)
                val dur = kotlin.math.max(0.5f, anim.durationSec)
                nowNs - (resolved.progress * dur / clamped * 1_000_000_000.0).toLong()
            } else {
                anim.startTimeNs
            }
            s.copy(cameraAnimation = anim.copy(speedMultiplier = clamped, startTimeNs = nextStartNs))
        }
    }

    fun setSubjectTracking(enabled: Boolean) {
        _uiState.update { s ->
            s.copy(cameraAnimation = s.cameraAnimation.copy(subjectTracking = enabled))
        }
    }

    fun togglePlayMovement() {
        val playing = _uiState.value.cameraAnimation.isPlaying
        if (playing) {
            stopMovement()
        } else {
            startMovement()
        }
    }

    fun startMovement() {
        animationJob?.cancel()
        val startNs = System.nanoTime()
        _uiState.update { s ->
            s.copy(
                cameraAnimation = s.cameraAnimation.copy(
                    isPlaying = true,
                    progress = 0f,
                    pauseRemainingSec = 0f,
                    startTimeNs = startNs
                )
            )
        }
        // Lightweight supervisory loop: GL thread evaluates exact VSync position from startTimeNs.
        // UI state only updates at ~12Hz when a progress-displaying camera overlay is visible.
        animationJob = viewModelScope.launch {
            while (true) {
                delay(80L)
                val nowNs = System.nanoTime()
                val snapshot = _uiState.value
                val anim = snapshot.cameraAnimation
                if (!anim.isPlaying) break

                val dur = anim.durationSec.coerceAtLeast(0.5f)
                val elapsedSec = ((nowNs - anim.startTimeNs) / 1_000_000_000.0).toFloat().coerceAtLeast(0f) *
                    anim.speedMultiplier.coerceIn(0.25f, 3.0f)
                if (!anim.loop && elapsedSec >= dur) {
                    _uiState.update { s ->
                        if (!s.cameraAnimation.isPlaying) s
                        else s.copy(
                            cameraAnimation = s.cameraAnimation.copy(
                                isPlaying = false,
                                progress = 1f,
                                pauseRemainingSec = 0f,
                                startTimeNs = 0L
                            )
                        )
                    }
                    break
                }

                val showingProgressUi =
                    snapshot.activeSheet == ActiveSheet.CAMERA ||
                        snapshot.activeSheet == ActiveSheet.CAMERA_PREVIEW ||
                        snapshot.previewOverlayTab != null
                if (showingProgressUi) {
                    val resolved = CameraMath.resolveAnimationAt(anim, nowNs)
                    _uiState.update { s ->
                        if (!s.cameraAnimation.isPlaying) s
                        else s.copy(
                            cameraAnimation = s.cameraAnimation.copy(
                                progress = resolved.progress,
                                pauseRemainingSec = resolved.pauseRemainingSec
                            )
                        )
                    }
                }
            }
        }
    }

    fun stopMovement() {
        animationJob?.cancel()
        animationJob = null
        _uiState.update { s ->
            s.copy(
                cameraAnimation = s.cameraAnimation.copy(
                    isPlaying = false,
                    progress = 0f,
                    pauseRemainingSec = 0f,
                    startTimeNs = 0L
                )
            )
        }
    }

    // --- Aspect Ratio ---

    fun setAspectRatio(ratio: CameraAspectRatio) {
        _uiState.update { it.copy(selectedAspectRatio = ratio) }
    }

    fun setFreeAspectRatio(ratio: Float) {
        _uiState.update { it.copy(freeAspectRatio = ratio.coerceIn(0.4f, 2.5f)) }
    }

    // --- Light & Render Settings ---

    fun updateLightSettings(transform: (LightSettings) -> LightSettings) {
        _uiState.update { it.copy(lightSettings = transform(it.lightSettings)) }
    }

    fun applyAutoStudioLighting() {
        _uiState.update {
            it.copy(
                lightSettings = LightSettings(
                    autoMode = true,
                    azimuthDeg = 45f,
                    elevationDeg = 54f,
                    intensity = 1.25f,
                    colorTempK = 5600f,
                    distance = 12f
                )
            )
        }
        showStatus("Auto Studio Lighting applied")
    }

    fun updateRenderSettings(transform: (RenderSettings) -> RenderSettings) {
        _uiState.update { it.copy(renderSettings = transform(it.renderSettings)) }
    }

    // --- Scene Lifecycle (New / Reset / Export / Import) ---

    fun newEmptyScene() {
        stopMovement()
        clearTransformHistory()
        _uiState.update {
            it.copy(
                objects = emptyList(),
                layerGroups = emptyList(),
                soloLayerId = null,
                selectedIds = emptySet(),
                environmentMode = EnvironmentMode.DEFAULT,
                customEnvironmentName = null,
                customEnvironmentMeshKey = null,
                menuPanelOpen = false
            )
        }
        pruneAssetsForState(_uiState.value)
        showStatus("Created new blank scene")
    }

    fun resetWorkspace() {
        stopMovement()
        clearTransformHistory()
        _uiState.value = createInitialState()
        pruneAssetsForState(_uiState.value)
        showStatus("Workspace reset to default")
    }

    fun exportSceneToUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val s = _uiState.value
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val root = JSONObject()
                    val groupsArr = JSONArray()
                    for (grp in s.layerGroups) {
                        groupsArr.put(
                            JSONObject().apply {
                                put("id", grp.id)
                                put("name", grp.name)
                                put("expanded", grp.expanded)
                                put("visible", grp.visible)
                                put("locked", grp.locked)
                            }
                        )
                    }
                    root.put("layerGroups", groupsArr)

                    val objsArr = JSONArray()
                    for (obj in s.objects) {
                        val jo = JSONObject().apply {
                            put("id", obj.id)
                            put("name", obj.name)
                            put("type", obj.type.name)
                            put("color", obj.colorArgb)
                            put("opacity", obj.opacity.toDouble())
                            put("visible", obj.visible)
                            put("locked", obj.locked)
                            put("castShadow", obj.castShadow)
                            put("followCameraMode", obj.followCameraMode.name)
                            if (obj.groupId != null) put("groupId", obj.groupId)
                            put("px", obj.transform.position.x)
                            put("py", obj.transform.position.y)
                            put("pz", obj.transform.position.z)
                            put("rx", obj.transform.rotationDeg.x)
                            put("ry", obj.transform.rotationDeg.y)
                            put("rz", obj.transform.rotationDeg.z)
                            put("sx", obj.transform.scale.x)
                            put("sy", obj.transform.scale.y)
                            put("sz", obj.transform.scale.z)
                            put("shadow", JSONObject().apply {
                                val sh = obj.threeDShadow
                                put("enabled", sh.enabled)
                                put("preset", sh.preset.name)
                                put("opacity", sh.opacity.toDouble())
                                put("stretch", sh.stretch.toDouble())
                                put("expand", sh.expand.toDouble())
                                put("hardness", sh.hardness.toDouble())
                                put("blur", sh.blur.toDouble())
                                put("angleDeg", sh.angleDeg.toDouble())
                                put("distance", sh.distance.toDouble())
                                put("offsetX", sh.offsetX.toDouble())
                                put("offsetY", sh.offsetY.toDouble())
                                put("autoColor", sh.autoColor)
                                put("manualColorArgb", sh.manualColorArgb)
                            })
                        }
                        objsArr.put(jo)
                    }
                    root.put("objects", objsArr)
                    root.put("environmentMode", s.environmentMode.name)
                    root.put("naturalSkyboxMode", s.naturalSkyboxMode.name)
                    root.put("fogDensity", s.fogDensity.toDouble())
                    root.put("aspectRatio", s.selectedAspectRatio.name)
                    root.put("lightAuto", s.lightSettings.autoMode)
                    root.put("lightAz", s.lightSettings.azimuthDeg)
                    root.put("lightEl", s.lightSettings.elevationDeg)
                    root.put("lightInt", s.lightSettings.intensity)
                    root.put("lightTemp", s.lightSettings.colorTempK)

                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(root.toString(2).toByteArray(Charsets.UTF_8))
                    } ?: error("OutputStream null")
                }.isSuccess
            }
            showStatus(if (ok) "Scene exported successfully" else "Scene export failed")
        }
    }

    fun importSceneFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    val text = context.contentResolver.openInputStream(uri)?.use {
                        it.readBytes().toString(Charsets.UTF_8)
                    } ?: return@runCatching null
                    val root = JSONObject(text)
                    val grpArr = root.optJSONArray("layerGroups") ?: JSONArray()
                    val groups = ArrayList<LayerGroup>()
                    for (i in 0 until grpArr.length()) {
                        val jg = grpArr.getJSONObject(i)
                        groups.add(
                            LayerGroup(
                                id = jg.optString("id", "grp_$i"),
                                name = jg.optString("name", "Group ${i + 1}"),
                                expanded = jg.optBoolean("expanded", true),
                                visible = jg.optBoolean("visible", true),
                                locked = jg.optBoolean("locked", false)
                            )
                        )
                    }
                    val arr = root.optJSONArray("objects") ?: JSONArray()
                    val objs = ArrayList<SceneObject>()
                    for (i in 0 until arr.length()) {
                        val jo = arr.getJSONObject(i)
                        val type = runCatching { ObjectType.valueOf(jo.getString("type")) }.getOrDefault(ObjectType.CUBE)
                        if (type == ObjectType.IMAGE_2D || type == ObjectType.MODEL_3D) continue
                        val mesh = AssetRegistry.meshes[AssetRegistry.keyForPrimitive(type)]
                        objs.add(
                            SceneObject(
                                id = jo.optString("id", UUID.randomUUID().toString()),
                                name = jo.optString("name", type.label),
                                type = type,
                                colorArgb = jo.optLong("color", 0xFFE4E4E7),
                                opacity = jo.optDouble("opacity", 1.0).toFloat().coerceIn(0f, 1f),
                                visible = jo.optBoolean("visible", true),
                                locked = jo.optBoolean("locked", false),
                                castShadow = jo.optBoolean("castShadow", true),
                                followCameraMode = runCatching {
                                    FollowCameraMode.valueOf(jo.optString("followCameraMode", "OFF"))
                                }.getOrDefault(FollowCameraMode.OFF),
                                groupId = if (jo.has("groupId")) jo.optString("groupId") else null,
                                transform = Transform3D(
                                    position = Vec3(
                                        jo.optDouble("px", 0.0).toFloat(),
                                        jo.optDouble("py", 0.0).toFloat(),
                                        jo.optDouble("pz", 0.0).toFloat()
                                    ),
                                    rotationDeg = Vec3(
                                        jo.optDouble("rx", 0.0).toFloat(),
                                        jo.optDouble("ry", 0.0).toFloat(),
                                        jo.optDouble("rz", 0.0).toFloat()
                                    ),
                                    scale = Vec3(
                                        jo.optDouble("sx", 1.0).toFloat(),
                                        jo.optDouble("sy", 1.0).toFloat(),
                                        jo.optDouble("sz", 1.0).toFloat()
                                    )
                                ),
                                localBoundsMin = mesh?.minBounds ?: Vec3(-0.5f, 0f, -0.5f),
                                localBoundsMax = mesh?.maxBounds ?: Vec3(0.5f, 1f, 0.5f),
                                threeDShadow = jo.optJSONObject("shadow")?.let { sh ->
                                    com.example.model.ThreeDShadowConfig(
                                        enabled = sh.optBoolean("enabled", false),
                                        preset = runCatching {
                                            com.example.model.ThreeDShadowPreset.valueOf(sh.optString("preset", com.example.model.ThreeDShadowPreset.ATTACHED.name))
                                        }.getOrDefault(com.example.model.ThreeDShadowPreset.ATTACHED),
                                        opacity = sh.optDouble("opacity", 0.55).toFloat().coerceIn(0f, 1f),
                                        stretch = sh.optDouble("stretch", 1.0).toFloat().coerceIn(0.15f, 3.5f),
                                        expand = sh.optDouble("expand", 0.0).toFloat().coerceIn(0f, 2f),
                                        hardness = sh.optDouble("hardness", 0.45).toFloat().coerceIn(0f, 1f),
                                        blur = sh.optDouble("blur", 24.0).toFloat().coerceIn(0f, 100f),
                                        angleDeg = sh.optDouble("angleDeg", 135.0).toFloat().coerceIn(0f, 360f),
                                        distance = sh.optDouble("distance", 0.0).toFloat().coerceIn(0f, 700f),
                                        offsetX = sh.optDouble("offsetX", 0.0).toFloat().coerceIn(-500f, 500f),
                                        offsetY = sh.optDouble("offsetY", 0.0).toFloat().coerceIn(-500f, 500f),
                                        autoColor = sh.optBoolean("autoColor", true),
                                        manualColorArgb = sh.optLong("manualColorArgb", 0xFF000000L)
                                    )
                                } ?: com.example.model.ThreeDShadowConfig()
                            )
                        )
                    }
                    val env = runCatching { EnvironmentMode.valueOf(root.optString("environmentMode", "DEFAULT")) }
                        .getOrDefault(EnvironmentMode.DEFAULT)
                    val skybox = runCatching { NaturalSkyboxMode.valueOf(root.optString("naturalSkyboxMode", "DAYLIGHT")) }
                        .getOrDefault(NaturalSkyboxMode.DAYLIGHT)
                    val fog = root.optDouble("fogDensity", 0.28).toFloat().coerceIn(0f, 1f)
                    val ratio = runCatching { CameraAspectRatio.valueOf(root.optString("aspectRatio", "RATIO_16_9")) }
                        .getOrDefault(CameraAspectRatio.RATIO_16_9)
                    val light = LightSettings(
                        autoMode = root.optBoolean("lightAuto", true),
                        azimuthDeg = root.optDouble("lightAz", 45.0).toFloat(),
                        elevationDeg = root.optDouble("lightEl", 54.0).toFloat(),
                        intensity = root.optDouble("lightInt", 1.25).toFloat(),
                        colorTempK = root.optDouble("lightTemp", 5600.0).toFloat()
                    )
                    ImportedSceneBundle(objs, groups, env, skybox, fog, ratio, light)
                }.getOrNull()
            }
            if (loaded != null) {
                clearTransformHistory()
                _uiState.update { s ->
                    s.copy(
                        objects = loaded.objects,
                        layerGroups = loaded.groups,
                        soloLayerId = null,
                        selectedIds = loaded.objects.firstOrNull()?.id?.let { setOf(it) } ?: emptySet(),
                        environmentMode = loaded.env,
                        naturalSkyboxMode = loaded.skybox,
                        fogDensity = loaded.fog,
                        selectedAspectRatio = loaded.ratio,
                        lightSettings = loaded.light,
                        menuPanelOpen = false
                    )
                }
                showStatus("Scene loaded (${loaded.objects.size} objects)")
            } else {
                showStatus("Invalid scene JSON file")
            }
        }
    }

    private data class ImportedSceneBundle(
        val objects: List<SceneObject>,
        val groups: List<LayerGroup>,
        val env: EnvironmentMode,
        val skybox: NaturalSkyboxMode,
        val fog: Float,
        val ratio: CameraAspectRatio,
        val light: LightSettings
    )

    private var recordingSession: CameraVideoRecorder.Session? = null

    fun setRecordingMode(mode: RecordingMode) {
        if (_uiState.value.recording.isRecording || _uiState.value.recording.isFinalizing) return
        _uiState.update {
            it.copy(
                recording = it.recording.copy(
                    mode = mode,
                    errorMessage = null
                )
            )
        }
    }

    fun setRecordingFps(fps: RecordingFps) {
        if (_uiState.value.recording.isRecording || _uiState.value.recording.isFinalizing) return
        _uiState.update {
            it.copy(
                recording = it.recording.copy(
                    fps = fps,
                    errorMessage = null
                )
            )
        }
    }

    fun startCameraRecording(context: Context) {
        val current = _uiState.value
        if (current.recording.isRecording || current.recording.isFinalizing) return

        val mode = current.recording.mode
        val fps = current.recording.fps
        val durationSec = current.cameraAnimation.durationSec.coerceIn(0.5f, 30f)
        val estimatedTotalFrames = if (mode == RecordingMode.FRAME_BY_FRAME) {
            kotlin.math.round(durationSec * fps.value).toInt().coerceAtLeast(2)
        } else {
            0
        }

        _uiState.update {
            it.copy(
                recording = it.recording.copy(
                    isRecording = true,
                    isFinalizing = false,
                    progress = 0f,
                    currentFrame = 0,
                    totalFrames = estimatedTotalFrames,
                    elapsedSec = 0f,
                    errorMessage = null
                )
            )
        }

        val lastProgressEmitNs = java.util.concurrent.atomic.AtomicLong(0L)
        val listener = object : CameraVideoRecorder.Listener {
            override fun onProgress(update: CameraVideoRecorder.ProgressUpdate) {
                val now = System.nanoTime()
                val prev = lastProgressEmitNs.get()
                val isFinalFrame = update.totalFrames > 0 && update.currentFrame >= update.totalFrames
                if (!isFinalFrame && prev != 0L && (now - prev) < 100_000_000L) {
                    return
                }
                lastProgressEmitNs.set(now)
                _uiState.update {
                    it.copy(
                        recording = it.recording.copy(
                            isRecording = true,
                            isFinalizing = false,
                            currentFrame = update.currentFrame,
                            totalFrames = update.totalFrames,
                            progress = update.progress,
                            elapsedSec = update.elapsedSec
                        )
                    )
                }
            }

            override fun onFinalizing() {
                _uiState.update {
                    it.copy(
                        recording = it.recording.copy(
                            isRecording = false,
                            isFinalizing = true,
                            progress = 1f
                        )
                    )
                }
            }

            override fun onComplete(savedDisplayName: String) {
                recordingSession = null
                _uiState.update {
                    it.copy(
                        recording = it.recording.copy(
                            isRecording = false,
                            isFinalizing = false,
                            progress = 1f,
                            lastSavedLabel = savedDisplayName,
                            errorMessage = null
                        )
                    )
                }
                showStatus("Video saved: $savedDisplayName")
            }

            override fun onCancelled() {
                recordingSession = null
                _uiState.update {
                    it.copy(
                        recording = it.recording.copy(
                            isRecording = false,
                            isFinalizing = false,
                            progress = 0f,
                            currentFrame = 0,
                            elapsedSec = 0f,
                            errorMessage = null
                        )
                    )
                }
                showStatus("Recording cancelled")
            }

            override fun onError(message: String) {
                recordingSession = null
                _uiState.update {
                    it.copy(
                        recording = it.recording.copy(
                            isRecording = false,
                            isFinalizing = false,
                            progress = 0f,
                            errorMessage = message
                        )
                    )
                }
                showStatus("Recording error: $message")
            }
        }

        recordingSession = if (mode == RecordingMode.FRAME_BY_FRAME) {
            CameraVideoRecorder.startFrameByFrame(
                context = context,
                snapshotState = current,
                fps = fps,
                listener = listener
            )
        } else {
            CameraVideoRecorder.startLive(
                context = context,
                stateProvider = { _uiState.value },
                fps = fps,
                listener = listener
            )
        }
    }

    fun stopCameraRecording() {
        val session = recordingSession ?: return
        if (session.mode == RecordingMode.FRAME_BY_FRAME) {
            session.cancel()
        } else {
            session.stop()
        }
    }

    override fun onCleared() {
        recordingSession?.cancel()
        recordingSession = null
        animationJob?.cancel()
        statusClearJob?.cancel()
        super.onCleared()
    }
}
