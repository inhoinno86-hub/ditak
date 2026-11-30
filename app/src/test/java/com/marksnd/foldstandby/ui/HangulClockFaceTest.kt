package com.marksnd.foldstandby.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.marksnd.foldstandby.R
import com.marksnd.foldstandby.data.*
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class HangulClockFaceTest {
    @get:Rule val rule = createComposeRule()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val design = PresetDesign.HangulWordClock

    @Before fun clear() {
        context.getSharedPreferences("standby", Context.MODE_PRIVATE).edit().clear().commit()
        sunLocationPrefs(context).edit().clear().commit()
    }

    @Test fun bundledFontsHaveEveryLetterTheClockUses() {
        val used = (0..23).flatMap { h -> (0..59).map { m -> HangulClockRules.sentence(h, m) } }
            .joinToString("").filter { it != ' ' }.toSet() + HangulClockRules.GRID.toSet()
        for (id in listOf(R.font.ebs_hunminjeongeum_r, R.font.ebs_hunminjeongeum_l)) {
            val paint = Paint().apply { typeface = context.resources.getFont(id) }
            used.forEach { assertTrue("$it", paint.hasGlyph(it.toString())) }
        }
        val digits = Paint().apply { typeface = context.resources.getFont(R.font.clock_digits) }
        ('0'..'9').forEach { assertTrue("$it", digits.hasGlyph(it.toString())) }
    }

    /** 시계 영역은 날짜·날씨·배터리·음악 자리를 침범하지 않고 화면 안에 있다. */
    @Test fun clockStaysInsideTheClockArea() {
        for (view in PresetViewport.entries) for (sentence in listOf(false, true)) {
            val layout = hangulLayout(view, sentence)
            val g = layout.grid
            val bottom = layout.sentenceBaseline?.let { it + layout.sentenceSize * .3f } ?: (g.y + g.height)
            val name = "$view sentence=$sentence"
            val music = presetLayout(view).music
            assertTrue(name, g.x >= 0 && g.y >= 0 && g.x + g.width <= view.width && bottom <= view.height)
            // 커버 가로는 정보 열이 오른쪽, 나머지는 음악이 아래.
            if (view == PresetViewport.CoverLandscape) assertTrue(name, g.x + g.width <= music.x)
            else assertTrue(name, bottom <= music.y)
            val headerBottom = when (view) {
                PresetViewport.CoverPortrait -> 156f
                PresetViewport.InnerLandscape -> 164f
                PresetViewport.InnerPortrait -> 170f
                PresetViewport.CoverLandscape -> 0f
            }
            assertTrue(name, g.y >= headerBottom && (layout.analog?.let { it.cy - it.radius >= headerBottom } ?: true))
            layout.analog?.let {
                assertTrue(name, it.cx - it.radius >= 0 && it.cx + it.radius <= g.x && it.cy + it.radius <= view.height)
            }
        }
    }

    /** 플립 반접기: 번인 방지 이동을 해도 글자판은 접힘선 위, 문장은 아래. 다른 화면 배치는 그대로. */
    @Test fun flipTabletopKeepsTheWholeGridAboveTheHinge() {
        val view = PresetViewport.CoverPortrait
        // 플립7 메인 1080×2520px, 450dpi: 이동 범위 16dp=45px, 논리 단위 1 = (1080-90)/540 px.
        val margin = 45f / ((1080f - 90f) / view.width)
        val hinge = view.height / 2
        for (sentence in listOf(false, true)) {
            val layout = hangulLayout(view, sentence, tabletop = true)
            assertTrue(layout.grid.y >= 156f && layout.grid.y + layout.grid.height + margin <= hinge)
            layout.sentenceBaseline?.let { assertTrue(it - layout.sentenceSize - margin >= hinge) }
            assertNull(layout.analog)
        }
        assertEquals(hangulLayout(PresetViewport.CoverLandscape, true), hangulLayout(PresetViewport.CoverLandscape, true, tabletop = true))
    }

    /**
     * 폴드 안쪽 화면 반접기(폴드8은 세로 창, 폴드8 울트라는 가로 창): 번인 방지 이동을 해도
     * 글자판과 아날로그 시계는 접힘선 위, 문장은 아래. 반접기가 아니면 배치는 그대로.
     */
    @Test fun foldInnerTabletopKeepsTheGridAboveTheHinge() {
        // 이동 범위: 폴드8 반접기(657dp 폭) 16dp = 16/(657/984) ≈ 24단위, 울트라(890dp 폭) 20dp = 20/(890/1092) ≈ 25단위.
        val margin = 25f
        for (view in listOf(PresetViewport.InnerPortrait, PresetViewport.InnerLandscape)) {
            val hinge = view.height / 2
            for (sentence in listOf(false, true)) {
                val layout = hangulLayout(view, sentence, tabletop = true)
                assertTrue("${view.name} grid ${layout.grid}", layout.grid.y >= margin && layout.grid.y + layout.grid.height + margin <= hinge)
                assertTrue(layout.grid.x >= 0f && layout.grid.x + layout.grid.width <= view.width)
                layout.analog?.let { assertTrue("${view.name} dial $it", it.cy - it.radius >= margin && it.cy + it.radius + margin <= hinge) }
                layout.sentenceBaseline?.let { assertTrue(it - layout.sentenceSize - margin >= hinge) }
            }
            assertTrue(view.name, hangulLayout(view, true) != hangulLayout(view, true, tabletop = true))
        }
        assertNull(hangulLayout(PresetViewport.InnerPortrait, true, tabletop = true).analog)
        assertTrue(hangulLayout(PresetViewport.InnerLandscape, true, tabletop = true).analog != null)
    }

    @Test fun everyLandscapeHasTheAnalogDial() {
        val landscape = listOf(PresetViewport.CoverLandscape, PresetViewport.InnerLandscape)
        for (view in PresetViewport.entries) {
            assertEquals(view.name, view in landscape, hangulLayout(view, sentence = true).analog != null)
            assertNotNull(hangulLayout(view, sentence = true).sentenceBaseline)
            assertNull(hangulLayout(view, sentence = false).sentenceBaseline)
        }
    }

    @Test fun fourDialsAreSelectableSurviveReloadAndColourTheDayBackground() {
        assertEquals(listOf("sansu", "maehwa", "hak", "yeonkkot"), HangulFace.entries.map { it.id })
        assertEquals(HangulFace.Sansu, SettingsStore(context).read().hangul.face)
        SettingsStore(context).update { putString(SettingsStore.HANGUL_FACE, "from-the-future") }
        assertEquals(HangulFace.Sansu, SettingsStore(context).read().hangul.face)
        for (face in HangulFace.entries) {
            SettingsStore(context).update { putString(SettingsStore.HANGUL_FACE, face.id) }
            assertEquals(face, SettingsStore(context).read().hangul.face)
        }
        assertEquals(4, HangulFace.entries.map { it.dialColor }.toSet().size)
    }

    /** 시계판 4종 모두 두 가로 화면의 평상시·쉬는·야간에서 그려지고 서로 다르며, 시각을 따라 바늘이 움직인다. */
    @Test fun everyDialRendersAndFollowsTheTime() {
        for (view in listOf(PresetViewport.CoverLandscape, PresetViewport.InnerLandscape)) {
            for (palette in listOf(design.dayPalette(), design.palette(true))) {
                fun render(face: HangulFace, hour: Int, minute: Int) =
                    Bitmap.createBitmap(view.width.toInt(), view.height.toInt(), Bitmap.Config.ARGB_8888).also {
                        val dial = hangulLayout(view, true).analog!!
                        HangulDialPainter(context, face, palette).draw(Canvas(it), dial, hour, minute)
                    }
                val renders = HangulFace.entries.map { render(it, 10, 10) }
                for (a in renders.indices) for (b in a + 1 until renders.size) assertFalse(renders[a].sameAs(renders[b]))
                assertFalse(renders[0].sameAs(render(HangulFace.Sansu, 10, 11)))
            }
        }
    }

    @Test fun nightUsesTheRedPaletteAndDayUsesTheChosenLight() {
        val day = hangulColors(HangulLight.Bulb, design.palette(night = false))
        val night = hangulColors(HangulLight.Daylight, design.palette(night = true))
        assertEquals(0xFFFFD9A6.toInt(), day.lit.toArgb())
        assertEquals(design.palette(night = true).primary, night.lit)
        assertNotEquals(day.lit, hangulColors(HangulLight.Daylight, design.palette(night = false)).lit)
    }

    /** I·J와 같은 정보 영역: 시계 자리를 뺀 픽셀이 같다. */
    @Test fun dateWeatherBatteryAndMusicAreIdenticalToPlayDot() {
        val sources = FixedSources()
        val content = PresetContent(sources.nowTime.toLocalDate(), sources.weatherState, MediaState.Idle,
            BatteryInfo(72, 0), sources.agendaState, null, true, true, false, true, false)
        val time = sources.nowTime.toInstant().toEpochMilli()
        for (view in PresetViewport.entries) {
            fun render(hangul: Boolean): Bitmap {
                val palette = design.dayPalette()
                val clock = if (hangul) HangulClockPainter(context, view, content.hangul, palette) else null
                return Bitmap.createBitmap(view.width.toInt(), view.height.toInt(), Bitmap.Config.ARGB_8888).also {
                    val canvas = Canvas(it)
                    canvas.drawColor(palette.onAccent.toArgb())
                    PlayDotPainter(context, view, content, palette, clockOverride = clock?.let { c -> c::draw }).draw(canvas, time)
                }
            }
            val dots = render(false)
            val words = render(true)
            val music = presetLayout(view).music
            val areas = if (view == PresetViewport.CoverLandscape) listOf(DesignBox(995f, 0f, 265f, 540f))
            else listOf(DesignBox(0f, 0f, view.width, if (view == PresetViewport.CoverPortrait) 156f else 164f),
                DesignBox(0f, music.y, view.width, view.height - music.y))
            for (a in areas) for (y in a.y.toInt() until (a.y + a.height).toInt()) for (x in a.x.toInt() until (a.x + a.width).toInt()) {
                // 유리판 그림자의 눈에 보이지 않는 끝자락(채널당 2 이하)만 허용한다.
                val p = dots.getPixel(x, y)
                val q = words.getPixel(x, y)
                val delta = maxOf(abs((p shr 16 and 255) - (q shr 16 and 255)), abs((p shr 8 and 255) - (q shr 8 and 255)), abs((p and 255) - (q and 255)))
                assertTrue("$view $x,$y differs by $delta", delta <= 2)
            }
            assertFalse(view.name, dots.sameAs(words))
        }
    }

    @Test fun periodsUseFixedHoursUnlessSunIsChosenAndAreRecomputedAtMidnight() {
        val kst = ZoneId.of("Asia/Seoul")
        val seoul = Coords(37.6, 127.0)
        fun painter(options: HangulOptions, coords: Coords?) =
            HangulClockPainter(context, PresetViewport.CoverPortrait, options, design.dayPalette(), sunAt = coords)
        val winter = ZonedDateTime.of(2026, 12, 22, 12, 0, 0, 0, kst)
        assertEquals(DayBounds.Fixed, painter(HangulOptions(), seoul).boundsFor(winter))
        val sun = HangulOptions(sunPeriods = true)
        assertEquals(DayBounds.Fixed, painter(sun, null).boundsFor(winter))
        // 날짜가 바뀌어 경계가 달라지는 첫 날을 찾아, 같은 painter가 자정에 따라가는지 본다.
        var day = LocalDate.of(2027, 1, 1)
        while (sunBounds(day, seoul, kst) == sunBounds(day.plusDays(1), seoul, kst)) day = day.plusDays(1)
        val painter = painter(sun, seoul)
        val before = painter.boundsFor(day.atTime(23, 59).atZone(kst))
        val after = painter.boundsFor(day.plusDays(1).atTime(0, 0).atZone(kst))
        assertEquals(sunBounds(day, seoul, kst), before)
        assertEquals(sunBounds(day.plusDays(1), seoul, kst), after)
        assertNotEquals(before, after)
        // 시간대가 바뀌어 좌표와 맞지 않으면 고정 시각
        assertEquals(DayBounds.Fixed, painter.boundsFor(day.atTime(12, 0).atZone(ZoneId.of("UTC"))))
    }

    @Test fun sunLocationIsStoredRoundedKeptWhenNotFoundAndClearedWithoutPermission() {
        sunLocationPrefs(context).edit().clear().commit()
        val store = SettingsStore(context)
        assertNull(store.read().sunCoords)
        recordSunLocation(context, LocationLookup.Found(37.5665, 126.9780))
        assertEquals(Coords(37.6, 127.0), store.read().sunCoords)
        recordSunLocation(context, LocationLookup.NotFound)
        recordSunLocation(context, LocationLookup.ServicesOff)
        assertEquals(Coords(37.6, 127.0), store.read().sunCoords)
        // 설정 파일에는 좌표를 두지 않는다(백업 제외 파일에만).
        assertFalse(context.getSharedPreferences("standby", Context.MODE_PRIVATE).all.values.any { "37.6" in it.toString() })
        recordSunLocation(context, LocationLookup.NoPermission)
        assertNull(store.read().sunCoords)
    }

    @Test fun periodSummarySaysWhichHoursAreUsed() {
        val kst = ZoneId.of("Asia/Seoul")
        val winter = LocalDate.of(2026, 12, 22)
        val sun = Settings(hangul = HangulOptions(sunPeriods = true), sunCoords = Coords(37.6, 127.0))
        assertTrue(periodSummary(Settings(), winter, kst).contains("저녁 18시 · 밤 21시"))
        assertTrue(periodSummary(sun, winter, kst).contains("아침 6시 · 낮 11시 · 저녁 17시 · 밤 20시"))
        assertTrue(periodSummary(sun.copy(sunCoords = null), winter, kst).startsWith("위치를 몰라 고정 시각"))
        assertTrue(periodSummary(sun, winter, ZoneId.of("UTC")).contains("고정 시각"))
    }

    @Test fun optionsDefaultToWarmWithSentenceAndSurviveReload() {
        assertEquals(HangulOptions(HangulLight.Bulb, true), SettingsStore(context).read().hangul)
        SettingsStore(context).update { putString(SettingsStore.HANGUL_LIGHT, "from-the-future") }
        assertEquals(HangulLight.Bulb, SettingsStore(context).read().hangul.light)
        SettingsStore(context).update {
            putString(SettingsStore.HANGUL_LIGHT, "daylight"); putBoolean(SettingsStore.HANGUL_SENTENCE, false)
        }
        assertEquals(HangulOptions(HangulLight.Daylight, false), SettingsStore(context).read().hangul)
    }

    @Test fun optionsAppearOnlyForTheHangulDesignAndPersist() {
        val store = SettingsStore(context)
        rule.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalStandbySources provides FixedSources()) {
                    val state = rememberSettings(store)
                    Column(Modifier.verticalScroll(rememberScrollState())) { PresetDesignSettings(store, state.value) }
                }
            }
        }
        rule.onNodeWithTag("hangul-light-bulb").assertDoesNotExist()
        rule.onNodeWithTag("choose-design-hangul-word-clock").performScrollTo().performClick()
        rule.onNodeWithTag("hangul-light-daylight").performScrollTo().performClick()
        rule.onNodeWithTag("hangul-sentence-false").performScrollTo().performClick()
        assertFalse(store.read().hangul.sunPeriods)
        rule.onNodeWithTag("hangul-face-hak").performScrollTo().performClick()
        assertEquals(HangulFace.Hak, store.read().hangul.face)
        rule.onNodeWithTag("hangul-periods-sun").performScrollTo().performClick()
        assertTrue(store.read().hangul.sunPeriods)
        rule.onNodeWithTag("hangul-periods-summary").assertExists()
        rule.onNodeWithTag("hangul-periods-fixed").performScrollTo().performClick()
        assertFalse(store.read().hangul.sunPeriods)
        assertEquals(design, store.read().coverDesign)
        assertEquals(HangulOptions(HangulLight.Daylight, false, face = HangulFace.Hak), store.read().hangul)
        rule.onNodeWithTag("choose-design-play-dot-mono-weather").performScrollTo().performClick()
        rule.onNodeWithTag("hangul-light-bulb").assertDoesNotExist()
    }
}
