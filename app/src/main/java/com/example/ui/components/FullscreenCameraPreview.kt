package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.CameraAnglePreset
import com.example.model.CameraAspectRatio
import com.example.model.CameraMovementPreset
import com.example.model.CameraRigState
import com.example.model.CameraSheetTab
import com.example.model.FollowCameraMode
import com.example.model.RecordingFps
import com.example.model.RecordingMode
import com.example.model.StudioUiState
import com.example.ui.theme.BgHeader
import com.example.ui.theme.BtnBorder
import com.example.ui.theme.BtnFillEnd
import com.example.ui.theme.IconActive
import com.example.ui.theme.IconDefault
import com.example.ui.theme.TextTitle
import com.example.ui.theme.ToolActiveBg

/**
 * Distraction-free Fullscreen Camera Preview overlay.
 * Minimalist Top Bar strictly contains 3 buttons only:
 * 1. Exit
 * 2. Camera Movement
 * 3. Camera Angle
 */
@Composable
fun FullscreenCameraPreviewOverlay(
    state: StudioUiState,
    onExit: () -> Unit,
    onToggleTab: (CameraSheetTab) -> Unit,
    onApplyAnglePreset: (CameraAnglePreset) -> Unit,
    onUpdateSceneRig: ((CameraRigState) -> CameraRigState) -> Unit,
    onTogglePlay: () -> Unit,
    onStop: () -> Unit,
    onSetLoop: (Boolean) -> Unit,
    onSetDuration: (Float) -> Unit,
    onSelectMovementPreset: (CameraMovementPreset) -> Unit,
    onSetSubjectTracking: (Boolean) -> Unit,
    onFocusSubject: () -> Unit = {},
    onSetSelectedFollowMode: (FollowCameraMode) -> Unit = {},
    onSetGlobal2DFollowMode: (FollowCameraMode) -> Unit = {},
    onSetGlobalAllFollowMode: (FollowCameraMode) -> Unit = {},
    onSelectRecordingMode: (RecordingMode) -> Unit = {},
    onSelectAspectRatio: (CameraAspectRatio) -> Unit = {},
    onSelectRecordingFps: (RecordingFps) -> Unit = {},
    onStartRecording: () -> Unit = {},
    onStopOrCancelRecording: () -> Unit = {}
) {
    Box(modifier = Modifier.fillMaxSize()) {
        // Minimalist Top Bar — STRICTLY 3 BUTTONS ONLY
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PreviewTopButton(
                testTag = "preview_btn_exit",
                label = "Exit",
                active = false,
                onClick = onExit
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ExitToApp,
                    contentDescription = "Exit Preview",
                    tint = IconDefault,
                    modifier = Modifier.size(16.dp)
                )
            }

            PreviewTopButton(
                testTag = "preview_btn_movement",
                label = "Camera Movement",
                active = state.previewOverlayTab == CameraSheetTab.MOVEMENT,
                onClick = { onToggleTab(CameraSheetTab.MOVEMENT) }
            )

            PreviewTopButton(
                testTag = "preview_btn_angle",
                label = "Camera Angle",
                active = state.previewOverlayTab == CameraSheetTab.ANGLE,
                onClick = { onToggleTab(CameraSheetTab.ANGLE) }
            )
        }

        // Floating bottom aspect ratio strip + recording pill when overlay sheet is closed
        AnimatedVisibility(
            visible = state.previewOverlayTab == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = 18.dp, start = 14.dp, end = 14.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(BgHeader.copy(alpha = 0.88f))
                        .border(1.dp, BtnBorder, RoundedCornerShape(14.dp))
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CameraAspectRatio.entries.forEach { ratio ->
                        StudioPresetChip(
                            label = if (ratio == CameraAspectRatio.FREE) "Free" else ratio.label,
                            selected = state.selectedAspectRatio == ratio,
                            onClick = { onSelectAspectRatio(ratio) },
                            modifier = Modifier.testTag("preview_ratio_${ratio.name.lowercase()}")
                        )
                    }
                }
                FullscreenRecordingPill(
                    recording = state.recording,
                    onSelectMode = onSelectRecordingMode,
                    onSelectFps = onSelectRecordingFps,
                    onStartRecording = onStartRecording,
                    onStopOrCancel = onStopOrCancelRecording
                )
            }
        }

        // Optional translucent control overlay when Camera Movement or Camera Angle is tapped
        AnimatedVisibility(
            visible = state.previewOverlayTab != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(14.dp)
        ) {
            val activeTab = state.previewOverlayTab ?: CameraSheetTab.ANGLE
            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(BgHeader.copy(alpha = 0.94f))
                    .border(1.dp, BtnBorder, RoundedCornerShape(20.dp))
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (activeTab == CameraSheetTab.MOVEMENT) "Camera Movement" else "Camera Angle",
                        style = MaterialTheme.typography.titleMedium,
                        color = IconActive
                    )
                    IconButton(
                        onClick = { onToggleTab(activeTab) },
                        modifier = Modifier
                            .size(40.dp)
                            .minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close Overlay",
                            tint = IconDefault,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    CameraSheetContent(
                        state = state.copy(cameraSheetTab = activeTab),
                        forceSceneCamTarget = true,
                        showTargetSwitcher = false,
                        onSelectTab = onToggleTab,
                        onSelectTarget = {},
                        onApplyAnglePreset = onApplyAnglePreset,
                        onUpdateRig = onUpdateSceneRig,
                        onTogglePlay = onTogglePlay,
                        onStop = onStop,
                        onSetLoop = onSetLoop,
                        onSetDuration = onSetDuration,
                        onSelectMovementPreset = onSelectMovementPreset,
                        onSetSubjectTracking = onSetSubjectTracking,
                        onFocusSubject = onFocusSubject,
                        onSetSelectedFollowMode = onSetSelectedFollowMode,
                        onSetGlobal2DFollowMode = onSetGlobal2DFollowMode,
                        onSetGlobalAllFollowMode = onSetGlobalAllFollowMode
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewTopButton(
    testTag: String,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (active) ToolActiveBg else BtnFillEnd.copy(alpha = 0.85f)
            )
            .border(
                width = 1.dp,
                color = if (active) IconDefault else BtnBorder,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingIcon != null) {
            leadingIcon()
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = if (active) IconActive else TextTitle,
            maxLines = 1
        )
    }
}
