package com.marksnd.foldstandby.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.RectF
import androidx.test.core.app.ApplicationProvider
import com.marksnd.foldstandby.data.BatteryInfo
import com.marksnd.foldstandby.data.MediaState
import com.marksnd.foldstandby.data.PresetDesign
import com.marksnd.foldstandby.data.Sky
import com.marksnd.foldstandby.data.WeatherState
import com.marksnd.foldstandby.data.skyOf
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class PlayDotWeatherTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val assets = PlayDotAssets.load(context)
    private val sources = FixedSources()
    private val ready = sources.weatherState.weather

    @Test fun effectsUseExistingWeatherAndSkipMissingOrUnsupportedData() {
        assertEquals(PlayDotWeatherEffect.Glimmer, effectFor(0))
        assertEquals(PlayDotWeatherEffect.Glimmer, effectFor(1))
        assertEquals(PlayDotWeatherEffect.PartialCloud, effectFor(2))
        assertEquals(PlayDotWeatherEffect.CloudDrift, effectFor(3))
        assertEquals(PlayDotWeatherEffect.Drizzle, effectFor(63))
        assertEquals(PlayDotWeatherEffect.Flurry, effectFor(73))
        assertNull(effectFor(45))
        assertNull(effectFor(48))
        assertNull(effectFor(95))
        assertNull(effectFor(999))
        assertEquals(Sky.Cloudy, skyOf(999))
        assertNull(PlayDotWeatherEffect.from(WeatherState.Loading))
        assertNull(PlayDotWeatherEffect.from(WeatherState.Failed))
    }

    @Test fun weatherTintsMatchApprovedDayAndNightPalettes() {
        fun hues(code: Int, night: Boolean) = playDotWeatherHues(WeatherState.Ready(ready.copy(code = code)), night)
        fun colors(vararg rgb: Int) = rgb.map { it or 0xff000000.toInt() }.toIntArray()
        assertNull(hues(0, false)) // Original day gradient.
        assertArrayEquals(colors(0xdf95a7, 0xdda580, 0xad95cb, 0x89b9b1), hues(0, true))
        assertArrayEquals(colors(0xc7a5ce, 0xd1bbcd, 0xaeb2db, 0x9ec7cb), hues(3, false))
        assertArrayEquals(colors(0xbba1c1, 0xb8aec8, 0xa0a6c5, 0x97b1b0), hues(3, true))
        assertArrayEquals(colors(0x9aaee0, 0x86c5de, 0x9a9ad7, 0x7ac8d0), hues(63, false))
        assertArrayEquals(colors(0x9aabd2, 0x8bb8c7, 0x998bbe, 0x7faeba), hues(63, true))
        assertArrayEquals(colors(0xe0bede, 0xe6d8f1, 0xbbc9ed, 0xb4dee8), hues(73, false))
        assertArrayEquals(colors(0xcdb4ce, 0xd2cade, 0xacbad4, 0xa5c9d3), hues(73, true))
        assertNull(hues(999, true))
        assertNull(playDotWeatherHues(WeatherState.Failed, true))
    }

    @Test fun everyMinuteKeepsWeatherOutsideClockAndOnScreen() {
        for (view in PresetViewport.entries) {
            // Enclose the largest approved particle and its full motion, including the rounded stroke.
            val effectBounds = playDotWeatherAnchors(assets, view).map { (x, y) ->
                RectF(x - 12, y - 18, x + 12, y + 18).apply {
                    assertTrue(left >= 0 && right <= view.width && top >= 0 && bottom <= view.height)
                }
            }
            for (hour in 0..23) for (minute in 0..59) {
                val frame = assets.frame(view, hour, minute)
                val clock = frame.glyphs.map { placement ->
                    val glyph = assets.glyphs.getValue(placement.digit)
                    val y = placement.y + glyph.top * placement.scale
                    RectF(placement.x, y, placement.x + glyph.width * placement.scale, y + glyph.height * placement.scale)
                } + frame.circles.map { (x, y, r) -> RectF(x - r, y - r, x + r, y + r) }
                for (bounds in effectBounds) {
                    assertFalse("$view $hour:$minute $bounds", clock.any { RectF.intersects(bounds, it) })
                }
            }
        }
    }

    @Test fun nativeEffectsAnimateAndKeepEveryNumeralPixel() {
        val design = PresetDesign.PlayDotMonoWeather
        val reports = File("build/reports/play-dot-weather").apply { mkdirs() }
        val now = LocalDate.of(2025, 1, 14).atTime(10, 34).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        for (view in PresetViewport.entries) for (night in listOf(false, true)) {
            val palette = design.palette(night)
            for ((code, effect) in listOf(
                0 to PlayDotWeatherEffect.Glimmer,
                2 to PlayDotWeatherEffect.PartialCloud,
                3 to PlayDotWeatherEffect.CloudDrift,
                63 to PlayDotWeatherEffect.Drizzle,
                73 to PlayDotWeatherEffect.Flurry,
            )) {
                val weather = WeatherState.Ready(ready.copy(code = code))
                val content = PresetContent(
                    sources.nowTime.toLocalDate(), weather, MediaState.Idle, BatteryInfo(72, 0),
                    sources.agendaState, null, false, true, false, true, false,
                )
                val base = bitmap(view)
                PlayDotPainter(context, view, content, palette, weatherTint = true).draw(Canvas(base), now)
                val painter = PlayDotWeatherPainter(assets, view, effect, palette)
                val first = bitmap(view).apply { painter.draw(Canvas(this), 620) }
                val later = bitmap(view).apply { painter.draw(Canvas(this), 1530) }
                val still = bitmap(view).apply { painter.draw(Canvas(this), null) }
                assertFalse(first.sameAs(later))
                assertFalse(first.sameAs(still))
                val stillAgain = bitmap(view).apply { painter.draw(Canvas(this), null) }
                assertTrue(still.sameAs(stillAgain))
                val regions = playDotWeatherAnchors(assets, view).map { (x, y) ->
                    RectF(x - 12, y - 18, x + 12, y + 18)
                }
                val pixels = IntArray(first.width * first.height)
                first.getPixels(pixels, 0, first.width, 0, 0, first.width, first.height)
                val visible = pixels.indices.filter { pixels[it] ushr 24 != 0 }
                assertTrue(visible.isNotEmpty())
                assertTrue(visible.all { index ->
                    regions.any { it.contains(index % first.width + .5f, index / first.width + .5f) }
                })
                Canvas(base).drawBitmap(first, 0f, 0f, null)
                File(reports, "${view.name}-${if (night) "night" else "day"}-${effect.name}.png").outputStream().use {
                    base.compress(Bitmap.CompressFormat.PNG, 100, it)
                }
                listOf(base, first, later, still, stillAgain).forEach(Bitmap::recycle)
            }
        }
    }

    private fun effectFor(code: Int) = PlayDotWeatherEffect.from(WeatherState.Ready(ready.copy(code = code)))

    private fun bitmap(view: PresetViewport) =
        Bitmap.createBitmap(view.width.toInt(), view.height.toInt(), Bitmap.Config.ARGB_8888)
}
