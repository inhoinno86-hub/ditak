package com.marksnd.foldstandby.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Canvas as NativeCanvas
import android.graphics.Paint
import android.graphics.Path
import android.os.PowerManager
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onVisibilityChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.core.content.ContextCompat
import androidx.core.graphics.withTranslation
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.marksnd.foldstandby.data.Sky
import com.marksnd.foldstandby.data.WeatherState
import com.marksnd.foldstandby.data.knownSkyOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

internal enum class PlayDotWeatherEffect(val dayColor: Int) {
    Glimmer(0xFFFFD77B.toInt()),
    PartialCloud(0xFFF4DAA4.toInt()),
    CloudDrift(0xFFD1CCE5.toInt()),
    Drizzle(0xFF9FC8FF.toInt()),
    Flurry(0xFFE2DCFF.toInt());

    val isCloud get() = this == PartialCloud || this == CloudDrift

    companion object {
        fun from(weather: WeatherState): PlayDotWeatherEffect? {
            val current = (weather as? WeatherState.Ready)?.weather ?: return null
            return when (knownSkyOf(current.code)) {
                Sky.Clear -> Glimmer
                Sky.PartlyCloudy -> PartialCloud
                Sky.Cloudy -> CloudDrift
                Sky.Rain -> Drizzle
                Sky.Snow -> Flurry
                else -> null
            }
        }
    }
}

internal fun playDotWeatherHues(weather: WeatherState, night: Boolean): IntArray? {
    val current = (weather as? WeatherState.Ready)?.weather ?: return null
    val sky = knownSkyOf(current.code)
    val colors = when (sky) {
        Sky.Clear, Sky.PartlyCloudy -> if (night) listOf(0xdf95a7, 0xdda580, 0xad95cb, 0x89b9b1) else return null
        Sky.Cloudy -> if (night) listOf(0xbba1c1, 0xb8aec8, 0xa0a6c5, 0x97b1b0) else listOf(0xc7a5ce, 0xd1bbcd, 0xaeb2db, 0x9ec7cb)
        Sky.Rain -> if (night) listOf(0x9aabd2, 0x8bb8c7, 0x998bbe, 0x7faeba) else listOf(0x9aaee0, 0x86c5de, 0x9a9ad7, 0x7ac8d0)
        Sky.Snow -> if (night) listOf(0xcdb4ce, 0xd2cade, 0xacbad4, 0xa5c9d3) else listOf(0xe0bede, 0xe6d8f1, 0xbbc9ed, 0xb4dee8)
        else -> return null
    }
    return colors.map { it or 0xff000000.toInt() }.toIntArray()
}

@Composable
internal fun PlayDotWeatherLayer(viewport: PresetViewport, weather: WeatherState, palette: Palette) {
    val effect = PlayDotWeatherEffect.from(weather) ?: return
    val context = LocalContext.current
    val painter = remember(context, viewport, effect, palette) {
        PlayDotWeatherPainter(PlayDotAssets.load(context), viewport, effect, palette)
    }
    var visible by remember { mutableStateOf(false) }
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val inForeground = visible && lifecycle == Lifecycle.State.RESUMED && LocalWindowInfo.current.isWindowFocused
    val powerManager = remember(context) { context.getSystemService(PowerManager::class.java) }
    var systemPowerSave by remember { mutableStateOf(true) }
    if (inForeground) {
        DisposableEffect(context, powerManager) {
            fun refresh() { systemPowerSave = powerManager?.isPowerSaveMode == true }
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) { refresh() }
            }
            ContextCompat.registerReceiver(context, receiver,
                IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)
            refresh()
            onDispose {
                context.unregisterReceiver(receiver)
                systemPowerSave = true
            }
        }
    }
    val animate = inForeground && !systemPowerSave
    val elapsed = produceState<Long?>(null, animate, effect) {
        value = null
        if (!animate) return@produceState
        val durationScale = coroutineContext[MotionDurationScale]
        snapshotFlow { durationScale?.scaleFactor ?: 1f }.collectLatest { scale ->
            if (scale <= 0f) {
                value = null
                return@collectLatest
            }
            val start = SystemClock.uptimeMillis()
            // This layer is decorative. It can update independently of the time and at a lower rate.
            while (isActive) {
                value = ((SystemClock.uptimeMillis() - start) / scale.toDouble()).toLong()
                delay(50)
            }
        }
    }
    Canvas(Modifier.fillMaxSize()
        .onVisibilityChanged(minDurationMs = 0, minFractionVisible = .01f) { visible = it }
        .graphicsLayer()) {
        drawPresetCanvas(viewport) { painter.draw(it, elapsed.value) }
    }
}

/** Fixed bands around the maximum time extent, so weather never follows kerning or crosses the digits. */
internal fun playDotWeatherAnchors(assets: PlayDotAssets, viewport: PresetViewport): List<Offset> {
    if (viewport == PresetViewport.CoverPortrait) {
        return listOf(
            Offset(24f, 252f), Offset(517f, 350f), Offset(22f, 442f), Offset(516f, 523f), Offset(21f, 658f),
            Offset(517f, 732f), Offset(23f, 803f), Offset(518f, 909f), Offset(133f, 1023f), Offset(392f, 1032f),
        )
    }
    val preset = assets.preset(viewport)
    val compiled = preset.getJSONObject("compiled")
    val source = assets.json.getJSONObject("spacing").getJSONObject("sourcePlane")
    val center = (source.getDouble("top") + source.getDouble("bottom")) / 2
    val scale = compiled.getDouble("scale")
    val centerY = preset.getDouble("centerY")
    val upper = centerY + (compiled.getDouble("planeTop") - center) * scale - 25
    val lower = centerY + (compiled.getDouble("planeBottom") - center) * scale + 23
    val timeBox = preset.getJSONObject("timeBox")
    val left = timeBox.getDouble("x")
    val width = timeBox.getDouble("width")
    return listOf(.14, .3, .48, .68, .86, .2, .37, .56, .75, .91).mapIndexed { i, fraction ->
        Offset((left + width * fraction).toFloat(), ((if (i < 5) upper else lower) + 4 * sin(i * 3.0)).toFloat())
    }
}

internal class PlayDotWeatherPainter(
    assets: PlayDotAssets,
    viewport: PresetViewport,
    private val effect: PlayDotWeatherEffect,
    palette: Palette,
) {
    private val anchors = playDotWeatherAnchors(assets, viewport)
    private val nightOpacity = if (palette.night) .6f else 1f
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (palette.night) palette.primary.toArgb() else effect.dayColor
        strokeCap = Paint.Cap.ROUND
        style = if (effect.isCloud) Paint.Style.STROKE else Paint.Style.FILL
    }

    fun draw(canvas: NativeCanvas, elapsed: Long?) {
        anchors.forEachIndexed { i, point ->
            // Keep overcast denser than partly cloudy without obscuring the clock.
            if ((effect == PlayDotWeatherEffect.CloudDrift && i % 3 == 2) ||
                (effect == PlayDotWeatherEffect.PartialCloud && i % 4 >= 2)
            ) return@forEachIndexed
            val phase = elapsed?.let {
                val duration = durations[i % durations.size] * if (effect.isCloud) 2 else 1
                ((it + i * 720L) % duration).toFloat() / duration
            }
            var opacity = .52f
            var x = point.x
            var y = point.y
            var size = sizes[i % sizes.size]
            if (phase != null) {
                when (effect) {
                    PlayDotWeatherEffect.Glimmer -> {
                        val glimmer = ((1 - cos(phase * 2 * PI)) / 2).toFloat()
                        opacity = .21f + .59f * glimmer
                        y += 2f - 6f * glimmer
                        size *= .85f + .23f * glimmer
                    }
                    PlayDotWeatherEffect.PartialCloud, PlayDotWeatherEffect.CloudDrift -> {
                        val angle = phase * 2 * PI
                        opacity = .48f + .12f * cos(angle).toFloat()
                        x += 2.8f * sin(angle).toFloat()
                        y += 1.3f * cos(angle).toFloat()
                    }
                    PlayDotWeatherEffect.Drizzle -> {
                        opacity = .65f * minOf(phase / .3f, (.85f - phase) / .55f).coerceAtLeast(0f)
                        x += 3f - 7f * phase
                        y += -10f + 20f * phase
                    }
                    PlayDotWeatherEffect.Flurry -> {
                        opacity = .8f * minOf(phase / .34f, (1f - phase) / .66f)
                        x += 4f * sin(phase * 2 * PI).toFloat()
                        y += -10f + 20f * phase
                    }
                }
            }
            paint.alpha = (255 * opacity * nightOpacity).roundToInt()
            paint.strokeWidth = if (effect.isCloud) 1.35f else 2f * size
            when {
                effect.isCloud -> canvas.withTranslation(x, y) {
                    scale(size, size)
                    if (effect == PlayDotWeatherEffect.PartialCloud) {
                        drawArc(-6.6f, -6.9f, -.7f, -1f, 166f, 215f, false, paint)
                    }
                    drawPath(cloudOutline, paint)
                }
                effect == PlayDotWeatherEffect.Drizzle ->
                    canvas.drawLine(x + 3 * size, y - 6 * size, x - 3 * size, y + 6 * size, paint)
                i % 3 != 0 -> canvas.drawCircle(x, y, 2.8f * size, paint)
                effect == PlayDotWeatherEffect.Glimmer -> {
                    val arm = 6 * size
                    canvas.drawLine(x - arm, y, x + arm, y, paint)
                    canvas.drawLine(x, y - arm, x, y + arm, paint)
                }
                else -> {
                    val arm = 5 * size
                    val diagonal = 4.3f * size
                    canvas.drawLine(x - arm, y, x + arm, y, paint)
                    canvas.drawLine(x - arm / 2, y - diagonal, x + arm / 2, y + diagonal, paint)
                    canvas.drawLine(x + arm / 2, y - diagonal, x - arm / 2, y + diagonal, paint)
                }
            }
        }
    }

    private companion object {
        val durations = intArrayOf(4700, 5800, 5100, 6600)
        val sizes = floatArrayOf(1f, .77f, 1.15f, .86f, 1.02f)
        val cloudOutline = Path().apply {
            moveTo(-4.5f, 2.8f)
            cubicTo(-8f, 2.8f, -8f, -1.2f, -4.5f, -1.2f)
            cubicTo(-3.9f, -4.6f, .7f, -5.5f, 2.4f, -2.2f)
            cubicTo(6.9f, -2.8f, 8.5f, 2.8f, 4.5f, 2.8f)
            close()
        }
    }
}
