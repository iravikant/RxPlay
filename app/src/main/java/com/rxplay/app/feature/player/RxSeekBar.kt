package com.rxplay.app.feature.player

import android.os.SystemClock
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rxplay.app.core.designsystem.RxGradients
import com.rxplay.app.core.util.formatDuration
import kotlinx.coroutines.flow.Flow
import kotlin.math.roundToInt

/**
 * Seek bar with hoisted-state math in [SeekMath]:
 *  - drag tracks the finger exactly (no animation, no fighting with position ticks)
 *  - release holds the thumb at the target until the player reports it (no snap-back)
 *  - tap-to-seek, live time bubble, haptics, TalkBack range semantics
 *  - only this composable recomposes on position ticks
 */
@Composable
fun RxSeekBar(position: Flow<Long>, durationMs: Long, mediaKey: Any?, onSeek: (Long) -> Unit, modifier: Modifier = Modifier) {
    val pos by position.collectAsStateWithLifecycle(0L)
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val seek by rememberUpdatedState(onSeek)
    val enabled = durationMs > 0
    val dur by rememberUpdatedState(durationMs)

    var dragging by remember(mediaKey) { mutableStateOf(false) }
    var dragFraction by remember(mediaKey) { mutableFloatStateOf(0f) }
    var pending by remember(mediaKey) { mutableStateOf<Float?>(null) }
    var pendingSince by remember(mediaKey) { mutableLongStateOf(0L) }
    var widthPx by remember { mutableIntStateOf(0) }

    val frame = SeekMath.resolve(dragging, dragFraction, pending, pendingSince, SeekMath.fractionOf(pos, durationMs), SystemClock.elapsedRealtime())
    // Settled → release the hold. Done after composition so we never write state while composing.
    androidx.compose.runtime.SideEffect { if (frame.pending == null && pending != null) pending = null }

    val shown by animateFloatAsState(frame.fraction, if (dragging) snap() else tween(480, easing = LinearEasing), label = "seek-fraction")
    val trackH by animateDpAsState(if (dragging) 10.dp else 6.dp, label = "track-h")
    val thumbR by animateDpAsState(if (dragging) 11.dp else 7.dp, label = "thumb-r")
    val insetPx = with(density) { 12.dp.toPx() }

    fun commit(fraction: Float) {
        pending = fraction; pendingSince = SystemClock.elapsedRealtime()
        seek(SeekMath.positionAt(fraction, dur))
    }

    val inactive = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
    val thumbColor = MaterialTheme.colorScheme.primary
    val ring = MaterialTheme.colorScheme.surface
    val gradient = RxGradients.accent
    val shownMs = SeekMath.positionAt(shown, durationMs)

    Column(modifier.fillMaxWidth()) {
        Box(
            Modifier.fillMaxWidth().height(44.dp)
                .onSizeChanged { widthPx = it.width }
                .semantics {
                    contentDescription = "Seek bar"
                    stateDescription = "${formatDuration(shownMs)} of ${formatDuration(durationMs)}"
                    progressBarRangeInfo = ProgressBarRangeInfo(shown, 0f..1f)
                    setProgress { v -> if (enabled) { commit(v.coerceIn(0f, 1f)); true } else false }
                }
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    detectTapGestures { o -> commit(SeekMath.fractionForTouch(o.x, size.width.toFloat(), insetPx)) }
                }
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = { o ->
                            dragging = true; pending = null
                            dragFraction = SeekMath.fractionForTouch(o.x, size.width.toFloat(), insetPx)
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        },
                        onDragEnd = { dragging = false; commit(dragFraction); haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) },
                        onDragCancel = { dragging = false },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            dragFraction = SeekMath.fractionForTouch(change.position.x, size.width.toFloat(), insetPx)
                        },
                    )
                },
        ) {
            Canvas(Modifier.matchParentSize()) {
                val h = trackH.toPx(); val r = thumbR.toPx()
                val left = insetPx; val usable = size.width - 2 * insetPx
                val cy = size.height / 2
                val x = left + usable * shown
                val corner = CornerRadius(h / 2)
                drawRoundRect(inactive, Offset(left, cy - h / 2), Size(usable, h), corner)
                if (x > left) drawRoundRect(gradient, Offset(left, cy - h / 2), Size(x - left, h), corner)
                drawCircle(Color.Black.copy(alpha = 0.18f), r + 2.dp.toPx(), Offset(x, cy + 1.dp.toPx()))
                drawCircle(ring, r + 2.dp.toPx(), Offset(x, cy))
                drawCircle(thumbColor, r, Offset(x, cy))
            }
            if (dragging) {
                val xPx = insetPx + (widthPx - 2 * insetPx) * shown
                Surface(
                    Modifier.align(Alignment.TopStart).offset { IntOffset((xPx - 30.dp.toPx()).roundToInt(), -6.dp.roundToPx()) },
                    shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.primary, shadowElevation = 4.dp,
                ) {
                    Text(formatDuration(shownMs), Modifier.padding(horizontal = 10.dp, vertical = 3.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimary)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp)) {
            val labelStyle = MaterialTheme.typography.labelMedium
            Text(formatDuration(shownMs), style = labelStyle, color = if (dragging) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            Text("-" + formatDuration((durationMs - shownMs).coerceAtLeast(0)), style = labelStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
