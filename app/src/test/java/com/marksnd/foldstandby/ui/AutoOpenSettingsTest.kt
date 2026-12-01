package com.marksnd.foldstandby.ui

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowSettings
import com.marksnd.foldstandby.data.SettingsStore
import java.io.File

@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=[36],qualifiers="w540dp-h1500dp-port")
class AutoOpenSettingsTest {
    @get:Rule val rule=createComposeRule()
    private lateinit var context:Context
    @Before fun setup(){
        context=ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("standby",Context.MODE_PRIVATE).edit().clear().commit()
        ShadowSettings.setCanDrawOverlays(false)
    }
    private fun showSettings() {
        rule.setContent { MaterialTheme(colorScheme=androidx.compose.material3.darkColorScheme(primary=androidx.compose.ui.graphics.Color(0xFFF5C542),onPrimary=androidx.compose.ui.graphics.Color.Black,secondaryContainer=androidx.compose.ui.graphics.Color(0xFF3A3020),background=androidx.compose.ui.graphics.Color(0xFF111111),surface=androidx.compose.ui.graphics.Color(0xFF111111))) { Column(Modifier.width(540.dp).verticalScroll(rememberScrollState())) { AutoOpenSettings() } } }
    }
    private fun grantAll() {
        ShadowSettings.setCanDrawOverlays(true)
        org.robolectric.Shadows.shadowOf(context as android.app.Application).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        org.robolectric.Shadows.shadowOf(context.getSystemService(android.app.NotificationManager::class.java)).setNotificationsEnabled(true)
    }
    @Test fun noSwitchOrExperimentLabelAndMissingPermissionsSayItWillNotOpen(){
        showSettings()
        rule.onAllNodes(isToggleable()).assertCountEquals(0)
        rule.onNodeWithText("실험", substring=true).assertDoesNotExist()
        rule.onNodeWithTag("auto-open-status").assertTextContains("자동으로 열리지 않아요", substring=true)
        rule.onNodeWithTag("auto-open-grant").assertExists()
        // 처음 열면 권한 받기를 한 번 바로 시작했다고 기억한다.
        assertTrue(SettingsStore(context).autoOpenPrompted)
        val p=File("build/reports/auto-open");p.mkdirs()
        rule.onRoot().captureRoboImage(File(p,"permissions-missing.png").path, roborazziOptions=RoborazziOptions(taskType=RoborazziTaskType.Record))
    }
    @Test fun grantedPermissionsStartTheWatcherWithoutAnyToggle(){
        grantAll()
        showSettings()
        rule.onNodeWithTag("auto-open-grant").assertDoesNotExist()
        rule.onNodeWithTag("auto-open-status").assertTextContains("준비됨", substring=true)
        assertFalse(SettingsStore(context).autoOpenPrompted)
    }
}
