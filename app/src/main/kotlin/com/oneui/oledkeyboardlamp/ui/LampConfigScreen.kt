package com.oneui.oledkeyboardlamp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.oneui.oledkeyboardlamp.BuildConfig
import com.oneui.oledkeyboardlamp.R
import com.oneui.oledkeyboardlamp.data.LampRuntimeState
import com.oneui.oledkeyboardlamp.data.LampSettings
import com.oneui.oledkeyboardlamp.data.LampTransparencyMode
import com.oneui.oledkeyboardlamp.ui.components.OneUiCapsuleButton
import com.oneui.oledkeyboardlamp.ui.components.OneUiCardGroup
import com.oneui.oledkeyboardlamp.ui.components.OneUiChip
import com.oneui.oledkeyboardlamp.ui.components.OneUiListRow
import com.oneui.oledkeyboardlamp.ui.components.OneUiSectionLabel
import com.oneui.oledkeyboardlamp.ui.components.OneUiSliderRow
import com.oneui.oledkeyboardlamp.ui.components.OneUiSwitch
import com.oneui.oledkeyboardlamp.ui.theme.OneUi
import com.oneui.oledkeyboardlamp.ui.theme.OneUiDimens
import com.oneui.oledkeyboardlamp.update.GitHubReleaseInfo
import com.oneui.oledkeyboardlamp.update.GitHubUpdateManager
import com.oneui.oledkeyboardlamp.update.UpdateUiState
import java.io.File
import kotlin.math.roundToInt

@Composable
fun LampConfigScreen(
    settings: LampSettings,
    runtime: LampRuntimeState,
    updateState: UpdateUiState,
    onUpdateSettings: ((LampSettings) -> LampSettings) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onCheckForUpdates: () -> Unit,
    onDownloadUpdate: (GitHubReleaseInfo) -> Unit,
    onInstallUpdate: (File) -> Unit,
) {
    val c = OneUi.colors
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .verticalScroll(scrollState)
            .padding(horizontal = OneUiDimens.PageMargin),
    ) {
        // Compact One UI dashboard header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 18.dp),
        ) {
            Text(
                text = "OLED Keyboard Lamp",
                style = OneUi.type.hero,
                color = c.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "HDR headroom strip over the One UI physical keyboard toolbar",
                style = OneUi.type.heroSubtitle,
                color = c.onSurfaceVariant,
            )
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isWide = maxWidth >= 600.dp
            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(Modifier.weight(1f)) {
                        StatusSection(runtime = runtime, onOpenAccessibilitySettings = onOpenAccessibilitySettings)
                        ControlsSection(settings = settings, runtime = runtime, onUpdateSettings = onUpdateSettings)
                        UpdatesSection(
                            updateState = updateState,
                            onCheckForUpdates = onCheckForUpdates,
                            onDownloadUpdate = onDownloadUpdate,
                            onInstallUpdate = onInstallUpdate,
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        HdrOpticsSection(settings = settings, runtime = runtime, onUpdateSettings = onUpdateSettings)
                        AlignmentSection(settings = settings, runtime = runtime, onUpdateSettings = onUpdateSettings)
                        EnvironmentAndFallbackSection(
                            settings = settings,
                            runtime = runtime,
                            onUpdateSettings = onUpdateSettings,
                        )
                    }
                }
            } else {
                Column(Modifier.fillMaxWidth()) {
                    StatusSection(runtime = runtime, onOpenAccessibilitySettings = onOpenAccessibilitySettings)
                    ControlsSection(settings = settings, runtime = runtime, onUpdateSettings = onUpdateSettings)
                    HdrOpticsSection(settings = settings, runtime = runtime, onUpdateSettings = onUpdateSettings)
                    AlignmentSection(settings = settings, runtime = runtime, onUpdateSettings = onUpdateSettings)
                    EnvironmentAndFallbackSection(
                        settings = settings,
                        runtime = runtime,
                        onUpdateSettings = onUpdateSettings,
                    )
                    UpdatesSection(
                        updateState = updateState,
                        onCheckForUpdates = onCheckForUpdates,
                        onDownloadUpdate = onDownloadUpdate,
                        onInstallUpdate = onInstallUpdate,
                    )
                }
            }
        }

        // Extra bottom clearance so the test bar at the bottom edge never hides the last controls.
        Spacer(
            Modifier
                .windowInsetsPadding(WindowInsets.navigationBars)
                .height(112.dp),
        )
    }
}

@Composable
private fun StatusSection(
    runtime: LampRuntimeState,
    onOpenAccessibilitySettings: () -> Unit,
) {
    val c = OneUi.colors
    OneUiSectionLabel("Status")
    OneUiCardGroup {
        val serviceOk = runtime.accessibilityEnabled && runtime.serviceConnected
        OneUiListRow(
            title = "Accessibility Service",
            value = when {
                serviceOk -> "Enabled and listening"
                runtime.accessibilityEnabled -> "Enabled (connecting…)"
                else -> "Disabled — tap to enable"
            },
            valueColor = if (serviceOk) c.positive else c.warning,
            leadingIcon = painterResource(R.drawable.oui_ic_samsung_sysbar_accessibility_button),
            leadingCircleColor = if (serviceOk) c.positive else c.warning,
            trailing = if (!serviceOk) {
                {
                    OneUiCapsuleButton(
                        text = "Enable",
                        onClick = onOpenAccessibilitySettings,
                    )
                }
            } else {
                { StatusDot(active = true) }
            },
            onClick = onOpenAccessibilitySettings,
        )

        OneUiListRow(
            title = "Physical Keyboard",
            value = if (runtime.physicalKeyboardConnected) {
                runtime.keyboardName ?: "Connected"
            } else {
                "Not detected"
            },
            valueColor = if (runtime.physicalKeyboardConnected) c.positive else c.onSurfaceVariant,
            leadingIcon = painterResource(R.drawable.oui_list_ic_keyboard),
            leadingCircleColor = if (runtime.physicalKeyboardConnected) c.accent else c.surfaceContainerHigh,
            trailing = { StatusDot(active = runtime.physicalKeyboardConnected) },
        )

        val overlaySummary = buildString {
            if (runtime.overlayActive) {
                append("Active at %.1fx HDR (%d%% output)".format(
                    runtime.appliedHdrHeadroom,
                    (runtime.adaptiveIntensity * 100f).roundToInt(),
                ))
            } else {
                append("Standby")
                if (!runtime.editableFieldFocused) append(" · No text field focused")
                else if (!runtime.imeToolbarVisible) append(" · IME toolbar hidden")
                else if (!runtime.brightnessGatePassed) append(" · Screen brightness above cutoff")
                else if (!runtime.ambientGatePassed) append(" · Room well lit")
            }
        }
        OneUiListRow(
            title = "HDR Overlay Strip",
            value = overlaySummary,
            valueColor = if (runtime.overlayActive) c.positive else c.onSurfaceVariant,
            leadingIcon = painterResource(
                if (runtime.overlayActive) R.drawable.oui_fg_flash_on else R.drawable.oui_fg_flash_off,
            ),
            leadingCircleColor = if (runtime.overlayActive) c.positive else c.surfaceContainerHigh,
            showDivider = false,
            trailing = { StatusDot(active = runtime.overlayActive) },
        )
    }
}

@Composable
private fun ControlsSection(
    settings: LampSettings,
    runtime: LampRuntimeState,
    onUpdateSettings: ((LampSettings) -> LampSettings) -> Unit,
) {
    OneUiSectionLabel("Controls")
    OneUiCardGroup {
        OneUiListRow(
            title = "Enable Keyboard Lamp",
            summary = "Auto-illuminates only when a physical keyboard is connected, a text field is focused, and the One UI toolbar is visible",
            leadingIcon = painterResource(R.drawable.oui_fg_flash_on),
            trailing = {
                OneUiSwitch(
                    checked = settings.lampEnabled,
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(lampEnabled = enabled) }
                    },
                )
            },
        )
        OneUiListRow(
            title = "Show Test Bar",
            summary = if (runtime.serviceConnected) {
                "Displays the HDR strip immediately so you can align height and bottom offset without typing"
            } else {
                "Enable the Accessibility Service above to preview the HDR test bar"
            },
            leadingIcon = painterResource(R.drawable.oui_ic_samsung_sysbar_ime),
            showDivider = false,
            trailing = {
                OneUiSwitch(
                    checked = settings.showTestBar,
                    enabled = runtime.serviceConnected,
                    onCheckedChange = { show ->
                        onUpdateSettings { it.copy(showTestBar = show) }
                    },
                )
            },
        )
    }
}

@Composable
private fun HdrOpticsSection(
    settings: LampSettings,
    runtime: LampRuntimeState,
    onUpdateSettings: ((LampSettings) -> LampSettings) -> Unit,
) {
    val c = OneUi.colors
    val maxHeadroom = runtime.maxDisplayHdrHeadroom.coerceIn(4.0f, 24.0f)

    OneUiSectionLabel("HDR Luminance")
    OneUiCardGroup {
        OneUiSliderRow(
            title = "Peak HDR Headroom",
            valueLabel = "%.1fx".format(settings.hdrHeadroom.coerceIn(1.0f, maxHeadroom)),
            summary = if (runtime.displayHdrSupported) {
                "Alpha-compensated Ultra HDR gain up to %.0fx (dims smoothly as ambient or screen brightens)".format(maxHeadroom)
            } else {
                "Display HDR capability not reported — SurfaceFlinger may clamp headroom"
            },
            value = settings.hdrHeadroom,
            valueRange = 1.0f..maxHeadroom,
            onValueChange = { v ->
                val snapped = (v * 10f).roundToInt() / 10f
                onUpdateSettings { it.copy(hdrHeadroom = snapped) }
            },
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Text("Toolbar Visibility Mode", style = OneUi.type.listPrimary, color = c.onSurface)
            Text(
                text = when (settings.transparencyMode) {
                    LampTransparencyMode.TRANSLUCENT -> "See-through HDR glow over the toolbar (adjust opacity below)"
                    LampTransparencyMode.CLEAR_CENTER -> "Bright HDR top & bottom rails with a clear center band so F1–F4 buttons stay sharp"
                    LampTransparencyMode.SOLID -> "100% opaque strip for maximum keyboard illumination"
                },
                style = OneUi.type.listSecondary,
                color = c.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(c.surfaceContainer)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                OneUiChip(
                    text = "Translucent",
                    selected = settings.transparencyMode == LampTransparencyMode.TRANSLUCENT,
                    onClick = { onUpdateSettings { it.copy(transparencyMode = LampTransparencyMode.TRANSLUCENT) } },
                )
                OneUiChip(
                    text = "Clear Center",
                    selected = settings.transparencyMode == LampTransparencyMode.CLEAR_CENTER,
                    onClick = { onUpdateSettings { it.copy(transparencyMode = LampTransparencyMode.CLEAR_CENTER) } },
                )
                OneUiChip(
                    text = "Solid",
                    selected = settings.transparencyMode == LampTransparencyMode.SOLID,
                    onClick = { onUpdateSettings { it.copy(transparencyMode = LampTransparencyMode.SOLID) } },
                )
            }
        }

        if (settings.transparencyMode != LampTransparencyMode.SOLID) {
            OneUiSliderRow(
                title = "Overlay Opacity",
                valueLabel = "${(settings.opacity * 100f).roundToInt()}%",
                summary = "Lower = clearer toolbar buttons · Higher = stronger HDR light output",
                value = settings.opacity,
                valueRange = 0.10f..1.0f,
                onValueChange = { v ->
                    val snapped = (v * 20f).roundToInt() / 20f
                    onUpdateSettings { it.copy(opacity = snapped) }
                },
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Lamp Color Temperature", style = OneUi.type.listPrimary, color = c.onSurface)
                    Text(
                        text = if (settings.warmWhite) {
                            "Warm White (~3800K) — softer glare for dark rooms"
                        } else {
                            "Pure White (6500K) — maximum key legibility"
                        },
                        style = OneUi.type.listSecondary,
                        color = c.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(c.surfaceContainer)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                OneUiChip(
                    text = "Warm White",
                    selected = settings.warmWhite,
                    onClick = { onUpdateSettings { it.copy(warmWhite = true) } },
                )
                OneUiChip(
                    text = "Pure White",
                    selected = !settings.warmWhite,
                    onClick = { onUpdateSettings { it.copy(warmWhite = false) } },
                )
            }
        }
    }
}

@Composable
private fun AlignmentSection(
    settings: LampSettings,
    runtime: LampRuntimeState,
    onUpdateSettings: ((LampSettings) -> LampSettings) -> Unit,
) {
    OneUiSectionLabel("One UI Toolbar Alignment")
    OneUiCardGroup {
        val imeBoundsText = runtime.imeBoundsPx?.let { r ->
            "Detected IME bar: ${r.width()}×${r.height()} px (bottom=${r.bottom})"
        } ?: "Anchors to AccessibilityWindowInfo.TYPE_INPUT_METHOD when visible; falls back to sliders below"

        OneUiListRow(
            title = "Auto-Anchor to IME Toolbar",
            summary = imeBoundsText,
            leadingIcon = painterResource(R.drawable.oui_ic_samsung_sysbar_ime),
            trailing = {
                OneUiSwitch(
                    checked = settings.useDynamicImeBounds,
                    onCheckedChange = { dynamic ->
                        onUpdateSettings { it.copy(useDynamicImeBounds = dynamic) }
                    },
                )
            },
        )

        OneUiSliderRow(
            title = "Bar Height",
            valueLabel = "${settings.barHeightDp.roundToInt()} dp",
            summary = "Fallback & Test Bar height matching the F1–F4 suggestion strip",
            value = settings.barHeightDp,
            valueRange = 24f..96f,
            onValueChange = { v ->
                onUpdateSettings { it.copy(barHeightDp = v.roundToInt().toFloat()) }
            },
        )

        OneUiSliderRow(
            title = "Bottom Margin (Gesture Bar)",
            valueLabel = "${settings.bottomMarginDp.roundToInt()} dp",
            summary = "Vertical offset above the One UI navigation gesture pill",
            value = settings.bottomMarginDp,
            valueRange = 0f..64f,
            showDivider = false,
            onValueChange = { v ->
                onUpdateSettings { it.copy(bottomMarginDp = v.roundToInt().toFloat()) }
            },
        )
    }
}

@Composable
private fun EnvironmentAndFallbackSection(
    settings: LampSettings,
    runtime: LampRuntimeState,
    onUpdateSettings: ((LampSettings) -> LampSettings) -> Unit,
) {
    OneUiSectionLabel("Auto-Dimming & Environment")
    OneUiCardGroup {
        val brightnessText = runtime.screenBrightnessPercent?.let { pct ->
            "Current display brightness: ${pct.roundToInt()}% · Lamp output: ${(runtime.adaptiveIntensity * 100f).roundToInt()}%"
        } ?: "Brightest when display is dim; fades smoothly to 0% above cutoff"

        OneUiListRow(
            title = "Display Brightness Auto-Dim",
            summary = brightnessText,
            leadingIcon = painterResource(R.drawable.oui_quick_panel_icon_eye_comfort_shield),
            trailing = {
                OneUiSwitch(
                    checked = settings.displayBrightnessAutoDim,
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(displayBrightnessAutoDim = enabled) }
                    },
                )
            },
        )

        if (settings.displayBrightnessAutoDim) {
            OneUiSliderRow(
                title = "Display Brightness Cutoff",
                valueLabel = "${settings.displayBrightnessCutoffPercent.roundToInt()}%",
                summary = "Lamp peaks at 0% brightness and turns completely off above this level",
                value = settings.displayBrightnessCutoffPercent,
                valueRange = 10f..80f,
                onValueChange = { v ->
                    onUpdateSettings { it.copy(displayBrightnessCutoffPercent = v.roundToInt().toFloat()) }
                },
            )
        }

        val luxReadout = runtime.currentLux?.let { "Current ambient: %.1f lux (smoothly dims to 0 at threshold)".format(it) }
            ?: "Peaks in dark rooms and dims smoothly to 0 when well lit"

        OneUiListRow(
            title = "Ambient Light Auto-Dim",
            summary = luxReadout,
            leadingIcon = painterResource(R.drawable.oui_quick_panel_icon_blue_light_filter),
            trailing = {
                OneUiSwitch(
                    checked = settings.ambientLightGateEnabled,
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(ambientLightGateEnabled = enabled) }
                    },
                )
            },
        )

        if (settings.ambientLightGateEnabled) {
            OneUiSliderRow(
                title = "Ambient Cutoff",
                valueLabel = "${settings.ambientLuxThreshold.roundToInt()} lux",
                summary = "Full peak light at 0 lux, fading smoothly to 0% at this lux level",
                value = settings.ambientLuxThreshold,
                valueRange = 1f..200f,
                onValueChange = { v ->
                    onUpdateSettings { it.copy(ambientLuxThreshold = v.roundToInt().toFloat()) }
                },
            )
        }

        OneUiListRow(
            title = "Fallback: Boost Screen Brightness",
            summary = "Off by default. Sets overlay window screenBrightness=1.0f ONLY if One UI restricts HDR headroom on accessibility overlays (increases full-screen brightness).",
            leadingIcon = painterResource(R.drawable.oui_tw_ic_ab_setting_mtrl),
            showDivider = false,
            trailing = {
                OneUiSwitch(
                    checked = settings.allowScreenBrightnessFallback,
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(allowScreenBrightnessFallback = enabled) }
                    },
                )
            },
        )
    }
}

@Composable
private fun UpdatesSection(
    updateState: UpdateUiState,
    onCheckForUpdates: () -> Unit,
    onDownloadUpdate: (GitHubReleaseInfo) -> Unit,
    onInstallUpdate: (File) -> Unit,
) {
    val c = OneUi.colors
    OneUiSectionLabel("App Updates")
    OneUiCardGroup {
        val statusText = when (updateState) {
            is UpdateUiState.Idle -> "Installed: v${BuildConfig.VERSION_NAME} · GitHub (${GitHubUpdateManager.REPO_OWNER}/${GitHubUpdateManager.REPO_NAME})"
            is UpdateUiState.Checking -> "Checking GitHub Releases…"
            is UpdateUiState.UpToDate -> "Up to date (v${updateState.currentVersion})"
            is UpdateUiState.UpdateAvailable -> "New release ${updateState.release.tagName} available"
            is UpdateUiState.Downloading -> "Downloading ${updateState.release.tagName}… ${updateState.progressPercent}%"
            is UpdateUiState.ReadyToInstall -> "${updateState.release.tagName} downloaded and ready to install"
            is UpdateUiState.Error -> "Check failed: ${updateState.message}"
        }
        val statusColor = when (updateState) {
            is UpdateUiState.UpdateAvailable, is UpdateUiState.ReadyToInstall -> c.positive
            is UpdateUiState.Error -> c.negative
            else -> c.onSurfaceVariant
        }

        OneUiListRow(
            title = "GitHub Releases",
            value = statusText,
            valueColor = statusColor,
            leadingIcon = painterResource(R.drawable.oui_tw_ic_ab_setting_mtrl),
            showDivider = false,
            trailing = {
                when (updateState) {
                    is UpdateUiState.Checking -> OneUiCapsuleButton(
                        text = "Checking…",
                        enabled = false,
                        onClick = {},
                    )
                    is UpdateUiState.Downloading -> OneUiCapsuleButton(
                        text = "${updateState.progressPercent}%",
                        enabled = false,
                        onClick = {},
                    )
                    is UpdateUiState.UpdateAvailable -> OneUiCapsuleButton(
                        text = "Update",
                        onClick = { onDownloadUpdate(updateState.release) },
                    )
                    is UpdateUiState.ReadyToInstall -> OneUiCapsuleButton(
                        text = "Install",
                        onClick = { onInstallUpdate(updateState.apkFile) },
                    )
                    else -> OneUiCapsuleButton(
                        text = "Check",
                        onClick = onCheckForUpdates,
                    )
                }
            },
        )
    }
}

@Composable
private fun StatusDot(active: Boolean) {
    val c = OneUi.colors
    Box(
        modifier = Modifier
            .size(10.dp)
            .clip(CircleShape)
            .background(if (active) c.positive else c.surfaceContainerHigh),
    )
}
