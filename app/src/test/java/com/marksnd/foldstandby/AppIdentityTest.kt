package com.marksnd.foldstandby

import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser

/** 앱 이름 '디탁', 패키지 ID, 런처 아이콘, 화면 보호기 설정 연결. 단위 테스트는 debug(.personal) 빌드다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppIdentityTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private fun label() = context.packageManager.getApplicationLabel(context.applicationInfo).toString()

    @Test fun packageAndEnglishName() {
        assertEquals("io.github.inhoinno86hub.ditak.personal", context.packageName)
        assertEquals("Ditak Personal", label())
        assertEquals("Ditak settings", context.getString(R.string.setup_label))
    }

    @Test @Config(qualifiers = "ko") fun koreanName() {
        assertEquals("디탁 Personal", label())
        assertEquals("디탁 설정", context.getString(R.string.setup_label))
    }

    @Test fun launcherIconIsAdaptiveWithMonochromeLayer() {
        assertEquals(R.mipmap.ic_launcher, context.applicationInfo.icon)
        for (id in listOf(R.mipmap.ic_launcher, R.mipmap.ic_launcher_round)) {
            val icon = context.getDrawable(id) as AdaptiveIconDrawable
            assertNotNull(icon.foreground)
            assertNotNull(icon.background)
            assertNotNull(icon.monochrome)
        }
    }

    /** applicationId와 코드 패키지가 달라서, 화면 보호기 설정 화면은 전체 이름으로 가리켜야 열린다. */
    @Test fun dreamSettingsActivityPointsAtThisApp() {
        val parser = context.resources.getXml(R.xml.dream_info)
        while (parser.next() != XmlPullParser.START_TAG) Unit
        val value = parser.getAttributeValue("http://schemas.android.com/apk/res/android", "settingsActivity")
        val component = requireNotNull(ComponentName.unflattenFromString(value))
        assertEquals(context.packageName, component.packageName)
        assertEquals(MainActivity::class.java.name, component.className)
        assertNotNull(context.packageManager.getActivityInfo(component, 0))
    }
}
