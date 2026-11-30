package com.rxplay.app.domain

import java.util.Locale

/** Pure helpers for the "Track details" screen (unit-tested). */
object TrackInfo {
    fun formatLabel(mime: String): String {
        val m = mime.lowercase()
        return when {
            m.isBlank() -> "Audio"
            "mpeg" in m || m.endsWith("mp3") -> "MP3"
            "flac" in m -> "FLAC"
            "opus" in m -> "Opus"
            "ogg" in m || "vorbis" in m -> "OGG Vorbis"
            "wav" in m -> "WAV"
            "mp4" in m || "m4a" in m || "aac" in m -> "AAC / M4A"
            "amr" in m -> "AMR"
            else -> m.substringAfter('/').uppercase().ifBlank { "Audio" }
        }
    }

    /** Average bitrate in kbit/s (bits per millisecond == kbit/s). Includes tags/artwork, so show it as approximate. */
    fun approxBitrateKbps(sizeBytes: Long, durationMs: Long): Int? =
        if (sizeBytes <= 0 || durationMs <= 0) null else (sizeBytes * 8 / durationMs).toInt()

    fun formatSize(bytes: Long): String = when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
        bytes < 1024L * 1024 * 1024 -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024))
        else -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024 * 1024))
    }
}
