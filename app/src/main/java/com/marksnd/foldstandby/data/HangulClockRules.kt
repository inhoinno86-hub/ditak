package com.marksnd.foldstandby.data

/*
 * 한글 글자 시계: 몇 시 몇 분에 6×6 판의 어느 칸을 켜는가.
 * https://github.com/parkds-claude/hangul-word-clock-public (MIT, licenses/MIT-hangul-word-clock.txt)의
 * preview/clock-core.js 를 옮긴 것.
 */

/** [period]는 때 글자(아침·낮·저녁·밤·정오)라서 다른 색으로 켠다. */
data class HangulCell(val index: Int, val period: Boolean)

object HangulClockRules {
    const val SIZE = 6

    /** 칸 번호 = 줄 × 6 + 칸. */
    const val GRID = "아침낮저녁밤" + "열한두세네다" + "여섯일곱덟아" + "홉시정이삼사" + "오십일이삼사" + "오육칠팔구분"

    private val periodNames = listOf("아침", "낮", "저녁", "밤")
    private val periodCells = listOf(listOf(0, 1), listOf(2), listOf(3, 4), listOf(5))
    private val hourNames = listOf("열두", "한", "두", "세", "네", "다섯", "여섯", "일곱", "여덟", "아홉", "열", "열한")
    private val hourCells = listOf(
        listOf(6, 8), listOf(7), listOf(8), listOf(9), listOf(10), listOf(11, 13),
        listOf(12, 13), listOf(14, 15), listOf(12, 16), listOf(17, 18), listOf(6), listOf(6, 7),
    )
    private val digits = listOf("", "일", "이", "삼", "사", "오", "육", "칠", "팔", "구")
    private const val SI = 19
    private const val SIP = 25
    private const val BUN = 35
    private val noonCells = listOf(20, 24)

    /** 0 아침, 1 낮, 2 저녁, 3 밤. 기본 경계는 아침 05–10시, 낮 11–17시, 저녁 18–20시, 밤 21–04시. */
    private fun period(hour: Int, bounds: DayBounds) = when {
        hour >= bounds.night || hour < bounds.morning -> 3
        hour >= bounds.evening -> 2
        hour >= bounds.day -> 1
        else -> 0
    }

    private fun isNoon(hour: Int, minute: Int) = hour == 12 && minute == 0

    /** [hour] 0..23, [minute] 0..59. 켜지는 칸을 읽는 차례로 돌려준다. */
    fun lit(hour: Int, minute: Int, bounds: DayBounds = DayBounds.Fixed): List<HangulCell> {
        require(hour in 0..23 && minute in 0..59)
        if (isNoon(hour, minute)) return noonCells.map { HangulCell(it, period = true) }
        val words = hourCells[hour % 12].toMutableList()
        words += SI
        if (minute > 0) {
            val tens = minute / 10
            val units = minute % 10
            // 십의 자리 이·삼·사·오는 21~24번, 일의 자리 일~구는 26~34번 칸.
            if (tens >= 2) words += 19 + tens
            if (tens >= 1) words += SIP
            if (units > 0) words += 25 + units
            words += BUN
        }
        return periodCells[period(hour, bounds)].map { HangulCell(it, period = true) } + words.map { HangulCell(it, period = false) }
    }

    /** 판 아래에 쓰는 문장. 예 "저녁 여섯 시 사십오 분", "정오". */
    fun sentence(hour: Int, minute: Int, bounds: DayBounds = DayBounds.Fixed): String {
        require(hour in 0..23 && minute in 0..59)
        if (isNoon(hour, minute)) return "정오"
        val base = "${periodNames[period(hour, bounds)]} ${hourNames[hour % 12]} 시"
        if (minute == 0) return base
        val tens = minute / 10
        val sino = (if (tens >= 2) digits[tens] else "") + (if (tens >= 1) "십" else "") + digits[minute % 10]
        return "$base $sino 분"
    }
}
