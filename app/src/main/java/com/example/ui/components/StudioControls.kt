package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BgHeader
import com.example.ui.theme.BtnFillEnd
import com.example.ui.theme.DividerColor
import com.example.ui.theme.IconActive
import com.example.ui.theme.IconDefault
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextTitle
import com.example.ui.theme.ToolActiveBg
import com.example.ui.theme.TzAccentBlue
import com.example.ui.theme.TzAccentPrimary
import com.example.ui.theme.TzActivePillStroke
import kotlin.math.roundToInt

private fun computeSmartStep(range: ClosedFloatingPointRange<Float>): Float {
    val span = (range.endInclusive - range.start).coerceAtLeast(1e-4f)
    return when {
        span <= 1.2f -> 0.05f
        span <= 5f -> 0.1f
        span <= 20f -> 0.5f
        span <= 120f -> 1f
        span <= 400f -> 5f
        else -> 10f
    }
}

/**
 * Custom classic SeekBar matching TZ Photo Editor screenshot 1:1:
 * - Thin continuous rounded track (active blue #2F6BFF, inactive #37363B) with NO gap around thumb
 * - Solid round blue circle thumb (16dp idle, 19dp + soft blue halo while dragging)
 * - Supports both tap-to-jump and smooth horizontal drag
 */
@Composable
fun TzSeekBar(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onValueChangeFinished: () -> Unit = {}
) {
    val minVal = valueRange.start
    val maxVal = valueRange.endInclusive
    val span = (maxVal - minVal).coerceAtLeast(1e-6f)
    val clamped = value.coerceIn(minVal, maxVal)
    val fraction = ((clamped - minVal) / span).coerceIn(0f, 1f)

    var widthPx by remember { mutableFloatStateOf(1f) }
    var isDragging by remember { mutableStateOf(false) }

    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnFinished by rememberUpdatedState(onValueChangeFinished)
    val currentEnabled by rememberUpdatedState(enabled)

    fun updateFromX(x: Float) {
        val thumbPad = 24f // keeps thumb cleanly inside track edges on all densities
        val usable = (widthPx - thumbPad * 2f).coerceAtLeast(1f)
        val f = ((x - thumbPad) / usable).coerceIn(0f, 1f)
        currentOnValueChange(minVal + f * span)
    }

    val activeColor = if (enabled) TzAccentPrimary else DividerColor
    val inactiveColor = if (enabled) DividerColor else DividerColor.copy(alpha = 0.55f)
    val thumbColor = if (enabled) TzAccentPrimary else TextMuted.copy(alpha = 0.5f)
    val haloColor = TzAccentPrimary.copy(alpha = 0.24f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(minVal, maxVal) {
                detectTapGestures { offset ->
                    if (!currentEnabled) return@detectTapGestures
                    updateFromX(offset.x)
                    currentOnFinished()
                }
            }
            .pointerInput(minVal, maxVal) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        if (!currentEnabled) return@detectHorizontalDragGestures
                        isDragging = true
                        updateFromX(offset.x)
                    },
                    onDragEnd = {
                        if (isDragging) {
                            isDragging = false
                            currentOnFinished()
                        }
                    },
                    onDragCancel = {
                        if (isDragging) {
                            isDragging = false
                            currentOnFinished()
                        }
                    },
                    onHorizontalDrag = { change, _ ->
                        if (!currentEnabled) return@detectHorizontalDragGestures
                        change.consume()
                        updateFromX(change.position.x)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
        ) {
            val centerY = size.height / 2f
            val padPx = 8.dp.toPx()
            val trackStartX = padPx
            val trackEndX = (size.width - padPx).coerceAtLeast(trackStartX + 1f)
            val thumbX = trackStartX + (trackEndX - trackStartX) * fraction
            val trackStroke = 3.2.dp.toPx()
            val thumbRadius = (if (isDragging) 9.5.dp else 8.dp).toPx()

            // Continuous inactive track (NO gap around thumb)
            drawLine(
                color = inactiveColor,
                start = Offset(trackStartX, centerY),
                end = Offset(trackEndX, centerY),
                strokeWidth = trackStroke,
                cap = StrokeCap.Round
            )

            // Active blue track from left edge to thumb center
            if (thumbX > trackStartX) {
                drawLine(
                    color = activeColor,
                    start = Offset(trackStartX, centerY),
                    end = Offset(thumbX, centerY),
                    strokeWidth = trackStroke,
                    cap = StrokeCap.Round
                )
            }

            // Soft halo while actively dragging
            if (isDragging && enabled) {
                drawCircle(
                    color = haloColor,
                    radius = 15.dp.toPx(),
                    center = Offset(thumbX, centerY)
                )
            }

            // Exact solid round blue circle thumb (matches TZ Photo Editor screenshot)
            drawCircle(
                color = thumbColor,
                radius = thumbRadius,
                center = Offset(thumbX, centerY)
            )
        }
    }
}

/**
 * Exact TZ Photo Editor slider row:
 * - Header line: "Label : <bold accentBlue value>"
 * - Control row: 34dp circular '-' button + custom round-thumb TzSeekBar + 34dp circular '+' button
 */
@Composable
fun StudioSliderRow(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueLabel: String,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    step: Float? = null,
    enabled: Boolean = true
) {
    val clampedValue = value.coerceIn(valueRange.start, valueRange.endInclusive)
    val resolvedStep = step ?: computeSmartStep(valueRange)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Text(
            text = buildAnnotatedString {
                withStyle(
                    SpanStyle(
                        color = if (enabled) TextMuted else TextMuted.copy(alpha = 0.5f),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Normal
                    )
                ) {
                    append("$label : ")
                }
                withStyle(
                    SpanStyle(
                        color = if (enabled) TzAccentBlue else TextMuted.copy(alpha = 0.6f),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                ) {
                    append(valueLabel)
                }
            },
            maxLines = 1
        )

        Spacer(modifier = Modifier.height(3.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TzCircleStepButton(
                isIncrement = false,
                enabled = enabled && clampedValue > valueRange.start + 1e-4f,
                onClick = {
                    val next = ((clampedValue - resolvedStep) / resolvedStep).roundToInt() * resolvedStep
                    onValueChange(next.coerceIn(valueRange.start, valueRange.endInclusive))
                }
            )

            Spacer(modifier = Modifier.width(8.dp))

            TzSeekBar(
                value = clampedValue,
                valueRange = valueRange,
                onValueChange = onValueChange,
                enabled = enabled,
                modifier = Modifier.weight(1f)
            )

            Spacer(modifier = Modifier.width(8.dp))

            TzCircleStepButton(
                isIncrement = true,
                enabled = enabled && clampedValue < valueRange.endInclusive - 1e-4f,
                onClick = {
                    val next = ((clampedValue + resolvedStep) / resolvedStep).roundToInt() * resolvedStep
                    onValueChange(next.coerceIn(valueRange.start, valueRange.endInclusive))
                }
            )
        }
    }
}

@Composable
fun TzCircleStepButton(
    isIncrement: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(if (enabled) BtnFillEnd else BtnFillEnd.copy(alpha = 0.55f))
            .border(
                width = 1.dp,
                color = if (enabled) DividerColor else DividerColor.copy(alpha = 0.5f),
                shape = CircleShape
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (isIncrement) Icons.Rounded.Add else Icons.Rounded.Remove,
            contentDescription = if (isIncrement) "Increase" else "Decrease",
            tint = if (enabled) TextTitle else TextMuted.copy(alpha = 0.45f),
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
fun StudioPresetChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) ToolActiveBg else BtnFillEnd)
            .border(
                width = 1.dp,
                color = if (selected) TzActivePillStroke else DividerColor,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (selected) IconActive else IconDefault,
            maxLines = 1
        )
    }
}

@Composable
fun StudioToggleRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(BtnFillEnd)
            .border(
                width = 1.dp,
                color = if (checked) TzActivePillStroke.copy(alpha = 0.65f) else DividerColor,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = TextTitle
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = IconActive,
                checkedTrackColor = TzAccentPrimary,
                checkedBorderColor = TzAccentPrimary,
                uncheckedThumbColor = IconDefault,
                uncheckedTrackColor = BgHeader,
                uncheckedBorderColor = DividerColor
            )
        )
    }
}

@Composable
fun StudioSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailingText: String? = null
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    fontSize = 10.5.sp
                ),
                color = TzAccentBlue
            )
            if (trailingText != null) {
                Text(
                    text = trailingText,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = DividerColor.copy(alpha = 0.7f))
    }
}
