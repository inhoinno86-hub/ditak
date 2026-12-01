package com.marksnd.foldstandby.ui

import android.view.Window
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.CustomAccessibilityAction
import android.view.WindowManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalContext
import com.marksnd.foldstandby.data.systemBrightness
import kotlinx.coroutines.delay
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.marksnd.foldstandby.data.DesignDisplay
import com.marksnd.foldstandby.data.designFor
import com.marksnd.foldstandby.data.AgendaState
import com.marksnd.foldstandby.data.NightMode
import com.marksnd.foldstandby.data.MediaState
import com.marksnd.foldstandby.data.Settings
import com.marksnd.foldstandby.data.SettingsStore
import com.marksnd.foldstandby.data.ScreenProtection
import com.marksnd.foldstandby.data.QUIET_PEEK_MS
import com.marksnd.foldstandby.data.glowLevel
import com.marksnd.foldstandby.data.isQuiet
import com.marksnd.foldstandby.data.minuteOfDay
import com.marksnd.foldstandby.data.rememberSettings
import com.marksnd.foldstandby.data.rememberSettingsStore
import com.marksnd.foldstandby.service.NotificationBus
import kotlin.math.abs
import kotlin.math.roundToInt

/** 화면 밝기를 0~1로 정한다. null이면 시스템 밝기를 따른다. */
fun applyBrightness(window: Window, level: Float?) {
    window.attributes = window.attributes.apply {
        screenBrightness = level ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
    }
}

/** 이만큼 움직이지 않고 누르고 있으면 설정을 연다. */
private const val LONG_PRESS_MS = 700L

/** 밤에 이만큼 움직임도 터치도 없으면 화면을 거의 끈다. */
private const val SLEEP_AFTER_MS = 60_000L

/** 낮에 이만큼 움직임도 터치도 새 알림도 없으면 쉬는 화면(어둡게, 큰 글자는 외곽선)으로 바꾼다. */
internal const val REST_AFTER_MS = 10 * 60_000L

/** 쉬는 화면의 창 밝기. 폰 밝기가 이보다 낮으면 폰 밝기를 따른다(어두운 방에서 더 밝아지지 않게). */
private const val REST_BRIGHTNESS = 0.3f

/**
 * 화면을 옮기는 범위(±). 플립 커버처럼 작은 화면(짧은 변 360dp 미만, 긴 변 [SMALL_LONG_SIDE] 미만)은 글자가 너무 작아지지 않게 반만.
 * 폴드5 커버(344×882dp)처럼 좁기만 하고 긴 화면은 큰 숫자가 커서 보통 범위로 옮긴다.
 */
private val SHIFT_RANGE = 16.dp
private val SHIFT_RANGE_SMALL = 8.dp
private val SMALL_LONG_SIDE = 600.dp

/**
 * 폴드8 울트라 안쪽(짧은 변 802dp)처럼 아주 큰 화면, 플립5 메인(1005×412dp)처럼 아주 긴 화면은
 * 큰 숫자 획도 커지므로 조금 더 옮긴다. 폴드8 안쪽(657dp)·S26+(891dp)까지는 그대로.
 */
private val SHIFT_RANGE_LARGE = 20.dp
private val LARGE_SHORT_SIDE = 760.dp
private val LARGE_LONG_SIDE = 1000.dp

internal fun shiftRange(width: Dp, height: Dp): Dp {
    val short = minOf(width, height)
    val long = maxOf(width, height)
    return when {
        short < 360.dp && long < SMALL_LONG_SIDE -> SHIFT_RANGE_SMALL
        short >= LARGE_SHORT_SIDE || long >= LARGE_LONG_SIDE -> SHIFT_RANGE_LARGE
        else -> SHIFT_RANGE
    }
}

/** 알람 전 빛의 색. 해 뜨기 전 하늘 같은 호박색. */
private val Amber = Color(0xFFFFA94D)

private const val PAGE_COUNT = 3

/** 처음 쉴 때 보여주는 안내가 떠 있는 시간. */
private const val REST_HINT_MS = 8_000L

/**
 * 스탠바이 화면 전체. Activity와 화면 보호기가 같이 쓴다.
 * 좌우로 밀면 디자인 / 날씨 / 재생 중. 디자인은 설정에서 고른다.
 */
@Composable
fun StandbyScreen(
    posture: Posture,
    onOpenSettings: () -> Unit,
    onBrightness: (Float?) -> Unit,
    openCount: Int = 0,
    /** 쉬거나(낮) 거의 꺼질 때(밤) true. 앱은 이때 아래 내비게이션 막대도 숨긴다. */
    onRest: (Boolean) -> Unit = {},
    /** Only provided by hosts while external power is attached. */
    onPauseCharging: (() -> Unit)? = null,
) {
    val sources = LocalStandbySources.current
    val store = rememberSettingsStore()
    val settings by rememberSettings(store)
    val edgeStore = rememberEdgeOptionsStore()
    val edgeOptions by rememberEdgeOptions(edgeStore)
    val edgeSession = remember { EdgeSession() }
    val manualBrightness = edgeSession.brightness
    var edgeFeedback by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    val edgeContext = LocalContext.current
    val mediaVolume = remember(edgeContext) { MediaVolume(edgeContext) }
    val updateBrightness by rememberUpdatedState(onBrightness)
    DisposableEffect(Unit) {
        onDispose { updateBrightness(null) }
    }
    val dark by sources.isDark()
    val tick by sources.now(smooth = false)

    // 알람 전 은은한 빛: 빛이 켜지면 야간(빨강)보다 우선한다.
    val nextAlarm by sources.nextAlarm()
    val ringing by NotificationBus.ringingAlarm.collectAsState()
    val glow = if (settings.alarmGlow) glowLevel(tick, nextAlarm, ringing != null) else null

    // 잠자는 시간: 알람 전 빛이 없을 때만. 알람 빛이 켜지면 잠자는 시간이어도 빛이 우선한다.
    val quietWindow = glow == null && settings.quietEnabled &&
        isQuiet(minuteOfDay(tick), settings.quietStartMin, settings.quietEndMin)
    val night = glow == null && when (settings.nightMode) {
        NightMode.Auto -> dark
        NightMode.On -> true
        NightMode.Off -> false
    }
    DisposableEffect(edgeSession, night) {
        if (!night) EdgeManualControl.activeSession = edgeSession
        onDispose {
            edgeSession.brightness = null
            if (EdgeManualControl.activeSession === edgeSession) EdgeManualControl.activeSession = null
        }
    }

    // 가만히 두면 쉬기: 밤에는 1분 뒤 거의 끄고, 낮에는 10분 뒤 어둡게(쉬는 화면). 움직이거나 만지면 다시 켠다.
    // 새 알림이 오거나 음악이 재생 중이면 쉬지 않는다.
    val lastMotion by sources.lastMotion(enabled = settings.wakeOnMotion && !quietWindow)
    var lastTouch by remember { mutableLongStateOf(sources.currentTimeMillis()) }
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val protectionActive = onPauseCharging != null && lifecycleState == Lifecycle.State.RESUMED &&
        settings.screenProtection != ScreenProtection.Off
    var lastProtectionInput by remember(protectionActive, settings.screenProtection) {
        mutableLongStateOf(sources.elapsedRealtime())
    }
    val stage = if (protectionActive) {
        protectionStage(settings.screenProtection, settings.protectionRestDelayMinutes, sources.elapsedRealtime() - lastProtectionInput)
    } else ProtectionStage.Full
    val recordInput by rememberUpdatedState {
        lastTouch = sources.currentTimeMillis()
        lastProtectionInput = sources.elapsedRealtime()
    }
    val nightSince = remember(night) { sources.currentTimeMillis() }
    val latestNotification by NotificationBus.latest.collectAsState()
    val media by sources.nowPlaying()
    val playing = (media as? MediaState.Playing)?.now?.playing == true
    val lastActive = maxOf(lastMotion, lastTouch, nightSince, latestNotification?.postedAt ?: 0L)
    // 잠자는 시간에는 움직임·알림·음악이 깨우지 않는다. 화면을 만지면 10초만 시각을 보여준다.
    val quietBlank = quietWindow && tick - lastTouch > QUIET_PEEK_MS
    // 만져서 시각을 보는 10초: 어두운 방이면 야간 색상, 밝은 방이면 쉬는 화면 수준으로 보여준다.
    val quietPeek = quietWindow && !quietBlank
    val protectionRest = stage != ProtectionStage.Full && glow == null && !quietWindow
    val displayNight = night && !protectionRest
    val asleep = quietBlank || (!protectionActive && settings.wakeOnMotion && night && tick - lastActive > SLEEP_AFTER_MS)
    // 충전 중 화면 보호가 켜져 있으면 쉬는 시점은 설정한 시간(1~60분)만 따른다.
    val rested = protectionRest ||
        (!protectionActive && settings.wakeOnMotion && !night && glow == null && !playing && tick - lastActive > REST_AFTER_MS)
    val shouldEnd = stage == ProtectionStage.End && glow == null
    LaunchedEffect(shouldEnd) {
        if (shouldEnd) onPauseCharging?.invoke()
    }
    val wakeOnly = asleep || rested
    val wakeOnlyNow by rememberUpdatedState(wakeOnly)
    val hideControls = wakeOnly || quietWindow
    LaunchedEffect(wakeOnly) {
        if (wakeOnly) {
            edgeSession.brightness = null
            edgeFeedback = null
        }
    }
    LaunchedEffect(quietWindow) { if (quietWindow) edgeSession.brightness = null }
    LaunchedEffect(hideControls) { onRest(hideControls) }
    val locked by sources.locked()
    val context = LocalContext.current
    val openSettings by rememberUpdatedState(onOpenSettings)
    val haptic = LocalHapticFeedback.current

    val activeManualBrightness = manualBrightness.takeUnless { wakeOnly }
    val brightness = when {
        night -> activeManualBrightness
        quietPeek && activeManualBrightness != null -> activeManualBrightness
        else -> {
            val restLimit = minOf(REST_BRIGHTNESS, systemBrightness(context) ?: REST_BRIGHTNESS)
            val alarmBrightness = glow?.let { 0.05f + 0.95f * (it * 20).roundToInt() / 20f }
            resolveBrightness(alarmBrightness, activeManualBrightness, asleep, rested, quietPeek, restLimit)
        }
    }
    val currentBrightness by rememberUpdatedState(brightness)
    LaunchedEffect(brightness) { updateBrightness(brightness) }
    LaunchedEffect(edgeFeedback) { if (edgeFeedback != null) { delay(1200); edgeFeedback = null } }
    val sleepShade by animateFloatAsState(
        when {
            quietBlank -> 1f // 잠자는 시간: 순검정(OLED 픽셀이 꺼진다)
            asleep -> 0.93f
            else -> 0f
        },
        tween(if (asleep) 2000 else 300),
        label = "sleep",
    )

    val design = settings.designFor(if (innerDisplay()) DesignDisplay.Inner else DesignDisplay.Cover)
    val day = design.dayPalette()
    val palette = when {
        displayNight -> design.palette(night = true)
        rested || quietPeek -> design.palette(night = false, rested = true)
        else -> day
    }
    // 처음 쉬거나 거의 꺼질 때 한 번만 "움직이거나 만지면 다시 켜져요"를 알려 준다.
    var restHint by remember { mutableStateOf(false) }
    val hintWanted = !protectionRest && ((asleep && !quietBlank) || rested)
    LaunchedEffect(hintWanted) {
        if (hintWanted && !store.restHintSeen) {
            store.update { putBoolean(SettingsStore.REST_HINT_SEEN, true) }
            restHint = true
            delay(REST_HINT_MS)
            restHint = false
        }
    }

    CompositionLocalProvider(
        LocalPalette provides palette,
        LocalKorean provides settings.korean,
        LocalMondayFirst provides settings.mondayFirst,
        LocalFahrenheit provides settings.fahrenheit,
        LocalLocked provides locked,
    ) {
        val agenda by sources.agenda(openCount)
        val today by sources.today()
        val density = LocalDensity.current
        val safeTop by rememberUpdatedState(
            maxOf(WindowInsets.safeDrawing.getTop(density).toFloat(), with(density) { 24.dp.toPx() }),
        )
        val safeBottom by rememberUpdatedState(
            maxOf(WindowInsets.safeDrawing.getBottom(density).toFloat(), with(density) { 48.dp.toPx() }),
        )
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .background(design.background(displayNight, rested || quietPeek, settings.hangul.face))
                .semantics {
                    customActions = if (protectionRest) listOf(
                        CustomAccessibilityAction(if (settings.korean) "디탁 디자인 보기" else "Show Ditak design") {
                            recordInput()
                            true
                        },
                    ) else if (hideControls) emptyList() else buildList {
                        if (edgeOptions.brightness) {
                            add(CustomAccessibilityAction(if (settings.korean) "밝기 증가" else "Increase brightness") {
                                edgeSession.brightness = ((currentBrightness ?: systemBrightness(context) ?: 0.5f) + 0.05f).coerceIn(0f, 1f); true
                            })
                            add(CustomAccessibilityAction(if (settings.korean) "밝기 감소" else "Decrease brightness") {
                                edgeSession.brightness = ((currentBrightness ?: systemBrightness(context) ?: 0.5f) - 0.05f).coerceIn(0f, 1f); true
                            })
                        }
                        if (edgeOptions.volume) {
                            add(CustomAccessibilityAction(if (settings.korean) "미디어 볼륨 증가" else "Increase media volume") { mediaVolume.adjust(mediaVolume.fraction() + 0.1f); true })
                            add(CustomAccessibilityAction(if (settings.korean) "미디어 볼륨 감소" else "Decrease media volume") { mediaVolume.adjust(mediaVolume.fraction() - 0.1f); true })
                        }
                    }
                }
                .pointerInput(edgeOptions) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        // The first touch can wake and adjust an edge control without reaching child controls.
                        val waking = wakeOnlyNow
                        var side = if (down.isConsumed) 0 else edgeSide(
                            down.position.x, down.position.y, size.width.toFloat(), size.height.toFloat(),
                            edgeOptions.widthDp.dp.toPx(), safeTop, safeBottom, edgeOptions.brightness, edgeOptions.volume,
                        )
                        val start = when {
                            side < 0 -> currentBrightness.takeUnless { waking } ?: systemBrightness(context) ?: 0.5f
                            side > 0 -> mediaVolume.fraction()
                            else -> 0f
                        }
                        recordInput()
                        if (waking) down.consume()
                        var claimed = false
                        var lastValue = start
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            recordInput()
                            val change = event.changes.singleOrNull()?.takeUnless { it.isConsumed }
                            if (waking) event.changes.forEach { it.consume() }
                            if (side == 0) continue
                            if (change == null || change.id != down.id || !change.pressed) {
                                side = 0
                                continue
                            }
                            val dy = change.position.y - down.position.y
                            if (!claimed) {
                                val dx = abs(change.position.x - down.position.x)
                                if (maxOf(dx, abs(dy)) < viewConfiguration.touchSlop) continue
                                if (abs(dy) <= dx) {
                                    side = 0
                                    continue
                                }
                                claimed = true
                            }
                            val value = (start - dy / size.height * edgeOptions.sensitivity).coerceIn(0f, 1f)
                            if (abs(value - lastValue) >= (if (side < 0) 0.005f else 0.01f) &&
                                (side < 0 || abs(value - start) >= 0.015f)) {
                                lastValue = if (side < 0) {
                                    edgeSession.brightness = value
                                    value
                                } else mediaVolume.adjust(value)
                                edgeFeedback = side to (lastValue * 100).roundToInt()
                            }
                            change.consume()
                        } while (event.changes.any { it.pressed })
                    }
                }
                .pointerInput(Unit) {
                    // 화면을 길게 누르면(움직이지 않고) 설정 화면을 연다. 자는 화면을 깨우는 터치는 제외.
                    awaitEachGesture {
                        val down = awaitFirstDown(pass = PointerEventPass.Initial)
                        val released = withTimeoutOrNull(LONG_PRESS_MS) {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null || !change.pressed || change.isConsumed || event.changes.size > 1 ||
                                    (change.position - down.position).getDistance() > viewConfiguration.touchSlop
                                ) break
                            }
                        }
                        if (released == null) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            openSettings()
                            // 손을 뗄 때까지의 움직임은 넘김·버튼으로 보내지 않는다.
                            do {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                event.changes.forEach { it.consume() }
                            } while (event.changes.any { it.pressed })
                        }
                    }
                },
        ) {
            // A preset owns the entire canvas, including partially unfolded inner displays.
            val range = shiftRange(maxWidth, maxHeight)
            val shift by sources.pixelShift(with(LocalDensity.current) { range.roundToPx() })
            StandbyContentFrame(cutout = WindowInsets.displayCutout.asPaddingValues(), range = range, shift = shift) {
                StandbyPages(settings, openCount, agenda, nextAlarm, media,
                    clockOnly = protectionRest, showWeatherEffect = !hideControls, tabletop = posture == Posture.Tabletop)
            }
            // K의 쉬는 화면에서는 알림 아이콘도 큰 이동 주기에 맞춰 옮긴다(번인 방지).
            val (restX, restY) = if (design.restsAsWords(palette)) hangulRestPosition(hangulRestSlot(tick)) else 0.5f to 0f
            NotificationIcons(Modifier.align(Alignment.TopCenter).padding(WindowInsets.displayCutout.asPaddingValues())
                .offset(x = maxWidth * (restX - 0.5f) * 0.6f, y = 24.dp * restY))
            if (!protectionRest) {
                NotificationBanner(maxWidth, Modifier.align(Alignment.TopCenter))
            }
            if (glow != null) {
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            listOf(Amber.copy(alpha = 0.08f + 0.22f * glow), Amber.copy(alpha = 0.2f + 0.45f * glow)),
                        ),
                    ),
                )
            }
            if (sleepShade > 0f) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = sleepShade)))
            }
            if (edgeFeedback != null && !wakeOnly) {
                val (side, percent) = edgeFeedback!!
                Label((if (side < 0) "☀ " else "♫ ") + "$percent%", 18.dp,
                    palette.secondary, Modifier.align(if (side < 0) Alignment.CenterStart else Alignment.CenterEnd).padding(20.dp))
            }
            if (restHint && !protectionRest) {
                Label(
                    if (settings.korean) "움직이거나 만지면 다시 켜져요" else "Move or touch to wake",
                    18.dp, palette.secondary, Modifier.align(Alignment.BottomCenter).padding(bottom = 32.dp),
                )
            }
            if (onPauseCharging != null && !hideControls) {
                // 세로 화면(커버·일반 폰)과 길쭉한 가로 화면(S 시리즈·플립·폴드7 커버)은 음악 버튼이 오른쪽 아래까지
                // 내려와 이 버튼과 누르는 자리가 겹친다. 그런 화면에서는 왼쪽 아래에 둔다.
                val atStart = !innerDisplay() && (maxHeight > maxWidth || maxWidth / maxHeight >= HALF_SPLIT_MIN_RATIO)
                TextButton(
                    onClick = onPauseCharging,
                    modifier = Modifier.align(if (atStart) Alignment.BottomStart else Alignment.BottomEnd)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
                    colors = ButtonDefaults.textButtonColors(
                        containerColor = Color(0xD9141414), contentColor = Color(0xFFB0B0B0),
                    ),
                ) {
                    Text(if (settings.korean) "이번 충전 동안 끄기" else "Turn off for this charge")
                }
            }
        }
    }
}

@Composable
private fun StandbyPages(
    settings: Settings, openCount: Int, agenda: AgendaState, nextAlarm: Long?,
    media: MediaState, clockOnly: Boolean, showWeatherEffect: Boolean, tabletop: Boolean,
) {
    val sources = LocalStandbySources.current
    val display = if (innerDisplay()) DesignDisplay.Inner else DesignDisplay.Cover
    val design = settings.designFor(display)
    val now = sources.now(smooth = false)
    val tick = now
    val today by sources.today()
    val weather by sources.weather(settings.korean)
    val battery by sources.battery()
    val locked = LocalLocked.current
    val pager = rememberPagerState { PAGE_COUNT }
    LaunchedEffect(openCount, display, design) { pager.scrollToPage(0) }
    val displayedMedia = remember(media, clockOnly) {
        if (clockOnly && media is MediaState.Playing) MediaState.Playing(media.now.copy(art = null)) else media
    }
    val content = PresetContent(today, weather, displayedMedia, battery, agenda, nextAlarm,
        settings.korean, settings.mondayFirst, settings.fahrenheit, settings.showBattery, locked, settings.hangul, tabletop, settings.sunCoords)
    if (clockOnly) {
        PresetFace(design, display, now, content, interactive = false, showWeatherEffect = false)
        return
    }
    HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
        when (page) {
            0 -> PresetFace(design, display, now, content,
                showWeatherEffect = showWeatherEffect && pager.currentPage == 0)
            1 -> WeatherPage(weather)
            2 -> NowPlayingPage(media, tick)
        }
    }
}

/** 아이폰 듀오처럼 오른쪽 가장자리에 세로로 놓인 페이지 점. */
@Composable
fun StyleDots(count: Int, current: Int, modifier: Modifier) {
    val p = LocalPalette.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val dot = maxHeight * 0.011f
        Column(
            modifier.padding(end = maxWidth * 0.012f),
            verticalArrangement = Arrangement.spacedBy(dot * 1.4f),
        ) {
            repeat(count) { i ->
                // 늘 같은 자리에 켜져 있어 흰색 대신 회색(번인 방지).
                Box(Modifier.size(dot).background(if (i == current) p.secondary else p.dim, CircleShape))
            }
        }
    }
}
