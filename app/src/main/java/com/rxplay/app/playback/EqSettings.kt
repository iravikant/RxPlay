package com.rxplay.app.playback

import java.util.Locale
import kotlin.math.abs

/** User-chosen audio effect settings. Levels are in millibels (1 dB = 100 mB), as the platform Equalizer uses. */
data class EqSettings(
    val enabled: Boolean = false,
    val bandLevelsMb: List<Int> = emptyList(),
    val presetIndex: Int = CUSTOM,        // -1 = custom (manual band edits)
    val bassStrength: Int = 0,            // 0..1000
    val virtualizerStrength: Int = 0,     // 0..1000
) {
    fun encodeBands(): String = bandLevelsMb.joinToString(",")

    companion object {
        const val CUSTOM = -1
        const val STRENGTH_MAX = 1000

        fun decodeBands(raw: String?): List<Int> = raw.orEmpty().split(',').mapNotNull { it.trim().toIntOrNull() }
    }
}

/** What this device's Equalizer supports; read from the platform once the effect is attached. */
data class EqCapabilities(
    val bandCount: Int,
    val minLevelMb: Int,
    val maxLevelMb: Int,
    val centerFreqsHz: List<Int>,
    val presets: List<String>,
    val bassBoostSupported: Boolean,
    val virtualizerSupported: Boolean,
)

object EqMath {
    /** Resizes/clamps stored levels to the device: wrong size ⇒ flat; values clamped into range. */
    fun normalizeLevels(levels: List<Int>, bandCount: Int, minMb: Int, maxMb: Int): List<Int> =
        if (levels.size != bandCount) List(bandCount) { 0.coerceIn(minMb, maxMb) } else levels.map { it.coerceIn(minMb, maxMb) }

    fun clampStrength(v: Int) = v.coerceIn(0, EqSettings.STRENGTH_MAX)

    /** 60 → "60 Hz", 1000 → "1 kHz", 3600 → "3.6 kHz". */
    fun formatFrequency(hz: Int): String =
        if (hz < 1000) "$hz Hz"
        else {
            val k = hz / 1000f
            if (abs(k - k.toInt()) < 0.05f) "${k.toInt()} kHz" else String.format(Locale.US, "%.1f kHz", k)
        }

    /** 300 mB → "+3.0 dB", -150 → "−1.5 dB", 0 → "0 dB". */
    fun formatGain(mb: Int): String = when {
        mb == 0 -> "0 dB"
        mb > 0 -> String.format(Locale.US, "+%.1f dB", mb / 100f)
        else -> String.format(Locale.US, "\u2212%.1f dB", -mb / 100f)
    }

    /** True when every band is within [toleranceMb] of flat — used to say "Flat" instead of "Custom". */
    fun isFlat(levels: List<Int>, toleranceMb: Int = 5) = levels.all { abs(it) <= toleranceMb }
}
