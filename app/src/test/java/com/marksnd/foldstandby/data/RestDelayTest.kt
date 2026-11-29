package com.marksnd.foldstandby.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 2·5·10분 선택지를 1~60분 값으로 옮기기. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RestDelayTest {
    private lateinit var context: Context
    private val prefs get() = context.getSharedPreferences("standby", Context.MODE_PRIVATE)
    private val key = "protectionRestDelayMinutes"

    @Before fun clear() {
        context = ApplicationProvider.getApplicationContext()
        prefs.edit().clear().commit()
    }

    private fun read() = SettingsStore(context).read().protectionRestDelayMinutes

    private fun readSaved(minutes: Int): Int {
        prefs.edit().putInt(key, minutes).commit()
        return read()
    }

    @Test fun missingValueUsesFiveMinutes() = assertEquals(5, read())

    @Test fun v29ChoicesKeepTheirMinutes() {
        for (minutes in listOf(2, 5, 10)) assertEquals(minutes, readSaved(minutes))
    }

    @Test fun everyMinuteInRangeIsKept() {
        for (minutes in 1..60) assertEquals(minutes, readSaved(minutes))
    }

    @Test fun aboveRangeIsCappedAtSixty() {
        assertEquals(60, readSaved(61))
        assertEquals(60, readSaved(Int.MAX_VALUE))
    }

    @Test fun zeroAndNegativeUseFiveMinutes() {
        assertEquals(5, readSaved(0))
        assertEquals(5, readSaved(-1))
        assertEquals(5, readSaved(Int.MIN_VALUE))
    }

    @Test fun nonIntegerValueUsesFiveMinutesWithoutCrashing() {
        prefs.edit().putString(key, "10").commit()
        assertEquals(5, read())
    }
}
