package dev.batteryboost

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings

object HonorPower {
    const val SYSTEM_MANAGER = "com.hihonor.systemmanager"

    // Honor's power manager mirrors the selected mode here; writing it changes only the label.
    private const val MODE_KEY = "SmartModeStatus"
    const val MODE_BALANCED = 1
    const val MODE_POWER_SAVING = 4
    const val MODE_PERFORMANCE = 5

    // Honor's power manager observes this key and engages charge separation itself.
    private const val BYPASS_KEY = "charge_separation_all_scenarios_switch"

    fun mode(context: Context): Int =
        Settings.System.getInt(context.contentResolver, MODE_KEY, MODE_BALANCED)

    fun modeName(mode: Int): String = when (mode) {
        MODE_BALANCED -> "Balanced"
        MODE_POWER_SAVING -> "Power saving"
        MODE_PERFORMANCE -> "Performance"
        else -> "Mode $mode"
    }

    fun bypassOn(context: Context): Boolean =
        Settings.Secure.getInt(context.contentResolver, BYPASS_KEY, 0) == 1

    fun setBypass(context: Context, on: Boolean): Boolean = try {
        Settings.Secure.putInt(context.contentResolver, BYPASS_KEY, if (on) 1 else 0)
    } catch (e: SecurityException) {
        false
    }

    fun canWriteSecure(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    fun batteryPageIntent(): Intent =
        Intent(Intent.ACTION_POWER_USAGE_SUMMARY)
            .addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK or
                    Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
            )

    private fun switcherId(context: Context): String =
        ComponentName(context, ModeSwitchService::class.java).flattenToString()

    fun switcherEnabled(context: Context): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val id = switcherId(context)
        return enabled.split(':').any { it.equals(id, ignoreCase = true) }
    }

    fun enableSwitcher(context: Context): Boolean {
        if (switcherEnabled(context)) return true
        if (!canWriteSecure(context)) return false
        val resolver = context.contentResolver
        val current = Settings.Secure.getString(resolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?.takeIf { it.isNotBlank() }
        val updated = listOfNotNull(current, switcherId(context)).joinToString(":")
        return try {
            Settings.Secure.putString(resolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, updated) &&
                Settings.Secure.putInt(resolver, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
        } catch (e: SecurityException) {
            false
        }
    }
}
