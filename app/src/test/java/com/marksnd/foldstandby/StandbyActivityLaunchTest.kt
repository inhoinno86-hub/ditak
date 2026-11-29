package com.marksnd.foldstandby

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import androidx.test.core.app.ApplicationProvider
import com.marksnd.foldstandby.data.SettingsStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w384dp-h832dp-port")
class StandbyActivityLaunchTest {
    private lateinit var context: Context

    @Before fun prepare() {
        context = ApplicationProvider.getApplicationContext()
        shadowOf(context.getSystemService(PowerManager::class.java)).setIsInteractive(true)
        shadowOf(context.getSystemService(KeyguardManager::class.java)).setKeyguardLocked(false)
    }

    private fun launchIntent(host: String? = null) =
        Intent(Intent.ACTION_MAIN).setClass(context, StandbyActivity::class.java)
            .addCategory(Intent.CATEGORY_LAUNCHER).apply {
                if (host != null) putExtra(Intent.EXTRA_REFERRER, Uri.parse("android-app://$host"))
            }

    @Test fun unlockedMainScreenStillOpensSetupOnce() {
        Robolectric.buildActivity(StandbyActivity::class.java, launchIntent()).create().use {
            assertEquals(MainActivity::class.java.name, shadowOf(it.get()).nextStartedActivity?.component?.className)
        }
    }

    @Test
    @Config(qualifiers = "w337dp-h373dp-port")
    fun compactCoverLaunchStaysOnClockWithoutOpeningSetup() {
        Robolectric.buildActivity(StandbyActivity::class.java, launchIntent()).create().use {
            assertFalse(it.get().isFinishing)
            assertNull(shadowOf(it.get()).nextStartedActivity)
            assertFalse(SettingsStore(context).setupSeen)
        }
    }

    @Test fun dreamHandoffStaysOnClockWithoutOpeningSetup() {
        val handoff = Intent(context, StandbyActivity::class.java)
            .putExtra(StandbyActivity.EXTRA_FROM_DREAM, true)
        Robolectric.buildActivity(StandbyActivity::class.java, handoff).create().use {
            assertFalse(it.get().isFinishing)
            assertNull(shadowOf(it.get()).nextStartedActivity)
        }
    }

    @Test fun lockedLaunchStaysOnClockWithoutOpeningSetup() {
        shadowOf(context.getSystemService(KeyguardManager::class.java)).setKeyguardLocked(true)
        Robolectric.buildActivity(StandbyActivity::class.java, launchIntent()).create().use {
            assertFalse(it.get().isFinishing)
            assertNull(shadowOf(it.get()).nextStartedActivity)
        }
    }

    @Test fun oldRoutinePreferenceDoesNotBlockLaunchOrRelaunch() {
        context.getSharedPreferences("standby", Context.MODE_PRIVATE).edit()
            .putBoolean("routineOnlyLocked", true)
            .putBoolean(SettingsStore.SETUP_SEEN, true)
            .apply()
        val original = launchIntent("com.samsung.android.app.routines")
        Robolectric.buildActivity(StandbyActivity::class.java, original).create().use {
            val activity = it.get()
            assertFalse(activity.isFinishing)

            val relaunch = launchIntent("com.samsung.android.app.routines")
            it.newIntent(relaunch)
            assertEquals(relaunch, activity.intent)
            assertFalse(activity.isFinishing)
        }
    }
}
