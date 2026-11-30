package com.rxplay.app.core.designsystem

import android.provider.Settings
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.animation.core.LinearEasing
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * RxPlay motion system: one set of durations/easings so every transition feels related.
 * Material "emphasized" curves: slow settle on enter, quick exit.
 */
object RxMotion {
    const val Short = 160
    const val Medium = 300
    const val Long = 450
    val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
}

/** True when the user turned system animations off ("Remove animations" / animator scale 0). */
@Composable
fun rememberRxReduceMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember {
        runCatching { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false)
    }
}

// ───────────────────────── Transitions (use with AnimatedContent) ─────────────────────────

/** Bottom-tab switch: shared-axis X. New page glides in from the direction of travel while the old one fades out. */
fun rxTabTransition(forward: Boolean, reduce: Boolean): ContentTransform {
    if (reduce) return fadeIn(snap()) togetherWith fadeOut(snap())
    val dir = if (forward) 1 else -1
    return (slideInHorizontally(tween(RxMotion.Long, easing = RxMotion.Emphasized)) { (it * 0.10f).toInt() * dir } +
            fadeIn(tween(RxMotion.Medium, delayMillis = 70))) togetherWith
            (slideOutHorizontally(tween(RxMotion.Medium, easing = RxMotion.EmphasizedAccelerate)) { -(it * 0.06f).toInt() * dir } +
                    fadeOut(tween(RxMotion.Short)))
}

/** Drill-in / back (list ⇄ detail): bigger shared-axis X so the hierarchy is obvious. */
fun rxDrillTransition(forward: Boolean, reduce: Boolean): ContentTransform {
    if (reduce) return fadeIn(snap()) togetherWith fadeOut(snap())
    val dir = if (forward) 1 else -1
    return (slideInHorizontally(tween(RxMotion.Long, easing = RxMotion.Emphasized)) { (it * 0.25f).toInt() * dir } +
            fadeIn(tween(RxMotion.Medium, delayMillis = 60))) togetherWith
            (slideOutHorizontally(tween(RxMotion.Medium, easing = RxMotion.EmphasizedAccelerate)) { -(it * 0.18f).toInt() * dir } +
                    fadeOut(tween(RxMotion.Short)))
}

/** Switching between sibling sections (chips): outgoing fades first, incoming fades + gently scales up. */
fun rxFadeThrough(reduce: Boolean): ContentTransform {
    if (reduce) return fadeIn(snap()) togetherWith fadeOut(snap())
    return (fadeIn(tween(220, delayMillis = 90)) + scaleIn(tween(220, delayMillis = 90), initialScale = 0.96f)) togetherWith
            fadeOut(tween(90))
}

/** Swapping a bar in place (search ⇄ selection bar): vertical nudge + fade, size animates smoothly. */
fun rxSwapTransition(reduce: Boolean): ContentTransform {
    if (reduce) return fadeIn(snap()) togetherWith fadeOut(snap())
    // `using` only exists inside a transitionSpec scope, so the size behaviour is set via the constructor instead.
    return ContentTransform(
        targetContentEnter = slideInVertically(tween(RxMotion.Medium, easing = RxMotion.Emphasized)) { -it / 3 } + fadeIn(tween(RxMotion.Medium, delayMillis = 60)),
        initialContentExit = slideOutVertically(tween(RxMotion.Short)) { -it / 3 } + fadeOut(tween(RxMotion.Short)),
        sizeTransform = SizeTransform(clip = false),
    )
}

// ───────────────────────── Modifiers ─────────────────────────

/**
 * Entrance: fades and rises into place with a per-index delay (max 8 steps), so stacked blocks cascade in.
 * Reads the animation only inside graphicsLayer, so it never recomposes. Skipped when animations are off.
 */
fun Modifier.rxStaggerIn(index: Int, enabled: Boolean = true): Modifier = composed {
    val reduce = rememberRxReduceMotion()
    val progress = remember { Animatable(if (enabled && !reduce) 0f else 1f) }
    val shiftPx = with(LocalDensity.current) { 22.dp.toPx() }
    LaunchedEffect(Unit) {
        if (progress.value < 1f) {
            delay(index.coerceIn(0, 8) * 55L)
            progress.animateTo(1f, tween(RxMotion.Long, easing = RxMotion.Emphasized))
        }
    }
    graphicsLayer { alpha = progress.value; translationY = (1f - progress.value) * shiftPx }
}

/**
 * Tactile card/button: springs down to [pressedScale] while pressed, then back with a small overshoot.
 * Replaces `.clip(shape).clickable(...)` (ripple stays clipped to [shape]).
 */
fun Modifier.rxPressable(shape: Shape, onClick: () -> Unit, enabled: Boolean = true, pressedScale: Float = 0.97f, clipToShape: Boolean = true): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) pressedScale else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium), label = "press-scale",
    )
    // clipToShape=false keeps shadows/rings that draw outside the bounds (no ripple then, just the press-scale).
    graphicsLayer { scaleX = scale; scaleY = scale }
        .then(if (clipToShape) Modifier.clip(shape) else Modifier)
        .clickable(interactionSource = source, indication = if (clipToShape) LocalIndication.current else null, enabled = enabled, onClick = onClick)
}

// ───────────────────────── Loading skeleton ─────────────────────────

/** Shimmering placeholder rows (one animated alpha, no per-frame layout). Replaces spinners on list screens. */
@Composable
fun RxSkeletonList(modifier: Modifier = Modifier, rows: Int = 9) {
    val alpha by rememberInfiniteTransition(label = "skeleton").animateFloat(
        0.35f, 0.85f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "skeleton-alpha",
    )
    val block = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    Column(modifier.fillMaxWidth().alpha(alpha).padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp)) {
        repeat(rows) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)).background(block))
                Column(Modifier.padding(start = 14.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.fillMaxWidth(0.55f).height(12.dp).clip(RoundedCornerShape(6.dp)).background(block))
                    Box(Modifier.fillMaxWidth(0.35f).height(10.dp).clip(RoundedCornerShape(6.dp)).background(block))
                }
            }
        }
    }
}

// ───────────────────────── Cards, glow, living gradient ─────────────────────────

/** Press-scale only (no clip, no click handling). Pair with `Surface(onClick, interactionSource = source)`. */
fun Modifier.rxPressScale(source: InteractionSource, pressedScale: Float = 0.97f): Modifier = composed {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) pressedScale else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium), label = "card-press",
    )
    graphicsLayer { scaleX = scale; scaleY = scale }
}

/**
 * Clickable card that springs on press and keeps its drop shadow and shape-clipped ripple
 * (the old `.clip().clickable()` trick trimmed shadows).
 */
@Composable
fun RxCard(
    onClick: () -> Unit, modifier: Modifier = Modifier, shape: Shape = RoundedCornerShape(24.dp),
    color: Color = MaterialTheme.colorScheme.surface, shadowElevation: Dp = 1.dp, border: BorderStroke? = null,
    content: @Composable () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick, modifier = modifier.rxPressScale(source), shape = shape, color = color,
        shadowElevation = shadowElevation, border = border, interactionSource = source, content = content,
    )
}

/**
 * Soft radial light in a corner. Unlike hard-edged decorative circles it fades to nothing, so it adds depth
 * without ever looking like a shape sitting on top of the text.
 */
fun Modifier.rxGlow(color: Color = Color.White, alpha: Float = 0.14f, anchorX: Float = 1f, anchorY: Float = 0f, radius: Dp = 200.dp): Modifier = drawBehind {
    val r = radius.toPx()
    val c = Offset(size.width * anchorX, size.height * anchorY)
    drawCircle(Brush.radialGradient(listOf(color.copy(alpha = alpha), Color.Transparent), center = c, radius = r), radius = r, center = c)
}

private val HeroStart = Color(0xFF343638) // Charcoal
private val HeroEnd = Color(0xFFD99A58)   // Warm amber

/** Slowly drifting Charcoal → Amber gradient. Read only in the draw phase (no recomposition); static when animations are off. */
fun Modifier.rxAnimatedGradient(start: Color = HeroStart, end: Color = HeroEnd, durationMillis: Int = 9000): Modifier = composed {
    val reduce = rememberRxReduceMotion()
    val shift by rememberInfiniteTransition(label = "hero-gradient").animateFloat(
        0f, 1f, infiniteRepeatable(tween(durationMillis, easing = LinearEasing), RepeatMode.Reverse), label = "hero-shift",
    )
    drawBehind {
        val p = if (reduce) 0.5f else shift
        drawRect(Brush.linearGradient(listOf(start, end), Offset(size.width * p * 0.5f, 0f), Offset(size.width * (0.55f + p * 0.45f), size.height)))
    }
}

/** Small elements (day dots, chips) spring up from 60% with a staggered delay. */
fun Modifier.rxPopIn(index: Int): Modifier = composed {
    val reduce = rememberRxReduceMotion()
    val p = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (p.value < 1f) { delay(120L + index.coerceIn(0, 10) * 35L); p.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow)) }
    }
    graphicsLayer { val s = 0.6f + 0.4f * p.value; scaleX = s; scaleY = s; alpha = p.value.coerceIn(0f, 1f) }
}