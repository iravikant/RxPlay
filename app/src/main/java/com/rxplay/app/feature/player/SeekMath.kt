package com.rxplay.app.feature.player

import kotlin.math.abs

/** What the seek bar should draw, and whether a just-issued seek is still waiting for the player to catch up. */
data class SeekFrame(val fraction: Float, val pending: Float?)

/**
 * Pure seek-bar state logic (unit-tested). Prevents the classic glitches:
 *  - the thumb fighting the finger while the 500 ms position ticks keep arriving,
 *  - the thumb snapping back to the old position between "released" and "player has actually seeked".
 */
object SeekMath {
    const val SETTLE_EPSILON = 0.015f
    const val SETTLE_TIMEOUT_MS = 1_500L

    fun fractionOf(positionMs: Long, durationMs: Long): Float =
        if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f

    fun positionAt(fraction: Float, durationMs: Long): Long = (fraction.coerceIn(0f, 1f) * durationMs).toLong()

    fun resolve(
        dragging: Boolean, dragFraction: Float,
        pending: Float?, pendingSinceMs: Long,
        playerFraction: Float, nowMs: Long,
    ): SeekFrame {
        if (dragging) return SeekFrame(dragFraction, null)
        if (pending != null) {
            val settled = abs(playerFraction - pending) <= SETTLE_EPSILON || nowMs - pendingSinceMs > SETTLE_TIMEOUT_MS
            return if (settled) SeekFrame(playerFraction, null) else SeekFrame(pending, pending)
        }
        return SeekFrame(playerFraction, null)
    }

    /** Maps a touch x (px) inside a track that is inset by the thumb radius on both sides. */
    fun fractionForTouch(x: Float, widthPx: Float, insetPx: Float): Float {
        val usable = widthPx - 2 * insetPx
        return if (usable <= 0f) 0f else ((x - insetPx) / usable).coerceIn(0f, 1f)
    }
}
