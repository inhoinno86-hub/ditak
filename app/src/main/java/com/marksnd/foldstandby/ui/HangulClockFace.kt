package com.marksnd.foldstandby.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.marksnd.foldstandby.R
import com.marksnd.foldstandby.data.Coords
import com.marksnd.foldstandby.data.DayBounds
import com.marksnd.foldstandby.data.HangulClockRules
import com.marksnd.foldstandby.data.HangulLight
import com.marksnd.foldstandby.data.HangulOptions
import com.marksnd.foldstandby.data.sunBounds
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/*
 * 디자인 K의 시계 영역. 날짜·날씨·배터리·음악은 PlayDotPainter가 I·J와 똑같이 그린다.
 * 세로는 글자판, 가로는 아날로그 시계(HangulDial.kt) + 글자판. 쉬는 화면은 HangulRestFace.kt.
 * 빛 색은 hangul-word-clock(MIT, licenses/MIT-hangul-word-clock.txt)의 Theme.swift. 글꼴은 EBS 훈민정음.
 */

/** 시계 영역 배치(PresetViewport 논리 좌표). [analog]는 가로 화면에만 있다. */
internal data class HangulLayout(
    val grid: DesignBox,
    val sentenceBaseline: Float? = null,
    val sentenceSize: Float = 31f,
    val analog: AnalogDial? = null,
)

internal fun hangulLayout(view: PresetViewport, sentence: Boolean, tabletop: Boolean = false): HangulLayout {
    fun square(x: Float, y: Float, size: Float) = DesignBox(x, y, size, size)
    // 플립 반접기: 접힘선(화면 가운데, y=630)에 글자판이 걸치지 않게 전체를 윗면에 두고 문장은 아랫면에 쓴다.
    // 번인 방지 이동(±16dp, 약 25단위)을 해도 넘지 않는다.
    if (tabletop && view == PresetViewport.CoverPortrait) {
        return HangulLayout(square(60f, 176f, 420f), 720f.takeIf { sentence }, 33f)
    }
    // 폴드 안쪽 화면 반접기: 접힘선(세로 y=546, 가로 y=492)을 넘지 않게 글자판(가로는 아날로그 시계도)을 윗면에, 문장은 아랫면에 둔다.
    // 폴드8은 반접기 때 세로 창, 거의 정사각형인 폴드8 울트라는 가로 창이 된다.
    if (tabletop && view == PresetViewport.InnerPortrait) {
        return HangulLayout(square(272f, 76f, 440f), 700f.takeIf { sentence }, 33f)
    }
    if (tabletop && view == PresetViewport.InnerLandscape) {
        return HangulLayout(square(580f, 56f, 396f), 640f.takeIf { sentence }, analog = AnalogDial(318f, 254f, 198f))
    }
    // 가로: 아날로그 시계 + 글자판. 문장을 숨기면 글자판을 시계 영역 가운데로 옮긴다.
    return when (view) {
        PresetViewport.CoverPortrait ->
            HangulLayout(square(36f, if (sentence) 342f else 355f, 468f), 884f.takeIf { sentence }, 33f)
        PresetViewport.CoverLandscape -> HangulLayout(square(520f, if (sentence) 34f else 56f, 428f),
            498f.takeIf { sentence }, analog = AnalogDial(258f, 270f, 236f))
        PresetViewport.InnerLandscape -> HangulLayout(square(576f, if (sentence) 208f else 238f, 460f),
            722f.takeIf { sentence }, analog = AnalogDial(292f, 458f, 240f))
        PresetViewport.InnerPortrait ->
            HangulLayout(square(192f, if (sentence) 196f else 227f, 600f), 846f.takeIf { sentence })
    }
}

internal data class HangulColors(val lit: Color, val period: Color, val unlit: Color)

internal fun HangulLight.colors() = when (this) {
    HangulLight.Bulb -> HangulColors(Color(0xFFFFD9A6), Color(0xFFFFB070), Color(0xFF766D62))
    HangulLight.Daylight -> HangulColors(Color(0xFFF4F7FB), Color(0xFFCFE0FF), Color(0xFF6A707A))
}

/** 야간은 기존 빨강 팔레트. 쉬는 화면의 색은 [HangulRestPainter]가 정한다. */
internal fun hangulColors(light: HangulLight, palette: Palette): HangulColors =
    if (palette.night) HangulColors(palette.primary, palette.accent, Color(0xFF6E3E3B)) else light.colors()

/** EBS 훈민정음 R(글자판)·L(문장). 한 번 읽어 둔다. */
private object HangulFonts {
    @Volatile private var cached: Pair<Typeface, Typeface>? = null

    fun load(context: Context): Pair<Typeface, Typeface> = cached ?: synchronized(this) {
        cached ?: (context.resources.getFont(R.font.ebs_hunminjeongeum_r) to context.resources.getFont(R.font.ebs_hunminjeongeum_l))
            .also { cached = it }
    }
}

internal class HangulClockPainter(
    context: Context, private val view: PresetViewport, private val options: HangulOptions, private val palette: Palette,
    tabletop: Boolean = false,
    private val sunAt: Coords? = null,
) {
    private val fonts = HangulFonts.load(context)
    private val layout = hangulLayout(view, options.sentence, tabletop)
    private val colors = hangulColors(options.light, palette)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val dial = layout.analog?.let { HangulDialPainter(context, options.face, palette) }

    /** 글로우는 주간 화면에만 그린다. */
    private val lively = !palette.night

    private fun reset(color: Int, stroke: Float = 0f) {
        paint.reset()
        paint.isAntiAlias = true
        paint.color = color
        paint.style = if (stroke > 0) Paint.Style.STROKE else Paint.Style.FILL
        paint.strokeWidth = stroke
        paint.strokeCap = Paint.Cap.ROUND
    }

    private var boundsKey: Pair<LocalDate, ZoneId>? = null
    private var dayBounds = DayBounds.Fixed

    /** 그리는 시각의 날짜와 시간대로 정한다. 자정이 지나거나 시간대가 바뀌면 다시 계산한다. */
    internal fun boundsFor(now: ZonedDateTime): DayBounds {
        if (!options.sunPeriods) return DayBounds.Fixed
        val key = now.toLocalDate() to now.zone
        if (key != boundsKey) {
            boundsKey = key
            dayBounds = sunBounds(key.first, sunAt, key.second) ?: DayBounds.Fixed
        }
        return dayBounds
    }

    fun draw(canvas: Canvas, timestamp: Long) {
        val time = Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).toLocalTime()
        val bounds = boundsFor(Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()))
        layout.analog?.let { dial?.draw(canvas, it, time.hour, time.minute) }
        letters(canvas, layout.grid, time.hour, time.minute, bounds)
        layout.sentenceBaseline?.let { baseline ->
            // 날짜·날씨와 같은 보조 글자 색.
            reset(if (palette.night) palette.secondary.toArgb() else 0xFFBBB4C5.toInt())
            paint.typeface = fonts.second
            paint.textSize = layout.sentenceSize
            paint.textAlign = Paint.Align.CENTER
            canvas.drawText(HangulClockRules.sentence(time.hour, time.minute, bounds), layout.grid.x + layout.grid.width / 2, baseline, paint)
        }
    }

    private fun letters(canvas: Canvas, box: DesignBox, hour: Int, minute: Int, bounds: DayBounds) {
        val k = box.width / 288f
        val inset = 24f * k
        val cell = (box.width - 2 * inset) / HangulClockRules.SIZE
        val lit = HangulClockRules.lit(hour, minute, bounds).associate { it.index to it.period }
        HangulClockRules.GRID.forEachIndexed { index, letter ->
            val period = lit[index]
            val color = when (period) {
                null -> colors.unlit
                true -> colors.period
                false -> colors.lit
            }
            reset(color.toArgb())
            paint.typeface = fonts.first
            paint.textSize = cell * 0.73f
            paint.textAlign = Paint.Align.CENTER
            if (period != null && lively) paint.setShadowLayer(3f * k, 0f, 0f, color.copy(alpha = 0.6f).toArgb())
            val cx = box.x + inset + (index % HangulClockRules.SIZE + 0.5f) * cell
            val cy = box.y + inset + (index / HangulClockRules.SIZE + 0.5f) * cell
            val metrics = paint.fontMetrics
            canvas.drawText(letter.toString(), cx, cy - (metrics.ascent + metrics.descent) / 2, paint)
        }
    }
}
