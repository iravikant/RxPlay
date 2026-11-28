package com.rxplay.app

import com.rxplay.app.scheduler.ScheduleCalc
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class ScheduleCalcTest {
    private val utc = ZoneId.of("UTC")
    private fun at(y: Int, m: Int, d: Int, h: Int, min: Int) = ZonedDateTime.of(y, m, d, h, min, 0, 0, utc)

    @Test fun dailyBeforeTimeFiresToday() {
        val n = ScheduleCalc.nextTrigger(6, 30, ScheduleCalc.DAILY, null, at(2026, 11, 28, 5, 0))!!
        assertEquals(at(2026, 11, 28, 6, 30), n)
    }
    @Test fun dailyAfterTimeFiresTomorrow() {
        val n = ScheduleCalc.nextTrigger(6, 30, ScheduleCalc.DAILY, null, at(2026, 11, 28, 7, 0))!!
        assertEquals(at(2026, 11, 29, 6, 30), n)
    }
    @Test fun exactlyAtTriggerMovesToNext() {
        val n = ScheduleCalc.nextTrigger(6, 30, ScheduleCalc.DAILY, null, at(2026, 11, 28, 6, 30))!!
        assertEquals(at(2026, 11, 29, 6, 30), n)
    }
    @Test fun weekdaysSkipWeekend() { // Fri 27 Nov 2026, after 06:30 -> Mon 30 Nov
        val n = ScheduleCalc.nextTrigger(6, 30, ScheduleCalc.WEEKDAYS, null, at(2026, 11, 27, 7, 0))!!
        assertEquals(DayOfWeek.MONDAY, n.dayOfWeek)
        assertEquals(at(2026, 11, 30, 6, 30), n)
    }
    @Test fun customDaysPickNextSelected() {
        val mask = ScheduleCalc.bit(DayOfWeek.WEDNESDAY)
        val n = ScheduleCalc.nextTrigger(8, 0, mask, null, at(2026, 11, 28, 9, 0))!!
        assertEquals(DayOfWeek.WEDNESDAY, n.dayOfWeek)
        assertEquals(at(2026, 12, 2, 8, 0), n)
    }
    @Test fun oneTimeInFutureAndPast() {
        val day = LocalDate.of(2026, 12, 1).toEpochDay()
        assertNotNull(ScheduleCalc.nextTrigger(9, 0, 0, day, at(2026, 11, 28, 9, 0)))
        assertNull(ScheduleCalc.nextTrigger(9, 0, 0, day, at(2026, 12, 1, 9, 0)))
        assertNull(ScheduleCalc.nextTrigger(9, 0, 0, null, at(2026, 11, 28, 9, 0)))
    }
    @Test fun followsTimeZoneChange() {
        val tokyo = ZonedDateTime.of(2026, 11, 28, 7, 0, 0, 0, ZoneId.of("Asia/Tokyo"))
        val n = ScheduleCalc.nextTrigger(6, 30, ScheduleCalc.DAILY, null, tokyo)!!
        assertEquals(ZoneId.of("Asia/Tokyo"), n.zone)
        assertEquals(29, n.dayOfMonth)
    }
}
