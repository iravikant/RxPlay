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
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import com.rxplay.app.core.designsystem.IconTile
import com.rxplay.app.core.designsystem.RxGradients
import com.rxplay.app.core.designsystem.ScreenGutter
import com.rxplay.app.core.designsystem.RxCard
import com.rxplay.app.core.designsystem.rxGlow
import com.rxplay.app.core.designsystem.rxPressable
import com.rxplay.app.core.designsystem.rxStaggerIn
import com.rxplay.app.core.designsystem.SectionHeader
import com.rxplay.app.core.permissions.AudioPermissionGate
import com.rxplay.app.core.util.greetingFor
import com.rxplay.app.domain.Track
import com.rxplay.app.feature.library.LibraryFilter
import com.rxplay.app.feature.library.LibraryRequest
import com.rxplay.app.feature.library.LibrarySection
import com.rxplay.app.feature.library.LibraryUiState
import com.rxplay.app.feature.library.LibraryViewModel
import com.rxplay.app.feature.library.TrackRow
import com.rxplay.app.feature.player.PlayerViewModel
import com.rxplay.app.feature.scheduler.ScheduleViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private val HeroInk = Color(0xFF1C1D1F)

@Composable
fun HomeScreen(
    padding: PaddingValues,
    onOpenLibrary: (LibraryRequest) -> Unit = {}, onOpenSchedule: () -> Unit = {},
    vm: LibraryViewModel = hiltViewModel(), playerVm: PlayerViewModel = hiltViewModel(), scheduleVm: ScheduleViewModel = hiltViewModel(),
) {
    AudioPermissionGate {
        LaunchedEffect(Unit) { vm.ensureLoaded() }
        val state by vm.uiState.collectAsStateWithLifecycle()
        val recent by vm.recentlyAdded.collectAsStateWithLifecycle()
        val played by vm.recentlyPlayed.collectAsStateWithLifecycle()
        val favorites by vm.favorites.collectAsStateWithLifecycle()
        val player by playerVm.state.collectAsStateWithLifecycle()
        val schedules by scheduleVm.items.collectAsStateWithLifecycle()
        val greeting = remember { greetingFor() }
        val today = remember { LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM")) }
        val ready = state as? LibraryUiState.Ready
        val nextSchedule = schedules.filter { it.entity.enabled && it.next != null }.minByOrNull { it.next!!.toInstant() }

        Column(
            Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())
                .padding(bottom = padding.calculateBottomPadding() + 24.dp),
        ) {
            Column(Modifier.rxStaggerIn(0).padding(start = ScreenGutter, end = ScreenGutter, top = 24.dp, bottom = 18.dp)) {
                Text(today.uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary, letterSpacing = 1.sp)
                Text(greeting, style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onSurface)
            }

            Box(Modifier.rxStaggerIn(1)) {
                HeroCard(
                    totalCount = ready?.totalCount,
                    onPlayAll = ready?.let { r -> { vm.play(r.tracks, 0) } },
                    onShuffle = ready?.let { r -> { vm.play(r.tracks.shuffled(), 0) } },
                )
            }

            TilePromptCard()

            // Quick access to the library sections
            Row(Modifier.rxStaggerIn(2).padding(horizontal = ScreenGutter, vertical = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickTile(Icons.Rounded.Album, "Albums", Modifier.weight(1f)) { onOpenLibrary(LibraryRequest(LibrarySection.Albums)) }
                QuickTile(Icons.Rounded.Person, "Artists", Modifier.weight(1f)) { onOpenLibrary(LibraryRequest(LibrarySection.Artists)) }
                QuickTile(Icons.AutoMirrored.Rounded.PlaylistPlay, "Playlists", Modifier.weight(1f)) { onOpenLibrary(LibraryRequest(LibrarySection.Playlists)) }
                QuickTile(Icons.Rounded.Favorite, "Favorites", Modifier.weight(1f)) { onOpenLibrary(LibraryRequest(LibrarySection.Songs, LibraryFilter.Favorites)) }
            }

            // Next scheduled playback (or a gentle nudge to create one)
            Box(Modifier.rxStaggerIn(3)) { ScheduleCard(nextSchedule, hasAny = schedules.isNotEmpty(), onClick = onOpenSchedule) }

            if (played.isNotEmpty()) Column(Modifier.rxStaggerIn(4)) {
                SectionHeader("Continue listening", caption = "${played.size} songs")
                TrackCarousel(played, player.mediaId, player.isPlaying) { vm.play(played, it) }
            }
            if (favorites.isNotEmpty()) Column(Modifier.rxStaggerIn(5)) {
                SectionHeader("Your favorites", trailing = {
                    Text("See all", Modifier.clip(RoundedCornerShape(8.dp)).clickable { onOpenLibrary(LibraryRequest(LibrarySection.Songs, LibraryFilter.Favorites)) }.padding(4.dp),
                        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                })
                TrackCarousel(favorites, player.mediaId, player.isPlaying) { vm.play(favorites, it) }
            }
            if (recent.isNotEmpty()) Column(Modifier.rxStaggerIn(6)) {
                SectionHeader("Recently added", caption = "${recent.size} songs")
                TrackCarousel(recent, player.mediaId, player.isPlaying) { vm.play(recent, it) }
            }

            val picks = ready?.tracks?.take(6).orEmpty()
            if (picks.isNotEmpty()) Column(Modifier.rxStaggerIn(7)) {
                SectionHeader("From your library")
                picks.forEachIndexed { i, t -> TrackRow(t, onClick = { vm.play(picks, i) }) }
            }
        }
    }
}

@Composable
private fun TrackCarousel(tracks: List<Track>, currentId: String?, isPlaying: Boolean, onPlay: (Int) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = ScreenGutter), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        itemsIndexed(tracks, key = { _, t -> t.id }, contentType = { _, _ -> "art-card" }) { index, track ->
            val current = currentId == track.id.toString()
            ArtCard(
                title = track.title, artist = track.artist.ifBlank { "Unknown artist" },
                isCurrent = current, isPlaying = current && isPlaying, onClick = { onPlay(index) },
                artwork = { mod -> Artwork(track.artworkUri, modifier = mod, corner = 22.dp) },
            )
        }
    }
}

@Composable
private fun QuickTile(icon: ImageVector, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier.rxPressable(RoundedCornerShape(20.dp), onClick).background(MaterialTheme.colorScheme.surfaceContainer).padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.secondary)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
    }
}

@Composable
private fun ScheduleCard(next: com.rxplay.app.feature.scheduler.ScheduleItem?, hasAny: Boolean, onClick: () -> Unit) {
    val timeFmt = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
    RxCard(
        onClick, Modifier.padding(horizontal = ScreenGutter).fillMaxWidth(),
        shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 1.dp,
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconTile(Icons.Rounded.Alarm, size = 48.dp)
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                when {
                    next?.next != null -> {
                        Text("NEXT SCHEDULE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        Text(
                            next.next.format(DateTimeFormatter.ofPattern("EEE, d MMM")) + " · " + next.next.format(timeFmt),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(next.entity.title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    hasAny -> {
                        Text("Schedules", style = MaterialTheme.typography.titleMedium)
                        Text("None are active right now.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    else -> {
                        Text("Wake up to your music", style = MaterialTheme.typography.titleMedium)
                        Text("Schedule a song to start automatically.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Library summary + the two primary actions on the brand gradient (Charcoal → Amber). */
@Composable
private fun HeroCard(totalCount: Int?, onPlayAll: (() -> Unit)?, onShuffle: (() -> Unit)?) {
    Box(
        Modifier.padding(horizontal = ScreenGutter).fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(RxGradients.accent)
            // A soft glow (fades to nothing) instead of hard-edged circles, so nothing ever overlaps the text.
            .rxGlow(alpha = 0.16f, anchorX = 1f, anchorY = 0f, radius = 220.dp),
    ) {
        Column(Modifier.padding(start = 24.dp, top = 24.dp, end = 24.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("YOUR LIBRARY", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.72f), letterSpacing = 1.sp)
            Text(if (totalCount != null) "$totalCount songs" else "Your music, offline", style = MaterialTheme.typography.headlineMedium, color = Color.White)
            Text("Everything on your device, ready to play.", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.78f))

            if (onPlayAll != null && onShuffle != null) {
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    HeroButton("Play all", Icons.Rounded.PlayArrow, container = Color.White, content = HeroInk, modifier = Modifier.weight(1f), onClick = onPlayAll)
                    HeroButton("Shuffle", Icons.Rounded.Shuffle, container = Color.White.copy(alpha = 0.16f), content = Color.White, border = Color.White.copy(alpha = 0.35f), modifier = Modifier.weight(1f), onClick = onShuffle)
                }
            }
        }
    }
}

@Composable
private fun HeroButton(label: String, icon: ImageVector, container: Color, content: Color, modifier: Modifier = Modifier, border: Color? = null, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier.heightIn(min = 50.dp).rxPressable(shape, onClick).background(container)
            .then(if (border != null) Modifier.border(1.dp, border, shape) else Modifier)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(22.dp), tint = content)
        Spacer(Modifier.width(8.dp))
        Text(label, color = content, style = MaterialTheme.typography.titleSmall)
    }
}

/** Artwork-first card; the song that is playing now gets an amber ring and an equalizer icon. */
@Composable
private fun ArtCard(title: String, artist: String, isCurrent: Boolean, isPlaying: Boolean, onClick: () -> Unit, artwork: @Composable (Modifier) -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Column(Modifier.width(160.dp).rxPressable(RoundedCornerShape(24.dp), onClick, clipToShape = false)) {
        Box {
            artwork(
                Modifier.fillMaxWidth().aspectRatio(1f)
                    .shadow(if (isCurrent) 0.dp else 6.dp, shape, clip = false)
                    .border(if (isCurrent) 2.5.dp else 1.dp, if (isCurrent) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), shape),
            )
            Box(
                Modifier.align(Alignment.BottomEnd).padding(8.dp).size(34.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow,
                    if (isPlaying) "Playing $title" else "Play $title", Modifier.size(22.dp), tint = Color.White,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
            color = if (isCurrent) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
            minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 4.dp),
        )
        Text(artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 2.dp, bottom = 4.dp))
    }
}
