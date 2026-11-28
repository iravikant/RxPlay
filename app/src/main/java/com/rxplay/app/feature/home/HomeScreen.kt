package com.rxplay.app.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rxplay.app.core.designsystem.Artwork
import com.rxplay.app.core.designsystem.RxGradients
import com.rxplay.app.core.designsystem.ScreenGutter
import com.rxplay.app.core.designsystem.SectionHeader
import com.rxplay.app.core.permissions.AudioPermissionGate
import com.rxplay.app.core.util.greetingFor
import com.rxplay.app.feature.library.LibraryUiState
import com.rxplay.app.feature.library.LibraryViewModel
import com.rxplay.app.feature.library.TrackRow
import com.rxplay.app.feature.player.PlayerViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val HeroInk = Color(0xFF1C1D1F)

@Composable
fun HomeScreen(
    padding: PaddingValues,
    vm: LibraryViewModel = hiltViewModel(),
    playerVm: PlayerViewModel = hiltViewModel()
) {
    AudioPermissionGate {
        LaunchedEffect(Unit) { vm.ensureLoaded() }
        val state by vm.uiState.collectAsStateWithLifecycle()
        val recent by vm.recentlyAdded.collectAsStateWithLifecycle()
        val greeting = remember { greetingFor() }
        val today = remember { LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM")) }
        val ready = state as? LibraryUiState.Ready
        val player by playerVm.state.collectAsStateWithLifecycle()

        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = padding.calculateBottomPadding() + 24.dp),
        ) {
            Column(
                Modifier.padding(
                    start = ScreenGutter,
                    end = ScreenGutter,
                    top = 24.dp,
                    bottom = 18.dp
                )
            ) {
                Text(
                    today.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    letterSpacing = 1.sp
                )
                Text(
                    greeting,
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            HeroCard(
                totalCount = ready?.totalCount,
                onPlayAll = ready?.let { r -> { vm.play(r.tracks, 0) } },
                onShuffle = ready?.let { r -> { vm.play(r.tracks.shuffled(), 0) } },
            )

            TilePromptCard()

            if (recent.isNotEmpty()) {
                SectionHeader("Recently added", caption = "${recent.size} songs")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = ScreenGutter),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    itemsIndexed(
                        recent,
                        key = { _, t -> t.id },
                        contentType = { _, _ -> "recent" }) { index, track ->
                        val current = player.mediaId == track.id.toString()
                        ArtCard(
                            title = track.title, artist = track.artist.ifBlank { "Unknown artist" },
                            isCurrent = current, isPlaying = current && player.isPlaying,
                            onClick = { vm.play(recent, index) },
                            artwork = { mod ->
                                Artwork(
                                    track.artworkUri,
                                    modifier = mod,
                                    corner = 22.dp
                                )
                            },
                        )
                    }
                }
            }

            // A quick, dense list gives Home real content even before anything has been played.
            val picks = ready?.tracks?.take(6).orEmpty()
            if (picks.isNotEmpty()) {
                SectionHeader("From your library")
                picks.forEachIndexed { i, t -> TrackRow(t, onClick = { vm.play(picks, i) }) }
            }
        }
    }
}

/** Library summary + the two primary actions on the brand gradient (Charcoal → Amber). */
@Composable
private fun HeroCard(totalCount: Int?, onPlayAll: (() -> Unit)?, onShuffle: (() -> Unit)?) {
    Box(
        Modifier
            .padding(horizontal = ScreenGutter)
            .fillMaxWidth()
            .clip(RoundedCornerShape(32.dp))
            .background(RxGradients.accent)
    ) {
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offset(x = 56.dp, y = (-56).dp)
                .size(180.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.08f))
        )
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .offset(x = (-36).dp, y = 64.dp)
                .size(120.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.06f))
        )

        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                "YOUR LIBRARY",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.72f),
                letterSpacing = 1.sp
            )
            Text(
                if (totalCount != null) "$totalCount songs" else "Your music, offline",
                style = MaterialTheme.typography.headlineMedium, color = Color.White,
            )
            Text(
                "Everything on your device, ready to play.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.78f)
            )

            if (onPlayAll != null && onShuffle != null) {
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    HeroButton(
                        "Play all",
                        Icons.Rounded.PlayArrow,
                        container = Color.White,
                        content = HeroInk,
                        modifier = Modifier.weight(1f),
                        onClick = onPlayAll
                    )
                    HeroButton(
                        "Shuffle",
                        Icons.Rounded.Shuffle,
                        container = Color.White.copy(alpha = 0.16f),
                        content = Color.White,
                        border = Color.White.copy(alpha = 0.35f),
                        modifier = Modifier.weight(1f),
                        onClick = onShuffle
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroButton(
    label: String,
    icon: ImageVector,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
    border: Color? = null,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier
            .heightIn(min = 50.dp)
            .clip(shape)
            .background(container)
            .then(if (border != null) Modifier.border(1.dp, border, shape) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(22.dp), tint = content)
        Spacer(Modifier.width(8.dp))
        Text(label, color = content, style = MaterialTheme.typography.titleSmall)
    }
}

/**
 * Artwork-first card. Title gets two lines (long Bhojpuri/film titles are common), the play control is a quiet dark
 * chip instead of a white disc over the cover, and the song that is playing now is marked with an amber ring + equalizer icon.
 */
@Composable
private fun ArtCard(
    title: String,
    artist: String,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    artwork: @Composable (Modifier) -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier
            .width(160.dp)
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .padding(bottom = 12.dp)   // keeps the artist text clear of the rounded bottom corners
    ) {
        Box {
            artwork(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .shadow(if (isCurrent) 0.dp else 6.dp, shape, clip = false)
                    .border(
                        if (isCurrent) 2.5.dp else 1.dp,
                        if (isCurrent) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant.copy(
                            alpha = 0.6f
                        ),
                        shape
                    ),
            )
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow,
                    if (isPlaying) "Playing $title" else "Play $title",
                    Modifier.size(22.dp),
                    tint = Color.White,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (isCurrent) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Text(
            artist,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 2.dp, bottom = 4.dp),
        )
    }
}
