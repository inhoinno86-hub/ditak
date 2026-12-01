package com.marksnd.foldstandby.service

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.BatteryManager
import android.os.Looper
import android.os.PowerManager
import androidx.test.core.app.ApplicationProvider
import com.marksnd.foldstandby.StandbyActivity
import com.marksnd.foldstandby.data.ChargingPause
import com.marksnd.foldstandby.data.SettingsStore
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config
import java.time.Duration

/** Real receiver/Handler/notification lifecycle. Android hardware and BAL policy are not simulated as proof. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[36])
class ChargingAutoReturnServiceTest {
    class Harness : ChargingAutoReturnService() {
        var powered: Boolean? = true
        var screenOn = true; var permitted = true; var lockScreen = false
        override fun permissionsReady() = permitted
        override fun interactive() = screenOn
        override fun locked() = lockScreen
        override fun plugged() = powered ?: super.plugged()
    }
    private lateinit var context: Context
    private lateinit var store: SettingsStore
    private lateinit var controller: ServiceController<Harness>
    private lateinit var service: Harness
    @Before fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("standby", Context.MODE_PRIVATE).edit().clear().commit()
        store=SettingsStore(context)
        controller=Robolectric.buildService(Harness::class.java).create();service=controller.get()
    }
    @After fun cleanup() { controller.destroy(); idle(1) }
    private fun idle(ms:Long=ChargingAutoReturnService.RETURN_DELAY_MS) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
    private fun start() {
        assertEquals(android.app.Service.START_STICKY,service.onStartCommand(Intent(),0,1))
    }
    private fun send(action:String) { context.sendBroadcast(Intent(action)); idle(0) }
    private fun screenOff() { service.screenOn=false;send(Intent.ACTION_SCREEN_OFF) }
    private fun next() = shadowOf(service).nextStartedActivity
    private fun battery(source: Int, status: Int, level: Int) {
        context.sendStickyBroadcast(Intent(Intent.ACTION_BATTERY_CHANGED)
            .putExtra(BatteryManager.EXTRA_PLUGGED, source)
            .putExtra(BatteryManager.EXTRA_STATUS, status)
            .putExtra(BatteryManager.EXTRA_LEVEL, level))
        idle(0)
    }
    @Test fun onWithoutAnySettingButMissingPermissionsDoNotStartMonitor() {
        assertEquals(android.app.Service.START_STICKY,service.onStartCommand(Intent(),0,1))
        assertTrue(ChargingAutoReturnService.running)
        controller.destroy();idle(1)
        controller=Robolectric.buildService(Harness::class.java).create();service=controller.get()
        service.permitted=false
        assertEquals(android.app.Service.START_NOT_STICKY,service.onStartCommand(Intent(),0,2))
        assertFalse(ChargingAutoReturnService.running);assertNull(next())
    }
    @Test fun savedOffFromTheOldSwitchIsIgnoredAfterUpdate() {
        store.update { putBoolean(SettingsStore.CHARGING_AUTO_RETURN,false) }
        start();screenOff();idle()
        assertNotNull(next())
    }
    @Test fun pluggingInOnTheLockScreenOpensTheClockEvenIfTheScreenTurnsOn() {
        start()
        service.lockScreen=true
        send(Intent.ACTION_POWER_CONNECTED)
        send(Intent.ACTION_SCREEN_ON)
        idle()
        val intent=next()!!
        assertTrue(intent.getBooleanExtra(ChargingAutoReturnService.EXTRA_AUTO_RETURN,false))
        assertNull(next())
    }
    @Test fun unlockingBeforeTheDelayCancelsAPlugInReturn() {
        start()
        service.lockScreen=true
        send(Intent.ACTION_POWER_CONNECTED)
        service.lockScreen=false
        send(Intent.ACTION_USER_PRESENT)
        idle()
        assertNull(next())
    }
    @Test fun poweredScreenOffRequestsSingleLockedClockAfterDelayWithBoundedWakeLock() {
        start();screenOff()
        assertTrue(org.robolectric.shadows.ShadowPowerManager.getLatestWakeLock().isHeld)
        idle(1499);assertNull(next());idle(1)
        val intent=next()!!;assertEquals(StandbyActivity::class.java.name,intent.component!!.className)
        assertTrue(intent.getBooleanExtra(ChargingAutoReturnService.EXTRA_AUTO_RETURN,false))
        assertTrue(intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
        assertFalse(org.robolectric.shadows.ShadowPowerManager.getLatestWakeLock().isHeld)
        idle(10000);assertNull(next())
    }
    @Test fun screenOnCancelsPendingReturn() {
        start();screenOff();service.screenOn=true;send(Intent.ACTION_SCREEN_ON);idle();assertNull(next())
    }
    @Test fun chargingPauseCancelsPendingReturnAndDisconnectRestoresIt() {
        context.sendStickyBroadcast(Intent(Intent.ACTION_BATTERY_CHANGED)
            .putExtra(BatteryManager.EXTRA_PLUGGED, BatteryManager.BATTERY_PLUGGED_WIRELESS)
            .putExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_FULL))
        start()
        screenOff()
        ChargingPause.pause(context)
        assertTrue(ChargingPause.isPaused(context))
        idle()
        assertNull(next())
        assertFalse(org.robolectric.shadows.ShadowPowerManager.getLatestWakeLock().isHeld)
        screenOff()
        idle()
        assertNull(next())
        service.powered = false
        send(Intent.ACTION_POWER_DISCONNECTED)
        assertFalse(store.chargingPaused)
        service.powered = true
        send(Intent.ACTION_POWER_CONNECTED)
        idle()
        assertNotNull(next())
    }

    @Test fun pausedActivityClosesBeforeItCanWakeTheDisplay() {
        battery(BatteryManager.BATTERY_PLUGGED_AC, BatteryManager.BATTERY_STATUS_CHARGING, 50)
        assertTrue(ChargingPause.pause(context))
        val intent = Intent(context, StandbyActivity::class.java)
            .putExtra(ChargingAutoReturnService.EXTRA_AUTO_RETURN, true)
        Robolectric.buildActivity(StandbyActivity::class.java, intent).create().use { activity ->
            assertTrue(activity.get().isFinishing)
        }
        ChargingPause.resume(context)
    }

    @Test fun pausedChargeMonitorsDisconnectWithoutAutoReturnPermissions() {
        service.permitted = false
        battery(BatteryManager.BATTERY_PLUGGED_AC, BatteryManager.BATTERY_STATUS_CHARGING, 50)
        assertTrue(ChargingPause.pause(context))
        assertEquals(android.app.Service.START_STICKY, service.onStartCommand(Intent(), 0, 1))
        assertFalse(ChargingAutoReturnService.running)
        val notifications = context.getSystemService(NotificationManager::class.java)
        val notice = shadowOf(notifications).getNotification(ChargingAutoReturnService.NOTIFICATION_ID)
        assertEquals("디탁 · 이번 충전 동안 꺼짐", notice.extras.getCharSequence("android.title"))
        screenOff()
        idle()
        assertNull(next())
        service.powered = false
        send(Intent.ACTION_POWER_DISCONNECTED)
        assertFalse(store.chargingPaused)
        assertNull(shadowOf(notifications).getNotification(ChargingAutoReturnService.NOTIFICATION_ID))
    }
    @Test fun disconnectCancelsAndNoReturnWithoutExternalPower() {
        start();screenOff();service.powered=false;send(Intent.ACTION_POWER_DISCONNECTED);idle();assertNull(next())
        screenOff();idle();assertNull(next())
    }
    @Test fun revokePermissionOrPowerDuringDelayCancelsAtExecution() {
        start();screenOff();service.permitted=false;idle();assertNull(next())
        service.permitted=true;service.screenOn=true;send(Intent.ACTION_SCREEN_ON)
        screenOff();service.powered=false;idle();assertNull(next())
    }
    @Test fun notificationPausePausesThisChargeAndCancelsReturn() {
        battery(BatteryManager.BATTERY_PLUGGED_AC, BatteryManager.BATTERY_STATUS_CHARGING, 50)
        start();screenOff()
        service.onStartCommand(Intent().setAction(ChargingAutoReturnService.ACTION_PAUSE),0,2)
        idle();assertNull(next())
        assertTrue(ChargingPause.isPaused(context))
        screenOff();idle();assertNull(next())
        val notice=shadowOf(context.getSystemService(NotificationManager::class.java)).getNotification(ChargingAutoReturnService.NOTIFICATION_ID)
        assertEquals("디탁 · 이번 충전 동안 꺼짐", notice.extras.getCharSequence("android.title"))
        ChargingPause.resume(context)
    }
    @Test fun duplicateBroadcastsCoalesceAndNextScreenOffStillWorks() {
        start();screenOff();send(Intent.ACTION_SCREEN_OFF);idle();assertNotNull(next());assertNull(next())
        service.screenOn=true;send(Intent.ACTION_SCREEN_ON);screenOff();idle();assertNotNull(next());assertNull(next())
    }
    @Test fun pluggingInWhileScreenOffSchedulesButDoesNotInterruptScreenOnUse() {
        start();send(Intent.ACTION_POWER_CONNECTED);idle();assertNull(next())
        service.screenOn=false;send(Intent.ACTION_POWER_CONNECTED);idle();assertNotNull(next())
    }
    @Test fun fullBatteryReconnectsWhenPowerConnectedArrivesBeforeStickyBatteryUpdate() {
        service.powered = null
        battery(BatteryManager.BATTERY_PLUGGED_USB, BatteryManager.BATTERY_STATUS_FULL, 100)
        start()
        send(Intent.ACTION_POWER_DISCONNECTED)
        battery(0, BatteryManager.BATTERY_STATUS_DISCHARGING, 100)
        screenOff()
        send(Intent.ACTION_POWER_CONNECTED)
        idle()
        assertNull(next())

        battery(BatteryManager.BATTERY_PLUGGED_USB, BatteryManager.BATTERY_STATUS_FULL, 100)
        idle(1499)
        assertNull(next())
        idle(1)
        assertNotNull(next())

        send(Intent.ACTION_POWER_CONNECTED)
        send(Intent.ACTION_SCREEN_OFF)
        battery(BatteryManager.BATTERY_PLUGGED_USB, BatteryManager.BATTERY_STATUS_NOT_CHARGING, 100)
        idle()
        assertNull(next())
    }
    @Test fun regularAcAndWirelessChargingUsePlugStateAndRespectScreenState() {
        service.powered = null
        battery(0, BatteryManager.BATTERY_STATUS_DISCHARGING, 65)
        start()
        battery(BatteryManager.BATTERY_PLUGGED_AC, BatteryManager.BATTERY_STATUS_CHARGING, 65)
        send(Intent.ACTION_POWER_CONNECTED)
        idle()
        assertNull(next())
        screenOff()
        idle()
        assertNotNull(next())

        battery(0, BatteryManager.BATTERY_STATUS_DISCHARGING, 65)
        battery(BatteryManager.BATTERY_PLUGGED_WIRELESS, BatteryManager.BATTERY_STATUS_CHARGING, 65)
        send(Intent.ACTION_POWER_CONNECTED)
        idle()
        assertNotNull(next())
        assertNull(next())
    }
    @Test fun destroyCancelsDelayedWorkAndReleasesWakeLock() {
        start();screenOff();controller.destroy();idle();assertNull(next())
        assertFalse(org.robolectric.shadows.ShadowPowerManager.getLatestWakeLock().isHeld)
        // Controller cleanup may call onDestroy again; avoid a second registered receiver teardown.
        controller=Robolectric.buildService(Harness::class.java).create();service=controller.get()
    }
    @Test fun foregroundNotificationContainsVisibleStopAndSettingsActions() {
        start();val notification=shadowOf(context.getSystemService(NotificationManager::class.java)).getNotification(ChargingAutoReturnService.NOTIFICATION_ID)
        assertNotNull(notification);assertNotNull(notification.contentIntent)
        assertEquals("이번 충전 동안 끄기",notification.actions.single().title.toString())
        assertFalse(service.getSystemService(NotificationManager::class.java).getNotificationChannel(notification.channelId).canShowBadge())
    }
    @Test fun fullBatteryRemainsEligibleWhileCableConnected() {
        context.sendStickyBroadcast(Intent(Intent.ACTION_BATTERY_CHANGED).putExtra(BatteryManager.EXTRA_PLUGGED,BatteryManager.BATTERY_PLUGGED_USB).putExtra(BatteryManager.EXTRA_STATUS,BatteryManager.BATTERY_STATUS_FULL))
        assertTrue(ChargingAutoReturnService.externallyPowered(context))
        context.sendStickyBroadcast(Intent(Intent.ACTION_BATTERY_CHANGED).putExtra(BatteryManager.EXTRA_PLUGGED,0))
        assertFalse(ChargingAutoReturnService.externallyPowered(context))
    }
    @Test fun realPermissionGateRequiresOverlayAndNotificationsAndEnabledChannel() {
        org.robolectric.shadows.ShadowSettings.setCanDrawOverlays(false)
        val manager=context.getSystemService(NotificationManager::class.java)
        shadowOf(manager).setNotificationsEnabled(true)
        shadowOf(context as android.app.Application).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        assertFalse(ChargingAutoReturnService.ready(context))
        org.robolectric.shadows.ShadowSettings.setCanDrawOverlays(true)
        assertTrue(ChargingAutoReturnService.ready(context))
        shadowOf(manager).setNotificationsEnabled(false)
        assertFalse(ChargingAutoReturnService.ready(context))
        shadowOf(manager).setNotificationsEnabled(true)
        manager.createNotificationChannel(android.app.NotificationChannel("charging_auto_return","test",NotificationManager.IMPORTANCE_NONE))
        assertFalse(ChargingAutoReturnService.ready(context))
    }

}
