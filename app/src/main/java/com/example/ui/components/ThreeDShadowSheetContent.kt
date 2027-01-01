package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.SceneObject
import com.example.model.ThreeDShadowConfig
import com.example.model.ThreeDShadowPreset
import com.example.ui.theme.BtnFillEnd
import com.example.ui.theme.DividerColor
import com.example.ui.theme.IconActive
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextTitle
import com.example.ui.theme.TzAccentBlue
import com.example.ui.theme.TzAccentPrimary

private val ShadowColorSwatches = listOf(
    0xFF000000L,
    0xFF1E293BL,
    0xFF1E3A8AL,
    0xFF4C1D95L,
    0xFF7F1D1DL
)

/**
 * Clean, section-based 3D Shadow tool sheet matching TZ Photo Editor design language,
 * custom round-thumb TzSeekBar sliders, and an inline HSV Color Picker (Hue + Sat/Val).
 */
@Composable
fun ThreeDShadowSheetContent(
    selectedObject: SceneObject?,
    onUpdateShadow: ((ThreeDShadowConfig) -> ThreeDShadowConfig) -> Unit,
    onResetShadow: () -> Unit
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
                text = "Select a 2D image or 3D model in the scene to configure its 3D Shadow.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted
            )
        }
        return
    }

    val cfg = selectedObject.threeDShadow
    var showColorPicker by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header row: On/Off toggle + Reset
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
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                StudioPresetChip(
                    label = if (cfg.enabled) "Shadow ON" else "Shadow OFF",
                    selected = cfg.enabled,
                    onClick = { onUpdateShadow { it.copy(enabled = !it.enabled) } }
                )
                TextButton(onClick = onResetShadow) {
                    Text(text = "Reset", color = TzAccentBlue)
                }
            }
        }

        // Section 1: Shadow Presets
        Text(
            text = "Shadow Mode",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = TextMuted
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ThreeDShadowPreset.entries.forEach { preset ->
                StudioPresetChip(
                    label = preset.label,
                    selected = cfg.preset == preset,
                    onClick = { onUpdateShadow { it.copy(preset = preset, enabled = true) } },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Section 2: Shadow Color + Inline TZ-Style HSV Color Picker
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Color & Tint",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = TextMuted
            )
            if (!cfg.autoColor) {
                Text(
                    text = "#%06X".format(cfg.manualColorArgb and 0xFFFFFFL),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = TextTitle
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StudioPresetChip(
                label = "Auto",
                selected = cfg.autoColor,
                onClick = { onUpdateShadow { it.copy(autoColor = true, enabled = true) } }
            )
            ShadowColorSwatches.forEach { argb ->
                val isSelected = !cfg.autoColor && cfg.manualColorArgb == argb
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color(argb))
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) TzAccentBlue else DividerColor,
                            shape = CircleShape
                        )
                        .clickable {
                            onUpdateShadow { it.copy(autoColor = false, manualColorArgb = argb, enabled = true) }
                        }
                )
            }
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(if (showColorPicker) TzAccentPrimary else BtnFillEnd)
                    .border(
                        width = 1.dp,
                        color = if (showColorPicker) TzAccentBlue else DividerColor,
                        shape = CircleShape
                    )
                    .clickable { showColorPicker = !showColorPicker },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Colorize,
                    contentDescription = "Custom Color Picker",
                    tint = IconActive,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        AnimatedVisibility(visible = showColorPicker) {
            TzInlineHsvColorPicker(
                initialColorArgb = cfg.manualColorArgb,
                onColorPicked = { newArgb ->
                    onUpdateShadow { it.copy(autoColor = false, manualColorArgb = newArgb, enabled = true) }
                }
            )
        }

        // Section 3: Softness & Shape (GPU 21-tap Vogel-disk Gaussian Blur)
        Text(
            text = "Softness & Shape",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = TextMuted
        )
        StudioSliderRow(
            label = "Opacity",
            value = cfg.opacity * 100f,
            valueRange = 0f..100f,
            valueLabel = "${(cfg.opacity * 100f).toInt()}%",
            onValueChange = { v -> onUpdateShadow { it.copy(opacity = (v / 100f).coerceIn(0f, 1f), enabled = true) } }
        )
        StudioSliderRow(
            label = "Blur",
            value = cfg.blur,
            valueRange = 0f..100f,
            valueLabel = "${cfg.blur.toInt()}",
            onValueChange = { v -> onUpdateShadow { it.copy(blur = v.coerceIn(0f, 100f), enabled = true) } }
        )
        StudioSliderRow(
            label = "Hardness",
            value = cfg.hardness * 100f,
            valueRange = 0f..100f,
            valueLabel = "${(cfg.hardness * 100f).toInt()}%",
            onValueChange = { v -> onUpdateShadow { it.copy(hardness = (v / 100f).coerceIn(0f, 1f), enabled = true) } }
        )
        StudioSliderRow(
            label = "Stretch",
            value = cfg.stretch * 100f,
            valueRange = 15f..350f,
            valueLabel = "${(cfg.stretch * 100f).toInt()}%",
            onValueChange = { v -> onUpdateShadow { it.copy(stretch = (v / 100f).coerceIn(0.15f, 3.5f), enabled = true) } }
        )
        StudioSliderRow(
            label = "Expand",
            value = cfg.expand * 100f,
            valueRange = 0f..200f,
            valueLabel = "${(cfg.expand * 100f).toInt()}%",
            onValueChange = { v -> onUpdateShadow { it.copy(expand = (v / 100f).coerceIn(0f, 2f), enabled = true) } }
        )

        // Section 4: Angle & Offset
        Text(
            text = "Angle & Position",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = TextMuted
        )
        StudioSliderRow(
            label = "Angle",
            value = cfg.angleDeg,
            valueRange = 0f..360f,
            valueLabel = "${cfg.angleDeg.toInt()}°",
            onValueChange = { v -> onUpdateShadow { it.copy(angleDeg = v.coerceIn(0f, 360f), enabled = true) } }
        )
        StudioSliderRow(
            label = "Distance",
            value = cfg.distance,
            valueRange = 0f..700f,
            valueLabel = "${cfg.distance.toInt()}",
            onValueChange = { v -> onUpdateShadow { it.copy(distance = v.coerceIn(0f, 700f), enabled = true) } }
        )
        StudioSliderRow(
            label = "Offset X",
            value = cfg.offsetX,
            valueRange = -500f..500f,
            valueLabel = "${cfg.offsetX.toInt()}",
            onValueChange = { v -> onUpdateShadow { it.copy(offsetX = v.coerceIn(-500f, 500f), enabled = true) } }
        )
        StudioSliderRow(
            label = "Offset Y",
            value = cfg.offsetY,
            valueRange = -500f..500f,
            valueLabel = "${cfg.offsetY.toInt()}",
            onValueChange = { v -> onUpdateShadow { it.copy(offsetY = v.coerceIn(-500f, 500f), enabled = true) } }
        )
    }
}

@Composable
private fun TzInlineHsvColorPicker(
    initialColorArgb: Long,
    onColorPicked: (Long) -> Unit
) {
    val initHsv = remember(initialColorArgb) {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(initialColorArgb.toInt(), hsv)
        hsv
    }
    var hue by remember { mutableFloatStateOf(initHsv[0]) }
    var sat by remember { mutableFloatStateOf(initHsv[1]) }
    var value by remember { mutableFloatStateOf(initHsv[2]) }
    var svBoxSize by remember { mutableStateOf(IntSize.Zero) }
    var hueBarSize by remember { mutableStateOf(IntSize.Zero) }

    fun emit() {
        val col = Color.hsv(hue.coerceIn(0f, 360f), sat.coerceIn(0f, 1f), value.coerceIn(0f, 1f))
        onColorPicked(col.toArgb().toLong() or 0xFF000000L)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(BtnFillEnd)
            .border(1.dp, DividerColor, RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Saturation / Value 2D gradient pad
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(118.dp)
                .clip(RoundedCornerShape(10.dp))
                .border(1.dp, DividerColor, RoundedCornerShape(10.dp))
                .onSizeChanged { svBoxSize = it }
                .pointerInput(Unit) {
                    detectTapGestures { pos ->
                        if (svBoxSize.width > 0 && svBoxSize.height > 0) {
                            sat = (pos.x / svBoxSize.width).coerceIn(0f, 1f)
                            value = (1f - pos.y / svBoxSize.height).coerceIn(0f, 1f)
                            emit()
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        if (svBoxSize.width > 0 && svBoxSize.height > 0) {
                            sat = (change.position.x / svBoxSize.width).coerceIn(0f, 1f)
                            value = (1f - change.position.y / svBoxSize.height).coerceIn(0f, 1f)
                            emit()
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxWidth().height(118.dp)) {
                val hueColor = Color.hsv(hue.coerceIn(0f, 360f), 1f, 1f)
                drawRect(brush = Brush.horizontalGradient(listOf(Color.White, hueColor)))
                drawRect(brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                val cx = sat * size.width
                val cy = (1f - value) * size.height
                drawCircle(color = Color.White, radius = 9.dp.toPx(), center = Offset(cx, cy), style = Stroke(width = 2.5.dp.toPx()))
                drawCircle(color = Color.Black.copy(alpha = 0.55f), radius = 10.5.dp.toPx(), center = Offset(cx, cy), style = Stroke(width = 1.dp.toPx()))
            }
        }

        // Hue rainbow strip
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp)
                .clip(RoundedCornerShape(11.dp))
                .border(1.dp, DividerColor, RoundedCornerShape(11.dp))
                .onSizeChanged { hueBarSize = it }
                .pointerInput(Unit) {
                    detectTapGestures { pos ->
                        if (hueBarSize.width > 0) {
                            hue = ((pos.x / hueBarSize.width) * 360f).coerceIn(0f, 360f)
                            emit()
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        if (hueBarSize.width > 0) {
                            hue = ((change.position.x / hueBarSize.width) * 360f).coerceIn(0f, 360f)
                            emit()
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxWidth().height(22.dp)) {
                val rainbow = listOf(
                    Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red
                )
                drawRect(brush = Brush.horizontalGradient(rainbow))
                val hx = (hue / 360f) * size.width
                drawCircle(color = Color.White, radius = 9.dp.toPx(), center = Offset(hx, size.height / 2f), style = Stroke(width = 2.5.dp.toPx()))
            }
        }
    }
}
