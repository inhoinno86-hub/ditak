package com.marksnd.foldstandby.ui

import android.content.ComponentName
import android.content.Context
import android.content.pm.ActivityInfo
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
import com.marksnd.foldstandby.StandbyActivity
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
 * 갤럭시 Z 폴드8 시리즈(2026-07 공개, Android 17 · One UI 9로 출시). 밀도는 다른 폴드 테스트처럼 450dpi로 본다.
 *   폴드8 (SM-F971, 국내 이름 "폴드8 와이드")  커버 5.5" 1972×1248(10:16) → 701×444dp
 *                                             안쪽 7.6" 2448×1848(4:3) → 870×657dp, 화면 아래 카메라(DeviceProfile)
 *   폴드8 울트라 (SM-F976)                     커버 6.5" 2520×1080(21:9) → 896×384dp
 *                                             안쪽 8.0" 2504×2256(약 10:9) → 890×802dp, 구멍 카메라
 * 안쪽 화면은 세로로 들면 접힘선이 세로, 옆으로 눕혀 반쯤 접으면(Flex 모드) 접힘선이 가로가 된다.
 *   폴드8은 안쪽 화면이 가로로 길어서 반접기 때 세로 창(657×870), 울트라는 거의 정사각형이라 반접기 때 가로 창(890×802).
 * 구멍 카메라는 cutout 32dp로 넣는다(커버는 세로 위·가로 왼쪽, 울트라 안쪽은 세로 위·가로 오른쪽).
 */
private const val FOLD8_COVER_LAND = "w701dp-h444dp-land-450dpi"
private const val FOLD8_COVER_PORT = "w444dp-h701dp-port-450dpi"
private const val FOLD8_INNER_LAND = "w870dp-h657dp-land-450dpi"
private const val FOLD8_INNER_PORT = "w657dp-h870dp-port-450dpi"
private const val ULTRA_COVER_LAND = "w896dp-h384dp-land-450dpi"
private const val ULTRA_COVER_PORT = "w384dp-h896dp-port-450dpi"
private const val ULTRA_INNER_LAND = "w890dp-h802dp-land-450dpi"
private const val ULTRA_INNER_PORT = "w802dp-h890dp-port-450dpi"
private const val CAMERA_DP = 32

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class Fold8ScreenTest {
    @get:Rule val rule = createComposeRule()
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var view: View

    private enum class Camera { None, Top, Left, Right }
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
                Camera.Right -> Insets.of(0, 0, px, 0)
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
        val session = MediaSession(context, "fold8-charging")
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

    @Config(qualifiers = ULTRA_COVER_LAND) @Test fun chargingUltraCoverLand() = chargingButtonClearsMusicControls(Camera.Left)
    @Config(qualifiers = ULTRA_COVER_LAND) @Test fun chargingUltraCoverLandNavigationBar() = chargingButtonClearsMusicControls(Camera.Left, true)
    @Config(qualifiers = ULTRA_COVER_PORT) @Test fun chargingUltraCoverPort() = chargingButtonClearsMusicControls(Camera.Top)
    @Config(qualifiers = ULTRA_COVER_PORT) @Test fun chargingUltraCoverPortNavigationBar() = chargingButtonClearsMusicControls(Camera.Top, true)
    @Config(qualifiers = ULTRA_INNER_LAND) @Test fun chargingUltraInnerLand() = chargingButtonClearsMusicControls(Camera.Right)
    @Config(qualifiers = ULTRA_INNER_PORT) @Test fun chargingUltraInnerPort() = chargingButtonClearsMusicControls(Camera.Top)
    @Config(qualifiers = ULTRA_INNER_PORT) @Test fun chargingUltraInnerPortNavigationBar() = chargingButtonClearsMusicControls(Camera.Top, true)
    @Config(qualifiers = FOLD8_COVER_LAND) @Test fun chargingFold8CoverLandCamera() = chargingButtonClearsMusicControls(Camera.Left)
    @Config(qualifiers = FOLD8_COVER_PORT) @Test fun chargingFold8CoverPortCamera() = chargingButtonClearsMusicControls(Camera.Top)

    /** 접고 펼 때 StandbyActivity를 다시 만들지 않는다(manifest configChanges). 다시 만들면 쉬는 화면·밝기 같은 상태가 처음으로 돌아간다. */
    @Test fun foldingDoesNotRecreateTheActivity() {
        val info = context.packageManager.getActivityInfo(ComponentName(context, StandbyActivity::class.java), 0)
        val needed = ActivityInfo.CONFIG_SCREEN_SIZE or ActivityInfo.CONFIG_SMALLEST_SCREEN_SIZE or
            ActivityInfo.CONFIG_SCREEN_LAYOUT or ActivityInfo.CONFIG_ORIENTATION or ActivityInfo.CONFIG_DENSITY
        assertEquals("configChanges=${Integer.toHexString(info.configChanges)}", needed, info.configChanges and needed)
    }

    /**
     * 같은 화면 구성(Activity를 다시 만들지 않는 실제 동작)에서 커버 → 안쪽 → 반접기 → 커버로 바꿔도
     * 쉬는 화면 상태가 이어지고, 시계 시각이 그대로다.
     */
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
        // 쉬는 상태가 바뀔 때만 알린다: 처음(false) → 쉼(true) 두 번뿐이다.
        assertTrue("onRest $screens", screens <= 2)

        // 쉬는 중이 아니면 시각이 그대로 다시 보인다.
        sources.minutesLater.longValue = 0
        rule.waitForIdle()
        assertEquals(false, resting)
    }

    @Config(qualifiers = FOLD8_INNER_LAND) @Test fun fold8FoldUnfoldKeepsState() =
        foldUnfoldKeepsState(701 to 444, 870 to 657, 657 to 870, "fold8")
    @Config(qualifiers = ULTRA_INNER_LAND) @Test fun ultraFoldUnfoldKeepsState() =
        foldUnfoldKeepsState(384 to 896, 802 to 890, 890 to 802, "fold8ultra")

    private val k = PresetDesign.HangulWordClock
    private val i = PresetDesign.PlayDotMono
    private val j = PresetDesign.PlayDotMonoWeather

    // 폴드8: 커버(구멍 카메라), 안쪽(화면 아래 카메라라 cutout 없음), 반접기
    @Config(qualifiers = FOLD8_COVER_LAND) @Test fun fold8CoverLandI() = shoot("fold8s_cover_land_i_clock", i, Camera.Left)
    @Config(qualifiers = FOLD8_COVER_LAND) @Test fun fold8CoverLandJ() = shoot("fold8s_cover_land_j_clock", j, Camera.Left)
    @Config(qualifiers = FOLD8_COVER_LAND) @Test fun fold8CoverLandK() = shoot("fold8s_cover_land_k_clock", k, Camera.Left)
    @Config(qualifiers = FOLD8_COVER_PORT) @Test fun fold8CoverPortI() = shoot("fold8s_cover_port_i_clock", i, Camera.Top)
    @Config(qualifiers = FOLD8_COVER_PORT) @Test fun fold8CoverPortJ() = shoot("fold8s_cover_port_j_clock", j, Camera.Top)
    @Config(qualifiers = FOLD8_COVER_PORT) @Test fun fold8CoverPortK() = shoot("fold8s_cover_port_k_clock", k, Camera.Top)
    @Config(qualifiers = FOLD8_INNER_LAND) @Test fun fold8InnerLandI() = shoot("fold8s_inner_land_i_clock", i, Camera.None)
    @Config(qualifiers = FOLD8_INNER_LAND) @Test fun fold8InnerLandJ() = shoot("fold8s_inner_land_j_clock", j, Camera.None)
    @Config(qualifiers = FOLD8_INNER_LAND) @Test fun fold8InnerLandK() = shoot("fold8s_inner_land_k_clock", k, Camera.None)
    @Config(qualifiers = FOLD8_INNER_PORT) @Test fun fold8InnerPortJ() = shoot("fold8s_inner_port_j_clock", j, Camera.None)
    @Config(qualifiers = FOLD8_INNER_PORT) @Test fun fold8InnerPortK() = shoot("fold8s_inner_port_k_clock", k, Camera.None)
    @Config(qualifiers = FOLD8_INNER_PORT) @Test fun fold8TabletopJ() = shoot("fold8s_tabletop_j_clock", j, Camera.None, posture = Posture.Tabletop)
    @Config(qualifiers = FOLD8_INNER_PORT) @Test fun fold8TabletopK() = shoot("fold8s_tabletop_k_clock", k, Camera.None, posture = Posture.Tabletop)

    // 폴드8 울트라: 커버 21:9, 안쪽 거의 정사각형(구멍 카메라), 반접기는 가로 창
    @Config(qualifiers = ULTRA_COVER_LAND) @Test fun ultraCoverLandI() = shoot("fold8ultra_cover_land_i_clock", i, Camera.Left)
    @Config(qualifiers = ULTRA_COVER_LAND) @Test fun ultraCoverLandJ() = shoot("fold8ultra_cover_land_j_clock", j, Camera.Left)
    @Config(qualifiers = ULTRA_COVER_LAND) @Test fun ultraCoverLandK() = shoot("fold8ultra_cover_land_k_clock", k, Camera.Left)
    @Config(qualifiers = ULTRA_COVER_LAND) @Test fun ultraCoverLandKRested() = shoot("fold8ultra_cover_land_k_rested", k, Camera.Left, State.Rested)
    @Config(qualifiers = ULTRA_COVER_PORT) @Test fun ultraCoverPortI() = shoot("fold8ultra_cover_port_i_clock", i, Camera.Top)
    @Config(qualifiers = ULTRA_COVER_PORT) @Test fun ultraCoverPortJ() = shoot("fold8ultra_cover_port_j_clock", j, Camera.Top)
    @Config(qualifiers = ULTRA_COVER_PORT) @Test fun ultraCoverPortK() = shoot("fold8ultra_cover_port_k_clock", k, Camera.Top)
    @Config(qualifiers = ULTRA_INNER_PORT) @Test fun ultraInnerPortI() = shoot("fold8ultra_inner_port_i_clock", i, Camera.Top)
    @Config(qualifiers = ULTRA_INNER_PORT) @Test fun ultraInnerPortJ() = shoot("fold8ultra_inner_port_j_clock", j, Camera.Top)
    @Config(qualifiers = ULTRA_INNER_PORT) @Test fun ultraInnerPortK() = shoot("fold8ultra_inner_port_k_clock", k, Camera.Top)
    @Config(qualifiers = ULTRA_INNER_PORT) @Test fun ultraInnerPortKRested() = shoot("fold8ultra_inner_port_k_rested", k, Camera.Top, State.Rested)
    @Config(qualifiers = ULTRA_INNER_PORT) @Test fun ultraInnerPortKNight() = shoot("fold8ultra_inner_port_k_night", k, Camera.Top, State.Night)
    @Config(qualifiers = ULTRA_INNER_LAND) @Test fun ultraInnerLandI() = shoot("fold8ultra_inner_land_i_clock", i, Camera.Right)
    @Config(qualifiers = ULTRA_INNER_LAND) @Test fun ultraInnerLandJ() = shoot("fold8ultra_inner_land_j_clock", j, Camera.Right)
    @Config(qualifiers = ULTRA_INNER_LAND) @Test fun ultraInnerLandK() = shoot("fold8ultra_inner_land_k_clock", k, Camera.Right)
    @Config(qualifiers = ULTRA_INNER_LAND) @Test fun ultraInnerLandJRested() = shoot("fold8ultra_inner_land_j_rested", j, Camera.Right, State.Rested)
    @Config(qualifiers = ULTRA_INNER_LAND) @Test fun ultraInnerLandJNight() = shoot("fold8ultra_inner_land_j_night", j, Camera.Right, State.Night)
    @Config(qualifiers = ULTRA_INNER_LAND) @Test fun ultraTabletopI() = shoot("fold8ultra_tabletop_i_clock", i, Camera.Right, posture = Posture.Tabletop)
    @Config(qualifiers = ULTRA_INNER_LAND) @Test fun ultraTabletopJ() = shoot("fold8ultra_tabletop_j_clock", j, Camera.Right, posture = Posture.Tabletop)
    @Config(qualifiers = ULTRA_INNER_LAND) @Test fun ultraTabletopK() = shoot("fold8ultra_tabletop_k_clock", k, Camera.Right, posture = Posture.Tabletop)
    @Config(qualifiers = ULTRA_INNER_LAND) @Test fun ultraTabletopKRested() = shoot("fold8ultra_tabletop_k_rested", k, Camera.Right, State.Rested, Posture.Tabletop)
}
