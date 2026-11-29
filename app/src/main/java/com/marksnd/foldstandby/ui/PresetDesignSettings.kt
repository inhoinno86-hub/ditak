package com.marksnd.foldstandby.ui

import android.content.res.Configuration
import android.graphics.Insets
import android.view.Surface
import android.view.WindowInsets
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.marksnd.foldstandby.data.DayBounds
import com.marksnd.foldstandby.data.DesignDisplay
import com.marksnd.foldstandby.data.HangulFace
import com.marksnd.foldstandby.data.HangulLight
import com.marksnd.foldstandby.data.NightMode
import com.marksnd.foldstandby.data.PresetDesign
import com.marksnd.foldstandby.data.Settings
import com.marksnd.foldstandby.data.SettingsStore
import com.marksnd.foldstandby.data.designFor
import com.marksnd.foldstandby.data.refreshSunLocation
import com.marksnd.foldstandby.data.sunBounds
import java.time.LocalDate
import java.time.ZoneId

internal enum class PreviewAppearance { Current, Day, Night, Rested }

@Composable
internal fun PresetDesignSettings(store: SettingsStore, settings: Settings) {
    val korean=settings.korean
    fun label(ko: String,en: String)=if(korean)ko else en
    val configuration=LocalConfiguration.current
    val context=LocalContext.current
    val density=LocalDensity.current
    val metrics=remember(configuration) {context.getSystemService(WindowManager::class.java).currentWindowMetrics}
    val isInner=innerDisplay()
    var display by remember {mutableStateOf(if(isInner)DesignDisplay.Inner else DesignDisplay.Cover)}
    var landscape by remember {mutableStateOf(metrics.bounds.width()>=metrics.bounds.height())}
    var appearance by remember {mutableStateOf(PreviewAppearance.Current)}
    val deviceLocked by LocalStandbySources.current.locked()
    var lockedOverride by remember {mutableStateOf<Boolean?>(null)}
    val selected=settings.designFor(display)
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Text(label("기본 디자인", "Design"),style=MaterialTheme.typography.titleLarge)
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            FilterChip(display==DesignDisplay.Cover,{display=DesignDisplay.Cover},label={Text(label("커버 화면","Cover"))})
            FilterChip(display==DesignDisplay.Inner,{display=DesignDisplay.Inner},label={Text(label("내부 화면","Inner"))})
        }
        if(display==DesignDisplay.Inner) FilterChip(settings.innerDesign==null,{
            store.update {if(settings.innerDesign==null)putString(SettingsStore.INNER_DESIGN,settings.coverDesign.id)else remove(SettingsStore.INNER_DESIGN)}
        },label={Text(label("커버와 같은 디자인","Follow cover design"))})
        val designKey = if (display == DesignDisplay.Cover) SettingsStore.COVER_DESIGN else SettingsStore.INNER_DESIGN
        PresetDesign.entries.forEach { design ->
            OutlinedButton(
                onClick = { store.update { putString(designKey, design.id) } },
                modifier = Modifier.fillMaxWidth().testTag("choose-design-${design.id}"),
            ) {
                Text((if (selected == design) "✓ " else "") + design.label(korean))
            }
        }
        if (selected == PresetDesign.HangulWordClock) HangulClockSettings(store, settings)
        Text(label("선택하면 바로 적용돼요. 접힘과 회전에 맞춰 배치가 자동 전환됩니다.","Selections apply immediately. Layout adapts automatically when folding or rotating."),style=MaterialTheme.typography.bodySmall)
        Text(label("미리보기","Preview"),style=MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            FilterChip(landscape,{landscape=true},label={Text(label("가로","Landscape"))})
            FilterChip(!landscape,{landscape=false},label={Text(label("세로","Portrait"))})
        }
        PreviewAppearance.entries.chunked(2).forEach { row -> Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            row.forEach { mode -> FilterChip(appearance==mode,{appearance=mode},label={Text(when(mode){
                PreviewAppearance.Current->label("현재 설정","Current settings")
                PreviewAppearance.Day->label("주간","Day")
                PreviewAppearance.Night->label("야간","Night")
                PreviewAppearance.Rested->label("쉬는 화면","Rested")
            })}) }
        } }
        FilterChip(lockedOverride?:deviceLocked,{lockedOverride=!(lockedOverride?:deviceLocked)},label={Text(label("잠금 상태","Locked"))})
        val currentDisplay=if(innerDisplay())DesignDisplay.Inner else DesignDisplay.Cover
        val sameDisplay=display==currentDisplay
        val reference=PresetViewport.forScreen(display,landscape)
        val deviceLandscape=metrics.bounds.width()>=metrics.bounds.height()
        val swap=deviceLandscape!=landscape
        val widthDp=if(sameDisplay)(if(swap)metrics.bounds.height()else metrics.bounds.width())/density.density else reference.width*2/density.density
        val heightDp=if(sameDisplay)(if(swap)metrics.bounds.width()else metrics.bounds.height())/density.density else reference.height*2/density.density
        val insets=if(sameDisplay)metrics.windowInsets.getInsetsIgnoringVisibility(WindowInsets.Type.displayCutout())else Insets.NONE
        val cutout=if(swap && sameDisplay)Insets.of(insets.top,insets.right,insets.bottom,insets.left)else insets
        val rotation=((LocalView.current.display?.rotation?:Surface.ROTATION_0)+(if(swap)1 else 0))%4
        Text(if(sameDisplay)label("현재 화면 크기 기준 · 음악 조작은 비활성입니다.","Current display dimensions. Playback controls are disabled.")else label("Fold7 화면 비율 기준 예시입니다. 대상 화면에서 열면 실제 크기를 사용해요.","Fold7 aspect-ratio example. Reopen on that display to use its actual dimensions."),style=MaterialTheme.typography.bodySmall)
        PresetPreview(selected,display,settings,widthDp,heightDp,rotation,cutout,appearance,lockedOverride?:deviceLocked)
        Text(label("번인 방지 이동의 중앙 위치를 보여줘요. 알림·알람 빛·자동 꺼짐은 제외합니다.","Centered within pixel shifting. Notification banners, alarm glow and sleep are excluded."),style=MaterialTheme.typography.bodySmall)
    }
}

/** 디자인 K를 골랐을 때만 보이는 옵션. 커버·내부 화면이 함께 쓴다. */
@Composable
private fun HangulClockSettings(store: SettingsStore, settings: Settings) {
    val korean = settings.korean
    fun label(ko: String, en: String) = if (korean) ko else en
    Text(label("빛 색", "Light colour"), style = MaterialTheme.typography.labelLarge)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        HangulLight.entries.forEach { light ->
            FilterChip(
                selected = settings.hangul.light == light,
                onClick = { store.update { putString(SettingsStore.HANGUL_LIGHT, light.id) } },
                label = { Text(label(light.ko, light.en)) },
                modifier = Modifier.testTag("hangul-light-${light.id}"),
            )
        }
    }
    Text(label("시계판 (가로 화면)", "Dial (landscape)"), style = MaterialTheme.typography.labelLarge)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        HangulFace.entries.forEach { face ->
            FilterChip(
                selected = settings.hangul.face == face,
                onClick = { store.update { putString(SettingsStore.HANGUL_FACE, face.id) } },
                label = { Text(label(face.ko, face.en)) },
                modifier = Modifier.testTag("hangul-face-${face.id}"),
            )
        }
    }
    Text(label("주간 바탕색도 시계판을 따라가요.", "The day background follows the dial."), style = MaterialTheme.typography.bodySmall)
    Text(label("판 아래 문장", "Sentence under the grid"), style = MaterialTheme.typography.labelLarge)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(true, false).forEach { show ->
            FilterChip(
                selected = settings.hangul.sentence == show,
                onClick = { store.update { putBoolean(SettingsStore.HANGUL_SENTENCE, show) } },
                label = { Text(if (show) label("보이기", "Show") else label("숨기기", "Hide")) },
                modifier = Modifier.testTag("hangul-sentence-$show"),
            )
        }
    }
    Text(label("때 구분 (아침 · 낮 · 저녁 · 밤)", "Time-of-day words"), style = MaterialTheme.typography.labelLarge)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(false, true).forEach { sun ->
            FilterChip(
                selected = settings.hangul.sunPeriods == sun,
                onClick = { store.update { putBoolean(SettingsStore.HANGUL_SUN_PERIODS, sun) } },
                label = { Text(if (sun) label("일출·일몰", "Sunrise and sunset") else label("고정 시각", "Fixed hours")) },
                modifier = Modifier.testTag(if (sun) "hangul-periods-sun" else "hangul-periods-fixed"),
            )
        }
    }
    // 좌표가 아직 없으면(방금 위치를 허용한 경우 등) 날씨를 기다리지 않고 한 번 찾는다.
    val context = LocalContext.current
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val needsLocation = settings.hangul.sunPeriods && settings.sunCoords == null && lifecycle == Lifecycle.State.RESUMED
    LaunchedEffect(needsLocation) { if (needsLocation) refreshSunLocation(context) }
    val today by LocalStandbySources.current.today()
    Text(
        periodSummary(settings, today, ZoneId.systemDefault()),
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.testTag("hangul-periods-summary"),
    )
}

/** 지금 고른 방식으로 오늘 어떤 시각에 때 글자가 바뀌는지, 일출·일몰을 못 쓰면 그 이유. */
internal fun periodSummary(settings: Settings, today: LocalDate, zone: ZoneId): String {
    val korean = settings.korean
    fun hours(b: DayBounds) = if (korean) {
        "아침 ${b.morning}시 · 낮 ${b.day}시 · 저녁 ${b.evening}시 · 밤 ${b.night}시"
    } else {
        "morning ${b.morning}:00 · day ${b.day}:00 · evening ${b.evening}:00 · night ${b.night}:00"
    }
    val fixed = hours(DayBounds.Fixed)
    if (!settings.hangul.sunPeriods) return if (korean) "${fixed}부터" else "From $fixed"
    if (settings.sunCoords == null) {
        return if (korean) "위치를 몰라 고정 시각을 써요: $fixed. 위의 ‘대략적 위치’ 권한을 허용하면 일출·일몰을 따라가요."
        else "Location unknown, using fixed hours: $fixed. Allow approximate location above to follow the sun."
    }
    val bounds = sunBounds(today, settings.sunCoords, zone)
        ?: return if (korean) "이 위치와 폰 시간대에서는 일출·일몰을 쓸 수 없어 고정 시각을 써요: $fixed"
        else "Sunrise and sunset cannot be used for this place and time zone. Fixed hours: $fixed"
    return if (korean) "오늘은 ${hours(bounds)}부터. 매일 일출·일몰에 맞춰 바뀌어요."
    else "Today from ${hours(bounds)}. Follows sunrise and sunset each day."
}

@Composable
internal fun PresetPreview(
    design: PresetDesign, display: DesignDisplay, settings: Settings,
    widthDp: Float, heightDp: Float, rotation: Int, cutout: Insets,
    appearance: PreviewAppearance=PreviewAppearance.Current, locked: Boolean=false,
) {
    val sources=LocalStandbySources.current
    val dark by sources.isDark()
    val night=when(appearance){
        PreviewAppearance.Current -> when(settings.nightMode){NightMode.Auto->dark;NightMode.On->true;NightMode.Off->false}
        PreviewAppearance.Night -> true
        else -> false
    }
    val now=sources.now(smooth=false)
    val today by sources.today();val weather by sources.weather(settings.korean);val media by sources.nowPlaying()
    val battery by sources.battery();val agenda by sources.agenda(0);val alarm by sources.nextAlarm()
    val palette=design.palette(night,appearance==PreviewAppearance.Rested)
    CompositionLocalProvider(LocalPalette provides palette) {
        ScaledPresetViewport(widthDp,heightDp,rotation,cutout,display,design.background(night,appearance==PreviewAppearance.Rested,settings.hangul.face)) {
            PresetFace(design,display,now,PresetContent(today,weather,media,battery,agenda,alarm,settings.korean,
                settings.mondayFirst,settings.fahrenheit,settings.showBattery,locked,settings.hangul,sunCoords=settings.sunCoords),interactive=false)
        }
    }
}

@Composable
private fun ScaledPresetViewport(
    widthDp: Float,heightDp: Float,rotation: Int,cutout: Insets,display: DesignDisplay,
    background: Brush,content: @Composable ()->Unit,
) {
    val density=LocalDensity.current
    val configuration=LocalConfiguration.current
    BoxWithConstraints(Modifier.fillMaxWidth(),contentAlignment=Alignment.TopCenter) {
        val scale=minOf(maxWidth.value/widthDp,420f/heightDp,1f)
        var origin by remember {mutableStateOf(Offset.Zero)}
        val virtual=remember(configuration,widthDp,heightDp,display) {Configuration(configuration).apply {
            screenWidthDp=widthDp.toInt();screenHeightDp=heightDp.toInt()
            smallestScreenWidthDp=if(display==DesignDisplay.Inner)maxOf(600,minOf(screenWidthDp,screenHeightDp))else minOf(599,screenWidthDp,screenHeightDp)
            orientation=if(widthDp>=heightDp)Configuration.ORIENTATION_LANDSCAPE else Configuration.ORIENTATION_PORTRAIT
        }}
        Box(Modifier.width((widthDp*scale).dp).height((heightDp*scale).dp).background(background)
            .testTag("preset-viewport").onGloballyPositioned {origin=it.positionInWindow()}) {
            CompositionLocalProvider(LocalDensity provides Density(density.density*scale,density.fontScale),LocalConfiguration provides virtual,
                LocalCameraViewport provides CameraViewport((widthDp*density.density).toInt(),(heightDp*density.density).toInt(),rotation,scale,origin)) {
                StandbyContentFrame(PaddingValues.Absolute(left=(cutout.left/density.density).dp,top=(cutout.top/density.density).dp,
                    right=(cutout.right/density.density).dp,bottom=(cutout.bottom/density.density).dp),
                    shiftRange(minOf(widthDp,heightDp).dp)) {content()}
            }
        }
    }
}
