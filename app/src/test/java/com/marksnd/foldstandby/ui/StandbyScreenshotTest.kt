package com.marksnd.foldstandby.ui

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.marksnd.foldstandby.data.HangulFace
import com.marksnd.foldstandby.data.HangulLight
import com.marksnd.foldstandby.data.MediaState
import com.marksnd.foldstandby.data.PresetDesign
import com.marksnd.foldstandby.data.SettingsStore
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
 * 기기 크기·자세별 스탠바이 화면 스냅숏. 값은 FixedSources로 고정한다. 표시 언어는 기본값(한국어), 이름이 _en인 것만 영어.
 *   기준 이미지 만들기:  ./gradlew recordRoborazziDebug
 *   기준과 비교:         ./gradlew verifyRoborazziDebug
 * 이미지는 app/screenshots/에 있다. 화면을 일부러 바꿨으면 기준을 다시 만들고 바뀐 그림을 눈으로 확인한 뒤 커밋한다.
 *
 * 크기(450dpi 기준 dp): 폴드8 커버 701×444, 폴드8 펼침 870×657, 플립8 메인 896×384, 플립8 커버 337×373
 *   좁은 세로: 21:9(폴드7·폴드8 울트라 커버, 플립8 메인) 384×896, 19.5:9(S23 FE·S24 울트라) 384×832
 */
private const val FOLD8_COVER_LAND = "w701dp-h444dp-land-450dpi"
private const val FOLD8_COVER_PORT = "w444dp-h701dp-port-450dpi"
private const val FOLD8_INNER_LAND = "w870dp-h657dp-land-450dpi"
private const val FOLD8_INNER_PORT = "w657dp-h870dp-port-450dpi"
private const val FLIP8_LAND = "w896dp-h384dp-land-450dpi"
private const val FLIP8_PORT = "w384dp-h896dp-port-450dpi"
private const val FLIP8_COVER = "w337dp-h373dp-port-450dpi"
private const val GALAXY_S_PORT = "w384dp-h832dp-port-450dpi"
// 플립7: 메인 2520×1080(플립8 메인과 같음), 커버 948×1048. 밀도는 플립8과 같은 450dpi로 본다.
private const val FLIP7_LAND = "w896dp-h384dp-land-450dpi"
private const val FLIP7_PORT = "w384dp-h896dp-port-450dpi"
private const val FLIP7_COVER = "w337dp-h373dp-port-450dpi"
private const val FLIP7_COVER_ROTATED = "w373dp-h337dp-land-450dpi"

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class StandbyScreenshotTest {
    @get:Rule val composeRule = createComposeRule()

    @Before fun setUp() {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Seoul"))
        Locale.setDefault(Locale.US)
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("standby", Context.MODE_PRIVATE).edit().clear().commit()
        SettingsStore(context).update {
            putString(SettingsStore.COVER_DESIGN, PresetDesign.PlayDotMono.id)
            putBoolean(SettingsStore.SETUP_SEEN, true)
            // 처음 쉴 때 한 번 뜨는 안내는 찍지 않는다.
            putBoolean(SettingsStore.REST_HINT_SEEN, true)
        }
    }

    private fun shoot(
        name: String,
        posture: Posture = Posture.Flat,
        sources: FixedSources = FixedSources(),
        english: Boolean = false,
        fahrenheit: Boolean = false,
        /** 잠자는 시간 끄기를 켜고 화면 시각(9:41)이 그 안에 들게 한다. */
        quiet: Boolean = false,
        /** 동작을 마친 뒤 아무도 만지지 않고 15분이 지난 화면(낮에는 쉬는 화면)을 찍는다. */
        rested: Boolean = false,
        /** 잠자는 시간에 만진 지 10초가 지난 검은 화면. */
        quietBlank: Boolean = false,
        gesture: (() -> Unit)? = null,
    ) {
        // 기본은 한국어. 영어 화면도 몇 장 함께 지킨다.
        if (english) SettingsStore(ApplicationProvider.getApplicationContext()).update { putBoolean(SettingsStore.KOREAN, false) }
        if (fahrenheit) SettingsStore(ApplicationProvider.getApplicationContext()).update { putBoolean(SettingsStore.FAHRENHEIT, true) }
        if (quiet) SettingsStore(ApplicationProvider.getApplicationContext()).update {
            putBoolean(SettingsStore.QUIET_ENABLED, true)
            putInt(SettingsStore.QUIET_START, 9 * 60)
            putInt(SettingsStore.QUIET_END, 10 * 60)
        }
        composeRule.setContent {
            CompositionLocalProvider(LocalStandbySources provides sources) {
                StandbyScreen(posture = posture, onOpenSettings = {}, onBrightness = {})
            }
        }
        composeRule.waitForIdle()
        gesture?.invoke()
        composeRule.waitForIdle()
        if (quietBlank) {
            sources.minutesLater.longValue = 1 // 만진 지 10초가 넘음
            composeRule.waitForIdle()
        }
        if (rested) {
            sources.minutesLater.longValue = 15
            composeRule.waitForIdle()
        }
        composeRule.onRoot().captureRoboImage("screenshots/$name.png")
    }

    private fun nextPage() = composeRule.onRoot().performTouchInput { swipeLeft(startX = width * 0.9f, endX = width * 0.1f) }

    // 잠자는 시간 끄기: 만진 직후 10초 동안 보이는 시각(밝은 방·어두운 방), 그 뒤의 검은 화면, 알람 전 빛은 우선
    @Config(qualifiers = FOLD8_COVER_LAND) @Test fun fold8CoverQuietPeek() = shoot("fold8_cover_land_quiet_peek", quiet = true)
    @Config(qualifiers = FOLD8_COVER_LAND) @Test fun fold8CoverQuietPeekDark() = shoot("fold8_cover_land_quiet_peek_dark", sources = FixedSources(dark = true), quiet = true)
    @Config(qualifiers = FOLD8_COVER_LAND) @Test fun fold8CoverQuietBlank() = shoot("fold8_cover_land_quiet_blank", quiet = true, quietBlank = true)
    @Config(qualifiers = FOLD8_COVER_LAND) @Test fun fold8CoverQuietAlarmGlow() = shoot("fold8_cover_land_quiet_alarm_glow", sources = FixedSources(alarmInMinutes = 5), quiet = true, quietBlank = true)

    // 폴드8 커버 화면
    @Config(qualifiers = FOLD8_COVER_LAND) @Test fun fold8CoverClock() = shoot("fold8_cover_land_clock")
    @Config(qualifiers = FOLD8_COVER_LAND) @Test fun fold8CoverWeather() = shoot("fold8_cover_land_weather") { nextPage() }
    @Config(qualifiers = FOLD8_COVER_LAND) @Test fun fold8CoverMusic() = shoot("fold8_cover_land_music_noaccess", sources = FixedSources(media = MediaState.NoAccess)) { nextPage(); composeRule.waitForIdle(); nextPage() }
    @Config(qualifiers = FOLD8_COVER_LAND) @Test fun fold8CoverNight() = shoot("fold8_cover_land_night", sources = FixedSources(dark = true))
    @Config(qualifiers = FOLD8_COVER_LAND) @Test fun fold8CoverAlarmGlow() = shoot("fold8_cover_land_alarm_glow", sources = FixedSources(alarmInMinutes = 5))
    @Config(qualifiers = FOLD8_COVER_PORT) @Test fun fold8CoverPortrait() = shoot("fold8_cover_port_clock")

    // 폴드8 펼친 화면
    @Config(qualifiers = FOLD8_INNER_PORT) @Test fun fold8InnerTabletop() = shoot("fold8_inner_tabletop", Posture.Tabletop)

    // 플립8
    @Config(qualifiers = FLIP8_LAND) @Test fun flip8Clock() = shoot("flip8_land_clock")
    @Config(qualifiers = FLIP8_PORT) @Test fun flip8Tabletop() = shoot("flip8_tabletop_clock", Posture.Tabletop)
    @Config(qualifiers = FLIP8_COVER) @Test fun flip8Cover() = shoot("flip8_cover_clock")


    // 낮에 10분 넘게 가만히 두면 쉬는 화면: 한 단계 어둡고 큰 숫자는 외곽선(번인 방지)
    @Config(qualifiers = FOLD8_COVER_LAND) @Test fun fold8CoverRestedClock() = shoot("fold8_cover_land_rested_clock", rested = true)
    @Config(qualifiers = FOLD8_COVER_LAND) @Test fun fold8CoverRestedWeather() = shoot("fold8_cover_land_rested_weather", rested = true) { nextPage() }
    @Config(qualifiers = FOLD8_INNER_PORT) @Test fun fold8InnerRestedTabletop() = shoot("fold8_inner_rested_tabletop", Posture.Tabletop, rested = true)

    // 잠긴 동안: 일정 제목은 "일정"
    @Config(qualifiers = FOLD8_INNER_LAND) @Test fun fold8InnerLocked() = shoot("fold8_inner_land_locked", sources = FixedSources(locked = true))

    // 화씨: 세 자리 기온도 잘리지 않아야 한다
    @Config(qualifiers = FOLD8_COVER_LAND) @Test fun fold8CoverWeatherFahrenheit() = shoot("fold8_cover_land_weather_f", sources = FixedSources(hotter = 23), fahrenheit = true) { nextPage() }

    // 디자인 K · 한글 글자 시계
    private fun hangul(light: HangulLight = HangulLight.Bulb) =
        SettingsStore(ApplicationProvider.getApplicationContext()).update {
            putString(SettingsStore.COVER_DESIGN, PresetDesign.HangulWordClock.id)
            putString(SettingsStore.HANGUL_LIGHT, light.id)
        }

    @Config(qualifiers = FOLD8_COVER_PORT) @Test fun hangulCoverPortrait() { hangul(); shoot("hangul_cover_port_bulb") }
    @Config(qualifiers = FOLD8_COVER_PORT) @Test fun hangulCoverPortraitDaylight() { hangul(HangulLight.Daylight); shoot("hangul_cover_port_daylight") }
    @Config(qualifiers = FOLD8_COVER_LAND) @Test fun hangulCoverLandscape() { hangul(); shoot("hangul_cover_land_clock") }
    @Config(qualifiers = FOLD8_COVER_LAND) @Test fun hangulCoverNight() { hangul(); shoot("hangul_cover_land_night", sources = FixedSources(dark = true)) }
    @Config(qualifiers = FOLD8_COVER_LAND) @Test fun hangulCoverRested() { hangul(); shoot("hangul_cover_land_rested", rested = true) }
    @Config(qualifiers = FOLD8_INNER_LAND) @Test fun hangulInnerRested() { hangul(); shoot("hangul_inner_land_rested", rested = true) }

    // 디자인 K, 플립7: 펼쳐서 가로로 눕혀 세우기, 반쯤 접어 세우기, 커버 화면(두 방향) × 평상시·쉬는 화면·야간
    private fun flip7(name: String, posture: Posture = Posture.Flat, rested: Boolean = false, night: Boolean = false) {
        hangul()
        shoot("hangul_flip7_$name", posture, FixedSources(dark = night), rested = rested)
    }

    @Config(qualifiers = FLIP7_LAND) @Test fun hangulFlip7Land() = flip7("land_clock")
    @Config(qualifiers = FLIP7_LAND) @Test fun hangulFlip7LandRested() = flip7("land_rested", rested = true)
    @Config(qualifiers = FLIP7_LAND) @Test fun hangulFlip7LandNight() = flip7("land_night", night = true)
    @Config(qualifiers = FLIP7_PORT) @Test fun hangulFlip7Tabletop() = flip7("tabletop_clock", Posture.Tabletop)
    @Config(qualifiers = FLIP7_PORT) @Test fun hangulFlip7TabletopRested() = flip7("tabletop_rested", Posture.Tabletop, rested = true)
    @Config(qualifiers = FLIP7_PORT) @Test fun hangulFlip7TabletopNight() = flip7("tabletop_night", Posture.Tabletop, night = true)
    @Config(qualifiers = FLIP7_COVER) @Test fun hangulFlip7Cover() = flip7("cover_clock")
    @Config(qualifiers = FLIP7_COVER) @Test fun hangulFlip7CoverRested() = flip7("cover_rested", rested = true)
    @Config(qualifiers = FLIP7_COVER) @Test fun hangulFlip7CoverNight() = flip7("cover_night", night = true)
    @Config(qualifiers = FLIP7_COVER_ROTATED) @Test fun hangulFlip7CoverRotated() = flip7("cover_rotated_clock")
    @Config(qualifiers = FLIP7_COVER_ROTATED) @Test fun hangulFlip7CoverRotatedRested() = flip7("cover_rotated_rested", rested = true)
    @Config(qualifiers = FLIP7_COVER_ROTATED) @Test fun hangulFlip7CoverRotatedNight() = flip7("cover_rotated_night", night = true)

    // 디자인 K 가로 화면의 시계판 4종(산수는 위의 hangul_cover_land_*)
    private fun dial(face: HangulFace) {
        hangul()
        SettingsStore(ApplicationProvider.getApplicationContext()).update { putString(SettingsStore.HANGUL_FACE, face.id) }
    }

    @Config(qualifiers = FOLD8_COVER_LAND) @Test fun hangulFaceMaehwa() { dial(HangulFace.Maehwa); shoot("hangul_face_maehwa_land_clock") }
    @Config(qualifiers = FOLD8_COVER_LAND) @Test fun hangulFaceHak() { dial(HangulFace.Hak); shoot("hangul_face_hak_land_clock") }
    @Config(qualifiers = FOLD8_COVER_LAND) @Test fun hangulFaceYeonkkot() { dial(HangulFace.Yeonkkot); shoot("hangul_face_yeonkkot_land_clock") }
    @Config(qualifiers = FOLD8_COVER_LAND) @Test fun hangulFaceMaehwaRested() { dial(HangulFace.Maehwa); shoot("hangul_face_maehwa_land_rested", rested = true) }
    @Config(qualifiers = FOLD8_COVER_LAND) @Test fun hangulFaceHakRested() { dial(HangulFace.Hak); shoot("hangul_face_hak_land_rested", rested = true) }
    @Config(qualifiers = FOLD8_COVER_LAND) @Test fun hangulFaceYeonkkotRested() { dial(HangulFace.Yeonkkot); shoot("hangul_face_yeonkkot_land_rested", rested = true) }
    @Config(qualifiers = FOLD8_INNER_LAND) @Test fun hangulInnerClock() { hangul(); shoot("hangul_inner_land_clock") }

    // 영어 표시
}
