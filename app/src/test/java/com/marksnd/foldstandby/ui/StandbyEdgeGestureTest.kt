package com.marksnd.foldstandby.ui

import android.content.Context
import android.media.AudioManager
import android.provider.Settings.System
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.core.app.ApplicationProvider
import com.marksnd.foldstandby.data.NightMode
import com.marksnd.foldstandby.data.PresetDesign
import com.marksnd.foldstandby.data.SettingsStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w384dp-h896dp-port-450dpi")
class StandbyEdgeGestureTest {
    @get:Rule val rule = createComposeRule()
    private val clock = FixedSources(weatherCode = 3)
    private val dark = mutableStateOf(false)
    private val sources = object : StandbySources by clock {
        @Composable override fun isDark(): State<Boolean> = dark
        override fun elapsedRealtime() = clock.minutesLater.longValue * 60_000
    }
    private lateinit var audio: AudioManager
    private lateinit var settings: SettingsStore
    private lateinit var edges: EdgeOptionsStore
    private var brightness: Float? = null
    private var settingsOpens = 0
    private val music = AudioManager.STREAM_MUSIC

    @Before fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("standby", Context.MODE_PRIVATE).edit().clear().commit()
        System.putInt(context.contentResolver, System.SCREEN_BRIGHTNESS, 128)
        edges = EdgeOptionsStore(context)
        edges.save(EdgeOptions(brightness = true, volume = true))
        settings = SettingsStore(context)
        settings.update {
            putString(SettingsStore.COVER_DESIGN, PresetDesign.PlayDotMono.id)
            putBoolean(SettingsStore.ALARM_GLOW, false)
        }
        audio = context.getSystemService(AudioManager::class.java)
        audio.setStreamVolume(music, audio.getStreamMaxVolume(music) / 2, 0)
    }

    @Test fun awakeNightAdjustsBothSidesAndRespectsIndependentSwitches() {
        show()
        val initialVolume = volume()
        swipeEdge(right = false)
        rule.runOnIdle {
            assertTrue(brightness!! > 0.5f)
            dark.value = true
        }
        rule.runOnIdle { assertNull(brightness) }

        swipeEdge(right = false)
        rule.runOnIdle { assertTrue(brightness!! > 0.5f) }
        swipeEdge(right = false, up = false)
        rule.runOnIdle { assertEquals(128 / 255f, brightness!!, 0.01f) }
        swipeEdge(right = true)
        rule.runOnIdle { assertTrue(volume() > initialVolume) }
        swipeEdge(right = true, up = false)
        rule.runOnIdle { assertEquals(initialVolume, volume()) }

        rule.runOnIdle { edges.save(EdgeOptions(brightness = true, volume = false)) }
        swipeEdge(right = true)
        rule.runOnIdle { assertEquals(initialVolume, volume()) }
        swipeEdge(right = false)
        val adjustedBrightness = rule.runOnIdle {
            assertTrue(brightness!! > 0.5f)
            edges.save(EdgeOptions(brightness = false, volume = true))
            brightness
        }
        swipeEdge(right = false, up = false)
        rule.runOnIdle { assertEquals(adjustedBrightness, brightness) }
        swipeEdge(right = true)
        rule.runOnIdle { assertTrue(volume() > initialVolume) }
    }

    @Test fun firstSwipeAdjustsEachSideAfterNightSleep() {
        dark.value = true
        show()
        val initialVolume = volume()
        idleUntil(2)
        swipeAcrossWake(right = true)
        rule.runOnIdle { assertTrue(volume() > initialVolume) }
        idleUntil(4)
        rule.runOnIdle { assertNull(brightness) }
        swipeAcrossWake(right = false, up = false)
        rule.runOnIdle { assertTrue(brightness!! < 0.5f) }
    }

    @Test fun firstSwipeAdjustsEachSideAfterChargingRest() {
        dark.value = true
        show(charging = true)
        val initialVolume = volume()
        idleUntil(5)
        rule.onNodeWithText("이번 충전 동안 끄기").assertDoesNotExist()
        swipeAcrossWake(right = false)
        rule.runOnIdle { assertTrue(brightness!! > 0.5f) }
        rule.onNodeWithText("이번 충전 동안 끄기").assertExists()
        idleUntil(10)
        swipeAcrossWake(right = true)
        rule.runOnIdle { assertTrue(volume() > initialVolume) }
    }

    @Test fun scheduledQuietCanAdjustOnFirstSwipeAndStillGoesBlackAgain() {
        settings.update {
            putInt(SettingsStore.NIGHT, NightMode.Off.ordinal)
            putBoolean(SettingsStore.QUIET_ENABLED, true)
            putInt(SettingsStore.QUIET_START, 0)
            putInt(SettingsStore.QUIET_END, 1439)
        }
        show()
        val initialVolume = volume()
        idleUntil(1)
        rule.runOnIdle { assertEquals(0f, brightness!!, 0f) }
        swipeAcrossWake(right = false)
        rule.runOnIdle { assertTrue(brightness!! > 0.5f) }
        swipeEdge(right = true)
        rule.runOnIdle { assertTrue(volume() > initialVolume) }
        idleUntil(2)
        rule.runOnIdle { assertEquals(0f, brightness!!, 0f) }
        rule.onRoot().performTouchInput { click(center) }
        rule.runOnIdle { assertEquals(0.3f, brightness!!, 0f) }
        idleUntil(3)
        swipeAcrossWake(right = true, up = false)
        rule.runOnIdle { assertEquals(initialVolume, volume()) }
    }

    @Test fun wakingHorizontalSwipeDoesNotPageAndAwakeHorizontalAndLongPressStillWork() {
        dark.value = true
        show()
        val initialVolume = volume()
        idleUntil(2)
        horizontalSwipe()
        rule.onNodeWithTag("preset-play-dot-mono-CoverPortrait").assertExists()
        rule.runOnIdle {
            assertEquals(initialVolume, volume())
            assertEquals(0, settingsOpens)
        }
        horizontalSwipe()
        rule.onNodeWithTag("preset-play-dot-mono-CoverPortrait").assertDoesNotExist()
        rule.runOnIdle { assertEquals(initialVolume, volume()) }

        idleUntil(4)
        holdCenter()
        rule.runOnIdle { assertEquals(0, settingsOpens) }
        holdCenter()
        rule.runOnIdle { assertEquals(1, settingsOpens) }
    }

    @Test fun weatherPresetStaysActiveWhenFirstNightSwipeWakesAndAdjustsIt() {
        dark.value = true
        val design = PresetDesign.PlayDotMonoWeather
        settings.update { putString(SettingsStore.COVER_DESIGN, design.id) }
        show()
        val preset = rule.onNodeWithTag("preset-${design.id}-CoverPortrait")
        preset.assertExists()

        val initialVolume = volume()
        idleUntil(2)
        swipeAcrossWake(right = false)
        rule.runOnIdle { assertTrue(brightness!! > 0.5f) }
        swipeEdge(right = true)
        rule.runOnIdle { assertTrue(volume() > initialVolume) }
        preset.assertExists()
    }

    @Test fun centerDragAndMultitouchDoNotChangeEdgeValues() {
        dark.value = true
        show()
        val initialVolume = volume()
        rule.onRoot().performTouchInput {
            swipe(Offset(center.x, height * 0.7f), Offset(center.x, height * 0.3f))
            down(0, Offset(width - 60f, height * 0.7f))
            down(1, center)
            moveTo(0, Offset(width - 60f, height * 0.3f))
            up(1)
            up(0)
        }
        rule.runOnIdle {
            assertEquals(initialVolume, volume())
            assertNull(brightness)
            assertEquals(0, settingsOpens)
        }
    }

    private fun show(charging: Boolean = false) {
        rule.setContent {
            CompositionLocalProvider(LocalStandbySources provides sources) {
                StandbyScreen(Posture.Flat, { settingsOpens++ }, { brightness = it },
                    onPauseCharging = if (charging) ({}) else null)
            }
        }
        rule.waitForIdle()
    }

    private fun volume() = audio.getStreamVolume(music)

    private fun idleUntil(minutes: Long) {
        rule.runOnIdle { clock.minutesLater.longValue = minutes }
        rule.waitForIdle()
    }

    private fun swipeEdge(right: Boolean, up: Boolean = true) {
        rule.onRoot().performTouchInput {
            val x = if (right) width - 60f else 60f
            val startY = height * if (up) 0.7f else 0.3f
            val endY = height * if (up) 0.3f else 0.7f
            swipe(Offset(x, startY), Offset(x, endY), durationMillis = 400)
        }
    }

    private fun swipeAcrossWake(right: Boolean, up: Boolean = true) {
        rule.onRoot().performTouchInput {
            down(Offset(if (right) width - 60f else 60f, height * if (up) 0.7f else 0.3f))
        }
        // Let the sleep-to-awake recomposition finish before the same finger moves.
        rule.waitForIdle()
        rule.onRoot().performTouchInput {
            moveTo(Offset(if (right) width - 60f else 60f, height * if (up) 0.3f else 0.7f))
            up()
        }
    }

    private fun horizontalSwipe() {
        rule.onRoot().performTouchInput {
            swipe(Offset(width - 60f, center.y), Offset(width * 0.15f, center.y), durationMillis = 400)
        }
    }

    private fun holdCenter() {
        rule.onRoot().performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(800)
        rule.onRoot().performTouchInput { up() }
    }
}
