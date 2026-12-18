package com.oneui.oledkeyboardlamp.data

import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.provider.Settings
import com.oneui.oledkeyboardlamp.service.KeyboardLampAccessibilityService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

object LampRepository {
    private const val PREFS_NAME = "oled_keyboard_lamp_prefs"

    private const val KEY_LAMP_ENABLED = "lamp_enabled"
    private const val KEY_HDR_HEADROOM = "hdr_headroom"
    private const val KEY_OPACITY = "opacity"
    private const val KEY_TRANSPARENCY_MODE = "transparency_mode"
    private const val KEY_BAR_HEIGHT_DP = "bar_height_dp"
    private const val KEY_BOTTOM_MARGIN_DP = "bottom_margin_dp"
    private const val KEY_USE_DYNAMIC_IME_BOUNDS = "use_dynamic_ime_bounds"
    private const val KEY_WARM_WHITE = "warm_white"
    private const val KEY_SHOW_TEST_BAR = "show_test_bar"
    private const val KEY_BRIGHTNESS_AUTO_DIM = "brightness_auto_dim"
    private const val KEY_BRIGHTNESS_CUTOFF = "brightness_cutoff"
    private const val KEY_AMBIENT_GATE_ENABLED = "ambient_gate_enabled"
    private const val KEY_AMBIENT_LUX_THRESHOLD = "ambient_lux_threshold"
    private const val KEY_BRIGHTNESS_FALLBACK = "brightness_fallback"

    @Volatile
    private var prefs: SharedPreferences? = null

    private val _settings = MutableStateFlow(LampSettings())
    val settings: StateFlow<LampSettings> = _settings.asStateFlow()

    private val _runtimeState = MutableStateFlow(LampRuntimeState())
    val runtimeState: StateFlow<LampRuntimeState> = _runtimeState.asStateFlow()

    fun init(context: Context) {
        if (prefs != null) {
            refreshAccessibilityEnabled(context)
            return
        }
        synchronized(this) {
            if (prefs == null) {
                val p = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                prefs = p
                val modeName = p.getString(KEY_TRANSPARENCY_MODE, LampTransparencyMode.TRANSLUCENT.name)
                val parsedMode = runCatching {
                    LampTransparencyMode.valueOf(modeName ?: LampTransparencyMode.TRANSLUCENT.name)
                }.getOrDefault(LampTransparencyMode.TRANSLUCENT)
                _settings.value = LampSettings(
                    lampEnabled = p.getBoolean(KEY_LAMP_ENABLED, true),
                    hdrHeadroom = p.getFloat(KEY_HDR_HEADROOM, 10.0f).coerceIn(1.0f, 16.0f),
                    opacity = p.getFloat(KEY_OPACITY, 0.55f).coerceIn(0.10f, 1.0f),
                    transparencyMode = parsedMode,
                    barHeightDp = p.getFloat(KEY_BAR_HEIGHT_DP, 44f).coerceIn(24f, 96f),
                    bottomMarginDp = p.getFloat(KEY_BOTTOM_MARGIN_DP, 24f).coerceIn(0f, 64f),
                    useDynamicImeBounds = p.getBoolean(KEY_USE_DYNAMIC_IME_BOUNDS, true),
                    warmWhite = p.getBoolean(KEY_WARM_WHITE, true),
                    showTestBar = p.getBoolean(KEY_SHOW_TEST_BAR, false),
                    displayBrightnessAutoDim = p.getBoolean(KEY_BRIGHTNESS_AUTO_DIM, true),
                    displayBrightnessCutoffPercent = p.getFloat(KEY_BRIGHTNESS_CUTOFF, 30f).coerceIn(10f, 80f),
                    ambientLightGateEnabled = p.getBoolean(KEY_AMBIENT_GATE_ENABLED, true),
                    ambientLuxThreshold = p.getFloat(KEY_AMBIENT_LUX_THRESHOLD, 25f).coerceIn(1f, 200f),
                    allowScreenBrightnessFallback = p.getBoolean(KEY_BRIGHTNESS_FALLBACK, false),
                )
            }
        }
        refreshAccessibilityEnabled(context)
    }

    fun updateSettings(transform: (LampSettings) -> LampSettings) {
        val updated = transform(_settings.value)
        _settings.value = updated
        prefs?.edit()?.apply {
            putBoolean(KEY_LAMP_ENABLED, updated.lampEnabled)
            putFloat(KEY_HDR_HEADROOM, updated.hdrHeadroom)
            putFloat(KEY_OPACITY, updated.opacity)
            putString(KEY_TRANSPARENCY_MODE, updated.transparencyMode.name)
            putFloat(KEY_BAR_HEIGHT_DP, updated.barHeightDp)
            putFloat(KEY_BOTTOM_MARGIN_DP, updated.bottomMarginDp)
            putBoolean(KEY_USE_DYNAMIC_IME_BOUNDS, updated.useDynamicImeBounds)
            putBoolean(KEY_WARM_WHITE, updated.warmWhite)
            putBoolean(KEY_SHOW_TEST_BAR, updated.showTestBar)
            putBoolean(KEY_BRIGHTNESS_AUTO_DIM, updated.displayBrightnessAutoDim)
            putFloat(KEY_BRIGHTNESS_CUTOFF, updated.displayBrightnessCutoffPercent)
            putBoolean(KEY_AMBIENT_GATE_ENABLED, updated.ambientLightGateEnabled)
            putFloat(KEY_AMBIENT_LUX_THRESHOLD, updated.ambientLuxThreshold)
            putBoolean(KEY_BRIGHTNESS_FALLBACK, updated.allowScreenBrightnessFallback)
            apply()
        }
    }

    fun updateRuntimeState(transform: (LampRuntimeState) -> LampRuntimeState) {
        _runtimeState.update(transform)
    }

    fun refreshAccessibilityEnabled(context: Context): Boolean {
        val enabled = isAccessibilityServiceEnabled(context)
        _runtimeState.update { it.copy(accessibilityEnabled = enabled) }
        return enabled
    }

    fun isAccessibilityServiceEnabled(context: Context): Boolean {
        val expectedComponent = ComponentName(context, KeyboardLampAccessibilityService::class.java)
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        ) ?: return false

        return enabledServices
            .split(':')
            .mapNotNull { ComponentName.unflattenFromString(it) }
            .any { it == expectedComponent }
    }
}
