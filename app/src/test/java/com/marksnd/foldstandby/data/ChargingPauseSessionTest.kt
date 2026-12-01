package com.marksnd.foldstandby.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.BatteryManager
import android.os.SystemClock
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import com.marksnd.foldstandby.StandbyActivity
import com.marksnd.foldstandby.service.ChargingAutoReturnService
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 이번 충전 동안 끄기는 자동으로 다시 열리는 것만 막는다. 아이콘으로 직접 열면 풀리고,
 * 앱 프로세스가 없는 동안 끝난 충전(재부팅, 다른 충전기)의 끄기는 다음 확인 때 풀린다.
 *
 * 재부팅·프로세스 종료는 sticky 배터리 상태와 부팅 횟수만 바꾸고 POWER_DISCONNECTED 방송은 보내지 않아서 흉내 낸다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w870dp-h657dp-land-450dpi")
class ChargingPauseSessionTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val store get() = SettingsStore(context)

    @Before fun prepare() {
        context.getSharedPreferences("standby", Context.MODE_PRIVATE).edit().clear()
            .putBoolean(SettingsStore.SETUP_SEEN, true).commit()
        boot(7)
        power(BatteryManager.BATTERY_PLUGGED_AC)
    }

    @After fun cleanup() = ChargingPause.resume(context)

    private fun boot(count: Int) = Settings.Global.putInt(context.contentResolver, Settings.Global.BOOT_COUNT, count)

    /** 방송 없이 sticky 상태만 바꾼다(받을 프로세스가 없던 것처럼). */
    private fun power(source: Int) = context.sendStickyBroadcast(
        Intent(Intent.ACTION_BATTERY_CHANGED).putExtra(BatteryManager.EXTRA_PLUGGED, source)
            .putExtra(BatteryManager.EXTRA_LEVEL, 60).putExtra(BatteryManager.EXTRA_SCALE, 100),
    )

    private fun launcher(referrer: String? = null) =
        Intent(Intent.ACTION_MAIN).setClass(context, StandbyActivity::class.java).addCategory(Intent.CATEGORY_LAUNCHER).apply {
            if (referrer != null) putExtra(Intent.EXTRA_REFERRER, Uri.parse("android-app://$referrer"))
        }

    private fun autoReturn() = Intent(context, StandbyActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        .putExtra(ChargingAutoReturnService.EXTRA_AUTO_RETURN, true)

    private fun fromDream() = Intent(context, StandbyActivity::class.java).putExtra(StandbyActivity.EXTRA_FROM_DREAM, true)

    private fun opens(intent: Intent): Boolean =
        Robolectric.buildActivity(StandbyActivity::class.java, intent).create().use { !it.get().isFinishing }

    @Test fun launcherOpenWhileChargingLiftsThePause() {
        assertTrue(ChargingPause.pause(context))
        assertTrue(opens(launcher()))
        assertFalse(store.chargingPaused)
        assertFalse(ChargingPause.isPaused(context))
    }

    @Test fun launcherOpenFromHomeAppLiftsThePause() {
        assertTrue(ChargingPause.pause(context))
        assertTrue(opens(launcher("com.sec.android.app.launcher")))
        assertFalse(store.chargingPaused)
    }

    @Test fun automaticOpensKeepThePauseInTheSameCharge() {
        assertTrue(ChargingPause.pause(context))
        assertFalse(opens(autoReturn()))
        assertFalse(opens(fromDream()))
        assertFalse(opens(Intent(context, StandbyActivity::class.java)))
        // 루틴은 아이콘과 같은 인텐트로 열지만 사람이 누른 것이 아니다.
        assertFalse(opens(launcher("com.samsung.android.app.routines")))
        assertTrue(store.chargingPaused)
    }

    @Test fun launcherIntentDeliveredToARunningClockAlsoLiftsThePause() {
        Robolectric.buildActivity(StandbyActivity::class.java, launcher()).create().use { controller ->
            assertTrue(ChargingPause.pause(context))
            controller.newIntent(launcher())
            assertFalse(controller.get().isFinishing)
            assertFalse(store.chargingPaused)
        }
    }

    @Test fun rebootWhileStillChargingLiftsThePause() {
        assertTrue(ChargingPause.pause(context))
        boot(8)
        assertTrue(opens(autoReturn().apply { removeExtra(ChargingAutoReturnService.EXTRA_AUTO_RETURN) }))
        assertFalse(store.chargingPaused)
    }

    @Test fun rebootIsDetectedByUptimeWhenTheBootCountIsUnknown() {
        boot(-1)
        context.getSharedPreferences("standby", Context.MODE_PRIVATE).edit()
            .putBoolean(SettingsStore.CHARGING_PAUSED, true)
            .putInt(SettingsStore.CHARGING_PAUSED_BOOT, -1)
            // 지금보다 늦은 가동 시간 = 그 뒤 재부팅되어 시계가 0부터 다시 셌다.
            .putLong(SettingsStore.CHARGING_PAUSED_AT, SystemClock.elapsedRealtime() + 3_600_000)
            .putInt(SettingsStore.CHARGING_PAUSED_SOURCE, BatteryManager.BATTERY_PLUGGED_AC)
            .commit()
        assertFalse(ChargingPause.isPaused(context))
        assertFalse(store.chargingPaused)
    }

    @Test fun unplugAndReplugWhileNoProcessRunsThenRebootLiftsThePause() {
        assertTrue(ChargingPause.pause(context))
        // 프로세스가 없는 동안 뺐다 꽂고 재부팅
        power(0); power(BatteryManager.BATTERY_PLUGGED_AC); boot(8)
        assertTrue(opens(fromDream()))
        assertFalse(store.chargingPaused)
    }

    @Test fun replugOnAnotherChargerWhileNoProcessRunsLiftsThePause() {
        assertTrue(ChargingPause.pause(context))
        power(0); power(BatteryManager.BATTERY_PLUGGED_WIRELESS)
        assertTrue(opens(autoReturn()))
        assertFalse(store.chargingPaused)
    }

    @Test fun replugOnTheSameChargerWhileNoProcessRunsStillOpensFromTheIcon() {
        assertTrue(ChargingPause.pause(context))
        power(0); power(BatteryManager.BATTERY_PLUGGED_AC)
        // 같은 부팅·같은 충전기면 앱은 뺐다 꽂은 것을 알 수 없어 자동 열기는 계속 막는다. 아이콘으로는 열린다.
        assertFalse(opens(fromDream()))
        assertTrue(opens(launcher()))
        assertFalse(store.chargingPaused)
    }

    @Test fun openingWhileUnpluggedLiftsThePause() {
        assertTrue(ChargingPause.pause(context))
        power(0)
        assertTrue(opens(fromDream()))
        assertFalse(store.chargingPaused)
    }

    @Test fun pauseSavedByAnOlderVersionIsLifted() {
        context.getSharedPreferences("standby", Context.MODE_PRIVATE).edit()
            .putBoolean(SettingsStore.CHARGING_PAUSED, true).commit()
        assertFalse(ChargingPause.isPaused(context))
        assertTrue(opens(autoReturn()))
    }

    @Test fun pauseNeedsExternalPower() {
        power(0)
        assertFalse(ChargingPause.pause(context))
        assertFalse(store.chargingPaused)
    }

    @Test fun onlyAHandOpenCountsAsOpenedByHand() {
        assertTrue(StandbyActivity.isOpenedByHand(launcher(), null))
        assertTrue(StandbyActivity.isOpenedByHand(launcher(), "com.sec.android.app.launcher"))
        assertFalse(StandbyActivity.isOpenedByHand(launcher(), "com.samsung.android.app.routines"))
        assertFalse(StandbyActivity.isOpenedByHand(launcher().putExtra(ChargingAutoReturnService.EXTRA_AUTO_RETURN, true), null))
        assertFalse(StandbyActivity.isOpenedByHand(launcher().putExtra(StandbyActivity.EXTRA_FROM_DREAM, true), null))
        assertFalse(StandbyActivity.isOpenedByHand(autoReturn(), null))
        assertFalse(StandbyActivity.isOpenedByHand(fromDream(), null))
    }
}
