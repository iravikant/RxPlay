package com.rxplay.app.feature.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import com.rxplay.app.core.designsystem.LocalRxDark
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import com.rxplay.app.core.designsystem.Artwork
import com.rxplay.app.core.designsystem.BlurredArtwork
import com.rxplay.app.core.designsystem.Charcoal
import com.rxplay.app.core.designsystem.RxGradients
import com.rxplay.app.core.designsystem.WarmAmber
import com.rxplay.app.playback.PlaybackUiState
import kotlinx.coroutines.flow.Flow

private val MiniShape = RoundedCornerShape(24.dp)

/** Mini player: warm gradient base + blurred artwork + legibility scrim; content is white on top. */
@Composable
fun MiniPlayer(vm: PlayerViewModel, onExpand: () -> Unit, modifier: Modifier = Modifier, sharedArt: Modifier = Modifier) {
    val s by vm.state.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    Box(
        modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
            .shadow(10.dp, MiniShape, clip = false).clip(MiniShape).clickable(onClick = onExpand),
    ) {
        Box(Modifier.matchParentSize().background(Brush.linearGradient(listOf(Charcoal, Color(0xFF6B4A2A), WarmAmber))))
        BlurredArtwork(s.artworkUri, Modifier.matchParentSize().alpha(0.9f), blurRadius = 24.dp)
        Box(Modifier.matchParentSize().background(Brush.horizontalGradient(listOf(Charcoal.copy(alpha = 0.78f), Charcoal.copy(alpha = 0.50f)))))

        CompositionLocalProvider(LocalContentColor provides Color.White) {
            Column {
                Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    // The wrapper (not the cross-fading artwork) carries the shared-element key, so there is exactly one match.
                    Box(sharedArt.size(48.dp)) { Crossfade(s.mediaId, label = "mini-art") { Artwork(s.artworkUri, Modifier.fillMaxSize(), corner = 14.dp) } }
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(s.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(s.artist, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.72f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); vm.togglePlayPause() }) {
                        PlayPauseIcon(s.isPlaying, s.isBuffering)
                    }
                    IconButton(onClick = vm::next) { Icon(Icons.Rounded.SkipNext, "Next") }
                    IconButton(onClick = vm::stop) { Icon(Icons.Rounded.Stop, "Stop playback") }
                }
                MiniProgress(vm.position, s.durationMs)
            }
        }
    }
}

@Composable
private fun MiniProgress(position: Flow<Long>, duration: Long) {
    val pos by position.collectAsStateWithLifecycle(0L)
    val target = SeekMath.fractionOf(pos, duration)
    val progress by animateFloatAsState(target, tween(450), label = "mini-progress")
    LinearProgressIndicator(
        progress = { progress }, modifier = Modifier.fillMaxWidth().height(3.dp),
        color = WarmAmber, trackColor = Color.White.copy(alpha = 0.14f),
    )
}

@Composable
private fun PlayPauseIcon(isPlaying: Boolean, buffering: Boolean) {
    if (buffering && !isPlaying) {
        CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = WarmAmber)
        return
    }
    AnimatedContent(
        targetState = isPlaying, label = "play-pause",
        transitionSpec = { (scaleIn(tween(180)) + fadeIn(tween(180))) togetherWith (scaleOut(tween(120)) + fadeOut(tween(120))) },
    ) { playing ->
        Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (playing) "Pause" else "Play")
    }
}

@Composable
fun FullPlayerScreen(vm: PlayerViewModel, onCollapse: () -> Unit, sharedArt: Modifier = Modifier) {
    val s by vm.state.collectAsStateWithLifecycle()
    val dark = LocalRxDark.current
    val artScale = animateFloatAsState(if (s.isPlaying) 1f else 0.92f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow), label = "art-scale")

    // Swipe down anywhere to minimize into the mini player. Drag state is a plain float read only in
    // layout/draw lambdas, so dragging never recomposes the screen.
    var drag by remember { mutableFloatStateOf(0f) }
    val thresholdPx = with(LocalDensity.current) { 140.dp.toPx() }
    val dragState = rememberDraggableState { delta -> drag = (drag + delta).coerceAtLeast(0f) }

    BoxWithConstraints(
        Modifier.fillMaxSize()
            .offset { IntOffset(0, drag.roundToInt()) }
            .graphicsLayer { alpha = 1f - (drag / (thresholdPx * 6f)).coerceIn(0f, 0.4f) }
            .draggable(
                state = dragState, orientation = Orientation.Vertical,
                onDragStopped = { velocity ->
                    if (drag > thresholdPx || velocity > 1800f) onCollapse()
                    else animate(drag, 0f, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) { v, _ -> drag = v }
                },
            )
            .background(RxGradients.player(dark)),
    ) {
        // Screen-size adaptation: landscape/tablet → two panes; short phones → smaller controls.
        val landscape = maxWidth > maxHeight
        val compact = maxHeight < 640.dp || landscape
        val stopAndCollapse = { vm.stop(); onCollapse() }

        BlurredArtwork(s.artworkUri, Modifier.fillMaxSize().alpha(0.55f), blurRadius = 48.dp)
        // Warm gradient over the blurred art keeps text legible for any cover.
        Box(Modifier.fillMaxSize().background(RxGradients.player(dark), alpha = 0.78f))

        Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onCollapse) { Icon(Icons.Rounded.KeyboardArrowDown, "Collapse player", Modifier.size(32.dp)) }
                Spacer(Modifier.weight(1f))
                PlayerTopActions(vm)
            }

            if (landscape) {
                Row(Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(32.dp), verticalAlignment = Alignment.CenterVertically) {
                    ArtworkArea(s, { artScale.value }, Modifier.weight(1f).fillMaxHeight(), sharedArt)
                    Column(Modifier.weight(1f).fillMaxHeight().widthIn(max = 520.dp), verticalArrangement = Arrangement.Center) {
                        // Speed · favorite · stop sit between the artwork and the track name.
                        PlayerQuickActions(vm, s.mediaId, s.speed, onStop = stopAndCollapse)
                        Spacer(Modifier.height(12.dp))
                        TrackInfo(s, vm)
                        Spacer(Modifier.height(8.dp))
                        RxSeekBar(vm.position, s.durationMs, mediaKey = s.mediaId, onSeek = vm::seekTo)
                        TransportControls(s, vm, compact = true)
                    }
                }
            } else {
                // Artwork takes whatever space is left; actions, info, seek bar and controls are pinned below it.
                ArtworkArea(s, { artScale.value }, Modifier.weight(1f).fillMaxWidth().padding(vertical = 8.dp), sharedArt)
                Spacer(Modifier.height(if (compact) 4.dp else 8.dp))
                PlayerQuickActions(vm, s.mediaId, s.speed, onStop = stopAndCollapse)
                Spacer(Modifier.height(if (compact) 8.dp else 16.dp))
                Column(Modifier.fillMaxWidth().widthIn(max = 560.dp)) {
                    TrackInfo(s, vm)
                    Spacer(Modifier.height(if (compact) 4.dp else 12.dp))
                    RxSeekBar(vm.position, s.durationMs, mediaKey = s.mediaId, onSeek = vm::seekTo)
                    Spacer(Modifier.height(if (compact) 0.dp else 8.dp))
                    TransportControls(s, vm, compact)
                }
            }
            // Lift the control block off the bottom edge: fixed breathing room + a share of the free space.
            if (!landscape) Spacer(Modifier.weight(0.16f))
            Spacer(Modifier.height(if (compact) 24.dp else 40.dp))
        }
    }
}

/** Square artwork that fills the available area (never overflowing it) and is hidden if there is no sensible room. */
@Composable
private fun ArtworkArea(s: PlaybackUiState, scale: () -> Float, modifier: Modifier, sharedArt: Modifier = Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val side = minOf(maxWidth, maxHeight) - 8.dp // leave room for the shadow
        if (side >= 96.dp) {
            AnimatedContent(
                targetState = s.mediaId to s.artworkUri, label = "art",
                transitionSpec = { fadeIn(tween(350)) togetherWith fadeOut(tween(250)) },
                modifier = sharedArt.size(side).graphicsLayer { scaleX = scale(); scaleY = scale() },
            ) { (_, art) ->
                Artwork(art, Modifier.fillMaxSize().shadow(24.dp, RoundedCornerShape(32.dp)), corner = 32.dp)
            }
        }
    }
}

@Composable
private fun TrackInfo(s: PlaybackUiState, vm: PlayerViewModel) {
    Column(Modifier.fillMaxWidth()) {
        Text(s.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(s.artist, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (s.error != null) {
            Text(s.error!!, color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp).clickable { vm.clearError() })
        }
    }
}

@Composable
private fun TransportControls(s: PlaybackUiState, vm: PlayerViewModel, compact: Boolean) {
    val haptic = LocalHapticFeedback.current
    val playSize = if (compact) 64.dp else 76.dp
    val skipBtn = if (compact) 52.dp else 56.dp
    val skipIcon = if (compact) 32.dp else 36.dp
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        val shuffleTint by animateColorAsState(if (s.shuffle) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant, label = "shuffle")
        IconButton(onClick = vm::toggleShuffle) { Icon(Icons.Rounded.Shuffle, if (s.shuffle) "Shuffle on" else "Shuffle off", tint = shuffleTint) }
        IconButton(onClick = vm::previous, Modifier.size(skipBtn)) { Icon(Icons.Rounded.SkipPrevious, "Previous", Modifier.size(skipIcon)) }
        Box(
            Modifier.size(playSize).shadow(10.dp, CircleShape).clip(CircleShape).background(RxGradients.accent)
                .clickable { haptic.performHapticFeedback(HapticFeedbackType.LongPress); vm.togglePlayPause() },
            contentAlignment = Alignment.Center,
        ) {
            if (s.isBuffering && !s.isPlaying) CircularProgressIndicator(Modifier.size(playSize * 0.4f), strokeWidth = 2.5.dp, color = Color.White)
            else AnimatedContent(s.isPlaying, label = "big-play") { playing ->
                Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (playing) "Pause" else "Play", tint = Color.White, modifier = Modifier.size(playSize * 0.52f))
            }
        }
        IconButton(onClick = vm::next, Modifier.size(skipBtn)) { Icon(Icons.Rounded.SkipNext, "Next", Modifier.size(skipIcon)) }
        val repeatTint by animateColorAsState(if (s.repeatMode != Player.REPEAT_MODE_OFF) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant, label = "repeat")
        IconButton(onClick = vm::cycleRepeat) {
            Icon(if (s.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat, "Repeat", tint = repeatTint)
        }
    }
}