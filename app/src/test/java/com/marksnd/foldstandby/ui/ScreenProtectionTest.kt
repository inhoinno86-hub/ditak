package com.marksnd.foldstandby.ui

import android.content.Context
import android.media.session.MediaSession
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.marksnd.foldstandby.data.MediaState
import com.marksnd.foldstandby.data.NightMode
import com.marksnd.foldstandby.data.NowPlaying
import com.marksnd.foldstandby.data.PresetDesign
import com.marksnd.foldstandby.data.ScreenProtection
import com.marksnd.foldstandby.data.SettingsStore
import com.marksnd.foldstandby.service.NotificationBus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w384dp-h896dp-port-450dpi")
class ScreenProtectionTest {
    @get:Rule val rule = createComposeRule()
    private lateinit var store: SettingsStore
    private val clock = FixedSources()
    private val media = mutableStateOf<MediaState>(MediaState.Idle)
    private val sources = object : StandbySources by clock {
        override fun elapsedRealtime(): Long = clock.minutesLater.longValue * 60_000
        @androidx.compose.runtime.Composable
        override fun nowPlaying(): State<MediaState> = media
    }
    private var exits = 0
    private var brightness: Float? = null

    @Before fun setup() {
        NotificationBus.setActiveApps(emptyList())
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("standby", Context.MODE_PRIVATE).edit().clear().commit()
        android.provider.Settings.System.putInt(context.contentResolver, android.provider.Settings.System.SCREEN_BRIGHTNESS, 204)
        store = SettingsStore(context)
        store.update {
            putString(SettingsStore.COVER_DESIGN, PresetDesign.PlayDotMono.id)
            putBoolean(SettingsStore.ALARM_GLOW, false)
        }
    }

    @After fun cleanup() { NotificationBus.setActiveApps(emptyList()) }

    @Test fun notificationIconsRemainVisibleDuringRestAndUpdate() {
        store.update { putInt(SettingsStore.PROTECTION_REST_DELAY, 2) }
        val packageName = ApplicationProvider.getApplicationContext<Context>().packageName
        NotificationBus.setActiveApps(listOf(packageName))
        show()
        rule.onNodeWithContentDescription("앱 알림 1개").assertExists()
        advanceTo(2)
        rule.onNodeWithText("이번 충전 동안 끄기").assertDoesNotExist()
        rule.onNodeWithContentDescription("앱 알림 1개").assertExists()
        rule.runOnIdle { NotificationBus.setActiveApps(emptyList()) }
        rule.onNodeWithContentDescription("앱 알림 1개").assertDoesNotExist()
        rule.runOnIdle { NotificationBus.setActiveApps(listOf(packageName)) }
        wakeByTouch()
        rule.onNodeWithContentDescription("앱 알림 1개").assertExists()
    }

    @Test fun autoOffUsesInactivityAndTouchRestartsDeadline() {
        store.update { putInt(SettingsStore.PROTECTION_REST_DELAY, 10) }
        assertEquals(10, store.read().protectionRestDelayMinutes)
        show()
        advanceTo(9)
        rule.onNodeWithText("이번 충전 동안 끄기").assertExists()
        advanceTo(10)
        rule.onNodeWithText("이번 충전 동안 끄기").assertDoesNotExist()
        rule.onNodeWithTag("preset-play-dot-mono-CoverPortrait").assertExists()
        assertEquals(0.3f, brightness)
        wakeByTouch()
        rule.onNodeWithText("이번 충전 동안 끄기").assertExists()
        advanceTo(24)
        assertEquals(0, exits)
        advanceTo(25)
        assertEquals(1, exits)
    }

    @Test fun v19DimClockSettingKeepsRestScreenAndManualOffStillWorks() {
        store.update { putInt(SettingsStore.SCREEN_PROTECTION, 1) }
        assertEquals(ScreenProtection.Rest, store.read().screenProtection)
        show()
        advanceTo(30)
        rule.onNodeWithText("이번 충전 동안 끄기").assertDoesNotExist()
        assertEquals(0, exits)
        wakeByTouch()
        rule.onNodeWithText("이번 충전 동안 끄기").performClick()
        assertEquals(1, exits)
    }

    @Test fun protectionShowsReadableRestAtNightUsingSystemBrightness() {
        store.update { putInt(SettingsStore.NIGHT, NightMode.On.ordinal) }
        assertEquals(5, store.read().protectionRestDelayMinutes)
        show()
        assertNull(brightness)
        advanceTo(4)
        rule.onNodeWithText("이번 충전 동안 끄기").assertExists()
        advanceTo(5)
        rule.onNodeWithText("이번 충전 동안 끄기").assertDoesNotExist()
        rule.onNodeWithTag("preset-play-dot-mono-CoverPortrait").assertExists()
        assertNull(brightness)
    }

    @Test fun scheduledSleepKeepsBlackScreenPastRestDelay() {
        store.update {
            putBoolean(SettingsStore.QUIET_ENABLED, true)
            putInt(SettingsStore.QUIET_START, 0)
            putInt(SettingsStore.QUIET_END, 1439)
        }
        show()
        advanceTo(5)
        assertEquals(0f, brightness)
        assertEquals(0, exits)
    }

    @Test fun restingClockShowsCurrentTrackAsPlaybackChanges() {
        store.update { putInt(SettingsStore.PROTECTION_REST_DELAY, 2) }
        val session = MediaSession(ApplicationProvider.getApplicationContext<Context>(), "screen-protection-test")
        try {
            val track = NowPlaying(
                title = "First track", artist = "Test artist", art = null, appLabel = "Test player",
                playing = true, position = 0, positionUpdatedAt = 0, speed = 1f, duration = 180_000,
                controller = session.controller,
            )
            media.value = MediaState.Playing(track)
            show()
            advanceTo(2)
            rule.onNodeWithText("이번 충전 동안 끄기").assertDoesNotExist()
            rule.onNodeWithContentDescription("First track, Test artist, 재생 중", substring = true).assertExists()
            rule.runOnIdle { media.value = MediaState.Playing(track.copy(title = "Next track")) }
            rule.onNodeWithContentDescription("Next track, Test artist, 재생 중", substring = true).assertExists()
        } finally {
            session.release()
        }
    }

    @Test fun customSliderValueSetsTheRestDeadline() {
        store.update { putInt(SettingsStore.PROTECTION_REST_DELAY, 13) }
        show()
        advanceTo(12)
        rule.onNodeWithText("이번 충전 동안 끄기").assertExists()
        advanceTo(13)
        rule.onNodeWithText("이번 충전 동안 끄기").assertDoesNotExist()
        assertEquals(0, exits)
    }

    @Test fun sixtyMinuteDelayIsNotCutShortByTheTenMinuteIdleRest() {
        store.update {
            putInt(SettingsStore.SCREEN_PROTECTION, ScreenProtection.Rest.ordinal)
            putInt(SettingsStore.PROTECTION_REST_DELAY, 60)
        }
        show()
        advanceTo(59)
        rule.onNodeWithText("이번 충전 동안 끄기").assertExists()
        advanceTo(60)
        rule.onNodeWithText("이번 충전 동안 끄기").assertDoesNotExist()
        assertEquals(0, exits)
    }

    @Test fun delayBeyondAutoOffStillEndsAtFifteenMinutes() {
        store.update { putInt(SettingsStore.PROTECTION_REST_DELAY, 60) }
        show()
        advanceTo(14)
        rule.onNodeWithText("이번 충전 동안 끄기").assertExists()
        advanceTo(15)
        assertEquals(1, exits)
    }

    private fun wakeByTouch() = rule.onRoot().performTouchInput { click(center) }

    private fun show() {
        rule.setContent {
            CompositionLocalProvider(LocalStandbySources provides sources) {
                StandbyScreen(Posture.Flat, {}, { brightness = it }, onPauseCharging = { exits++ })
            }
        }
        rule.waitForIdle()
    }

    private fun advanceTo(minutes: Long) {
        rule.runOnIdle { clock.minutesLater.longValue = minutes }
        rule.waitForIdle()
    }
}
