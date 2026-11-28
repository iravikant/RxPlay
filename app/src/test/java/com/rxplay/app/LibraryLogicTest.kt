package com.rxplay.app

import com.rxplay.app.core.util.formatDuration
import com.rxplay.app.core.util.fadeVolume
import com.rxplay.app.core.util.greetingFor
import com.rxplay.app.core.util.moved
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryLogicTest {
    @Test fun formatsMinutesAndSeconds() = assertEquals("3:05", formatDuration(185_000))
    @Test fun formatsHours() = assertEquals("1:01:01", formatDuration(3_661_000))
    @Test fun negativeDurationClampsToZero() = assertEquals("0:00", formatDuration(-5))
    @Test fun greetingBuckets() {
        assertEquals("Good morning", greetingFor(7))
        assertEquals("Good afternoon", greetingFor(14))
        assertEquals("Good evening", greetingFor(19))
        assertEquals("Good night", greetingFor(2))
    }
    @Test fun fadeVolumeRamps() {
        assertEquals(1f, fadeVolume(30_000), 0.001f)
        assertEquals(0.5f, fadeVolume(5_000), 0.001f)
        assertEquals(0f, fadeVolume(-1), 0.001f)
    }
}

class ListMoveTest {
    @org.junit.Test fun movesForwardAndBack() {
        org.junit.Assert.assertEquals(listOf("b", "c", "a"), listOf("a", "b", "c").moved(0, 2))
        org.junit.Assert.assertEquals(listOf("c", "a", "b"), listOf("a", "b", "c").moved(2, 0))
    }
    @org.junit.Test fun invalidIndicesAreNoOps() {
        val l = listOf(1, 2, 3)
        org.junit.Assert.assertEquals(l, l.moved(-1, 1)); org.junit.Assert.assertEquals(l, l.moved(1, 5)); org.junit.Assert.assertEquals(l, l.moved(1, 1))
    }
}
