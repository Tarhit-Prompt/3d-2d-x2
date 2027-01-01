package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.Landscape
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.Grass
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.EnvironmentMode
import com.example.model.NaturalSkyboxMode
import com.example.ui.theme.BgMain
import com.example.ui.theme.BtnBorder
import com.example.ui.theme.BtnFillEnd
import com.example.ui.theme.BtnFillStart
import com.example.ui.theme.DividerColor
import com.example.ui.theme.IconActive
import com.example.ui.theme.IconDefault
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextTitle
import com.example.ui.theme.ToolActiveBg

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EnvironmentSheetContent(
    currentMode: EnvironmentMode,
    skyboxMode: NaturalSkyboxMode,
    fogDensity: Float,
    grassQuantity: Float = 0.55f,
    customEnvName: String?,
    onSelectMode: (EnvironmentMode) -> Unit,
    onSelectSkybox: (NaturalSkyboxMode) -> Unit,
    onSetFogDensity: (Float) -> Unit,
    onAdjustFogDensity: (Float) -> Unit,
    onSetGrassQuantity: (Float) -> Unit = {},
    onImportEnvironmentModel: () -> Unit,
    onSpawnNatureProp: (String) -> Unit = {}
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        EnvironmentOptionCard(
            testTag = "env_default",
            icon = Icons.Outlined.GridOn,
            title = "Default Studio",
            description = "Dark matte backdrop (#131316) with precision #2B2F42 grid",
            selected = currentMode == EnvironmentMode.DEFAULT,
            onClick = { onSelectMode(EnvironmentMode.DEFAULT) }
        )

        EnvironmentOptionCard(
            testTag = "env_natural",
            icon = Icons.Outlined.Landscape,
            title = "Natural Outdoor",
            description = "Realistic organic grass meadow with atmospheric skybox & fog",
            selected = currentMode == EnvironmentMode.NATURAL,
            onClick = { onSelectMode(EnvironmentMode.NATURAL) }
        )

        EnvironmentOptionCard(
            testTag = "env_grass_grid",
            icon = Icons.Rounded.Grass,
            title = "Grass Grid Meadow",
            description = "Vibrant checkerboard grass lawn with AI meadow texture & skybox",
            selected = currentMode == EnvironmentMode.GRASS_GRID,
            onClick = { onSelectMode(EnvironmentMode.GRASS_GRID) }
        )

        // Skybox Selection Menu
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(BtnFillEnd)
                .border(1.dp, DividerColor, RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Skybox Atmosphere",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = TextTitle
                )
                Text(
                    text = if (currentMode == EnvironmentMode.NATURAL || currentMode == EnvironmentMode.GRASS_GRID) skyboxMode.label else "${skyboxMode.label} (Auto Natural)",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (currentMode == EnvironmentMode.NATURAL || currentMode == EnvironmentMode.GRASS_GRID) IconActive else TextMuted
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NaturalSkyboxMode.entries.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { mode ->
                            SkyboxPresetCard(
                                mode = mode,
                                selected = (currentMode == EnvironmentMode.NATURAL || currentMode == EnvironmentMode.GRASS_GRID) && skyboxMode == mode,
                                onClick = { onSelectSkybox(mode) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Fog Decrease / Increase & Slider Controls
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(BtnFillEnd)
                .border(1.dp, DividerColor, RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Cloud,
                        contentDescription = null,
                        tint = IconDefault,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Atmospheric Fog",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = TextTitle
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(BgMain)
                        .border(1.dp, DividerColor, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "${(fogDensity * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = IconActive
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = { onAdjustFogDensity(-0.10f) },
                    modifier = Modifier
                        .size(40.dp)
                        .minimumInteractiveComponentSize()
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(BtnFillStart)
                        .border(1.dp, BtnBorder, androidx.compose.foundation.shape.CircleShape)
                        .testTag("btn_fog_decrease")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = "Decrease Fog",
                        tint = IconActive,
                        modifier = Modifier.size(20.dp)
                    )
                }

                TzSeekBar(
                    value = fogDensity.coerceIn(0f, 1f),
                    onValueChange = onSetFogDensity,
                    valueRange = 0f..1f,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("slider_fog_density")
                )

                IconButton(
                    onClick = { onAdjustFogDensity(0.10f) },
                    modifier = Modifier
                        .size(40.dp)
                        .minimumInteractiveComponentSize()
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(BtnFillStart)
                        .border(1.dp, BtnBorder, androidx.compose.foundation.shape.CircleShape)
                        .testTag("btn_fog_increase")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Increase Fog",
                        tint = IconActive,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    "Clear" to 0.0f,
                    "Soft" to 0.28f,
                    "Misty" to 0.58f,
                    "Dense" to 0.90f
                ).forEach { (label, presetVal) ->
                    val isNear = kotlin.math.abs(fogDensity - presetVal) < 0.04f
                    StudioPresetChip(
                        label = label,
                        selected = isNear,
                        onClick = { onSetFogDensity(presetVal) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Auto-Scattered 3D Grass Quantity Slider (zero extra shadows for 120 FPS)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(BtnFillEnd)
                .border(1.dp, DividerColor, RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Grass,
                        contentDescription = null,
                        tint = if (grassQuantity > 0.01f) IconActive else IconDefault,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "3D Grass Field Density",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = TextTitle
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(BgMain)
                        .border(1.dp, DividerColor, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "${(grassQuantity * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = IconActive
                    )
                }
            }
            Text(
                text = "Auto-scatters lawn & broadleaf grass clumps across the viewable ground (no grass shadows)",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                color = TextMuted
            )
            TzSeekBar(
                value = grassQuantity.coerceIn(0f, 1f),
                onValueChange = onSetGrassQuantity,
                valueRange = 0f..1f,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("slider_grass_quantity")
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("Off" to 0.0f, "Light" to 0.30f, "Medium" to 0.55f, "Lush" to 1.0f).forEach { (label, valPreset) ->
                    val isNear = kotlin.math.abs(grassQuantity - valPreset) < 0.05f
                    StudioPresetChip(
                        label = label,
                        selected = isNear,
                        onClick = { onSetGrassQuantity(valPreset) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        EnvironmentOptionCard(
            testTag = "env_import_model",
            icon = Icons.Outlined.UploadFile,
            title = "Import 3D World (.glb / .gltf / .obj)",
            description = customEnvName?.let { "Active world: $it (tap to replace)" }
                ?: "Import an external 3D landscape, room, or terrain as your active world",
            selected = currentMode == EnvironmentMode.CUSTOM_MODEL,
            onClick = onImportEnvironmentModel
        )
    }
}

@Composable
private fun SkyboxPresetCard(
    mode: NaturalSkyboxMode,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) ToolActiveBg else BgMain.copy(alpha = 0.6f))
            .border(
                width = 1.dp,
                color = if (selected) IconActive else DividerColor,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(8.dp)
            .testTag("skybox_${mode.name.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Canvas(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(8.dp))
                .border(1.dp, BtnBorder, RoundedCornerShape(8.dp))
        ) {
            val w = size.width
            val h = size.height
            val skyBrush = when (mode) {
                NaturalSkyboxMode.DAYLIGHT -> Brush.verticalGradient(
                    listOf(Color(0xFF2461BD), Color(0xFF5C9EE0), Color(0xFFB3D6F2))
                )
                NaturalSkyboxMode.SUNSET -> Brush.verticalGradient(
                    listOf(Color(0xFF1C1F47), Color(0xFF8C406B), Color(0xFFF58A47))
                )
                NaturalSkyboxMode.OVERCAST -> Brush.verticalGradient(
                    listOf(Color(0xFF525E70), Color(0xFF808F9E), Color(0xFFADB9C4))
                )
                NaturalSkyboxMode.MIDNIGHT -> Brush.verticalGradient(
                    listOf(Color(0xFF040714), Color(0xFF0D1730), Color(0xFF1C2B4A))
                )
            }
            drawRect(brush = skyBrush)

            // Subtle meadow strip at bottom
            val grassCol = when (mode) {
                NaturalSkyboxMode.MIDNIGHT -> Color(0xFF122416)
                NaturalSkyboxMode.SUNSET -> Color(0xFF2B3B18)
                NaturalSkyboxMode.OVERCAST -> Color(0xFF2B4520)
                NaturalSkyboxMode.DAYLIGHT -> Color(0xFF336321)
            }
            drawRect(
                color = grassCol,
                topLeft = Offset(0f, h * 0.72f),
                size = androidx.compose.ui.geometry.Size(w, h * 0.28f)
            )

            // Celestial body / cloud detail
            when (mode) {
                NaturalSkyboxMode.DAYLIGHT -> {
                    drawCircle(Color(0xFFFFF8DC), radius = w * 0.14f, center = Offset(w * 0.72f, h * 0.28f))
                }
                NaturalSkyboxMode.SUNSET -> {
                    drawCircle(Color(0xFFFFE0A3), radius = w * 0.17f, center = Offset(w * 0.50f, h * 0.54f))
                }
                NaturalSkyboxMode.OVERCAST -> {
                    drawCircle(Color(0xFFD8DFE6).copy(alpha = 0.7f), radius = w * 0.22f, center = Offset(w * 0.36f, h * 0.34f))
                    drawCircle(Color(0xFFC8D2DC).copy(alpha = 0.7f), radius = w * 0.20f, center = Offset(w * 0.64f, h * 0.38f))
                }
                NaturalSkyboxMode.MIDNIGHT -> {
                    drawCircle(Color(0xFFE6EEFF), radius = w * 0.13f, center = Offset(w * 0.70f, h * 0.26f))
                    drawCircle(Color.White.copy(alpha = 0.85f), radius = 1.6f, center = Offset(w * 0.26f, h * 0.20f))
                    drawCircle(Color.White.copy(alpha = 0.75f), radius = 1.4f, center = Offset(w * 0.44f, h * 0.36f))
                    drawCircle(Color.White.copy(alpha = 0.80f), radius = 1.4f, center = Offset(w * 0.24f, h * 0.48f))
                }
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = mode.label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                ),
                color = if (selected) IconActive else TextTitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = mode.subtitle,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = TextMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun EnvironmentOptionCard(
    testTag: String,
    icon: ImageVector,
    title: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) ToolActiveBg else BtnFillEnd)
            .border(
                width = 1.dp,
                color = if (selected) IconDefault else DividerColor,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = if (selected) IconActive else IconDefault,
            modifier = Modifier.size(26.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (selected) IconActive else TextTitle
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = IconDefault
            )
        }
    }
}

@Composable
private fun NaturePropButton(
    testTag: String,
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(BtnFillEnd)
            .border(1.dp, DividerColor, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 6.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = IconActive,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = TextTitle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
