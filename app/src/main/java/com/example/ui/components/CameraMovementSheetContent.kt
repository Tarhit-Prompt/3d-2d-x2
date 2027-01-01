package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VideoCameraFront
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CameraMovementPreset
import com.example.model.MovementCategory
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
 * Dedicated Camera Movement sheet with 28 cinema camera movements grouped by category
 * in a large, symmetrical, icon-based 2-column grid.
 */
@Composable
fun CameraMovementSheetContent(
    state: StudioUiState,
    onSelectPreset: (CameraMovementPreset) -> Unit,
    onTogglePlay: () -> Unit,
    onStop: () -> Unit,
    onSetLoop: (Boolean) -> Unit,
    onSetTrackSubject: (Boolean) -> Unit,
    onSetDuration: (Float) -> Unit,
    onSetSpeed: (Float) -> Unit = {}
) {
    val anim = state.cameraAnimation
    var selectedCategory by remember { mutableStateOf<MovementCategory?>(null) }

    val filtered = remember(selectedCategory) {
        if (selectedCategory == null) CameraMovementPreset.entries
        else CameraMovementPreset.entries.filter { it.category == selectedCategory }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Single Play / Stop toggle button
        Button(
            onClick = { if (anim.isPlaying) onStop() else onTogglePlay() },
            colors = ButtonDefaults.buttonColors(
                containerColor = if (anim.isPlaying) ToolActiveBg else TzAccentPrimary,
                contentColor = if (anim.isPlaying) IconActive else Color.White
            ),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
            modifier = Modifier.fillMaxWidth().height(42.dp)
        ) {
            Icon(
                imageVector = if (anim.isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                contentDescription = if (anim.isPlaying) "Stop" else "Play Move",
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (anim.isPlaying) "Stop" else "Play Move",
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                softWrap = false
            )
        }

        // Quick toggles + duration
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StudioPresetChip(
                label = if (anim.loop) "Loop: ON" else "Loop: OFF",
                selected = anim.loop,
                onClick = { onSetLoop(!anim.loop) },
                modifier = Modifier.weight(1f)
            )
            StudioPresetChip(
                label = if (anim.subjectTracking) "Track: ON" else "Track: OFF",
                selected = anim.subjectTracking,
                onClick = { onSetTrackSubject(!anim.subjectTracking) },
                modifier = Modifier.weight(1f)
            )
        }

        StudioSliderRow(
            label = "Duration",
            value = anim.durationSec,
            valueRange = 0.5f..120.0f,
            valueLabel = "%.1fs".format(anim.durationSec),
            onValueChange = onSetDuration
        )

        StudioSliderRow(
            label = "Movement Speed",
            value = anim.speedMultiplier.coerceIn(0.25f, 3.0f),
            valueRange = 0.25f..3.0f,
            valueLabel = "%.2fx".format(anim.speedMultiplier),
            onValueChange = onSetSpeed
        )

        // Category filter bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StudioPresetChip(
                label = "All (${CameraMovementPreset.entries.size})",
                selected = selectedCategory == null,
                onClick = { selectedCategory = null }
            )
            MovementCategory.entries.forEach { cat ->
                StudioPresetChip(
                    label = cat.label,
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat }
                )
            }
        }

        // Symmetrical 2-column icon-based movement grid
        filtered.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                pair.forEach { preset ->
                    val isSelected = anim.preset == preset
                    val icon = when (preset.category) {
                        MovementCategory.ORBIT -> Icons.Rounded.Refresh
                        MovementCategory.DOLLY -> Icons.Rounded.ZoomIn
                        MovementCategory.PAN_TRACK -> Icons.Rounded.VideoCameraFront
                        MovementCategory.AERIAL -> Icons.Rounded.Flight
                        MovementCategory.CINEMATIC -> Icons.Rounded.MovieFilter
                    }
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
                            .clickable { onSelectPreset(preset) }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (isSelected) TzAccentBlue else TextMuted,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = TextTitle,
                                maxLines = 1
                            )
                            Text(
                                text = preset.category.label,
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
