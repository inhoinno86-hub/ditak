package com.marksnd.foldstandby.service

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSettings

/** 재부팅·업데이트 뒤 다시 감시를 시작한다. 권한이 없으면 아무것도 하지 않는다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[36])
class AutoReturnStarterTest {
    private lateinit var context: Context
    @Before fun setup() {
        context = ApplicationProvider.getApplicationContext()
        ShadowSettings.setCanDrawOverlays(false)
    }
    private fun receive(action: String) = AutoReturnStarter().onReceive(context, Intent(action))
    private fun started() = shadowOf(context as Application).nextStartedService

    @Test fun bootAndUpdateStartTheWatcherOnlyWithPermissions() {
        receive(Intent.ACTION_BOOT_COMPLETED)
        assertNull(started())
        ShadowSettings.setCanDrawOverlays(true)
        shadowOf(context as Application).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        shadowOf(context.getSystemService(NotificationManager::class.java)).setNotificationsEnabled(true)
        receive(Intent.ACTION_BOOT_COMPLETED)
        assertEquals(ChargingAutoReturnService::class.java.name, started()!!.component!!.className)
        receive(Intent.ACTION_MY_PACKAGE_REPLACED)
        assertEquals(ChargingAutoReturnService::class.java.name, started()!!.component!!.className)
        receive(Intent.ACTION_POWER_CONNECTED)
        assertNull(started())
    }

    @Test fun manifestDeclaresTheReceiverForBootAndUpdate() {
        val pm = context.packageManager
        for (action in AutoReturnStarter.ACTIONS) {
            val found = pm.queryBroadcastReceivers(Intent(action).setPackage(context.packageName), 0)
            assertTrue(action, found.any { it.activityInfo.name == AutoReturnStarter::class.java.name })
        }
    }
}
