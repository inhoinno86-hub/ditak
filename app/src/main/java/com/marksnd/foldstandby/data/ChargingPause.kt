package com.marksnd.foldstandby.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.os.BatteryManager
import android.os.SystemClock
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.marksnd.foldstandby.MainActivity
import com.marksnd.foldstandby.R

/**
 * Activity, Dream and auto-return share this pause. Entry points call it on the main thread.
 *
 * The pause lasts for one charging session. Unplugging is normally seen by [DisconnectReceiver] or the
 * paused-charge monitor service, but neither runs while the process is gone (reboot, Samsung background
 * limits). So the pause also stores which session it belongs to, and any check from a later session lifts it:
 * a different boot, or a different power source than the one that was charging when it was paused.
 */
internal object ChargingPause {
    /** The application context the disconnect receiver is registered on, if any. */
    private var observing: Context? = null
    private object DisconnectReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_POWER_DISCONNECTED) resume(context)
        }
    }

    fun isPaused(context: Context): Boolean {
        val store = SettingsStore(context)
        if (!store.chargingPaused) return false
        if (!sameSession(context, store)) {
            resume(context)
            return false
        }
        observeDisconnect(context)
        if (externalPowerConnected(context) == false) {
            resume(context)
            return false
        }
        return true
    }

    fun pause(context: Context): Boolean {
        val source = powerSource(context)
        if (source == null || source == 0) return false
        observeDisconnect(context)
        SettingsStore(context).update {
            putBoolean(SettingsStore.CHARGING_PAUSED, true)
            putInt(SettingsStore.CHARGING_PAUSED_BOOT, bootCount(context))
            putLong(SettingsStore.CHARGING_PAUSED_AT, SystemClock.elapsedRealtime())
            putInt(SettingsStore.CHARGING_PAUSED_SOURCE, source)
        }
        if (!isPaused(context)) return false
        // Settings remains reachable from the launcher while all clock launches are suppressed.
        val shortcuts = context.getSystemService(ShortcutManager::class.java) ?: return true
        val shortcut = ShortcutInfo.Builder(context, "ditak_settings")
            .setShortLabel(context.getString(R.string.setup_label))
            .setIntent(Intent(context, MainActivity::class.java).setAction(Intent.ACTION_VIEW))
            .build()
        runCatching { shortcuts.pushDynamicShortcut(shortcut) }
        return true
    }

    fun resume(context: Context) {
        SettingsStore(context).update {
            remove(SettingsStore.CHARGING_PAUSED)
            remove(SettingsStore.CHARGING_PAUSED_BOOT)
            remove(SettingsStore.CHARGING_PAUSED_AT)
            remove(SettingsStore.CHARGING_PAUSED_SOURCE)
        }
        observing?.let { runCatching { it.unregisterReceiver(DisconnectReceiver) } }
        observing = null
    }

    /**
     * Whether the saved pause still belongs to the charge that is going on now. A pause saved by an older
     * version carries no session, so it cannot be trusted and is treated as over.
     */
    private fun sameSession(context: Context, store: SettingsStore): Boolean {
        val session = store.chargingPauseSession ?: return false
        val boot = bootCount(context)
        if (session.boot >= 0 && boot >= 0 && session.boot != boot) return false
        // elapsedRealtime restarts at boot. Catches a reboot even if the boot count is unreadable.
        if (session.pausedAt > SystemClock.elapsedRealtime()) return false
        val source = powerSource(context)
        if (source != null && source != 0 && source != session.source) return false
        return true
    }

    /** Settings.Global.BOOT_COUNT is readable by apps since API 24. -1 if the device does not report it. */
    private fun bootCount(context: Context): Int =
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)

    /** BATTERY_PLUGGED_* of the sticky battery broadcast: 0 on battery, null if unknown. */
    private fun powerSource(context: Context): Int? =
        context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)

    private fun observeDisconnect(context: Context) {
        val app = context.applicationContext
        if (observing === app) return
        observing?.let { runCatching { it.unregisterReceiver(DisconnectReceiver) } }
        ContextCompat.registerReceiver(
            app, DisconnectReceiver, IntentFilter(Intent.ACTION_POWER_DISCONNECTED), ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        observing = app
    }
}

/** Which charge a pause was saved in. */
internal data class ChargingPauseSession(val boot: Int, val pausedAt: Long, val source: Int)
