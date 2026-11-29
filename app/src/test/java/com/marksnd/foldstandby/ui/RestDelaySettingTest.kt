package com.marksnd.foldstandby.ui

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.foundation.layout.Column
import androidx.test.core.app.ApplicationProvider
import com.marksnd.foldstandby.data.ScreenProtection
import com.marksnd.foldstandby.data.SettingsStore
import com.marksnd.foldstandby.data.rememberSettings
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RestDelaySettingTest {
    @get:Rule val rule = createComposeRule()
    private lateinit var store: SettingsStore

    @Before fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("standby", Context.MODE_PRIVATE).edit().clear().commit()
        store = SettingsStore(context)
    }

    private fun show() = rule.setContent {
        MaterialTheme {
            val settings = rememberSettings(store)
            Column { RestDelaySetting(store, settings.value) }
        }
    }

    private fun slideTo(value: Float) {
        rule.onNodeWithTag("rest-delay-slider").performSemanticsAction(SemanticsActions.SetProgress) { it(value) }
        rule.waitForIdle()
    }

    @Test fun sliderCoversOneToSixtyInOneMinuteStepsAndShowsValue() {
        show()
        rule.onNodeWithText("쉬는 화면 전환 시간 5분").assertExists()
        val range = rule.onNodeWithTag("rest-delay-slider").fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo]
        assertEquals(1f..60f, range.range)
        assertEquals(58, range.steps)
        for ((input, expected) in listOf(1f to 1, 7.2f to 7, 37f to 37, 60f to 60, 99f to 60, 0f to 1)) {
            slideTo(input)
            assertEquals(expected, store.read().protectionRestDelayMinutes)
            rule.onNodeWithText("쉬는 화면 전환 시간 ${expected}분").assertExists()
        }
    }

    @Test fun warnsOnlyWhenAutoOffWouldEndBeforeRest() {
        val warning = "‘자동 꺼짐’은 15분에 먼저 동작"
        show()
        slideTo(14f)
        rule.onNodeWithText(warning, substring = true).assertDoesNotExist()
        slideTo(15f)
        rule.onNodeWithText(warning, substring = true).assertExists()
        rule.runOnIdle { store.update { putInt(SettingsStore.SCREEN_PROTECTION, ScreenProtection.Rest.ordinal) } }
        rule.onNodeWithText(warning, substring = true).assertDoesNotExist()
    }
}
