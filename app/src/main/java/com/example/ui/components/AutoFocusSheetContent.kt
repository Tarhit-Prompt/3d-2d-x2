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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CameraControlTarget
import com.example.model.CameraRigState
import com.example.model.FollowCameraMode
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
fun AutoFocusSheetContent(
    state: StudioUiState,
    onSelectTarget: (CameraControlTarget) -> Unit,
    onFocusSubject: () -> Unit,
    onSetSubjectTracking: (Boolean) -> Unit,
    onSetSelectedFollowMode: (FollowCameraMode) -> Unit,
    onSetGlobal2DFollowMode: (FollowCameraMode) -> Unit,
    onSetGlobalAllFollowMode: (FollowCameraMode) -> Unit,
    onUpdateRig: ((CameraRigState) -> CameraRigState) -> Unit
) {
    val activeRig = if (state.cameraControlTarget == CameraControlTarget.SCENE_CAMERA) {
        state.sceneCamera
    } else {
        state.editorCamera
    }
    val selectedObj = state.objects.firstOrNull { it.id in state.selectedIds }
    val activeFollowCount = state.objects.count { it.followCameraMode != FollowCameraMode.OFF }
    val focusTargetLabel = if (state.cameraControlTarget == CameraControlTarget.SCENE_CAMERA) {
        "Scene Camera"
    } else {
        "Viewport Camera"
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Target camera switcher (Viewport vs Scene Camera)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(BtnFillEnd)
                .border(1.dp, DividerColor, RoundedCornerShape(12.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            FocusTargetPill(
                label = "Viewport Camera",
                selected = state.cameraControlTarget == CameraControlTarget.VIEWPORT,
                onClick = { onSelectTarget(CameraControlTarget.VIEWPORT) },
                modifier = Modifier.weight(1f)
            )
            FocusTargetPill(
                label = "Scene Camera",
                selected = state.cameraControlTarget == CameraControlTarget.SCENE_CAMERA,
                onClick = { onSelectTarget(CameraControlTarget.SCENE_CAMERA) },
                modifier = Modifier.weight(1f)
            )
        }

        // One-tap Auto-Focus Subject
        Button(
            onClick = onFocusSubject,
            colors = ButtonDefaults.buttonColors(
                containerColor = ToolActiveBg,
                contentColor = IconActive
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .border(1.dp, BtnBorder, RoundedCornerShape(12.dp))
                .testTag("btn_dedicated_autofocus_subject")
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

        // Auto Subject Tracking Toggle for Camera Movements
        StudioToggleRow(
            title = "Auto Subject Tracking",
            subtitle = when {
                state.selectedIds.size > 1 -> "Keeping ${state.selectedIds.size} selected objects centered during motion"
                state.selectedIds.size == 1 -> "Smoothly tracking selected object during camera motion"
                else -> "Select one or more objects to lock tracking during motion"
            },
            checked = state.cameraAnimation.subjectTracking,
            onCheckedChange = onSetSubjectTracking
        )

        // Follow Camera Mode (Billboard / Screen Lock)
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
                        text = "Follow Camera (Auto-Rotate)",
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
                    "Rotate \"${selectedObj.name}\" automatically toward the camera or screen"
                } else {
                    "Rotate 2D images or 3D models continuously toward the active camera"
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
                        StudioPresetChip(
                            label = mode.label,
                            selected = selectedObj.followCameraMode == mode,
                            onClick = { onSetSelectedFollowMode(mode) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("focus_sheet_sel_${mode.name.lowercase()}")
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
                    modifier = Modifier.testTag("focus_sheet_2d_upright")
                )
                StudioPresetChip(
                    label = "2D: Screen",
                    selected = false,
                    onClick = { onSetGlobal2DFollowMode(FollowCameraMode.FULL_SCREEN) },
                    modifier = Modifier.testTag("focus_sheet_2d_screen")
                )
                StudioPresetChip(
                    label = "All: Follow",
                    selected = state.objects.isNotEmpty() && state.objects.all { it.followCameraMode != FollowCameraMode.OFF },
                    onClick = { onSetGlobalAllFollowMode(FollowCameraMode.UPRIGHT_Y) },
                    modifier = Modifier.testTag("focus_sheet_all_on")
                )
                StudioPresetChip(
                    label = "All: Off",
                    selected = state.objects.none { it.followCameraMode != FollowCameraMode.OFF },
                    onClick = { onSetGlobalAllFollowMode(FollowCameraMode.OFF) },
                    modifier = Modifier.testTag("focus_sheet_all_off")
                )
            }
        }

        // Depth of Field (Bokeh) Auto / Manual Focus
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
                        tint = if (activeRig.dofEnabled) IconActive else IconDefault,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "Depth of Field (Bokeh)",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = TextTitle
                        )
                        Text(
                            text = if (activeRig.dofEnabled) {
                                "Active · f/${"%.1f".format(activeRig.apertureFStop)}"
                            } else {
                                "Blur background smoothly around the focus target"
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = TextMuted
                        )
                    }
                }
                Switch(
                    checked = activeRig.dofEnabled,
                    onCheckedChange = { enabled -> onUpdateRig { it.copy(dofEnabled = enabled) } },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = BgMain,
                        checkedTrackColor = IconActive,
                        uncheckedThumbColor = IconDefault,
                        uncheckedTrackColor = BtnFillStart,
                        uncheckedBorderColor = BtnBorder
                    ),
                    modifier = Modifier.testTag("focus_sheet_toggle_dof")
                )
            }

            StudioSliderRow(
                label = "Aperture (f-stop)",
                value = activeRig.apertureFStop,
                valueRange = 1.2f..16.0f,
                valueLabel = "f/${"%.1f".format(activeRig.apertureFStop)}",
                onValueChange = { fStop ->
                    onUpdateRig { it.copy(apertureFStop = fStop.coerceIn(1.2f, 16.0f)) }
                }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(1.4f, 2.8f, 5.6f, 11.0f).forEach { presetF ->
                    StudioPresetChip(
                        label = "f/${"%.1f".format(presetF)}",
                        selected = activeRig.dofEnabled && kotlin.math.abs(activeRig.apertureFStop - presetF) < 0.15f,
                        onClick = { onUpdateRig { it.copy(dofEnabled = true, apertureFStop = presetF) } },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (activeRig.dofEnabled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StudioPresetChip(
                        label = "Auto Focus",
                        selected = activeRig.focusDistance <= 0.05f,
                        onClick = { onUpdateRig { it.copy(focusDistance = 0f) } }
                    )
                    Text(
                        text = if (activeRig.focusDistance <= 0.05f) {
                            "Tracking subject / target"
                        } else {
                            "Manual: ${"%.1f".format(activeRig.focusDistance)}m"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = IconDefault
                    )
                }

                val sliderFocus = if (activeRig.focusDistance <= 0.05f) {
                    activeRig.distance.coerceIn(0.8f, 24.0f)
                } else {
                    activeRig.focusDistance.coerceIn(0.8f, 24.0f)
                }
                StudioSliderRow(
                    label = "Focus Distance",
                    value = sliderFocus,
                    valueRange = 0.8f..24.0f,
                    valueLabel = if (activeRig.focusDistance <= 0.05f) "Auto" else "${"%.1f".format(activeRig.focusDistance)}m",
                    onValueChange = { dist ->
                        onUpdateRig { it.copy(focusDistance = dist.coerceIn(0.8f, 24.0f)) }
                    }
                )
            }
        }
    }
}

@Composable
private fun FocusTargetPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) ToolActiveBg else Color.Transparent)
            .border(
                width = if (selected) 1.dp else 0.dp,
                color = if (selected) BtnBorder else Color.Transparent,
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
