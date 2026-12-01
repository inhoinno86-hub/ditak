package com.marksnd.foldstandby

import android.Manifest
import android.app.TimePickerDialog
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.marksnd.foldstandby.ui.ChargingAutoReturnSettings
import com.marksnd.foldstandby.service.ChargingAutoReturnService
import com.marksnd.foldstandby.ui.PresetDesignSettings
import com.marksnd.foldstandby.ui.RestDelaySetting
import com.marksnd.foldstandby.ui.EdgeSettings
import com.marksnd.foldstandby.data.NightMode
import com.marksnd.foldstandby.data.ChargingPause
import com.marksnd.foldstandby.data.ScreenProtection
import com.marksnd.foldstandby.data.formatMinute
import com.marksnd.foldstandby.data.SettingsStore
import com.marksnd.foldstandby.data.hasCalendarPermission
import com.marksnd.foldstandby.data.notificationAccessGranted
import com.marksnd.foldstandby.data.rememberSettings
import com.marksnd.foldstandby.data.rememberSettingsStore
import com.marksnd.foldstandby.service.NotifListener

/** 설정·권한 안내 화면. 화면 보호기 설정의 톱니바퀴에서도 열린다. */
class MainActivity : ComponentActivity() {
    override fun onStart() {
        super.onStart()
        ChargingAutoReturnService.startFromVisibleActivity(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        SettingsStore(this).update { putBoolean(SettingsStore.SETUP_SEEN, true) }
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFFF5C542),
                    onPrimary = Color.Black,
                    secondaryContainer = Color(0xFF3A3020),
                    background = Color(0xFF111111),
                    surface = Color(0xFF111111),
                ),
            ) { SetupScreen() }
        }
    }
}

@Composable
private fun SetupScreen() {
    val context = LocalContext.current
    val store = rememberSettingsStore()
    val settings by rememberSettings(store)
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        ChargingPause.isPaused(context)
        refresh++
        onPauseOrDispose { }
    }
    val calendarOk = remember(refresh) { hasCalendarPermission(context) }
    val locationOk = remember(refresh) {
        context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    }
    val notifOk = remember(refresh) { notificationAccessGranted(context) }
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { refresh++ }

    Scaffold { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.widthIn(max = 640.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("디탁", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "폰을 세워 두고 충전하면 시계·달력·위젯·음악을 크게 보여줘요. " +
                        "설정에서 디자인을 고르고, 좌우로 밀면 날씨·음악 보기가 바뀌어요. 이 설정 화면은 디탁 화면을 길게 누르면 다시 열 수 있어요. 폰의 화면 회전 잠금과 상관없이 폰 방향대로 돌아가요.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Button(
                    onClick = {
                        if (settings.chargingPaused) ChargingPause.resume(context)
                        context.startActivity(Intent(context, StandbyActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        (context as? ComponentActivity)?.finish()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (settings.chargingPaused) "이번 충전에서 다시 켜기" else "디탁으로 돌아가기") }

                ChargingAutoReturnSettings()

                SectionTitle("화면 보호")
                ChoiceRow("충전 중 자동 화면 보호", listOf("자동 꺼짐", "쉬는 화면 유지", "끄기"), settings.screenProtection.ordinal) {
                    store.update { putInt(SettingsStore.SCREEN_PROTECTION, it) }
                }
                if (settings.screenProtection != ScreenProtection.Off) {
                    RestDelaySetting(store, settings)
                }
                Text(
                    "설정한 시간 동안 화면을 만지지 않으면 쉬는 화면으로 바뀌어요. 자동 꺼짐은 마지막 터치로부터 15분 뒤에 동작해요. " +
                        "시계 화면의 ‘이번 충전 동안 끄기’를 누르면 충전기를 다시 연결할 때까지 자동으로 열리지 않아요. 앱 아이콘으로 직접 열면 다시 켜져요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                SectionTitle("권한")
                PermissionCard("캘린더", "오늘 일정 위젯과 아래 일정 띠", calendarOk) {
                    permissions.launch(arrayOf(Manifest.permission.READ_CALENDAR))
                }
                PermissionCard("대략적 위치", "현재 위치 날씨. 허용하지 않으면 서울 날씨를 보여줘요", locationOk) {
                    permissions.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION))
                }
                PermissionCard("알림 접근", "재생 중 음악과 새 알림 표시", notifOk) { openNotificationAccess(context) }
                if (!notifOk) {
                    Text(
                        "목록에서 켜지지 않으면 설정 › 애플리케이션 › ${stringResource(R.string.app_name)} › 오른쪽 위 ⋮ › '제한된 설정 허용'을 먼저 누르세요.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                SectionTitle("표시")
                ChoiceRow("언어", listOf("English", "한국어"), if (settings.korean) 1 else 0) {
                    store.update { putBoolean(SettingsStore.KOREAN, it == 1) }
                }
                ChoiceRow("주 시작", listOf("월요일", "일요일"), if (settings.mondayFirst) 0 else 1) {
                    store.update { putBoolean(SettingsStore.MONDAY_FIRST, it == 0) }
                }
                ChoiceRow("야간 모드", listOf("자동 (어두우면)", "항상", "끄기"), settings.nightMode.ordinal) {
                    store.update { putInt(SettingsStore.NIGHT, NightMode.entries[it].ordinal) }
                }
                ChoiceRow("온도 단위", listOf("섭씨 °C", "화씨 °F"), if (settings.fahrenheit) 1 else 0) {
                    store.update { putBoolean(SettingsStore.FAHRENHEIT, it == 1) }
                }
                ChoiceRow("배터리 잔량", listOf("보이기", "숨기기"), if (settings.showBattery) 0 else 1) {
                    store.update { putBoolean(SettingsStore.SHOW_BATTERY, it == 0) }
                }

                PresetDesignSettings(store, settings)
                EdgeSettings(korean = settings.korean)

                SectionTitle("침대 옆 시계")
                ChoiceRow("알람 15분 전부터 은은한 빛", listOf("켜기", "끄기"), if (settings.alarmGlow) 0 else 1) {
                    store.update { putBoolean(SettingsStore.ALARM_GLOW, it == 0) }
                }
                ChoiceRow("가만히 두면 쉬기", listOf("켜기", "끄기"), if (settings.wakeOnMotion) 0 else 1) {
                    store.update { putBoolean(SettingsStore.WAKE_ON_MOTION, it == 0) }
                }
                Text(
                    "가만히 두면 낮에는 10분 뒤 화면을 어둡게 하고 큰 숫자를 외곽선으로 바꿔요. 밤에는 1분 뒤 거의 꺼요. " +
                        "폰을 건드리거나 화면을 만지면 다시 켜져요. 화면에 자국이 남는 번인을 줄여 줘요.\n" +
                        "빛은 폰 시계 앱의 다음 알람을 따라가요. 알람이 울리는 동안 빛을 유지하려면 알림 접근이 필요해요. " +
                        "화면이 켜져 있어야 하므로 충전 중에 사용하세요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ChoiceRow("잠자는 시간 끄기", listOf("켜기", "끄기"), if (settings.quietEnabled) 0 else 1) {
                    store.update { putBoolean(SettingsStore.QUIET_ENABLED, it == 0) }
                }
                if (settings.quietEnabled) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("시작", style = MaterialTheme.typography.labelLarge)
                        OutlinedButton(onClick = {
                            pickTime(context, settings.quietStartMin) { store.update { putInt(SettingsStore.QUIET_START, it) } }
                        }) { Text(formatMinute(settings.quietStartMin)) }
                        Text("끝", style = MaterialTheme.typography.labelLarge)
                        OutlinedButton(onClick = {
                            pickTime(context, settings.quietEndMin) { store.update { putInt(SettingsStore.QUIET_END, it) } }
                        }) { Text(formatMinute(settings.quietEndMin)) }
                    }
                }
                Text(
                    "정한 시간에는 화면을 검게 해요. 알람 전 은은한 빛은 켜져요. 화면을 만지면 10초 동안 시각이 보여요. " +
                        "이 시간에는 움직임이나 새 알림으로 켜지지 않아요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                VersionLabel()
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/** 시각 고르기 대화상자. 24시간제, [initial]은 하루 0시부터 센 분. */
private fun pickTime(context: Context, initial: Int, onPicked: (Int) -> Unit) {
    TimePickerDialog(context, { _, h, m -> onPicked(h * 60 + m) }, initial / 60, initial % 60, true).show()
}

/** 앱 버전. 길게 누르면 기기·안드로이드 버전과 함께 복사해, 제보에 붙여 넣을 수 있다. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VersionLabel() {
    val context = LocalContext.current
    val summary = "디탁 ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"
    val report = "$summary · Android ${Build.VERSION.RELEASE} · ${Build.MODEL}"
    Text(
        summary,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
        modifier = Modifier
            .padding(top = 8.dp)
            .combinedClickable(onClick = {}, onLongClick = {
                context.getSystemService(ClipboardManager::class.java)
                    ?.setPrimaryClip(ClipData.newPlainText("디탁 버전", report))
                // 안드로이드 13부터는 시스템이 복사했다고 알려 준다.
                if (Build.VERSION.SDK_INT < 33) Toast.makeText(context, "복사했어요", Toast.LENGTH_SHORT).show()
            }),
    )
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
}

@Composable
private fun PermissionCard(title: String, why: String, granted: Boolean, onAllow: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(why, style = MaterialTheme.typography.bodySmall)
            }
            if (granted) {
                Text("허용됨", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
            } else {
                OutlinedButton(onClick = onAllow) { Text("허용") }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChoiceRow(label: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEachIndexed { i, name ->
                FilterChip(selected = i == selected, onClick = { onSelect(i) }, label = { Text(name) })
            }
        }
    }
}

private fun openNotificationAccess(context: Context) {
    val component = ComponentName(context, NotifListener::class.java).flattenToString()
    try {
        context.startActivity(
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component),
        )
    } catch (_: ActivityNotFoundException) {
        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }
}
