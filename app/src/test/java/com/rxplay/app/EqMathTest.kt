package com.rxplay.app

import com.rxplay.app.playback.EqMath
import com.rxplay.app.playback.EqSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EqMathTest {
    @Test fun frequencyLabels() {
        assertEquals("60 Hz", EqMath.formatFrequency(60))
        assertEquals("1 kHz", EqMath.formatFrequency(1000))
        assertEquals("3.6 kHz", EqMath.formatFrequency(3600))
        assertEquals("14 kHz", EqMath.formatFrequency(14000))
    }
    @Test fun gainLabels() {
        assertEquals("0 dB", EqMath.formatGain(0))
        assertEquals("+3.0 dB", EqMath.formatGain(300))
        assertEquals("\u22121.5 dB", EqMath.formatGain(-150))
    }
    @Test fun wrongBandCountResetsToFlat() =
        assertEquals(listOf(0, 0, 0, 0, 0), EqMath.normalizeLevels(listOf(100, 200), 5, -1500, 1500))
    @Test fun levelsAreClampedToDeviceRange() =
        assertEquals(listOf(-1500, 0, 1500), EqMath.normalizeLevels(listOf(-9000, 0, 9000), 3, -1500, 1500))
    @Test fun flatRangeStillValidWhenZeroOutsideRange() =
        assertEquals(listOf(100, 100), EqMath.normalizeLevels(emptyList(), 2, 100, 500)) // 0 clamps into [100, 500]
    @Test fun strengthIsClamped() { assertEquals(0, EqMath.clampStrength(-4)); assertEquals(1000, EqMath.clampStrength(5000)) }
    @Test fun flatDetection() { assertTrue(EqMath.isFlat(listOf(0, 3, -4))); assertFalse(EqMath.isFlat(listOf(0, 200))) }
    @Test fun bandsRoundTripAndTolerateJunk() {
        val s = EqSettings(bandLevelsMb = listOf(100, -200, 0))
        assertEquals(s.bandLevelsMb, EqSettings.decodeBands(s.encodeBands()))
        assertEquals(listOf(1, 2), EqSettings.decodeBands("1,x,2"))
        assertEquals(emptyList<Int>(), EqSettings.decodeBands(null))
    }
}
