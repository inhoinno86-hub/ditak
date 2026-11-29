package com.marksnd.foldstandby.ui

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.marksnd.foldstandby.data.SettingsStore
import com.marksnd.foldstandby.data.rememberSettings
import com.marksnd.foldstandby.data.rememberSettingsStore
import com.marksnd.foldstandby.service.ChargingAutoReturnService

@Composable
internal fun ChargingAutoReturnSettings() {
    val context = LocalContext.current
    val store = rememberSettingsStore(); val state by rememberSettings(store)
    val monitorRunning by ChargingAutoReturnService.runningFlow.collectAsState()
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) { refresh++; onPauseOrDispose {} }
    val ready = remember(refresh, state.chargingAutoReturn) { ChargingAutoReturnService.ready(context) }
    val overlay = remember(refresh) { Settings.canDrawOverlays(context) }
    val optimized = remember(refresh) { !context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName) }
    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh++ }
    fun open(intent: Intent) {
        try { context.startActivity(intent) } catch (_: ActivityNotFoundException) {
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
        }
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("충전 중 자동 복귀 · 실험 기능", style = MaterialTheme.typography.titleMedium)
            Text("충전 중 전원 버튼이나 홈·잠금화면의 두 번 터치로 화면을 끄면 약 1.5초 뒤 디탁 표시를 요청합니다. 잠금은 유지합니다. 휴대폰 정책에 따라 복귀가 차단될 수 있습니다.", style = MaterialTheme.typography.bodySmall)
            Text("1. 다른 앱 위에 표시: ${if (overlay) "허용됨" else "허용 필요"}")
            OutlinedButton(onClick = { open(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))) }) { Text("다른 앱 위에 표시 설정 열기") }
            Text("2. 알림: 감시 알림과 ‘자동 복귀 끄기’를 표시할 수 있도록 허용해 주세요.", style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = {
                if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                else open(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
            }) { Text("자동 복귀 알림 허용 / 설정") }
            OutlinedButton(onClick = { open(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)) }) { Text("알림 설정 직접 열기") }
            Text("3. 배터리: 앱 정보 → 배터리 → 제한 없음으로 설정하고, 삼성의 절전·초절전 앱 목록에서 제외해 주세요. ${if (optimized) "현재 시스템 배터리 최적화 적용 대상입니다." else "현재 시스템 배터리 최적화 제외 상태입니다."}", style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = { open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))) }) { Text("앱 정보 · 배터리 설정 열기") }
            Row(Modifier.fillMaxWidth()) {
                Text("충전 중 자동 복귀", Modifier.weight(1f))
                Switch(modifier = Modifier.testTag("charging-auto-return-switch"), checked = state.chargingAutoReturn, onCheckedChange = { enabled ->
                    if (!enabled) ChargingAutoReturnService.stop(context)
                    else if (!ready) Toast.makeText(context, "다른 앱 위에 표시와 알림 권한을 먼저 허용해 주세요.", Toast.LENGTH_LONG).show()
                    else {
                        store.update { putBoolean(SettingsStore.CHARGING_AUTO_RETURN, true) }
                        if ((context as? Activity)?.let { ChargingAutoReturnService.startFromVisibleActivity(it) } != true) {
                            ChargingAutoReturnService.stop(context)
                            Toast.makeText(context, "시작하지 못했습니다. 권한 확인 후 다시 켜 주세요.", Toast.LENGTH_LONG).show()
                        }
                    }
                    refresh++
                })
            }
            val status = if (!state.chargingAutoReturn) "꺼짐" else if (!ready) "필수 권한 확인 필요" else if (monitorRunning) "감시 중" else "감시 시작 확인 필요"
            Text("상태: $status", style = MaterialTheme.typography.bodyMedium)
            Text(ChargingAutoReturnService.lastEvent(context), style = MaterialTheme.typography.bodySmall)
            if (state.chargingAutoReturn && ready) Button(onClick = {
                (context as? Activity)?.let { ChargingAutoReturnService.startFromVisibleActivity(it) }; refresh++
            }) { Text("감시 다시 시작 / 상태 새로고침") }
            Text("완전히 꺼 두려면 위 스위치 또는 알림의 ‘자동 복귀 끄기’를 누르세요. 전원을 분리하면 복귀를 멈춥니다. 재부팅·강제 종료 후에는 앱을 한 번 열어 주세요. 이 기능은 삼성 AOD를 대체하지 않습니다.", style = MaterialTheme.typography.bodySmall)
        }
    }
}
