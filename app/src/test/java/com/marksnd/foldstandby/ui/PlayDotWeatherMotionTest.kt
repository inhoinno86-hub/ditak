package com.marksnd.foldstandby.ui

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.PowerManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureRoboImage
import com.marksnd.foldstandby.data.PresetDesign
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w896dp-h384dp-land-450dpi")
class PlayDotWeatherMotionTest {
    private class MotionScale : MotionDurationScale { var scale by mutableFloatStateOf(1f); override val scaleFactor get() = scale }
    private val motion = MotionScale()
    @get:Rule val rule = createComposeRule(effectContext = motion)
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val power = context.getSystemService(PowerManager::class.java)
    private val sources = FixedSources(weatherCode = 3)
    private val dir = File("build/reports/play-dot-motion").apply { mkdirs() }
    private val record = RoborazziOptions(taskType = RoborazziTaskType.Record)

    private fun image(name: String): android.graphics.Bitmap {
        val file = File(dir, "$name.png")
        rule.onRoot().captureRoboImage(file.path, roborazziOptions = record)
        return BitmapFactory.decodeFile(file.path)
    }

    @Test fun powerSaveAndReducedMotionStopWeatherAnimationAndResume() {
        shadowOf(power).setIsPowerSaveMode(false)
        rule.setContent { Box(Modifier.fillMaxSize()) { PlayDotWeatherLayer(PresetViewport.CoverLandscape, sources.weatherState, PresetDesign.PlayDotMonoWeather.dayPalette()) } }
        rule.mainClock.advanceTimeBy(400)
        val moving1 = image("moving1")
        rule.mainClock.advanceTimeBy(900)
        val moving2 = image("moving2")
        assertFalse("Weather must animate before testing pause", moving1.sameAs(moving2))
        rule.runOnIdle { shadowOf(power).setIsPowerSaveMode(true); context.sendBroadcast(Intent(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)) }
        rule.mainClock.advanceTimeBy(400)
        val saved1 = image("saved1")
        rule.mainClock.advanceTimeBy(900)
        val saved2 = image("saved2")
        assertTrue("Power saver must freeze weather", saved1.sameAs(saved2))
        rule.runOnIdle { shadowOf(power).setIsPowerSaveMode(false); context.sendBroadcast(Intent(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)); motion.scale = 0f }
        rule.mainClock.advanceTimeBy(400)
        val reduced1 = image("reduced1")
        rule.mainClock.advanceTimeBy(900)
        val reduced2 = image("reduced2")
        assertTrue("Reduced motion must freeze weather", reduced1.sameAs(reduced2))
        rule.runOnIdle { motion.scale = 1f }
        rule.mainClock.advanceTimeBy(400)
        val resumed1 = image("resumed1")
        rule.mainClock.advanceTimeBy(900)
        val resumed2 = image("resumed2")
        assertFalse("Weather must resume when motion is restored", resumed1.sameAs(resumed2))
    }
}
