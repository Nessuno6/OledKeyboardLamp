package com.oneui.oledkeyboardlamp.hardware

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager

/**
 * Optional ambient light gate using [Sensor.TYPE_LIGHT].
 * Only registers the sensor listener when the gate is enabled to avoid background battery drain.
 */
class AmbientLightMonitor(
    context: Context,
    private val onLuxChanged: (Float) -> Unit,
) {
    private val sensorManager: SensorManager =
        context.getSystemService(SensorManager::class.java)

    private val lightSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT)
    private var active = false

    val isSensorAvailable: Boolean
        get() = lightSensor != null

    private val listener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val lux = event.values.firstOrNull() ?: return
            onLuxChanged(lux)
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    fun setEnabled(enabled: Boolean) {
        if (enabled == active) return
        if (enabled && lightSensor != null) {
            sensorManager.registerListener(listener, lightSensor, SensorManager.SENSOR_DELAY_NORMAL)
            active = true
        } else {
            stop()
        }
    }

    fun stop() {
        if (active) {
            sensorManager.unregisterListener(listener)
            active = false
        }
    }
}
