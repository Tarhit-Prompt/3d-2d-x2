package com.example

import com.example.engine.CameraMath
import com.example.engine.MeshFactory
import com.example.model.CameraAnimationState
import com.example.model.CameraMovementPreset
import com.example.model.CameraRigState
import com.example.model.ObjectType
import com.example.model.SceneObject
import com.example.model.StudioUiState
import com.example.model.Transform3D
import com.example.model.TransformTool
import com.example.model.Vec3
import com.example.viewmodel.StudioViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioEngineTest {

    @Test
    fun `2d image quad sits flush on Y equals 0`() {
        val quad = MeshFactory.createImageQuad(aspectRatio = 16f / 9f)
        assertEquals(0f, quad.minBounds.y, 1e-5f)
        assertTrue(quad.maxBounds.y > 1.5f)
    }

    @Test
    fun `camera easeInOutCubic starts and ends smoothly`() {
        assertEquals(0f, CameraMath.easeInOutCubic(0f), 1e-5f)
        assertEquals(0.5f, CameraMath.easeInOutCubic(0.5f), 1e-5f)
        assertEquals(1f, CameraMath.easeInOutCubic(1f), 1e-5f)
    }

    @Test
    fun `camera subject tracking computes combined multi-selection bounding center`() {
        val obj1 = SceneObject(
            id = "a",
            name = "A",
            type = ObjectType.CUBE,
            transform = Transform3D(position = Vec3(-2f, 0f, 0f))
        )
        val obj2 = SceneObject(
            id = "b",
            name = "B",
            type = ObjectType.CUBE,
            transform = Transform3D(position = Vec3(2f, 0f, 0f))
        )
        val state = StudioUiState(
            objects = listOf(obj1, obj2),
            selectedIds = setOf("a", "b")
        )
        val center = state.combinedSelectionCenter()
        assertNotNull(center)
        assertEquals(0f, center!!.x, 1e-3f)
        assertEquals(0.5f, center.y, 1e-3f)
        assertEquals(0f, center.z, 1e-3f)

        val trackedRig = CameraMath.applyAnimation(
            base = CameraRigState(),
            anim = CameraAnimationState(
                isPlaying = true,
                preset = CameraMovementPreset.ORBIT_360,
                subjectTracking = true,
                progress = 0.5f
            ),
            trackingTarget = center
        )
        assertEquals(0f, trackedRig.panX, 1e-3f)
        assertEquals(0.5f, trackedRig.panY, 1e-3f)
        assertEquals(218f, trackedRig.azimuthDeg, 1e-2f)
    }

    @Test
    fun `viewmodel toggles transform tools and keeps 2d shadows disabled by default`() {
        val vm = StudioViewModel()
        val initial = vm.uiState.value
        assertEquals(TransformTool.MOVE, initial.activeTool)
        assertFalse(initial.renderSettings.image2dShadows)

        vm.toggleTransformTool(TransformTool.MOVE)
        assertEquals(TransformTool.NONE, vm.uiState.value.activeTool)

        vm.toggleTransformTool(TransformTool.ROTATE)
        assertEquals(TransformTool.ROTATE, vm.uiState.value.activeTool)
    }

    @Test
    fun `zoom out and back in never locks and ignores invalid scale factors`() {
        val vm = StudioViewModel()
        val initialDist = vm.uiState.value.editorCamera.distance

        // Zoom out past old 45f limit
        repeat(15) { vm.zoomActiveCamera(1.3f) }
        val farDist = vm.uiState.value.editorCamera.distance
        assertTrue(farDist > 45f && farDist <= 180f)

        // Invalid factors ignored
        vm.zoomActiveCamera(Float.NaN)
        vm.zoomActiveCamera(-2f)
        assertEquals(farDist, vm.uiState.value.editorCamera.distance, 1e-4f)

        // Zoom back in smoothly past old 1.2f limit
        repeat(30) { vm.zoomActiveCamera(0.75f) }
        val nearDist = vm.uiState.value.editorCamera.distance
        assertTrue(nearDist >= 0.25f && nearDist < 1.2f)
        assertTrue(nearDist < initialDist)
    }

    @Test
    fun `floating scene camera can be selected moved freely and rotated with fixed eye`() {
        val vm = StudioViewModel()
        val startRig = vm.uiState.value.sceneCamera
        val startEye = CameraMath.computeEye(startRig)

        // Ray aimed directly at the floating scene camera eye
        val origin = startEye + Vec3(0f, 0f, 5f)
        val ray = com.example.engine.Ray(origin, Vec3(0f, 0f, -1f))
        vm.handleViewportTap(ray)
        assertTrue(vm.uiState.value.sceneCameraSelected)
        assertTrue(vm.uiState.value.selectedIds.isEmpty())

        // Rotate in place preserves eye world position
        val rotated = CameraMath.rigWithFixedEye(
            eye = startEye,
            azimuthDeg = startRig.azimuthDeg + 35f,
            elevationDeg = startRig.elevationDeg - 10f,
            rollDeg = 0f,
            base = startRig
        )
        val rotatedEye = CameraMath.computeEye(rotated)
        assertEquals(startEye.x, rotatedEye.x, 1e-3f)
        assertEquals(startEye.y, rotatedEye.y, 1e-3f)
        assertEquals(startEye.z, rotatedEye.z, 1e-3f)
    }

    @Test
    fun `auto focus frames selected subject and clears focus distance to auto`() {
        val vm = StudioViewModel()
        val id = vm.uiState.value.objects.first().id
        val shifted = vm.uiState.value.objects.first().transform.copy(
            position = Vec3(3.5f, 1.2f, -2.0f)
        )
        vm.updateSelectedTransform(shifted)
        vm.setFocusDistance(9.0f, forceSceneCam = true)
        vm.setCameraControlTarget(com.example.model.CameraControlTarget.SCENE_CAMERA)

        vm.focusActiveCameraOnSubject(forceSceneCam = true)
        val sc = vm.uiState.value.sceneCamera
        assertEquals(3.5f, sc.panX, 1e-3f)
        assertEquals(1.7f, sc.panY, 1e-3f) // starter cube height 1.0 -> center y = 1.2 + 0.5
        assertEquals(-2.0f, sc.panZ, 1e-3f)
        assertEquals(0f, sc.focusDistance, 1e-4f)
        assertTrue(sc.distance in 1.6f..28f)
        assertTrue(!vm.uiState.value.sceneCameraSelected)
        assertTrue(vm.uiState.value.selectedIds.contains(id))
    }

    @Test
    fun `switching to scene camera clears camera object selection`() {
        val vm = StudioViewModel()
        val startEye = CameraMath.computeEye(vm.uiState.value.sceneCamera)
        vm.handleViewportTap(com.example.engine.Ray(Vec3(startEye.x, startEye.y, startEye.z + 2f), Vec3(0f, 0f, -1f)))
        assertTrue(vm.uiState.value.sceneCameraSelected)

        vm.setCameraControlTarget(com.example.model.CameraControlTarget.SCENE_CAMERA)
        assertTrue(!vm.uiState.value.sceneCameraSelected)
    }

    @Test
    fun `center free gizmo drag stays bounded even on large single touch jump`() {
        val vm = StudioViewModel()
        val startPos = vm.uiState.value.objects.first().transform.position
        val identityVp = FloatArray(16)
        identityVp[0] = 1f; identityVp[5] = 1f; identityVp[10] = 1f; identityVp[15] = 1f

        vm.beginGizmoTransform(com.example.engine.GizmoHandle.CENTER_FREE)
        vm.handleGizmoDrag(
            handle = com.example.engine.GizmoHandle.CENTER_FREE,
            dx = 5000f,
            dy = -5000f,
            viewW = 1080f,
            viewH = 1920f,
            vpMatrix = identityVp,
            camEye = CameraMath.computeEye(vm.uiState.value.editorCamera)
        )
        vm.endGizmoTransform()

        val endPos = vm.uiState.value.objects.first().transform.position
        val distMoved = kotlin.math.sqrt(
            (endPos.x - startPos.x) * (endPos.x - startPos.x) +
                (endPos.y - startPos.y) * (endPos.y - startPos.y) +
                (endPos.z - startPos.z) * (endPos.z - startPos.z)
        )
        assertTrue("Expected bounded drag movement, got $distMoved", distMoved < 1.5f)
        assertTrue("Expected non-zero drag movement", distMoved > 0.01f)
    }

    @Test
    fun `three d shadow config updates presets parameters color and resets cleanly`() {
        val vm = StudioViewModel()
        val firstObj = vm.uiState.value.objects.first()
        assertFalse(firstObj.threeDShadow.enabled)
        assertEquals(com.example.model.ThreeDShadowPreset.ATTACHED, firstObj.threeDShadow.preset)

        vm.selectSingleObject(firstObj.id)
        vm.updateSelectedThreeDShadow {
            it.copy(
                enabled = true,
                preset = com.example.model.ThreeDShadowPreset.EXTRUDED_PROJECTION,
                opacity = 0.8f,
                stretch = 2.1f,
                expand = 0.4f,
                hardness = 0.7f,
                blur = 35f,
                angleDeg = 120f,
                distance = 220f,
                offsetX = 45f,
                offsetY = -30f,
                autoColor = false,
                manualColorArgb = 0xFF1E3A8AL
            )
        }

        val updated = vm.uiState.value.objects.first { it.id == firstObj.id }.threeDShadow
        assertTrue(updated.enabled)
        assertEquals(com.example.model.ThreeDShadowPreset.EXTRUDED_PROJECTION, updated.preset)
        assertEquals(0.8f, updated.opacity, 1e-4f)
        assertEquals(2.1f, updated.stretch, 1e-4f)
        assertEquals(0.4f, updated.expand, 1e-4f)
        assertEquals(0.7f, updated.hardness, 1e-4f)
        assertEquals(35f, updated.blur, 1e-4f)
        assertEquals(120f, updated.angleDeg, 1e-4f)
        assertEquals(220f, updated.distance, 1e-4f)
        assertEquals(45f, updated.offsetX, 1e-4f)
        assertEquals(-30f, updated.offsetY, 1e-4f)
        assertFalse(updated.autoColor)
        assertEquals(0xFF1E3A8AL, updated.manualColorArgb)

        vm.resetSelectedThreeDShadow()
        val reset = vm.uiState.value.objects.first { it.id == firstObj.id }.threeDShadow
        assertEquals(com.example.model.ThreeDShadowConfig(), reset)
    }

    @Test
    fun `hand tool toggles cleanly and zoom unlocks across full range`() {
        val vm = StudioViewModel()
        assertFalse(vm.uiState.value.handToolEnabled)
        vm.toggleHandTool()
        assertTrue(vm.uiState.value.handToolEnabled)
        vm.toggleHandTool()
        assertFalse(vm.uiState.value.handToolEnabled)

        // Zoom way in and way out without getting stuck
        vm.zoomActiveCamera(0.05f)
        assertTrue(vm.uiState.value.editorCamera.distance >= 0.25f)
        vm.zoomActiveCamera(100f)
        assertTrue(vm.uiState.value.editorCamera.distance <= 180f)
        vm.resetViewToNormal()
        assertEquals(7.2f, vm.uiState.value.editorCamera.distance, 1e-4f)
    }

    @Test
    fun `camera recording mode and fps selection update ui state cleanly`() {
        val vm = StudioViewModel()
        assertEquals(com.example.model.RecordingMode.FRAME_BY_FRAME, vm.uiState.value.recording.mode)
        assertEquals(com.example.model.RecordingFps.FPS_30, vm.uiState.value.recording.fps)
        assertFalse(vm.uiState.value.recording.isRecording)

        vm.setRecordingMode(com.example.model.RecordingMode.LIVE)
        vm.setRecordingFps(com.example.model.RecordingFps.FPS_60)
        assertEquals(com.example.model.RecordingMode.LIVE, vm.uiState.value.recording.mode)
        assertEquals(com.example.model.RecordingFps.FPS_60, vm.uiState.value.recording.fps)

        vm.setRecordingMode(com.example.model.RecordingMode.FRAME_BY_FRAME)
        vm.setRecordingFps(com.example.model.RecordingFps.FPS_30)
        assertEquals(com.example.model.RecordingMode.FRAME_BY_FRAME, vm.uiState.value.recording.mode)
        assertEquals(com.example.model.RecordingFps.FPS_30, vm.uiState.value.recording.fps)
    }

    @Test
    fun `video recorder output sizes are 16-pixel aligned across aspect ratios`() {
        val (w169, h169) = com.example.engine.CameraVideoRecorder.computeOutputSize(16f / 9f)
        assertEquals(0, w169 % 16)
        assertEquals(0, h169 % 16)
        assertTrue(w169 > h169)

        val (w916, h916) = com.example.engine.CameraVideoRecorder.computeOutputSize(9f / 16f)
        assertEquals(0, w916 % 16)
        assertEquals(0, h916 % 16)
        assertTrue(h916 > w916)

        val (w11, h11) = com.example.engine.CameraVideoRecorder.computeOutputSize(1f)
        assertEquals(0, w11 % 16)
        assertEquals(0, h11 % 16)
        assertEquals(w11, h11)
    }
}
