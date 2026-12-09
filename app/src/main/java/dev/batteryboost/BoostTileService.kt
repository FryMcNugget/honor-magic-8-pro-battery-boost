package dev.batteryboost

import android.app.PendingIntent
import android.content.Intent
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

class BoostTileService : TileService() {

    override fun onStartListening() {
        update()
    }

    override fun onClick() {
        if (isLocked) unlockAndRun { toggle() } else toggle()
    }

    private fun toggle() {
        if (!HonorPower.canWriteSecure(this) || !HonorPower.enableSwitcher(this)) {
            open(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        }
        val turnOn = !Boost.isOn(this)
        qsTile?.apply {
            state = if (turnOn) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            subtitle = "Switching…"
            updateTile()
        }
        if (Boost.begin(this, turnOn)) open(HonorPower.batteryPageIntent()) else update()
    }

    private fun open(intent: Intent) {
        val pending = PendingIntent.getActivity(
            this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        startActivityAndCollapse(pending)
    }

    private fun update() {
        val tile = qsTile ?: return
        tile.state = if (Boost.isOn(this)) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.subtitle = Boost.summary(this)
        tile.updateTile()
    }
}
