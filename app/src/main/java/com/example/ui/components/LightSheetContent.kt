package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.LightSettings
import com.example.ui.theme.BgMain
import com.example.ui.theme.BtnFillEnd
import com.example.ui.theme.DividerColor
import com.example.ui.theme.IconActive
import com.example.ui.theme.IconDefault
import com.example.ui.theme.TextTitle

@Composable
fun LightSheetContent(
    light: LightSettings,
    onApplyAutoLighting: () -> Unit,
    onUpdateLight: ((LightSettings) -> LightSettings) -> Unit
) {
    val rgb = light.computeRgb()
    val previewColor = Color(rgb[0], rgb[1], rgb[2])

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onApplyAutoLighting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (light.autoMode) IconActive else BtnFillEnd,
                    contentColor = if (light.autoMode) BgMain else TextTitle
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).height(44.dp).testTag("btn_auto_lighting")
            ) {
                Text("Auto Studio Light", style = MaterialTheme.typography.labelLarge)
            }
            OutlinedButton(
                onClick = { onUpdateLight { it.copy(autoMode = false) } },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).height(44.dp).testTag("btn_manual_lighting")
            ) {
                Text(
                    "Manual Direction",
                    color = if (!light.autoMode) IconActive else IconDefault,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(BtnFillEnd)
                .border(1.dp, DividerColor, RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = if (light.autoMode) "Balanced 3-Point Auto Lighting" else "Manual Blender-Style Directional Light",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextTitle
                )
                Text(
                    text = "Color Temp: ${light.colorTempK.toInt()}K • Intensity ${"%.2f".format(light.intensity)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = IconDefault
                )
            }
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(previewColor)
                    .border(1.dp, DividerColor, CircleShape)
            )
        }

        StudioSliderRow(
            label = "Light Azimuth (Angle)",
            value = light.azimuthDeg,
            valueRange = 0f..360f,
            valueLabel = "${light.azimuthDeg.toInt()}°",
            onValueChange = { v -> onUpdateLight { it.copy(autoMode = false, azimuthDeg = v) } }
        )
        StudioSliderRow(
            label = "Light Elevation (Height)",
            value = light.elevationDeg,
            valueRange = 8f..88f,
            valueLabel = "${light.elevationDeg.toInt()}°",
            onValueChange = { v -> onUpdateLight { it.copy(autoMode = false, elevationDeg = v) } }
        )
        StudioSliderRow(
            label = "Light Intensity",
            value = light.intensity,
            valueRange = 0.1f..3.0f,
            valueLabel = "${"%.2f".format(light.intensity)}x",
            onValueChange = { v -> onUpdateLight { it.copy(autoMode = false, intensity = v) } }
        )
        StudioSliderRow(
            label = "Color Temperature",
            value = light.colorTempK,
            valueRange = 2700f..10000f,
            valueLabel = "${light.colorTempK.toInt()}K",
            onValueChange = { v -> onUpdateLight { it.copy(autoMode = false, colorTempK = v) } }
        )
        StudioSliderRow(
            label = "Light Distance",
            value = light.distance,
            valueRange = 5f..28f,
            valueLabel = "${"%.1f".format(light.distance)}m",
            onValueChange = { v -> onUpdateLight { it.copy(autoMode = false, distance = v) } }
        )
    }
}
