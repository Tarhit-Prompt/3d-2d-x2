package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.RenderSettings
import com.example.ui.theme.BgHeader
import com.example.ui.theme.BtnBorder
import com.example.ui.theme.BtnFillEnd
import com.example.ui.theme.DividerColor
import com.example.ui.theme.IconActive
import com.example.ui.theme.IconDefault
import com.example.ui.theme.TextTitle
import com.example.ui.theme.TzAccentPrimary

@Composable
fun SettingsSheetContent(
    settings: RenderSettings,
    onUpdate: ((RenderSettings) -> RenderSettings) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        StudioToggleRow(
            title = "2D Image Shadows",
            subtitle = "Global toggle for shadows cast by imported 2D images (OFF by default)",
            checked = settings.image2dShadows,
            onCheckedChange = { v -> onUpdate { it.copy(image2dShadows = v) } }
        )
        StudioToggleRow(
            title = "3D Object Shadows",
            subtitle = "Enable real-time directional PCF shadow map",
            checked = settings.object3dShadows,
            onCheckedChange = { v -> onUpdate { it.copy(object3dShadows = v) } }
        )
        StudioToggleRow(
            title = "Show Scene Camera 3D Object",
            subtitle = "Display the filming camera rig inside the 3D scene",
            checked = settings.showSceneCameraObject,
            onCheckedChange = { v -> onUpdate { it.copy(showSceneCameraObject = v) } }
        )
        StudioToggleRow(
            title = "Show Perspective Grid",
            subtitle = "Anti-aliased Y = 0 studio floor grid",
            checked = settings.showGrid,
            onCheckedChange = { v -> onUpdate { it.copy(showGrid = v) } }
        )
        StudioToggleRow(
            title = "Snap to Grid & Angle",
            subtitle = "Pos: ${settings.gridStep}m · Rot: ${settings.rotationSnapDeg.toInt()}° during gizmo drags",
            checked = settings.snapToGrid,
            onCheckedChange = { v -> onUpdate { it.copy(snapToGrid = v) } }
        )
        Text(
            text = "Position Grid Step",
            style = MaterialTheme.typography.labelLarge,
            color = IconActive
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(0.25f, 0.5f, 1.0f, 2.0f).forEach { step ->
                StudioPresetChip(
                    label = "${step}m",
                    selected = kotlin.math.abs(settings.gridStep - step) < 0.01f,
                    onClick = { onUpdate { it.copy(gridStep = step, snapToGrid = true) } },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Text(
            text = "Rotation Angle Snap",
            style = MaterialTheme.typography.labelLarge,
            color = IconActive
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(5f, 15f, 30f, 45f, 90f).forEach { deg ->
                StudioPresetChip(
                    label = "${deg.toInt()}°",
                    selected = kotlin.math.abs(settings.rotationSnapDeg - deg) < 0.5f,
                    onClick = { onUpdate { it.copy(rotationSnapDeg = deg, snapToGrid = true) } },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        StudioToggleRow(
            title = "Unlocked High FPS (120–240Hz)",
            subtitle = "Run OpenGL ES loop uncapped for high-refresh displays",
            checked = settings.unlockedFps,
            onCheckedChange = { v -> onUpdate { it.copy(unlockedFps = v) } }
        )
    }
}

@Composable
fun GestureGuideDialog(
    onDismiss: () -> Unit
) {
    val configuration = LocalConfiguration.current
    val maxListHeight = (configuration.screenHeightDp * 0.56f).dp.coerceIn(220.dp, 420.dp)
    val shape = RoundedCornerShape(22.dp)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 380.dp)
                    .fillMaxWidth()
                    .clip(shape)
                    .background(BgHeader)
                    .border(1.dp, BtnBorder, shape)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Touch & Studio Controls",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = TextTitle
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(30.dp)
                            .minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = IconDefault,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = maxListHeight)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GestureRow("Double-Tap (Hand Tool)", "With Hand Tool ON, double-tap to reset view")
                    GestureRow("1-Finger Drag", "Orbit 3D viewport camera around target")
                    GestureRow("2-Finger Drag", "Pan camera horizontally and vertically")
                    GestureRow("Pinch In / Out", "Smoothly zoom camera distance")
                    GestureRow("Tap Object", "Select object (Multi-Select in Layers)")
                    GestureRow("Drag Gizmo Handle", "Move, Rotate, or Scale selected object")
                    GestureRow("Grid & Angle Snapping", "Use bottom Snap pill to snap & align")
                    GestureRow("Undo / Redo", "Revert or replay gizmo & inspector edits")
                    GestureRow("Swipe Sheet Down", "Drag any bottom tool sheet down to close")
                }

                Spacer(modifier = Modifier.height(12.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(TzAccentPrimary)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Got It",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun GestureRow(action: String, detail: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(BtnFillEnd)
            .border(1.dp, DividerColor, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = action,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = TextTitle,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(1.dp))
        Text(
            text = detail,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 15.sp),
            color = IconDefault
        )
    }
}
