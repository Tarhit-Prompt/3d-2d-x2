package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ActiveSheet
import com.example.model.StudioUiState
import com.example.model.TransformTool
import com.example.ui.theme.DividerColor
import com.example.ui.theme.GlowWhite
import com.example.ui.theme.IconActive
import com.example.ui.theme.IconDefault
import com.example.ui.theme.ShadowDark
import com.example.ui.theme.TextMuted
import com.example.ui.theme.ToolActiveBg
import com.example.ui.theme.ToolbarBg
import com.example.ui.theme.ToolbarBorder
import com.example.ui.theme.TzAccentBlue
import com.example.ui.theme.TzAccentPrimary
import com.example.ui.theme.TzActivePillStroke

/**
 * Horizontally scrollable, section-organized bottom toolbar:
 * Transform (Move | Rotate | Scale) | FX & Scene (3D Shadow | Light | World) | Camera & Tools (Camera | Add | Settings)
 * Layers button sits in TZ Photo Editor's exact top-right position.
 */
@Composable
fun BottomToolbar(
    state: StudioUiState,
    onToggleTool: (TransformTool) -> Unit,
    onOpenSheet: (ActiveSheet) -> Unit,
    onDeleteSelected: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val toolbarShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(toolbarShape)
            .background(ToolbarBg, toolbarShape)
            .border(
                width = 1.dp,
                color = ToolbarBorder,
                shape = toolbarShape
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {} // absorb touches on empty toolbar gaps so GL viewport behind doesn't receive them
            )
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Section 1: Transform
            ToolbarItemButton(
                testTag = "tool_move",
                label = "Move",
                isActive = state.activeTool == TransformTool.MOVE || state.activeSheet == ActiveSheet.MOVE,
                onClick = {
                    if (state.activeTool != TransformTool.MOVE) onToggleTool(TransformTool.MOVE)
                    onOpenSheet(ActiveSheet.MOVE)
                }
            ) { tint -> MoveToolIcon(color = tint, size = 21.dp) }

            ToolbarItemButton(
                testTag = "tool_rotate",
                label = "Rotate",
                isActive = state.activeTool == TransformTool.ROTATE || state.activeSheet == ActiveSheet.ROTATE,
                onClick = {
                    if (state.activeTool != TransformTool.ROTATE) onToggleTool(TransformTool.ROTATE)
                    onOpenSheet(ActiveSheet.ROTATE)
                }
            ) { tint -> RotateToolIcon(color = tint, size = 21.dp) }

            ToolbarItemButton(
                testTag = "tool_scale",
                label = "Scale",
                isActive = state.activeTool == TransformTool.SCALE || state.activeSheet == ActiveSheet.SCALE,
                onClick = {
                    if (state.activeTool != TransformTool.SCALE) onToggleTool(TransformTool.SCALE)
                    onOpenSheet(ActiveSheet.SCALE)
                }
            ) { tint -> ScaleToolIcon(color = tint, size = 21.dp) }

            val hasSelection = state.selectedIds.isNotEmpty()
            ToolbarItemButton(
                testTag = "tool_delete_selected",
                label = "Delete",
                isActive = false,
                onClick = { if (hasSelection) onDeleteSelected() }
            ) { tint ->
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = "Delete Selected Object",
                    tint = if (hasSelection) Color(0xFFFF6B6B) else TextMuted.copy(alpha = 0.45f),
                    modifier = Modifier.size(21.dp)
                )
            }

            ToolbarSectionDivider()

            // Section 2: Effects, Light & World
            ToolbarItemButton(
                testTag = "tool_3d_shadow",
                label = "3D Shadow",
                isActive = state.activeSheet == ActiveSheet.SHADOW_3D,
                onClick = { onOpenSheet(ActiveSheet.SHADOW_3D) }
            ) { tint ->
                Icon(
                    imageVector = Icons.Rounded.Contrast,
                    contentDescription = "3D Shadow",
                    tint = tint,
                    modifier = Modifier.size(21.dp)
                )
            }

            ToolbarItemButton(
                testTag = "tool_light",
                label = "Light",
                isActive = state.activeSheet == ActiveSheet.LIGHT,
                onClick = { onOpenSheet(ActiveSheet.LIGHT) }
            ) { tint -> LightToolIcon(color = tint, size = 21.dp) }

            ToolbarItemButton(
                testTag = "tool_environment",
                label = "World",
                isActive = state.activeSheet == ActiveSheet.ENVIRONMENT,
                onClick = { onOpenSheet(ActiveSheet.ENVIRONMENT) }
            ) { tint -> EnvironmentGlobeIcon(color = tint, size = 21.dp) }

            ToolbarSectionDivider()

            // Section 3: Camera Angle, Motion & Settings
            ToolbarItemButton(
                testTag = "tool_camera_angle",
                label = "Angle",
                isActive = state.activeSheet == ActiveSheet.CAMERA_ANGLE || state.activeSheet == ActiveSheet.CAMERA,
                onClick = { onOpenSheet(ActiveSheet.CAMERA_ANGLE) }
            ) { tint -> CameraOrbitIcon(color = tint, size = 21.dp) }

            ToolbarItemButton(
                testTag = "tool_camera_motion",
                label = "Motion",
                isActive = state.activeSheet == ActiveSheet.CAMERA_MOVEMENT,
                onClick = { onOpenSheet(ActiveSheet.CAMERA_MOVEMENT) }
            ) { tint ->
                Icon(
                    imageVector = Icons.Rounded.Videocam,
                    contentDescription = "Camera Motion",
                    tint = tint,
                    modifier = Modifier.size(21.dp)
                )
            }

            ToolbarItemButton(
                testTag = "tool_auto_focus",
                label = "Focus",
                isActive = state.activeSheet == ActiveSheet.AUTO_FOCUS,
                onClick = { onOpenSheet(ActiveSheet.AUTO_FOCUS) }
            ) { tint ->
                Icon(
                    imageVector = Icons.Outlined.CenterFocusStrong,
                    contentDescription = "Auto-Focus",
                    tint = tint,
                    modifier = Modifier.size(21.dp)
                )
            }

            ToolbarItemButton(
                testTag = "tool_settings",
                label = "Settings",
                isActive = state.activeSheet == ActiveSheet.SETTINGS,
                onClick = { onOpenSheet(ActiveSheet.SETTINGS) }
            ) { tint ->
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = "Settings",
                    tint = tint,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
    }
}

@Composable
private fun ToolbarSectionDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(34.dp)
            .background(DividerColor.copy(alpha = 0.8f))
    )
}

@Composable
private fun ToolbarItemButton(
    testTag: String,
    label: String,
    isActive: Boolean,
    onClick: () -> Unit,
    icon: @Composable (Color) -> Unit
) {
    val tint = if (isActive) TzAccentBlue else IconDefault
    Column(
        modifier = Modifier
            .width(62.dp)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 2.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .then(
                    if (isActive) {
                        Modifier
                            .shadow(8.dp, RoundedCornerShape(11.dp), ambientColor = ShadowDark, spotColor = TzAccentPrimary.copy(alpha = 0.35f))
                            .background(ToolActiveBg, RoundedCornerShape(11.dp))
                            .background(
                                Brush.radialGradient(listOf(GlowWhite, Color.Transparent)),
                                RoundedCornerShape(11.dp)
                            )
                            .border(1.dp, TzActivePillStroke, RoundedCornerShape(11.dp))
                    } else {
                        Modifier.background(Color.Transparent, RoundedCornerShape(11.dp))
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            icon(if (isActive) IconActive else tint)
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.5.sp,
                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (isActive) TzAccentBlue else TextMuted,
            maxLines = 1
        )
    }
}
