package com.marksnd.foldstandby.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HangulClockRulesTest {
    private fun letters(h: Int, m: Int) = HangulClockRules.lit(h, m).joinToString("") { HangulClockRules.GRID[it.index].toString() }
    private fun cells(h: Int, m: Int) = HangulClockRules.lit(h, m).map { it.index }

    @Test fun gridIsTheApprovedSixBySix() {
        assertEquals(
            listOf("아침낮저녁밤", "열한두세네다", "여섯일곱덟아", "홉시정이삼사", "오십일이삼사", "오육칠팔구분"),
            HangulClockRules.GRID.chunked(HangulClockRules.SIZE),
        )
    }

    /** 하루 1,440분: 켜진 칸은 읽는 차례이고, 이어 읽으면 문장과 같다. */
    @Test fun everyMinuteSpellsItsSentenceInReadingOrder() {
        for (h in 0..23) for (m in 0..59) {
            val lit = cells(h, m)
            assertTrue("$h:$m 순서 $lit", lit.zipWithNext().all { (a, b) -> a < b })
            assertEquals("$h:$m", HangulClockRules.sentence(h, m).replace(" ", ""), letters(h, m))
        }
    }

    /** 일출·일몰 기준으로 나올 수 있는 모든 경계에서도 1,440분이 읽는 차례로 문장과 같고, 때 글자는 경계 시각에 바뀐다. */
    @Test fun everyMinuteSpellsItsSentenceWithAnySunBounds() {
        val names = listOf("아침", "낮", "저녁", "밤")
        for (morning in 5..6) for (evening in 17..19) for (night in 20..22) {
            val bounds = DayBounds(morning, 11, evening, night)
            for (h in 0..23) for (m in 0..59) {
                val lit = HangulClockRules.lit(h, m, bounds).map { it.index }
                assertTrue("$bounds $h:$m", lit.zipWithNext().all { (a, b) -> a < b })
                val sentence = HangulClockRules.sentence(h, m, bounds)
                assertEquals("$bounds $h:$m", sentence.replace(" ", ""), lit.joinToString("") { HangulClockRules.GRID[it].toString() })
                if (h != 12 || m != 0) {
                    val period = when {
                        h < morning || h >= night -> 3
                        h >= evening -> 2
                        h >= 11 -> 1
                        else -> 0
                    }
                    assertEquals("$bounds $h:$m", names[period], sentence.substringBefore(' '))
                }
            }
            assertEquals("정오", HangulClockRules.sentence(12, 0, bounds))
        }
    }

    @Test fun periodChangesAtFiveElevenEighteenAndTwentyOne() {
        fun period(h: Int, m: Int) = HangulClockRules.sentence(h, m).substringBefore(' ')
        assertEquals("밤", period(4, 59)); assertEquals("아침", period(5, 0))
        assertEquals("아침", period(10, 59)); assertEquals("낮", period(11, 0))
        assertEquals("낮", period(17, 59)); assertEquals("저녁", period(18, 0))
        assertEquals("저녁", period(20, 59)); assertEquals("밤", period(21, 0))
    }

    @Test fun minutesAreExactToOneMinute() {
        assertEquals("낮 한 시 십구 분", HangulClockRules.sentence(13, 19))
        assertEquals("낮 한 시 십팔 분", HangulClockRules.sentence(13, 18))
        assertEquals("아침 아홉 시 사십일 분", HangulClockRules.sentence(9, 41))
        assertEquals("밤 열한 시 오십구 분", HangulClockRules.sentence(23, 59))
        assertEquals("아침 여섯 시", HangulClockRules.sentence(6, 0))
        assertEquals("아침 여섯 시 일 분", HangulClockRules.sentence(6, 1))
        assertEquals("저녁 일곱 시 십 분", HangulClockRules.sentence(19, 10))
        assertEquals(listOf(2, 7, 19, 25, 34, 35), cells(13, 19))
    }

    @Test fun noonMidnightAndTheMinuteAfterNoon() {
        assertEquals("정오", HangulClockRules.sentence(12, 0))
        assertEquals(listOf(HangulCell(20, true), HangulCell(24, true)), HangulClockRules.lit(12, 0))
        assertEquals("낮 열두 시 일 분", HangulClockRules.sentence(12, 1))
        assertEquals("밤 열두 시", HangulClockRules.sentence(0, 0))
    }

    @Test fun onlyPeriodWordsUseThePeriodColour() {
        assertEquals(listOf(3, 4), HangulClockRules.lit(18, 30).filter { it.period }.map { it.index })
    }
}
