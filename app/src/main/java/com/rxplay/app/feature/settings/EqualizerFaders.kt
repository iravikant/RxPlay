package com.rxplay.app.feature.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rxplay.app.core.designsystem.RxMotion
import com.rxplay.app.playback.EqMath
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Pure maths for the faders (unit-tested): touch position ⇄ gain, snapping and scale labels. */
object FaderMath {
    const val STEP_MB = 50      // 0.5 dB resolution
    const val DETENT_MB = 60    // magnetic "flat" zone around 0 dB

    /** 1.0 at the top of the track, 0.0 at the bottom, with [pad] of room kept for the knob at both ends. */
    fun fractionFromY(y: Float, height: Float, pad: Float): Float {
        val usable = (height - 2 * pad).coerceAtLeast(1f)
        return (1f - (y - pad) / usable).coerceIn(0f, 1f)
    }

    fun fractionFromLevel(level: Float, minMb: Int, maxMb: Int): Float =
        ((level - minMb) / (maxMb - minMb).coerceAtLeast(1)).coerceIn(0f, 1f)

    fun levelFromFraction(fraction: Float, minMb: Int, maxMb: Int): Int {
        val raw = minMb + fraction.coerceIn(0f, 1f) * (maxMb - minMb)
        if (abs(raw) <= DETENT_MB) return 0.coerceIn(minMb, maxMb)
        return ((raw / STEP_MB).roundToInt() * STEP_MB).coerceIn(minMb, maxMb)
    }

    /** Horizontal guide lines: ends, halves and 0 dB. */
    fun gridLevels(minMb: Int, maxMb: Int): List<Int> =
        listOf(maxMb, maxMb / 2, 0, minMb / 2, minMb).filter { it in minMb..maxMb }.distinct()

    /** Scale label without unit: +15, 0, −15. */
    fun formatScale(mb: Int): String = when {
        mb == 0 -> "0"
        mb > 0 -> "+${mb / 100}"
        else -> "\u2212${-mb / 100}"
    }

    /** Read-out above a fader: 0, +1.5, −3.0. */
    fun formatShort(mb: Int): String = when {
        mb == 0 -> "0"
        mb > 0 -> String.format(Locale.US, "+%.1f", mb / 100f)
        else -> String.format(Locale.US, "\u2212%.1f", -mb / 100f)
    }
}

private val ScaleWidth = 36.dp
private val FaderPad = 18.dp
private val PanelHeight = 250.dp

/**
 * Mixer-style equalizer: one vertical fader per band over a dB grid, with the resulting response curve drawn behind.
 * Drag or tap anywhere on a fader; tap a frequency to reset that band to 0 dB.
 */
@Composable
fun EqBandsPanel(
    levels: List<Int>, freqsHz: List<Int>, minMb: Int, maxMb: Int, enabled: Boolean,
    onBand: (index: Int, levelMb: Int) -> Unit, modifier: Modifier = Modifier,
) {
    val n = levels.size
    if (n == 0) return
    val grid = remember(minMb, maxMb) { FaderMath.gridLevels(minMb, maxMb) }
    val measurer = rememberTextMeasurer()
    val scaleStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val curveColor = MaterialTheme.colorScheme.secondary
    val guide = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    val zeroLine = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f)
    val shown = levels.map { animateFloatAsState(it.toFloat(), tween(160), label = "curve-band").value }

    Column(modifier) {
        // Gain read-outs
        Row(Modifier.fillMaxWidth()) {
            Text("dB", Modifier.width(ScaleWidth), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Start)
            levels.forEach { level -> Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { GainReadout(level, enabled) } }
        }
        Box(Modifier.fillMaxWidth().height(PanelHeight)) {
            Canvas(Modifier.fillMaxSize()) {
                val scaleW = ScaleWidth.toPx(); val pad = FaderPad.toPx(); val h = size.height
                val colW = (size.width - scaleW) / n
                fun yOf(l: Float) = pad + (1f - FaderMath.fractionFromLevel(l, minMb, maxMb)) * (h - 2 * pad)

                grid.forEach { g ->
                    val y = yOf(g.toFloat())
                    drawLine(
                        if (g == 0) zeroLine else guide, Offset(scaleW, y), Offset(size.width, y), strokeWidth = if (g == 0) 2f else 1f,
                        pathEffect = if (g == 0) null else PathEffect.dashPathEffect(floatArrayOf(8f, 10f)),
                    )
                    val label = measurer.measure(FaderMath.formatScale(g), scaleStyle)
                    drawText(label, topLeft = Offset(scaleW - label.size.width - 8.dp.toPx(), y - label.size.height / 2f))
                }

                if (n >= 2) {
                    fun xOf(i: Int) = scaleW + (i + 0.5f) * colW
                    val curve = Path().apply {
                        moveTo(xOf(0), yOf(shown[0]))
                        for (i in 1 until n) {
                            val mid = (xOf(i - 1) + xOf(i)) / 2f
                            cubicTo(mid, yOf(shown[i - 1]), mid, yOf(shown[i]), xOf(i), yOf(shown[i]))
                        }
                    }
                    val fill = Path().apply { addPath(curve); lineTo(xOf(n - 1), h - pad); lineTo(xOf(0), h - pad); close() }
                    val on = if (enabled) 1f else 0.35f
                    drawPath(fill, Brush.verticalGradient(listOf(curveColor.copy(alpha = 0.20f * on), Color.Transparent)))
                    drawPath(curve, curveColor.copy(alpha = on), style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
                }
            }
            Row(Modifier.fillMaxSize().padding(start = ScaleWidth)) {
                levels.forEachIndexed { i, level ->
                    BandFader(
                        label = EqMath.formatFrequency(freqsHz.getOrElse(i) { 0 }), level = level, minMb = minMb, maxMb = maxMb, enabled = enabled,
                        onChange = { onBand(i, it) }, modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        // Frequency labels (tap = reset band)
        Row(Modifier.fillMaxWidth().padding(start = ScaleWidth, top = 6.dp)) {
            freqsHz.forEachIndexed { i, hz ->
                Box(Modifier.weight(1f).clickable(enabled = enabled && levels.getOrElse(i) { 0 } != 0) { onBand(i, 0) }.padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
                    Text(EqMath.formatFrequency(hz), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                }
            }
        }
        Text(
            if (enabled) "Drag a fader · tap a frequency to reset it" else "Equalizer is off — switch it on to adjust the bands",
            Modifier.padding(start = ScaleWidth, top = 4.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun GainReadout(level: Int, enabled: Boolean) {
    val color by animateColorAsState(
        when {
            !enabled || level == 0 -> MaterialTheme.colorScheme.onSurfaceVariant
            level > 0 -> MaterialTheme.colorScheme.secondary
            else -> MaterialTheme.colorScheme.tertiary
        },
        tween(200), label = "readout",
    )
    AnimatedContent(FaderMath.formatShort(level), transitionSpec = { fadeIn(tween(RxMotion.Short)) togetherWith fadeOut(tween(RxMotion.Short)) }, label = "gain") {
        Text(it, style = MaterialTheme.typography.labelLarge, color = color, maxLines = 1)
    }
}

/** One vertical fader: groove, fill growing from 0 dB, mixer-style knob that lifts while held. */
@Composable
private fun BandFader(label: String, level: Int, minMb: Int, maxMb: Int, enabled: Boolean, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    val haptic = LocalHapticFeedback.current
    val currentLevel by rememberUpdatedState(level)
    val onChangeState by rememberUpdatedState(onChange)
    var dragging by remember { mutableStateOf(false) }
    val shown by animateFloatAsState(level.toFloat(), if (dragging) snap() else tween(200), label = "fader")
    val lift by animateFloatAsState(if (dragging) 1f else 0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "lift")
    val up = MaterialTheme.colorScheme.secondary
    val down = MaterialTheme.colorScheme.tertiary
    val groove = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    val knob = MaterialTheme.colorScheme.surface
    val knobStroke = MaterialTheme.colorScheme.outline

    Box(
        modifier.fillMaxHeight().alpha(if (enabled) 1f else 0.4f)
            .pointerInput(enabled, minMb, maxMb) {
                if (!enabled) return@pointerInput
                val pad = FaderPad.toPx()
                awaitEachGesture {
                    val first = awaitFirstDown(requireUnconsumed = false)
                    first.consume()
                    dragging = true
                    fun apply(y: Float) {
                        val v = FaderMath.levelFromFraction(FaderMath.fractionFromY(y, size.height.toFloat(), pad), minMb, maxMb)
                        if (v != currentLevel) {
                            if ((v == 0) || v == minMb || v == maxMb) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onChangeState(v)
                        }
                    }
                    apply(first.position.y)
                    do {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == first.id }
                        if (change != null && change.pressed) { apply(change.position.y); change.consume() }
                    } while (event.changes.any { it.pressed })
                    dragging = false
                }
            }
            .semantics {
                contentDescription = "$label band"
                stateDescription = EqMath.formatGain(level)
                progressBarRangeInfo = ProgressBarRangeInfo(level.toFloat(), minMb.toFloat()..maxMb.toFloat(), ((maxMb - minMb) / FaderMath.STEP_MB) - 1)
                setProgress { target ->
                    onChangeState(FaderMath.levelFromFraction(FaderMath.fractionFromLevel(target, minMb, maxMb), minMb, maxMb)); true
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height; val pad = FaderPad.toPx(); val cx = w / 2f
            fun yOf(l: Float) = pad + (1f - FaderMath.fractionFromLevel(l, minMb, maxMb)) * (h - 2 * pad)
            val grooveW = 8.dp.toPx()
            val r = CornerRadius(grooveW / 2f)
            drawRoundRect(groove, Offset(cx - grooveW / 2f, pad), Size(grooveW, h - 2 * pad), r)

            val zy = yOf(0f); val ky = yOf(shown)
            if (abs(ky - zy) > 0.5f) {
                val top = min(zy, ky); val bottom = max(zy, ky)
                val c = if (shown >= 0f) up else down
                val colors = if (shown >= 0f) listOf(c, c.copy(alpha = 0.40f)) else listOf(c.copy(alpha = 0.40f), c)
                drawRoundRect(Brush.verticalGradient(colors, startY = top, endY = bottom), Offset(cx - grooveW / 2f, top), Size(grooveW, bottom - top), r)
            }

            val kw = min(34.dp.toPx(), w - 4.dp.toPx()) * (1f + 0.08f * lift)
            val kh = 24.dp.toPx() * (1f + 0.08f * lift)
            val tl = Offset(cx - kw / 2f, ky - kh / 2f)
            val radius = CornerRadius(8.dp.toPx())
            if (lift > 0.01f) drawRoundRect(up.copy(alpha = 0.22f * lift), Offset(tl.x - 6.dp.toPx(), tl.y - 6.dp.toPx()), Size(kw + 12.dp.toPx(), kh + 12.dp.toPx()), CornerRadius(14.dp.toPx()))
            drawRoundRect(Color.Black.copy(alpha = 0.16f), Offset(tl.x, tl.y + 2.dp.toPx()), Size(kw, kh), radius)
            drawRoundRect(knob, tl, Size(kw, kh), radius)
            drawRoundRect(if (dragging) up else knobStroke, tl, Size(kw, kh), radius, style = Stroke(1.5.dp.toPx()))
            for (i in -1..1) {
                val gy = ky + i * 4.dp.toPx()
                drawLine(knobStroke.copy(alpha = 0.8f), Offset(cx - kw * 0.25f, gy), Offset(cx + kw * 0.25f, gy), 1.5.dp.toPx(), StrokeCap.Round)
            }
        }
    }
}
