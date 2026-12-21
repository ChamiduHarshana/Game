package com.example

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.adb.OrientationLock
import com.example.service.GameShadeService
import com.example.ui.screens.LauncherHomeScreen
import com.example.ui.theme.BlueNeonGameSpaceTheme
import com.example.viewmodel.GameSpaceViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: GameSpaceViewModel by viewModels()
    private var openShadePanelSignal by mutableIntStateOf(0)
    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                viewModel.macroController.onScreenOff()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (intent?.getBooleanExtra(GameShadeService.EXTRA_OPEN_SHADE_PANEL, false) == true) {
            openShadePanelSignal += 1
        }

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(state.preferences.keepScreenOn) {
                if (state.preferences.keepScreenOn) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            LaunchedEffect(state.preferences.orientationLock) {
                requestedOrientation = when (state.preferences.orientationLock) {
                    OrientationLock.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    OrientationLock.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                    OrientationLock.AUTO -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                }
            }

            LaunchedEffect(state.preferences.preferredRefreshRateHz) {
                val lp = window.attributes
                lp.preferredRefreshRate = state.preferences.preferredRefreshRateHz?.toFloat() ?: 0f
                window.attributes = lp
            }

            BlueNeonGameSpaceTheme(
                themeId = state.preferences.themeId,
                customAccentHex = state.preferences.customAccentHex,
                isLiteGlassMode = state.preferences.isLiteGlassMode,
                temperatureCelsius = state.telemetry.temperatureCelsius,
                adaptiveGlassEnabled = state.preferences.adaptiveGlassEnabled,
            ) {
                LauncherHomeScreen(
                    state = state,
                    viewModel = viewModel,
                    openShadePanelSignal = openShadePanelSignal,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(GameShadeService.EXTRA_OPEN_SHADE_PANEL, false)) {
            openShadePanelSignal += 1
        }
    }

    override fun onStart() {
        super.onStart()
        registerReceiver(screenOffReceiver, IntentFilter(Intent.ACTION_SCREEN_OFF))
    }

    override fun onStop() {
        runCatching { unregisterReceiver(screenOffReceiver) }
        super.onStop()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_VOLUME_UP -> {
                    if (viewModel.macroController.onVolumeKeyPressed(isVolumeUp = true)) return true
                }
                KeyEvent.KEYCODE_VOLUME_DOWN -> {
                    if (viewModel.macroController.onVolumeKeyPressed(isVolumeUp = false)) return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onPause() {
        super.onPause()
        // Feature #1: Zero-Overhead Pause-on-Focus (stops polling, macros & releases ADB worker)
        viewModel.onAppPaused()
    }

    override fun onResume() {
        super.onResume()
        // Feature #5: Auto-Restore snapshot on return to launcher
        viewModel.onAppResumed()
    }
}
