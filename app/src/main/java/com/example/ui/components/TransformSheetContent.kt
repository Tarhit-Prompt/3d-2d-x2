package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.FilterCenterFocus
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VerticalAlignBottom
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.SceneObject
import com.example.model.Transform3D
import com.example.model.TransformTool
import com.example.model.Vec3
import com.example.ui.theme.BtnFillEnd
import com.example.ui.theme.DividerColor
import com.example.ui.theme.IconActive
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextTitle
import com.example.ui.theme.TzAccentBlue

/**
 * Slider-based Transform tool sheet (Move / Rotate / Scale) using TZ Photo Editor's
 * custom round-thumb TzSeekBar and quick position/alignment controls.
 */
@Composable
fun TransformSheetContent(
    tool: TransformTool,
    selectedObject: SceneObject?,
    onUpdateTransform: (Transform3D) -> Unit,
    onResetTransform: () -> Unit
) {
    if (selectedObject == null) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(BtnFillEnd)
                .border(1.dp, DividerColor, RoundedCornerShape(12.dp))
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Select a 2D image or 3D model in the scene to adjust its transform.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted
            )
        }
        return
    }

    val t = selectedObject.transform

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = selectedObject.name,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = TextTitle,
                maxLines = 1
            )
            TextButton(onClick = onResetTransform) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Reset",
                    tint = TzAccentBlue,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = " Reset",
                    style = MaterialTheme.typography.labelMedium,
                    color = TzAccentBlue
                )
            }
        }

        when (tool) {
            TransformTool.MOVE, TransformTool.NONE -> {
                val nudge = 0.5f
                Text(
                    text = "Quick Align & Nudge",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = TextMuted
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QuickActionTile(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        label = "Left",
                        modifier = Modifier.weight(1f),
                        onClick = { onUpdateTransform(t.copy(position = t.position.copy(x = (t.position.x - nudge).coerceIn(-12f, 12f)))) }
                    )
                    QuickActionTile(
                        icon = Icons.AutoMirrored.Rounded.ArrowForward,
                        label = "Right",
                        modifier = Modifier.weight(1f),
                        onClick = { onUpdateTransform(t.copy(position = t.position.copy(x = (t.position.x + nudge).coerceIn(-12f, 12f)))) }
                    )
                    QuickActionTile(
                        icon = Icons.Rounded.ArrowUpward,
                        label = "Up",
                        modifier = Modifier.weight(1f),
                        onClick = { onUpdateTransform(t.copy(position = t.position.copy(y = (t.position.y + nudge).coerceIn(-6f, 12f)))) }
                    )
                    QuickActionTile(
                        icon = Icons.Rounded.ArrowDownward,
                        label = "Down",
                        modifier = Modifier.weight(1f),
                        onClick = { onUpdateTransform(t.copy(position = t.position.copy(y = (t.position.y - nudge).coerceIn(-6f, 12f)))) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QuickActionTile(
                        icon = Icons.Rounded.FilterCenterFocus,
                        label = "Center XZ",
                        modifier = Modifier.weight(1f),
                        onClick = { onUpdateTransform(t.copy(position = Vec3(0f, t.position.y, 0f))) }
                    )
                    QuickActionTile(
                        icon = Icons.Rounded.VerticalAlignBottom,
                        label = "Floor Y=0",
                        modifier = Modifier.weight(1f),
                        onClick = { onUpdateTransform(t.copy(position = t.position.copy(y = 0f))) }
                    )
                }

                StudioSliderRow(
                    label = "Position X",
                    value = t.position.x,
                    valueRange = -12f..12f,
                    valueLabel = "%.2f m".format(t.position.x),
                    onValueChange = { onUpdateTransform(t.copy(position = t.position.copy(x = it))) }
                )
                StudioSliderRow(
                    label = "Position Y",
                    value = t.position.y,
                    valueRange = -6f..12f,
                    valueLabel = "%.2f m".format(t.position.y),
                    onValueChange = { onUpdateTransform(t.copy(position = t.position.copy(y = it))) }
                )
                StudioSliderRow(
                    label = "Position Z",
                    value = t.position.z,
                    valueRange = -12f..12f,
                    valueLabel = "%.2f m".format(t.position.z),
                    onValueChange = { onUpdateTransform(t.copy(position = t.position.copy(z = it))) }
                )
            }

            TransformTool.ROTATE -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(0f to "0°", 90f to "90°", 180f to "180°", -90f to "-90°").forEach { (deg, lbl) ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(BtnFillEnd)
                                .border(1.dp, DividerColor, RoundedCornerShape(10.dp))
                                .clickable { onUpdateTransform(t.copy(rotationDeg = t.rotationDeg.copy(y = deg))) }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Y $lbl",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = TextTitle,
                                maxLines = 1
                            )
                        }
                    }
                }

                StudioSliderRow(
                    label = "Rotate X",
                    value = t.rotationDeg.x.coerceIn(-180f, 180f),
                    valueRange = -180f..180f,
                    valueLabel = "%.0f°".format(t.rotationDeg.x),
                    onValueChange = { onUpdateTransform(t.copy(rotationDeg = t.rotationDeg.copy(x = it))) }
                )
                StudioSliderRow(
                    label = "Rotate Y",
                    value = t.rotationDeg.y.coerceIn(-180f, 180f),
                    valueRange = -180f..180f,
                    valueLabel = "%.0f°".format(t.rotationDeg.y),
                    onValueChange = { onUpdateTransform(t.copy(rotationDeg = t.rotationDeg.copy(y = it))) }
                )
                StudioSliderRow(
                    label = "Rotate Z",
                    value = t.rotationDeg.z.coerceIn(-180f, 180f),
                    valueRange = -180f..180f,
                    valueLabel = "%.0f°".format(t.rotationDeg.z),
                    onValueChange = { onUpdateTransform(t.copy(rotationDeg = t.rotationDeg.copy(z = it))) }
                )
            }

            TransformTool.SCALE -> {
                val avgScale = ((t.scale.x + t.scale.y + t.scale.z) / 3f).coerceIn(0.1f, 6f)
                StudioSliderRow(
                    label = "Uniform Scale",
                    value = avgScale,
                    valueRange = 0.1f..6.0f,
                    valueLabel = "%.2fx".format(avgScale),
                    onValueChange = { s ->
                        onUpdateTransform(t.copy(scale = Vec3(s, s, s)))
                    }
                )
                StudioSliderRow(
                    label = "Scale X (Width)",
                    value = t.scale.x.coerceIn(0.1f, 6f),
                    valueRange = 0.1f..6.0f,
                    valueLabel = "%.2fx".format(t.scale.x),
                    onValueChange = { onUpdateTransform(t.copy(scale = t.scale.copy(x = it))) }
                )
                StudioSliderRow(
                    label = "Scale Y (Height)",
                    value = t.scale.y.coerceIn(0.1f, 6f),
                    valueRange = 0.1f..6.0f,
                    valueLabel = "%.2fx".format(t.scale.y),
                    onValueChange = { onUpdateTransform(t.copy(scale = t.scale.copy(y = it))) }
                )
                StudioSliderRow(
                    label = "Scale Z (Depth)",
                    value = t.scale.z.coerceIn(0.1f, 6f),
                    valueRange = 0.1f..6.0f,
                    valueLabel = "%.2fx".format(t.scale.z),
                    onValueChange = { onUpdateTransform(t.copy(scale = t.scale.copy(z = it))) }
                )
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(BtnFillEnd)
            .border(1.dp, DividerColor, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = IconActive,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Medium),
            color = TextTitle,
            maxLines = 1,
            softWrap = false
        )
    }
}
