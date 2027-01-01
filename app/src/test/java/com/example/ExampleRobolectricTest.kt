package com.example

import android.content.Context
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import com.example.model.CameraControlTarget
import com.example.model.CameraRigState
import com.example.viewmodel.StudioViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("3D & 2D Studio", appName)
  }

  @Test
  fun `reference palette colors match exact theme values`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    assertEquals(0xFF121212.toInt(), ContextCompat.getColor(context, R.color.bg_main))
    assertEquals(0xFF121212.toInt(), ContextCompat.getColor(context, R.color.bg_viewport))
    assertEquals(0xFF1E1E1E.toInt(), ContextCompat.getColor(context, R.color.bg_header))
    assertEquals(0xFF2B2E34.toInt(), ContextCompat.getColor(context, R.color.grid_line))
    assertEquals(0xFFF2F2F4.toInt(), ContextCompat.getColor(context, R.color.text_title))
  }

  @Test
  fun `double tap reset view restores default editor and scene camera views`() {
    val vm = StudioViewModel()
    vm.orbitActiveCamera(75f, 30f)
    vm.panActiveCamera(120f, -80f)
    vm.zoomActiveCamera(0.5f)
    vm.startMovement()

    vm.resetViewToNormal()

    val afterEditorReset = vm.uiState.value
    assertFalse(afterEditorReset.cameraAnimation.isPlaying)
    assertEquals(CameraRigState(), afterEditorReset.editorCamera)

    vm.setCameraControlTarget(CameraControlTarget.SCENE_CAMERA)
    vm.orbitActiveCamera(-45f, 20f)
    vm.zoomActiveCamera(1.5f)
    vm.resetViewToNormal()

    val afterSceneReset = vm.uiState.value.sceneCamera
    assertEquals(25f, afterSceneReset.azimuthDeg, 1e-4f)
    assertEquals(18f, afterSceneReset.elevationDeg, 1e-4f)
    assertEquals(6.0f, afterSceneReset.distance, 1e-4f)
    assertEquals(45f, afterSceneReset.fovDeg, 1e-4f)
    assertEquals(0.7f, afterSceneReset.panY, 1e-4f)
  }

  @Test
  fun `3d space gradient and vignette colors match exact tokens`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    assertEquals(0xFF121212.toInt(), ContextCompat.getColor(context, R.color.space_bg))
    assertEquals(0xFF141416.toInt(), ContextCompat.getColor(context, R.color.space_bg_top))
    assertEquals(0xFF18181B.toInt(), ContextCompat.getColor(context, R.color.space_bg_bottom))
    assertEquals(0x00000000, ContextCompat.getColor(context, R.color.space_vignette_start))
    assertEquals(0x33000000, ContextCompat.getColor(context, R.color.space_vignette_end))
  }

  @Test
  fun `photoshop layer system supports opacity solo groups reorder and rename`() {
    val vm = StudioViewModel()
    val firstId = vm.uiState.value.objects.first().id

    vm.addPrimitive(com.example.model.ObjectType.SPHERE)
    val objs = vm.uiState.value.objects
    assertEquals(2, objs.size)
    val secondId = objs[1].id

    // Opacity + Rename + Color
    vm.selectSingleObject(secondId)
    vm.setSelectedLayersOpacity(0.55f)
    vm.setSelectedLayersColor(0xFF60A5FAL)
    vm.renameObject(secondId, "Hero Sphere")
    val updatedSecond = vm.uiState.value.objects.first { it.id == secondId }
    assertEquals(0.55f, updatedSecond.opacity, 1e-4f)
    assertEquals(0xFF60A5FAL, updatedSecond.colorArgb)
    assertEquals("Hero Sphere", updatedSecond.name)

    // Layer stack reorder
    vm.moveLayerDown(secondId)
    assertEquals(secondId, vm.uiState.value.objects[0].id)
    vm.moveLayerUp(secondId)
    assertEquals(secondId, vm.uiState.value.objects[1].id)

    // Solo mode
    vm.toggleSoloLayer(secondId)
    val soloState = vm.uiState.value
    assertFalse(soloState.isEffectivelyVisible(soloState.objects.first { it.id == firstId }))
    org.junit.Assert.assertTrue(soloState.isEffectivelyVisible(soloState.objects.first { it.id == secondId }))
    vm.toggleSoloLayer(secondId)

    // Group creation, group visibility, and ungroup
    vm.createGroupFromSelection()
    val grp = vm.uiState.value.layerGroups.first()
    vm.toggleGroupVisibility(grp.id)
    val hiddenState = vm.uiState.value
    assertFalse(hiddenState.isEffectivelyVisible(hiddenState.objects.first { it.id == secondId }))
    vm.ungroup(grp.id)
    assertEquals(0, vm.uiState.value.layerGroups.size)
  }

  @Test
  fun `skybox menu and fog decrease increase controls update environment state cleanly`() {
    val vm = StudioViewModel()
    assertEquals(com.example.model.EnvironmentMode.DEFAULT, vm.uiState.value.environmentMode)

    vm.setNaturalSkyboxMode(com.example.model.NaturalSkyboxMode.SUNSET)
    assertEquals(com.example.model.EnvironmentMode.NATURAL, vm.uiState.value.environmentMode)
    assertEquals(com.example.model.NaturalSkyboxMode.SUNSET, vm.uiState.value.naturalSkyboxMode)

    vm.setNaturalSkyboxMode(com.example.model.NaturalSkyboxMode.MIDNIGHT)
    assertEquals(com.example.model.NaturalSkyboxMode.MIDNIGHT, vm.uiState.value.naturalSkyboxMode)

    vm.setFogDensity(0.50f)
    vm.adjustFogDensity(0.25f)
    assertEquals(0.75f, vm.uiState.value.fogDensity, 1e-4f)
    vm.adjustFogDensity(0.60f)
    assertEquals(1.0f, vm.uiState.value.fogDensity, 1e-4f)
    vm.adjustFogDensity(-1.50f)
    assertEquals(0.0f, vm.uiState.value.fogDensity, 1e-4f)
  }

  @Test
  fun `auto focus follow camera mode toggles for selected and global 2d and 3d objects`() {
    val vm = StudioViewModel()
    val cubeId = vm.uiState.value.objects.first().id
    vm.addPrimitive(com.example.model.ObjectType.CONE)
    val coneId = vm.uiState.value.objects[1].id

    // Per-selection Auto-Focus follow mode
    vm.selectSingleObject(coneId)
    vm.setSelectedFollowCameraMode(com.example.model.FollowCameraMode.UPRIGHT_Y)
    assertEquals(
      com.example.model.FollowCameraMode.UPRIGHT_Y,
      vm.uiState.value.objects.first { it.id == coneId }.followCameraMode
    )
    assertEquals(
      com.example.model.FollowCameraMode.OFF,
      vm.uiState.value.objects.first { it.id == cubeId }.followCameraMode
    )

    // Global all objects follow screen
    vm.setGlobalAllFollowCamera(com.example.model.FollowCameraMode.FULL_SCREEN)
    org.junit.Assert.assertTrue(
      vm.uiState.value.objects.all { it.followCameraMode == com.example.model.FollowCameraMode.FULL_SCREEN }
    )

    // Clear all Auto-Focus
    vm.setGlobalAllFollowCamera(com.example.model.FollowCameraMode.OFF)
    org.junit.Assert.assertTrue(
      vm.uiState.value.objects.all { it.followCameraMode == com.example.model.FollowCameraMode.OFF }
    )
  }

  @Test
  fun `depth of field toggle aperture clamping and focus distance update camera rigs`() {
    val vm = StudioViewModel()
    assertFalse(vm.uiState.value.editorCamera.dofEnabled)
    assertEquals(2.8f, vm.uiState.value.editorCamera.apertureFStop, 1e-4f)

    // Viewport camera DoF toggle & aperture clamping
    vm.setDofEnabled(true)
    vm.setApertureFStop(0.4f) // clamps to 1.2f
    org.junit.Assert.assertTrue(vm.uiState.value.editorCamera.dofEnabled)
    assertEquals(1.2f, vm.uiState.value.editorCamera.apertureFStop, 1e-4f)

    vm.setApertureFStop(22.0f) // clamps to 16.0f
    assertEquals(16.0f, vm.uiState.value.editorCamera.apertureFStop, 1e-4f)

    vm.setFocusDistance(4.5f)
    assertEquals(4.5f, vm.uiState.value.editorCamera.focusDistance, 1e-4f)
    vm.setFocusDistance(0f) // restores Auto focus
    assertEquals(0f, vm.uiState.value.editorCamera.focusDistance, 1e-4f)

    // Scene camera DoF independence
    vm.setDofEnabled(true, forceSceneCam = true)
    vm.setApertureFStop(1.8f, forceSceneCam = true)
    org.junit.Assert.assertTrue(vm.uiState.value.sceneCamera.dofEnabled)
    assertEquals(1.8f, vm.uiState.value.sceneCamera.apertureFStop, 1e-4f)
    assertEquals(16.0f, vm.uiState.value.editorCamera.apertureFStop, 1e-4f)
  }

  @Test
  fun `credits dialog open and close updates ui state`() {
    val vm = StudioViewModel()
    assertFalse(vm.uiState.value.creditsDialogOpen)
    vm.setCreditsDialogOpen(true)
    org.junit.Assert.assertTrue(vm.uiState.value.creditsDialogOpen)
    vm.setCreditsDialogOpen(false)
    assertFalse(vm.uiState.value.creditsDialogOpen)
  }

  @Test
  fun `transform undo redo stack reverts and replays gizmo and inspector edits`() {
    val vm = StudioViewModel()
    val id = vm.uiState.value.objects.first().id
    val initialTransform = vm.uiState.value.objects.first().transform

    assertEquals(com.example.model.TransformTool.MOVE, vm.uiState.value.activeTool)
    assertFalse(vm.uiState.value.canUndoTransform)
    assertFalse(vm.uiState.value.canRedoTransform)

    // 1. Gizmo drag session creates a single clean Undo step
    vm.beginGizmoTransform(com.example.engine.GizmoHandle.CENTER_FREE)
    val identityVp = FloatArray(16).apply { android.opengl.Matrix.setIdentityM(this, 0) }
    vm.handleGizmoDrag(
      com.example.engine.GizmoHandle.CENTER_FREE,
      dx = 100f,
      dy = -50f,
      viewW = 1080f,
      viewH = 1920f,
      vpMatrix = identityVp,
      camEye = com.example.model.Vec3(0f, 3f, 6f)
    )
    vm.endGizmoTransform()

    val movedTransform = vm.uiState.value.objects.first { it.id == id }.transform
    org.junit.Assert.assertNotEquals(initialTransform, movedTransform)
    org.junit.Assert.assertTrue(vm.uiState.value.canUndoTransform)
    assertFalse(vm.uiState.value.canRedoTransform)

    // 2. Undo restores initial transform & pushes to Redo
    vm.undoTransform()
    assertEquals(initialTransform, vm.uiState.value.objects.first { it.id == id }.transform)
    assertFalse(vm.uiState.value.canUndoTransform)
    org.junit.Assert.assertTrue(vm.uiState.value.canRedoTransform)

    // 3. Redo restores moved transform
    vm.redoTransform()
    assertEquals(movedTransform, vm.uiState.value.objects.first { it.id == id }.transform)
    org.junit.Assert.assertTrue(vm.uiState.value.canUndoTransform)
    assertFalse(vm.uiState.value.canRedoTransform)

    // 4. Reset transform / Align to grid are undoable, and a new edit clears Redo
    vm.undoTransform()
    org.junit.Assert.assertTrue(vm.uiState.value.canRedoTransform)
    val customT = initialTransform.copy(position = com.example.model.Vec3(2.3f, 1.4f, -1.7f))
    vm.updateSelectedTransform(customT)
    assertFalse(vm.uiState.value.canRedoTransform)

    vm.snapSelectedToGrid()
    val aligned = vm.uiState.value.objects.first { it.id == id }.transform
    assertEquals(2.5f, aligned.position.x, 1e-4f)
    assertEquals(1.5f, aligned.position.y, 1e-4f)
    assertEquals(-1.5f, aligned.position.z, 1e-4f)

    vm.undoTransform()
    assertEquals(customT, vm.uiState.value.objects.first { it.id == id }.transform)
  }

  @Test
  fun `snapping grid system quantizes cumulative gizmo translation rotation and scale`() {
    val vm = StudioViewModel()
    val id = vm.uiState.value.objects.first().id
    vm.updateRenderSettings { it.copy(snapToGrid = true, gridStep = 0.5f, rotationSnapDeg = 45f) }

    val identityVp = FloatArray(16).apply { android.opengl.Matrix.setIdentityM(this, 0) }
    val camEye = com.example.model.Vec3(0f, 3f, 6f)

    // Small incremental translation drags accumulate until crossing 0.5m threshold
    assertEquals(com.example.model.TransformTool.MOVE, vm.uiState.value.activeTool)
    vm.beginGizmoTransform(com.example.engine.GizmoHandle.CENTER_FREE)
    repeat(10) {
      vm.handleGizmoDrag(
        com.example.engine.GizmoHandle.CENTER_FREE,
        dx = 15f,
        dy = -10f,
        viewW = 1080f,
        viewH = 1920f,
        vpMatrix = identityVp,
        camEye = camEye
      )
    }
    vm.endGizmoTransform()

    val snappedPos = vm.uiState.value.objects.first { it.id == id }.transform.position
    assertEquals(0f, kotlin.math.abs(snappedPos.x % 0.5f), 1e-4f)
    assertEquals(0f, kotlin.math.abs(snappedPos.y % 0.5f), 1e-4f)
    assertEquals(0f, kotlin.math.abs(snappedPos.z % 0.5f), 1e-4f)
    org.junit.Assert.assertTrue(snappedPos.x != 0f || snappedPos.y != 0f)

    // Incremental rotation drags accumulate and snap to 45 deg increments
    vm.toggleTransformTool(com.example.model.TransformTool.ROTATE)
    vm.beginGizmoTransform(com.example.engine.GizmoHandle.AXIS_Y)
    repeat(6) {
      vm.handleGizmoDrag(
        com.example.engine.GizmoHandle.AXIS_Y,
        dx = 20f,
        dy = 0f,
        viewW = 1080f,
        viewH = 1920f,
        vpMatrix = identityVp,
        camEye = camEye
      )
    }
    vm.endGizmoTransform()

    val snappedRot = vm.uiState.value.objects.first { it.id == id }.transform.rotationDeg
    assertEquals(45f, snappedRot.y, 1e-4f)
    assertEquals(0f, snappedRot.x, 1e-4f)
    assertEquals(0f, snappedRot.z, 1e-4f)

    // Incremental scale drags accumulate and snap to 0.25x increments
    vm.toggleTransformTool(com.example.model.TransformTool.SCALE)
    vm.beginGizmoTransform(com.example.engine.GizmoHandle.CENTER_FREE)
    repeat(5) {
      vm.handleGizmoDrag(
        com.example.engine.GizmoHandle.CENTER_FREE,
        dx = 12f,
        dy = 0f,
        viewW = 1080f,
        viewH = 1920f,
        vpMatrix = identityVp,
        camEye = camEye
      )
    }
    vm.endGizmoTransform()

    val snappedScale = vm.uiState.value.objects.first { it.id == id }.transform.scale
    assertEquals(1.5f, snappedScale.x, 1e-4f)
    assertEquals(1.5f, snappedScale.y, 1e-4f)
    assertEquals(1.5f, snappedScale.z, 1e-4f)
  }

  @Test
  fun `camera animation resolves deterministically from monotonic clock with seamless looping`() {
    val startNs = 1_000_000_000L
    val orbitAnim = com.example.model.CameraAnimationState(
      isPlaying = true,
      loop = true,
      durationSec = 4.0f,
      preset = com.example.model.CameraMovementPreset.ORBIT_360,
      startTimeNs = startNs
    )

    val half = com.example.engine.CameraMath.resolveAnimationAt(orbitAnim, startNs + 2_000_000_000L)
    assertEquals(0.5f, half.progress, 1e-4f)
    assertEquals(0f, half.pauseRemainingSec, 1e-4f)

    // Seamless continuous loop wraps with zero pause after the 4.0s cycle
    val wrapped = com.example.engine.CameraMath.resolveAnimationAt(orbitAnim, startNs + 4_400_000_000L)
    assertEquals(0.1f, wrapped.progress, 1e-4f)
    assertEquals(0f, wrapped.pauseRemainingSec, 1e-4f)

    val nextHalf = com.example.engine.CameraMath.resolveAnimationAt(orbitAnim, startNs + 6_000_000_000L)
    assertEquals(0.5f, nextHalf.progress, 1e-4f)
    assertEquals(0f, nextHalf.pauseRemainingSec, 1e-4f)

    // Non-360 preset uses smooth raised-cosine wave (0 -> 1 -> 0) with zero pause
    val bounceAnim = orbitAnim.copy(preset = com.example.model.CameraMovementPreset.ORBIT_LEFT)
    val peak = com.example.engine.CameraMath.resolveAnimationAt(bounceAnim, startNs + 4_000_000_000L)
    assertEquals(1.0f, peak.progress, 1e-4f)
    assertEquals(0f, peak.pauseRemainingSec, 1e-4f)

    val returnStart = com.example.engine.CameraMath.resolveAnimationAt(bounceAnim, startNs + 8_000_000_000L)
    assertEquals(0.0f, returnStart.progress, 1e-4f)
    assertEquals(0f, returnStart.pauseRemainingSec, 1e-4f)

    // Non-looped animation clamps cleanly at 1.0f and respects speedMultiplier
    val onceAnim = orbitAnim.copy(loop = false, speedMultiplier = 2.0f)
    val midFast = com.example.engine.CameraMath.resolveAnimationAt(onceAnim, startNs + 1_000_000_000L)
    assertEquals(0.5f, midFast.progress, 1e-4f)
    assertEquals(0f, midFast.pauseRemainingSec, 1e-4f)

    val doneFast = com.example.engine.CameraMath.resolveAnimationAt(onceAnim, startNs + 3_000_000_000L)
    assertEquals(1.0f, doneFast.progress, 1e-4f)
    assertEquals(0f, doneFast.pauseRemainingSec, 1e-4f)
  }

  @Test
  fun `camera rig smoother wraps shortest azimuth angle and converges smoothly`() {
    val smoother = com.example.engine.CameraRigSmoother()
    val start = CameraRigState(azimuthDeg = 350f, elevationDeg = 15f, distance = 8f)
    val target = CameraRigState(azimuthDeg = 10f, elevationDeg = 30f, distance = 5f)

    smoother.snapTo(start)
    val step1 = smoother.step(target, dtSec = 0.016f, stiffness = 24f, preserveExactContinuousAzimuth = false)
    // Should step positively past 350 deg (+20 deg delta), never backward toward 10 deg
    org.junit.Assert.assertTrue(step1.azimuthDeg > 350f && step1.azimuthDeg < 370f)
    org.junit.Assert.assertTrue(step1.elevationDeg > 15f && step1.elevationDeg < 30f)
    org.junit.Assert.assertTrue(step1.distance < 8f && step1.distance > 5f)

    var cur = step1
    repeat(60) {
      cur = smoother.step(target, dtSec = 0.016f, stiffness = 24f, preserveExactContinuousAzimuth = false)
    }
    assertEquals(target.elevationDeg, cur.elevationDeg, 1e-3f)
    assertEquals(target.distance, cur.distance, 1e-3f)
    assertEquals(target.azimuthDeg, cur.azimuthDeg, 1e-3f)
  }

  @Test
  fun `fps and display refresh rate flows update cleanly and clamp out-of-range hz`() {
    val vm = StudioViewModel()
    assertEquals(0, vm.fpsFlow.value)
    assertEquals(60, vm.displayRefreshHzFlow.value)

    vm.updateFps(119)
    vm.updateDisplayRefreshHz(120)
    assertEquals(119, vm.fpsFlow.value)
    assertEquals(120, vm.displayRefreshHzFlow.value)

    vm.updateFps(-5)
    vm.updateDisplayRefreshHz(480)
    assertEquals(0, vm.fpsFlow.value)
    assertEquals(240, vm.displayRefreshHzFlow.value)

    vm.startMovement()
    org.junit.Assert.assertTrue(vm.uiState.value.cameraAnimation.isPlaying)
    org.junit.Assert.assertTrue(vm.uiState.value.cameraAnimation.startTimeNs > 0L)

    vm.stopMovement()
    assertFalse(vm.uiState.value.cameraAnimation.isPlaying)
    assertEquals(0L, vm.uiState.value.cameraAnimation.startTimeNs)
  }
}
