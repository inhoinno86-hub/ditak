package com.marksnd.foldstandby.service

import android.Manifest
import android.app.Activity
import android.app.KeyguardManager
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

/**
 * Opens the clock while charging: after the screen turns off, or when power is connected while the screen is off
 * or the lock screen is showing. On by default after 1.1.1 (no switch); it only needs overlay and notification access.
 * Also tracks a paused charge ("이번 충전 동안 끄기").
 */
open class ChargingAutoReturnService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var pending = false
    /** The pending return came from plugging in, which may wake the screen onto the lock screen. */
    private var pendingFromPlug = false
    private var returnRequested = false
    private var lastBatteryPowered = false
    private var registered = false
    private var foreground = false
    private var wakeLock: PowerManager.WakeLock? = null
    private val preferences by lazy { getSharedPreferences("standby", MODE_PRIVATE) }
    private val preferenceListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (foreground && key == SettingsStore.CHARGING_PAUSED) {
            val paused = SettingsStore(this).chargingPaused
            val returning = permissionsReady()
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
        val fromPlug = pendingFromPlug
        pending = false
        pendingFromPlug = false
        try {
            val screenAllows = !interactive() || (fromPlug && locked())
            if (permissionsReady() && plugged() && screenAllows && !ChargingPause.isPaused(this)) {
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
                Intent.ACTION_SCREEN_ON -> {
                    returnRequested = false
                    // Plugging in can turn the screen on to the lock screen. Keep that return.
                    if (!pendingFromPlug) cancelReturn()
                }
                Intent.ACTION_USER_PRESENT -> {
                    returnRequested = false
                    cancelReturn()
                }
                Intent.ACTION_POWER_DISCONNECTED -> {
                    onUnplugged()
                    record(this@ChargingAutoReturnService, "전원 분리: 복귀 대기 중지")
                }
                Intent.ACTION_POWER_CONNECTED -> {
                    scheduleReturn(fromPlug = true)
                    refreshNotice()
                }
                Intent.ACTION_BATTERY_CHANGED -> {
                    val powered = plugged()
                    if (!powered) {
                        onUnplugged()
                    } else if (!lastBatteryPowered) {
                        lastBatteryPowered = true
                        // The power-connected broadcast can arrive before the sticky plug state updates.
                        scheduleReturn(fromPlug = true)
                        refreshNotice()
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
        if (intent?.action == ACTION_PAUSE) {
            cancelReturn()
            if (ChargingPause.pause(this)) record(this, "알림에서 이번 충전 동안 디탁을 껐습니다.")
        }
        val paused = ChargingPause.isPaused(this)
        val returning = permissionsReady()
        if (!paused && !returning) {
            record(this, "권한이 없어 자동으로 열 수 없습니다. 다른 앱 위에 표시와 알림을 허용해 주세요.")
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
            plugged() -> "준비됨: 충전 중 화면이 꺼지면 약 1.5초 뒤 디탁을 엽니다."
            else -> "준비됨: 충전기를 연결하면 디탁을 엽니다."
        })
        // Also recovers a pending screen-off after Android restarts this sticky service.
        if (!interactive()) scheduleReturn()
        return START_STICKY
    }
    private fun scheduleReturn(fromPlug: Boolean = false) {
        if (pending) {
            pendingFromPlug = pendingFromPlug || fromPlug
            return
        }
        if (returnRequested || !permissionsReady() || !plugged() || ChargingPause.isPaused(this)) return
        // A plug-in on the lock screen opens the clock. An unlocked phone in use is left alone.
        if (interactive() && !(fromPlug && locked())) return
        pending = true
        pendingFromPlug = fromPlug
        // Only keep CPU awake for this brief delay; Activity.setTurnScreenOn wakes the display.
        wakeLock = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "$packageName:auto-return").apply { acquire(6_000) }
        handler.postDelayed(returnClock, RETURN_DELAY_MS)
    }
    private fun onUnplugged() {
        lastBatteryPowered = false
        returnRequested = false
        cancelReturn()
        ChargingPause.resume(this)
        refreshNotice()
    }
    /** The pause action depends on power, so the notice follows plug changes. */
    private fun refreshNotice() {
        if (!foreground) return
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification(ChargingPause.isPaused(this)))
    }
    private fun cancelReturn() {
        handler.removeCallbacks(returnClock); pending = false; pendingFromPlug = false; releaseWakeLock()
    }
    private fun releaseWakeLock() { wakeLock?.let { if (it.isHeld) it.release() }; wakeLock = null }
    protected open fun permissionsReady() = ready(this)
    protected open fun interactive() = getSystemService(PowerManager::class.java).isInteractive
    protected open fun locked() = getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true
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
                description = "충전할 때 자동으로 열기와 이번 충전 동안 끄기 상태"; setShowBadge(false)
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
        val pause = PendingIntent.getService(this, 1, Intent(this, ChargingAutoReturnService::class.java).setAction(ACTION_PAUSE), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notice2 = notice
            .setContentTitle("디탁 · 충전하면 자동으로 열기")
            .setContentText("충전 중 화면이 꺼지면 시계를 엽니다. 누르면 설정을 엽니다.")
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        // Pausing needs a charge to remember. Without power there is nothing to pause.
        if (plugged()) notice2.addAction(0, "이번 충전 동안 끄기", pause)
        return notice2.build()
    }
    override fun onDestroy() {
        cancelReturn(); if (registered) { unregisterReceiver(receiver); registered = false }
        preferences.unregisterOnSharedPreferenceChangeListener(preferenceListener)
        runningState.value = false; super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null
    companion object {
        const val EXTRA_AUTO_RETURN = "chargingAutoReturnLaunch"
        /** Notification action: same as the clock's "이번 충전 동안 끄기". */
        const val ACTION_PAUSE = "com.marksnd.foldstandby.AUTO_RETURN_PAUSE"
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
        /** Called by a visible Activity. */
        fun startFromVisibleActivity(activity: Activity): Boolean = startIfReady(activity)

        /**
         * Starts watching when overlay and notification access are granted. Besides visible activities, the boot and
         * app-update receiver calls this; overlay access exempts the app from background start limits.
         */
        fun startIfReady(context: Context): Boolean {
            if (!ready(context)) return false
            if (running) return true
            return try {
                ContextCompat.startForegroundService(context, Intent(context, ChargingAutoReturnService::class.java)); true
            } catch (_: RuntimeException) { record(context, "시작이 차단되었습니다. 디탁을 한 번 열어 주세요."); false }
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
        fun lastEvent(context: Context): String = context.getSharedPreferences("auto_return_status", MODE_PRIVATE).getString("event", "아직 실행 기록이 없습니다.")!!
        private fun record(context: Context, value: String) {
            val stamp = java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss"))
            context.getSharedPreferences("auto_return_status", MODE_PRIVATE).edit().putString("event", "$stamp · $value").apply()
        }
    }
}
