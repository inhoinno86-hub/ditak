package com.marksnd.foldstandby

import android.app.KeyguardManager
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.os.Bundle
import android.view.Display
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.IntentCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.window.layout.WindowInfoTracker
import com.marksnd.foldstandby.service.ChargingAutoReturnService
import com.marksnd.foldstandby.data.ChargingPause
import com.marksnd.foldstandby.data.SettingsStore
import com.marksnd.foldstandby.data.isInteractiveAndUnlocked
import com.marksnd.foldstandby.data.isLocked
import com.marksnd.foldstandby.data.rememberBattery
import com.marksnd.foldstandby.ui.Posture
import com.marksnd.foldstandby.ui.StandbyScreen
import com.marksnd.foldstandby.ui.applyBrightness
import com.marksnd.foldstandby.ui.postureOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 손으로 열 수 있는 전체 화면 스탠바이. 전원이 연결된 동안 화면을 켜 둔다. */
class StandbyActivity : ComponentActivity() {

    private var posture by mutableStateOf(Posture.Flat)

    /** 화면이 다시 보일 때마다 늘어난다. 스탠바이는 이때 달력+시계로 돌아간다. */
    private var openCount by mutableIntStateOf(0)

    /** 쉬는 화면(낮)이나 거의 꺼진 화면(밤)인지. 이때는 제스처 막대도 숨긴다. */
    private var resting = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 아이콘을 직접 눌렀으면 이번 충전 동안 끄기를 풀고 연다. 끄기는 자동으로 다시 열리는 것만 막는다.
        if (savedInstanceState == null) resumeIfOpenedByHand(intent)
        if (ChargingPause.isPaused(this)) {
            finish()
            return
        }
        enableEdgeToEdge()
        hideSystemBars()
        // 잠금화면 위에 바로 보인다. 잠긴 동안 일정 제목은 화면에서 숨긴다(LocalLocked).
        setShowWhenLocked(true)
        val autoReturn = isAutoReturn(intent)
        if (autoReturn) setTurnScreenOn(true)

        // One UI can restrict a second activity on the FlexWindow. Show the clock there
        // and on the lock screen. The first unlocked main-screen launch can still show setup.
        val windowSize = resources.configuration
        val compactDisplay = windowSize.screenWidthDp in 1..COMPACT_DISPLAY_MAX_DP &&
            windowSize.screenHeightDp in 1..COMPACT_DISPLAY_MAX_DP
        if (savedInstanceState == null && !SettingsStore(this).setupSeen && !autoReturn &&
            !intent.getBooleanExtra(EXTRA_FROM_DREAM, false) && isInteractiveAndUnlocked(this) &&
            !compactDisplay && isOnMainDisplay()
        ) {
            startActivity(settingsIntent())
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                WindowInfoTracker.getOrCreate(this@StandbyActivity)
                    .windowLayoutInfo(this@StandbyActivity)
                    .collect { posture = debugPosture() ?: postureOf(it) }
            }
        }

        setContent {
            val battery by rememberBattery()
            var wasConnectedToPower by remember { mutableStateOf<Boolean?>(null) }
            LaunchedEffect(battery.connectedToPower) {
                // 전원이 연결된 상태에서 분리되면 닫는다. 처음부터 전원 없이 직접 연 경우는 그대로 둔다.
                // 차량 무선 충전기의 일시적인 전원 끊김에는 재연결을 기다린다.
                if (wasConnectedToPower == true && !battery.connectedToPower) {
                    delay(UNPLUG_CLOSE_MS)
                    finish()
                }
                wasConnectedToPower = battery.connectedToPower
                if (battery.connectedToPower) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }
            StandbyScreen(
                posture = posture,
                onOpenSettings = ::openSettings,
                onBrightness = { level -> applyBrightness(window, level) },
                openCount = openCount,
                onPauseCharging = if (battery.connectedToPower) ::pauseForCharge else null,
                onRest = { rest ->
                    resting = rest
                    hideSystemBars()
                },
            )
        }
    }

    override fun onStart() {
        super.onStart()
        if (isFinishing || ChargingPause.isPaused(this)) {
            finish()
            return
        }
        openCount++
        ChargingAutoReturnService.startFromVisibleActivity(this)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        resumeIfOpenedByHand(intent)
        if (ChargingPause.isPaused(this)) {
            setTurnScreenOn(false)
            finish()
            return
        }
        setIntent(intent)
        setTurnScreenOn(isAutoReturn(intent))
        debugPosture()?.let { posture = it }
    }

    private fun resumeIfOpenedByHand(intent: Intent) {
        // onNewIntent에서는 getIntent()가 아직 옛 인텐트라서, 새 인텐트의 EXTRA_REFERRER를 먼저 본다.
        val referrerHost = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_REFERRER, Uri::class.java)?.host
            ?: intent.getStringExtra(Intent.EXTRA_REFERRER_NAME)?.let { Uri.parse(it).host }
            ?: referrer?.host
        if (isOpenedByHand(intent, referrerHost) && SettingsStore(this).chargingPaused) ChargingPause.resume(this)
    }

    private fun pauseForCharge() {
        if (ChargingPause.pause(this)) ChargingAutoReturnService.monitorPausedCharge(this)
        setTurnScreenOn(false)
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        applyBrightness(window, null)
        finish()
    }

    /**
     * 개발 빌드에서만: 에뮬레이터가 반접기를 알려주지 않을 때 화면 확인용으로 자세를 강제한다.
     * adb shell am start -n io.github.inhoinno86hub.ditak.personal/com.marksnd.foldstandby.StandbyActivity --es debugPosture tabletop
     */
    private fun debugPosture(): Posture? {
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0) return null
        return Posture.entries.firstOrNull { it.name.equals(intent.getStringExtra(EXTRA_DEBUG_POSTURE), ignoreCase = true) }
    }

    /** 길게 눌러 설정을 연다. 잠겨 있으면 잠금 해제(지문·PIN)를 먼저 받는다. 취소하면 스탠바이에 그대로 남는다. */
    private fun openSettings() {
        val open = { startActivity(settingsIntent()) }
        if (!isLocked(this)) return open()
        getSystemService(KeyguardManager::class.java)?.requestDismissKeyguard(
            this,
            object : KeyguardManager.KeyguardDismissCallback() {
                override fun onDismissSucceeded() = open()
            },
        )
    }

    private fun settingsIntent() = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun isOnMainDisplay(): Boolean {
        val displayId = try {
            display?.displayId
        } catch (_: UnsupportedOperationException) {
            window.decorView.display?.displayId
        }
        return displayId == null || displayId == Display.DEFAULT_DISPLAY
    }

    private fun isAutoReturn(intent: Intent): Boolean =
        intent.getBooleanExtra(ChargingAutoReturnService.EXTRA_AUTO_RETURN, false) &&
            SettingsStore(this).read().chargingAutoReturn && ChargingAutoReturnService.ready(this) &&
            ChargingAutoReturnService.externallyPowered(this)

    private fun hideSystemBars() {
        // 위 상태 표시줄은 늘 숨긴다. 아래는 내비게이션 방식에 따라 다르다.
        // 3버튼(◁ ○ ▢)은 몇 시간씩 같은 자리에 켜져 있어 숨기고, 가장자리를 밀면 잠깐 나온다.
        // 제스처 막대는 둔다. 둘 다 숨기면 첫 번째 위로 밀기는 막대만 꺼내고 두 번째에야 홈으로 나가서
        // 앱이 잘 안 닫힌다. 다만 쉬는 화면에서는 막대도 숨긴다(번인 방지).
        val insets = ViewCompat.getRootWindowInsets(window.decorView)
        val threeButton = (insets?.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.tappableElement())?.bottom ?: 0) > 0
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.statusBars())
            if (threeButton || resting) hide(WindowInsetsCompat.Type.navigationBars())
            else show(WindowInsetsCompat.Type.navigationBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    companion object {
        /** 화면 보호기가 회전 때문에 이 화면으로 넘겼을 때 붙는 표시. */
        const val EXTRA_FROM_DREAM = "fromDream"
        private const val EXTRA_DEBUG_POSTURE = "debugPosture"
        private const val COMPACT_DISPLAY_MAX_DP = 500

        /** 루틴처럼 조건에 따라 앱을 대신 여는 앱. 아이콘과 같은 인텐트로 열지만 사람이 누른 것이 아니다. */
        private val AUTOMATION_APPS = setOf("com.samsung.android.app.routines", "com.samsung.android.bixby.agent")

        /**
         * 홈 화면·앱 목록·최근 앱에서 사람이 직접 연 것인지. 화면 보호기에서 넘어온 것, 충전 중 자동 복귀,
         * 루틴이 연 것은 아니다.
         */
        internal fun isOpenedByHand(intent: Intent, referrerHost: String?): Boolean =
            intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_LAUNCHER) &&
                !intent.getBooleanExtra(EXTRA_FROM_DREAM, false) &&
                !intent.getBooleanExtra(ChargingAutoReturnService.EXTRA_AUTO_RETURN, false) &&
                referrerHost !in AUTOMATION_APPS

        /**
         * 충전이 끊긴 뒤 이만큼 다시 붙지 않으면 닫는다. 무선 충전기는 폰을 다시 올린 뒤
         * 충전을 알리기까지 2초쯤 걸려서(폴드8에서 잼), 3초 안에 다시 올려도 5초를 넘긴다.
         */
        private const val UNPLUG_CLOSE_MS = 10_000L

    }
}
