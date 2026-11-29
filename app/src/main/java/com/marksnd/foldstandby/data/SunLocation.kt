package com.marksnd.foldstandby.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

/*
 * 마지막으로 알아낸 대략적 좌표. 일출·일몰 계산에만 쓰고 폰 밖으로 보내지 않는다.
 * 백업과 기기 이전에서 빼려고 설정과 다른 파일에 둔다(res/xml/data_extraction_rules.xml).
 */

private const val FILE = "sun_location"
private const val KEY = "coords"

internal fun sunLocationPrefs(context: Context): SharedPreferences =
    context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

internal fun SharedPreferences.sunCoords(): Coords? {
    val parts = getString(KEY, null)?.split(',') ?: return null
    val lat = parts.getOrNull(0)?.toDoubleOrNull() ?: return null
    val lon = parts.getOrNull(1)?.toDoubleOrNull() ?: return null
    return Coords(lat, lon)
}

/**
 * 위치를 찾은 결과를 반영한다. 찾으면 0.1°로 반올림해 저장하고, 권한이 없으면 저장한 것을 지운다.
 * 위치가 꺼져 있거나 못 찾았으면 마지막 값을 그대로 둔다.
 */
internal fun recordSunLocation(context: Context, lookup: LocationLookup) {
    val prefs = sunLocationPrefs(context)
    when (lookup) {
        is LocationLookup.Found -> {
            val coords = Coords(lookup.lat, lookup.lon).rounded()
            if (prefs.sunCoords() != coords) prefs.edit { putString(KEY, "${coords.lat},${coords.lon}") }
        }
        LocationLookup.NoPermission -> if (prefs.contains(KEY)) prefs.edit { remove(KEY) }
        LocationLookup.ServicesOff, LocationLookup.NotFound -> Unit
    }
}
