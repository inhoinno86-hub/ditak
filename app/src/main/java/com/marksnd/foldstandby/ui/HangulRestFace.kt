package com.marksnd.foldstandby.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import com.marksnd.foldstandby.data.DayBounds
import com.marksnd.foldstandby.data.HangulClockRules
import com.marksnd.foldstandby.data.MediaState
import com.marksnd.foldstandby.data.WeatherState
import com.marksnd.foldstandby.data.sunBounds
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * 디자인 K의 쉬는 화면(번인 방지). 켜진 단어, 바늘과 12시 점, 한두 줄의 정보만 어둡게 그리고,
 * 10분마다 화면 전체 안에서 자리를 옮긴다. 1분 픽셀 이동(StandbyContentFrame)은 그 위에 그대로 더해진다.
 * 평상시·야간 화면은 HangulClockFace.kt · HangulDial.kt 가 그린다.
 */

/** 큰 이동 주기. */
internal const val REST_MOVE_MS = 10 * 60_000L

/** 새 자리로 옮길 때 흐려지고 다시 나타나는 시간(각각). */
internal const val REST_FADE_MS = 2_000

internal fun hangulRestSlot(timestamp: Long): Long = Math.floorDiv(timestamp, REST_MOVE_MS)

/**
 * [slot]번째 자리(0..1, 0..1). 난수 대신 고르게 흩어지는 수열(R2)이라 같은 시각이면 늘 같고,
 * 연달아 같은 곳에 머물지 않는다.
 */
internal fun hangulRestPosition(slot: Long): Pair<Float, Float> {
    fun fraction(step: Double) = (0.5 + slot * step).let { (it - floor(it)).toFloat() }
    return fraction(0.7548776662466927) to fraction(0.5698402909980532)
}

/** 화면 픽셀 좌표. [dial]은 가로 화면에만 있다. */
internal data class HangulRestLayout(
    val dial: AnalogDial?,
    val grid: DesignBox,
    val infoCenterX: Float,
    /** 정보 첫 줄의 기준선. */
    val infoBaseline: Float,
    val infoSize: Float,
    /** 정보 한 줄이 넘지 않아야 하는 폭. */
    val infoWidth: Float,
)

internal fun hangulRestLayout(width: Float, height: Float, slot: Long, tabletop: Boolean = false): HangulRestLayout {
    val (fx, fy) = hangulRestPosition(slot)
    if (width > height) {
        // 시계와 글자판을 나란히 두고, 자리를 옮길 때마다 좌우를 바꾼다.
        val side = min(height * 0.50f, width * 0.31f)
        val gap = side * 0.14f
        val groupWidth = 2 * side + gap
        val left = fx * (width - groupWidth)
        val top = fy * (height - side * 1.24f)
        val dialFirst = Math.floorMod(slot, 2L) == 0L
        val dialLeft = if (dialFirst) left else left + side + gap
        val gridLeft = if (dialFirst) left + side + gap else left
        return HangulRestLayout(
            AnalogDial(dialLeft + side / 2, top + side / 2, side / 2),
            DesignBox(gridLeft, top, side, side),
            left + groupWidth / 2, top + side * 1.11f, side * 0.062f, groupWidth,
        )
    }
    if (tabletop) {
        // 반접기: 글자판은 접힘선 위, 정보는 아래.
        val side = min(width * 0.62f, height / 2 * 0.80f)
        val left = fx * (width - side)
        val top = fy * (height / 2 - side)
        val info = side * 0.062f
        return HangulRestLayout(null, DesignBox(left, top, side, side), width / 2 + (fx - 0.5f) * width * 0.2f,
            height / 2 + info * 3 + fy * (height / 2 - info * 8), info, width * 0.8f)
    }
    val side = min(width * 0.70f, height * 0.40f)
    val left = fx * (width - side)
    val top = fy * (height - side * 1.30f)
    return HangulRestLayout(null, DesignBox(left, top, side, side), left + side / 2, top + side * 1.14f, side * 0.062f,
        // 가운데가 화면 한쪽에 치우쳐도 글자가 화면을 넘지 않는 폭
        min(side, 2 * min(left + side / 2, width - left - side / 2)))
}

internal class HangulRestPainter(context: Context, private val content: PresetContent, private val tabletop: Boolean = content.tabletop) {
    private val fonts = context.resources.getFont(com.marksnd.foldstandby.R.font.ebs_hunminjeongeum_r)
    private val paint = TextPaint(Paint.ANTI_ALIAS_FLAG)

    private fun Color.rest() = lerp(this, Color.Black, 0.5f)
    private val light = content.hangul.light.colors()
    private val lit = light.lit.rest()
    private val period = light.period.rest()
    private val needle = content.hangul.face.needleColor.rest()
    private val info = Color(0xFF5E5A66)

    private fun reset(color: Color) {
        paint.reset()
        paint.isAntiAlias = true
        paint.color = color.toArgb()
    }

    /** [width]×[height] 픽셀 안에 [slot]번째 자리로 그린다. */
    fun draw(canvas: Canvas, width: Float, height: Float, timestamp: Long, slot: Long = hangulRestSlot(timestamp)) {
        val now = Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault())
        val layout = hangulRestLayout(width, height, slot, tabletop)
        layout.dial?.let { hands(canvas, it, now.hour, now.minute) }
        val bounds = if (content.hangul.sunPeriods) sunBounds(now.toLocalDate(), content.sunCoords, now.zone) ?: DayBounds.Fixed
        else DayBounds.Fixed
        words(canvas, layout.grid, now.hour, now.minute, bounds)
        information(canvas, layout)
    }

    /** 켜진 글자만, 6×6 판의 제자리에. */
    private fun words(canvas: Canvas, box: DesignBox, hour: Int, minute: Int, bounds: DayBounds) {
        val inset = 24f * box.width / 288f
        val cell = (box.width - 2 * inset) / HangulClockRules.SIZE
        for ((index, isPeriod) in HangulClockRules.lit(hour, minute, bounds)) {
            reset(if (isPeriod) period else lit)
            paint.typeface = fonts
            paint.textSize = cell * 0.73f
            paint.textAlign = Paint.Align.CENTER
            val metrics = paint.fontMetrics
            canvas.drawText(HangulClockRules.GRID[index].toString(),
                box.x + inset + (index % HangulClockRules.SIZE + 0.5f) * cell,
                box.y + inset + (index / HangulClockRules.SIZE + 0.5f) * cell - (metrics.ascent + metrics.descent) / 2, paint)
        }
    }

    /** 바늘 두 개와 12시 점. 시계판 그림·숫자·눈금·테두리·가운데 큰 캡은 없다. */
    private fun hands(canvas: Canvas, dial: AnalogDial, hour: Int, minute: Int) {
        val r = dial.radius
        fun hand(turn: Float, length: Float, halfWidth: Float) {
            val dx = sin(turn * 2 * PI).toFloat()
            val dy = -cos(turn * 2 * PI).toFloat()
            // 가운데는 비워 두 바늘이 겹치는 자리가 계속 켜지지 않게 한다.
            val from = r * 0.07f
            val path = Path().apply {
                moveTo(dial.cx + dx * from - dy * halfWidth, dial.cy + dy * from + dx * halfWidth)
                lineTo(dial.cx + dx * length, dial.cy + dy * length)
                lineTo(dial.cx + dx * from + dy * halfWidth, dial.cy + dy * from - dx * halfWidth)
                close()
            }
            reset(needle)
            canvas.drawPath(path, paint)
        }
        hand((hour % 12 + minute / 60f) / 12f, r * 0.55f, r * 0.026f)
        hand(minute / 60f, r * 0.80f, r * 0.022f)
        reset(needle)
        canvas.drawCircle(dial.cx, dial.cy - r * 0.92f, r * 0.018f, paint)
    }

    /** 날짜 · 날씨 · 배터리 한 줄, 음악이 있으면 곡 정보 한 줄. 선·아이콘·조작 버튼은 그리지 않는다. */
    private fun information(canvas: Canvas, layout: HangulRestLayout) {
        val locale = if (content.korean) Locale.KOREAN else Locale.ENGLISH
        val date = content.today.format(DateTimeFormatter.ofPattern(if (content.korean) "M월 d일 EEE" else "EEE, MMM d", locale))
        val weather = (content.weather as? WeatherState.Ready)?.weather?.let {
            val temp = if (content.fahrenheit) (it.temp * 9 / 5.0 + 32).roundToInt() else it.temp
            "${it.place} $temp°"
        }
        val battery = if (content.showBattery) "${content.battery.percent.coerceIn(0, 100)}%" else null
        line(canvas, listOfNotNull(date, weather, battery).joinToString(" · "), layout, layout.infoBaseline)
        (content.media as? MediaState.Playing)?.now?.let { now ->
            val mark = if (now.playing) "♪" else "Ⅱ"
            line(canvas, "$mark ${now.title} · ${now.artist.ifBlank { now.appLabel }}", layout, layout.infoBaseline + layout.infoSize * 1.6f)
        }
    }

    private fun line(canvas: Canvas, value: String, layout: HangulRestLayout, baseline: Float) {
        reset(info)
        paint.textSize = layout.infoSize
        paint.textAlign = Paint.Align.CENTER
        val safe = value.replace('\n', ' ').replace('\r', ' ')
        val fitted = TextUtils.ellipsize(safe, paint, layout.infoWidth, TextUtils.TruncateAt.END).toString()
        canvas.drawText(fitted, layout.infoCenterX, baseline, paint)
    }
}
