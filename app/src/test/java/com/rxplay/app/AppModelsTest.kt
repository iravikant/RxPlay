package com.rxplay.app

import com.rxplay.app.core.util.QueueSnapshot
import com.rxplay.app.core.util.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppModelsTest {
    @Test fun themeFromKeyFallsBackToSystem() {
        assertEquals(ThemeMode.Dark, ThemeMode.fromKey("dark"))
        assertEquals(ThemeMode.System, ThemeMode.fromKey(null))
        assertEquals(ThemeMode.System, ThemeMode.fromKey("neon"))
    }
    @Test fun themeResolvesDarkness() {
        assertTrue(ThemeMode.System.isDark(true)); assertFalse(ThemeMode.System.isDark(false))
        assertFalse(ThemeMode.Light.isDark(true)); assertTrue(ThemeMode.Dark.isDark(false))
    }
    @Test fun queueDecodeIgnoresGarbageAndKeepsOrder() =
        assertEquals(listOf(5L, 9L, 2L), QueueSnapshot.decodeIds("5, 9,x,,2"))
    @Test fun queueIndexIsClampedIntoRange() {
        val s = QueueSnapshot.of("1,2,3", index = 99, positionMs = -5)
        assertEquals(2, s.index); assertEquals(0L, s.positionMs)
    }
    @Test fun emptyQueueNormalizesToEmpty() = assertEquals(QueueSnapshot.EMPTY, QueueSnapshot.of("", 3, 100))
    @Test fun queueRoundTrips() {
        val s = QueueSnapshot(listOf(10, 20, 30), 1, 4_000)
        assertEquals(s, QueueSnapshot.of(s.encodeIds(), s.index, s.positionMs))
    }
    @Test fun hugeQueueIsCapped() =
        assertEquals(QueueSnapshot.MAX_IDS, QueueSnapshot.decodeIds((1..9000).joinToString(",")).size)
}
