package com.marksnd.foldstandby.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

class SunTimesTest {
    private val seoul = Coords(37.6, 127.0)
    private val kst = ZoneId.of("Asia/Seoul")

    private fun assertSun(date: String, rise: String, set: String) {
        val sun = sunMinutes(LocalDate.parse(date), seoul, kst)!!
        fun minutes(s: String) = s.substringBefore(':').toInt() * 60 + s.substringAfter(':').toInt()
        assertTrue("$date rise ${formatMinute(sun.rise)}", abs(sun.rise - minutes(rise)) <= 2)
        assertTrue("$date set ${formatMinute(sun.set)}", abs(sun.set - minutes(set)) <= 2)
    }

    @Test fun seoulSummerSolsticeWinterSolsticeAndEquinox() {
        assertSun("2027-06-21", "05:11", "19:56")
        assertSun("2026-12-22", "07:43", "17:17")
        assertSun("2027-03-21", "06:36", "18:44")
        assertEquals(DayBounds(5, 11, 19, 22), sunBounds(LocalDate.of(2027, 6, 21), seoul, kst))
        assertEquals(DayBounds(6, 11, 17, 20), sunBounds(LocalDate.of(2026, 12, 22), seoul, kst))
        assertEquals(DayBounds(6, 11, 18, 21), sunBounds(LocalDate.of(2027, 3, 21), seoul, kst))
    }

    @Test fun boundsStayInsideTheirLimitsAllYear() {
        var date = LocalDate.of(2027, 1, 1)
        while (date.year == 2027) {
            val b = sunBounds(date, seoul, kst)!!
            assertTrue("$date $b", b.morning in 5..6 && b.day == 11 && b.evening in 17..19 && b.night in 20..22)
            date = date.plusDays(1)
        }
    }

    @Test fun unknownLocationHasNoSunBounds() {
        assertNull(sunBounds(LocalDate.of(2027, 6, 21), null, kst))
    }

    @Test fun polarDayAndNightHaveNoSunBounds() {
        val tromso = Coords(69.6, 19.0)
        val oslo = ZoneId.of("Europe/Oslo")
        for (date in listOf(LocalDate.of(2027, 6, 21), LocalDate.of(2026, 12, 21))) {
            assertNull(sunMinutes(date, tromso, oslo))
            assertNull(sunBounds(date, tromso, oslo))
        }
    }

    @Test fun aTimeZoneThatDoesNotMatchThePlaceHasNoSunBounds() {
        assertNull(sunBounds(LocalDate.of(2027, 6, 21), seoul, ZoneId.of("UTC")))
        assertNull(sunBounds(LocalDate.of(2027, 6, 21), seoul, ZoneId.of("America/New_York")))
    }

    @Test fun daylightSavingTimeIsApplied() {
        // 런던 하지: 서머타임으로 일출 약 04:43, 일몰 약 21:21
        val sun = sunMinutes(LocalDate.of(2027, 6, 21), Coords(51.5, -0.1), ZoneId.of("Europe/London"))!!
        assertTrue(formatMinute(sun.rise), abs(sun.rise - (4 * 60 + 43)) <= 3)
        assertTrue(formatMinute(sun.set), abs(sun.set - (21 * 60 + 21)) <= 3)
    }

    @Test fun boundsFollowTheDate() {
        assertNotEquals(sunBounds(LocalDate.of(2026, 12, 22), seoul, kst), sunBounds(LocalDate.of(2027, 6, 21), seoul, kst))
        assertEquals("저녁 다섯 시 삼십 분",
            HangulClockRules.sentence(17, 30, sunBounds(LocalDate.of(2026, 12, 22), seoul, kst)!!))
        assertEquals("낮 다섯 시 삼십 분",
            HangulClockRules.sentence(17, 30, sunBounds(LocalDate.of(2027, 6, 21), seoul, kst)!!))
    }

    @Test fun coordinatesAreRoundedToATenthOfADegree() {
        assertEquals(Coords(37.6, 127.0), Coords(37.5665, 126.9780).rounded())
        assertEquals(Coords(-33.9, 151.2), Coords(-33.8688, 151.2093).rounded())
    }
}
