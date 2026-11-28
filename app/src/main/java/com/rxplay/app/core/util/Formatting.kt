package com.rxplay.app.core.util

import java.util.Calendar
import java.util.Locale

fun formatDuration(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0) / 1000)
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%d:%02d", m, s)
}

fun greetingFor(hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): String = when (hourOfDay) {
    in 5..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    in 17..21 -> "Good evening"
    else -> "Good night"
}

/** Linear fade-out gain: 1.0 until [fadeMs] remain, then ramps to 0. */
fun fadeVolume(remainingMs: Long, fadeMs: Long = 10_000L): Float =
    if (fadeMs <= 0) 1f else (remainingMs.toFloat() / fadeMs).coerceIn(0f, 1f)

/** Returns a copy with the element at [from] moved to [to]; no-op for out-of-range indices. */
fun <T> List<T>.moved(from: Int, to: Int): List<T> {
    if (from == to || from !in indices || to !in indices) return this
    val m = toMutableList(); val x = m.removeAt(from); m.add(to, x); return m
}
