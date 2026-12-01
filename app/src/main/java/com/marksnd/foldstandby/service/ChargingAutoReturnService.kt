package com.marksnd.foldstandby.service

import android.Manifest
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.marksnd.foldstandby.MainActivity
import com.marksnd.foldstandby.R
import com.marksnd.foldstandby.StandbyActivity
import com.marksnd.foldstandby.data.ChargingPause
import com.marksnd.foldstandby.data.SettingsStore
import com.marksnd.foldstandby.data.externalPowerConnected
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Tracks a paused charge and, when opted in, returns to the clock after screen-off. */
open class ChargingAutoReturnService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var pending = false
    private var returnRequested = false
    private var lastBatteryPowered = false
    private var registered = false
    private var foreground = false
    private var wakeLock: PowerManager.WakeLock? = null
    private val preferences by lazy { getSharedPreferences("standby", MODE_PRIVATE) }
    private val preferenceListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (foreground && (key == SettingsStore.CHARGING_AUTO_RETURN || key == SettingsStore.CHARGING_PAUSED)) {
            val paused = SettingsStore(this).chargingPaused
            val returning = enabled() && permissionsReady()
            if (paused || !returning) cancelReturn()
            if (!paused && !returning) {
                stopMonitoring()
            } else {
                runningState.value = returning
                getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification(paused))
            }
        }
    }
    private val returnClock = Runnable {
        pending = false
        try {
            if (enabled() && permissionsReady() && plugged() && !interactive() && !ChargingPause.isPaused(this)) {
                returnRequested = true
                launchClock()
                record(this, "화면 표시 요청을 보냈습니다. 실제 표시 여부는 휴대폰에서 확인해 주세요.")
            } else record(this, "복귀 취소: 전원·화면·권한 또는 설정이 바뀌었습니다.")
        } catch (_: RuntimeException) {
            record(this, "화면 표시 요청이 차단되었습니다. 권한과 배터리 설정을 확인해 주세요.")
        } finally { releaseWakeLock() }
    }
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> scheduleReturn()
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> {
                    returnRequested = false
                    cancelReturn()
                }
                Intent.ACTION_POWER_DISCONNECTED -> {
                    onUnplugged()
                    record(this@ChargingAutoReturnService, "전원 분리: 복귀 대기 중지")
                }
                Intent.ACTION_POWER_CONNECTED -> scheduleReturn()
                Intent.ACTION_BATTERY_CHANGED -> {
                    val powered = plugged()
                    if (!powered) {
                        onUnplugged()
                    } else if (!lastBatteryPowered) {
                        lastBatteryPowered = true
                        // The power-connected broadcast can arrive before the sticky plug state updates.
                        scheduleReturn()
                    }
                }
            }
        }
    }
    override fun onCreate() {
        super.onCreate()
        preferences.registerOnSharedPreferenceChangeListener(preferenceListener)
    }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            SettingsStore(this).update { putBoolean(SettingsStore.CHARGING_AUTO_RETURN, false) }
        }
        val paused = ChargingPause.isPaused(this)
        val returning = enabled() && permissionsReady()
        if (!paused && !returning) {
            if (intent?.action != ACTION_STOP) {
                record(this, "자동 복귀를 시작하지 못했습니다. 다른 앱 위에 표시 및 알림 권한을 확인해 주세요.")
            }
            stopMonitoring()
            return START_NOT_STICKY
        }
        createChannel()
        try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification(paused),
                if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0)
        } catch (_: RuntimeException) {
            record(this, "백그라운드 감시 시작이 차단되었습니다. 앱 설정 화면에서 다시 켜 주세요.")
            stopMonitoring()
            return START_NOT_STICKY
        }
        foreground = true
        runningState.value = returning
        if (!registered) {
            lastBatteryPowered = plugged()
            ContextCompat.registerReceiver(this, receiver, IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF); addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT); addAction(Intent.ACTION_POWER_CONNECTED)
                addAction(Intent.ACTION_POWER_DISCONNECTED); addAction(Intent.ACTION_BATTERY_CHANGED)
            }, ContextCompat.RECEIVER_NOT_EXPORTED)
            registered = true
        }
        record(this, when {
            paused -> "이번 충전 동안 디탁을 껐습니다."
            plugged() -> "감시 중: 전원 연결 중 화면을 끄면 약 1.5초 뒤 복귀를 요청합니다."
            else -> "감시 중: 전원 연결을 기다립니다."
        })
        // Also recovers a pending screen-off after Android restarts this sticky service.
        if (!interactive()) scheduleReturn()
        return START_STICKY
    }
    private fun scheduleReturn() {
        if (pending || returnRequested || !enabled() || !permissionsReady() || !plugged() || interactive() || ChargingPause.isPaused(this)) return
        pending = true
        // Only keep CPU awake for this brief delay; Activity.setTurnScreenOn wakes the display.
        wakeLock = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "$packageName:auto-return").apply { acquire(6_000) }
        handler.postDelayed(returnClock, RETURN_DELAY_MS)
    }
    private fun onUnplugged() {
        lastBatteryPowered = false
        returnRequested = false
        cancelReturn()
        ChargingPause.resume(this)
    }
    private fun cancelReturn() {
        handler.removeCallbacks(returnClock); pending = false; releaseWakeLock()
    }
    private fun releaseWakeLock() { wakeLock?.let { if (it.isHeld) it.release() }; wakeLock = null }
    private fun enabled() = SettingsStore(this).read().chargingAutoReturn
    protected open fun permissionsReady() = ready(this)
    protected open fun interactive() = getSystemService(PowerManager::class.java).isInteractive
    protected open fun plugged(): Boolean = externallyPowered(this)
    protected open fun launchClock() {
        startActivity(Intent(this, StandbyActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(EXTRA_AUTO_RETURN, true))
    }
    private fun stopMonitoring() {
        foreground = false
        cancelReturn()
        runningState.value = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }
    private fun createChannel() {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "디탁 충전 상태", NotificationManager.IMPORTANCE_LOW).apply {
                description = "이번 충전 동안 끄기 및 자동 복귀 상태"; setShowBadge(false)
            })
    }
    private fun notification(paused: Boolean): Notification {
        val settings = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notice = NotificationCompat.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_auto_return)
            .setContentIntent(settings).setOngoing(true).setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
        if (paused) return notice.setContentTitle("디탁 · 이번 충전 동안 꺼짐")
            .setContentText("전원을 분리하거나 앱 아이콘으로 열면 풀립니다. 누르면 설정을 엽니다.")
            .setVisibility(NotificationCompat.VISIBILITY_SECRET).build()
        val stop = PendingIntent.getService(this, 1, Intent(this, ChargingAutoReturnService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return notice
            .setContentTitle("디탁 · 충전 중 자동 복귀")
            .setContentText("전원 연결 중 화면 꺼짐을 감시합니다. 누르면 설정을 엽니다.")
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(0, "자동 복귀 끄기", stop).build()
    }
    override fun onDestroy() {
        cancelReturn(); if (registered) { unregisterReceiver(receiver); registered = false }
        preferences.unregisterOnSharedPreferenceChangeListener(preferenceListener)
        runningState.value = false; super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null
    companion object {
        const val EXTRA_AUTO_RETURN = "chargingAutoReturnLaunch"
        const val ACTION_STOP = "com.marksnd.foldstandby.AUTO_RETURN_STOP"
        const val RETURN_DELAY_MS = 1_500L
        const val NOTIFICATION_ID = 1701
        private const val CHANNEL = "charging_auto_return"
        private val runningState = MutableStateFlow(false)
        val runningFlow = runningState.asStateFlow()
        val running: Boolean get() = runningState.value
        fun externallyPowered(context: Context): Boolean = externalPowerConnected(context) == true
        fun ready(context: Context): Boolean = Settings.canDrawOverlays(context) &&
            (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled() &&
            (context.getSystemService(NotificationManager::class.java).getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE)
        /** Only called by a visible Activity, never from a background power/boot receiver. */
        fun startFromVisibleActivity(activity: Activity): Boolean {
            if (!SettingsStore(activity).read().chargingAutoReturn || !ready(activity)) return false
            if (running) return true
            return try {
                ContextCompat.startForegroundService(activity, Intent(activity, ChargingAutoReturnService::class.java)); true
            } catch (_: RuntimeException) { record(activity, "감시 시작이 차단되었습니다. 설정 화면에서 다시 켜 주세요."); false }
        }
        /** A visible clock starts this before closing. Watching for unplug needs no overlay access. */
        internal fun monitorPausedCharge(context: Context) {
            if (running) return
            try {
                ContextCompat.startForegroundService(context, Intent(context, ChargingAutoReturnService::class.java))
            } catch (_: RuntimeException) {
                record(context, "전원 감시 시작이 차단되었습니다. 설정에서 디탁을 다시 켤 수 있습니다.")
            }
        }
        fun stop(context: Context) {
            SettingsStore(context).update { putBoolean(SettingsStore.CHARGING_AUTO_RETURN, false) }
            if (!ChargingPause.isPaused(context)) context.stopService(Intent(context, ChargingAutoReturnService::class.java))
            record(context, "사용자가 자동 복귀를 껐습니다.")
        }
        fun lastEvent(context: Context): String = context.getSharedPreferences("auto_return_status", MODE_PRIVATE).getString("event", "아직 실행 기록이 없습니다.")!!
        private fun record(context: Context, value: String) {
            val stamp = java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss"))
            context.getSharedPreferences("auto_return_status", MODE_PRIVATE).edit().putString("event", "$stamp · $value").apply()
        }
    }
}
