package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CameraAnglePreset
import com.example.model.CameraControlTarget
import com.example.model.StudioUiState
import com.example.ui.theme.BtnFillEnd
import com.example.ui.theme.DividerColor
import com.example.ui.theme.IconActive
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextTitle
import com.example.ui.theme.ToolActiveBg
import com.example.ui.theme.TzAccentBlue
import com.example.ui.theme.TzAccentPrimary

/**
 * Dedicated Camera Angle sheet with 24 cinema angles in a symmetrical 2-column icon grid.
 */
@Composable
fun CameraAngleSheetContent(
    state: StudioUiState,
    onSelectTarget: (CameraControlTarget) -> Unit,
    onApplyPreset: (CameraAnglePreset) -> Unit,
    onSetFov: (Float) -> Unit,
    onResetView: () -> Unit,
    onFocusSubject: () -> Unit
) {
    val activeRig = if (state.cameraControlTarget == CameraControlTarget.SCENE_CAMERA) {
        state.sceneCamera
    } else {
        state.editorCamera
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Target switcher + Auto-Focus + Reset
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StudioPresetChip(
                label = "Viewport",
                selected = state.cameraControlTarget == CameraControlTarget.VIEWPORT,
                onClick = { onSelectTarget(CameraControlTarget.VIEWPORT) },
                modifier = Modifier.weight(1f)
            )
            StudioPresetChip(
                label = "Scene Cam",
                selected = state.cameraControlTarget == CameraControlTarget.SCENE_CAMERA,
                onClick = { onSelectTarget(CameraControlTarget.SCENE_CAMERA) },
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(BtnFillEnd)
                    .border(1.dp, DividerColor, RoundedCornerShape(10.dp))
                    .clickable(onClick = onFocusSubject),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.CenterFocusStrong, contentDescription = "Focus Subject", tint = IconActive, modifier = Modifier.size(17.dp))
            }
            TextButton(onClick = onResetView) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Reset", tint = TzAccentBlue, modifier = Modifier.size(15.dp))
                Text(" Reset", color = TzAccentBlue, style = MaterialTheme.typography.labelSmall)
            }
        }

        StudioSliderRow(
            label = "Lens FOV",
            value = activeRig.fovDeg,
            valueRange = 18f..95f,
            valueLabel = "${activeRig.fovDeg.toInt()}°",
            onValueChange = onSetFov
        )

        Text(
            text = "All Cinema Camera Angles (${CameraAnglePreset.entries.size})",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = TextMuted
        )

        // Symmetrical 2-column icon-based angle grid
        CameraAnglePreset.entries.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                pair.forEach { preset ->
                    val isSelected = kotlin.math.abs(activeRig.azimuthDeg - preset.azimuthDeg) < 2f &&
                        kotlin.math.abs(activeRig.elevationDeg - preset.elevationDeg) < 2f &&
                        kotlin.math.abs(activeRig.rollDeg - preset.rollDeg) < 2f
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSelected) ToolActiveBg else BtnFillEnd)
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) TzAccentPrimary else DividerColor,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { onApplyPreset(preset) }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CameraAlt,
                            contentDescription = null,
                            tint = if (isSelected) TzAccentBlue else TextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 11.5.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = TextTitle,
                                maxLines = 1
                            )
                            Text(
                                text = "${preset.fovDeg.toInt()}° • ${preset.elevationDeg.toInt()}°",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                color = TextMuted,
                                maxLines = 1
                            )
                        }
                    }
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
