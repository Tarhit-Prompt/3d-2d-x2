package com.example.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.GizmoHandle
import com.example.engine.Ray
import com.example.engine.StudioGLSurfaceView
import com.example.engine.ViewportInteractionListener
import com.example.model.ActiveSheet
import com.example.model.CameraAnglePreset
import com.example.model.CameraControlTarget
import com.example.model.CameraRigState
import com.example.model.EnvironmentMode
import com.example.model.TransformTool
import com.example.model.Vec3
import com.example.ui.components.AddAssetSheetContent
import com.example.ui.components.AutoFocusSheetContent
import com.example.ui.components.BottomToolbar
import com.example.ui.components.CameraPreviewPopupContent
import com.example.ui.components.CameraAngleSheetContent
import com.example.ui.components.CameraMovementSheetContent
import com.example.ui.components.CameraSheetContent
import com.example.ui.components.CenteredStudioPopup
import com.example.ui.components.CreditsDialog
import com.example.ui.components.EnvironmentSheetContent
import com.example.ui.components.ExpandFullscreenIcon
import com.example.ui.components.FullscreenCameraPreviewOverlay
import com.example.ui.components.GestureGuideDialog
import com.example.ui.components.LayersSidePanel
import com.example.ui.components.LightSheetContent
import com.example.ui.components.MenuSidePanel
import com.example.ui.components.SettingsSheetContent
import com.example.ui.components.SwipeableBottomSheet
import com.example.ui.components.ThreeDShadowSheetContent
import com.example.ui.components.TransformSheetContent
import com.example.ui.components.TopHeaderBar
import com.example.ui.components.ViewportTopLeftOverlay
import com.example.ui.theme.BgHeader
import com.example.ui.theme.BgMain
import com.example.ui.theme.BtnBorder
import com.example.ui.theme.BtnFillEnd
import com.example.ui.theme.BtnFillStart
import com.example.ui.theme.DividerColor
import com.example.ui.theme.FabFill
import com.example.ui.theme.IconActive
import com.example.ui.theme.IconDefault
import com.example.ui.theme.ShadowDark
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextTitle
import com.example.ui.theme.ToolActiveBg
import com.example.ui.theme.TzAccentBlue
import com.example.ui.theme.TzAccentPrimary
import com.example.viewmodel.StudioViewModel

@Composable
fun StudioScreen(viewModel: StudioViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val latestState by rememberUpdatedState(state)
    val context = LocalContext.current

    // Zero-permission Android Photo Picker for high-res 2D images
    val pickImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.import2DImage(context, uri)
        }
    }

    // SAF Document Picker for 3D Models (.glb / .gltf / .obj)
    val import3DObjectLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.import3DModelAsObject(context, uri)
        }
    }

    // SAF Document Picker for 3D Environment World
    val import3DEnvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.import3DModelAsEnvironment(context, uri)
        }
    }

    // SAF Document Create / Open for Scene JSON
    val exportSceneLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.exportSceneToUri(context, uri)
        }
    }

    val importSceneLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.importSceneFromUri(context, uri)
        }
    }

    // Back button behavior for overlays and fullscreen modes
    BackHandler(
        enabled = state.creditsDialogOpen ||
            state.gestureGuideOpen ||
            state.cameraPreviewFullscreen ||
            state.menuPanelOpen ||
            state.layersPanelOpen ||
            state.activeSheet != ActiveSheet.NONE ||
            state.workspaceFullscreen
    ) {
        when {
            state.creditsDialogOpen -> viewModel.setCreditsDialogOpen(false)
            state.gestureGuideOpen -> viewModel.setGestureGuideOpen(false)
            state.cameraPreviewFullscreen -> viewModel.exitFullscreenPreview()
            state.menuPanelOpen -> viewModel.closeMenuPanel()
            state.layersPanelOpen -> viewModel.closeLayersPanel()
            state.activeSheet != ActiveSheet.NONE -> viewModel.closeBottomSheet()
            state.workspaceFullscreen -> viewModel.toggleWorkspaceFullscreen()
        }
    }

    val interactionListener = remember(viewModel) {
        object : ViewportInteractionListener {
            override fun onOrbitDelta(dAzimuth: Float, dElevation: Float) {
                viewModel.orbitActiveCamera(dAzimuth, dElevation)
            }

            override fun onPanDelta(dRight: Float, dUp: Float) {
                viewModel.panActiveCamera(dRight, dUp)
            }

            override fun onZoomFactor(scaleFactor: Float) {
                viewModel.zoomActiveCamera(scaleFactor)
            }

            override fun onTapViewport(touchX: Float, touchY: Float, viewW: Float, viewH: Float, ray: Ray?) {
                viewModel.handleViewportTap(ray)
            }

            override fun onDoubleTapResetView() {
                if (latestState.handToolEnabled) {
                    viewModel.resetViewToNormal()
                }
            }

            override fun onGizmoDragStart(handle: GizmoHandle) {
                viewModel.beginGizmoTransform(handle)
            }

            override fun onGizmoDrag(
                handle: GizmoHandle,
                dX: Float,
                dY: Float,
                viewW: Float,
                viewH: Float,
                vpMatrix: FloatArray,
                camEye: Vec3
            ) {
                viewModel.handleGizmoDrag(handle, dX, dY, viewW, viewH, vpMatrix, camEye)
            }

            override fun onGizmoDragEnd() {
                viewModel.endGizmoTransform()
            }

            override fun onFpsSample(fps: Int, displayRefreshHz: Int) {
                viewModel.updateFps(fps)
                viewModel.updateDisplayRefreshHz(displayRefreshHz)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgMain)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Header (hidden during fullscreen workspace or fullscreen camera preview)
            if (!state.workspaceFullscreen && !state.cameraPreviewFullscreen) {
                TopHeaderBar(
                    state = state,
                    onToggleMenu = { viewModel.toggleMenuPanel() },
                    onOpenCredits = { viewModel.setCreditsDialogOpen(true) },
                    onOpenGestureGuide = { viewModel.setGestureGuideOpen(true) },
                    onResetView = { viewModel.resetViewToNormal() }
                )
            }

            // Main 3D & 2D OpenGL ES 3.0 Viewport
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                var viewportView by remember { mutableStateOf<StudioGLSurfaceView?>(null) }
                val lifecycleOwner = LocalLifecycleOwner.current

                DisposableEffect(lifecycleOwner, viewportView) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_RESUME -> viewportView?.onResume()
                            Lifecycle.Event.ON_PAUSE -> viewportView?.onPause()
                            else -> Unit
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }

                AndroidView(
                    factory = { ctx ->
                        StudioGLSurfaceView(
                            context = ctx,
                            stateProvider = { latestState },
                            listener = interactionListener
                        ).also { viewportView = it }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Overlay column so BottomToolbar sits over the live 3D viewport with crisp transparent rounded top corners
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {

                // Editor HUD overlays (hidden in Fullscreen Camera Preview mode)
                if (!state.cameraPreviewFullscreen) {
                    val envLabel = when (state.environmentMode) {
                        EnvironmentMode.DEFAULT ->
                            if (state.renderSettings.showGrid) "Perspective / Grid" else "Perspective"
                        EnvironmentMode.NATURAL -> "Perspective / ${state.naturalSkyboxMode.label}"
                        EnvironmentMode.GRASS_GRID -> "Perspective / Grass Grid"
                        EnvironmentMode.CUSTOM_MODEL -> "Perspective / ${state.customEnvironmentName ?: "World"}"
                    }

                    val activeHudCam = if (state.cameraControlTarget == CameraControlTarget.SCENE_CAMERA) {
                        state.sceneCamera
                    } else {
                        state.editorCamera
                    }

                    // Top-Left: TZ Photo Editor Zoom Pill (⊖  100%  ⊕) + Fit button right beside it
                    val defaultZoomDist = if (state.cameraControlTarget == CameraControlTarget.SCENE_CAMERA) 6.0f else 7.2f
                    val safeCurDist = activeHudCam.distance.coerceIn(0.25f, 180f)
                    val zoomPercent = ((defaultZoomDist / safeCurDist) * 100f).toInt().coerceIn(4, 2880)

                    Column(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .then(if (state.workspaceFullscreen) Modifier.statusBarsPadding() else Modifier)
                            .padding(start = 12.dp, top = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier
                                    .width(128.dp)
                                    .height(40.dp)
                                    .shadow(10.dp, RoundedCornerShape(12.dp), ambientColor = ShadowDark, spotColor = ShadowDark)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(FabFill)
                                    .border(1.dp, DividerColor, RoundedCornerShape(12.dp))
                                    .testTag("tz_zoom_pill"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clickable { viewModel.zoomActiveCamera(1.25f) }
                                        .testTag("btn_zoom_out"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ZoomOut,
                                        contentDescription = "Zoom Out",
                                        tint = IconActive,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .width(56.dp)
                                        .height(40.dp)
                                        .clickable { viewModel.resetViewToNormal() }
                                        .testTag("btn_zoom_reset"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "$zoomPercent%",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = TextTitle,
                                        maxLines = 1,
                                        softWrap = false,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clickable { viewModel.zoomActiveCamera(0.8f) }
                                        .testTag("btn_zoom_in"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ZoomIn,
                                        contentDescription = "Zoom In",
                                        tint = IconActive,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                        }

                        // Compact telemetry HUD tucked cleanly below the Zoom Pill
                        ViewportTelemetryHud(
                            viewModel = viewModel,
                            cameraRig = activeHudCam,
                            envLabel = envLabel,
                            objectCount = state.objects.size,
                            aspectLabel = state.selectedAspectRatio.label,
                            onTapAxisGizmo = { viewModel.applyCameraAnglePreset(CameraAnglePreset.ISOMETRIC) }
                        )
                    }

                    // Top-Right: Fullscreen Toggle + TZ Photo Editor Blue Layers Button (#2F6BFF)
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .then(if (state.workspaceFullscreen) Modifier.statusBarsPadding() else Modifier)
                            .padding(end = 12.dp, top = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .shadow(12.dp, RoundedCornerShape(12.dp), ambientColor = ShadowDark, spotColor = ShadowDark)
                                .clip(RoundedCornerShape(12.dp))
                                .background(FabFill)
                                .border(1.dp, DividerColor, RoundedCornerShape(12.dp))
                                .clickable { viewModel.toggleWorkspaceFullscreen() }
                                .testTag("btn_workspace_fullscreen"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (state.workspaceFullscreen) {
                                Icon(
                                    imageVector = Icons.Rounded.FullscreenExit,
                                    contentDescription = "Exit Fullscreen Workspace",
                                    tint = IconActive,
                                    modifier = Modifier.size(22.dp)
                                )
                            } else {
                                ExpandFullscreenIcon(color = IconDefault, size = 20.dp)
                            }
                        }

                        // Exact TZ Photo Editor Blue Layers Button (top-right corner)
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .shadow(12.dp, RoundedCornerShape(12.dp), ambientColor = ShadowDark, spotColor = TzAccentPrimary.copy(alpha = 0.45f))
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (state.layersPanelOpen) TzAccentBlue else TzAccentPrimary)
                                .clickable { viewModel.toggleLayersPanel() }
                                .testTag("tool_layers"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Layers,
                                contentDescription = "Toggle Layers Panel",
                                tint = IconActive,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    // Bottom-Left: Hand Tool directly ABOVE Undo/Redo Pill (exact TZ Photo Editor layout)
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .then(
                                if (state.workspaceFullscreen) Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                                else Modifier
                            )
                            .padding(start = 12.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.Start
                    ) {
                        // Hand Tool icon-only square button (drag to pan, double-tap resets view when ON)
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .shadow(10.dp, RoundedCornerShape(12.dp), ambientColor = ShadowDark, spotColor = ShadowDark)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (state.handToolEnabled) TzAccentPrimary else FabFill)
                                .border(
                                    width = 1.dp,
                                    color = if (state.handToolEnabled) TzAccentBlue else DividerColor,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { viewModel.toggleHandTool() }
                                .testTag("btn_hand_tool"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PanTool,
                                contentDescription = "Hand Tool (drag to pan, double-tap to reset)",
                                tint = if (state.handToolEnabled) IconActive else IconDefault,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        // Undo / Redo Pill (moved to bottom-left matching TZ Photo Editor)
                        Row(
                            modifier = Modifier
                                .height(42.dp)
                                .shadow(10.dp, RoundedCornerShape(12.dp), ambientColor = ShadowDark, spotColor = ShadowDark)
                                .clip(RoundedCornerShape(12.dp))
                                .background(FabFill)
                                .border(1.dp, DividerColor, RoundedCornerShape(12.dp)),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clickable(enabled = state.canUndoTransform) { viewModel.undoTransform() }
                                    .testTag("btn_undo_transform"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Undo,
                                    contentDescription = state.undoTransformLabel?.let { "Undo $it" } ?: "Undo Transform",
                                    tint = if (state.canUndoTransform) IconActive else TextMuted.copy(alpha = 0.4f),
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(20.dp)
                                    .background(DividerColor)
                            )
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clickable(enabled = state.canRedoTransform) { viewModel.redoTransform() }
                                    .testTag("btn_redo_transform"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Redo,
                                    contentDescription = state.redoTransformLabel?.let { "Redo $it" } ?: "Redo Transform",
                                    tint = if (state.canRedoTransform) IconActive else TextMuted.copy(alpha = 0.4f),
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }

                    // Bottom-Center: Floating Gizmo Snap & Grid Alignment Pill
                    if (state.activeTool != TransformTool.NONE && state.selectedIds.isNotEmpty()) {
                        val snapOn = state.renderSettings.snapToGrid
                        val posSteps = listOf(0.25f, 0.5f, 1.0f, 2.0f)
                        val rotSteps = listOf(5f, 15f, 30f, 45f, 90f)
                        val stepLabel = when (state.activeTool) {
                            TransformTool.MOVE -> "${state.renderSettings.gridStep}m"
                            TransformTool.ROTATE -> "${state.renderSettings.rotationSnapDeg.toInt()}°"
                            TransformTool.SCALE -> "0.25x"
                            TransformTool.NONE -> ""
                        }

                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .then(
                                    if (state.workspaceFullscreen) Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                                    else Modifier
                                )
                                .padding(bottom = 17.dp)
                                .height(44.dp)
                                .shadow(10.dp, RoundedCornerShape(22.dp), ambientColor = ShadowDark, spotColor = ShadowDark)
                                .clip(RoundedCornerShape(22.dp))
                                .background(Brush.verticalGradient(listOf(BtnFillStart, BtnFillEnd)))
                                .border(1.dp, if (snapOn) IconDefault else BtnBorder, RoundedCornerShape(22.dp))
                                .padding(horizontal = 4.dp)
                                .testTag("gizmo_snap_bar"),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier
                                    .height(36.dp)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(if (snapOn) ToolActiveBg else Color.Transparent)
                                    .clickable {
                                        viewModel.updateRenderSettings { it.copy(snapToGrid = !it.snapToGrid) }
                                    }
                                    .padding(horizontal = 8.dp)
                                    .testTag("btn_snap_toggle"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.GridOn,
                                    contentDescription = "Toggle Grid Snap",
                                    tint = if (snapOn) IconActive else IconDefault,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "Snap",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.sp,
                                        fontWeight = if (snapOn) FontWeight.SemiBold else FontWeight.Medium
                                    ),
                                    color = if (snapOn) IconActive else IconDefault
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(18.dp)
                                    .background(DividerColor)
                            )

                            Box(
                                modifier = Modifier
                                    .height(36.dp)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable(enabled = state.activeTool != TransformTool.SCALE) {
                                        when (state.activeTool) {
                                            TransformTool.MOVE -> {
                                                val idx = posSteps.indexOfFirst { kotlin.math.abs(it - state.renderSettings.gridStep) < 0.01f }
                                                val nextStep = posSteps[(idx + 1) % posSteps.size]
                                                viewModel.updateRenderSettings { it.copy(gridStep = nextStep, snapToGrid = true) }
                                            }
                                            TransformTool.ROTATE -> {
                                                val idx = rotSteps.indexOfFirst { kotlin.math.abs(it - state.renderSettings.rotationSnapDeg) < 0.5f }
                                                val nextDeg = rotSteps[(idx + 1) % rotSteps.size]
                                                viewModel.updateRenderSettings { it.copy(rotationSnapDeg = nextDeg, snapToGrid = true) }
                                            }
                                            else -> Unit
                                        }
                                    }
                                    .padding(horizontal = 8.dp)
                                    .testTag("btn_snap_step_cycle"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stepLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = if (snapOn) IconActive else IconDefault
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(18.dp)
                                    .background(DividerColor)
                            )

                            Box(
                                modifier = Modifier
                                    .height(36.dp)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable { viewModel.snapSelectedToGrid() }
                                    .padding(horizontal = 8.dp)
                                    .testTag("btn_snap_align_now"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Align",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = IconDefault
                                )
                            }
                        }
                    }

                    // Bottom-Right: Camera Preview Button directly ABOVE '+' Add FAB
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .then(
                                if (state.workspaceFullscreen) Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                                else Modifier
                            )
                            .padding(end = 12.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .shadow(10.dp, CircleShape, ambientColor = ShadowDark, spotColor = ShadowDark)
                                .clip(CircleShape)
                                .background(FabFill)
                                .border(1.dp, DividerColor, CircleShape)
                                .clickable { viewModel.openCameraPreviewPopup() }
                                .testTag("fab_camera_preview"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PhotoCamera,
                                contentDescription = "Open Camera Preview",
                                tint = IconActive,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .shadow(10.dp, CircleShape, ambientColor = ShadowDark, spotColor = TzAccentPrimary.copy(alpha = 0.4f))
                                .clip(CircleShape)
                                .background(TzAccentPrimary)
                                .clickable { viewModel.openBottomSheet(ActiveSheet.ADD_ASSET) }
                                .testTag("fab_add_asset"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Add 3D Object or Import 2D/3D Asset",
                                tint = IconActive,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }

                // Compact TZ dark-themed bottom toast popup for ALL status messages
                androidx.compose.animation.AnimatedVisibility(
                    visible = state.statusBanner != null && !state.cameraPreviewFullscreen,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 14.dp, start = 16.dp, end = 16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .shadow(10.dp, RoundedCornerShape(18.dp), ambientColor = ShadowDark, spotColor = ShadowDark)
                            .clip(RoundedCornerShape(18.dp))
                            .background(BgHeader.copy(alpha = 0.96f))
                            .border(1.dp, DividerColor, RoundedCornerShape(18.dp))
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(TzAccentBlue)
                        )
                        Text(
                            text = state.statusBanner.orEmpty(),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = TextTitle,
                            maxLines = 1
                        )
                    }
                }
                    }

                    // Bottom Toolbar overlays the live GL viewport so top-left/top-right rounded corners are clean & transparent
                    if (!state.workspaceFullscreen && !state.cameraPreviewFullscreen) {
                        BottomToolbar(
                            state = state,
                            onToggleTool = { viewModel.toggleTransformTool(it) },
                            onOpenSheet = { viewModel.openBottomSheet(it) },
                            onDeleteSelected = { viewModel.deleteSelectedLayers() }
                        )
                    }
                }
            }
        }

        // Fullscreen Camera Preview Overlay (Strictly 3 top buttons: Exit, Camera Movement, Camera Angle)
        if (state.cameraPreviewFullscreen) {
            FullscreenCameraPreviewOverlay(
                state = state,
                onExit = { viewModel.exitFullscreenPreview() },
                onToggleTab = { viewModel.togglePreviewOverlayTab(it) },
                onApplyAnglePreset = { viewModel.applyCameraAnglePreset(it, forceSceneCam = true) },
                onUpdateSceneRig = { viewModel.updateCameraRig(forceSceneCam = true, it) },
                onTogglePlay = { viewModel.togglePlayMovement() },
                onStop = { viewModel.stopMovement() },
                onSetLoop = { viewModel.setMovementLoop(it) },
                onSetDuration = { viewModel.setMovementDuration(it) },
                onSelectMovementPreset = { viewModel.selectMovementPreset(it) },
                onSetSubjectTracking = { viewModel.setSubjectTracking(it) },
                onFocusSubject = { viewModel.focusActiveCameraOnSubject(forceSceneCam = true) },
                onSetSelectedFollowMode = { viewModel.setSelectedFollowCameraMode(it) },
                onSetGlobal2DFollowMode = { viewModel.setGlobal2DFollowCamera(it) },
                onSetGlobalAllFollowMode = { viewModel.setGlobalAllFollowCamera(it) },
                onSelectRecordingMode = { viewModel.setRecordingMode(it) },
                onSelectAspectRatio = { viewModel.setAspectRatio(it) },
                onSelectRecordingFps = { viewModel.setRecordingFps(it) },
                onStartRecording = { viewModel.startCameraRecording(context) },
                onStopOrCancelRecording = { viewModel.stopCameraRecording() }
            )
        }

        // Swipe-down-to-dismiss Bottom Sheets
        val sheetTitle = when (state.activeSheet) {
                        ActiveSheet.MOVE -> "Move Position"
            ActiveSheet.ROTATE -> "Rotate"
            ActiveSheet.SCALE -> "Scale & Size"
            ActiveSheet.CAMERA -> "Camera Angle & Movement"
            ActiveSheet.CAMERA_ANGLE -> "Camera Angles"
            ActiveSheet.CAMERA_MOVEMENT -> "Camera Movements"
            ActiveSheet.AUTO_FOCUS -> "Auto-Focus & Tracking"
            ActiveSheet.LIGHT -> "Studio Lighting"
            ActiveSheet.ENVIRONMENT -> "World Environment"
            ActiveSheet.ADD_ASSET -> "Add Object or Import Asset"
            ActiveSheet.CAMERA_PREVIEW -> "Camera Preview"
            ActiveSheet.SETTINGS -> "Render & Studio Settings"
            ActiveSheet.SHADOW_3D -> "3D Shadow"
            ActiveSheet.NONE -> ""
        }

        val isCenteredPopup = state.activeSheet == ActiveSheet.ADD_ASSET ||
            state.activeSheet == ActiveSheet.CAMERA_PREVIEW

        SwipeableBottomSheet(
            visible = state.activeSheet != ActiveSheet.NONE && !isCenteredPopup && !state.cameraPreviewFullscreen,
            title = sheetTitle,
            onDismiss = { viewModel.closeBottomSheet() }
        ) {
            when (state.activeSheet) {
                ActiveSheet.MOVE -> TransformSheetContent(
                    tool = TransformTool.MOVE,
                    selectedObject = state.objects.firstOrNull { it.id in state.selectedIds },
                    onUpdateTransform = { viewModel.updateSelectedTransform(it) },
                    onResetTransform = { viewModel.resetSelectedTransform() }
                )

                ActiveSheet.ROTATE -> TransformSheetContent(
                    tool = TransformTool.ROTATE,
                    selectedObject = state.objects.firstOrNull { it.id in state.selectedIds },
                    onUpdateTransform = { viewModel.updateSelectedTransform(it) },
                    onResetTransform = { viewModel.resetSelectedTransform() }
                )

                ActiveSheet.SCALE -> TransformSheetContent(
                    tool = TransformTool.SCALE,
                    selectedObject = state.objects.firstOrNull { it.id in state.selectedIds },
                    onUpdateTransform = { viewModel.updateSelectedTransform(it) },
                    onResetTransform = { viewModel.resetSelectedTransform() }
                )

                ActiveSheet.CAMERA_ANGLE -> CameraAngleSheetContent(
                    state = state,
                    onSelectTarget = { viewModel.setCameraControlTarget(it) },
                    onApplyPreset = { viewModel.applyCameraAnglePreset(it) },
                    onSetFov = { fov -> viewModel.updateCameraRig(transform = { it.copy(fovDeg = fov) }) },
                    onResetView = { viewModel.resetViewToNormal() },
                    onFocusSubject = { viewModel.focusActiveCameraOnSubject() }
                )

                ActiveSheet.CAMERA_MOVEMENT -> CameraMovementSheetContent(
                    state = state,
                    onSelectPreset = { viewModel.selectMovementPreset(it) },
                    onTogglePlay = { viewModel.togglePlayMovement() },
                    onStop = { viewModel.stopMovement() },
                    onSetLoop = { viewModel.setMovementLoop(it) },
                    onSetTrackSubject = { viewModel.setSubjectTracking(it) },
                    onSetDuration = { viewModel.setMovementDuration(it) },
                    onSetSpeed = { viewModel.setMovementSpeed(it) }
                )

                ActiveSheet.AUTO_FOCUS -> AutoFocusSheetContent(
                    state = state,
                    onSelectTarget = { viewModel.setCameraControlTarget(it) },
                    onFocusSubject = { viewModel.focusActiveCameraOnSubject() },
                    onSetSubjectTracking = { viewModel.setSubjectTracking(it) },
                    onSetSelectedFollowMode = { viewModel.setSelectedFollowCameraMode(it) },
                    onSetGlobal2DFollowMode = { viewModel.setGlobal2DFollowCamera(it) },
                    onSetGlobalAllFollowMode = { viewModel.setGlobalAllFollowCamera(it) },
                    onUpdateRig = { viewModel.updateCameraRig(transform = it) }
                )

                ActiveSheet.CAMERA -> CameraSheetContent(
                    state = state,
                    onSelectTab = { viewModel.setCameraSheetTab(it) },
                    onSelectTarget = { viewModel.setCameraControlTarget(it) },
                    onApplyAnglePreset = { viewModel.applyCameraAnglePreset(it) },
                    onUpdateRig = { viewModel.updateCameraRig(transform = it) },
                    onTogglePlay = { viewModel.togglePlayMovement() },
                    onStop = { viewModel.stopMovement() },
                    onSetLoop = { viewModel.setMovementLoop(it) },
                    onSetDuration = { viewModel.setMovementDuration(it) },
                    onSelectMovementPreset = { viewModel.selectMovementPreset(it) },
                    onSetSubjectTracking = { viewModel.setSubjectTracking(it) },
                    onFocusSubject = { viewModel.focusActiveCameraOnSubject() },
                    onSetSelectedFollowMode = { viewModel.setSelectedFollowCameraMode(it) },
                    onSetGlobal2DFollowMode = { viewModel.setGlobal2DFollowCamera(it) },
                    onSetGlobalAllFollowMode = { viewModel.setGlobalAllFollowCamera(it) }
                )

                ActiveSheet.LIGHT -> LightSheetContent(
                    light = state.lightSettings,
                    onApplyAutoLighting = { viewModel.applyAutoStudioLighting() },
                    onUpdateLight = { viewModel.updateLightSettings(it) }
                )

                ActiveSheet.ENVIRONMENT -> EnvironmentSheetContent(
                    currentMode = state.environmentMode,
                    skyboxMode = state.naturalSkyboxMode,
                    fogDensity = state.fogDensity,
                    grassQuantity = state.grassQuantity,
                    customEnvName = state.customEnvironmentName,
                    onSelectMode = { viewModel.setEnvironmentMode(it) },
                    onSelectSkybox = { viewModel.setNaturalSkyboxMode(it) },
                    onSetFogDensity = { viewModel.setFogDensity(it) },
                    onAdjustFogDensity = { viewModel.adjustFogDensity(it) },
                    onSetGrassQuantity = { viewModel.setGrassQuantity(it) },
                    onImportEnvironmentModel = { import3DEnvLauncher.launch(arrayOf("*/*")) },
                    onSpawnNatureProp = { viewModel.spawnNatureProp(it) }
                )

                ActiveSheet.ADD_ASSET, ActiveSheet.CAMERA_PREVIEW -> Unit

                ActiveSheet.SETTINGS -> SettingsSheetContent(
                    settings = state.renderSettings,
                    onUpdate = { viewModel.updateRenderSettings(it) }
                )

                ActiveSheet.SHADOW_3D -> ThreeDShadowSheetContent(
                    selectedObject = state.objects.firstOrNull { it.id in state.selectedIds },
                    onUpdateShadow = { fn -> viewModel.updateSelectedThreeDShadow(fn) },
                    onResetShadow = { viewModel.resetSelectedThreeDShadow() }
                )

                ActiveSheet.NONE -> Unit
            }
        }

        // Centered middle modal popups for Plus (+) Add Asset and Camera Preview
        CenteredStudioPopup(
            visible = isCenteredPopup && !state.cameraPreviewFullscreen,
            title = sheetTitle,
            fixedHeight = if (state.activeSheet == ActiveSheet.CAMERA_PREVIEW) 580.dp else null,
            maxHeightFraction = if (state.activeSheet == ActiveSheet.CAMERA_PREVIEW) 0.74f else 0.88f,
            onDismiss = { viewModel.closeBottomSheet() }
        ) {
            when (state.activeSheet) {
                ActiveSheet.ADD_ASSET -> AddAssetSheetContent(
                    onAddPrimitive = { viewModel.addPrimitive(it) },
                    onImport2DImage = {
                        pickImageLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onImport3DModel = { import3DObjectLauncher.launch(arrayOf("*/*")) }
                )

                ActiveSheet.CAMERA_PREVIEW -> CameraPreviewPopupContent(
                    state = state,
                    onSelectAspectRatio = { viewModel.setAspectRatio(it) },
                    onSetFreeRatio = { viewModel.setFreeAspectRatio(it) },
                    onTogglePlay = { viewModel.togglePlayMovement() },
                    onStop = { viewModel.stopMovement() },
                    onSelectMovementPreset = { viewModel.selectMovementPreset(it) },
                    onApplyAnglePreset = { viewModel.applyCameraAnglePreset(it, forceSceneCam = true) },
                    onUpdateSceneCamera = { viewModel.updateCameraRig(forceSceneCam = true, it) },
                    onFocusSubject = { viewModel.focusActiveCameraOnSubject(forceSceneCam = true) },
                    onSetDuration = { viewModel.setMovementDuration(it) },
                    onSetSpeed = { viewModel.setMovementSpeed(it) },
                    onSelectRecordingMode = { viewModel.setRecordingMode(it) },
                    onSelectRecordingFps = { viewModel.setRecordingFps(it) },
                    onStartRecording = { viewModel.startCameraRecording(context) },
                    onStopOrCancelRecording = { viewModel.stopCameraRecording() },
                    onEnterFullscreenPreview = { viewModel.enterFullscreenPreview() }
                )

                else -> Unit
            }
        }

        // Right-to-Left Sliding Photoshop-Grade Layers & Inspector Side Panel
        LayersSidePanel(
            visible = state.layersPanelOpen && !state.cameraPreviewFullscreen,
            state = state,
            onClose = { viewModel.closeLayersPanel() },
            onToggleMultiSelectMode = { viewModel.toggleMultiSelectMode() },
            onSelectSingle = { viewModel.selectSingleObject(it) },
            onToggleSelection = { viewModel.toggleObjectSelection(it) },
            onSelectAll = { viewModel.selectAllObjects() },
            onClearSelection = { viewModel.clearSelection() },
            onInvertSelection = { viewModel.invertSelection() },
            onToggleVisibility = { viewModel.toggleObjectVisibility(it) },
            onToggleLock = { viewModel.toggleObjectLock(it) },
            onToggleSoloLayer = { viewModel.toggleSoloLayer(it) },
            onSetSelectedOpacity = { viewModel.setSelectedLayersOpacity(it) },
            onSetSelectedColor = { viewModel.setSelectedLayersColor(it) },
            onSetSelectedCastShadow = { viewModel.setSelectedCastShadow(it) },
            onUpdateThreeDShadow = { fn -> viewModel.updateSelectedThreeDShadow(fn) },
            onResetThreeDShadow = { viewModel.resetSelectedThreeDShadow() },
            onSetSelectedFollowMode = { viewModel.setSelectedFollowCameraMode(it) },
            onRenameObject = { id, name -> viewModel.renameObject(id, name) },
            onMoveLayerUp = { viewModel.moveLayerUp(it) },
            onMoveLayerDown = { viewModel.moveLayerDown(it) },
            onCreateGroupFromSelection = { viewModel.createGroupFromSelection() },
            onToggleGroupExpanded = { viewModel.toggleGroupExpanded(it) },
            onToggleGroupVisibility = { viewModel.toggleGroupVisibility(it) },
            onToggleGroupLock = { viewModel.toggleGroupLock(it) },
            onRenameGroup = { id, name -> viewModel.renameGroup(id, name) },
            onSelectGroupChildren = { viewModel.selectGroupChildren(it) },
            onAssignToGroup = { objId, grpId -> viewModel.assignObjectToGroup(objId, grpId) },
            onUngroup = { viewModel.ungroup(it) },
            onDuplicate = { viewModel.duplicateObject(it) },
            onDelete = { viewModel.deleteObject(it) },
            onDeleteSelected = { viewModel.deleteSelectedLayers() },
            onOpenAddAsset = {
                viewModel.closeLayersPanel()
                viewModel.openBottomSheet(ActiveSheet.ADD_ASSET)
            },
            onToggleSceneCameraObject = { show ->
                viewModel.updateRenderSettings { it.copy(showSceneCameraObject = show) }
            },
            onUpdateTransform = { viewModel.updateSelectedTransform(it, previewOnly = true) },
            onCommitTransform = { viewModel.commitInspectorTransform() },
            onResetTransform = { viewModel.resetSelectedTransform() },
            onSnapToGround = { viewModel.snapSelectedToGround() },
            onSnapToGrid = { viewModel.snapSelectedToGrid() }
        )

        // Right-to-Left Sliding Main Menu Side Panel
        MenuSidePanel(
            visible = state.menuPanelOpen && !state.cameraPreviewFullscreen,
            state = state,
            onClose = { viewModel.closeMenuPanel() },
            onNewScene = { viewModel.newEmptyScene() },
            onImport2DImage = {
                pickImageLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onImport3DModel = { import3DObjectLauncher.launch(arrayOf("*/*")) },
            onExportScene = { exportSceneLauncher.launch("studio_scene.json") },
            onImportScene = { importSceneLauncher.launch(arrayOf("application/json", "*/*")) },
            onUpdateRenderSettings = { viewModel.updateRenderSettings(it) },
            onOpenSettings = { viewModel.openBottomSheet(ActiveSheet.SETTINGS) },
            onOpenGestureGuide = { viewModel.setGestureGuideOpen(true) },
            onOpenCredits = { viewModel.setCreditsDialogOpen(true) },
            onResetWorkspace = { viewModel.resetWorkspace() }
        )

        if (state.gestureGuideOpen) {
            GestureGuideDialog(onDismiss = { viewModel.setGestureGuideOpen(false) })
        }

        if (state.creditsDialogOpen) {
            CreditsDialog(onDismiss = { viewModel.setCreditsDialogOpen(false) })
        }
    }
}

@Composable
private fun ViewportTelemetryHud(
    viewModel: StudioViewModel,
    cameraRig: CameraRigState,
    envLabel: String,
    objectCount: Int,
    aspectLabel: String,
    onTapAxisGizmo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fps by viewModel.fpsFlow.collectAsStateWithLifecycle()
    val displayRefreshHz by viewModel.displayRefreshHzFlow.collectAsStateWithLifecycle()
    ViewportTopLeftOverlay(
        cameraRig = cameraRig,
        envLabel = envLabel,
        fps = fps,
        displayRefreshHz = displayRefreshHz,
        objectCount = objectCount,
        aspectLabel = aspectLabel,
        onTapAxisGizmo = onTapAxisGizmo,
        modifier = modifier
    )
}
