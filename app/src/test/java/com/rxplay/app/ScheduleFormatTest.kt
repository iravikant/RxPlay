package com.rxplay.app.feature.scheduler

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.ZoneId
import java.time.ZonedDateTime

class ScheduleFormatTest {
    private val utc = ZoneId.of("UTC")
    private fun at(d: Int, h: Int, m: Int) = ZonedDateTime.of(2026, 11, d, h, m, 0, 0, utc)

    @Test fun countdownBuckets() {
        val now = at(28, 6, 0)
        assertEquals("in under a minute", countdownText(now, now.plusSeconds(30)))
        assertEquals("in 25 min", countdownText(now, now.plusMinutes(25)))
        assertEquals("in 2 h", countdownText(now, now.plusHours(2)))
        assertEquals("in 5 h 12 min", countdownText(now, now.plusHours(5).plusMinutes(12)))
        assertEquals("in 1 day", countdownText(now, now.plusDays(1)))
        assertEquals("in 3 d 4 h", countdownText(now, now.plusDays(3).plusHours(4)))
    }

    @Test fun timePartsRespectClockStyle() {
        assertEquals("06:30" to null, timeParts(6, 30, is24Hour = true))
        assertEquals("18:05" to null, timeParts(18, 5, is24Hour = true))
        val (big, suffix) = timeParts(6, 30, is24Hour = false)
        assertEquals("6:30", big)
        assertEquals(true, suffix != null)
    }

    @Test fun activeDaysFollowMask() {
        val weekdays = activeDays(0b0011111)
        assertEquals(DayOfWeek.MONDAY, weekdays.first().first)
        assertTrue(weekdays.take(5).all { it.second })
        assertFalse(weekdays[5].second || weekdays[6].second)
        assertTrue(activeDays(0).none { it.second })
    }
}
