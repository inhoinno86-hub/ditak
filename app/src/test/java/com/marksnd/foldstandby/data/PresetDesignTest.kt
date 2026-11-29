package com.marksnd.foldstandby.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[36])
class PresetDesignTest {
    private lateinit var context: Context
    private val prefs get() = context.getSharedPreferences("standby", Context.MODE_PRIVATE)
    @Before fun clear(){context=ApplicationProvider.getApplicationContext();prefs.edit().clear().commit()}

    @Test fun playDotDesignsAndHangulClockAreSelectableAndDefaultStaysWeather() {
        assertEquals(listOf("play-dot-mono", "play-dot-mono-weather", "hangul-word-clock"), PresetDesign.entries.map { it.id })
        assertEquals(PresetDesign.PlayDotMonoWeather, PresetDesign.Default)
    }

    @Test fun followsCoverUntilInnerIsChosenAndSurvivesReload(){
        val store=SettingsStore(context)
        assertEquals(PresetDesign.PlayDotMonoWeather,store.read().designFor(DesignDisplay.Cover))
        assertEquals(PresetDesign.PlayDotMonoWeather,store.read().designFor(DesignDisplay.Inner))
        store.update{putString(SettingsStore.COVER_DESIGN,"play-dot-mono")}
        assertEquals(PresetDesign.PlayDotMono,SettingsStore(context).read().designFor(DesignDisplay.Inner))
        store.update{putString(SettingsStore.INNER_DESIGN,"play-dot-mono-weather")}
        assertEquals(PresetDesign.PlayDotMono,SettingsStore(context).read().designFor(DesignDisplay.Cover))
        assertEquals(PresetDesign.PlayDotMonoWeather,SettingsStore(context).read().designFor(DesignDisplay.Inner))
        store.update{remove(SettingsStore.INNER_DESIGN)}
        assertEquals(PresetDesign.PlayDotMono,store.read().designFor(DesignDisplay.Inner))
    }

    @Test fun retiredDesignsAbcFallBackToDefaultOnBothDisplays() {
        for (retired in listOf("quiet", "flip", "orbit")) {
            prefs.edit().clear().putString(SettingsStore.COVER_DESIGN, retired)
                .putString(SettingsStore.INNER_DESIGN, retired).commit()
            val settings = SettingsStore(context).read()
            assertEquals(retired, PresetDesign.Default, settings.designFor(DesignDisplay.Cover))
            assertEquals(retired, PresetDesign.Default, settings.designFor(DesignDisplay.Inner))
        }
    }

    @Test fun retiredInnerDesignFallsBackIndependentlyOfCover() {
        prefs.edit().putString(SettingsStore.COVER_DESIGN, "play-dot-mono")
            .putString(SettingsStore.INNER_DESIGN, "orbit").commit()
        val settings = SettingsStore(context).read()
        assertEquals(PresetDesign.PlayDotMono, settings.designFor(DesignDisplay.Cover))
        assertEquals(PresetDesign.Default, settings.designFor(DesignDisplay.Inner))
    }

    @Test fun legacyImplicitDesignAndOtherPreferencesSurviveUpgrade() {
        prefs.edit().putBoolean(SettingsStore.SETUP_SEEN, true)
            .putInt(SettingsStore.SCREEN_PROTECTION, ScreenProtection.Rest.ordinal)
            .putBoolean(SettingsStore.CHARGING_AUTO_RETURN, true)
            .putString(SettingsStore.INNER_DESIGN, "play-dot-mono")
            .commit()

        val settings = SettingsStore(context).read()
        assertEquals(PresetDesign.Default, settings.coverDesign)
        assertEquals(PresetDesign.PlayDotMono, settings.innerDesign)
        assertEquals(ScreenProtection.Rest, settings.screenProtection)
        assertTrue(settings.chargingAutoReturn)
    }

    @Test fun unknownDesignFallsBackWithoutDestroyingLegacyLayoutsOrOtherPreferences(){
        val legacy=context.getSharedPreferences("custom_layout",Context.MODE_PRIVATE)
        legacy.edit().putBoolean("enabled",true).putString("layout","old-free-layout").commit()
        val store=SettingsStore(context)
        store.update{putString(SettingsStore.COVER_DESIGN,"future-design");putString(SettingsStore.INNER_DESIGN,"future-inner");putBoolean(SettingsStore.MONDAY_FIRST,false)}
        assertEquals(PresetDesign.Default,store.read().designFor(DesignDisplay.Inner))
        assertEquals(PresetDesign.Default,store.read().designFor(DesignDisplay.Cover))
        assertFalse(store.read().mondayFirst)
        assertEquals("old-free-layout",legacy.getString("layout",null))
        assertTrue(legacy.getBoolean("enabled",false))
    }
}
