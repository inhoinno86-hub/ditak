package com.marksnd.foldstandby.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class EdgeControlsTest {
    @Test fun brightnessPriority() {
        assertEquals(0f, resolveBrightness(0.9f, 0.8f, true, false, false, 0.3f))
        assertEquals(0.8f, resolveBrightness(0.9f, 0.8f, false, false, false, 0.3f))
        assertEquals(0.3f, resolveBrightness(0.9f, 0.8f, false, true, false, 0.3f))
        assertEquals(0.2f, resolveBrightness(0.9f, 0.2f, false, false, false, 0.3f))
        assertEquals(1f, resolveBrightness(null, 2f, false, false, false, 0.3f))
        assertEquals(null, resolveBrightness(null, null, false, false, false, 0.3f))
    }
    @Test fun edgeStartZonesExcludeCenterAndSystemMargins() {
        assertEquals(-1, edgeSide(20f, 100f, 1000f, 1800f, 40f, 24f, 48f, true, true))
        assertEquals(1, edgeSide(980f, 100f, 1000f, 1800f, 40f, 24f, 48f, true, true))
        assertEquals(0, edgeSide(500f, 100f, 1000f, 1800f, 40f, 24f, 48f, true, true))
        assertEquals(0, edgeSide(20f, 5f, 1000f, 1800f, 40f, 24f, 48f, true, true))
        assertEquals(0, edgeSide(20f, 1760f, 1000f, 1800f, 40f, 24f, 48f, true, true))
    }
}
