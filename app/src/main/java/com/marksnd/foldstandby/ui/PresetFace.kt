package com.marksnd.foldstandby.ui

import android.graphics.Canvas as NativeCanvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.marksnd.foldstandby.data.AgendaState
import com.marksnd.foldstandby.data.BatteryInfo
import com.marksnd.foldstandby.data.Coords
import com.marksnd.foldstandby.data.DesignDisplay
import com.marksnd.foldstandby.data.HangulOptions
import com.marksnd.foldstandby.data.MediaState
import com.marksnd.foldstandby.data.PresetDesign
import com.marksnd.foldstandby.data.WeatherState
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal data class PresetContent(
    val today: LocalDate, val weather: WeatherState, val media: MediaState,
    val battery: BatteryInfo, val agenda: AgendaState, val alarm: Long?,
    val korean: Boolean, val mondayFirst: Boolean, val fahrenheit: Boolean,
    val showBattery: Boolean, val locked: Boolean,
    val hangul: HangulOptions = HangulOptions(),
    /** 가로 접힘선으로 반쯤 접어 세운 자세. 디자인 K의 플립 배치만 쓴다. */
    val tabletop: Boolean = false,
    /** 디자인 K의 일출·일몰 계산에 쓰는 좌표. */
    val sunCoords: Coords? = null,
)

/** Both preview and runtime use this dynamic renderer; no proposal image is bundled as a clock. */
@Composable
internal fun PresetFace(
    design: PresetDesign, display: DesignDisplay, now: State<Long>, content: PresetContent,
    modifier: Modifier = Modifier, interactive: Boolean = true, showWeatherEffect: Boolean = true,
) {
    val palette = LocalPalette.current
    val context = LocalContext.current
    val readableTime by remember(now) { derivedStateOf {
        Instant.ofEpochMilli(now.value).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm"))
    } }
    // K의 쉬는 화면은 전용 렌더러가 화면 전체를 쓰고, 주기마다 흐려졌다가 새 자리에 나타난다.
    val hangulRest = design.restsAsWords(palette)
    val slot by remember(now) { derivedStateOf { hangulRestSlot(now.value) } }
    var shownSlot by remember { mutableLongStateOf(slot) }
    val fade = remember { Animatable(1f) }
    LaunchedEffect(hangulRest, slot) {
        if (hangulRest && slot != shownSlot) {
            fade.animateTo(0f, tween(REST_FADE_MS))
            shownSlot = slot
            fade.animateTo(1f, tween(REST_FADE_MS))
        } else {
            shownSlot = slot
            fade.snapTo(1f)
        }
    }
    BoxWithConstraints(modifier.fillMaxSize().avoidInnerCamera()) {
        val viewport = PresetViewport.forScreen(display, maxWidth >= maxHeight)
        val layout = presetLayout(viewport)
        val scaleDp = minOf(maxWidth.value / viewport.width, maxHeight.value / viewport.height)
        val leftDp = (maxWidth.value - viewport.width * scaleDp) / 2
        val topDp = (maxHeight.value - viewport.height * scaleDp) / 2
        val dotPainter = remember(context, palette, design, layout, content) {
            val hangul = if (design == PresetDesign.HangulWordClock)
                HangulClockPainter(context, layout.viewport, content.hangul, palette, content.tabletop, content.sunCoords) else null
            PlayDotPainter(context, layout.viewport, content, palette, design == PresetDesign.PlayDotMonoWeather,
                hangul?.let { it::draw })
        }
        val restPainter = remember(context, hangulRest, content) { if (hangulRest) HangulRestPainter(context, content) else null }
        val playing = content.media as? MediaState.Playing
        val mediaDescription = when {
            playing != null -> "${playing.now.title}, ${playing.now.artist}, " +
                (if (playing.now.playing) (if (content.korean) "재생 중" else "Playing") else (if (content.korean) "일시 정지" else "Paused"))
            content.media == MediaState.NoAccess -> if (content.korean) "음악: 알림 접근 필요" else "Music: notification access required"
            else -> if (content.korean) "재생 중인 음악 없음" else "Nothing playing"
        }
        Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = fade.value }.testTag("preset-${design.id}-${viewport.name}").semantics {
            contentDescription = "${design.label(content.korean)}, $readableTime, ${content.today}, " +
                (if (content.showBattery) "${content.battery.percent}%, " else "") + mediaDescription
        }) {
            val timestamp = now.value
            if (restPainter != null) {
                drawIntoCanvas { restPainter.draw(it.nativeCanvas, size.width, size.height, timestamp, shownSlot) }
            } else {
                drawPresetCanvas(viewport) { native -> dotPainter.draw(native, timestamp) }
            }
        }
        if (design == PresetDesign.PlayDotMonoWeather && showWeatherEffect && !palette.quiet) {
            PlayDotWeatherLayer(viewport, content.weather, palette)
        }
        if (interactive && !content.locked && playing != null && !hangulRest) {
            val labels = if (content.korean) listOf("이전 곡", if (playing.now.playing) "일시 정지" else "재생", "다음 곡")
                else listOf("Previous track", if (playing.now.playing) "Pause" else "Play", "Next track")
            musicControlCenters(layout.music).forEachIndexed { index, center ->
                Box(Modifier.offset((leftDp + center.first * scaleDp - 24).dp, (topDp + center.second * scaleDp - 24).dp)
                    .size(48.dp).testTag("preset-media-$index")
                    .semantics { contentDescription = labels[index] }
                    .clickable(role = Role.Button) {
                        val controls = playing.now.controller.transportControls
                        when (index) { 0 -> controls.skipToPrevious(); 1 -> if (playing.now.playing) controls.pause() else controls.play(); else -> controls.skipToNext() }
                    })
            }
        }
    }
}

/** 이 디자인이 지금 색에서 켜진 단어만 남기는 쉬는 화면을 쓰는지(K의 쉬는 화면. 야간 색은 아니다). */
internal fun PresetDesign.restsAsWords(palette: Palette) = this == PresetDesign.HangulWordClock && palette.quiet && !palette.night

internal fun DrawScope.drawPresetCanvas(viewport: PresetViewport, draw: (NativeCanvas) -> Unit) {
    val scale = minOf(size.width / viewport.width, size.height / viewport.height)
    drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas
        native.save()
        native.translate((size.width - viewport.width * scale) / 2, (size.height - viewport.height * scale) / 2)
        native.scale(scale, scale)
        draw(native)
        native.restore()
    }
}

/** Draws the playback panel under (or beside) the Play Dot Mono clock. */
internal class MusicPanelPainter(val p: Palette, val layout: PresetLayout, val d: PresetContent) {
    private lateinit var canvas: NativeCanvas
    private val paint = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val body = Typeface.create("sans-serif", Typeface.NORMAL)
    private fun word(ko: String, en: String) = if (d.korean) ko else en
    private fun reset(color: Color, stroke: Float = 0f) {
        paint.color = color.toArgb(); paint.alpha = 255; paint.strokeWidth = stroke
        paint.style = if (stroke > 0) Paint.Style.STROKE else Paint.Style.FILL
        paint.strokeCap = Paint.Cap.ROUND; paint.colorFilter = null
    }
    private fun text(x: Float, y: Float, value: String, size: Float, color: Color = p.primary,
                     anchor: Paint.Align = Paint.Align.LEFT,
                     maxWidth: Float = Float.MAX_VALUE) {
        reset(color, 0f)
        paint.textSize = size; paint.textAlign = anchor
        paint.typeface = body
        val safe = value.replace('\n', ' ').replace('\r', ' ')
        val fitted = TextUtils.ellipsize(safe, paint, maxWidth.coerceAtLeast(0f), TextUtils.TruncateAt.END).toString()
        canvas.drawText(fitted, x, y, paint)
    }
    private fun rect(x: Float, y: Float, w: Float, h: Float, color: Color, r: Float = 0f) {
        reset(color); canvas.drawRoundRect(x, y, x+w, y+h, r, r, paint)
    }
    private fun line(x: Float, y: Float, xx: Float, yy: Float, color: Color = p.tick, sw: Float = 2f) {
        reset(color, sw); canvas.drawLine(x, y, xx, yy, paint)
    }
    private fun circle(x: Float, y: Float, r: Float, color: Color, stroke: Float = 0f) {
        reset(color, stroke); canvas.drawCircle(x, y, r, paint)
    }
    private fun record(cx: Float, cy: Float, r: Float) {
        val art = (d.media as? MediaState.Playing)?.now?.art
        if (art != null && !art.isRecycled) {
            canvas.save(); val clip=Path().apply { addCircle(cx,cy,r,Path.Direction.CW) };canvas.clipPath(clip)
            reset(p.primary); paint.alpha=if (p.night) 60 else if(p.quiet) 160 else 255
            val side=minOf(art.width,art.height); val sx=(art.width-side)/2;val sy=(art.height-side)/2
            canvas.drawBitmap(art,Rect(sx,sy,sx+side,sy+side),RectF(cx-r,cy-r,cx+r,cy+r),paint)
            if (p.night) { reset(p.accent);paint.alpha=180;canvas.drawCircle(cx,cy,r,paint) }
            canvas.restore()
        } else {
            circle(cx,cy,r,p.card);circle(cx,cy,r,p.secondary,1f);circle(cx,cy,r*.7f,p.tick,1f);circle(cx,cy,r*.18f,p.accent)
        }
    }
    internal fun drawMusic(target: NativeCanvas) { canvas = target; music(layout.music) }
    private fun music(b: DesignBox) {
        val (x,y,w,h)=b
        line(x,y,x+w,y)
        val np=(d.media as? MediaState.Playing)?.now
        val title=when { np!=null->np.title;d.media==MediaState.NoAccess->word("음악 정보 접근 필요","Allow notification access");else->word("재생 중인 음악이 없어요","Nothing playing") }
        val sub=when { np!=null->np.artist.ifBlank {np.appLabel};d.media==MediaState.NoAccess->word("설정에서 알림 접근을 허용하세요","Enable notification access in settings");else->word("음악 앱에서 재생해 주세요","Start music in your player") }
        var progressStart: Float;var progressEnd: Float;var progressY: Float
        when {
            w < 300 -> {
                record(x+30,y+45,22f)
                text(x+62,y+40,title,17f,maxWidth=w-72);text(x+62,y+66,sub,14f,p.secondary,maxWidth=w-72)
                progressStart=x+20;progressEnd=x+w-20;progressY=y+h-90
            }
            w<600 -> {
                record(x+42,y+49,25f);text(x+88,y+44,title,23f,maxWidth=w-110);text(x+88,y+74,sub,17f,p.secondary,maxWidth=w-110)
                progressStart=x+20;progressEnd=x+w-190;progressY=y+h-36
            }
            else -> {
                record(x+44,y+h/2,25f);text(x+90,y+h/2-3,title,26f,maxWidth=w*.48f-115);text(x+90,y+h/2+29,sub,18f,p.secondary,maxWidth=w*.48f-115)
                progressStart=x+w*.48f;progressEnd=x+w*.69f;progressY=y+h/2
            }
        }
        line(progressStart,progressY,progressEnd,progressY,sw=3f)
        if(np!=null && np.duration>0)line(progressStart,progressY,progressStart+(progressEnd-progressStart)*(np.positionNow().toFloat()/np.duration).coerceIn(0f,1f),progressY,p.accent,3f)
        musicControlCenters(b).forEachIndexed { i, (cx,cy) ->
            val color=if(np==null || d.locked)p.dim else p.primary
            if(i!=1)text(cx,cy+8,if(i==0)"‹"else"›",40f,color,Paint.Align.CENTER)
            else if(np?.playing==true){rect(cx-8,cy-12,5f,24f,color);rect(cx+3,cy-12,5f,24f,color)}
            else {reset(color);canvas.drawPath(Path().apply{moveTo(cx-7,cy-12);lineTo(cx+11,cy);lineTo(cx-7,cy+12);close()},paint)}
        }
    }
}
