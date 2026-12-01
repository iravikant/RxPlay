package com.rxplay.app.feature.player

import android.app.Activity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.TextButton
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.core.view.WindowCompat
import androidx.compose.ui.text.style.TextAlign
import com.rxplay.app.core.designsystem.Ember
import com.rxplay.app.core.designsystem.EmberDeep
import com.rxplay.app.core.designsystem.EmberGlow
import com.rxplay.app.core.designsystem.EmberGradients
import com.rxplay.app.core.designsystem.Night0
import com.rxplay.app.core.designsystem.NightPanel
import com.rxplay.app.core.designsystem.emberAmbient
import com.rxplay.app.core.designsystem.rememberRxReduceMotion
import com.rxplay.app.core.designsystem.rxFadeThrough
import com.rxplay.app.core.designsystem.rxPressable
import com.rxplay.app.core.util.formatDuration
import com.rxplay.app.domain.Track
import com.rxplay.app.domain.TrackInfo
import androidx.compose.ui.graphics.drawscope.Stroke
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
import androidx.compose.foundation.layout.width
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

private enum class PlayerPage(val label: String) { NowPlaying("Now Playing"), Queue("Queue") }

private val White70 = Color.White.copy(alpha = 0.70f)
private val Hairline = Color.White.copy(alpha = 0.12f)

/**
 * Full-screen player, "Ember" style: always dark (like most music apps) with an orange accent, album art with a
 * vinyl peeking out, waveform seek bar, glowing play button, and a row of tools. [sharedArt] keeps the shared-element
 * hop from the mini player working.
 */
@Composable
fun FullPlayerScreen(vm: PlayerViewModel, onCollapse: () -> Unit, sharedArt: Modifier = Modifier) {
    val s by vm.state.collectAsStateWithLifecycle()
    val track by vm.currentTrack.collectAsStateWithLifecycle()
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    val sleepRemaining by vm.sleepRemaining.collectAsStateWithLifecycle()
    val reduce = rememberRxReduceMotion()
    var page by rememberSaveable { mutableStateOf(PlayerPage.NowPlaying) }
    var showSleep by remember { mutableStateOf(false) }
    val isFav = s.mediaId?.toLongOrNull()?.let { it in favs } == true
    val stopAndCollapse = { vm.stop(); onCollapse() }

    // The player is dark in both themes, so the status/navigation bar icons must be light while it is open.
    val view = LocalView.current
    DisposableEffect(view) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val oldStatus = controller?.isAppearanceLightStatusBars
        val oldNav = controller?.isAppearanceLightNavigationBars
        controller?.isAppearanceLightStatusBars = false
        controller?.isAppearanceLightNavigationBars = false
        onDispose {
            if (oldStatus != null) controller.isAppearanceLightStatusBars = oldStatus
            if (oldNav != null) controller.isAppearanceLightNavigationBars = oldNav
        }
    }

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
            .background(EmberGradients.backdrop),
    ) {
        val landscape = maxWidth > maxHeight
        val compact = maxHeight < 700.dp || landscape

        BlurredArtwork(s.artworkUri, Modifier.fillMaxSize().alpha(0.18f), blurRadius = 56.dp)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Night0.copy(alpha = 0.35f), Night0.copy(alpha = 0.85f)))))
        Box(Modifier.fillMaxSize().emberAmbient())

        CompositionLocalProvider(LocalContentColor provides Color.White) {
            Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 20.dp)) {
                PlayerTopBar(page, onPage = { page = it }, onCollapse = onCollapse, onStop = stopAndCollapse, onSleep = { showSleep = true })
                AnimatedContent(
                    targetState = page, modifier = Modifier.weight(1f).fillMaxWidth(), label = "player-page",
                    transitionSpec = { rxFadeThrough(reduce) },
                ) { p ->
                    when (p) {
                        PlayerPage.NowPlaying -> NowPlayingPane(
                            s, track, isFav, sleepRemaining, vm, landscape, compact, sharedArt,
                            onQueue = { page = PlayerPage.Queue }, onSleep = { showSleep = true }, onStop = stopAndCollapse,
                        )
                        PlayerPage.Queue -> InlineQueue(vm)
                    }
                }
            }
        }
    }
    if (showSleep) PlayerSleepDialog(vm) { showSleep = false }
}

@Composable
private fun PlayerTopBar(page: PlayerPage, onPage: (PlayerPage) -> Unit, onCollapse: () -> Unit, onStop: () -> Unit, onSleep: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onCollapse) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Collapse player") }
        Spacer(Modifier.weight(1f))
        // Segmented pill: the selected page glows orange.
        Row(
            Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.07f)).border(1.dp, Hairline, CircleShape).padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            PlayerPage.entries.forEach { p ->
                val selected = p == page
                val bg by animateColorAsState(if (selected) Ember.copy(alpha = 0.22f) else Color.Transparent, label = "tab-bg")
                val fg by animateColorAsState(if (selected) EmberGlow else White70, label = "tab-fg")
                Text(
                    p.label, style = MaterialTheme.typography.labelLarge, color = fg,
                    modifier = Modifier.clip(CircleShape).background(bg).then(if (selected) Modifier.border(1.dp, Ember.copy(alpha = 0.8f), CircleShape) else Modifier)
                        .clickable(role = Role.Tab) { onPage(p) }.padding(horizontal = 18.dp, vertical = 9.dp),
                )
            }
        }
        Spacer(Modifier.weight(1f))
        Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "More options") }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Sleep timer") }, leadingIcon = { Icon(Icons.Rounded.Bedtime, null) }, onClick = { menu = false; onSleep() })
                DropdownMenuItem(text = { Text("Stop playback") }, leadingIcon = { Icon(Icons.Rounded.Stop, null) }, onClick = { menu = false; onStop() })
            }
        }
    }
}

@Composable
private fun NowPlayingPane(
    s: PlaybackUiState, track: Track?, isFav: Boolean, sleepRemaining: Long?, vm: PlayerViewModel,
    landscape: Boolean, compact: Boolean, sharedArt: Modifier,
    onQueue: () -> Unit, onSleep: () -> Unit, onStop: () -> Unit,
) {
    val seed = s.mediaId?.toLongOrNull() ?: (s.mediaId?.hashCode()?.toLong() ?: 0L)
    if (landscape) {
        Row(Modifier.fillMaxSize().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.CenterVertically) {
            ArtworkWithVinyl(s, isFav, vm::toggleFavorite, sharedArt, Modifier.weight(1f).fillMaxHeight())
            Column(Modifier.weight(1f).fillMaxHeight().widthIn(max = 520.dp), verticalArrangement = Arrangement.Center) {
                TitleBlock(s, track, vm)
                RxSeekBar(vm.position, s.durationMs, s.mediaId, vm::seekTo, waveformSeed = seed, accent = Ember, labelColor = White70)
                TransportRow(s, vm, compact = true)
                Spacer(Modifier.height(8.dp))
                ToolTiles(s, sleepRemaining, vm, onQueue, onSleep, onStop, compact = true)
            }
        }
    } else {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            // The artwork takes whatever height is left, so every control below stays on screen on small phones.
            ArtworkWithVinyl(s, isFav, vm::toggleFavorite, sharedArt, Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp, bottom = 4.dp))
            Column(Modifier.fillMaxWidth().widthIn(max = 560.dp)) {
                TitleBlock(s, track, vm)
                Spacer(Modifier.height(if (compact) 0.dp else 6.dp))
                RxSeekBar(vm.position, s.durationMs, s.mediaId, vm::seekTo, waveformSeed = seed, accent = Ember, labelColor = White70)
                TransportRow(s, vm, compact)
                Spacer(Modifier.height(if (compact) 12.dp else 20.dp))
                ToolTiles(s, sleepRemaining, vm, onQueue, onSleep, onStop, compact)
            }
            Spacer(Modifier.height(if (compact) 8.dp else 16.dp))
        }
    }
}

/** Square cover with a glowing orange edge, a record peeking out behind it, and a heart badge on the corner. */
@Composable
private fun ArtworkWithVinyl(s: PlaybackUiState, isFav: Boolean, onFavorite: () -> Unit, sharedArt: Modifier, modifier: Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        // The cover is ~78% of the width at most, leaving room for the record on the right.
        val side = minOf(maxWidth * 0.78f, maxHeight - 12.dp)
        if (side < 96.dp) return@BoxWithConstraints
        val shape = RoundedCornerShape(30.dp)
        val spin = remember { Animatable(0f) }
        LaunchedEffect(s.isPlaying) { while (s.isPlaying) spin.animateTo(spin.value + 360f, tween(16_000, easing = LinearEasing)) }
        val artScale by animateFloatAsState(if (s.isPlaying) 1f else 0.94f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow), label = "art-scale")

        Box(Modifier.width(side * 1.2f).height(side).graphicsLayer { scaleX = artScale; scaleY = artScale }) {
            Vinyl(Modifier.align(Alignment.CenterEnd).size(side * 0.94f).graphicsLayer { rotationZ = spin.value % 360f })
            Box(
                sharedArt.align(Alignment.CenterStart).size(side)
                    .shadow(26.dp, shape, ambientColor = Ember, spotColor = Ember)
                    .border(1.5.dp, EmberGradients.border, shape).clip(shape).background(NightPanel),
            ) {
                AnimatedContent(s.mediaId to s.artworkUri, Modifier.fillMaxSize(), label = "art", transitionSpec = { fadeIn(tween(350)) togetherWith fadeOut(tween(250)) }) { (_, art) ->
                    Artwork(art, Modifier.fillMaxSize(), corner = 0.dp)
                }
            }
            // Favorite badge overlapping the bottom-right corner of the cover.
            Box(
                Modifier.align(Alignment.BottomStart).offset(x = side - 34.dp, y = 10.dp).size(46.dp)
                    .shadow(8.dp, CircleShape).clip(CircleShape).background(NightPanel).border(1.5.dp, EmberGradients.border, CircleShape)
                    .clickable(role = Role.Button, onClickLabel = if (isFav) "Remove from favorites" else "Add to favorites", onClick = onFavorite),
                contentAlignment = Alignment.Center,
            ) {
                Icon(if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, null, Modifier.size(24.dp), tint = if (isFav) Color(0xFFFF3B5C) else Color.White)
            }
        }
    }
}

/** A drawn record: dark disc, faint grooves, a sheen and an orange label. Rotated by the caller while playing. */
@Composable
private fun Vinyl(modifier: Modifier) {
    Canvas(modifier) {
        val r = size.minDimension / 2
        val c = center
        drawCircle(Color(0xFF0E0E10), r, c)
        var g = 0.34f
        while (g < 0.98f) { drawCircle(Color.White.copy(alpha = 0.045f), r * g, c, style = Stroke(width = 1.dp.toPx())); g += 0.045f }
        drawCircle(Brush.sweepGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.10f), Color.Transparent, Color.White.copy(alpha = 0.07f), Color.Transparent), c), r, c)
        drawCircle(Brush.linearGradient(listOf(EmberGlow, EmberDeep)), r * 0.30f, c)
        drawCircle(Night0, r * 0.045f, c)
        drawCircle(Color.White.copy(alpha = 0.18f), r, c, style = Stroke(width = 1.dp.toPx()))
    }
}

@Composable
private fun TitleBlock(s: PlaybackUiState, track: Track?, vm: PlayerViewModel) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(s.title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = Color.White, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(s.artist, style = MaterialTheme.typography.bodyLarge, color = White70, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
        // Format / bitrate / length chips. Bitrate is the file's average (size ÷ length), so it carries a "~".
        val format = track?.let {
            val br = TrackInfo.approxBitrateKbps(it.sizeBytes, it.durationMs)
            TrackInfo.formatLabel(it.mimeType) + (br?.let { b -> " · ~$b kbps" } ?: "")
        }
        if (format != null || s.durationMs > 0) {
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (format != null) InfoChip(Icons.Rounded.GraphicEq, format)
                if (s.durationMs > 0) InfoChip(Icons.Rounded.MusicNote, formatDuration(s.durationMs))
            }
        }
        if (s.error != null) {
            Text(s.error!!, color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp).clickable { vm.clearError() })
        }
    }
}

@Composable
private fun InfoChip(icon: ImageVector, text: String) {
    Row(
        Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.06f)).border(1.dp, Hairline, CircleShape).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(15.dp), tint = Ember)
        Text(text, Modifier.padding(start = 6.dp), style = MaterialTheme.typography.labelMedium, color = Color.White)
    }
}

@Composable
private fun TransportRow(s: PlaybackUiState, vm: PlayerViewModel, compact: Boolean) {
    val haptic = LocalHapticFeedback.current
    val playSize = if (compact) 68.dp else 84.dp
    val skipBtn = if (compact) 52.dp else 58.dp
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        val shuffleTint by animateColorAsState(if (s.shuffle) Ember else White70, label = "shuffle")
        IconButton(onClick = vm::toggleShuffle) { Icon(Icons.Rounded.Shuffle, if (s.shuffle) "Shuffle on" else "Shuffle off", tint = shuffleTint) }
        IconButton(onClick = vm::previous, Modifier.size(skipBtn)) { Icon(Icons.Rounded.SkipPrevious, "Previous", Modifier.size(36.dp), tint = Color.White) }
        Box(
            Modifier.size(playSize).shadow(22.dp, CircleShape, ambientColor = Ember, spotColor = Ember).clip(CircleShape)
                .background(EmberGradients.button).border(1.5.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                .clickable(role = Role.Button) { haptic.performHapticFeedback(HapticFeedbackType.LongPress); vm.togglePlayPause() },
            contentAlignment = Alignment.Center,
        ) {
            if (s.isBuffering && !s.isPlaying) CircularProgressIndicator(Modifier.size(playSize * 0.4f), strokeWidth = 2.5.dp, color = Color.White)
            else AnimatedContent(s.isPlaying, label = "big-play") { playing ->
                Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (playing) "Pause" else "Play", tint = Color.White, modifier = Modifier.size(playSize * 0.5f))
            }
        }
        IconButton(onClick = vm::next, Modifier.size(skipBtn)) { Icon(Icons.Rounded.SkipNext, "Next", Modifier.size(36.dp), tint = Color.White) }
        val repeatTint by animateColorAsState(if (s.repeatMode != Player.REPEAT_MODE_OFF) Ember else White70, label = "repeat")
        IconButton(onClick = vm::cycleRepeat) {
            Icon(if (s.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat, "Repeat", tint = repeatTint)
        }
    }
}

/** Speed · Sleep · Stop · Queue, as four equal glass tiles. */
@Composable
private fun ToolTiles(s: PlaybackUiState, sleepRemaining: Long?, vm: PlayerViewModel, onQueue: () -> Unit, onSleep: () -> Unit, onStop: () -> Unit, compact: Boolean) {
    var speedMenu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.weight(1f)) {
            ToolTile(Icons.Rounded.Speed, if (s.speed == 1f) "Speed" else speedLabel(s.speed), active = s.speed != 1f, compact = compact) { speedMenu = true }
            DropdownMenu(expanded = speedMenu, onDismissRequest = { speedMenu = false }) {
                listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f).forEach { sp ->
                    DropdownMenuItem(
                        text = { Text(speedLabel(sp), fontWeight = if (sp == s.speed) FontWeight.Bold else FontWeight.Normal) },
                        trailingIcon = { if (sp == s.speed) Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.secondary) },
                        onClick = { vm.setSpeed(sp); speedMenu = false },
                    )
                }
            }
        }
        ToolTile(Icons.Rounded.Bedtime, sleepRemaining?.let { formatDuration(it) } ?: "Sleep", active = sleepRemaining != null, compact = compact, modifier = Modifier.weight(1f), onClick = onSleep)
        ToolTile(Icons.Rounded.Stop, "Stop", active = false, compact = compact, modifier = Modifier.weight(1f), onClick = onStop)
        ToolTile(Icons.AutoMirrored.Rounded.QueueMusic, "Queue", active = false, compact = compact, modifier = Modifier.weight(1f), onClick = onQueue)
    }
}

private fun speedLabel(sp: Float) = "${if (sp % 1f == 0f) sp.toInt().toString() else sp.toString().trimEnd('0')}x"

@Composable
private fun ToolTile(icon: ImageVector, label: String, active: Boolean, compact: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    val tint by animateColorAsState(if (active) Ember else Color.White, label = "tile-tint")
    Column(
        modifier.fillMaxWidth().rxPressable(shape, onClick).background(if (active) Ember.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.06f))
            .border(1.dp, if (active) Ember.copy(alpha = 0.6f) else Hairline, shape)
            .padding(vertical = if (compact) 10.dp else 14.dp).semantics { contentDescription = label },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(icon, null, Modifier.size(24.dp), tint = tint)
        Text(label, style = MaterialTheme.typography.labelMedium, color = tint, maxLines = 1)
    }
}

/** The queue as a page of the player (replaces the bottom sheet): tap to play, move, remove, clear. */
@Composable
private fun InlineQueue(vm: PlayerViewModel) {
    val q by vm.queue.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Up next", style = MaterialTheme.typography.titleLarge, color = Color.White)
                Text("${q.items.size} song${if (q.items.size == 1) "" else "s"}", style = MaterialTheme.typography.bodySmall, color = White70)
            }
            TextButton(onClick = vm::clearQueue, enabled = q.items.isNotEmpty()) { Text("Clear", color = Ember) }
        }
        LazyColumn(Modifier.weight(1f)) {
            itemsIndexed(q.items, key = { i, it -> "$i-${it.mediaId}" }, contentType = { _, _ -> "queue-row" }) { i, item ->
                val current = i == q.currentIndex
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .background(if (current) Ember.copy(alpha = 0.12f) else Color.Transparent)
                        .clickable { vm.playQueueIndex(i) }.padding(start = 8.dp, end = 0.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Artwork(item.artworkUri, Modifier.size(46.dp), corner = 12.dp)
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(item.title, style = MaterialTheme.typography.bodyMedium, color = if (current) EmberGlow else Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(item.artist, style = MaterialTheme.typography.bodySmall, color = White70, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (current) Icon(Icons.Rounded.GraphicEq, "Now playing", tint = Ember)
                    IconButton(onClick = { vm.moveQueueItem(i, i - 1) }, enabled = i > 0) { Icon(Icons.Rounded.KeyboardArrowUp, "Move up", tint = White70) }
                    IconButton(onClick = { vm.moveQueueItem(i, i + 1) }, enabled = i < q.items.lastIndex) { Icon(Icons.Rounded.KeyboardArrowDown, "Move down", tint = White70) }
                    IconButton(onClick = { vm.removeQueueItem(i) }) { Icon(Icons.Rounded.Close, "Remove from queue", tint = White70) }
                }
            }
        }
    }
}
