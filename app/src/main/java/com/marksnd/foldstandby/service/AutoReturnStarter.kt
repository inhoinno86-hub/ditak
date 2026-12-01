package com.marksnd.foldstandby.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Starts the charging watcher again after a reboot or an app update, so the clock keeps opening on charge without
 * the user opening the app first. Does nothing until overlay and notification access are granted.
 */
class AutoReturnStarter : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action in ACTIONS) ChargingAutoReturnService.startIfReady(context)
    }

    companion object {
        val ACTIONS = setOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED)
    }
}
