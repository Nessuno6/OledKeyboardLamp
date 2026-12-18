package com.oneui.oledkeyboardlamp.service

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.oneui.oledkeyboardlamp.R
import com.oneui.oledkeyboardlamp.data.LampRepository

/**
 * Quick Settings Tile to manually enable or disable the OLED Keyboard Lamp.
 */
class KeyboardLampTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        LampRepository.init(this)
        syncTileUi()
    }

    override fun onClick() {
        super.onClick()
        LampRepository.init(this)

        val serviceEnabled = LampRepository.refreshAccessibilityEnabled(this)
        if (!serviceEnabled) {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val pendingIntent = PendingIntent.getActivity(
                this,
                0,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            startActivityAndCollapse(pendingIntent)
            return
        }

        LampRepository.updateSettings { current ->
            val nextEnabled = !current.lampEnabled
            current.copy(
                lampEnabled = nextEnabled,
                showTestBar = if (!nextEnabled) false else current.showTestBar,
            )
        }
        syncTileUi()
    }

    private fun syncTileUi() {
        val tile = qsTile ?: return
        val serviceEnabled = LampRepository.refreshAccessibilityEnabled(this)
        val settings = LampRepository.settings.value
        val runtime = LampRepository.runtimeState.value

        when {
            !serviceEnabled -> {
                tile.state = Tile.STATE_UNAVAILABLE
                tile.subtitle = "Enable service"
                tile.icon = Icon.createWithResource(this, R.drawable.oui_fg_flash_off)
            }
            settings.lampEnabled -> {
                tile.state = Tile.STATE_ACTIVE
                tile.subtitle = if (runtime.overlayActive) {
                    "HDR %.1fx".format(runtime.appliedHdrHeadroom)
                } else {
                    "Armed"
                }
                tile.icon = Icon.createWithResource(this, R.drawable.oui_fg_flash_on)
            }
            else -> {
                tile.state = Tile.STATE_INACTIVE
                tile.subtitle = "Off"
                tile.icon = Icon.createWithResource(this, R.drawable.oui_fg_flash_off)
            }
        }
        tile.updateTile()
    }
}
