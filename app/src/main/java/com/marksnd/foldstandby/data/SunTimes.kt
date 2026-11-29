package com.marksnd.foldstandby.data

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.tan

/*
 * 디자인 K의 아침·낮·저녁·밤 경계를 그날의 일출·일몰로 정한다. 네트워크 없이 NOAA 근사식으로 계산한다.
 * 야간 모드(빨강)와는 무관하다.
 */

/** 대략적 좌표. */
data class Coords(val lat: Double, val lon: Double) {
    /** 0.1° 단위(약 10km). 저장은 이 값만 한다. */
    fun rounded() = Coords((lat * 10).roundToInt() / 10.0, (lon * 10).roundToInt() / 10.0)
}

/** 폰 시간대로 본 일출·일몰(하루 0시부터 센 분). */
data class SunMinutes(val rise: Int, val set: Int)

/** 때가 시작하는 시. 밤은 다음 날 아침 전까지다. */
data class DayBounds(val morning: Int, val day: Int, val evening: Int, val night: Int) {
    companion object {
        val Fixed = DayBounds(morning = 5, day = 11, evening = 18, night = 21)
    }
}

/** 태양 윗부분이 지평선에 걸리는 천정각(대기 굴절 포함). */
private const val ZENITH_DEGREES = 90.833

/** [date]의 일출·일몰. 해가 뜨지 않거나 지지 않는 날(극지)은 null. */
fun sunMinutes(date: LocalDate, at: Coords, zone: ZoneId): SunMinutes? {
    val g = 2 * PI / 365 * (date.dayOfYear - 1)
    val equationOfTime = 229.18 * (0.000075 + 0.001868 * cos(g) - 0.032077 * sin(g) -
        0.014615 * cos(2 * g) - 0.040849 * sin(2 * g))
    val declination = 0.006918 - 0.399912 * cos(g) + 0.070257 * sin(g) - 0.006758 * cos(2 * g) +
        0.000907 * sin(2 * g) - 0.002697 * cos(3 * g) + 0.00148 * sin(3 * g)
    val lat = Math.toRadians(at.lat)
    val cosHourAngle = cos(Math.toRadians(ZENITH_DEGREES)) / (cos(lat) * cos(declination)) - tan(lat) * tan(declination)
    if (cosHourAngle !in -1.0..1.0) return null
    val hourAngle = Math.toDegrees(acos(cosHourAngle))
    val utcMidnight = date.atStartOfDay(ZoneOffset.UTC).toInstant()
    fun local(sign: Int): Int {
        val utcMinutes = 720 - 4 * (at.lon + sign * hourAngle) - equationOfTime
        // 가까운 분으로 반올림해 폰 시간대의 시각으로 바꾼다(서머타임 포함).
        val time = utcMidnight.plusSeconds((utcMinutes * 60).roundToLong() + 30).atZone(zone).toLocalTime()
        return time.hour * 60 + time.minute
    }
    return SunMinutes(rise = local(1), set = local(-1))
}

private fun nearestHour(minute: Int) = (minute + 30) / 60

/**
 * 그날의 일출·일몰 기준 경계. 가까운 정시로 맞추고 상·하한을 둔다.
 *   아침 = 일출 −30분 (05~06시) · 낮 = 11시 · 저녁 = 일몰 −30분 (17~19시) · 밤 = 일몰 +120분 (20~22시)
 * 좌표를 모르거나, 극지이거나, 좌표와 폰 시간대가 맞지 않으면(일출이 02~10시, 일몰이 15~23시 밖) null.
 * 이때는 [DayBounds.Fixed]를 쓴다.
 */
fun sunBounds(date: LocalDate, at: Coords?, zone: ZoneId): DayBounds? {
    val sun = sunMinutes(date, at ?: return null, zone) ?: return null
    if (sun.rise !in 2 * 60..10 * 60 || sun.set !in 15 * 60..23 * 60) return null
    return DayBounds(
        morning = nearestHour(sun.rise - 30).coerceIn(5, 6),
        day = DayBounds.Fixed.day,
        evening = nearestHour(sun.set - 30).coerceIn(17, 19),
        night = nearestHour(sun.set + 120).coerceIn(20, 22),
    )
}
