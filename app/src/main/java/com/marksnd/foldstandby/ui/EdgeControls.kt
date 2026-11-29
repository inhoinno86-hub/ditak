package com.marksnd.foldstandby.ui

import android.content.Context
import android.media.AudioManager
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.Flow
import kotlin.math.roundToInt

/** Independent settings keep existing Settings payload and keys compatible. */
data class EdgeOptions(val brightness: Boolean = false, val volume: Boolean = false, val widthDp: Int = 40, val sensitivity: Float = 1f)

class EdgeOptionsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("standby", Context.MODE_PRIVATE)
    fun read() = EdgeOptions(
        prefs.getBoolean("edgeBrightness", false), prefs.getBoolean("edgeVolume", false),
        prefs.getInt("edgeWidth", 40).coerceIn(32, 56),
        prefs.getFloat("edgeSensitivity", 1f).coerceIn(0.5f, 2f),
    )
    fun save(value: EdgeOptions) {
        prefs.edit().putBoolean("edgeBrightness", value.brightness).putBoolean("edgeVolume", value.volume)
            .putInt("edgeWidth", value.widthDp.coerceIn(32, 56))
            .putFloat("edgeSensitivity", value.sensitivity.coerceIn(0.5f, 2f)).apply()
    }
    fun flow(): Flow<EdgeOptions> = callbackFlow {
        trySend(read())
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> trySend(read()) }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
}

@Composable fun rememberEdgeOptionsStore(): EdgeOptionsStore {
    val context = LocalContext.current
    return remember(context) { EdgeOptionsStore(context) }
}

@Composable fun rememberEdgeOptions(store: EdgeOptionsStore): State<EdgeOptions> =
    remember(store) { store.flow() }.collectAsState(store.read())

/** Session-only manual value. Safety modes take priority in [resolveBrightness]. */
internal fun resolveBrightness(auto: Float?, manual: Float?, asleep: Boolean, rested: Boolean, quietPeek: Boolean, restLimit: Float): Float? = when {
    asleep -> 0f
    rested || quietPeek -> minOf(restLimit, manual ?: auto ?: restLimit)
    manual != null -> manual.coerceIn(0f, 1f)
    else -> auto
}

internal fun edgeSide(x: Float, y: Float, width: Float, height: Float, edgeWidth: Float, safeTop: Float, safeBottom: Float, left: Boolean, right: Boolean): Int {
    if (x < 0 || x > width || y < safeTop || y > height - safeBottom) return 0
    return when {
        left && x <= edgeWidth -> -1
        right && x >= width - edgeWidth -> 1
        else -> 0
    }
}

class EdgeSession {
    var brightness by mutableStateOf<Float?>(null)
}

object EdgeManualControl {
    var activeSession by mutableStateOf<EdgeSession?>(null)
}

internal class MediaVolume(context: Context) {
    private val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    fun fraction(): Float = try {
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        if (max <= 0) 0f else audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max
    } catch (_: SecurityException) { 0f }
    fun adjust(fraction: Float): Float = try {
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val target = (fraction.coerceIn(0f, 1f) * max).roundToInt().coerceIn(0, max)
        if (audio.getStreamVolume(AudioManager.STREAM_MUSIC) != target)
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        this.fraction()
    } catch (_: SecurityException) { this.fraction() } catch (_: IllegalArgumentException) { this.fraction() }
}

@Composable fun EdgeSettings(store: EdgeOptionsStore = rememberEdgeOptionsStore(), korean: Boolean = true) {
    val options = rememberEdgeOptions(store).value
    val context = LocalContext.current
    val volume = remember(context) { MediaVolume(context) }
    var volumeLevel by remember { mutableStateOf(volume.fraction()) }
    Column(Modifier.fillMaxWidth().padding(16.dp)) {
        Text(if (korean) "가장자리 스와이프 조절" else "Edge swipe controls")
        Row(Modifier.fillMaxWidth()) {
            Text(if (korean) "왼쪽: 밝기" else "Left: brightness", Modifier.weight(1f))
            Switch(options.brightness, onCheckedChange = { store.save(options.copy(brightness = it)) })
        }
        Row(Modifier.fillMaxWidth()) {
            Text(if (korean) "오른쪽: 미디어 볼륨" else "Right: media volume", Modifier.weight(1f))
            Switch(options.volume, onCheckedChange = { store.save(options.copy(volume = it)) })
        }
        Text(if (korean) "밝기 직접 조절" else "Adjust brightness")
        val session = EdgeManualControl.activeSession
        Slider(session?.brightness ?: 0.5f, { if (session != null) session.brightness = it }, enabled = session != null, valueRange = 0f..1f)
        Text(if (korean) "미디어 볼륨 직접 조절" else "Adjust media volume")
        Slider(volumeLevel, { volumeLevel = volume.adjust(it) }, valueRange = 0f..1f)
        Text(if (korean) "터치 영역 ${options.widthDp}dp" else "Touch width ${options.widthDp}dp")
        Slider(options.widthDp.toFloat(), { store.save(options.copy(widthDp = it.roundToInt())) }, valueRange = 32f..56f, steps = 5)
        Text(if (korean) "감도 ${(options.sensitivity * 100).roundToInt()}%" else "Sensitivity ${(options.sensitivity * 100).roundToInt()}%")
        Slider(options.sensitivity, { store.save(options.copy(sensitivity = it)) }, valueRange = 0.5f..2f)
        Text(if (korean) {
            "가장자리에서 위로 밀면 증가하고 아래로 밀면 감소해요. 야간 모드에서도 작동하고, 화면이 어두워졌을 때는 첫 스와이프로 깨우면서 조절해요."
        } else {
            "Swipe up at an edge to increase or down to decrease. Swipes work in night mode and can wake the screen and adjust the control in one gesture."
        })
    }
}
