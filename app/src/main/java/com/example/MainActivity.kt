package com.example

import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Display
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.ui.StudioScreen
import com.example.ui.theme.StudioTheme
import com.example.viewmodel.StudioViewModel
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {

    private val studioViewModel: StudioViewModel by viewModels()
    private var displayManager: DisplayManager? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit
        override fun onDisplayChanged(displayId: Int) {
            val activeDisplay = resolveCurrentDisplay() ?: return
            if (activeDisplay.displayId == displayId) {
                reportActiveRefreshRate(activeDisplay)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        displayManager = getSystemService(DisplayManager::class.java)
        requestHighestRefreshRate()
        val appCtx = applicationContext
        Thread({
            com.example.engine.ModelImporter.loadCameraRigFromAssets(appCtx)
            com.example.engine.ModelImporter.loadEnvironmentTexturesFromAssets(appCtx)
            com.example.engine.ModelImporter.loadGrassModelsFromAssets(appCtx)
        }, "StudioAssetLoader").start()

        setContent {
            StudioTheme {
                StudioScreen(viewModel = studioViewModel)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        displayManager?.registerDisplayListener(displayListener, mainHandler)
        resolveCurrentDisplay()?.let { reportActiveRefreshRate(it) }
    }

    override fun onStop() {
        displayManager?.unregisterDisplayListener(displayListener)
        super.onStop()
    }

    private fun resolveCurrentDisplay(): Display? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display ?: displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
        } else {
            displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
        }
    }

    private fun reportActiveRefreshRate(activeDisplay: Display) {
        runCatching {
            val activeHz = activeDisplay.mode.refreshRate.roundToInt().coerceIn(30, 240)
            studioViewModel.updateDisplayRefreshHz(activeHz)
        }
    }

    private fun requestHighestRefreshRate() {
        runCatching {
            val currentDisplay = resolveCurrentDisplay() ?: return
            val modes = currentDisplay.supportedModes
            val currentMode = currentDisplay.mode
            val bestMode = modes
                .filter {
                    it.physicalWidth == currentMode.physicalWidth &&
                        it.physicalHeight == currentMode.physicalHeight
                }
                .maxByOrNull { it.refreshRate }
                ?: modes.maxByOrNull { it.refreshRate }

            if (bestMode != null) {
                window.attributes = window.attributes.apply {
                    if (bestMode.modeId != currentMode.modeId) {
                        preferredDisplayModeId = bestMode.modeId
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        preferredRefreshRate = bestMode.refreshRate
                    }
                }
            }
            reportActiveRefreshRate(currentDisplay)
        }
    }
}
