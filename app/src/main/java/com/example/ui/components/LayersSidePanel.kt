package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Workspaces
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import com.example.engine.AssetRegistry
import com.example.engine.MeshData
import kotlin.math.max
import kotlin.math.min
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.FollowCameraMode
import com.example.model.LayerGroup
import com.example.model.ObjectType
import com.example.model.SceneObject
import com.example.model.StudioUiState
import com.example.model.ThreeDShadowConfig
import com.example.model.ThreeDShadowPreset
import com.example.model.Transform3D
import com.example.ui.theme.BgHeader
import com.example.ui.theme.BgMain
import com.example.ui.theme.BtnFillEnd
import com.example.ui.theme.DividerColor
import com.example.ui.theme.IconActive
import com.example.ui.theme.IconDefault
import com.example.ui.theme.ShadowDark
import com.example.ui.theme.StudioDanger
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextTitle
import com.example.ui.theme.TzAccentBlue
import com.example.ui.theme.TzAccentPrimary
import com.example.ui.theme.TzLayerRailBlue
import com.example.ui.theme.TzThumbBackdrop

private data class RenameTarget(
    val id: String,
    val isGroup: Boolean,
    val initialName: String
)

/**
 * Clean floating side Layers panel matching TZ Photo Editor screenshot 1:1:
 * - Floats smoothly from the right edge as a rounded card (#1E1E1E, 18dp radius)
 * - Compact header: "Layers" + blue Folder icon + "Select" + Close
 * - Clean layer row cards with solid #2F6BFF blue outline when selected
 * - Slim 5-action bottom bar: Hide | Lock | Copy | Group | Folder
 * - NO bulky inline Pos/Rot/Scale/Opacity inspector clutter inside Layers
 * - Full per-layer actions (3D Shadow popup, Move Up/Down, Rename, Solo, Snap Y=0, Reset) live neatly inside each layer's ⋮ menu
 */
@Composable
fun LayersSidePanel(
    visible: Boolean,
    state: StudioUiState,
    onClose: () -> Unit,
    onToggleMultiSelectMode: () -> Unit,
    onSelectSingle: (String) -> Unit,
    onToggleSelection: (String) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onInvertSelection: () -> Unit,
    onToggleVisibility: (String) -> Unit,
    onToggleLock: (String) -> Unit,
    onToggleSoloLayer: (String) -> Unit,
    onSetSelectedOpacity: (Float) -> Unit,
    onSetSelectedColor: (Long) -> Unit,
    onSetSelectedCastShadow: (Boolean) -> Unit,
    onSetSelectedFollowMode: (FollowCameraMode) -> Unit,
    onRenameObject: (String, String) -> Unit,
    onMoveLayerUp: (String) -> Unit,
    onMoveLayerDown: (String) -> Unit,
    onCreateGroupFromSelection: () -> Unit,
    onToggleGroupExpanded: (String) -> Unit,
    onToggleGroupVisibility: (String) -> Unit,
    onToggleGroupLock: (String) -> Unit,
    onRenameGroup: (String, String) -> Unit,
    onSelectGroupChildren: (String) -> Unit,
    onAssignToGroup: (String, String?) -> Unit,
    onUngroup: (String) -> Unit,
    onDuplicate: (String) -> Unit,
    onDelete: (String) -> Unit,
    onDeleteSelected: () -> Unit,
    onOpenAddAsset: () -> Unit,
    onToggleSceneCameraObject: (Boolean) -> Unit,
    onUpdateTransform: (Transform3D) -> Unit,
    onCommitTransform: () -> Unit = {},
    onResetTransform: () -> Unit,
    onSnapToGround: () -> Unit,
    onSnapToGrid: () -> Unit = {},
    onUpdateThreeDShadow: ((ThreeDShadowConfig) -> ThreeDShadowConfig) -> Unit = {},
    onResetThreeDShadow: () -> Unit = {}
) {
    var renameTarget by remember { mutableStateOf<RenameTarget?>(null) }
    var shadowDialogObjectId by remember { mutableStateOf<String?>(null) }

    val primarySelected = state.objects.firstOrNull { it.id in state.selectedIds }
    val hasSelection = primarySelected != null

    Box(modifier = Modifier.fillMaxSize()) {
        // Subtle dim scrim behind floating panel
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.25f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClose
                    )
            )
        }

        // Floating rounded TZ Layers Card anchored on the right edge
        AnimatedVisibility(
            visible = visible,
            enter = slideInHorizontally(initialOffsetX = { it + 48 }),
            exit = slideOutHorizontally(targetOffsetX = { it + 48 }),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .statusBarsPadding()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(top = 68.dp, bottom = 92.dp, end = 6.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(284.dp)
                    .shadow(18.dp, RoundedCornerShape(18.dp), ambientColor = ShadowDark, spotColor = ShadowDark)
                    .clip(RoundedCornerShape(18.dp))
                    .background(BgHeader)
                    .border(1.dp, DividerColor, RoundedCornerShape(18.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .testTag("layers_side_panel")
            ) {
                // 1. TZ Header Row: Layers | Blue Folder | Select | X
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Layers",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = TextTitle,
                        modifier = Modifier.weight(1f)
                    )

                    // Blue Folder (Create Group)
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onCreateGroupFromSelection),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Folder,
                            contentDescription = "New Folder Group",
                            tint = TzAccentPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    // Select / Done toggle in TZ accent blue
                    Text(
                        text = if (state.multiSelectMode) "Done" else "Select",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = if (state.multiSelectMode) IconActive else TzAccentBlue,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (state.multiSelectMode) TzAccentPrimary else Color.Transparent)
                            .clickable { onToggleMultiSelectMode() }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("toggle_multi_select")
                    )

                    Spacer(modifier = Modifier.width(4.dp))

                    // Close X
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onClose)
                            .testTag("close_layers_panel"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close Layers",
                            tint = IconActive,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                HorizontalDivider(thickness = 1.dp, color = DividerColor)

                // 2. Clean Scrollable Layer Stack (Groups + Objects + Scene Camera)
                val reversedObjects = remember(state.objects) { state.objects.asReversed() }
                val validGroupIds = remember(state.layerGroups) { state.layerGroups.map { it.id }.toSet() }
                val ungroupedObjects = remember(reversedObjects, validGroupIds) {
                    reversedObjects.filter { it.groupId == null || it.groupId !in validGroupIds }
                }
                val childrenByGroup = remember(reversedObjects, validGroupIds) {
                    reversedObjects.filter { it.groupId != null && it.groupId in validGroupIds }
                        .groupBy { it.groupId!! }
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Groups
                    state.layerGroups.forEach { group ->
                        val children = childrenByGroup[group.id].orEmpty()
                        item(key = "grp_${group.id}") {
                            TzLayerGroupCard(
                                group = group,
                                childCount = children.size,
                                onToggleExpand = { onToggleGroupExpanded(group.id) },
                                onToggleVisible = { onToggleGroupVisibility(group.id) },
                                onToggleLock = { onToggleGroupLock(group.id) },
                                onSelectChildren = { onSelectGroupChildren(group.id) },
                                onRename = { renameTarget = RenameTarget(group.id, isGroup = true, initialName = group.name) },
                                onUngroup = { onUngroup(group.id) }
                            )
                        }
                        if (group.expanded) {
                            items(children, key = { "obj_${it.id}" }) { obj ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // TZ blue group connector rail
                                    Box(
                                        modifier = Modifier
                                            .width(12.dp)
                                            .height(44.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(2.dp)
                                                .fillMaxHeight()
                                                .background(TzLayerRailBlue)
                                        )
                                    }
                                    Box(modifier = Modifier.weight(1f)) {
                                        TzLayerRowCard(
                                            obj = obj,
                                            selected = obj.id in state.selectedIds,
                                            effectivelyVisible = state.isEffectivelyVisible(obj),
                                            effectivelyLocked = state.isEffectivelyLocked(obj),
                                            isSolo = state.soloLayerId == obj.id,
                                            onClick = {
                                                if (state.multiSelectMode) onToggleSelection(obj.id)
                                                else onSelectSingle(obj.id)
                                            },
                                            onToggleVisible = { onToggleVisibility(obj.id) },
                                            onToggleLock = { onToggleLock(obj.id) },
                                            onDelete = { onDelete(obj.id) },
                                            onMoveUp = { onMoveLayerUp(obj.id) },
                                            onMoveDown = { onMoveLayerDown(obj.id) },
                                            onDuplicate = { onDuplicate(obj.id) },
                                            onToggleSolo = { onToggleSoloLayer(obj.id) },
                                            onRename = { renameTarget = RenameTarget(obj.id, isGroup = false, initialName = obj.name) },
                                            onOpen3DShadow = {
                                                onSelectSingle(obj.id)
                                                shadowDialogObjectId = obj.id
                                            },
                                            onSnapGround = {
                                                onSelectSingle(obj.id)
                                                onSnapToGround()
                                            },
                                            onResetTransform = {
                                                onSelectSingle(obj.id)
                                                onResetTransform()
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Ungrouped Layers
                    items(ungroupedObjects, key = { "obj_${it.id}" }) { obj ->
                        TzLayerRowCard(
                            obj = obj,
                            selected = obj.id in state.selectedIds,
                            effectivelyVisible = state.isEffectivelyVisible(obj),
                            effectivelyLocked = state.isEffectivelyLocked(obj),
                            isSolo = state.soloLayerId == obj.id,
                            onClick = {
                                if (state.multiSelectMode) onToggleSelection(obj.id)
                                else onSelectSingle(obj.id)
                            },
                            onToggleVisible = { onToggleVisibility(obj.id) },
                            onToggleLock = { onToggleLock(obj.id) },
                            onDelete = { onDelete(obj.id) },
                            onMoveUp = { onMoveLayerUp(obj.id) },
                            onMoveDown = { onMoveLayerDown(obj.id) },
                            onDuplicate = { onDuplicate(obj.id) },
                            onToggleSolo = { onToggleSoloLayer(obj.id) },
                            onRename = { renameTarget = RenameTarget(obj.id, isGroup = false, initialName = obj.name) },
                            onOpen3DShadow = {
                                onSelectSingle(obj.id)
                                shadowDialogObjectId = obj.id
                            },
                            onSnapGround = {
                                onSelectSingle(obj.id)
                                onSnapToGround()
                            },
                            onResetTransform = {
                                onSelectSingle(obj.id)
                                onResetTransform()
                            }
                        )
                    }

                    // Compact Scene Camera toggle item at bottom
                    item(key = "sys_cam") {
                        TzSystemLayerRow(
                            title = "Scene Camera",
                            icon = Icons.Rounded.Videocam,
                            visible = state.renderSettings.showSceneCameraObject,
                            onToggleVisible = { onToggleSceneCameraObject(!state.renderSettings.showSceneCameraObject) }
                        )
                    }
                }

                HorizontalDivider(thickness = 1.dp, color = DividerColor)

                // 3. Exact TZ Slim Bottom 5-Action Bar: Hide | Lock | Copy | Group | Folder
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val selVisible = primarySelected?.visible ?: true
                    val selLocked = primarySelected?.locked ?: false

                    TzBottomAction(
                        icon = if (selVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        label = if (selVisible) "Hide" else "Show",
                        enabled = hasSelection,
                        accent = false,
                        onClick = { primarySelected?.let { onToggleVisibility(it.id) } }
                    )
                    TzBottomAction(
                        icon = if (selLocked) Icons.Outlined.LockOpen else Icons.Outlined.Lock,
                        label = if (selLocked) "Unlock" else "Lock",
                        enabled = hasSelection,
                        accent = false,
                        onClick = { primarySelected?.let { onToggleLock(it.id) } }
                    )
                    TzBottomAction(
                        icon = Icons.Outlined.ContentCopy,
                        label = "Copy",
                        enabled = hasSelection,
                        accent = false,
                        onClick = { primarySelected?.let { onDuplicate(it.id) } }
                    )
                    TzBottomAction(
                        icon = Icons.Outlined.Workspaces,
                        label = "Group",
                        enabled = state.selectedIds.isNotEmpty(),
                        accent = true,
                        onClick = onCreateGroupFromSelection
                    )
                    TzBottomAction(
                        icon = Icons.Outlined.CreateNewFolder,
                        label = "Add",
                        enabled = true,
                        accent = false,
                        onClick = { onClose(); onOpenAddAsset() }
                    )
                }
            }
        }

        // Rename Dialog
        renameTarget?.let { target ->
            var text by remember(target.id) { mutableStateOf(target.initialName) }
            AlertDialog(
                onDismissRequest = { renameTarget = null },
                containerColor = BgHeader,
                title = {
                    Text(
                        text = if (target.isGroup) "Rename Folder" else "Rename Layer",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextTitle
                    )
                },
                text = {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = TzAccentPrimary,
                            unfocusedBorderColor = DividerColor,
                            focusedTextColor = TextTitle,
                            unfocusedTextColor = TextTitle,
                            cursorColor = TzAccentBlue
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                dismissButton = {
                    TextButton(onClick = { renameTarget = null }) {
                        Text("Cancel", color = IconDefault)
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            if (text.isNotBlank()) {
                                if (target.isGroup) onRenameGroup(target.id, text)
                                else onRenameObject(target.id, text)
                            }
                            renameTarget = null
                        }
                    ) {
                        Text("Save", color = TzAccentBlue, fontWeight = FontWeight.SemiBold)
                    }
                }
            )
        }

        // Clean 3D Shadow Popup Dialog (triggered from layer's ⋮ menu)
        shadowDialogObjectId?.let { targetId ->
            val obj = state.objects.firstOrNull { it.id == targetId }
            if (obj == null) {
                shadowDialogObjectId = null
            } else {
                val cfg = obj.threeDShadow
                val shadowSwatches = listOf(0xFF000000L, 0xFF1E293BL, 0xFF1E3A8AL, 0xFF4C1D95L, 0xFF7F1D1DL)
                AlertDialog(
                    onDismissRequest = { shadowDialogObjectId = null },
                    containerColor = BgHeader,
                    title = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "3D Shadow · ${obj.name}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = TextTitle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "Reset",
                                style = MaterialTheme.typography.labelMedium,
                                color = TzAccentBlue,
                                modifier = Modifier
                                    .clickable { onResetThreeDShadow() }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    },
                    text = {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 380.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StudioToggleRow(
                                title = "Enable 3D Shadow",
                                checked = cfg.enabled,
                                onCheckedChange = { en -> onUpdateThreeDShadow { it.copy(enabled = en) } }
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ThreeDShadowPreset.entries.forEach { preset ->
                                    StudioPresetChip(
                                        label = preset.label,
                                        selected = cfg.preset == preset,
                                        onClick = { onUpdateThreeDShadow { it.copy(preset = preset, enabled = true) } },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StudioPresetChip(
                                    label = "Auto",
                                    selected = cfg.autoColor,
                                    onClick = { onUpdateThreeDShadow { it.copy(autoColor = true) } }
                                )
                                shadowSwatches.forEach { argb ->
                                    val picked = !cfg.autoColor && cfg.manualColorArgb == argb
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(Color(argb.toInt()))
                                            .border(
                                                width = if (picked) 2.dp else 1.dp,
                                                color = if (picked) TzAccentBlue else DividerColor,
                                                shape = CircleShape
                                            )
                                            .clickable {
                                                onUpdateThreeDShadow { it.copy(autoColor = false, manualColorArgb = argb, enabled = true) }
                                            }
                                    )
                                }
                            }

                            StudioSliderRow(
                                label = "Opacity",
                                value = cfg.opacity * 100f,
                                valueRange = 0f..100f,
                                valueLabel = "${(cfg.opacity * 100f).toInt()}%",
                                step = 5f,
                                onValueChange = { v -> onUpdateThreeDShadow { it.copy(opacity = (v / 100f).coerceIn(0f, 1f), enabled = true) } }
                            )
                            StudioSliderRow(
                                label = "Stretch",
                                value = cfg.stretch * 100f,
                                valueRange = 15f..350f,
                                valueLabel = "${(cfg.stretch * 100f).toInt()}%",
                                step = 10f,
                                onValueChange = { v -> onUpdateThreeDShadow { it.copy(stretch = (v / 100f).coerceIn(0.15f, 3.5f), enabled = true) } }
                            )
                            StudioSliderRow(
                                label = "Expand",
                                value = cfg.expand * 100f,
                                valueRange = 0f..200f,
                                valueLabel = "${(cfg.expand * 100f).toInt()}%",
                                step = 10f,
                                onValueChange = { v -> onUpdateThreeDShadow { it.copy(expand = (v / 100f).coerceIn(0f, 2f), enabled = true) } }
                            )
                            StudioSliderRow(
                                label = "Hardness",
                                value = cfg.hardness * 100f,
                                valueRange = 0f..100f,
                                valueLabel = "${(cfg.hardness * 100f).toInt()}%",
                                step = 5f,
                                onValueChange = { v -> onUpdateThreeDShadow { it.copy(hardness = (v / 100f).coerceIn(0f, 1f), enabled = true) } }
                            )
                            StudioSliderRow(
                                label = "Blur",
                                value = cfg.blur,
                                valueRange = 0f..100f,
                                valueLabel = "${cfg.blur.toInt()}",
                                step = 5f,
                                onValueChange = { v -> onUpdateThreeDShadow { it.copy(blur = v.coerceIn(0f, 100f), enabled = true) } }
                            )
                            StudioSliderRow(
                                label = "Angle",
                                value = cfg.angleDeg,
                                valueRange = 0f..360f,
                                valueLabel = "${cfg.angleDeg.toInt()}°",
                                step = 5f,
                                onValueChange = { v -> onUpdateThreeDShadow { it.copy(angleDeg = v.coerceIn(0f, 360f), enabled = true) } }
                            )
                            StudioSliderRow(
                                label = "Distance",
                                value = cfg.distance,
                                valueRange = 0f..700f,
                                valueLabel = "${cfg.distance.toInt()}px",
                                step = 15f,
                                onValueChange = { v -> onUpdateThreeDShadow { it.copy(distance = v.coerceIn(0f, 700f), enabled = true) } }
                            )
                            StudioSliderRow(
                                label = "Offset X",
                                value = cfg.offsetX,
                                valueRange = -500f..500f,
                                valueLabel = "${cfg.offsetX.toInt()}px",
                                step = 15f,
                                onValueChange = { v -> onUpdateThreeDShadow { it.copy(offsetX = v.coerceIn(-500f, 500f), enabled = true) } }
                            )
                            StudioSliderRow(
                                label = "Offset Y",
                                value = cfg.offsetY,
                                valueRange = -500f..500f,
                                valueLabel = "${cfg.offsetY.toInt()}px",
                                step = 15f,
                                onValueChange = { v -> onUpdateThreeDShadow { it.copy(offsetY = v.coerceIn(-500f, 500f), enabled = true) } }
                            )
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { shadowDialogObjectId = null }) {
                            Text("Done", color = TzAccentBlue, fontWeight = FontWeight.SemiBold)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun TzLayerRowCard(
    obj: SceneObject,
    selected: Boolean,
    effectivelyVisible: Boolean,
    effectivelyLocked: Boolean,
    isSolo: Boolean,
    onClick: () -> Unit,
    onToggleVisible: () -> Unit,
    onToggleLock: () -> Unit,
    onDelete: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDuplicate: () -> Unit,
    onToggleSolo: () -> Unit,
    onRename: () -> Unit,
    onOpen3DShadow: () -> Unit,
    onSnapGround: () -> Unit,
    onResetTransform: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Color(0xFF202530) else BtnFillEnd)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) TzAccentPrimary else DividerColor,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.DragIndicator,
            contentDescription = null,
            tint = TextMuted.copy(alpha = 0.7f),
            modifier = Modifier.size(16.dp)
        )

        Spacer(modifier = Modifier.width(4.dp))

        // Live crisp thumbnail preview (actual PNG/JPEG image or 3D mesh/primitive preview)
        LayerThumbnailPreview(obj = obj)

        Spacer(modifier = Modifier.width(8.dp))

        Text(
            text = obj.name,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = if (effectivelyVisible) TextTitle else TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        // Trailing TZ actions: Eye | Lock | ⋮ | Red Trash
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .clickable(onClick = onToggleVisible),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (effectivelyVisible) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                contentDescription = "Toggle Visibility",
                tint = if (effectivelyVisible) IconDefault else TextMuted.copy(alpha = 0.45f),
                modifier = Modifier.size(16.dp)
            )
        }

        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .clickable(onClick = onToggleLock),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (effectivelyLocked) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                contentDescription = "Toggle Lock",
                tint = if (effectivelyLocked) TzAccentBlue else IconDefault,
                modifier = Modifier.size(15.dp)
            )
        }

        Box {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .clickable { menuExpanded = true },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.MoreVert,
                    contentDescription = "More Actions",
                    tint = IconDefault,
                    modifier = Modifier.size(16.dp)
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                containerColor = BgHeader
            ) {
                DropdownMenuItem(
                    text = { Text("3D Shadow", color = TzAccentBlue, fontWeight = FontWeight.Medium) },
                    onClick = { menuExpanded = false; onOpen3DShadow() }
                )
                DropdownMenuItem(
                    text = { Text("Move Up", color = TextTitle) },
                    onClick = { menuExpanded = false; onMoveUp() }
                )
                DropdownMenuItem(
                    text = { Text("Move Down", color = TextTitle) },
                    onClick = { menuExpanded = false; onMoveDown() }
                )
                DropdownMenuItem(
                    text = { Text(if (isSolo) "Exit Solo" else "Solo Layer", color = TextTitle) },
                    onClick = { menuExpanded = false; onToggleSolo() }
                )
                DropdownMenuItem(
                    text = { Text("Rename", color = TextTitle) },
                    onClick = { menuExpanded = false; onRename() }
                )
                DropdownMenuItem(
                    text = { Text("Duplicate", color = TextTitle) },
                    onClick = { menuExpanded = false; onDuplicate() }
                )
                DropdownMenuItem(
                    text = { Text("Snap to Y=0", color = TextTitle) },
                    onClick = { menuExpanded = false; onSnapGround() }
                )
                DropdownMenuItem(
                    text = { Text("Reset Transform", color = TextTitle) },
                    onClick = { menuExpanded = false; onResetTransform() }
                )
            }
        }

        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .clickable(onClick = onDelete),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = "Delete Layer",
                tint = StudioDanger,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun TzLayerGroupCard(
    group: LayerGroup,
    childCount: Int,
    onToggleExpand: () -> Unit,
    onToggleVisible: () -> Unit,
    onToggleLock: () -> Unit,
    onSelectChildren: () -> Unit,
    onRename: () -> Unit,
    onUngroup: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF23252C))
            .border(1.dp, DividerColor, RoundedCornerShape(10.dp))
            .clickable(onClick = onSelectChildren)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (group.expanded) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
            contentDescription = "Expand/Collapse",
            tint = IconDefault,
            modifier = Modifier
                .size(18.dp)
                .clickable(onClick = onToggleExpand)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
            imageVector = if (group.expanded) Icons.Outlined.FolderOpen else Icons.Outlined.Folder,
            contentDescription = null,
            tint = TzAccentPrimary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "${group.name} ($childCount)",
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
            color = TextTitle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = if (group.visible) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
            contentDescription = "Toggle Group Visibility",
            tint = if (group.visible) IconDefault else TextMuted.copy(alpha = 0.45f),
            modifier = Modifier
                .size(16.dp)
                .clickable(onClick = onToggleVisible)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Icon(
            imageVector = if (group.locked) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
            contentDescription = "Toggle Group Lock",
            tint = if (group.locked) TzAccentBlue else IconDefault,
            modifier = Modifier
                .size(15.dp)
                .clickable(onClick = onToggleLock)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Box {
            Icon(
                imageVector = Icons.Outlined.MoreVert,
                contentDescription = "Group Options",
                tint = IconDefault,
                modifier = Modifier
                    .size(16.dp)
                    .clickable { menuOpen = true }
            )
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
                containerColor = BgHeader
            ) {
                DropdownMenuItem(
                    text = { Text("Rename Folder", color = TextTitle) },
                    onClick = { menuOpen = false; onRename() }
                )
                DropdownMenuItem(
                    text = { Text("Ungroup", color = StudioDanger) },
                    onClick = { menuOpen = false; onUngroup() }
                )
            }
        }
    }
}

@Composable
private fun TzSystemLayerRow(
    title: String,
    icon: ImageVector,
    visible: Boolean,
    onToggleVisible: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(BgMain.copy(alpha = 0.65f))
            .border(1.dp, DividerColor.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (visible) IconDefault else TextMuted,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = if (visible) IconDefault else TextMuted,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = if (visible) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
            contentDescription = "Toggle $title",
            tint = if (visible) IconDefault else TextMuted.copy(alpha = 0.45f),
            modifier = Modifier
                .size(16.dp)
                .clickable(onClick = onToggleVisible)
        )
    }
}

@Composable
private fun TzBottomAction(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    accent: Boolean,
    onClick: () -> Unit
) {
    val tint = when {
        !enabled -> TextMuted.copy(alpha = 0.38f)
        accent -> TzAccentBlue
        else -> IconActive
    }
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.5.sp,
                fontWeight = if (accent) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = tint
        )
    }
}

@Composable
private fun LayerThumbnailPreview(obj: SceneObject) {
    val shape = RoundedCornerShape(7.dp)
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(shape)
            .background(TzThumbBackdrop)
            .border(1.dp, DividerColor, shape),
        contentAlignment = Alignment.Center
    ) {
        if (obj.type == ObjectType.IMAGE_2D) {
            val texKey = obj.textureKey
            val thumb = remember(texKey, AssetRegistry.version) {
                if (texKey != null) AssetRegistry.getOrCreateThumbnail(texKey, maxSize = 96)?.asImageBitmap()
                else null
            }
            if (thumb != null) {
                // Subtle Photoshop-style transparency checkerboard for crisp PNG cutouts
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cell = 6.dp.toPx()
                    val cols = (size.width / cell).toInt() + 1
                    val rows = (size.height / cell).toInt() + 1
                    val light = Color(0xFF2D3139)
                    val dark = Color(0xFF1F2228)
                    for (r in 0 until rows) {
                        for (c in 0 until cols) {
                            drawRect(
                                color = if ((r + c) % 2 == 0) light else dark,
                                topLeft = Offset(c * cell, r * cell),
                                size = Size(cell, cell)
                            )
                        }
                    }
                }
                Image(
                    bitmap = thumb,
                    contentDescription = obj.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(1.5.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Image,
                    contentDescription = obj.type.label,
                    tint = TzAccentBlue,
                    modifier = Modifier.size(18.dp)
                )
            }
        } else {
            val baseColor = remember(obj.colorArgb) { Color(obj.colorArgb) }
            val meshKey = obj.meshKey
            val meshData: MeshData? = remember(meshKey, obj.type, AssetRegistry.version) {
                if (obj.type == ObjectType.MODEL_3D && meshKey != null) {
                    AssetRegistry.meshes[meshKey]
                } else null
            }
            val lightColor = remember(baseColor) {
                Color(
                    red = (baseColor.red * 1.25f + 0.16f).coerceIn(0f, 1f),
                    green = (baseColor.green * 1.25f + 0.16f).coerceIn(0f, 1f),
                    blue = (baseColor.blue * 1.25f + 0.16f).coerceIn(0f, 1f),
                    alpha = 1f
                )
            }
            val darkColor = remember(baseColor) {
                Color(
                    red = (baseColor.red * 0.58f).coerceIn(0f, 1f),
                    green = (baseColor.green * 0.58f).coerceIn(0f, 1f),
                    blue = (baseColor.blue * 0.58f).coerceIn(0f, 1f),
                    alpha = 1f
                )
            }
            if (meshData != null && meshData.indices.size >= 3) {
                // Fast cached isometric projection of actual imported 3D model geometry
                val projSegments = remember(meshKey, AssetRegistry.version) {
                    val bMin = meshData.minBounds
                    val bMax = meshData.maxBounds
                    val cx = (bMin.x + bMax.x) * 0.5f
                    val cy = (bMin.y + bMax.y) * 0.5f
                    val cz = (bMin.z + bMax.z) * 0.5f
                    val extent = max(max(bMax.x - bMin.x, bMax.y - bMin.y), max(bMax.z - bMin.z, 0.001f))
                    val inv = 0.78f / extent
                    val pos = meshData.positions
                    val idx = meshData.indices
                    val totalTris = idx.size / 3
                    val step = max(1, totalTris / 140)
                    val out = FloatArray(min(totalTris, 140) * 6)
                    var outIdx = 0
                    val cosYaw = 0.819f
                    val sinYaw = 0.574f
                    val cosPitch = 0.883f
                    val sinPitch = 0.469f
                    fun px(vi: Int): Float {
                        val x = (pos[vi * 3] - cx) * inv
                        val z = (pos[vi * 3 + 2] - cz) * inv
                        return x * cosYaw - z * sinYaw
                    }
                    fun py(vi: Int): Float {
                        val x = (pos[vi * 3] - cx) * inv
                        val y = (pos[vi * 3 + 1] - cy) * inv
                        val z = (pos[vi * 3 + 2] - cz) * inv
                        val rz = x * sinYaw + z * cosYaw
                        return -(y * cosPitch - rz * sinPitch)
                    }
                    var t = 0
                    while (t < totalTris && outIdx + 5 < out.size) {
                        val i0 = idx[t * 3]
                        val i1 = idx[t * 3 + 1]
                        val i2 = idx[t * 3 + 2]
                        if (i0 * 3 + 2 < pos.size && i1 * 3 + 2 < pos.size && i2 * 3 + 2 < pos.size) {
                            out[outIdx++] = px(i0); out[outIdx++] = py(i0)
                            out[outIdx++] = px(i1); out[outIdx++] = py(i1)
                            out[outIdx++] = px(i2); out[outIdx++] = py(i2)
                        }
                        t += step
                    }
                    Pair(out, outIdx)
                }
                Canvas(modifier = Modifier.fillMaxSize().padding(3.dp)) {
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.5f
                    val s = min(size.width, size.height)
                    val (pts, count) = projSegments
                    val strokeColor = lightColor.copy(alpha = 0.85f)
                    val fillColor = baseColor.copy(alpha = 0.35f)
                    var i = 0
                    while (i + 5 < count) {
                        val p0 = Offset(cx + pts[i] * s, cy + pts[i + 1] * s)
                        val p1 = Offset(cx + pts[i + 2] * s, cy + pts[i + 3] * s)
                        val p2 = Offset(cx + pts[i + 4] * s, cy + pts[i + 5] * s)
                        val path = Path().apply {
                            moveTo(p0.x, p0.y)
                            lineTo(p1.x, p1.y)
                            lineTo(p2.x, p2.y)
                            close()
                        }
                        drawPath(path, color = fillColor)
                        drawPath(path, color = strokeColor, style = Stroke(width = 0.6.dp.toPx()))
                        i += 6
                    }
                }
            } else {
                // Crisp shaded 3D primitive preview tinted with the object's actual color
                Canvas(modifier = Modifier.fillMaxSize().padding(5.dp)) {
                    val w = size.width
                    val h = size.height
                    val cx = w * 0.5f
                    val cy = h * 0.5f
                    when (obj.type) {
                        ObjectType.SPHERE -> {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(lightColor, baseColor, darkColor),
                                    center = Offset(w * 0.36f, h * 0.32f),
                                    radius = w * 0.62f
                                ),
                                radius = min(w, h) * 0.44f,
                                center = Offset(cx, cy)
                            )
                        }
                        ObjectType.CYLINDER -> {
                            val body = Path().apply {
                                moveTo(w * 0.2f, h * 0.26f)
                                lineTo(w * 0.8f, h * 0.26f)
                                lineTo(w * 0.8f, h * 0.74f)
                                cubicTo(w * 0.8f, h * 0.9f, w * 0.2f, h * 0.9f, w * 0.2f, h * 0.74f)
                                close()
                            }
                            drawPath(body, Brush.horizontalGradient(listOf(darkColor, baseColor, lightColor)))
                            drawOval(
                                color = lightColor,
                                topLeft = Offset(w * 0.2f, h * 0.14f),
                                size = Size(w * 0.6f, h * 0.24f)
                            )
                        }
                        ObjectType.CONE -> {
                            val cone = Path().apply {
                                moveTo(cx, h * 0.1f)
                                lineTo(w * 0.84f, h * 0.78f)
                                cubicTo(w * 0.84f, h * 0.92f, w * 0.16f, h * 0.92f, w * 0.16f, h * 0.78f)
                                close()
                            }
                            drawPath(cone, Brush.horizontalGradient(listOf(darkColor, baseColor, lightColor)))
                        }
                        ObjectType.TORUS -> {
                            drawCircle(
                                brush = Brush.linearGradient(listOf(lightColor, baseColor, darkColor)),
                                radius = min(w, h) * 0.34f,
                                center = Offset(cx, cy),
                                style = Stroke(width = min(w, h) * 0.20f)
                            )
                        }
                        ObjectType.PLANE -> {
                            val plane = Path().apply {
                                moveTo(w * 0.12f, h * 0.62f)
                                lineTo(w * 0.44f, h * 0.34f)
                                lineTo(w * 0.88f, h * 0.38f)
                                lineTo(w * 0.56f, h * 0.72f)
                                close()
                            }
                            drawPath(plane, Brush.linearGradient(listOf(lightColor, baseColor, darkColor)))
                            drawPath(plane, color = lightColor.copy(alpha = 0.7f), style = Stroke(width = 0.9.dp.toPx()))
                        }
                        else -> {
                            // Isometric shaded cube
                            val top = Path().apply {
                                moveTo(cx, h * 0.12f)
                                lineTo(w * 0.86f, h * 0.32f)
                                lineTo(cx, h * 0.52f)
                                lineTo(w * 0.14f, h * 0.32f)
                                close()
                            }
                            val left = Path().apply {
                                moveTo(w * 0.14f, h * 0.32f)
                                lineTo(cx, h * 0.52f)
                                lineTo(cx, h * 0.9f)
                                lineTo(w * 0.14f, h * 0.7f)
                                close()
                            }
                            val right = Path().apply {
                                moveTo(w * 0.86f, h * 0.32f)
                                lineTo(cx, h * 0.52f)
                                lineTo(cx, h * 0.9f)
                                lineTo(w * 0.86f, h * 0.7f)
                                close()
                            }
                            drawPath(top, color = lightColor)
                            drawPath(left, color = baseColor)
                            drawPath(right, color = darkColor)
                            drawPath(top, color = Color.White.copy(alpha = 0.18f), style = Stroke(width = 0.7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                        }
                    }
                }
            }
        }
    }
}
