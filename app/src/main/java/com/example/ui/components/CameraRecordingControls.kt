package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CameraRecordingState
import com.example.model.RecordingFps
import com.example.model.RecordingMode
import com.example.ui.theme.BgHeader
import com.example.ui.theme.BtnBorder
import com.example.ui.theme.BtnFillEnd
import com.example.ui.theme.DividerColor
import com.example.ui.theme.IconActive
import com.example.ui.theme.IconDefault
import com.example.ui.theme.StudioDanger
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextTitle
import com.example.ui.theme.ToolActiveBg
import com.example.ui.theme.TzAccentBlue
import com.example.ui.theme.TzAccentPrimary
import java.util.Locale
import kotlin.math.roundToInt

private fun formatDurationSec(sec: Float): String {
    val total = sec.coerceAtLeast(0f).toInt()
    val m = total / 60
    val s = total % 60
    return String.format(Locale.US, "%02d:%02d", m, s)
}

@Composable
private fun PulsingRecDot(sizeDp: androidx.compose.ui.unit.Dp) {
    val pulseTransition = rememberInfiniteTransition(label = "rec_dot_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.22f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 550),
            repeatMode = RepeatMode.Reverse
        ),
        label = "rec_dot_alpha"
    )
    Box(
        modifier = Modifier
            .size(sizeDp)
            .alpha(pulseAlpha)
            .clip(CircleShape)
            .background(StudioDanger)
    )
}


/**
 * Full symmetrical Camera Recording panel inside CameraPreviewPopup:
 * - Mode switcher: Frame-by-Frame (exact offline render) vs Live (real-time MediaCodec capture)
 * - Frame rate selector: 30 FPS vs 60 FPS
 * - Primary Record / Stop / Cancel action with live progress bar & frame counter
 * - Last saved filename or error status badge
 */
@Composable
fun CameraRecordingPanel(
    recording: CameraRecordingState,
    durationSec: Float,
    speedMultiplier: Float = 1.0f,
    onSetDuration: (Float) -> Unit = {},
    onSetSpeed: (Float) -> Unit = {},
    onSelectMode: (RecordingMode) -> Unit,
    onSelectFps: (RecordingFps) -> Unit,
    onStartRecording: () -> Unit,
    onStopOrCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    var durText by remember { mutableStateOf("%.0f".format(Locale.US, durationSec)) }
    LaunchedEffect(durationSec) {
        val parsed = durText.toFloatOrNull()
        if (parsed == null || kotlin.math.abs(parsed - durationSec) > 0.4f) {
            durText = if (durationSec % 1f < 0.05f) "%.0f".format(Locale.US, durationSec) else "%.1f".format(Locale.US, durationSec)
        }
    }
    val busy = recording.isRecording || recording.isFinalizing

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(BtnFillEnd)
            .border(
                width = 1.dp,
                color = if (busy) StudioDanger.copy(alpha = 0.55f) else DividerColor,
                shape = RoundedCornerShape(14.dp)
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Section header with live state badge
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Videocam,
                    contentDescription = null,
                    tint = if (busy) StudioDanger else TzAccentBlue,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Video Recording",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = TextTitle
                )
            }
            val badgeText = when {
                recording.isFinalizing -> "Saving MP4..."
                recording.isRecording && recording.mode == RecordingMode.FRAME_BY_FRAME ->
                    "${(recording.progress * 100f).roundToInt()}%"
                recording.isRecording -> "REC ${formatDurationSec(recording.elapsedSec)}"
                else -> "${recording.fps.value} FPS · MP4"
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (busy) StudioDanger.copy(alpha = 0.16f) else BgHeader)
                    .border(
                        width = 1.dp,
                        color = if (busy) StudioDanger.copy(alpha = 0.45f) else DividerColor,
                        shape = RoundedCornerShape(6.dp)
                    )
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (busy) {
                        PulsingRecDot(sizeDp = 6.dp)
                        Spacer(modifier = Modifier.width(5.dp))
                    }
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (busy) StudioDanger else IconDefault,
                        maxLines = 1
                    )
                }
            }
        }

        // Mode selector (50 / 50 symmetrical split)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RecordingMode.entries.forEach { mode ->
                val selected = recording.mode == mode
                val bg by animateColorAsState(
                    targetValue = if (selected) ToolActiveBg else BgHeader,
                    label = "rec_mode_bg"
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(bg)
                        .border(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) TzAccentPrimary else DividerColor,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable(enabled = !busy) { onSelectMode(mode) }
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                        .testTag("rec_mode_${mode.name.lowercase()}"),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = if (mode == RecordingMode.FRAME_BY_FRAME) {
                            Icons.Rounded.MovieCreation
                        } else {
                            Icons.Rounded.FiberManualRecord
                        },
                        contentDescription = null,
                        tint = when {
                            busy && !selected -> TextMuted.copy(alpha = 0.4f)
                            selected -> TzAccentBlue
                            else -> IconDefault
                        },
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = mode.label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            fontSize = 11.5.sp
                        ),
                        color = when {
                            busy && !selected -> TextMuted.copy(alpha = 0.45f)
                            selected -> TextTitle
                            else -> IconDefault
                        },
                        maxLines = 1
                    )
                    Text(
                        text = if (mode == RecordingMode.FRAME_BY_FRAME) "Exact render" else "Real-time",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                        color = TextMuted,
                        maxLines = 1
                    )
                }
            }
        }

        // Frame Rate selector (50 / 50 symmetrical split)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RecordingFps.entries.forEach { fps ->
                val selected = recording.fps == fps
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) ToolActiveBg else BgHeader)
                        .border(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) TzAccentPrimary else DividerColor,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable(enabled = !busy) { onSelectFps(fps) }
                        .padding(vertical = 8.dp)
                        .testTag("rec_fps_${fps.value}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = fps.label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = when {
                            busy && !selected -> TextMuted.copy(alpha = 0.45f)
                            selected -> IconActive
                            else -> IconDefault
                        },
                        maxLines = 1
                    )
                }
            }
        }

        // Custom Recording Duration (Slider + Direct Seconds Input up to 600s / 10 min)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(BgHeader)
                .border(1.dp, DividerColor, RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Duration (Seconds / Min)",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = TextTitle
                )
                Text(
                    text = formatDurationSec(durationSec),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = TzAccentBlue
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TzSeekBar(
                    value = durationSec.coerceIn(0.5f, 120f),
                    onValueChange = { if (!busy) onSetDuration(it) },
                    valueRange = 0.5f..120f,
                    modifier = Modifier.weight(1f).testTag("slider_rec_duration")
                )
                OutlinedTextField(
                    value = durText,
                    onValueChange = { raw ->
                        if (!busy) {
                            val filtered = raw.filter { it.isDigit() || it == '.' }.take(6)
                            durText = filtered
                            filtered.toFloatOrNull()?.let { v ->
                                if (v >= 0.5f) onSetDuration(v.coerceIn(0.5f, 600f))
                            }
                        }
                    },
                    singleLine = true,
                    enabled = !busy,
                    suffix = { Text("s", style = MaterialTheme.typography.labelSmall, color = TextMuted) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    textStyle = MaterialTheme.typography.labelMedium.copy(color = IconActive),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TzAccentPrimary,
                        unfocusedBorderColor = DividerColor,
                        focusedTextColor = IconActive,
                        unfocusedTextColor = TextTitle
                    ),
                    modifier = Modifier.width(78.dp).testTag("input_rec_duration_sec")
                )
            }
            // Camera Movement Speed Multiplier Slider
            StudioSliderRow(
                label = "Movement Speed",
                value = speedMultiplier.coerceIn(0.25f, 3.0f),
                valueRange = 0.25f..3.0f,
                valueLabel = "${"%.2f".format(Locale.US, speedMultiplier)}x",
                onValueChange = { if (!busy) onSetSpeed(it) }
            )
        }

        // Active Frame-by-Frame progress bar
        if (busy && recording.mode == RecordingMode.FRAME_BY_FRAME) {
            val totalEst = (durationSec * recording.fps.value).roundToInt().coerceAtLeast(2)
            val total = if (recording.totalFrames > 0) recording.totalFrames else totalEst
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                LinearProgressIndicator(
                    progress = { recording.progress.coerceIn(0f, 1f) },
                    color = TzAccentPrimary,
                    trackColor = BgHeader,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (recording.isFinalizing) {
                            "Finalizing H.264 MP4..."
                        } else {
                            "Frame ${recording.currentFrame} / $total"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTitle
                    )
                    Text(
                        text = formatDurationSec(recording.elapsedSec),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
            }
        } else if (busy && recording.mode == RecordingMode.LIVE) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (recording.isFinalizing) {
                        "Finalizing H.264 MP4..."
                    } else {
                        "Frames captured: ${recording.currentFrame}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTitle
                )
                Text(
                    text = formatDurationSec(recording.elapsedSec),
                    style = MaterialTheme.typography.labelSmall,
                    color = StudioDanger
                )
            }
        }

        // Primary Record / Stop / Cancel Button
        if (!busy) {
            val totalEstFrames = (durationSec * recording.fps.value).roundToInt().coerceAtLeast(2)
            Button(
                onClick = onStartRecording,
                colors = ButtonDefaults.buttonColors(
                    containerColor = StudioDanger,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .testTag("btn_start_camera_record")
            ) {
                Icon(
                    imageVector = Icons.Rounded.FiberManualRecord,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (recording.mode == RecordingMode.FRAME_BY_FRAME) {
                        "Render ${recording.fps.value} FPS ($totalEstFrames frames)"
                    } else {
                        "Start Live Record (${recording.fps.value} FPS)"
                    },
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            OutlinedButton(
                onClick = onStopOrCancel,
                enabled = !recording.isFinalizing,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .testTag("btn_stop_camera_record")
            ) {
                Icon(
                    imageVector = if (recording.mode == RecordingMode.FRAME_BY_FRAME) {
                        Icons.Rounded.Close
                    } else {
                        Icons.Rounded.Stop
                    },
                    contentDescription = null,
                    tint = if (recording.isFinalizing) TextMuted else StudioDanger,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = when {
                        recording.isFinalizing -> "Saving video..."
                        recording.mode == RecordingMode.FRAME_BY_FRAME -> "Cancel Render"
                        else -> "Stop & Save MP4"
                    },
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = if (recording.isFinalizing) TextMuted else TextTitle,
                    maxLines = 1
                )
            }
        }

        // Compact Saved / Error feedback
        recording.errorMessage?.let { err ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(StudioDanger.copy(alpha = 0.14f))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = StudioDanger,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = err,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTitle,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } ?: recording.lastSavedLabel?.let { saved ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF16A34A).copy(alpha = 0.14f))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = Color(0xFF4ADE80),
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Saved: $saved",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTitle,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Compact floating recording pill for Fullscreen Camera Preview mode.
 * Allows instant switching between FBF / Live, 30 / 60 FPS, and Start / Stop directly over the preview.
 */
@Composable
fun FullscreenRecordingPill(
    recording: CameraRecordingState,
    onSelectMode: (RecordingMode) -> Unit,
    onSelectFps: (RecordingFps) -> Unit,
    onStartRecording: () -> Unit,
    onStopOrCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val busy = recording.isRecording || recording.isFinalizing

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(BgHeader.copy(alpha = 0.92f))
            .border(
                width = 1.dp,
                color = if (busy) StudioDanger.copy(alpha = 0.6f) else BtnBorder,
                shape = RoundedCornerShape(24.dp)
            )
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (!busy) {
            // Mode quick-toggle chip: FBF <-> Live
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(ToolActiveBg)
                    .border(1.dp, TzAccentPrimary.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                    .clickable {
                        val next = if (recording.mode == RecordingMode.FRAME_BY_FRAME) {
                            RecordingMode.LIVE
                        } else {
                            RecordingMode.FRAME_BY_FRAME
                        }
                        onSelectMode(next)
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("fs_rec_mode_toggle")
            ) {
                Text(
                    text = if (recording.mode == RecordingMode.FRAME_BY_FRAME) "FBF" else "Live",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = IconActive,
                    maxLines = 1
                )
            }

            // FPS quick-toggle chip: 30 <-> 60
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(BtnFillEnd)
                    .border(1.dp, DividerColor, RoundedCornerShape(16.dp))
                    .clickable {
                        val next = if (recording.fps == RecordingFps.FPS_30) {
                            RecordingFps.FPS_60
                        } else {
                            RecordingFps.FPS_30
                        }
                        onSelectFps(next)
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("fs_rec_fps_toggle")
            ) {
                Text(
                    text = "${recording.fps.value} FPS",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = TextTitle,
                    maxLines = 1
                )
            }

            // Start Record pill button
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(StudioDanger)
                    .clickable(onClick = onStartRecording)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .testTag("fs_rec_start_btn"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.FiberManualRecord,
                    contentDescription = "Record",
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "REC",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1
                )
            }
        } else {
            // Active status + progress
            Row(
                modifier = Modifier.padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PulsingRecDot(sizeDp = 8.dp)
                Spacer(modifier = Modifier.width(6.dp))
                val label = when {
                    recording.isFinalizing -> "Saving..."
                    recording.mode == RecordingMode.FRAME_BY_FRAME ->
                        "FBF ${(recording.progress * 100f).roundToInt()}% (${recording.currentFrame}/${recording.totalFrames})"
                    else -> "REC ${formatDurationSec(recording.elapsedSec)}"
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = TextTitle,
                    maxLines = 1
                )
            }

            if (!recording.isFinalizing) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(BtnFillEnd)
                        .border(1.dp, StudioDanger.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                        .clickable(onClick = onStopOrCancel)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("fs_rec_stop_btn"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (recording.mode == RecordingMode.FRAME_BY_FRAME) {
                            Icons.Rounded.Close
                        } else {
                            Icons.Rounded.Stop
                        },
                        contentDescription = "Stop Recording",
                        tint = StudioDanger,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (recording.mode == RecordingMode.FRAME_BY_FRAME) "Cancel" else "Stop",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = TextTitle,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
