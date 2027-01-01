package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BlurOn
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CameraAnglePreset
import com.example.model.CameraControlTarget
import com.example.model.CameraMovementPreset
import com.example.model.CameraRigState
import com.example.model.CameraSheetTab
import com.example.model.FollowCameraMode
import com.example.model.MovementCategory
import com.example.model.StudioUiState
import com.example.ui.theme.BgMain
import com.example.ui.theme.BtnBorder
import com.example.ui.theme.BtnFillEnd
import com.example.ui.theme.BtnFillStart
import com.example.ui.theme.DividerColor
import com.example.ui.theme.IconActive
import com.example.ui.theme.IconDefault
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextTitle
import com.example.ui.theme.ToolActiveBg

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CameraSheetContent(
    state: StudioUiState,
    forceSceneCamTarget: Boolean = false,
    showTargetSwitcher: Boolean = true,
    onSelectTab: (CameraSheetTab) -> Unit,
    onSelectTarget: (CameraControlTarget) -> Unit,
    onApplyAnglePreset: (CameraAnglePreset) -> Unit,
    onUpdateRig: ((CameraRigState) -> CameraRigState) -> Unit,
    onTogglePlay: () -> Unit,
    onStop: () -> Unit,
    onSetLoop: (Boolean) -> Unit,
    onSetDuration: (Float) -> Unit,
    onSelectMovementPreset: (CameraMovementPreset) -> Unit,
    onSetSubjectTracking: (Boolean) -> Unit,
    onFocusSubject: () -> Unit = {},
    onSetSelectedFollowMode: (FollowCameraMode) -> Unit = {},
    onSetGlobal2DFollowMode: (FollowCameraMode) -> Unit = {},
    onSetGlobalAllFollowMode: (FollowCameraMode) -> Unit = {}
) {
    val activeRig = if (forceSceneCamTarget || state.cameraControlTarget == CameraControlTarget.SCENE_CAMERA) {
        state.sceneCamera
    } else {
        state.editorCamera
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (showTargetSwitcher) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(BtnFillEnd)
                    .border(1.dp, DividerColor, RoundedCornerShape(12.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TargetPill(
                    label = "Viewport Camera",
                    selected = state.cameraControlTarget == CameraControlTarget.VIEWPORT,
                    onClick = { onSelectTarget(CameraControlTarget.VIEWPORT) },
                    modifier = Modifier.weight(1f)
                )
                TargetPill(
                    label = "Scene Camera",
                    selected = state.cameraControlTarget == CameraControlTarget.SCENE_CAMERA,
                    onClick = { onSelectTarget(CameraControlTarget.SCENE_CAMERA) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // One-tap Camera Auto-Focus button: frames & focuses the active camera on the subject
        val focusTargetLabel = if (forceSceneCamTarget || state.cameraControlTarget == CameraControlTarget.SCENE_CAMERA) {
            "Scene Camera"
        } else {
            "Viewport Camera"
        }
        Button(
            onClick = onFocusSubject,
            colors = ButtonDefaults.buttonColors(
                containerColor = ToolActiveBg,
                contentColor = IconActive
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .border(1.dp, BtnBorder, RoundedCornerShape(12.dp))
                .testTag("btn_auto_focus_subject")
        ) {
            Icon(
                imageVector = Icons.Outlined.CenterFocusStrong,
                contentDescription = "Auto-Focus Subject",
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Auto-Focus Subject ($focusTargetLabel)",
                style = MaterialTheme.typography.labelLarge
            )
        }

        // Auto-Focus Mode (Follow Camera Subject Rotation for 2D Images & 3D Models)
        AutoFocusFollowCard(
            state = state,
            onSetSelectedFollowMode = onSetSelectedFollowMode,
            onSetGlobal2DFollowMode = onSetGlobal2DFollowMode,
            onSetGlobalAllFollowMode = onSetGlobalAllFollowMode
        )

        // Angle vs Movement Tab Switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(BtnFillStart)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            TargetPill(
                label = "Camera Angle",
                selected = state.cameraSheetTab == CameraSheetTab.ANGLE,
                onClick = { onSelectTab(CameraSheetTab.ANGLE) },
                modifier = Modifier.weight(1f).testTag("tab_camera_angle")
            )
            TargetPill(
                label = "Camera Movement",
                selected = state.cameraSheetTab == CameraSheetTab.MOVEMENT,
                onClick = { onSelectTab(CameraSheetTab.MOVEMENT) },
                modifier = Modifier.weight(1f).testTag("tab_camera_movement")
            )
        }

        if (state.cameraSheetTab == CameraSheetTab.ANGLE) {
            Text(
                text = "Auto Cinematic Angles",
                style = MaterialTheme.typography.titleSmall,
                color = TextTitle
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CameraAnglePreset.entries.forEach { preset ->
                    StudioPresetChip(
                        label = preset.label,
                        selected = kotlin.math.abs(activeRig.azimuthDeg - preset.azimuthDeg) < 1f &&
                            kotlin.math.abs(activeRig.elevationDeg - preset.elevationDeg) < 1f,
                        onClick = { onApplyAnglePreset(preset) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            DepthOfFieldCard(
                rig = activeRig,
                onUpdateRig = onUpdateRig
            )

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Manual Controls",
                style = MaterialTheme.typography.titleSmall,
                color = TextTitle
            )

            StudioSliderRow(
                label = "Orbit Azimuth",
                value = ((activeRig.azimuthDeg % 360f) + 360f) % 360f,
                valueRange = 0f..360f,
                valueLabel = "${(((activeRig.azimuthDeg % 360f) + 360f) % 360f).toInt()}°",
                onValueChange = { v -> onUpdateRig { it.copy(azimuthDeg = v) } }
            )
            StudioSliderRow(
                label = "Elevation / Pitch",
                value = activeRig.elevationDeg,
                valueRange = -85f..85f,
                valueLabel = "${activeRig.elevationDeg.toInt()}°",
                onValueChange = { v -> onUpdateRig { it.copy(elevationDeg = v) } }
            )
            StudioSliderRow(
                label = "Distance / Zoom",
                value = activeRig.distance,
                valueRange = 1.2f..32f,
                valueLabel = "%.1fm".format(activeRig.distance),
                onValueChange = { v -> onUpdateRig { it.copy(distance = v) } }
            )
            StudioSliderRow(
                label = "Field of View (FOV)",
                value = activeRig.fovDeg,
                valueRange = 18f..95f,
                valueLabel = "${activeRig.fovDeg.toInt()}°",
                onValueChange = { v -> onUpdateRig { it.copy(fovDeg = v) } }
            )
            StudioSliderRow(
                label = "Pan Horizontal (X)",
                value = activeRig.panX,
                valueRange = -10f..10f,
                valueLabel = "%.2f".format(activeRig.panX),
                onValueChange = { v -> onUpdateRig { it.copy(panX = v) } }
            )
            StudioSliderRow(
                label = "Pan Vertical (Y)",
                value = activeRig.panY,
                valueRange = -5f..10f,
                valueLabel = "%.2f".format(activeRig.panY),
                onValueChange = { v -> onUpdateRig { it.copy(panY = v) } }
            )
            StudioSliderRow(
                label = "Dutch Roll Tilt",
                value = activeRig.rollDeg,
                valueRange = -45f..45f,
                valueLabel = "${activeRig.rollDeg.toInt()}°",
                onValueChange = { v -> onUpdateRig { it.copy(rollDeg = v) } }
            )
        } else {
            val anim = state.cameraAnimation

            // Playback Controls: Single Play / Stop toggle button + Loop checkbox
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { if (anim.isPlaying) onStop() else onTogglePlay() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (anim.isPlaying) ToolActiveBg else IconActive,
                        contentColor = if (anim.isPlaying) IconActive else BgMain
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(46.dp).testTag("btn_play_movement")
                ) {
                    Icon(
                        imageVector = if (anim.isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        contentDescription = if (anim.isPlaying) "Stop" else "Play Movement",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (anim.isPlaying) "Stop" else "Play Movement",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                Row(
                    modifier = Modifier
                        .height(46.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (anim.loop) ToolActiveBg else BtnFillStart)
                        .border(
                            1.dp,
                            if (anim.loop) IconDefault else DividerColor,
                            RoundedCornerShape(12.dp)
                        )
                        .clickable { onSetLoop(!anim.loop) }
                        .padding(horizontal = 10.dp)
                        .testTag("toggle_loop_movement"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (anim.loop) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                        contentDescription = "Loop Movement",
                        tint = if (anim.loop) IconActive else IconDefault,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Loop",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (anim.loop) IconActive else TextTitle
                    )
                }
            }

            if (anim.isPlaying) {
                val statusMsg = if (anim.pauseRemainingSec > 0f) {
                    "Loop pause: ${"%.1f".format(anim.pauseRemainingSec)}s"
                } else {
                    "Cycle progress: ${(anim.progress * 100).toInt()}%"
                }
                Text(
                    text = statusMsg,
                    style = MaterialTheme.typography.labelSmall,
                    color = IconActive
                )
            }

            StudioSliderRow(
                label = "Motion Duration",
                value = anim.durationSec,
                valueRange = 0.5f..120.0f,
                valueLabel = "${"%.1f".format(anim.durationSec)}s",
                onValueChange = onSetDuration
            )

            StudioToggleRow(
                title = "Auto Subject Tracking",
                subtitle = when {
                    state.selectedIds.size > 1 -> "Tracking combined center of ${state.selectedIds.size} selected objects"
                    state.selectedIds.size == 1 -> "Tracking selected object smoothly"
                    else -> "Select 1 or more objects to track automatically"
                },
                checked = anim.subjectTracking,
                onCheckedChange = onSetSubjectTracking
            )

            MovementCategory.entries.forEach { cat ->
                Text(
                    text = cat.label,
                    style = MaterialTheme.typography.titleSmall,
                    color = IconDefault
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CameraMovementPreset.entries.filter { it.category == cat }.forEach { preset ->
                        StudioPresetChip(
                            label = preset.label,
                            selected = anim.preset == preset,
                            onClick = { onSelectMovementPreset(preset) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AutoFocusFollowCard(
    state: StudioUiState,
    onSetSelectedFollowMode: (FollowCameraMode) -> Unit,
    onSetGlobal2DFollowMode: (FollowCameraMode) -> Unit,
    onSetGlobalAllFollowMode: (FollowCameraMode) -> Unit
) {
    val selectedObj = state.objects.firstOrNull { it.id in state.selectedIds }
    val activeFollowCount = state.objects.count { it.followCameraMode != FollowCameraMode.OFF }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(BtnFillEnd)
            .border(1.dp, DividerColor, RoundedCornerShape(12.dp))
            .padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.CenterFocusStrong,
                    contentDescription = null,
                    tint = if (activeFollowCount > 0) IconActive else IconDefault,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Auto-Focus Mode (Follow Camera)",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = TextTitle
                )
            }
            if (activeFollowCount > 0) {
                Text(
                    text = "$activeFollowCount active",
                    style = MaterialTheme.typography.labelSmall,
                    color = IconActive
                )
            }
        }

        Text(
            text = if (selectedObj != null) {
                "Rotate \"${selectedObj.name}\" automatically to follow the camera / screen movement"
            } else {
                "Rotate 2D images or 3D models to continuously face the active camera / screen"
            },
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
            color = TextMuted
        )

        if (selectedObj != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FollowCameraMode.entries.forEach { mode ->
                    val isSelected = selectedObj.followCameraMode == mode
                    StudioPresetChip(
                        label = mode.label,
                        selected = isSelected,
                        onClick = { onSetSelectedFollowMode(mode) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("autofocus_sel_${mode.name.lowercase()}")
                    )
                }
            }
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StudioPresetChip(
                label = "2D: Y-Follow",
                selected = false,
                onClick = { onSetGlobal2DFollowMode(FollowCameraMode.UPRIGHT_Y) },
                modifier = Modifier.testTag("autofocus_2d_upright")
            )
            StudioPresetChip(
                label = "2D: Screen",
                selected = false,
                onClick = { onSetGlobal2DFollowMode(FollowCameraMode.FULL_SCREEN) },
                modifier = Modifier.testTag("autofocus_2d_screen")
            )
            StudioPresetChip(
                label = "All: Follow Cam",
                selected = state.objects.isNotEmpty() && state.objects.all { it.followCameraMode != FollowCameraMode.OFF },
                onClick = { onSetGlobalAllFollowMode(FollowCameraMode.UPRIGHT_Y) },
                modifier = Modifier.testTag("autofocus_all_on")
            )
            StudioPresetChip(
                label = "All: Off",
                selected = state.objects.none { it.followCameraMode != FollowCameraMode.OFF },
                onClick = { onSetGlobalAllFollowMode(FollowCameraMode.OFF) },
                modifier = Modifier.testTag("autofocus_all_off")
            )
        }
    }
}

@Composable
private fun TargetPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) ToolActiveBg else androidx.compose.ui.graphics.Color.Transparent)
            .border(
                width = if (selected) 1.dp else 0.dp,
                color = if (selected) BtnBorder else androidx.compose.ui.graphics.Color.Transparent,
                shape = RoundedCornerShape(9.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
            Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = if (selected) IconActive else IconDefault
        )
    }
}

@Composable
private fun DepthOfFieldCard(
    rig: CameraRigState,
    onUpdateRig: ((CameraRigState) -> CameraRigState) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(BtnFillEnd)
            .border(1.dp, DividerColor, RoundedCornerShape(12.dp))
            .padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onUpdateRig { it.copy(dofEnabled = !it.dofEnabled) } },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Outlined.BlurOn,
                    contentDescription = null,
                    tint = if (rig.dofEnabled) IconActive else IconDefault,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = "Depth of Field (Bokeh)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = TextTitle
                    )
                    Text(
                        text = if (rig.dofEnabled) {
                            "Optical bokeh active · f/${"%.1f".format(rig.apertureFStop)}"
                        } else {
                            "Enable realistic lens blur around focus plane"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        color = TextMuted
                    )
                }
            }
            Switch(
                checked = rig.dofEnabled,
                onCheckedChange = { enabled -> onUpdateRig { it.copy(dofEnabled = enabled) } },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = BgMain,
                    checkedTrackColor = IconActive,
                    uncheckedThumbColor = IconDefault,
                    uncheckedTrackColor = BtnFillStart,
                    uncheckedBorderColor = BtnBorder
                ),
                modifier = Modifier.testTag("toggle_dof_enabled")
            )
        }

        StudioSliderRow(
            label = "Aperture (f-stop)",
            value = rig.apertureFStop,
            valueRange = 1.2f..16.0f,
            valueLabel = "f/${"%.1f".format(rig.apertureFStop)}",
            onValueChange = { fStop ->
                onUpdateRig { it.copy(apertureFStop = fStop.coerceIn(1.2f, 16.0f)) }
            },
            modifier = Modifier.testTag("slider_dof_aperture")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(1.4f, 2.8f, 5.6f, 11.0f).forEach { presetF ->
                StudioPresetChip(
                    label = "f/${"%.1f".format(presetF)}",
                    selected = rig.dofEnabled && kotlin.math.abs(rig.apertureFStop - presetF) < 0.15f,
                    onClick = {
                        onUpdateRig { it.copy(dofEnabled = true, apertureFStop = presetF) }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chip_aperture_${presetF.toString().replace('.', '_')}")
                )
            }
        }

        if (rig.dofEnabled) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StudioPresetChip(
                    label = "Auto Focus",
                    selected = rig.focusDistance <= 0.05f,
                    onClick = { onUpdateRig { it.copy(focusDistance = 0f) } },
                    modifier = Modifier.testTag("chip_dof_autofocus")
                )
                Text(
                    text = if (rig.focusDistance <= 0.05f) {
                        "Tracking subject / target"
                    } else {
                        "Manual focus: ${"%.1f".format(rig.focusDistance)}m"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = IconDefault
                )
            }

            val sliderFocus = if (rig.focusDistance <= 0.05f) {
                rig.distance.coerceIn(0.8f, 24.0f)
            } else {
                rig.focusDistance.coerceIn(0.8f, 24.0f)
            }
            StudioSliderRow(
                label = "Focus Distance",
                value = sliderFocus,
                valueRange = 0.8f..24.0f,
                valueLabel = if (rig.focusDistance <= 0.05f) "Auto" else "${"%.1f".format(rig.focusDistance)}m",
                onValueChange = { dist ->
                    onUpdateRig { it.copy(focusDistance = dist.coerceIn(0.8f, 24.0f)) }
                },
                modifier = Modifier.testTag("slider_dof_focus_dist")
            )
        }
    }
}
