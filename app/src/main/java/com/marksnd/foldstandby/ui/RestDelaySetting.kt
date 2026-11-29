package com.marksnd.foldstandby.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import com.marksnd.foldstandby.data.REST_DELAY_MAX_MINUTES
import com.marksnd.foldstandby.data.REST_DELAY_MIN_MINUTES
import com.marksnd.foldstandby.data.ScreenProtection
import com.marksnd.foldstandby.data.Settings
import com.marksnd.foldstandby.data.SettingsStore
import kotlin.math.roundToInt

/** 쉬는 화면 전환 시간: '밝기 직접 조절'과 같은 가로 막대, 1분 단위. */
@Composable
internal fun RestDelaySetting(store: SettingsStore, settings: Settings) {
    val minutes = settings.protectionRestDelayMinutes
    Text("쉬는 화면 전환 시간 ${minutes}분")
    Slider(
        value = minutes.toFloat(),
        onValueChange = {
            val next = it.roundToInt()
            if (next != minutes) store.update { putInt(SettingsStore.PROTECTION_REST_DELAY, next) }
        },
        modifier = Modifier.testTag("rest-delay-slider"),
        valueRange = REST_DELAY_MIN_MINUTES.toFloat()..REST_DELAY_MAX_MINUTES.toFloat(),
        // 1분 단위로 멈추되, 눈금 점은 감춰 밝기 막대와 같은 모양을 유지한다.
        steps = REST_DELAY_MAX_MINUTES - REST_DELAY_MIN_MINUTES - 1,
        colors = SliderDefaults.colors(activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent),
    )
    if (settings.screenProtection == ScreenProtection.AutoOff && minutes * 60_000L >= PROTECTION_OFF_AFTER_MS) {
        Text(
            "‘자동 꺼짐’은 15분에 먼저 동작해서 쉬는 화면으로 바뀌지 않아요. 더 긴 시간은 ‘쉬는 화면 유지’에서 쓸 수 있어요.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
