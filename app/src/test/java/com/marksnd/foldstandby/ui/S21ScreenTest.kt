package com.marksnd.foldstandby.ui

import android.content.Context
import android.graphics.Insets
import android.media.session.MediaController
import android.media.session.MediaSession
import android.os.SystemClock
import android.view.View
import android.view.WindowInsets
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.marksnd.foldstandby.data.MediaState
import com.marksnd.foldstandby.data.NowPlaying
import com.marksnd.foldstandby.data.PresetDesign
import com.marksnd.foldstandby.data.SettingsStore
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.Locale
import java.util.TimeZone

/*
 * 갤럭시 S21 계열(접히지 않는 폰, 가로 거치대). 상단 가운데 구멍 카메라는 화면 가림(cutout) 32dp로 넣는다.
 *   S21           1080×2400, 480dpi → 360×800dp
 *   S21+ · 울트라  1080×2400(울트라의 기본 FHD+), 450dpi → 384×854dp
 */
private const val S21_PORT = "w360dp-h800dp-port-480dpi"
private const val S21_LAND = "w800dp-h360dp-land-480dpi"
private const val S21_PLUS_PORT = "w384dp-h854dp-port-450dpi"
private const val S21_PLUS_LAND = "w854dp-h384dp-land-450dpi"
private const val CAMERA_DP = 32

private enum class Camera { Top, Left, Right }
private enum class State { Clock, Rested, Night }

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class S21ScreenTest {
    @get:Rule val rule = createComposeRule()
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var view: View

    @Before fun setUp() {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Seoul"))
        Locale.setDefault(Locale.US)
        context.getSharedPreferences("standby", Context.MODE_PRIVATE).edit().clear().commit()
        SettingsStore(context).update {
            putBoolean(SettingsStore.SETUP_SEEN, true)
            putBoolean(SettingsStore.REST_HINT_SEEN, true)
        }
    }

    /** 실제 화면 경로(StandbyScreen)에 구멍 카메라 인셋을 넣어 그린다. */
    private fun show(design: PresetDesign, camera: Camera, sources: FixedSources) {
        SettingsStore(context).update { putString(SettingsStore.COVER_DESIGN, design.id) }
        rule.setContent {
            view = LocalView.current
            CompositionLocalProvider(LocalStandbySources provides sources) {
                StandbyScreen(posture = Posture.Flat, onOpenSettings = {}, onBrightness = {})
            }
        }
        rule.waitForIdle()
        insets(camera)
    }

    private fun insets(camera: Camera, navigationBar: Boolean = false) {
        rule.runOnUiThread {
            val density = view.resources.displayMetrics.density
            val px = (CAMERA_DP * density).toInt()
            val cutout = when (camera) {
                Camera.Top -> Insets.of(0, px, 0, 0)
                Camera.Left -> Insets.of(px, 0, 0, 0)
                Camera.Right -> Insets.of(0, 0, px, 0)
            }
            val builder = WindowInsets.Builder().setInsets(WindowInsets.Type.displayCutout(), cutout)
            // 제스처 내비게이션 막대(24dp)
            if (navigationBar) builder.setInsets(WindowInsets.Type.navigationBars(), Insets.of(0, 0, 0, (24 * density).toInt()))
            view.dispatchApplyWindowInsets(builder.build())
        }
        rule.waitForIdle()
    }

    private fun shoot(name: String, design: PresetDesign, camera: Camera, state: State) {
        val sources = FixedSources(dark = state == State.Night)
        show(design, camera, sources)
        if (state == State.Rested) {
            sources.minutesLater.longValue = 15
            rule.waitForIdle()
        }
        rule.onRoot().captureRoboImage("screenshots/$name.png")
    }

    /** 충전 거치 중: "이번 충전 동안 끄기"가 음악 버튼의 누르는 자리와 겹치지 않는다. */
    private fun chargingButtonClearsMusicControls(camera: Camera?, navigationBar: Boolean = false) {
        SettingsStore(context).update { putString(SettingsStore.COVER_DESIGN, PresetDesign.HangulWordClock.id) }
        val session = MediaSession(context, "s21-charging")
        val media = MediaState.Playing(NowPlaying("A quiet morning", "Standface Sessions", null, "Test player", true,
            134000, SystemClock.elapsedRealtime(), 0f, 272000, MediaController(context, session.sessionToken)))
        rule.setContent {
            view = LocalView.current
            CompositionLocalProvider(LocalStandbySources provides FixedSources(media = media)) {
                StandbyScreen(posture = Posture.Flat, onOpenSettings = {}, onBrightness = {}, onPauseCharging = {})
            }
        }
        rule.waitForIdle()
        if (camera != null) insets(camera, navigationBar)
        val button = rule.onNodeWithText("이번 충전 동안 끄기").fetchSemanticsNode().boundsInRoot
        for (i in 0..2) {
            val control = rule.onNodeWithTag("preset-media-$i").fetchSemanticsNode().boundsInRoot
            assertFalse("button $button overlaps control $i $control", control.overlaps(button))
        }
        session.release()
    }

    @Config(qualifiers = S21_LAND) @Test fun chargingLand() = chargingButtonClearsMusicControls(Camera.Left)
    @Config(qualifiers = S21_LAND) @Test fun chargingLandCameraRight() = chargingButtonClearsMusicControls(Camera.Right)
    @Config(qualifiers = S21_LAND) @Test fun chargingLandNavigationBar() = chargingButtonClearsMusicControls(Camera.Left, true)
    @Config(qualifiers = S21_PORT) @Test fun chargingPort() = chargingButtonClearsMusicControls(Camera.Top)
    @Config(qualifiers = S21_PORT) @Test fun chargingPortNavigationBar() = chargingButtonClearsMusicControls(Camera.Top, true)
    @Config(qualifiers = S21_PLUS_LAND) @Test fun chargingPlusLand() = chargingButtonClearsMusicControls(Camera.Left)
    @Config(qualifiers = S21_PLUS_PORT) @Test fun chargingPlusPort() = chargingButtonClearsMusicControls(Camera.Top)
    @Config(qualifiers = "w896dp-h384dp-land-450dpi") @Test fun chargingFlipLand() = chargingButtonClearsMusicControls(null)
    @Config(qualifiers = "w384dp-h896dp-port-450dpi") @Test fun chargingFlipPort() = chargingButtonClearsMusicControls(null)
    @Config(qualifiers = "w337dp-h373dp-port-450dpi") @Test fun chargingFlipCover() = chargingButtonClearsMusicControls(null)
    @Config(qualifiers = "w701dp-h444dp-land-450dpi") @Test fun chargingFoldCover() = chargingButtonClearsMusicControls(null)
    @Config(qualifiers = "w444dp-h701dp-port-450dpi") @Test fun chargingFoldCoverPort() = chargingButtonClearsMusicControls(null)

    @Config(qualifiers = "w373dp-h337dp-land-450dpi") @Test fun chargingFlipCoverRotated() = chargingButtonClearsMusicControls(null)
    @Config(qualifiers = "w870dp-h657dp-land-450dpi") @Test fun chargingFoldInnerLand() = chargingButtonClearsMusicControls(null)
    @Config(qualifiers = "w657dp-h870dp-port-450dpi") @Test fun chargingFoldInnerPort() = chargingButtonClearsMusicControls(null)

    private fun shootCharging(name: String, camera: Camera) {
        SettingsStore(context).update { putString(SettingsStore.COVER_DESIGN, PresetDesign.HangulWordClock.id) }
        rule.setContent {
            view = LocalView.current
            CompositionLocalProvider(LocalStandbySources provides FixedSources()) {
                StandbyScreen(posture = Posture.Flat, onOpenSettings = {}, onBrightness = {}, onPauseCharging = {})
            }
        }
        rule.waitForIdle()
        insets(camera)
        rule.onRoot().captureRoboImage("screenshots/$name.png")
    }

    @Config(qualifiers = S21_LAND) @Test fun kLandCharging() = shootCharging("s21_land_k_charging", Camera.Left)
    @Config(qualifiers = S21_PORT) @Test fun kPortCharging() = shootCharging("s21_port_k_charging", Camera.Top)

    private val k = PresetDesign.HangulWordClock
    private val i = PresetDesign.PlayDotMono
    private val j = PresetDesign.PlayDotMonoWeather

    @Config(qualifiers = S21_PORT) @Test fun kPort() = shoot("s21_port_k_clock", k, Camera.Top, State.Clock)
    @Config(qualifiers = S21_PORT) @Test fun kPortRested() = shoot("s21_port_k_rested", k, Camera.Top, State.Rested)
    @Config(qualifiers = S21_PORT) @Test fun kPortNight() = shoot("s21_port_k_night", k, Camera.Top, State.Night)
    @Config(qualifiers = S21_LAND) @Test fun kLand() = shoot("s21_land_k_clock", k, Camera.Left, State.Clock)
    @Config(qualifiers = S21_LAND) @Test fun kLandRested() = shoot("s21_land_k_rested", k, Camera.Left, State.Rested)
    @Config(qualifiers = S21_LAND) @Test fun kLandNight() = shoot("s21_land_k_night", k, Camera.Left, State.Night)
    @Config(qualifiers = S21_LAND) @Test fun kLandCameraRight() = shoot("s21_land_right_k_clock", k, Camera.Right, State.Clock)

    @Config(qualifiers = S21_PORT) @Test fun iPort() = shoot("s21_port_i_clock", i, Camera.Top, State.Clock)
    @Config(qualifiers = S21_PORT) @Test fun iPortRested() = shoot("s21_port_i_rested", i, Camera.Top, State.Rested)
    @Config(qualifiers = S21_PORT) @Test fun iPortNight() = shoot("s21_port_i_night", i, Camera.Top, State.Night)
    @Config(qualifiers = S21_LAND) @Test fun iLand() = shoot("s21_land_i_clock", i, Camera.Left, State.Clock)
    @Config(qualifiers = S21_LAND) @Test fun iLandRested() = shoot("s21_land_i_rested", i, Camera.Left, State.Rested)
    @Config(qualifiers = S21_LAND) @Test fun iLandNight() = shoot("s21_land_i_night", i, Camera.Left, State.Night)

    @Config(qualifiers = S21_PORT) @Test fun jPort() = shoot("s21_port_j_clock", j, Camera.Top, State.Clock)
    @Config(qualifiers = S21_PORT) @Test fun jPortRested() = shoot("s21_port_j_rested", j, Camera.Top, State.Rested)
    @Config(qualifiers = S21_PORT) @Test fun jPortNight() = shoot("s21_port_j_night", j, Camera.Top, State.Night)
    @Config(qualifiers = S21_LAND) @Test fun jLand() = shoot("s21_land_j_clock", j, Camera.Left, State.Clock)
    @Config(qualifiers = S21_LAND) @Test fun jLandRested() = shoot("s21_land_j_rested", j, Camera.Left, State.Rested)
    @Config(qualifiers = S21_LAND) @Test fun jLandNight() = shoot("s21_land_j_night", j, Camera.Left, State.Night)

    @Config(qualifiers = S21_PLUS_PORT) @Test fun plusPort() = shoot("s21plus_port_k_clock", k, Camera.Top, State.Clock)
    @Config(qualifiers = S21_PLUS_PORT) @Test fun plusPortRested() = shoot("s21plus_port_k_rested", k, Camera.Top, State.Rested)
    @Config(qualifiers = S21_PLUS_PORT) @Test fun plusPortNight() = shoot("s21plus_port_k_night", k, Camera.Top, State.Night)
    @Config(qualifiers = S21_PLUS_LAND) @Test fun plusLand() = shoot("s21plus_land_k_clock", k, Camera.Left, State.Clock)
    @Config(qualifiers = S21_PLUS_LAND) @Test fun plusLandRested() = shoot("s21plus_land_k_rested", k, Camera.Left, State.Rested)
    @Config(qualifiers = S21_PLUS_LAND) @Test fun plusLandNight() = shoot("s21plus_land_k_night", k, Camera.Left, State.Night)
}
