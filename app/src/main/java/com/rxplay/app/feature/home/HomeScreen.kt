package com.rxplay.app.feature.home

import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rxplay.app.R
import com.rxplay.app.core.designsystem.Artwork
import com.rxplay.app.core.designsystem.Ember
import com.rxplay.app.core.designsystem.EmberGlow
import com.rxplay.app.core.designsystem.EmberGradients
import com.rxplay.app.core.designsystem.LocalRxDark
import com.rxplay.app.core.designsystem.ScreenGutter
import com.rxplay.app.core.designsystem.rxGlow
import com.rxplay.app.core.designsystem.rxPressable
import com.rxplay.app.core.designsystem.rxStaggerIn
import com.rxplay.app.core.permissions.AudioPermissionGate
import com.rxplay.app.domain.Track
import com.rxplay.app.feature.library.LibraryFilter
import com.rxplay.app.feature.library.LibraryRequest
import com.rxplay.app.feature.library.LibrarySection
import com.rxplay.app.feature.library.LibraryUiState
import com.rxplay.app.feature.library.LibraryViewModel
import com.rxplay.app.feature.library.TrackRow
import com.rxplay.app.feature.player.PlayerViewModel
import com.rxplay.app.feature.scheduler.ScheduleItem
import com.rxplay.app.feature.scheduler.ScheduleViewModel
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun HomeScreen(
    padding: PaddingValues,
    onOpenLibrary: (LibraryRequest) -> Unit = {}, onOpenSchedule: () -> Unit = {}, onOpenSettings: () -> Unit = {},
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
        val ready = state as? LibraryUiState.Ready
        val nextSchedule = schedules.filter { it.entity.enabled && it.next != null }.minByOrNull { it.next!!.toInstant() }
        val dark = LocalRxDark.current

        Column(
            Modifier.fillMaxSize().then(if (dark) Modifier.rxGlow(Ember, alpha = 0.10f, anchorX = 0f, anchorY = 0f, radius = 460.dp) else Modifier)
                .statusBarsPadding().verticalScroll(rememberScrollState())
                .padding(bottom = padding.calculateBottomPadding() + 24.dp),
        ) {
            HomeTopBar(
                onSearch = { onOpenLibrary(LibraryRequest(LibrarySection.Songs, focusSearch = true)) },
                onSettings = onOpenSettings,
                onShuffle = ready?.let { r -> { vm.play(r.tracks.shuffled(), 0) } },
                onRefresh = vm::refresh,
            )

            Box(Modifier.rxStaggerIn(0)) { ScheduleBanner(nextSchedule, hasAny = schedules.isNotEmpty(), onClick = onOpenSchedule) }

            TilePromptCard()

            Row(Modifier.rxStaggerIn(1).padding(horizontal = ScreenGutter, vertical = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickTile(Icons.Rounded.Album, "Albums", Modifier.weight(1f)) { onOpenLibrary(LibraryRequest(LibrarySection.Albums)) }
                QuickTile(Icons.Rounded.Person, "Artists", Modifier.weight(1f)) { onOpenLibrary(LibraryRequest(LibrarySection.Artists)) }
                QuickTile(Icons.AutoMirrored.Rounded.PlaylistPlay, "Playlists", Modifier.weight(1f)) { onOpenLibrary(LibraryRequest(LibrarySection.Playlists)) }
                QuickTile(Icons.Rounded.Favorite, "Favorites", Modifier.weight(1f)) { onOpenLibrary(LibraryRequest(LibrarySection.Songs, LibraryFilter.Favorites)) }
            }

            if (played.isNotEmpty()) Column(Modifier.rxStaggerIn(2)) {
                HomeHeader("Continue Listening", "${played.size} songs") { onOpenLibrary(LibraryRequest(LibrarySection.Songs, LibraryFilter.Recent)) }
                TrackCarousel(played, player.mediaId, player.isPlaying) { vm.play(played, it) }
            }
            if (favorites.isNotEmpty()) Column(Modifier.rxStaggerIn(3)) {
                HomeHeader("Your Favorites", "${favorites.size} songs") { onOpenLibrary(LibraryRequest(LibrarySection.Songs, LibraryFilter.Favorites)) }
                TrackCarousel(favorites, player.mediaId, player.isPlaying) { vm.play(favorites, it) }
            }
            if (recent.isNotEmpty()) Column(Modifier.rxStaggerIn(4)) {
                HomeHeader("Recently Added", "${recent.size} songs") { onOpenLibrary(LibraryRequest(LibrarySection.Songs)) }
                TrackCarousel(recent, player.mediaId, player.isPlaying) { vm.play(recent, it) }
            }

            val picks = ready?.tracks?.take(6).orEmpty()
            if (picks.isNotEmpty()) Column(Modifier.rxStaggerIn(5)) {
                HomeHeader("From Your Library", ready?.totalCount?.let { "$it songs" }) { onOpenLibrary(LibraryRequest(LibrarySection.Songs)) }
                Row(Modifier.padding(horizontal = ScreenGutter).padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PillAction("Play all", Icons.Rounded.PlayArrow, filled = true) { ready?.let { vm.play(it.tracks, 0) } }
                    PillAction("Shuffle", Icons.Rounded.Shuffle, filled = false) { ready?.let { vm.play(it.tracks.shuffled(), 0) } }
                }
                picks.forEachIndexed { i, t -> TrackRow(t, onClick = { vm.play(picks, i) }) }
            }
        }
    }
}

@Composable
private fun HomeTopBar(onSearch: () -> Unit, onSettings: () -> Unit, onShuffle: (() -> Unit)?, onRefresh: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(start = ScreenGutter, end = 8.dp, top = 14.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(R.drawable.logo), null, Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Fit)
        Text("RxPlay", Modifier.weight(1f).padding(start = 10.dp), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = Ember)
        IconButton(onClick = onSearch) { Icon(Icons.Rounded.Search, "Search your library") }
        Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "More options") }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                if (onShuffle != null) DropdownMenuItem(text = { Text("Shuffle all") }, leadingIcon = { Icon(Icons.Rounded.Shuffle, null) }, onClick = { menu = false; onShuffle() })
                DropdownMenuItem(text = { Text("Refresh library") }, onClick = { menu = false; onRefresh() })
                DropdownMenuItem(text = { Text("Settings") }, onClick = { menu = false; onSettings() })
            }
        }
    }
}

/** "Wake up to your music" banner; shows the next scheduled run once one exists. */
@Composable
private fun ScheduleBanner(next: ScheduleItem?, hasAny: Boolean, onClick: () -> Unit) {
    val timeFmt = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
    val shape = RoundedCornerShape(28.dp)
    Box(
        Modifier.padding(horizontal = ScreenGutter).fillMaxWidth().rxPressable(shape, onClick, pressedScale = 0.98f)
            .background(EmberGradients.banner).border(1.dp, EmberGradients.border, shape),
    ) {
        // Decorative headphones, faded into the gradient on the right.
        Icon(Icons.Rounded.Headphones, null, Modifier.align(Alignment.CenterEnd).padding(end = 18.dp).size(112.dp).alpha(0.55f), tint = EmberGlow)
        Row(Modifier.padding(horizontal = 18.dp, vertical = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(52.dp).clip(CircleShape).border(1.5.dp, EmberGlow.copy(alpha = 0.9f), CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Alarm, null, Modifier.size(28.dp), tint = EmberGlow)
            }
            Column(Modifier.weight(1f).padding(start = 14.dp, end = 70.dp)) {
                when {
                    next?.next != null -> {
                        Text("Next schedule", style = MaterialTheme.typography.labelMedium, color = EmberGlow)
                        Text(next.next.format(DateTimeFormatter.ofPattern("EEE, d MMM")) + " · " + next.next.format(timeFmt), style = MaterialTheme.typography.titleMedium, color = Color.White)
                        Text(next.entity.title, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.78f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    hasAny -> {
                        Text("Schedules", style = MaterialTheme.typography.titleMedium, color = Color.White)
                        Text("None are active right now.", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.78f))
                    }
                    else -> {
                        Text("Wake up to your music", style = MaterialTheme.typography.titleLarge, color = Color.White)
                        Text("Schedule a song to start automatically.", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.78f))
                    }
                }
            }
        }
        Box(
            Modifier.align(Alignment.BottomEnd).padding(14.dp).size(32.dp).clip(CircleShape).background(Ember),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.ChevronRight, null, Modifier.size(22.dp), tint = Color.White) }
    }
}

@Composable
private fun QuickTile(icon: ImageVector, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier.rxPressable(shape, onClick).background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f), shape).padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Icon(icon, null, Modifier.size(28.dp), tint = Ember)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
    }
}

/** Section title with "N songs ›" on the right; the whole header opens the matching library view. */
@Composable
private fun HomeHeader(title: String, caption: String?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = ScreenGutter, end = ScreenGutter, top = 22.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
        if (caption != null) Text(caption, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Icon(Icons.Rounded.ChevronRight, "Open", Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun PillAction(label: String, icon: ImageVector, filled: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Row(
        Modifier.rxPressable(shape, onClick)
            .then(if (filled) Modifier.background(EmberGradients.button) else Modifier.border(1.dp, Ember.copy(alpha = 0.7f), shape))
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(20.dp), tint = if (filled) Color.White else Ember)
        Text(label, Modifier.padding(start = 6.dp), style = MaterialTheme.typography.labelLarge, color = if (filled) Color.White else Ember)
    }
}

@Composable
private fun TrackCarousel(tracks: List<Track>, currentId: String?, isPlaying: Boolean, onPlay: (Int) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = ScreenGutter), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        itemsIndexed(tracks, key = { _, t -> t.id }, contentType = { _, _ -> "art-card" }) { index, track ->
            val current = currentId == track.id.toString()
            ArtCard(
                title = track.title, artist = track.artist.ifBlank { "Unknown artist" },
                isCurrent = current, isPlaying = current && isPlaying, onClick = { onPlay(index) },
                artwork = { mod -> Artwork(track.artworkUri, modifier = mod, corner = 18.dp) },
            )
        }
    }
}

/** Compact cover card (about three fit across); the playing song gets an orange ring + equalizer icon. */
@Composable
private fun ArtCard(title: String, artist: String, isCurrent: Boolean, isPlaying: Boolean, onClick: () -> Unit, artwork: @Composable (Modifier) -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Column(Modifier.width(122.dp).rxPressable(RoundedCornerShape(20.dp), onClick, clipToShape = false)) {
        Box {
            artwork(
                Modifier.fillMaxWidth().aspectRatio(1f).shadow(if (isCurrent) 0.dp else 5.dp, shape, clip = false)
                    .border(if (isCurrent) 2.dp else 1.dp, if (isCurrent) Ember else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), shape),
            )
            Box(
                Modifier.align(Alignment.BottomEnd).padding(7.dp).size(30.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow,
                    if (isPlaying) "Playing $title" else "Play $title", Modifier.size(19.dp), tint = Color.White,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
            color = if (isCurrent) Ember else MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 2.dp),
        )
        Text(artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 2.dp, vertical = 1.dp))
    }
}
