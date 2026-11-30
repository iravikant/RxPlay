package com.rxplay.app

import com.rxplay.app.feature.settings.FaderMath
import org.junit.Assert.assertEquals
import org.junit.Test

class FaderMathTest {
    private val min = -1500
    private val max = 1500

    @Test fun touchPositionMapsToFraction() {
        assertEquals(1f, FaderMath.fractionFromY(y = 18f, height = 250f, pad = 18f), 0.001f)   // top of track
        assertEquals(0f, FaderMath.fractionFromY(y = 232f, height = 250f, pad = 18f), 0.001f)  // bottom
        assertEquals(0.5f, FaderMath.fractionFromY(y = 125f, height = 250f, pad = 18f), 0.001f)
        assertEquals(1f, FaderMath.fractionFromY(y = -50f, height = 250f, pad = 18f), 0.001f)  // clamped above
        assertEquals(0f, FaderMath.fractionFromY(y = 900f, height = 250f, pad = 18f), 0.001f)  // clamped below
    }

    @Test fun endsAndMiddleMapToRangeLimits() {
        assertEquals(1500, FaderMath.levelFromFraction(1f, min, max))
        assertEquals(-1500, FaderMath.levelFromFraction(0f, min, max))
        assertEquals(0, FaderMath.levelFromFraction(0.5f, min, max))
    }

    @Test fun snapsToHalfDecibelSteps() {
        assertEquals(100, FaderMath.levelFromFraction(0.53f, min, max))   // raw 90 → 1.0 dB
        assertEquals(750, FaderMath.levelFromFraction(0.75f, min, max))
        assertEquals(-250, FaderMath.levelFromFraction(0.4167f, min, max))
    }

    @Test fun flatZoneIsMagnetic() {
        listOf(0.49f, 0.495f, 0.5f, 0.505f, 0.51f).forEach { assertEquals(0, FaderMath.levelFromFraction(it, min, max)) }
    }

    @Test fun levelFractionRoundTrip() {
        listOf(-1500, -700, -150, 0, 250, 1500).forEach {
            assertEquals(it, FaderMath.levelFromFraction(FaderMath.fractionFromLevel(it.toFloat(), min, max), min, max))
        }
    }

    @Test fun asymmetricDeviceRangeStaysInBounds() {
        assertEquals(1200, FaderMath.levelFromFraction(1f, -600, 1200))
        assertEquals(-600, FaderMath.levelFromFraction(0f, -600, 1200))
        assertEquals(listOf(1200, 600, 0, -300, -600), FaderMath.gridLevels(-600, 1200))
    }

    @Test fun gridAndLabels() {
        assertEquals(listOf(1500, 750, 0, -750, -1500), FaderMath.gridLevels(min, max))
        assertEquals("+15", FaderMath.formatScale(1500)); assertEquals("0", FaderMath.formatScale(0)); assertEquals("\u221215", FaderMath.formatScale(-1500))
        assertEquals("+1.5", FaderMath.formatShort(150)); assertEquals("\u22123.0", FaderMath.formatShort(-300)); assertEquals("0", FaderMath.formatShort(0))
    }
}
