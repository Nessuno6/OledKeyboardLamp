package com.oneui.oledkeyboardlamp.service

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Rect
import android.service.quicksettings.TileService
import android.util.Log
import android.util.TypedValue
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import com.oneui.oledkeyboardlamp.data.LampRepository
import com.oneui.oledkeyboardlamp.hardware.AmbientLightMonitor
import com.oneui.oledkeyboardlamp.hardware.DisplayBrightnessMonitor
import com.oneui.oledkeyboardlamp.hardware.PhysicalKeyboardMonitor
import com.oneui.oledkeyboardlamp.overlay.HdrLampOverlayController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * AccessibilityService that monitors:
 * 1. Physical keyboard connection ([PhysicalKeyboardMonitor])
 * 2. Focused editable text field ([AccessibilityNodeInfo.isEditable] / EditText)
 * 3. One UI physical keyboard suggestion toolbar visibility ([AccessibilityWindowInfo.TYPE_INPUT_METHOD])
 * 4. Optional ambient light sensor threshold ([AmbientLightMonitor])
 *
 * When all conditions hold (or when "Show Test Bar" is active), attaches a touch-passthrough
 * Ultra HDR Gainmap overlay over ONLY the bottom toolbar strip.
 */
class KeyboardLampAccessibilityService : AccessibilityService() {

    private var serviceScope: CoroutineScope? = null
    private lateinit var overlayController: HdrLampOverlayController
    private lateinit var keyboardMonitor: PhysicalKeyboardMonitor
    private lateinit var ambientLightMonitor: AmbientLightMonitor
    private lateinit var displayBrightnessMonitor: DisplayBrightnessMonitor

    private var physicalKeyboardConnected = false
    private var physicalKeyboardName: String? = null
    private var editableFieldFocused = false
    private var imeToolbarVisible = false
    private var imeToolbarBounds: Rect? = null
    private var currentLux: Float? = null
    private var currentScreenBrightnessPercent: Float? = null
    private var screenInteractive = true
    private var maxDisplayHeadroom = 16.0f
    private var displayHdrSupported = true

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    screenInteractive = false
                    evaluateAndSyncOverlay()
                }
                Intent.ACTION_SCREEN_ON -> {
                    screenInteractive = true
                    inspectWindowsAndFocus(eventSource = null)
                    evaluateAndSyncOverlay()
                }
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        LampRepository.init(this)

        overlayController = HdrLampOverlayController(this)
        val hdrCaps = overlayController.queryDisplayHdrCapabilities()
        displayHdrSupported = hdrCaps.isHdrSupported
        maxDisplayHeadroom = hdrCaps.maxHdrHeadroom

        keyboardMonitor = PhysicalKeyboardMonitor(this) { connected, name ->
            physicalKeyboardConnected = connected
            physicalKeyboardName = name
            evaluateAndSyncOverlay()
        }

        ambientLightMonitor = AmbientLightMonitor(this) { lux ->
            currentLux = lux
            evaluateAndSyncOverlay()
        }

        displayBrightnessMonitor = DisplayBrightnessMonitor(this) { percent ->
            currentScreenBrightnessPercent = percent
            evaluateAndSyncOverlay()
        }

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        registerReceiver(screenReceiver, filter, Context.RECEIVER_NOT_EXPORTED)

        LampRepository.updateRuntimeState {
            it.copy(
                accessibilityEnabled = true,
                serviceConnected = true,
                displayHdrSupported = displayHdrSupported,
                maxDisplayHdrHeadroom = maxDisplayHeadroom,
            )
        }

        keyboardMonitor.start()
        displayBrightnessMonitor.start()

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        serviceScope = scope
        scope.launch {
            LampRepository.settings.collect { settings ->
                ambientLightMonitor.setEnabled(settings.ambientLightGateEnabled)
                if (!settings.ambientLightGateEnabled) {
                    currentLux = null
                }
                evaluateAndSyncOverlay()
            }
        }

        inspectWindowsAndFocus(eventSource = null)
        evaluateAndSyncOverlay()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        when (event.eventType) {
            AccessibilityEvent.TYPE_VIEW_FOCUSED,
            AccessibilityEvent.TYPE_VIEW_CLICKED,
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            -> {
                inspectWindowsAndFocus(eventSource = event.source)
                evaluateAndSyncOverlay()
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val (connected, name) = keyboardMonitor.inspectNow()
        physicalKeyboardConnected = connected
        physicalKeyboardName = name
        inspectWindowsAndFocus(eventSource = null)
        evaluateAndSyncOverlay()
    }

    override fun onInterrupt() {
        overlayController.hide()
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(screenReceiver) }
        serviceScope?.cancel()
        serviceScope = null
        if (::keyboardMonitor.isInitialized) keyboardMonitor.stop()
        if (::ambientLightMonitor.isInitialized) ambientLightMonitor.stop()
        if (::displayBrightnessMonitor.isInitialized) displayBrightnessMonitor.stop()
        if (::overlayController.isInitialized) overlayController.release()

        LampRepository.updateRuntimeState {
            it.copy(
                serviceConnected = false,
                overlayActive = false,
                appliedHdrHeadroom = 1.0f,
            )
        }
        requestTileRefresh()
        super.onDestroy()
    }

    private fun inspectWindowsAndFocus(eventSource: AccessibilityNodeInfo?) {
        // 1. Inspect interactive windows for the One UI physical keyboard suggestion toolbar.
        val windowManager = getSystemService(WindowManager::class.java)
        val screenHeight = windowManager.currentWindowMetrics.bounds.height()
        val minToolbarPx = dpToPx(20f)
        val maxToolbarPx = dpToPx(140f)

        var foundImeBounds: Rect? = null
        val interactiveWindows = runCatching { windows }.getOrDefault(emptyList())
        for (window in interactiveWindows) {
            if (window.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD) {
                val rect = Rect()
                window.getBoundsInScreen(rect)
                val isNonEmpty = !rect.isEmpty && rect.height() >= minToolbarPx
                val isAnchoredNearBottom = rect.bottom >= (screenHeight * 0.72f).toInt()
                val isCompactPhysicalKeyboardBar = rect.height() <= maxToolbarPx
                if (isNonEmpty && isAnchoredNearBottom && isCompactPhysicalKeyboardBar) {
                    foundImeBounds = rect
                    break
                }
            }
        }

        imeToolbarBounds = foundImeBounds
        imeToolbarVisible = foundImeBounds != null

        // 2. Check whether an editable text field holds input focus across all interactive windows
        // (using service.findFocus avoids PiP / overlay windows stealing rootInActiveWindow).
        val globalFocus = runCatching { findFocus(AccessibilityNodeInfo.FOCUS_INPUT) }.getOrNull()
        val activeFocus = runCatching { rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) }.getOrNull()
        val nodeEditable = isEditableNode(globalFocus) || isEditableNode(activeFocus) || isEditableNode(eventSource)

        // Custom editors (e.g., Samsung Notes, WebViews, Compose canvases) may not flag isEditable=true,
        // but Android only displays the compact TYPE_INPUT_METHOD toolbar when an IME target is active.
        editableFieldFocused = nodeEditable || imeToolbarVisible
    }

    private fun isEditableNode(node: AccessibilityNodeInfo?): Boolean {
        if (node == null) return false
        if (node.isEditable) return true
        val className = node.className?.toString().orEmpty()
        return className == "android.widget.EditText" ||
            className.endsWith(".EditText") ||
            className.contains("AutoCompleteTextView", ignoreCase = true)
    }

    private fun evaluateAndSyncOverlay() {
        if (!::overlayController.isInitialized) return

        val settings = LampRepository.settings.value
        val lux = currentLux
        val brightnessPct = currentScreenBrightnessPercent

        // Smooth ambient dimming: 1.0 in pitch dark -> smoothly fades to 0.0 at threshold.
        val ambientFactor = if (settings.ambientLightGateEnabled && lux != null) {
            val threshold = settings.ambientLuxThreshold.coerceAtLeast(1f)
            ((threshold - lux) / threshold).coerceIn(0f, 1f)
        } else {
            1.0f
        }
        val ambientPassed = ambientFactor > 0.01f

        // Smooth display-brightness dimming: 1.0 at 0% brightness -> smoothly fades to 0.0 at cutoff (default 30%).
        val brightnessFactor = if (settings.displayBrightnessAutoDim && brightnessPct != null) {
            val cutoff = settings.displayBrightnessCutoffPercent.coerceAtLeast(1f)
            ((cutoff - brightnessPct) / cutoff).coerceIn(0f, 1f)
        } else {
            1.0f
        }
        val brightnessPassed = brightnessFactor > 0.01f

        val adaptiveIntensity = (ambientFactor * brightnessFactor).coerceIn(0f, 1f)

        // When dynamic IME bounds are disabled by the user, allow manual bar alignment fallback
        // while a physical keyboard is connected and an editable field is focused.
        val imeConditionMet = if (settings.useDynamicImeBounds) {
            imeToolbarVisible
        } else {
            imeToolbarVisible || editableFieldFocused
        }

        val shouldShowAuto = screenInteractive &&
            settings.lampEnabled &&
            physicalKeyboardConnected &&
            editableFieldFocused &&
            imeConditionMet &&
            adaptiveIntensity > 0.01f

        val shouldShow = screenInteractive && (settings.showTestBar || shouldShowAuto)
        val effectiveIntensity = if (settings.showTestBar) 1.0f else adaptiveIntensity

        val appliedHeadroom = if (shouldShow) {
            overlayController.showOrUpdate(
                settings = settings,
                imeBoundsPx = imeToolbarBounds,
                maxDisplayHeadroom = maxDisplayHeadroom,
                adaptiveIntensity = effectiveIntensity,
            )
        } else {
            overlayController.hide()
            1.0f
        }

        val previousActive = LampRepository.runtimeState.value.overlayActive
        if (previousActive != shouldShow) {
            Log.d(
                "OledKeyboardLamp",
                "overlay=$shouldShow kb=$physicalKeyboardConnected edit=$editableFieldFocused ime=$imeToolbarVisible bounds=$imeToolbarBounds br=$brightnessPct lux=$lux intensity=$effectiveIntensity hdr=$appliedHeadroom",
            )
        }
        LampRepository.updateRuntimeState {
            it.copy(
                accessibilityEnabled = true,
                serviceConnected = true,
                physicalKeyboardConnected = physicalKeyboardConnected,
                keyboardName = physicalKeyboardName,
                editableFieldFocused = editableFieldFocused,
                imeToolbarVisible = imeToolbarVisible,
                imeBoundsPx = imeToolbarBounds?.let { bounds -> Rect(bounds) },
                overlayActive = shouldShow,
                screenBrightnessPercent = brightnessPct,
                currentLux = lux,
                ambientGatePassed = ambientPassed,
                brightnessGatePassed = brightnessPassed,
                adaptiveIntensity = adaptiveIntensity,
                displayHdrSupported = displayHdrSupported,
                maxDisplayHdrHeadroom = maxDisplayHeadroom,
                appliedHdrHeadroom = appliedHeadroom,
            )
        }

        if (previousActive != shouldShow) {
            requestTileRefresh()
        }
    }

    private fun requestTileRefresh() {
        runCatching {
            TileService.requestListeningState(
                this,
                ComponentName(this, KeyboardLampTileService::class.java),
            )
        }
    }

    private fun dpToPx(dp: Float): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp,
            resources.displayMetrics,
        ).toInt()
    }
}
