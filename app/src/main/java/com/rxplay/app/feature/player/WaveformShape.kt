package com.rxplay.app.feature.player

import kotlin.math.sin

/**
 * Decorative waveform bar heights for the seek bar. NOT decoded audio: it's a deterministic pattern derived from a seed
 * (the track id), so the same song always looks the same and nothing is analysed or stored.
 */
object WaveformShape {
    const val MIN = 0.16f

    fun heights(seed: Long, count: Int): FloatArray {
        val out = FloatArray(count.coerceAtLeast(0))
        var state = seed xor 0x5DEECE66DL
        var smooth = 0.5f
        val phase = ((seed % 23).toInt() + 23) % 23
        for (i in out.indices) {
            state = state * 6364136223846793005L + 1442695040888963407L
            val r = ((state ushr 33) and 0x7FFFFFFFL).toFloat() / 0x7FFFFFFF.toFloat() // 0..1
            smooth = smooth * 0.5f + r * 0.5f                                          // neighbours relate → looks like audio
            val envelope = 0.5f + 0.5f * sin(i * 0.09f + phase).toFloat()              // slow swell across the track
            out[i] = (MIN + (1f - MIN) * (smooth * 0.65f + envelope * 0.35f)).coerceIn(MIN, 1f)
        }
        return out
    }
}
