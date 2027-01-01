package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.automirrored.outlined.NoteAdd
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.RenderSettings
import com.example.model.StudioUiState
import com.example.ui.theme.BgHeader
import com.example.ui.theme.BtnBorder
import com.example.ui.theme.BtnFillEnd
import com.example.ui.theme.DividerColor
import com.example.ui.theme.IconActive
import com.example.ui.theme.IconDefault
import com.example.ui.theme.TextTitle

@Composable
fun MenuSidePanel(
    visible: Boolean,
    state: StudioUiState,
    onClose: () -> Unit,
    onNewScene: () -> Unit,
    onImport2DImage: () -> Unit,
    onImport3DModel: () -> Unit,
    onExportScene: () -> Unit,
    onImportScene: () -> Unit,
    onUpdateRenderSettings: ((RenderSettings) -> RenderSettings) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenGestureGuide: () -> Unit,
    onOpenCredits: () -> Unit = {},
    onResetWorkspace: () -> Unit
) {
    var showResetConfirm by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClose
                    )
            )
        }

        AnimatedVisibility(
            visible = visible,
            enter = slideInHorizontally(initialOffsetX = { it }),
            exit = slideOutHorizontally(targetOffsetX = { it }),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(310.dp)
                    .background(BgHeader)
                    .border(1.dp, BtnBorder)
                    .statusBarsPadding()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp)
                    .testTag("menu_side_panel"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StudioCubeLogo(size = 24.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Studio Menu",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextTitle
                        )
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(40.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("close_menu_panel")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close Menu",
                            tint = IconDefault,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                StudioSectionHeader("Project & Assets")

                MenuActionItem(
                    icon = Icons.AutoMirrored.Outlined.NoteAdd,
                    title = "New Blank Scene",
                    subtitle = "Clear current objects and start fresh",
                    onClick = onNewScene
                )
                MenuActionItem(
                    icon = Icons.Outlined.AddPhotoAlternate,
                    title = "Import 2D Image",
                    subtitle = "High-res lossless image aligned to Y = 0",
                    onClick = { onClose(); onImport2DImage() }
                )
                MenuActionItem(
                    icon = Icons.Outlined.ViewInAr,
                    title = "Import 3D Model",
                    subtitle = "Load .glb, .gltf, or .obj mesh",
                    onClick = { onClose(); onImport3DModel() }
                )
                MenuActionItem(
                    icon = Icons.Outlined.Upload,
                    title = "Export Scene (.json)",
                    subtitle = "Save scene layout, lighting & cameras",
                    onClick = { onClose(); onExportScene() }
                )
                MenuActionItem(
                    icon = Icons.Outlined.Download,
                    title = "Import Scene (.json)",
                    subtitle = "Restore a previously saved studio scene",
                    onClick = { onClose(); onImportScene() }
                )

                Spacer(modifier = Modifier.height(2.dp))
                StudioSectionHeader("Viewport & Grid")

                StudioToggleRow(
                    title = "Scene Camera 3D Object",
                    subtitle = "Show/hide virtual camera mesh in viewport",
                    checked = state.renderSettings.showSceneCameraObject,
                    onCheckedChange = { v -> onUpdateRenderSettings { it.copy(showSceneCameraObject = v) } }
                )
                StudioToggleRow(
                    title = "Show Studio Grid",
                    subtitle = "Toggle Y = 0 infinite anti-aliased grid",
                    checked = state.renderSettings.showGrid,
                    onCheckedChange = { v -> onUpdateRenderSettings { it.copy(showGrid = v) } }
                )
                StudioToggleRow(
                    title = "Snap to Grid & Angle",
                    subtitle = "Move (${state.renderSettings.gridStep}m) · Rotate (${state.renderSettings.rotationSnapDeg.toInt()}°)",
                    checked = state.renderSettings.snapToGrid,
                    onCheckedChange = { v -> onUpdateRenderSettings { it.copy(snapToGrid = v) } }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(0.25f, 0.5f, 1.0f, 2.0f).forEach { step ->
                        StudioPresetChip(
                            label = "${step}m",
                            selected = kotlin.math.abs(state.renderSettings.gridStep - step) < 0.01f,
                            onClick = { onUpdateRenderSettings { it.copy(gridStep = step, snapToGrid = true) } },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    listOf(5f, 15f, 30f, 45f, 90f).forEach { deg ->
                        StudioPresetChip(
                            label = "${deg.toInt()}°",
                            selected = kotlin.math.abs(state.renderSettings.rotationSnapDeg - deg) < 0.5f,
                            onClick = { onUpdateRenderSettings { it.copy(rotationSnapDeg = deg, snapToGrid = true) } },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))
                StudioSectionHeader("Render & Performance")

                StudioToggleRow(
                    title = "2D Image Shadows",
                    subtitle = "Global toggle for shadows cast by 2D images (OFF by default)",
                    checked = state.renderSettings.image2dShadows,
                    onCheckedChange = { v -> onUpdateRenderSettings { it.copy(image2dShadows = v) } }
                )
                StudioToggleRow(
                    title = "3D Real-Time Shadows",
                    subtitle = "2048px PCF directional shadow mapping",
                    checked = state.renderSettings.object3dShadows,
                    onCheckedChange = { v -> onUpdateRenderSettings { it.copy(object3dShadows = v) } }
                )
                StudioToggleRow(
                    title = "Unlocked High FPS (120–240Hz)",
                    subtitle = "Disable VSync frame cap for maximum smoothness",
                    checked = state.renderSettings.unlockedFps,
                    onCheckedChange = { v -> onUpdateRenderSettings { it.copy(unlockedFps = v) } }
                )

                Spacer(modifier = Modifier.height(2.dp))
                StudioSectionHeader("Workspace Utilities")

                MenuActionItem(
                    icon = Icons.Outlined.Settings,
                    title = "Render & Studio Settings",
                    subtitle = "Shadows, grid snap, FPS & camera rig toggles",
                    onClick = { onClose(); onOpenSettings() }
                )
                MenuActionItem(
                    icon = Icons.Outlined.TouchApp,
                    title = "Touch & Gesture Guide",
                    subtitle = "Double-tap reset, orbit, pan, zoom & gizmos",
                    onClick = onOpenGestureGuide
                )
                MenuActionItem(
                    icon = Icons.Outlined.Info,
                    title = "Credits & About",
                    subtitle = "3D & 2D Studio crafted by Tzerone - Tarhit",
                    onClick = { onClose(); onOpenCredits() }
                )
                MenuActionItem(
                    icon = Icons.Outlined.RestartAlt,
                    title = "Reset Workspace",
                    subtitle = "Restore default camera, lights & starter cube",
                    onClick = { showResetConfirm = true }
                )
            }
        }
        if (showResetConfirm) {
            TzWarningDialog(
                title = "Reset Workspace?",
                message = "This will remove your current scene objects and restore the default camera, lighting, and starter cube.",
                confirmLabel = "Reset",
                dismissLabel = "Cancel",
                isDestructive = true,
                onDismiss = { showResetConfirm = false },
                onConfirm = {
                    showResetConfirm = false
                    onClose()
                    onResetWorkspace()
                }
            )
        }
    }
}

@Composable
private fun MenuActionItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(BtnFillEnd)
            .border(1.dp, DividerColor, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = IconActive,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = TextTitle
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = IconDefault
            )
        }
    }
}
