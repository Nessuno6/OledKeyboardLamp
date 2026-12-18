package com.oneui.oledkeyboardlamp.data

import android.graphics.Rect

enum class LampTransparencyMode {
    TRANSLUCENT,
    CLEAR_CENTER,
    SOLID,
}

data class LampSettings(
    val lampEnabled: Boolean = true,
    val hdrHeadroom: Float = 10.0f,
    val opacity: Float = 0.55f,
    val transparencyMode: LampTransparencyMode = LampTransparencyMode.TRANSLUCENT,
    val barHeightDp: Float = 44f,
    val bottomMarginDp: Float = 24f,
    val useDynamicImeBounds: Boolean = true,
    val warmWhite: Boolean = true,
    val showTestBar: Boolean = false,
    val displayBrightnessAutoDim: Boolean = true,
    val displayBrightnessCutoffPercent: Float = 30f,
    val ambientLightGateEnabled: Boolean = true,
    val ambientLuxThreshold: Float = 25f,
    val allowScreenBrightnessFallback: Boolean = false,
)

data class LampRuntimeState(
    val accessibilityEnabled: Boolean = false,
    val serviceConnected: Boolean = false,
    val physicalKeyboardConnected: Boolean = false,
    val keyboardName: String? = null,
    val editableFieldFocused: Boolean = false,
    val imeToolbarVisible: Boolean = false,
    val imeBoundsPx: Rect? = null,
    val overlayActive: Boolean = false,
    val screenBrightnessPercent: Float? = null,
    val currentLux: Float? = null,
    val ambientGatePassed: Boolean = true,
    val brightnessGatePassed: Boolean = true,
    val adaptiveIntensity: Float = 1.0f,
    val displayHdrSupported: Boolean = true,
    val maxDisplayHdrHeadroom: Float = 16.0f,
    val appliedHdrHeadroom: Float = 1.0f,
)
