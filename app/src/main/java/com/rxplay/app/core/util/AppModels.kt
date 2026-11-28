package com.rxplay.app.core.util

/** App appearance preference. Stored by [key] so renaming enum entries never corrupts saved settings. */
enum class ThemeMode(val key: String, val label: String) {
    System("system", "System"), Light("light", "Light"), Dark("dark", "Dark");

    fun isDark(systemDark: Boolean): Boolean = when (this) { System -> systemDark; Light -> false; Dark -> true }

    companion object {
        fun fromKey(key: String?): ThemeMode = entries.firstOrNull { it.key == key } ?: System
    }
}

/** Saved playback queue: local track ids only (streams are never restored), current index and position. */
data class QueueSnapshot(val ids: List<Long>, val index: Int, val positionMs: Long) {
    fun encodeIds(): String = ids.joinToString(",")

    /** Clamps to a valid queue so a stale snapshot can never crash the restore. */
    fun normalized(): QueueSnapshot {
        if (ids.isEmpty()) return EMPTY
        val i = index.coerceIn(0, ids.lastIndex)
        return copy(index = i, positionMs = positionMs.coerceAtLeast(0L))
    }

    companion object {
        val EMPTY = QueueSnapshot(emptyList(), 0, 0L)
        const val MAX_IDS = 5_000

        fun decodeIds(raw: String?): List<Long> =
            raw.orEmpty().split(',').mapNotNull { it.trim().toLongOrNull() }.take(MAX_IDS)

        fun of(rawIds: String?, index: Int, positionMs: Long) = QueueSnapshot(decodeIds(rawIds), index, positionMs).normalized()
    }
}

data class SleepDefaults(val minutes: Int = 30, val fadeOut: Boolean = true) {
    companion object { val OPTIONS = listOf(5, 10, 15, 30, 60) }
}
