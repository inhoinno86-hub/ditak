package com.marksnd.foldstandby.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.test.core.app.ApplicationProvider
import com.marksnd.foldstandby.data.*
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class HangulRestFaceTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val design = PresetDesign.HangulWordClock

    @Before fun zone() = TimeZone.setDefault(TimeZone.getTimeZone("Asia/Seoul"))

    private fun content(media: MediaState = MediaState.Idle, tabletop: Boolean = false): PresetContent {
        val sources = FixedSources()
        return PresetContent(sources.nowTime.toLocalDate(), sources.weatherState, media, BatteryInfo(72, 1),
            sources.agendaState, null, true, true, false, true, false, tabletop = tabletop)
    }

    @Test fun onlyKRestsAsWordsAndNeverInNightColours() {
        assertTrue(design.restsAsWords(design.palette(night = false, rested = true)))
        assertFalse(design.restsAsWords(design.palette(night = false)))
        assertFalse(design.restsAsWords(design.palette(night = true)))
        assertFalse(design.restsAsWords(design.palette(night = true, rested = true)))
        PresetDesign.entries.filter { it != design }.forEach { assertFalse(it.restsAsWords(it.palette(false, true))) }
    }

    @Test fun placementIsDeterministicChangesEveryTenMinutesAndStaysOnScreen() {
        val base = FixedSources().nowTime.withMinute(40).withSecond(0).withNano(0).toInstant().toEpochMilli()
        assertEquals(hangulRestSlot(base), hangulRestSlot(base + REST_MOVE_MS - 1))
        assertEquals(hangulRestSlot(base) + 1, hangulRestSlot(base + REST_MOVE_MS))
        for ((width, height, tabletop) in listOf(
            Triple(1882f, 1158f, false), Triple(1158f, 1882f, false), Triple(2357f, 1758f, false),
            Triple(2430f, 990f, false), Triple(990f, 2430f, true), Triple(900f, 1000f, false),
        )) {
            val first = hangulRestSlot(base)
            val placements = (first until first + 48).map { hangulRestLayout(width, height, it, tabletop) }
            assertEquals(placements, (first until first + 48).map { hangulRestLayout(width, height, it, tabletop) })
            for (p in placements) {
                val g = p.grid
                val name = "$width x $height $p"
                assertTrue(name, g.x >= 0 && g.y >= 0 && g.x + g.width <= width + 0.5f && g.y + g.height <= height)
                p.dial?.let {
                    assertTrue(name, it.cx - it.radius >= -0.5f && it.cx + it.radius <= width + 0.5f && it.cy - it.radius >= 0 && it.cy + it.radius <= height)
                    assertTrue("$name 겹침", it.cx + it.radius <= g.x || g.x + g.width <= it.cx - it.radius)
                }
                assertTrue(name, p.infoCenterX - p.infoWidth / 2 >= -0.5f && p.infoCenterX + p.infoWidth / 2 <= width + 0.5f)
                // 음악 줄까지 화면 안, 반접기에서는 글자판이 접힘선 위·정보가 아래
                assertTrue(name, p.infoBaseline + p.infoSize * 2 <= height)
                if (tabletop) assertTrue(name, g.y + g.height <= height / 2 && p.infoBaseline - p.infoSize >= height / 2)
            }
            // 이웃한 주기는 눈에 띄게 다른 자리
            assertTrue(placements.zipWithNext().all { (a, b) -> kotlin.math.hypot(a.grid.x - b.grid.x, a.grid.y - b.grid.y) > g(a) * 0.1f })
            if (width > height) {
                val sides = placements.map { it.dial!!.cx < it.grid.x }
                assertTrue("좌우 교대", sides.zipWithNext().all { (a, b) -> a != b })
            }
        }
    }

    private fun g(layout: HangulRestLayout) = layout.grid.width

    /** 꺼진 글자는 그리지 않는다: 글자판에서 켜진 칸 밖은 완전히 검다. */
    @Test fun unlitLettersAreNotDrawnAndNothingIsBright() {
        val time = FixedSources().nowTime.toInstant().toEpochMilli() // 09:41 아침 아홉 시 사십일 분
        val bitmap = Bitmap.createBitmap(1882, 1158, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(android.graphics.Color.BLACK)
        HangulRestPainter(context, content()).draw(Canvas(bitmap), 1882f, 1158f, time)
        val box = hangulRestLayout(1882f, 1158f, hangulRestSlot(time)).grid
        val lit = HangulClockRules.lit(9, 41).map { it.index }.toSet()
        val inset = 24f * box.width / 288f
        val cell = (box.width - 2 * inset) / 6
        for (index in 0 until 36) {
            val x0 = (box.x + inset + index % 6 * cell).toInt()
            val y0 = (box.y + inset + index / 6 * cell).toInt()
            var drawn = false
            for (y in y0 + 4 until (y0 + cell).toInt() - 4) for (x in x0 + 4 until (x0 + cell).toInt() - 4) {
                if (bitmap.getPixel(x, y) != android.graphics.Color.BLACK) drawn = true
            }
            assertEquals("칸 $index ${HangulClockRules.GRID[index]}", index in lit, drawn)
        }
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        assertTrue(pixels.maxOf { maxOf(it shr 16 and 255, it shr 8 and 255, it and 255) } <= 128)
    }

    /**
     * 8시간(1분 간격) 시뮬레이션. 같은 방법으로 잰 v35 값: 커버 가로 최장 누적 438분·연속 263분,
     * 세로 262분·62분, 내부 가로 460분·268분(docs/designs/hangul-word-clock/rest-burnin/).
     */
    @Test fun eightHourSimulationKeepsEveryPixelBriefAndShort() {
        for ((name, width, height) in BurnInSimulation.screens) {
            val painter = HangulRestPainter(context, content())
            val stats = BurnInSimulation.run(width, height, BurnInSimulation.RANGE_PX, android.graphics.Color.BLACK,
                File("build/burn/rest-$name.bin")) { canvas, w, h, t -> painter.draw(canvas, w.toFloat(), h.toFloat(), t) }
            println("BURN rest $name $stats")
            assertTrue("$name $stats", stats.maxMinutes <= 60)
            assertTrue("$name $stats", stats.maxRun <= 20)
            assertEquals("$name $stats", 0, stats.overHalf)
        }
    }
}
