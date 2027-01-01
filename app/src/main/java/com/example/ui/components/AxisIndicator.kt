package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.CameraMath
import com.example.model.CameraRigState
import com.example.ui.theme.AxisBlue
import com.example.ui.theme.AxisGreen
import com.example.ui.theme.AxisRed
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.TextMuted

private data class AxisProj(
    val layout: TextLayoutResult,
    val color: Color,
    val vx: Float,
    val vy: Float,
    val vz: Float
)

@Composable
fun ViewportTopLeftOverlay(
    cameraRig: CameraRigState,
    envLabel: String,
    fps: Int,
    displayRefreshHz: Int,
    objectCount: Int,
    aspectLabel: String,
    onTapAxisGizmo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fpsText = if (fps > 0) "$fps FPS (${displayRefreshHz}Hz)" else "-- FPS (${displayRefreshHz}Hz)"
    Column(modifier = modifier) {
        Text(
            text = envLabel,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            ),
            color = TextMuted
        )
        Text(
            text = "$fpsText · $objectCount OBJ · $aspectLabel",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp
            ),
            color = TextMuted.copy(alpha = 0.85f),
            modifier = Modifier.testTag("viewport_fps_telemetry")
        )
        Spacer(modifier = Modifier.height(2.dp))
        OrientationAxisGizmo(
            cameraRig = cameraRig,
            onClick = onTapAxisGizmo
        )
    }
}

@Composable
fun OrientationAxisGizmo(
    cameraRig: CameraRigState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val xLayout = remember(textMeasurer) {
        textMeasurer.measure(
            text = "X",
            style = TextStyle(
                color = AxisRed,
                fontSize = 11.sp,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Bold
            )
        )
    }
    val yLayout = remember(textMeasurer) {
        textMeasurer.measure(
            text = "Y",
            style = TextStyle(
                color = AxisGreen,
                fontSize = 11.sp,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Bold
            )
        )
    }
    val zLayout = remember(textMeasurer) {
        textMeasurer.measure(
            text = "Z",
            style = TextStyle(
                color = AxisBlue,
                fontSize = 11.sp,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Bold
            )
        )
    }

    val axes = remember(cameraRig, xLayout, yLayout, zLayout) {
        val viewMat = CameraMath.compute(cameraRig, 1f).viewMatrix
        listOf(
            AxisProj(xLayout, AxisRed, viewMat[0], -viewMat[1], viewMat[2]),
            AxisProj(yLayout, AxisGreen, viewMat[4], -viewMat[5], viewMat[6]),
            AxisProj(zLayout, AxisBlue, viewMat[8], -viewMat[9], viewMat[10])
        ).sortedBy { it.vz }
    }

    Canvas(
        modifier = modifier
            .size(72.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .testTag("orientation_axis_gizmo")
    ) {
        val cx = size.width * 0.45f
        val cy = size.height * 0.52f
        val len = size.minDimension * 0.34f
        val labelDist = len + 11.dp.toPx()

        for (axis in axes) {
            val ex = cx + axis.vx * len
            val ey = cy + axis.vy * len
            drawLine(
                color = axis.color,
                start = Offset(cx, cy),
                end = Offset(ex, ey),
                strokeWidth = 2.2.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(
                color = axis.color,
                radius = 3.2.dp.toPx(),
                center = Offset(ex, ey)
            )
            val lx = cx + axis.vx * labelDist - axis.layout.size.width * 0.5f
            val ly = cy + axis.vy * labelDist - axis.layout.size.height * 0.5f
            drawText(axis.layout, topLeft = Offset(lx, ly))
        }
        drawCircle(
            color = Color(0xFFD4D4D8),
            radius = 2.6.dp.toPx(),
            center = Offset(cx, cy)
        )
    }
}
