package com.marksnd.foldstandby.ui

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.marksnd.foldstandby.data.SettingsStore
import com.marksnd.foldstandby.service.ChargingAutoReturnService

/** 다른 앱 위에 표시를 받았는지. */
internal fun overlayGranted(context: Context) = Settings.canDrawOverlays(context)

/** 감시 알림을 띄울 수 있는지(Android 13+ 알림 권한과 앱 알림 켜짐). */
internal fun monitorNotificationsGranted(context: Context) =
    (Build.VERSION.SDK_INT < 33 || context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
        NotificationManagerCompat.from(context).areNotificationsEnabled()

/**
 * 충전하면 자동으로 열기. 1.1.1 다음 버전부터 늘 켜져 있고 끄는 스위치는 없다(이번 충전만 끄기는 시계 화면에서).
 * 권한이 없으면 열 수 없으니 그 사실을 먼저 보여주고, 버튼 하나로 필요한 권한을 차례로 받는다.
 */
@Composable
internal fun AutoOpenSettings() {
    val context = LocalContext.current
    val store = remember { SettingsStore(context) }
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        refresh++
        (context as? Activity)?.let { ChargingAutoReturnService.startFromVisibleActivity(it) }
        onPauseOrDispose {}
    }
    val overlay = remember(refresh) { overlayGranted(context) }
    val notifications = remember(refresh) { monitorNotificationsGranted(context) }
    val ready = remember(refresh) { ChargingAutoReturnService.ready(context) }
    val optimized = remember(refresh) { !context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName) }
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        refresh++
        // 알림을 받으면 바로 다음 단계(다른 앱 위에 표시)로 넘어간다.
        if (it && !overlayGranted(context)) openOverlaySettings(context)
    }
    fun next() {
        when {
            !notifications && Build.VERSION.SDK_INT >= 33 &&
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED ->
                askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
            !notifications -> openNotificationSettings(context)
            !overlay -> openOverlaySettings(context)
        }
    }
    // 처음 설정 화면을 열면 권한 받기를 한 번 바로 시작한다. 거절해도 다시 묻지 않고 버튼으로 받게 한다.
    LaunchedEffect(Unit) {
        if (!ready && !store.autoOpenPrompted) {
            store.update { putBoolean(SettingsStore.AUTO_OPEN_PROMPTED, true) }
            next()
        }
    }

    Card(Modifier.fillMaxWidth().testTag("auto-open-card")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("충전하면 자동으로 열기", style = MaterialTheme.typography.titleMedium)
            Text(
                "충전 중 화면이 꺼지거나, 잠긴 화면에서 충전기를 꽂으면 약 1.5초 뒤 디탁이 열려요. 잠금은 그대로예요.",
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                when {
                    !ready -> "권한이 없어서 지금은 자동으로 열리지 않아요. 아래 두 가지를 허용해 주세요."
                    else -> "준비됨: 충전하면 자동으로 열려요."
                },
                modifier = Modifier.testTag("auto-open-status"),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = if (ready) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            )
            Text("1. 알림: ${if (notifications) "허용됨" else "허용 필요"} (충전 감시 알림)")
            Text("2. 다른 앱 위에 표시: ${if (overlay) "허용됨" else "허용 필요"} (화면이 꺼졌을 때 시계를 여는 데 필요)")
            if (!ready) {
                Button(onClick = { next() }, modifier = Modifier.fillMaxWidth().testTag("auto-open-grant")) {
                    Text(if (!notifications) "알림 허용하기" else "다른 앱 위에 표시 허용하기")
                }
            }
            Text(
                "배터리: 앱 정보 › 배터리 › 제한 없음을 권장해요. 삼성 폰은 절전·초절전 앱 목록에서도 빼 주세요. " +
                    if (optimized) "지금은 배터리 최적화 대상이에요." else "지금은 배터리 최적화에서 빠져 있어요.",
                style = MaterialTheme.typography.bodySmall,
            )
            OutlinedButton(onClick = { open(context, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())) }) {
                Text("앱 정보 · 배터리 설정 열기")
            }
            Text(ChargingAutoReturnService.lastEvent(context), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "이번 충전만 열지 않으려면 시계 화면이나 알림의 ‘이번 충전 동안 끄기’를 누르세요. 재부팅하거나 앱을 업데이트해도 다시 켜져요. " +
                    "강제 종료한 뒤에는 디탁을 한 번 열어 주세요. 폰의 백그라운드 정책에 따라 막힐 수 있어요.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun open(context: Context, intent: Intent) {
    try { context.startActivity(intent) } catch (_: ActivityNotFoundException) {
        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri()))
    }
}

private fun openOverlaySettings(context: Context) =
    open(context, Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, "package:${context.packageName}".toUri()))

private fun openNotificationSettings(context: Context) =
    open(context, Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
