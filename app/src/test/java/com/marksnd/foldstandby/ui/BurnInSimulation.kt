package com.marksnd.foldstandby.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import com.marksnd.foldstandby.data.pixelShiftAt
import java.io.DataOutputStream
import java.io.File
import java.time.ZoneId
import java.time.ZonedDateTime

/*
 * 쉬는 화면을 [MINUTES]분 동안 1분마다 한 장씩 실제 화면 크기로 그려, 픽셀마다 얼마나 켜져 있었는지 센다.
 * 화면 구성은 StandbyScreen 과 같다: 바탕 → 이동 범위만큼 안쪽 여백 → 1분 픽셀 이동 → 내용.
 */
internal data class BurnStats(
    /** 한 번이라도 켜진 픽셀의 화면 대비 비율. */
    val everLit: Double,
    /** 가장 오래 켜진 픽셀의 누적 분. */
    val maxMinutes: Int,
    /** 위에서 0.1% 지점의 누적 분. */
    val p999Minutes: Int,
    /** 한 픽셀이 끊기지 않고 켜져 있던 가장 긴 분. */
    val maxRun: Int,
    /** 절반 넘는 시간 동안 켜진 픽셀 수. */
    val overHalf: Int,
    /** 밝기를 곱한 누적(최대 채널/255 분)의 최댓값: 번인을 만드는 픽셀 간 차이. */
    val maxWear: Double,
    /** 화면 전체의 평균 밝기×시간(전력의 근사). */
    val meanWear: Double,
)

internal object BurnInSimulation {
    const val MINUTES = 8 * 60

    /** 바탕(#0B0A11, 최대 17)보다 뚜렷하게 밝으면 켜진 것으로 센다. */
    private const val LIT = 24

    private val start: ZonedDateTime = ZonedDateTime.of(2026, 10, 25, 9, 0, 7, 0, ZoneId.of("Asia/Seoul"))

    /**
     * [width]×[height] 화면에서 [rangePx]만큼 안쪽을 [draw]가 채운다(크기는 안쪽 크기, 원점은 이동한 왼쪽 위).
     * [counts]가 있으면 픽셀별 누적 분을 파일로 남긴다(히트맵용).
     */
    fun run(
        width: Int, height: Int, rangePx: Int, background: Int, counts: File? = null,
        draw: (canvas: Canvas, innerWidth: Int, innerHeight: Int, timestamp: Long) -> Unit,
    ): BurnStats {
        val pixels = IntArray(width * height)
        val minutes = IntArray(width * height)
        val run = IntArray(width * height)
        val longest = IntArray(width * height)
        val wear = FloatArray(width * height)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        for (minute in 0 until MINUTES) {
            val timestamp = start.plusMinutes(minute.toLong()).toInstant().toEpochMilli()
            val shift = pixelShiftAt(timestamp / 60_000, rangePx)
            bitmap.eraseColor(background)
            canvas.save()
            canvas.translate((rangePx + shift.x).toFloat(), (rangePx + shift.y).toFloat())
            draw(canvas, width - 2 * rangePx, height - 2 * rangePx, timestamp)
            canvas.restore()
            bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
            for (i in pixels.indices) {
                val p = pixels[i]
                val level = maxOf(p shr 16 and 255, p shr 8 and 255, p and 255)
                wear[i] += level / 255f
                if (level > LIT) {
                    minutes[i]++
                    run[i]++
                    if (run[i] > longest[i]) longest[i] = run[i]
                } else run[i] = 0
            }
        }
        bitmap.recycle()
        counts?.let { file ->
            file.parentFile?.mkdirs()
            DataOutputStream(file.outputStream().buffered()).use { out ->
                out.writeInt(width)
                out.writeInt(height)
                minutes.forEach { out.writeShort(it) }
            }
        }
        val sorted = minutes.sortedArray()
        return BurnStats(
            everLit = minutes.count { it > 0 }.toDouble() / minutes.size,
            maxMinutes = sorted.last(),
            p999Minutes = sorted[(sorted.size * 0.999).toInt()],
            maxRun = longest.max(),
            overHalf = minutes.count { it > MINUTES / 2 },
            maxWear = wear.max().toDouble(),
            meanWear = wear.sumOf { it.toDouble() } / wear.size,
        )
    }

    /** 기기 세 가지: 이름, 가로 px, 세로 px(450dpi). 이동 범위는 16dp=45px. */
    val screens = listOf(
        Triple("cover-landscape", 1972, 1248),
        Triple("cover-portrait", 1248, 1972),
        Triple("inner-landscape", 2447, 1848),
    )
    const val RANGE_PX = 45
}
