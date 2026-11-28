package com.rxplay.app.scheduler

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** Pure recurrence maths (no Android deps) so it is unit-testable and DST/time-zone aware. */
object ScheduleCalc {
    const val DAILY = 0b1111111
    const val WEEKDAYS = 0b0011111

    fun bit(d: DayOfWeek): Int = 1 shl (d.value - 1)

    /** Next trigger strictly after [after], in [after]'s zone; null if a one-time schedule has passed. */
    fun nextTrigger(hour: Int, minute: Int, daysMask: Int, oneTimeEpochDay: Long?, after: ZonedDateTime): ZonedDateTime? {
        val time = LocalTime.of(hour, minute)
        val zone = after.zone
        if (daysMask == 0) {
            val day = LocalDate.ofEpochDay(oneTimeEpochDay ?: return null)
            return ZonedDateTime.of(day, time, zone).takeIf { it.isAfter(after) }
        }
        val start = after.toLocalDate()
        for (offset in 0..7L) {
            val day = start.plusDays(offset)
            if ((daysMask and bit(day.dayOfWeek)) != 0) {
                val candidate = ZonedDateTime.of(day, time, zone)
                if (candidate.isAfter(after)) return candidate
            }
        }
        return null
    }

    fun describeDays(mask: Int, oneTimeEpochDay: Long?): String = when {
        mask == 0 -> "Once" + (oneTimeEpochDay?.let { " · " + LocalDate.ofEpochDay(it).format(DateTimeFormatter.ofPattern("EEE, d MMM")) } ?: "")
        mask == DAILY -> "Every day"
        mask == WEEKDAYS -> "Weekdays"
        else -> DayOfWeek.values().filter { (mask and bit(it)) != 0 }.joinToString(", ") { it.getDisplayName(TextStyle.SHORT, Locale.getDefault()) }
    }
}
