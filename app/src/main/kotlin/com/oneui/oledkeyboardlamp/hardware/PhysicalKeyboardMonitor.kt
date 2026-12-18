package com.oneui.oledkeyboardlamp.hardware

import android.content.Context
import android.content.res.Configuration
import android.hardware.input.InputManager
import android.os.Handler
import android.os.Looper
import android.view.InputDevice

/**
 * Tracks whether a physical hardware keyboard is connected using [InputManager]
 * and cross-checks [Configuration.KEYBOARD_QWERTY].
 */
class PhysicalKeyboardMonitor(
    private val context: Context,
    private val onStateChanged: (connected: Boolean, deviceName: String?) -> Unit,
) {
    private val inputManager: InputManager =
        context.getSystemService(InputManager::class.java)

    private var registered = false

    private val listener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) = dispatchCurrentState()
        override fun onInputDeviceRemoved(deviceId: Int) = dispatchCurrentState()
        override fun onInputDeviceChanged(deviceId: Int) = dispatchCurrentState()
    }

    fun start() {
        if (!registered) {
            inputManager.registerInputDeviceListener(listener, Handler(Looper.getMainLooper()))
            registered = true
        }
        dispatchCurrentState()
    }

    fun stop() {
        if (registered) {
            inputManager.unregisterInputDeviceListener(listener)
            registered = false
        }
    }

    fun inspectNow(): Pair<Boolean, String?> {
        val hardwareKeyboard = inputManager.inputDeviceIds
            .asSequence()
            .mapNotNull { id -> InputDevice.getDevice(id) }
            .firstOrNull { device ->
                !device.isVirtual &&
                    device.isEnabled &&
                    device.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC &&
                    (device.sources and InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD
            }

        if (hardwareKeyboard != null) {
            return true to hardwareKeyboard.name
        }

        val config = context.resources.configuration
        val configQwerty = config.keyboard == Configuration.KEYBOARD_QWERTY &&
            config.hardKeyboardHidden == Configuration.HARDKEYBOARDHIDDEN_NO
        return if (configQwerty) {
            true to "Hardware Keyboard"
        } else {
            false to null
        }
    }

    private fun dispatchCurrentState() {
        val (connected, name) = inspectNow()
        onStateChanged(connected, name)
    }
}
