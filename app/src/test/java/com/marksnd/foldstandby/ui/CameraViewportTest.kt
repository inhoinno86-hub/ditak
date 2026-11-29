package com.marksnd.foldstandby.ui

import android.graphics.Rect
import android.view.Surface
import com.marksnd.foldstandby.data.HiddenCamera
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CameraViewportTest {
    private val camera = HiddenCamera(2448, 1848, 1823, 18, 1901, 96)

    @Test fun mapsHiddenCameraAcrossRotationsAndDisplaySizes() {
        assertEquals(Rect(1823, 18, 1901, 96), innerCameraForViewport(2448, 1848, Surface.ROTATION_0, camera))
        assertEquals(Rect(18, 547, 96, 625), innerCameraForViewport(1848, 2448, Surface.ROTATION_90, camera))
        assertEquals(Rect(547, 1752, 625, 1830), innerCameraForViewport(2448, 1848, Surface.ROTATION_180, camera))
        assertEquals(Rect(1752, 1823, 1830, 1901), innerCameraForViewport(1848, 2448, Surface.ROTATION_270, camera))
        assertNull(innerCameraForViewport(1248, 1972, Surface.ROTATION_0, camera))
        assertNull(innerCameraForViewport(2448, 1848, Surface.ROTATION_0, null))
    }
}
