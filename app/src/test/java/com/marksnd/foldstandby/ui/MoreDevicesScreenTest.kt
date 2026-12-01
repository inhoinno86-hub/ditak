package com.marksnd.foldstandby.ui

import android.content.Context
import android.content.res.Configuration
import android.graphics.Insets
import android.media.session.MediaController
import android.media.session.MediaSession
import android.os.SystemClock
import android.view.View
import android.view.WindowInsets
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.marksnd.foldstandby.data.MediaState
import com.marksnd.foldstandby.data.NowPlaying
import com.marksnd.foldstandby.data.PresetDesign
import com.marksnd.foldstandby.data.SettingsStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
 * 2026-12 추가 기기. dp 크기가 이미 테스트하는 기기와 같으면 그 테스트가 지킨다.
 *   S24 · S25                      6.2" 1080×2340, 480dpi → 360×780dp   = S26 (S26ScreenTest)
 *   S24 울트라 · S25+ · S25 울트라 · S25 Edge
 *                                  1440×3120, 560dpi → 412×891dp         = S26+ (S26ScreenTest)
 *   S24+ · S24 FE · S25 FE         기본 FHD+ 1080×2340, 450dpi → 384×832dp (여기, s24plus_)
 *   Z 플립8 (SM-F776)              메인 2520×1080 896×384dp, 커버 4.1" 337×373dp = 플립7과 같은 크기(여기, flip8_)
 *   Z 플립5 (SM-F731)              메인 6.7" 1080×2640, 420dpi → 412×1005dp, 구멍 카메라
 *                                  커버 3.4" 720×748, 420dpi → 274×285dp (밀도는 추정, 아래 설명)
 *   Z 폴드5 (SM-F946)              커버 6.2" 904×2316, 420dpi → 344×882dp, 구멍 카메라
 *                                  안쪽 7.6" 1812×2176, 420dpi → 690×829dp, 화면 아래 카메라(cutout 없음)
 * 폴드5·플립5는 기본 밀도 420dpi(DPR 2.625, 크롬 개발자 도구의 폴드5 커버 344×882와 맞음)로 본다.
 * 플립5 커버의 밀도는 공개 자료가 없어 플립7 커버와 같은 물리 크기당 dp(약 122dp/인치)가 되는 420dpi로 추정했다.
 * 폴드5 안쪽 화면은 세로가 기본 방향이라(접힘선 세로) 옆으로 눕혀 반쯤 접으면 가로 창(829×690)이 된다(폴드8 울트라와 같다).
 */
private const val S24PLUS_PORT = "w384dp-h832dp-port-450dpi"
private const val S24PLUS_LAND = "w832dp-h384dp-land-450dpi"
private const val FLIP8_LAND = "w896dp-h384dp-land-450dpi"
private const val FLIP8_PORT = "w384dp-h896dp-port-450dpi"
private const val FLIP8_COVER = "w337dp-h373dp-port-450dpi"
private const val FLIP5_LAND = "w1005dp-h412dp-land-420dpi"
private const val FLIP5_PORT = "w412dp-h1005dp-port-420dpi"
private const val FLIP5_COVER = "w274dp-h285dp-port-420dpi"
private const val FOLD5_COVER_PORT = "w344dp-h882dp-port-420dpi"
private const val FOLD5_COVER_LAND = "w882dp-h344dp-land-420dpi"
private const val FOLD5_INNER_PORT = "w690dp-h829dp-port-420dpi"
private const val FOLD5_INNER_LAND = "w829dp-h690dp-land-420dpi"
private const val CAMERA_DP = 32

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class MoreDevicesScreenTest {
    @get:Rule val rule = createComposeRule()
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var view: View

    private enum class Camera { None, Top, Left }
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

    private fun insets(camera: Camera, navigationBar: Boolean = false) {
        if (camera == Camera.None && !navigationBar) return
        rule.runOnUiThread {
            val density = view.resources.displayMetrics.density
            val px = (CAMERA_DP * density).toInt()
            val cutout = when (camera) {
                Camera.None -> Insets.NONE
                Camera.Top -> Insets.of(0, px, 0, 0)
                Camera.Left -> Insets.of(px, 0, 0, 0)
            }
            val builder = WindowInsets.Builder().setInsets(WindowInsets.Type.displayCutout(), cutout)
            if (navigationBar) builder.setInsets(WindowInsets.Type.navigationBars(), Insets.of(0, 0, 0, (24 * density).toInt()))
            view.dispatchApplyWindowInsets(builder.build())
        }
        rule.waitForIdle()
    }

    private fun shoot(name: String, design: PresetDesign, camera: Camera, state: State = State.Clock, posture: Posture = Posture.Flat) {
        SettingsStore(context).update { putString(SettingsStore.COVER_DESIGN, design.id) }
        val sources = FixedSources(dark = state == State.Night)
        rule.setContent {
            view = LocalView.current
            CompositionLocalProvider(LocalStandbySources provides sources) {
                StandbyScreen(posture = posture, onOpenSettings = {}, onBrightness = {})
            }
        }
        rule.waitForIdle()
        insets(camera)
        if (state == State.Rested) {
            sources.minutesLater.longValue = 15
            rule.waitForIdle()
        }
        rule.onRoot().captureRoboImage("screenshots/$name.png")
    }

    /** 충전 거치 중: "이번 충전 동안 끄기"가 음악 버튼의 누르는 자리와 겹치지 않는다. */
    private fun chargingButtonClearsMusicControls(camera: Camera, navigationBar: Boolean = false, posture: Posture = Posture.Flat) {
        SettingsStore(context).update { putString(SettingsStore.COVER_DESIGN, PresetDesign.HangulWordClock.id) }
        val session = MediaSession(context, "more-devices-charging")
        val media = MediaState.Playing(NowPlaying("A quiet morning", "Standface Sessions", null, "Test player", true,
            134000, SystemClock.elapsedRealtime(), 0f, 272000, MediaController(context, session.sessionToken)))
        rule.setContent {
            view = LocalView.current
            CompositionLocalProvider(LocalStandbySources provides FixedSources(media = media)) {
                StandbyScreen(posture = posture, onOpenSettings = {}, onBrightness = {}, onPauseCharging = {})
            }
        }
        rule.waitForIdle()
        insets(camera, navigationBar)
        val button = rule.onNodeWithText("이번 충전 동안 끄기").fetchSemanticsNode().boundsInRoot
        for (i in 0..2) {
            val control = rule.onNodeWithTag("preset-media-$i").fetchSemanticsNode().boundsInRoot
            assertFalse("button $button overlaps control $i $control", control.overlaps(button))
        }
        session.release()
    }

    @Config(qualifiers = S24PLUS_LAND) @Test fun chargingS24PlusLand() = chargingButtonClearsMusicControls(Camera.Left)
    @Config(qualifiers = S24PLUS_LAND) @Test fun chargingS24PlusLandNavigationBar() = chargingButtonClearsMusicControls(Camera.Left, true)
    @Config(qualifiers = S24PLUS_PORT) @Test fun chargingS24PlusPort() = chargingButtonClearsMusicControls(Camera.Top)
    @Config(qualifiers = S24PLUS_PORT) @Test fun chargingS24PlusPortNavigationBar() = chargingButtonClearsMusicControls(Camera.Top, true)
    @Config(qualifiers = FLIP5_LAND) @Test fun chargingFlip5Land() = chargingButtonClearsMusicControls(Camera.Left)
    @Config(qualifiers = FLIP5_PORT) @Test fun chargingFlip5Port() = chargingButtonClearsMusicControls(Camera.Top, true)
    @Config(qualifiers = FOLD5_COVER_LAND) @Test fun chargingFold5CoverLand() = chargingButtonClearsMusicControls(Camera.Left)
    @Config(qualifiers = FOLD5_COVER_PORT) @Test fun chargingFold5CoverPort() = chargingButtonClearsMusicControls(Camera.Top, true)
    @Config(qualifiers = FOLD5_INNER_LAND) @Test fun chargingFold5InnerLand() = chargingButtonClearsMusicControls(Camera.None)
    @Config(qualifiers = FOLD5_INNER_PORT) @Test fun chargingFold5InnerPort() = chargingButtonClearsMusicControls(Camera.None, true)

    /** 같은 화면 구성에서 커버 → 안쪽(펼침) → 반접기 → 커버로 바꿔도 쉬는 화면 상태가 이어진다(Fold8ScreenTest와 같은 검사). */
    private fun foldUnfoldKeepsState(cover: Pair<Int, Int>, inner: Pair<Int, Int>, tabletop: Pair<Int, Int>, name: String) {
        SettingsStore(context).update { putString(SettingsStore.COVER_DESIGN, PresetDesign.HangulWordClock.id) }
        val sources = FixedSources()
        var size by mutableStateOf(cover)
        var posture by mutableStateOf(Posture.Flat)
        var resting: Boolean? = null
        var screens = 0
        rule.setContent {
            val base = LocalConfiguration.current
            val (w, h) = size
            val config = Configuration(base).apply {
                screenWidthDp = w
                screenHeightDp = h
                smallestScreenWidthDp = minOf(w, h)
                orientation = if (w > h) Configuration.ORIENTATION_LANDSCAPE else Configuration.ORIENTATION_PORTRAIT
            }
            CompositionLocalProvider(LocalConfiguration provides config, LocalStandbySources provides sources) {
                Box(Modifier.requiredSize(w.dp, h.dp)) {
                    StandbyScreen(posture = posture, onOpenSettings = {}, onBrightness = {}, onRest = { resting = it; screens++ })
                }
            }
        }
        rule.waitForIdle()
        assertEquals(false, resting)
        sources.minutesLater.longValue = 15
        rule.waitForIdle()
        assertEquals(true, resting)

        size = inner
        rule.waitForIdle()
        assertEquals("펼친 뒤에도 쉬는 화면", true, resting)
        rule.onRoot().captureRoboImage("screenshots/${name}_unfold_rested.png")

        posture = Posture.Tabletop
        size = tabletop
        rule.waitForIdle()
        assertEquals("반쯤 접은 뒤에도 쉬는 화면", true, resting)

        posture = Posture.Flat
        size = cover
        rule.waitForIdle()
        assertEquals("다시 접은 뒤에도 쉬는 화면", true, resting)
        assertTrue("onRest $screens", screens <= 2)

        sources.minutesLater.longValue = 0
        rule.waitForIdle()
        assertEquals(false, resting)
    }

    @Config(qualifiers = FOLD5_INNER_LAND) @Test fun fold5FoldUnfoldKeepsState() =
        foldUnfoldKeepsState(344 to 882, 690 to 829, 829 to 690, "fold5")
    @Config(qualifiers = FLIP5_PORT) @Test fun flip5FoldUnfoldKeepsState() =
        foldUnfoldKeepsState(274 to 285, 412 to 1005, 412 to 1005, "flip5")

    private val k = PresetDesign.HangulWordClock
    private val i = PresetDesign.PlayDotMono
    private val j = PresetDesign.PlayDotMonoWeather

    // S24+ · S24 FE · S25 FE (384×832dp)
    @Config(qualifiers = S24PLUS_PORT) @Test fun s24PlusPortI() = shoot("s24plus_port_i_clock", i, Camera.Top)
    @Config(qualifiers = S24PLUS_PORT) @Test fun s24PlusPortJ() = shoot("s24plus_port_j_clock", j, Camera.Top)
    @Config(qualifiers = S24PLUS_PORT) @Test fun s24PlusPortK() = shoot("s24plus_port_k_clock", k, Camera.Top)
    @Config(qualifiers = S24PLUS_PORT) @Test fun s24PlusPortKRested() = shoot("s24plus_port_k_rested", k, Camera.Top, State.Rested)
    @Config(qualifiers = S24PLUS_PORT) @Test fun s24PlusPortJNight() = shoot("s24plus_port_j_night", j, Camera.Top, State.Night)
    @Config(qualifiers = S24PLUS_LAND) @Test fun s24PlusLandI() = shoot("s24plus_land_i_clock", i, Camera.Left)
    @Config(qualifiers = S24PLUS_LAND) @Test fun s24PlusLandJ() = shoot("s24plus_land_j_clock", j, Camera.Left)
    @Config(qualifiers = S24PLUS_LAND) @Test fun s24PlusLandK() = shoot("s24plus_land_k_clock", k, Camera.Left)
    @Config(qualifiers = S24PLUS_LAND) @Test fun s24PlusLandIRested() = shoot("s24plus_land_i_rested", i, Camera.Left, State.Rested)
    @Config(qualifiers = S24PLUS_LAND) @Test fun s24PlusLandKNight() = shoot("s24plus_land_k_night", k, Camera.Left, State.Night)

    // Z 플립8: 플립7과 같은 크기지만 I·J·K 세 디자인을 모두 찍어 둔다.
    @Config(qualifiers = FLIP8_LAND) @Test fun flip8LandI() = shoot("flip8_land_i_clock", i, Camera.Left)
    @Config(qualifiers = FLIP8_LAND) @Test fun flip8LandJ() = shoot("flip8_land_j_clock", j, Camera.Left)
    @Config(qualifiers = FLIP8_LAND) @Test fun flip8LandK() = shoot("flip8_land_k_clock", k, Camera.Left)
    @Config(qualifiers = FLIP8_PORT) @Test fun flip8TabletopJ() = shoot("flip8_tabletop_j_clock", j, Camera.Top, posture = Posture.Tabletop)
    @Config(qualifiers = FLIP8_PORT) @Test fun flip8TabletopK() = shoot("flip8_tabletop_k_clock", k, Camera.Top, posture = Posture.Tabletop)
    @Config(qualifiers = FLIP8_COVER) @Test fun flip8CoverI() = shoot("flip8_cover_i_clock", i, Camera.None)
    @Config(qualifiers = FLIP8_COVER) @Test fun flip8CoverJ() = shoot("flip8_cover_j_clock", j, Camera.None)
    @Config(qualifiers = FLIP8_COVER) @Test fun flip8CoverK() = shoot("flip8_cover_k_clock", k, Camera.None)

    // Z 플립5: 메인은 22:9로 플립7·8(21:9)보다 길고, 커버는 훨씬 작다.
    @Config(qualifiers = FLIP5_LAND) @Test fun flip5LandI() = shoot("flip5_land_i_clock", i, Camera.Left)
    @Config(qualifiers = FLIP5_LAND) @Test fun flip5LandJ() = shoot("flip5_land_j_clock", j, Camera.Left)
    @Config(qualifiers = FLIP5_LAND) @Test fun flip5LandK() = shoot("flip5_land_k_clock", k, Camera.Left)
    @Config(qualifiers = FLIP5_LAND) @Test fun flip5LandKRested() = shoot("flip5_land_k_rested", k, Camera.Left, State.Rested)
    @Config(qualifiers = FLIP5_LAND) @Test fun flip5LandJNight() = shoot("flip5_land_j_night", j, Camera.Left, State.Night)
    @Config(qualifiers = FLIP5_PORT) @Test fun flip5TabletopI() = shoot("flip5_tabletop_i_clock", i, Camera.Top, posture = Posture.Tabletop)
    @Config(qualifiers = FLIP5_PORT) @Test fun flip5TabletopJ() = shoot("flip5_tabletop_j_clock", j, Camera.Top, posture = Posture.Tabletop)
    @Config(qualifiers = FLIP5_PORT) @Test fun flip5TabletopK() = shoot("flip5_tabletop_k_clock", k, Camera.Top, posture = Posture.Tabletop)
    @Config(qualifiers = FLIP5_PORT) @Test fun flip5TabletopKRested() = shoot("flip5_tabletop_k_rested", k, Camera.Top, State.Rested, Posture.Tabletop)
    @Config(qualifiers = FLIP5_COVER) @Test fun flip5CoverI() = shoot("flip5_cover_i_clock", i, Camera.None)
    @Config(qualifiers = FLIP5_COVER) @Test fun flip5CoverJ() = shoot("flip5_cover_j_clock", j, Camera.None)
    @Config(qualifiers = FLIP5_COVER) @Test fun flip5CoverK() = shoot("flip5_cover_k_clock", k, Camera.None)
    @Config(qualifiers = FLIP5_COVER) @Test fun flip5CoverKRested() = shoot("flip5_cover_k_rested", k, Camera.None, State.Rested)
    @Config(qualifiers = FLIP5_COVER) @Test fun flip5CoverINight() = shoot("flip5_cover_i_night", i, Camera.None, State.Night)

    // Z 폴드5: 커버 23.1:9(구멍 카메라), 안쪽 거의 정사각형(화면 아래 카메라), 반접기는 가로 창
    @Config(qualifiers = FOLD5_COVER_PORT) @Test fun fold5CoverPortI() = shoot("fold5_cover_port_i_clock", i, Camera.Top)
    @Config(qualifiers = FOLD5_COVER_PORT) @Test fun fold5CoverPortJ() = shoot("fold5_cover_port_j_clock", j, Camera.Top)
    @Config(qualifiers = FOLD5_COVER_PORT) @Test fun fold5CoverPortK() = shoot("fold5_cover_port_k_clock", k, Camera.Top)
    @Config(qualifiers = FOLD5_COVER_LAND) @Test fun fold5CoverLandI() = shoot("fold5_cover_land_i_clock", i, Camera.Left)
    @Config(qualifiers = FOLD5_COVER_LAND) @Test fun fold5CoverLandJ() = shoot("fold5_cover_land_j_clock", j, Camera.Left)
    @Config(qualifiers = FOLD5_COVER_LAND) @Test fun fold5CoverLandK() = shoot("fold5_cover_land_k_clock", k, Camera.Left)
    @Config(qualifiers = FOLD5_COVER_LAND) @Test fun fold5CoverLandKRested() = shoot("fold5_cover_land_k_rested", k, Camera.Left, State.Rested)
    @Config(qualifiers = FOLD5_INNER_PORT) @Test fun fold5InnerPortI() = shoot("fold5_inner_port_i_clock", i, Camera.None)
    @Config(qualifiers = FOLD5_INNER_PORT) @Test fun fold5InnerPortJ() = shoot("fold5_inner_port_j_clock", j, Camera.None)
    @Config(qualifiers = FOLD5_INNER_PORT) @Test fun fold5InnerPortK() = shoot("fold5_inner_port_k_clock", k, Camera.None)
    @Config(qualifiers = FOLD5_INNER_LAND) @Test fun fold5InnerLandI() = shoot("fold5_inner_land_i_clock", i, Camera.None)
    @Config(qualifiers = FOLD5_INNER_LAND) @Test fun fold5InnerLandJ() = shoot("fold5_inner_land_j_clock", j, Camera.None)
    @Config(qualifiers = FOLD5_INNER_LAND) @Test fun fold5InnerLandK() = shoot("fold5_inner_land_k_clock", k, Camera.None)
    @Config(qualifiers = FOLD5_INNER_LAND) @Test fun fold5InnerLandJRested() = shoot("fold5_inner_land_j_rested", j, Camera.None, State.Rested)
    @Config(qualifiers = FOLD5_INNER_LAND) @Test fun fold5InnerLandKNight() = shoot("fold5_inner_land_k_night", k, Camera.None, State.Night)
    @Config(qualifiers = FOLD5_INNER_LAND) @Test fun fold5TabletopI() = shoot("fold5_tabletop_i_clock", i, Camera.None, posture = Posture.Tabletop)
    @Config(qualifiers = FOLD5_INNER_LAND) @Test fun fold5TabletopJ() = shoot("fold5_tabletop_j_clock", j, Camera.None, posture = Posture.Tabletop)
    @Config(qualifiers = FOLD5_INNER_LAND) @Test fun fold5TabletopK() = shoot("fold5_tabletop_k_clock", k, Camera.None, posture = Posture.Tabletop)
    @Config(qualifiers = FOLD5_INNER_LAND) @Test fun fold5TabletopKRested() = shoot("fold5_tabletop_k_rested", k, Camera.None, State.Rested, Posture.Tabletop)
}
