package com.oneui.oledkeyboardlamp

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.oneui.oledkeyboardlamp.data.LampRepository
import com.oneui.oledkeyboardlamp.hardware.DisplayBrightnessMonitor
import com.oneui.oledkeyboardlamp.hardware.PhysicalKeyboardMonitor
import com.oneui.oledkeyboardlamp.ui.LampConfigScreen
import com.oneui.oledkeyboardlamp.ui.theme.OneUiTheme
import com.oneui.oledkeyboardlamp.update.GitHubUpdateManager
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var keyboardMonitor: PhysicalKeyboardMonitor
    private lateinit var brightnessMonitor: DisplayBrightnessMonitor

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        LampRepository.init(this)
        keyboardMonitor = PhysicalKeyboardMonitor(this) { connected, name ->
            LampRepository.updateRuntimeState {
                it.copy(
                    physicalKeyboardConnected = connected,
                    keyboardName = name,
                )
            }
        }
        brightnessMonitor = DisplayBrightnessMonitor(this) { percent ->
            LampRepository.updateRuntimeState {
                it.copy(screenBrightnessPercent = percent)
            }
        }

        lifecycleScope.launch {
            GitHubUpdateManager.checkForUpdates(silent = true)
        }

        setContent {
            OneUiTheme(darkTheme = true) {
                val settings by LampRepository.settings.collectAsStateWithLifecycle()
                val runtime by LampRepository.runtimeState.collectAsStateWithLifecycle()
                val updateState by GitHubUpdateManager.state.collectAsStateWithLifecycle()

                LampConfigScreen(
                    settings = settings,
                    runtime = runtime,
                    updateState = updateState,
                    onUpdateSettings = { transform -> LampRepository.updateSettings(transform) },
                    onOpenAccessibilitySettings = { openAccessibilitySettings() },
                    onCheckForUpdates = {
                        lifecycleScope.launch { GitHubUpdateManager.checkForUpdates(silent = false) }
                    },
                    onDownloadUpdate = { release ->
                        lifecycleScope.launch { GitHubUpdateManager.downloadAndInstall(this@MainActivity, release) }
                    },
                    onInstallUpdate = { apkFile ->
                        GitHubUpdateManager.triggerInstall(this@MainActivity, apkFile)
                    },
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        keyboardMonitor.start()
        brightnessMonitor.start()
    }

    override fun onResume() {
        super.onResume()
        LampRepository.refreshAccessibilityEnabled(this)
        val (connected, name) = keyboardMonitor.inspectNow()
        val brightnessPct = brightnessMonitor.readCurrentBrightnessPercent()
        val display = runCatching { display }.getOrNull()
        val maxHdr = (display?.highestHdrSdrRatio ?: 5.0f).coerceAtLeast(16.0f).coerceAtMost(24.0f)
        LampRepository.updateRuntimeState {
            it.copy(
                physicalKeyboardConnected = connected,
                keyboardName = name,
                screenBrightnessPercent = brightnessPct,
                displayHdrSupported = display?.isHdr ?: true,
                maxDisplayHdrHeadroom = maxHdr,
            )
        }
    }

    override fun onStop() {
        keyboardMonitor.stop()
        brightnessMonitor.stop()
        super.onStop()
    }

    private fun openAccessibilitySettings() {
        runCatching {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
    }
}
