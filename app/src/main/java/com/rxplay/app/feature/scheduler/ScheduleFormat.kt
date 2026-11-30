package com.rxplay.app.feature.scheduler

import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/** Pure formatting helpers for the Schedule screen (unit-tested, no Android/Compose dependencies). */
internal fun countdownText(from: ZonedDateTime, to: ZonedDateTime): String {
    val minutes = Duration.between(from, to).toMinutes()
    return when {
        minutes < 1 -> "in under a minute"
        minutes < 60 -> "in $minutes min"
        minutes < 24 * 60 -> {
            val h = minutes / 60; val m = minutes % 60
            if (m == 0L) "in $h h" else "in $h h $m min"
        }
        else -> {
            val d = minutes / (24 * 60); val h = (minutes % (24 * 60)) / 60
            if (h == 0L) "in $d day" + (if (d == 1L) "" else "s") else "in $d d $h h"
        }
    }
}

/** Big time ("6:30") and optional small suffix ("AM"); 24-hour clocks have no suffix. */
internal fun timeParts(hour: Int, minute: Int, is24Hour: Boolean): Pair<String, String?> {
    val t = LocalTime.of(hour, minute)
    return if (is24Hour) t.format(DateTimeFormatter.ofPattern("HH:mm")) to null
    else t.format(DateTimeFormatter.ofPattern("h:mm")) to t.format(DateTimeFormatter.ofPattern("a"))
}

/** Active weekdays in Monday-first order for the weekly strip. */
internal fun activeDays(mask: Int): List<Pair<DayOfWeek, Boolean>> =
    DayOfWeek.values().map { it to ((mask and (1 shl (it.value - 1))) != 0) }
