package com.marksnd.foldstandby.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Insets
import android.media.session.MediaController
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
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureRoboImage
import com.marksnd.foldstandby.data.*
import org.json.JSONArray
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.util.TimeZone
import kotlin.math.abs

@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=[36])
class PlayDotMonoTest {
    @get:Rule val rule = createComposeRule()
    private lateinit var context: Context
    private lateinit var session: MediaSession
    private val record = RoborazziOptions(taskType=RoborazziTaskType.Record)
    private val dir get() = File("build/reports/play-dot-mono").apply { mkdirs() }
    private val design = PresetDesign.PlayDotMono
    @Before fun setup() {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Seoul"))
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("standby", Context.MODE_PRIVATE).edit().clear().commit()
        session = MediaSession(context,"play-dot-native-test").also { it.isActive=true }
    }
    @After fun cleanup() { session.release() }
    private fun playing(title:String="Playground",artist:String="modi") = MediaState.Playing(NowPlaying(title,artist,null,"Test player",true,0,SystemClock.elapsedRealtime(),0f,100000,MediaController(context,session.sessionToken)))
    private fun content(long:Boolean=false,korean:Boolean=false,media:MediaState=playing(),showBattery:Boolean=true):PresetContent {
        val sources=FixedSources()
        val weather=sources.weatherState.weather.copy(place=if(long)"서울특별시" else "Seoul",temp=18,code=2)
        return PresetContent(LocalDate.of(2025,1,14),WeatherState.Ready(weather),media,BatteryInfo(72,0),sources.agendaState,null,korean,true,false,showBattery,false)
    }
    private fun save(bitmap:Bitmap,name:String) {File(dir,name).outputStream().use{bitmap.compress(Bitmap.CompressFormat.PNG,100,it)};bitmap.recycle()}

    @Test fun all5760NativeFramesMatchIndependentApprovedJavascriptPositions() {
        val source=javaClass.getResourceAsStream("/play_dot_reference.json")!!.bufferedReader().use{it.readText()}
        val expected=JSONArray(source);val assets=PlayDotAssets.load(context)
        assertEquals(5760,expected.length())
        for(i in 0 until expected.length()) {
            val row=expected.getJSONArray(i);val name=row.getString(0).replaceFirstChar{it.uppercaseChar()};val view=PresetViewport.valueOf(name)
            val frame=assets.frame(view,row.getInt(1),row.getInt(2));assertEquals(row.getDouble(3),frame.scale.toDouble(),.001)
            frame.glyphs.forEachIndexed { slot,p ->
                val glyph=assets.glyphs.getValue(p.digit);val b=row.getJSONArray(4).getJSONArray(slot)
                val actual=listOf(p.x,p.y+glyph.top*p.scale,glyph.width*p.scale,glyph.height*p.scale)
                actual.forEachIndexed { n,value -> assertEquals("$name ${row.getInt(1)}:${row.getInt(2)} slot$slot field$n",b.getDouble(n),value.toDouble(),.001) }
            }
            frame.circles.forEachIndexed { n,c -> val e=row.getJSONArray(5).getJSONArray(n);assertEquals(e.getDouble(0),c.x.toDouble(),.001);assertEquals(e.getDouble(1),c.y.toDouble(),.001);assertEquals(e.getDouble(2),c.radius.toDouble(),.001) }
        }
        for(view in PresetViewport.entries){val music=presetLayout(view).music;assertTrue(music.width>0 && music.height>0)}
    }

    @Test fun actualNativeScreensAndLongMetadataFitApprovedPanels() {
        val times=listOf(10 to 34,0 to 0,11 to 11,8 to 8,12 to 56,19 to 47,23 to 59,9 to 59,10 to 0)
        for(view in PresetViewport.entries) {
            val painter=PlayDotPainter(context,view,content(),design.dayPalette())
            for((h,m)in times) {
                val bitmap=Bitmap.createBitmap(view.width.toInt(),view.height.toInt(),Bitmap.Config.ARGB_8888)
                val time=LocalDate.of(2025,1,14).atTime(h,m).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                painter.draw(Canvas(bitmap),time)
                assertFalse("Default text truncated in $view",painter.truncatedText)
                painter.textRegions.forEach{assertTrue("Text outside $view: $it",it.left>=0&&it.top>=0&&it.right<=view.width+1&&it.bottom<=view.height+1)}
                save(bitmap,"${view.name}-%02d%02d.png".format(h,m))
            }
            for((suffix,data,palette)in listOf(
                Triple("long",content(true,true,playing("늦은 밤 서울의 불빛 아래에서 함께 듣는 아주 긴 노래 제목 — A Quiet Walk Through the City at Midnight","모디와 함께하는 아주 긴 아티스트 이름 · The Playground Ensemble")),design.dayPalette()),
                Triple("night",content(korean=true),design.palette(true)),
                Triple("rested",content(korean=true),design.palette(false,true)),
                Triple("noaccess",content(media=MediaState.NoAccess),design.dayPalette()),
                Triple("idle-hidden-battery",content(media=MediaState.Idle,showBattery=false),design.dayPalette()))) {
                val bitmap=Bitmap.createBitmap(view.width.toInt(),view.height.toInt(),Bitmap.Config.ARGB_8888)
                val p=PlayDotPainter(context,view,data,palette)
                p.draw(Canvas(bitmap),LocalDate.of(2025,1,14).atTime(10,34).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
                assertFalse("Expected full fixture in $view $suffix",p.truncatedText)
                p.textRegions.forEach{assertTrue("Text outside $view $suffix: $it",it.left>=0&&it.top>=0&&it.right<=view.width+1&&it.bottom<=view.height+1)}
                save(bitmap,"${view.name}-$suffix.png")
            }
        }
    }

    @Test @Config(qualifiers="w896dp-h384dp-land-450dpi") fun realCoverLandscapeAndSettingsPreviewAgree()=captureRuntime(DesignDisplay.Cover,896f,384f)
    @Test @Config(qualifiers="w384dp-h896dp-port-450dpi") fun realCoverPortraitAndSettingsPreviewAgree()=captureRuntime(DesignDisplay.Cover,384f,896f)
    @Test @Config(qualifiers="w777dp-h700dp-land-450dpi") fun realInnerLandscapeAndSettingsPreviewAgree()=captureRuntime(DesignDisplay.Inner,777f,700f)
    @Test @Config(qualifiers="w700dp-h777dp-port-450dpi") fun realInnerPortraitAndSettingsPreviewAgree()=captureRuntime(DesignDisplay.Inner,700f,777f)
    private fun captureRuntime(display:DesignDisplay,width:Float,height:Float) {
        val store=SettingsStore(context);store.update{putString(SettingsStore.COVER_DESIGN,design.id);putString(SettingsStore.INNER_DESIGN,design.id);putInt(SettingsStore.NIGHT,NightMode.Off.ordinal);putBoolean(SettingsStore.ALARM_GLOW,false)}
        val preview=mutableStateOf(false);val sources=FixedSources(media=playing())
        rule.setContent{CompositionLocalProvider(LocalStandbySources provides sources){
            if(preview.value)Box(Modifier.width(360.dp)){PresetPreview(design,display,store.read(),width,height,Surface.ROTATION_0,Insets.NONE)}else StandbyScreen(Posture.Flat,{},{})
        }}
        val view=PresetViewport.forScreen(display,width>=height)
        val description=rule.onNodeWithTag("preset-${design.id}-${view.name}").fetchSemanticsNode().config[SemanticsProperties.ContentDescription].joinToString()
        assertTrue(description.contains("09:41"));assertTrue(description.contains("Playground"));assertFalse(description.contains("Design review"))
        rule.onNodeWithTag("preset-media-1").assertExists()
        val live=File(dir,"${view.name}-runtime.png");val small=File(dir,"${view.name}-preview.png")
        rule.onRoot().captureRoboImage(live.path,roborazziOptions=record)
        rule.runOnIdle{preview.value=true};rule.onNodeWithTag("preset-viewport").captureRoboImage(small.path,roborazziOptions=record)
        val a=BitmapFactory.decodeFile(live.path);val b=BitmapFactory.decodeFile(small.path);val resized=Bitmap.createScaledBitmap(a,b.width,b.height,true)
        var sum=0.0;for(y in 0 until b.height)for(x in 0 until b.width){val ca=resized.getPixel(x,y);val cb=b.getPixel(x,y);sum+=abs((ca shr 16 and 255)-(cb shr 16 and 255))+abs((ca shr 8 and 255)-(cb shr 8 and 255))+abs((ca and 255)-(cb and 255))}
        val mean=sum/(b.width*b.height*3);println("Play Dot $view runtime/preview mean RGB delta $mean");assertTrue(mean<3)
        a.recycle();b.recycle();resized.recycle()
    }

    @Test @Config(qualifiers="w777dp-h700dp-land-450dpi") fun lockedInnerRetainsMusicWithoutCalendarOrHiddenControls() {
        SettingsStore(context).update{putString(SettingsStore.COVER_DESIGN,design.id);putInt(SettingsStore.NIGHT,NightMode.On.ordinal);putBoolean(SettingsStore.ALARM_GLOW,false)}
        rule.setContent{CompositionLocalProvider(LocalStandbySources provides FixedSources(media=playing(),locked=true)){StandbyScreen(Posture.Flat,{},{})}}
        val desc=rule.onNodeWithTag("preset-${design.id}-InnerLandscape").fetchSemanticsNode().config[SemanticsProperties.ContentDescription].joinToString()
        assertTrue(desc.contains("Playground"));assertFalse(desc.contains("Design review"));assertFalse(desc.contains("일정"))
        rule.onNodeWithTag("preset-media-1").assertDoesNotExist();rule.onRoot().captureRoboImage(File(dir,"locked-night-runtime.png").path,roborazziOptions=record)
    }
    @Test @Config(qualifiers="w896dp-h384dp-land-450dpi") fun liveMinuteAdvanceAndActualRestModeRemainConnected() {
        SettingsStore(context).update { putString(SettingsStore.COVER_DESIGN,design.id);putInt(SettingsStore.NIGHT,NightMode.Off.ordinal);putBoolean(SettingsStore.ALARM_GLOW,false);putBoolean(SettingsStore.REST_HINT_SEEN,true) }
        val sources=FixedSources(media=MediaState.Idle)
        val rested=java.util.concurrent.atomic.AtomicBoolean(false)
        rule.setContent { CompositionLocalProvider(LocalStandbySources provides sources) { StandbyScreen(Posture.Flat,{},{},onRest={rested.set(it)}) } }
        rule.runOnIdle { sources.minutesLater.longValue=15 };rule.waitForIdle()
        assertTrue(rested.get())
        val description=rule.onNodeWithTag("preset-${design.id}-CoverLandscape").fetchSemanticsNode().config[SemanticsProperties.ContentDescription].joinToString()
        assertTrue(description.contains("09:56"));rule.onRoot().captureRoboImage(File(dir,"actual-rested-runtime.png").path,roborazziOptions=record)
    }

    @Test fun newSelectionPersistsAndCanDifferBetweenCoverAndInner() {
        val store=SettingsStore(context);store.update{putBoolean(SettingsStore.KOREAN,false)}
        rule.setContent{MaterialTheme{CompositionLocalProvider(LocalStandbySources provides FixedSources()){
            val state=rememberSettings(store);Column(Modifier.verticalScroll(rememberScrollState())){PresetDesignSettings(store,state.value)}
        }}}
        rule.onNodeWithTag("choose-design-play-dot-mono").performScrollTo().performClick()
        assertEquals(design,SettingsStore(context).read().designFor(DesignDisplay.Cover));assertEquals(design,store.read().designFor(DesignDisplay.Inner))
        rule.onNodeWithText("Inner",substring=false).performScrollTo().performClick()
        rule.onNodeWithTag("choose-design-play-dot-mono-weather").performScrollTo().performClick()
        assertEquals(design,store.read().coverDesign);assertEquals(PresetDesign.PlayDotMonoWeather,SettingsStore(context).read().innerDesign)
    }

    @Test fun weatherSelectionUsesSharedPreviewAndRestoresByStableId() {
        val weather = PresetDesign.PlayDotMonoWeather
        val store = SettingsStore(context)
        store.update { putBoolean(SettingsStore.KOREAN, false) }
        rule.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalStandbySources provides FixedSources()) {
                    val state = rememberSettings(store)
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        PresetDesignSettings(store, state.value)
                    }
                }
            }
        }
        rule.onNodeWithText("Cover", substring = false).performScrollTo().performClick()
        rule.onNodeWithTag("choose-design-play-dot-mono-weather").performScrollTo().performClick()
        rule.onNodeWithText("Portrait", substring = false).performScrollTo().performClick()
        rule.onNodeWithTag("preset-${weather.id}-CoverPortrait").assertExists()
        assertEquals(weather, SettingsStore(context).read().coverDesign)

        rule.onNodeWithText("Inner", substring = false).performScrollTo().performClick()
        rule.onNodeWithTag("preset-${weather.id}-InnerPortrait").assertExists()
        rule.onNodeWithTag("choose-design-play-dot-mono").performScrollTo().performClick()
        rule.onNodeWithTag("preset-${design.id}-InnerPortrait").assertExists()
        val restored = SettingsStore(context).read()
        assertEquals(weather, restored.designFor(DesignDisplay.Cover))
        assertEquals(design, restored.designFor(DesignDisplay.Inner))
    }
}
