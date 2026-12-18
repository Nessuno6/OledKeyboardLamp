package com.oneui.oledkeyboardlamp.hardware

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings

/**
 * Observes the system display brightness ([Settings.System.SCREEN_BRIGHTNESS]) in real time
 * and reports it as a percentage in `0f..100f`.
 */
class DisplayBrightnessMonitor(
    private val context: Context,
    private val onBrightnessChanged: (percent: Float) -> Unit,
) {
    private val contentResolver = context.contentResolver
    private var registered = false

    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            onBrightnessChanged(readCurrentBrightnessPercent())
        }
    }

    fun start() {
        if (!registered) {
            contentResolver.registerContentObserver(
                Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS),
                false,
                observer,
            )
            registered = true
        }
        onBrightnessChanged(readCurrentBrightnessPercent())
    }

    fun stop() {
        if (registered) {
            contentResolver.unregisterContentObserver(observer)
            registered = false
        }
    }

    fun readCurrentBrightnessPercent(): Float {
        // Check float brightness first if populated by OEM, otherwise standard 0..255 integer scale.
        val floatStr = runCatching {
            Settings.System.getString(contentResolver, "screen_brightness_float")
        }.getOrNull()
        val floatVal = floatStr?.toFloatOrNull()
        if (floatVal != null && floatVal in 0f..1f) {
            return (floatVal * 100f).coerceIn(0f, 100f)
        }

        val raw = runCatching {
            Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
        }.getOrDefault(128)
        return ((raw / 255f) * 100f).coerceIn(0f, 100f)
    }
}
