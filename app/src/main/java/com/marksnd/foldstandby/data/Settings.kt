package com.marksnd.foldstandby.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

enum class NightMode { Auto, On, Off }
// The saved ordinal of Rest corresponds to v19's dim-clock option.
enum class ScreenProtection { AutoOff, Rest, Off }

/** 충전 중 쉬는 화면으로 바꾸기까지의 분. */
const val REST_DELAY_MIN_MINUTES = 1
const val REST_DELAY_MAX_MINUTES = 60
const val REST_DELAY_DEFAULT_MINUTES = 5

data class Settings(
    val coverDesign: PresetDesign = PresetDesign.Default,
    /** null follows the cover choice. Legacy free layouts are retained on disk but never rendered. */
    val innerDesign: PresetDesign? = null,
    val accent: Int = 0,
    val hangul: HangulOptions = HangulOptions(),
    /** 마지막으로 알아낸 대략적 좌표(0.1°). 모르면 null. 설정이 아니라 [sunLocationPrefs]에 저장한다. */
    val sunCoords: Coords? = null,
    /** 한국어 사용자를 위한 앱이라 기본은 한국어. 설정에서 English를 고를 수 있다. */
    val korean: Boolean = true,
    val nightMode: NightMode = NightMode.Auto,
    val mondayFirst: Boolean = true,
    val alarmGlow: Boolean = true,
    /** 가만히 두면 쉬기: 낮에는 10분 뒤 어둡게(쉬는 화면), 밤에는 1분 뒤 거의 끈다. 움직이거나 만지면 깨어난다. */
    val wakeOnMotion: Boolean = true,
    /** 잠자는 시간 끄기: 정한 시간에는 화면을 검게 한다(알람 전 빛은 예외). 기본은 꺼 둠. 시각은 하루 0시부터 센 분. */
    val quietEnabled: Boolean = false,
    val quietStartMin: Int = QUIET_DEFAULT_START,
    val quietEndMin: Int = QUIET_DEFAULT_END,
    /** 온도를 화씨로. 날씨는 섭씨로 받아 두고 그릴 때만 바꾼다. */
    val fahrenheit: Boolean = false,
    /** 달력과 시계가 나오는 화면 오른쪽 위에 배터리 잔량을 작게 보여줄지. */
    val showBattery: Boolean = true,
    val screenProtection: ScreenProtection = ScreenProtection.AutoOff,
    val protectionRestDelayMinutes: Int = REST_DELAY_DEFAULT_MINUTES,
    val chargingPaused: Boolean = false,
)

class SettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("standby", Context.MODE_PRIVATE)
    private val location = sunLocationPrefs(context)

    fun read() = Settings(
        coverDesign = PresetDesign.find(prefs.getString(COVER_DESIGN, null)) ?: PresetDesign.Default,
        innerDesign = prefs.getString(INNER_DESIGN, null)?.let { PresetDesign.find(it) ?: PresetDesign.Default },
        accent = prefs.getInt(ACCENT, 0),
        hangul = HangulOptions(HangulLight.find(prefs.getString(HANGUL_LIGHT, null)), prefs.getBoolean(HANGUL_SENTENCE, true),
            prefs.getBoolean(HANGUL_SUN_PERIODS, false), HangulFace.find(prefs.getString(HANGUL_FACE, null))),
        sunCoords = location.sunCoords(),
        korean = prefs.getBoolean(KOREAN, true),
        nightMode = NightMode.entries.getOrElse(prefs.getInt(NIGHT, 0)) { NightMode.Auto },
        mondayFirst = prefs.getBoolean(MONDAY_FIRST, true),
        alarmGlow = prefs.getBoolean(ALARM_GLOW, true),
        wakeOnMotion = prefs.getBoolean(WAKE_ON_MOTION, true),
        quietEnabled = prefs.getBoolean(QUIET_ENABLED, false),
        quietStartMin = prefs.getInt(QUIET_START, QUIET_DEFAULT_START).coerceIn(0, 1439),
        quietEndMin = prefs.getInt(QUIET_END, QUIET_DEFAULT_END).coerceIn(0, 1439),
        fahrenheit = prefs.getBoolean(FAHRENHEIT, false),
        showBattery = prefs.getBoolean(SHOW_BATTERY, true),
        screenProtection = ScreenProtection.entries.getOrElse(prefs.getInt(SCREEN_PROTECTION, 0)) { ScreenProtection.AutoOff },
        protectionRestDelayMinutes = restDelayMinutes(),
        chargingPaused = chargingPaused,
    )

    /**
     * v29까지 저장한 값(2·5·10)은 같은 키에 분 단위라 그대로 쓴다. 60분을 넘으면 60분,
     * 앱이 저장한 적 없는 값(0 이하, 정수가 아닌 값)은 기본 5분.
     */
    private fun restDelayMinutes(): Int {
        val saved = prefs.all[PROTECTION_REST_DELAY] as? Int
        if (saved == null || saved < REST_DELAY_MIN_MINUTES) return REST_DELAY_DEFAULT_MINUTES
        return saved.coerceAtMost(REST_DELAY_MAX_MINUTES)
    }

    fun update(block: SharedPreferences.Editor.() -> Unit) = prefs.edit().apply(block).apply()

    val chargingPaused: Boolean get() = prefs.getBoolean(CHARGING_PAUSED, false)

    /** The charge a pause was saved in. null for a pause saved before v42 or with a broken value. */
    internal val chargingPauseSession: ChargingPauseSession?
        get() {
            val values = prefs.all
            val boot = values[CHARGING_PAUSED_BOOT] as? Int ?: return null
            val at = values[CHARGING_PAUSED_AT] as? Long ?: return null
            val source = values[CHARGING_PAUSED_SOURCE] as? Int ?: return null
            return ChargingPauseSession(boot, at, source)
        }

    /** 충전하면 자동으로 열기에 필요한 권한을 처음 한 번 물어봤는지. */
    val autoOpenPrompted: Boolean get() = prefs.getBoolean(AUTO_OPEN_PROMPTED, false)

    /** 설정 화면을 한 번이라도 열었는지. 처음 실행 때 설정을 자동으로 보여주는 데 쓴다. */
    val setupSeen: Boolean get() = prefs.getBoolean(SETUP_SEEN, false)

    /** "움직이거나 만지면 다시 켜져요" 안내를 이미 보여줬는지. 처음 쉴 때 한 번만 보여준다. */
    val restHintSeen: Boolean get() = prefs.getBoolean(REST_HINT_SEEN, false)

    fun flow(): Flow<Settings> = callbackFlow {
        trySend(read())
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> trySend(read()) }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        location.registerOnSharedPreferenceChangeListener(listener)
        awaitClose {
            prefs.unregisterOnSharedPreferenceChangeListener(listener)
            location.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }

    companion object {
        const val COVER_DESIGN = "cover_design"
        const val INNER_DESIGN = "inner_design"
        const val ACCENT = "accent"
        const val HANGUL_LIGHT = "hangulLight"
        const val HANGUL_SENTENCE = "hangulSentence"
        const val HANGUL_SUN_PERIODS = "hangulSunPeriods"
        const val HANGUL_FACE = "hangulFace"
        const val KOREAN = "korean"
        const val NIGHT = "night"
        const val MONDAY_FIRST = "mondayFirst"
        const val ALARM_GLOW = "alarmGlow"
        const val WAKE_ON_MOTION = "wakeOnMotion"
        const val QUIET_ENABLED = "quietEnabled"
        const val QUIET_START = "quietStart"
        const val QUIET_END = "quietEnd"
        const val FAHRENHEIT = "fahrenheit"
        const val SHOW_BATTERY = "showBattery"
        /**
         * The on/off switch of charging auto-return up to 1.1.1. After 1.1.1 opening on charge is always on and a
         * saved `false` from the old switch is ignored, so users who never turned it on get it after updating.
         */
        const val CHARGING_AUTO_RETURN = "chargingAutoReturn"
        const val AUTO_OPEN_PROMPTED = "autoOpenPrompted"
        const val SCREEN_PROTECTION = "screenProtection"
        const val PROTECTION_REST_DELAY = "protectionRestDelayMinutes"
        const val CHARGING_PAUSED = "chargingPaused"
        const val CHARGING_PAUSED_BOOT = "chargingPausedBoot"
        const val CHARGING_PAUSED_AT = "chargingPausedAt"
        const val CHARGING_PAUSED_SOURCE = "chargingPausedSource"
        const val REST_HINT_SEEN = "restHintSeen"
        const val SETUP_SEEN = "setupSeen"
    }
}

@Composable
fun rememberSettingsStore(): SettingsStore {
    val context = LocalContext.current
    return remember { SettingsStore(context) }
}

@Composable
fun rememberSettings(store: SettingsStore): State<Settings> {
    val flow = remember(store) { store.flow() }
    return flow.collectAsState(store.read())
}
