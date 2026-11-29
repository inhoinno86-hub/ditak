package com.marksnd.foldstandby.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import androidx.core.content.ContextCompat
import com.marksnd.foldstandby.MainActivity
import com.marksnd.foldstandby.R

/** Activity, Dream and auto-return share this pause. Entry points call it on the main thread. */
internal object ChargingPause {
    private var observing = false
    private object DisconnectReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_POWER_DISCONNECTED) resume(context)
        }
    }

    fun isPaused(context: Context): Boolean {
        if (!SettingsStore(context).chargingPaused) return false
        observeDisconnect(context)
        if (externalPowerConnected(context) == false) {
            resume(context)
            return false
        }
        return true
    }

    fun pause(context: Context): Boolean {
        if (externalPowerConnected(context) != true) return false
        observeDisconnect(context)
        SettingsStore(context).update { putBoolean(SettingsStore.CHARGING_PAUSED, true) }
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
        SettingsStore(context).update { remove(SettingsStore.CHARGING_PAUSED) }
        if (observing) {
            context.applicationContext.unregisterReceiver(DisconnectReceiver)
            observing = false
        }
    }

    private fun observeDisconnect(context: Context) {
        if (observing) return
        ContextCompat.registerReceiver(
            context.applicationContext, DisconnectReceiver, IntentFilter(Intent.ACTION_POWER_DISCONNECTED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        observing = true
    }
}
