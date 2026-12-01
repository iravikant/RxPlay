package com.rxplay.app

import com.rxplay.app.feature.player.WaveformShape
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WaveformShapeTest {
    @Test fun sizeMatchesRequest() { assertEquals(64, WaveformShape.heights(7, 64).size); assertEquals(0, WaveformShape.heights(7, -3).size) }
    @Test fun valuesStayInRange() = assertTrue(WaveformShape.heights(12345, 400).all { it in WaveformShape.MIN..1f })
    @Test fun sameSeedSameShape() = assertArrayEquals(WaveformShape.heights(99, 80), WaveformShape.heights(99, 80), 0f)
    @Test fun differentSeedsDiffer() = assertFalse(WaveformShape.heights(1, 80).contentEquals(WaveformShape.heights(2, 80)))
    @Test fun negativeSeedIsFine() = assertTrue(WaveformShape.heights(-5, 50).all { it in WaveformShape.MIN..1f })
    @Test fun hasVisibleVariation() { val h = WaveformShape.heights(42, 120); assertTrue(h.max() - h.min() > 0.3f) }
}
