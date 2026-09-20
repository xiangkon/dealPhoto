package com.pp.photoprocessor.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalysisMathTest {
    @Test
    fun d65LabReferenceColorsAreSane() {
        val white = ColorScienceUtils.rgbToLab(255, 255, 255)
        val black = ColorScienceUtils.rgbToLab(0, 0, 0)
        assertEquals(100.0, white.l, 0.02)
        assertEquals(0.0, black.l, 0.02)
        assertEquals(0.0, white.a, 0.03)
        assertEquals(0.0, white.b, 0.03)
    }

    @Test
    fun relativeLuminanceUsesLinearSrgb() {
        assertEquals(1.0, GrayscaleUtils.relativeLuminance(255, 255, 255), 0.0001)
        assertEquals(0.0, GrayscaleUtils.relativeLuminance(0, 0, 0), 0.0001)
        assertTrue(GrayscaleUtils.relativeLuminance(0, 255, 0) > GrayscaleUtils.relativeLuminance(255, 0, 0))
    }

    @Test
    fun zoneLabelsCoverZeroThroughTen() {
        assertEquals("0", ZoneSystemUtils.roman(0))
        assertEquals("V", ZoneSystemUtils.roman(5))
        assertEquals("X", ZoneSystemUtils.roman(10))
    }

    @Test
    fun zoneMappingUsesExposureStopsAroundMiddleGray() {
        assertEquals(5, ZoneSystemUtils.zoneForLuminance(0.18))
        assertEquals(6, ZoneSystemUtils.zoneForLuminance(0.36))
        assertEquals(4, ZoneSystemUtils.zoneForLuminance(0.09))
        assertEquals(0, ZoneSystemUtils.zoneForLuminance(0.0))
        // With 18% middle gray as Zone V, display-white is about Zone VII.
        assertEquals(7, ZoneSystemUtils.zoneForLuminance(1.0))
    }

    @Test
    fun dominantZonesReturnsStableTopThree() {
        val counts = intArrayOf(0, 10, 20, 20, 5, 30, 0, 0, 0, 0, 0)

        assertEquals(listOf(5, 2, 3), ZoneSystemUtils.dominantZones(counts))
    }
}
