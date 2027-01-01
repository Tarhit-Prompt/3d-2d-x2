package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.IconDefault
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextTitle

@Composable
fun StudioCubeLogo(
    modifier: Modifier = Modifier,
    size: Dp = 30.dp
) {
    val textMeasurer = rememberTextMeasurer()
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w * 0.5f
        val top = Offset(cx, h * 0.08f)
        val topL = Offset(w * 0.12f, h * 0.28f)
        val topR = Offset(w * 0.88f, h * 0.28f)
        val mid = Offset(cx, h * 0.48f)
        val botL = Offset(w * 0.12f, h * 0.72f)
        val botR = Offset(w * 0.88f, h * 0.72f)
        val bot = Offset(cx, h * 0.92f)

        val stroke = Stroke(width = w * 0.055f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val outerPath = Path().apply {
            moveTo(top.x, top.y)
            lineTo(topR.x, topR.y)
            lineTo(botR.x, botR.y)
            lineTo(bot.x, bot.y)
            lineTo(botL.x, botL.y)
            lineTo(topL.x, topL.y)
            close()
        }
        drawPath(outerPath, color = TextTitle, style = stroke)
        drawLine(TextTitle, topL, mid, strokeWidth = w * 0.05f, cap = StrokeCap.Round)
        drawLine(TextTitle, topR, mid, strokeWidth = w * 0.05f, cap = StrokeCap.Round)
        drawLine(IconDefault, mid, bot, strokeWidth = w * 0.055f, cap = StrokeCap.Round)

        val labelStyle = TextStyle(
            color = TextTitle,
            fontSize = (w * 0.20f / density).sp,
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.Bold
        )
        val r3d = textMeasurer.measure("3D", labelStyle)
        val r2d = textMeasurer.measure("2D", labelStyle.copy(color = IconDefault))
        drawText(r3d, topLeft = Offset(w * 0.19f, h * 0.49f))
        drawText(r2d, topLeft = Offset(w * 0.54f, h * 0.49f))
    }
}

@Composable
fun MoveToolIcon(color: Color, modifier: Modifier = Modifier, size: Dp = 22.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val sw = w * 0.085f
        val tip = w * 0.16f

        // Cross shafts
        drawLine(color, Offset(cx, h * 0.12f), Offset(cx, h * 0.88f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.12f, cy), Offset(w * 0.88f, cy), sw, StrokeCap.Round)

        // 4 Arrowheads
        val p = Path().apply {
            // Up
            moveTo(cx - tip, h * 0.24f); lineTo(cx, h * 0.10f); lineTo(cx + tip, h * 0.24f)
            // Down
            moveTo(cx - tip, h * 0.76f); lineTo(cx, h * 0.90f); lineTo(cx + tip, h * 0.76f)
            // Left
            moveTo(w * 0.24f, cy - tip); lineTo(w * 0.10f, cy); lineTo(w * 0.24f, cy + tip)
            // Right
            moveTo(w * 0.76f, cy - tip); lineTo(w * 0.90f, cy); lineTo(w * 0.76f, cy + tip)
        }
        drawPath(p, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun RotateToolIcon(color: Color, modifier: Modifier = Modifier, size: Dp = 22.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = w * 0.085f
        val pad = w * 0.16f
        val arcSize = Size(w - pad * 2, h - pad * 2)

        drawArc(
            color = color,
            startAngle = 205f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(pad, pad),
            size = arcSize,
            style = Stroke(sw, cap = StrokeCap.Round)
        )
        drawArc(
            color = color,
            startAngle = 25f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(pad, pad),
            size = arcSize,
            style = Stroke(sw, cap = StrokeCap.Round)
        )
        // Arrowheads
        val arrow = Path().apply {
            moveTo(w * 0.73f, h * 0.21f)
            lineTo(w * 0.84f, h * 0.34f)
            lineTo(w * 0.67f, h * 0.36f)
            moveTo(w * 0.27f, h * 0.79f)
            lineTo(w * 0.16f, h * 0.66f)
            lineTo(w * 0.33f, h * 0.64f)
        }
        drawPath(arrow, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun ScaleToolIcon(color: Color, modifier: Modifier = Modifier, size: Dp = 22.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = w * 0.085f
        val m = w * 0.16f
        val inner = w * 0.38f

        // 4 diagonal shafts
        drawLine(color, Offset(m, m), Offset(inner, inner), sw, StrokeCap.Round)
        drawLine(color, Offset(w - m, m), Offset(w - inner, inner), sw, StrokeCap.Round)
        drawLine(color, Offset(m, h - m), Offset(inner, h - inner), sw, StrokeCap.Round)
        drawLine(color, Offset(w - m, h - m), Offset(w - inner, h - inner), sw, StrokeCap.Round)

        val leg = w * 0.18f
        val p = Path().apply {
            // Top-left corner
            moveTo(m, m + leg); lineTo(m, m); lineTo(m + leg, m)
            // Top-right corner
            moveTo(w - m - leg, m); lineTo(w - m, m); lineTo(w - m, m + leg)
            // Bottom-left corner
            moveTo(m, h - m - leg); lineTo(m, h - m); lineTo(m + leg, h - m)
            // Bottom-right corner
            moveTo(w - m - leg, h - m); lineTo(w - m, h - m); lineTo(w - m, h - m - leg)
        }
        drawPath(p, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun CameraOrbitIcon(color: Color, modifier: Modifier = Modifier, size: Dp = 22.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = w * 0.08f

        // Camera body centered upper
        val body = Path().apply {
            moveTo(w * 0.24f, h * 0.28f)
            lineTo(w * 0.36f, h * 0.28f)
            lineTo(w * 0.42f, h * 0.19f)
            lineTo(w * 0.58f, h * 0.19f)
            lineTo(w * 0.64f, h * 0.28f)
            lineTo(w * 0.76f, h * 0.28f)
            lineTo(w * 0.76f, h * 0.58f)
            lineTo(w * 0.24f, h * 0.58f)
            close()
        }
        drawPath(body, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(color, radius = w * 0.095f, center = Offset(w * 0.5f, h * 0.43f), style = Stroke(sw))

        // Orbit arc underneath
        drawArc(
            color = color,
            startAngle = 20f,
            sweepAngle = 215f,
            useCenter = false,
            topLeft = Offset(w * 0.16f, h * 0.54f),
            size = Size(w * 0.68f, h * 0.28f),
            style = Stroke(sw, cap = StrokeCap.Round)
        )
        // Arrow tip on orbit arc
        val tip = Path().apply {
            moveTo(w * 0.58f, h * 0.74f)
            lineTo(w * 0.67f, h * 0.82f)
            lineTo(w * 0.56f, h * 0.89f)
        }
        drawPath(tip, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun LightToolIcon(color: Color, modifier: Modifier = Modifier, size: Dp = 22.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = w * 0.08f
        val cx = w * 0.5f
        val cy = h * 0.5f
        drawCircle(color, radius = w * 0.18f, center = Offset(cx, cy), style = Stroke(sw))
        val rays = listOf(
            Offset(0f, -1f), Offset(0.71f, -0.71f), Offset(1f, 0f), Offset(0.71f, 0.71f),
            Offset(0f, 1f), Offset(-0.71f, 0.71f), Offset(-1f, 0f), Offset(-0.71f, -0.71f)
        )
        for (r in rays) {
            drawLine(
                color,
                Offset(cx + r.x * w * 0.29f, cy + r.y * h * 0.29f),
                Offset(cx + r.x * w * 0.40f, cy + r.y * h * 0.40f),
                sw,
                StrokeCap.Round
            )
        }
    }
}

@Composable
fun EnvironmentGlobeIcon(color: Color, modifier: Modifier = Modifier, size: Dp = 22.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = w * 0.08f
        val r = w * 0.36f
        val c = Offset(w * 0.5f, h * 0.5f)
        drawCircle(color, radius = r, center = c, style = Stroke(sw))
        drawOval(
            color = color,
            topLeft = Offset(c.x - r * 0.48f, c.y - r),
            size = Size(r * 0.96f, r * 2f),
            style = Stroke(sw * 0.85f)
        )
        drawLine(color, Offset(c.x - r, c.y), Offset(c.x + r, c.y), sw * 0.85f)
        drawLine(color, Offset(c.x - r * 0.82f, c.y - r * 0.48f), Offset(c.x + r * 0.82f, c.y - r * 0.48f), sw * 0.75f)
        drawLine(color, Offset(c.x - r * 0.82f, c.y + r * 0.48f), Offset(c.x + r * 0.82f, c.y + r * 0.48f), sw * 0.75f)
    }
}

@Composable
fun ExpandFullscreenIcon(color: Color, modifier: Modifier = Modifier, size: Dp = 20.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = w * 0.09f
        // Top-right & bottom-left opposing diagonal arrows (matching reference)
        val p = Path().apply {
            moveTo(w * 0.56f, h * 0.22f); lineTo(w * 0.78f, h * 0.22f); lineTo(w * 0.78f, h * 0.44f)
            moveTo(w * 0.78f, h * 0.22f); lineTo(w * 0.54f, h * 0.46f)

            moveTo(w * 0.44f, h * 0.78f); lineTo(w * 0.22f, h * 0.78f); lineTo(w * 0.22f, h * 0.56f)
            moveTo(w * 0.22f, h * 0.78f); lineTo(w * 0.46f, h * 0.54f)
        }
        drawPath(p, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun HamburgerMenuIcon(color: Color, modifier: Modifier = Modifier, size: Dp = 22.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = h * 0.09f
        drawLine(color, Offset(w * 0.15f, h * 0.28f), Offset(w * 0.85f, h * 0.28f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.15f, h * 0.50f), Offset(w * 0.85f, h * 0.50f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.15f, h * 0.72f), Offset(w * 0.85f, h * 0.72f), sw, StrokeCap.Round)
    }
}
