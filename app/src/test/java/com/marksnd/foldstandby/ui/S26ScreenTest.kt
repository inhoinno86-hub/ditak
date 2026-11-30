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
 * 갤럭시 S26 계열(접히지 않는 폰, 가로 거치대, Android 16 · One UI 8.5로 출시). 구멍 카메라는 cutout 32dp로 넣는다.
 *   S26            6.3" 1080×2340(19.5:9), 기본 480dpi(DPR 3) → 360×780dp
 *   S26+ · 울트라   6.7"·6.9" 1440×3120(QHD+), 560dpi(DPR 3.5) → 412×891dp
 * dp 값은 브라우저 뷰포트 자료(yesviz) 기준. S21과 달리 S26+·울트라는 S21+보다 넓은 412dp다.
 */
private const val S26_PORT = "w360dp-h780dp-port-480dpi"
private const val S26_LAND = "w780dp-h360dp-land-480dpi"
private const val S26_PLUS_PORT = "w412dp-h891dp-port-560dpi"
private const val S26_PLUS_LAND = "w891dp-h412dp-land-560dpi"
private const val CAMERA_DP = 32

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class S26ScreenTest {
    @get:Rule val rule = createComposeRule()
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var view: View

    // S21ScreenTest의 최상위 Camera·State와 클래스 이름이 겹치지 않게 안쪽에 둔다.
    private enum class Camera { Top, Left, Right }
    private enum class State { Clock, Rested, Night }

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
        val session = MediaSession(context, "s26-charging")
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

    @Config(qualifiers = S26_LAND) @Test fun chargingLand() = chargingButtonClearsMusicControls(Camera.Left)
    @Config(qualifiers = S26_LAND) @Test fun chargingLandCameraRight() = chargingButtonClearsMusicControls(Camera.Right)
    @Config(qualifiers = S26_LAND) @Test fun chargingLandNavigationBar() = chargingButtonClearsMusicControls(Camera.Left, true)
    @Config(qualifiers = S26_PORT) @Test fun chargingPort() = chargingButtonClearsMusicControls(Camera.Top)
    @Config(qualifiers = S26_PORT) @Test fun chargingPortNavigationBar() = chargingButtonClearsMusicControls(Camera.Top, true)
    @Config(qualifiers = S26_PLUS_LAND) @Test fun chargingPlusLand() = chargingButtonClearsMusicControls(Camera.Left)
    @Config(qualifiers = S26_PLUS_LAND) @Test fun chargingPlusLandNavigationBar() = chargingButtonClearsMusicControls(Camera.Left, true)
    @Config(qualifiers = S26_PLUS_PORT) @Test fun chargingPlusPort() = chargingButtonClearsMusicControls(Camera.Top)
    @Config(qualifiers = S26_PLUS_PORT) @Test fun chargingPlusPortNavigationBar() = chargingButtonClearsMusicControls(Camera.Top, true)

    private val k = PresetDesign.HangulWordClock
    private val i = PresetDesign.PlayDotMono
    private val j = PresetDesign.PlayDotMonoWeather

    @Config(qualifiers = S26_PORT) @Test fun kPort() = shoot("s26_port_k_clock", k, Camera.Top, State.Clock)
    @Config(qualifiers = S26_LAND) @Test fun kLand() = shoot("s26_land_k_clock", k, Camera.Left, State.Clock)
    @Config(qualifiers = S26_PORT) @Test fun kPortRested() = shoot("s26_port_k_rested", k, Camera.Top, State.Rested)
    @Config(qualifiers = S26_LAND) @Test fun kLandRested() = shoot("s26_land_k_rested", k, Camera.Left, State.Rested)
    @Config(qualifiers = S26_PORT) @Test fun kPortNight() = shoot("s26_port_k_night", k, Camera.Top, State.Night)
    @Config(qualifiers = S26_LAND) @Test fun kLandNight() = shoot("s26_land_k_night", k, Camera.Left, State.Night)
    @Config(qualifiers = S26_PORT) @Test fun iPort() = shoot("s26_port_i_clock", i, Camera.Top, State.Clock)
    @Config(qualifiers = S26_LAND) @Test fun iLand() = shoot("s26_land_i_clock", i, Camera.Left, State.Clock)
    @Config(qualifiers = S26_PORT) @Test fun iPortRested() = shoot("s26_port_i_rested", i, Camera.Top, State.Rested)
    @Config(qualifiers = S26_LAND) @Test fun iLandRested() = shoot("s26_land_i_rested", i, Camera.Left, State.Rested)
    @Config(qualifiers = S26_PORT) @Test fun iPortNight() = shoot("s26_port_i_night", i, Camera.Top, State.Night)
    @Config(qualifiers = S26_LAND) @Test fun iLandNight() = shoot("s26_land_i_night", i, Camera.Left, State.Night)
    @Config(qualifiers = S26_PORT) @Test fun jPort() = shoot("s26_port_j_clock", j, Camera.Top, State.Clock)
    @Config(qualifiers = S26_LAND) @Test fun jLand() = shoot("s26_land_j_clock", j, Camera.Left, State.Clock)
    @Config(qualifiers = S26_PORT) @Test fun jPortRested() = shoot("s26_port_j_rested", j, Camera.Top, State.Rested)
    @Config(qualifiers = S26_LAND) @Test fun jLandRested() = shoot("s26_land_j_rested", j, Camera.Left, State.Rested)
    @Config(qualifiers = S26_PORT) @Test fun jPortNight() = shoot("s26_port_j_night", j, Camera.Top, State.Night)
    @Config(qualifiers = S26_LAND) @Test fun jLandNight() = shoot("s26_land_j_night", j, Camera.Left, State.Night)

    @Config(qualifiers = S26_PLUS_PORT) @Test fun plusKPort() = shoot("s26plus_port_k_clock", k, Camera.Top, State.Clock)
    @Config(qualifiers = S26_PLUS_LAND) @Test fun plusKLand() = shoot("s26plus_land_k_clock", k, Camera.Left, State.Clock)
    @Config(qualifiers = S26_PLUS_PORT) @Test fun plusKPortRested() = shoot("s26plus_port_k_rested", k, Camera.Top, State.Rested)
    @Config(qualifiers = S26_PLUS_LAND) @Test fun plusKLandRested() = shoot("s26plus_land_k_rested", k, Camera.Left, State.Rested)
    @Config(qualifiers = S26_PLUS_PORT) @Test fun plusKPortNight() = shoot("s26plus_port_k_night", k, Camera.Top, State.Night)
    @Config(qualifiers = S26_PLUS_LAND) @Test fun plusKLandNight() = shoot("s26plus_land_k_night", k, Camera.Left, State.Night)
    @Config(qualifiers = S26_PLUS_PORT) @Test fun plusIPort() = shoot("s26plus_port_i_clock", i, Camera.Top, State.Clock)
    @Config(qualifiers = S26_PLUS_LAND) @Test fun plusILand() = shoot("s26plus_land_i_clock", i, Camera.Left, State.Clock)
    @Config(qualifiers = S26_PLUS_PORT) @Test fun plusIPortRested() = shoot("s26plus_port_i_rested", i, Camera.Top, State.Rested)
    @Config(qualifiers = S26_PLUS_LAND) @Test fun plusILandRested() = shoot("s26plus_land_i_rested", i, Camera.Left, State.Rested)
    @Config(qualifiers = S26_PLUS_PORT) @Test fun plusIPortNight() = shoot("s26plus_port_i_night", i, Camera.Top, State.Night)
    @Config(qualifiers = S26_PLUS_LAND) @Test fun plusILandNight() = shoot("s26plus_land_i_night", i, Camera.Left, State.Night)
    @Config(qualifiers = S26_PLUS_PORT) @Test fun plusJPort() = shoot("s26plus_port_j_clock", j, Camera.Top, State.Clock)
    @Config(qualifiers = S26_PLUS_LAND) @Test fun plusJLand() = shoot("s26plus_land_j_clock", j, Camera.Left, State.Clock)
    @Config(qualifiers = S26_PLUS_PORT) @Test fun plusJPortRested() = shoot("s26plus_port_j_rested", j, Camera.Top, State.Rested)
    @Config(qualifiers = S26_PLUS_LAND) @Test fun plusJLandRested() = shoot("s26plus_land_j_rested", j, Camera.Left, State.Rested)
    @Config(qualifiers = S26_PLUS_PORT) @Test fun plusJPortNight() = shoot("s26plus_port_j_night", j, Camera.Top, State.Night)
    @Config(qualifiers = S26_PLUS_LAND) @Test fun plusJLandNight() = shoot("s26plus_land_j_night", j, Camera.Left, State.Night)

    @Config(qualifiers = S26_LAND) @Test fun kLandCameraRight() = shoot("s26_land_right_k_clock", k, Camera.Right, State.Clock)
    @Config(qualifiers = S26_PLUS_LAND) @Test fun plusKLandCameraRight() = shoot("s26plus_land_right_k_clock", k, Camera.Right, State.Clock)
}
