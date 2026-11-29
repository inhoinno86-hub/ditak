package com.marksnd.foldstandby

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 설정 화면은 앱을 '디탁'이라고 부르고 예전 표현 '스탠바이'를 보이지 않는다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SettingsScreenTextTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test fun settingsScreenSaysDitak() {
        rule.onNodeWithText("디탁으로 돌아가기").assertIsDisplayed()
        rule.onNodeWithText("디탁 화면을 길게 누르면", substring = true).assertExists()
        rule.onAllNodesWithText("스탠바이", substring = true).assertCountEquals(0)
    }
}
