package com.rxplay.app

import com.rxplay.app.feature.player.SeekMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SeekMathTest {
    @Test fun dragWinsOverPlayerPosition() {
        val f = SeekMath.resolve(true, 0.8f, null, 0, playerFraction = 0.1f, nowMs = 0)
        assertEquals(0.8f, f.fraction, 0f)
    }
    @Test fun afterReleaseThumbStaysAtTargetUntilPlayerCatchesUp() {
        val held = SeekMath.resolve(false, 0f, pending = 0.8f, pendingSinceMs = 0, playerFraction = 0.1f, nowMs = 300)
        assertEquals(0.8f, held.fraction, 0f); assertEquals(0.8f, held.pending)
        val settled = SeekMath.resolve(false, 0f, 0.8f, 0, playerFraction = 0.805f, nowMs = 400)
        assertEquals(0.805f, settled.fraction, 0f); assertNull(settled.pending)
    }
    @Test fun pendingGivesUpAfterTimeout() {
        val f = SeekMath.resolve(false, 0f, 0.8f, 0, playerFraction = 0.1f, nowMs = SeekMath.SETTLE_TIMEOUT_MS + 1)
        assertEquals(0.1f, f.fraction, 0f); assertNull(f.pending)
    }
    @Test fun idleFollowsPlayer() = assertEquals(0.4f, SeekMath.resolve(false, 0f, null, 0, 0.4f, 0).fraction, 0f)
    @Test fun fractionAndPositionRoundTrip() {
        assertEquals(0.25f, SeekMath.fractionOf(25_000, 100_000), 0f)
        assertEquals(0f, SeekMath.fractionOf(5, 0), 0f)
        assertEquals(50_000L, SeekMath.positionAt(0.5f, 100_000))
        assertEquals(100_000L, SeekMath.positionAt(7f, 100_000))
    }
    @Test fun touchMappingRespectsInsetAndClamps() {
        assertEquals(0f, SeekMath.fractionForTouch(2f, 100f, 10f), 0f)
        assertEquals(0.5f, SeekMath.fractionForTouch(50f, 100f, 10f), 0f)
        assertEquals(1f, SeekMath.fractionForTouch(99f, 100f, 10f), 0f)
        assertEquals(0f, SeekMath.fractionForTouch(5f, 10f, 10f), 0f)
    }
}
