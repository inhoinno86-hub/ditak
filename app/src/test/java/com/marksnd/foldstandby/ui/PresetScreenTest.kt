package com.marksnd.foldstandby.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Insets
import android.media.session.MediaController
import android.media.session.PlaybackState
import android.media.session.MediaSession
import android.os.SystemClock
import android.view.Surface
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureRoboImage
import com.marksnd.foldstandby.data.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.TimeZone
import kotlin.math.abs

@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=[36])
class PresetScreenTest {
    @get:Rule val rule=createComposeRule()
    private lateinit var context: Context
    private lateinit var session: MediaSession
    @Before fun setup(){
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Seoul"))
        context=ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("standby",Context.MODE_PRIVATE).edit().clear().commit()
        session=MediaSession(context,"preset-test")
        session.isActive=true
    }
    @After fun close(){session.release()}
    private fun media(art: Bitmap? = null)=MediaState.Playing(NowPlaying("A quiet morning","Standface Sessions",art,"Test player",true,134000,
        SystemClock.elapsedRealtime(),0f,272000,MediaController(context,session.sessionToken)))

    @Test @Config(qualifiers="w896dp-h384dp-land-450dpi") fun weatherCoverLandscape()=compare(PresetDesign.PlayDotMonoWeather,DesignDisplay.Cover,896f,384f)
    @Test @Config(qualifiers="w384dp-h896dp-port-450dpi") fun weatherCoverPortrait()=compare(PresetDesign.PlayDotMonoWeather,DesignDisplay.Cover,384f,896f)
    @Test @Config(qualifiers="w777dp-h700dp-land-450dpi") fun weatherInnerLandscape()=compare(PresetDesign.PlayDotMonoWeather,DesignDisplay.Inner,777f,700f)
    @Test @Config(qualifiers="w700dp-h777dp-port-450dpi") fun weatherInnerPortrait()=compare(PresetDesign.PlayDotMonoWeather,DesignDisplay.Inner,700f,777f)
    @Test @Config(qualifiers="w896dp-h384dp-land-450dpi") fun lockedCoverMusicMatchesPreview()=compare(PresetDesign.PlayDotMono,DesignDisplay.Cover,896f,384f,locked=true)
    @Test @Config(qualifiers="w777dp-h700dp-land-450dpi") fun nightLockedInnerMatchesPreview()=compare(PresetDesign.PlayDotMonoWeather,DesignDisplay.Inner,777f,700f,night=true,locked=true)
    @Test @Config(qualifiers="w896dp-h384dp-land-450dpi")
    fun nightPlayDotCoverMatchesPreview() = compare(PresetDesign.PlayDotMono, DesignDisplay.Cover, 896f, 384f, night = true)

    @Test @Config(qualifiers="w896dp-h384dp-land-450dpi")
    fun nightWeatherCoverMatchesPreview() = compare(PresetDesign.PlayDotMonoWeather, DesignDisplay.Cover, 896f, 384f, night = true)

    @Test @Config(qualifiers="w896dp-h384dp-land-450dpi")
    fun overcastCoverNightMatchesPreview() =
        compare(PresetDesign.PlayDotMonoWeather, DesignDisplay.Cover, 896f, 384f, night = true, weatherCode = 3)

    @Test @Config(qualifiers="w700dp-h777dp-port-450dpi")
    fun partlyCloudyInnerDayMatchesPreview() =
        compare(PresetDesign.PlayDotMonoWeather, DesignDisplay.Inner, 700f, 777f, weatherCode = 2)

    @Test @Config(qualifiers="w896dp-h384dp-land-450dpi") fun hangulCoverLandscape()=compare(PresetDesign.HangulWordClock,DesignDisplay.Cover,896f,384f)
    @Test @Config(qualifiers="w384dp-h896dp-port-450dpi") fun hangulCoverPortrait()=compare(PresetDesign.HangulWordClock,DesignDisplay.Cover,384f,896f)
    @Test @Config(qualifiers="w777dp-h700dp-land-450dpi") fun hangulInnerLandscape()=compare(PresetDesign.HangulWordClock,DesignDisplay.Inner,777f,700f)
    @Test @Config(qualifiers="w700dp-h777dp-port-450dpi") fun hangulInnerPortraitNight()=compare(PresetDesign.HangulWordClock,DesignDisplay.Inner,700f,777f,night=true)

    @Test fun nightClearsManualBrightnessAndDayDoesNotRestoreIt() {
        val store = SettingsStore(context)
        val sources = FixedSources(dark = true)
        store.update { putInt(SettingsStore.NIGHT, NightMode.Off.ordinal) }
        var brightness: Float? = null
        rule.setContent {
            CompositionLocalProvider(LocalStandbySources provides sources) {
                StandbyScreen(Posture.Flat, onOpenSettings = {}, onBrightness = { brightness = it })
            }
        }
        rule.runOnIdle { EdgeManualControl.activeSession!!.brightness = 0.65f }
        rule.runOnIdle {
            assertEquals(0.65f, brightness)
            store.update { putInt(SettingsStore.NIGHT, NightMode.Auto.ordinal) }
        }
        rule.runOnIdle {
            assertNull(brightness)
            assertNull(EdgeManualControl.activeSession)
            sources.minutesLater.longValue = 2
        }
        rule.runOnIdle {
            assertNull(brightness)
            sources.minutesLater.longValue = 0
            store.update { putInt(SettingsStore.NIGHT, NightMode.Off.ordinal) }
        }
        rule.runOnIdle {
            assertNull(brightness)
            assertNull(EdgeManualControl.activeSession!!.brightness)
        }
    }

    private fun compare(
        design: PresetDesign, display: DesignDisplay, width: Float, height: Float, night: Boolean = false,
        locked: Boolean = false, posture: Posture = Posture.Flat, weatherCode: Int = 0,
    ) {
        val store=SettingsStore(context)
        store.update{
            putString(SettingsStore.COVER_DESIGN,design.id);putString(SettingsStore.INNER_DESIGN,design.id)
            putInt(SettingsStore.NIGHT,if(night)NightMode.On.ordinal else NightMode.Off.ordinal)
            putBoolean(SettingsStore.ALARM_GLOW,false);putBoolean(SettingsStore.MONDAY_FIRST,false);putBoolean(SettingsStore.FAHRENHEIT,true)
        }
        val preview=mutableStateOf(false)
        val sources=FixedSources(media=media(),locked=locked,alarmInMinutes=120,weatherCode=weatherCode)
        rule.setContent {CompositionLocalProvider(LocalStandbySources provides sources){
            if(preview.value)Box(Modifier.width(360.dp)){
                PresetPreview(design,display,store.read(),width,height,Surface.ROTATION_0,Insets.NONE,locked=locked)
            }else StandbyScreen(posture,{},{})
        }}
        val view=PresetViewport.forScreen(display,width>=height)
        val description=rule.onNodeWithTag("preset-${design.id}-${view.name}").fetchSemanticsNode().config[SemanticsProperties.ContentDescription].joinToString()
        assertTrue(description.contains("09:41"))
        assertTrue(description.contains("A quiet morning"))
        assertTrue(description.contains("Standface Sessions"))
        if(locked){assertFalse(description.contains("Design review"));rule.onNodeWithTag("preset-media-1").assertDoesNotExist()}
        else rule.onNodeWithTag("preset-media-1").assertExists()
        val dir=File("build/reports/presets").apply{mkdirs()}
        val name = buildString {
            append("${design.id}-${view.name}")
            if (night) append("-night")
            if (posture == Posture.Tabletop) append("-partial")
            if (weatherCode != 0) append("-weather-$weatherCode")
        }
        val live=File(dir,"$name-live.png");val small=File(dir,"$name-preview.png")
        val record=RoborazziOptions(taskType=RoborazziTaskType.Record)
        rule.onRoot().captureRoboImage(live.path,roborazziOptions=record)
        rule.runOnIdle{preview.value=true}
        rule.onNodeWithTag("preset-viewport").captureRoboImage(small.path,roborazziOptions=record)
        rule.onNodeWithTag("preset-media-1").assertDoesNotExist()
        val a=BitmapFactory.decodeFile(live.path);val b=BitmapFactory.decodeFile(small.path)
        if (night) {
            for (image in listOf(a, b)) {
                val top = image.getPixel(image.width / 2, 0)
                val bottom = image.getPixel(image.width / 2, image.height - 1)
                assertTrue("Night gradient missing in $name", (top shr 16 and 255) > (bottom shr 16 and 255) + 20)
            }
        }
        val resized=Bitmap.createScaledBitmap(a,b.width,b.height,true)
        var difference=0.0;var nonDark=0
        for(y in 0 until b.height)for(x in 0 until b.width){
            val ca=resized.getPixel(x,y);val cb=b.getPixel(x,y)
            if((cb shr 16 and 255)>64||(cb shr 8 and 255)>64||(cb and 255)>64)nonDark++
            difference+=abs((ca shr 16 and 255)-(cb shr 16 and 255))+abs((ca shr 8 and 255)-(cb shr 8 and 255))+abs((ca and 255)-(cb and 255))
        }
        val mean=difference/(b.width*b.height*3)
        assertTrue("Empty rendering: $name",nonDark>500)
        assertTrue("Live/preview difference $name: $mean",mean<3.0)
    }

    @Test @Config(qualifiers="w777dp-h700dp-land-450dpi")
    fun partiallyUnfoldedKeepsFullPreset()=compare(PresetDesign.PlayDotMono,DesignDisplay.Inner,777f,700f,posture=Posture.Tabletop)

    @Test @Config(qualifiers="w896dp-h384dp-land-450dpi")
    fun fullMusicPageShowsTrackAndArtistWhileLocked(){
        val sources=FixedSources(media=media(),locked=true)
        rule.setContent{CompositionLocalProvider(LocalStandbySources provides sources){StandbyScreen(Posture.Flat,{},{})}}
        repeat(2){rule.onRoot().performTouchInput{swipeLeft(startX=width*.9f,endX=width*.1f)};rule.waitForIdle()}
        rule.onNodeWithText("A quiet morning").assertExists()
        rule.onNodeWithText("Standface Sessions").assertExists()
        rule.onNodeWithText("잠금 해제 후 음악 표시").assertDoesNotExist()
        rule.onNodeWithTag("full-media-PlayPause").assertIsNotEnabled()
    }

    @Test @Config(qualifiers="w896dp-h384dp-land-450dpi")
    fun lockedPresetShowsActualAlbumArt(){
        SettingsStore(context).update { putString(SettingsStore.COVER_DESIGN, PresetDesign.PlayDotMono.id) }
        val art=Bitmap.createBitmap(8,8,Bitmap.Config.ARGB_8888).apply{eraseColor(0xFF40B060.toInt())}
        val sources=FixedSources(media=media(art),locked=true)
        rule.setContent{CompositionLocalProvider(LocalStandbySources provides sources){StandbyScreen(Posture.Flat,{},{})}}
        val bounds=rule.onNodeWithTag("preset-play-dot-mono-CoverLandscape").fetchSemanticsNode().boundsInRoot
        val file=File("build/reports/presets/locked-album-art.png").apply{parentFile.mkdirs()}
        rule.onRoot().captureRoboImage(file.path,roborazziOptions=RoborazziOptions(taskType=RoborazziTaskType.Record))
        val image=BitmapFactory.decodeFile(file.path)
        val scale=minOf(bounds.width/1260f,bounds.height/540f)
        val x=(bounds.left+(bounds.width-1260*scale)/2+1025*scale).toInt()
        val y=(bounds.top+(bounds.height-540*scale)/2+307*scale).toInt()
        assertEquals("Album art must remain visible while locked",0xFF40B060.toInt(),image.getPixel(x,y))
    }

    @Test fun designOptionsPersistSeparateInnerChoiceAndCanFollowCoverAgain(){
        val store=SettingsStore(context)
        rule.setContent{MaterialTheme{CompositionLocalProvider(LocalStandbySources provides FixedSources()){
            val settings=com.marksnd.foldstandby.data.rememberSettings(store)
            Column(Modifier.verticalScroll(rememberScrollState())){PresetDesignSettings(store,settings.value.copy(korean=false))}
        }}}
        listOf("quiet", "flip", "orbit").forEach { rule.onNodeWithTag("choose-design-$it").assertDoesNotExist() }
        rule.onNodeWithText("Original designs").assertDoesNotExist()
        rule.onNodeWithText("Cover",substring=false).performScrollTo().performClick()
        rule.onNodeWithTag("choose-design-play-dot-mono").performScrollTo().performClick()
        assertEquals(PresetDesign.PlayDotMono,store.read().coverDesign)
        rule.onNodeWithText("Inner",substring=false).performScrollTo().performClick()
        rule.onNodeWithTag("choose-design-play-dot-mono-weather").performScrollTo().performClick()
        assertEquals(PresetDesign.PlayDotMonoWeather,store.read().innerDesign)
        assertEquals(PresetDesign.PlayDotMono,store.read().coverDesign)
        rule.onNodeWithText("Follow cover design").performScrollTo().performClick()
        assertNull(store.read().innerDesign)
        assertEquals(PresetDesign.PlayDotMono,store.read().designFor(DesignDisplay.Inner))
    }

    @Test @Config(qualifiers="w896dp-h384dp-land-450dpi")
    fun savedRetiredDesignRendersDefaultWithoutCrashing() {
        SettingsStore(context).update {
            putString(SettingsStore.COVER_DESIGN, "orbit")
            putString(SettingsStore.INNER_DESIGN, "flip")
        }
        rule.setContent {
            CompositionLocalProvider(LocalStandbySources provides FixedSources()) {
                StandbyScreen(Posture.Flat, {}, {})
            }
        }
        rule.onNodeWithTag("preset-play-dot-mono-weather-CoverLandscape").assertExists()
    }

    @Test @Config(qualifiers = "w777dp-h700dp-land-450dpi")
    fun staleAlbumPreferenceLeavesMusicAsTheLastInnerPage() {
        context.getSharedPreferences("standby", Context.MODE_PRIVATE).edit()
            .putLong("photoAlbumId", 42L).putBoolean("unfoldedPhotos", true).commit()
        rule.setContent {
            CompositionLocalProvider(LocalStandbySources provides FixedSources()) {
                StandbyScreen(Posture.Flat, {}, {})
            }
        }
        repeat(3) {
            rule.onRoot().performTouchInput { swipeLeft(startX = width * 0.9f, endX = width * 0.1f) }
            rule.waitForIdle()
        }
        rule.onNodeWithText("재생 중인 음악이 없어요").assertIsDisplayed()
    }

    @Test @Config(qualifiers="w896dp-h384dp-land-450dpi")
    fun musicControlsReachCurrentPlayer(){
        val media=media()
        val sources=FixedSources(media=media)
        rule.setContent{CompositionLocalProvider(LocalStandbySources provides sources){StandbyScreen(Posture.Flat,{},{})}}
        val controls=shadowOf(media.now.controller.transportControls)
        val actions=listOf(PlaybackState.ACTION_SKIP_TO_PREVIOUS,PlaybackState.ACTION_PAUSE,PlaybackState.ACTION_SKIP_TO_NEXT)
        actions.forEachIndexed{i,expected->
            rule.onNodeWithTag("preset-media-$i").performClick()
            assertEquals(expected,controls.lastPerformedAction)
        }
    }
}
