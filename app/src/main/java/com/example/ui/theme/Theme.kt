package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val StudioDarkColorScheme = darkColorScheme(
    primary = TzAccentPrimary,
    onPrimary = IconActive,
    primaryContainer = ToolActiveBg,
    onPrimaryContainer = TextTitle,
    secondary = TzAccentBlue,
    onSecondary = BgMain,
    background = BgMain,
    onBackground = TextTitle,
    surface = BgHeader,
    onSurface = TextTitle,
    surfaceVariant = BtnFillEnd,
    onSurfaceVariant = IconDefault,
    outline = DividerColor,
    outlineVariant = TzActivePillStroke,
    error = AxisRed,
    onError = TextTitle
)

val StudioShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun StudioTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StudioDarkColorScheme,
        typography = StudioTypography,
        shapes = StudioShapes,
        content = content
    )
}
