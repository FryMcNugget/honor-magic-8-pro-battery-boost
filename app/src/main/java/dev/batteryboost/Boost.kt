package dev.batteryboost

import android.content.ComponentName
import android.content.Context
import android.os.SystemClock
import android.service.quicksettings.TileService

object Boost {
    data class Request(val mode: Int, val deadline: Long)

    @Volatile
    var pending: Request? = null
        private set

    private const val TIMEOUT_MS = 8_000L
    private const val PREFS = "boost"
    private const val KEY_LAST_FAILURE = "last_failure"

    fun isOn(context: Context): Boolean =
        HonorPower.mode(context) == HonorPower.MODE_PERFORMANCE || HonorPower.bypassOn(context)

    fun summary(context: Context): String {
        val mode = HonorPower.mode(context)
        val bypass = HonorPower.bypassOn(context)
        return when {
            mode == HonorPower.MODE_PERFORMANCE && bypass -> "Performance + bypass"
            mode == HonorPower.MODE_PERFORMANCE -> "Performance"
            bypass -> "Bypass only"
            else -> HonorPower.modeName(mode)
        }
    }

    /** Sets bypass now and returns true when Honor's battery page must be opened to change the mode. */
    fun begin(context: Context, on: Boolean): Boolean {
        HonorPower.setBypass(context, on)
        val target = if (on) HonorPower.MODE_PERFORMANCE else HonorPower.MODE_BALANCED
        if (HonorPower.mode(context) == target) {
            pending = null
            refreshTile(context)
            return false
        }
        pending = Request(target, SystemClock.uptimeMillis() + TIMEOUT_MS)
        return true
    }

    fun clear() {
        pending = null
    }

    fun recordFailure(context: Context, report: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_LAST_FAILURE, report).apply()
    }

    fun lastFailure(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_LAST_FAILURE, null)

    fun clearFailure(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY_LAST_FAILURE).apply()
    }

    fun refreshTile(context: Context) {
        TileService.requestListeningState(context, ComponentName(context, BoostTileService::class.java))
    }
}
