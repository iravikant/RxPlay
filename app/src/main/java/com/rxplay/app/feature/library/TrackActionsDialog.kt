package com.rxplay.app.feature.library

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddToQueue
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.platform.LocalContext
import com.rxplay.app.core.designsystem.Artwork
import com.rxplay.app.core.designsystem.IconTile
import com.rxplay.app.core.util.formatDuration
import com.rxplay.app.domain.Track
import com.rxplay.app.domain.TrackInfo
import com.rxplay.app.feature.playlists.NameDialog
import com.rxplay.app.feature.playlists.PlaylistViewModel
import java.text.DateFormat
import java.util.Date

private enum class SheetPage { Menu, Playlists, Details }

/** Bottom sheet with everything you can do to one song (name kept so existing call sites don't change). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackActionsDialog(track: Track, libVm: LibraryViewModel, plVm: PlaylistViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val playlists by plVm.playlists.collectAsStateWithLifecycle()
    val favorites by libVm.favoriteIds.collectAsStateWithLifecycle()
    val isFavorite = track.id in favorites
    var page by remember { mutableStateOf(SheetPage.Menu) }
    var creating by remember { mutableStateOf(false) }

    if (creating) {
        NameDialog("New playlist", "", onDismiss = { creating = false }) { plVm.create(it, thenAdd = track.id); creating = false; onDismiss() }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.navigationBarsPadding().padding(bottom = 12.dp)) {
            when (page) {
                SheetPage.Menu -> {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Artwork(track.artworkUri, Modifier.size(60.dp), corner = 16.dp)
                        Column(Modifier.weight(1f).padding(start = 14.dp)) {
                            Text(track.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text("${track.artist} · ${track.album}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    ActionRow(Icons.Rounded.QueuePlayNext, "Play next") { libVm.playNext(listOf(track)); onDismiss() }
                    ActionRow(Icons.Rounded.AddToQueue, "Add to queue") { libVm.addToQueue(track); onDismiss() }
                    ActionRow(
                        if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        if (isFavorite) "Remove from favorites" else "Add to favorites",
                        tint = if (isFavorite) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
                    ) { libVm.toggleFavorite(track.id); onDismiss() }
                    ActionRow(Icons.AutoMirrored.Rounded.PlaylistAdd, "Add to playlist") { page = SheetPage.Playlists }
                    ActionRow(Icons.Rounded.Share, "Share") { shareTrack(context, track); onDismiss() }
                    ActionRow(Icons.Rounded.Info, "Details") { page = SheetPage.Details }
                }

                SheetPage.Playlists -> {
                    SubHeader("Add to playlist") { page = SheetPage.Menu }
                    ActionRow(Icons.Rounded.Add, "New playlist…") { creating = true }
                    if (playlists.isEmpty()) Text("You have no playlists yet.", Modifier.padding(horizontal = 20.dp, vertical = 8.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LazyColumn(Modifier.heightIn(max = 360.dp)) {
                        items(playlists, key = { it.id }) { pl ->
                            Row(
                                Modifier.fillMaxWidth().clickable { plVm.addTrack(pl.id, track.id); onDismiss() }.padding(horizontal = 20.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IconTile(Icons.AutoMirrored.Rounded.PlaylistPlay, size = 44.dp)
                                Column(Modifier.padding(start = 14.dp)) {
                                    Text(pl.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${pl.count} song" + if (pl.count == 1) "" else "s", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }

                SheetPage.Details -> {
                    SubHeader("Details") { page = SheetPage.Menu }
                    Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
                        val bitrate = TrackInfo.approxBitrateKbps(track.sizeBytes, track.durationMs)
                        DetailRow("Title", track.title)
                        DetailRow("Artist", track.artist)
                        DetailRow("Album", track.album)
                        DetailRow("Genre", track.genre)
                        DetailRow("Format", TrackInfo.formatLabel(track.mimeType))
                        DetailRow("Duration", formatDuration(track.durationMs))
                        DetailRow("File size", TrackInfo.formatSize(track.sizeBytes))
                        if (bitrate != null) DetailRow("Bitrate", "≈ $bitrate kbit/s")
                        if (track.dateAddedSec > 0) DetailRow("Added", DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(track.dateAddedSec * 1000)))
                        DetailRow("Folder", track.folder)
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionRow(icon: ImageVector, label: String, tint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 24.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(24.dp), tint = tint)
        Text(label, Modifier.padding(start = 20.dp), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun SubHeader(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 20.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
        Text(title, style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.Top) {
        Text(label, Modifier.width(96.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value.ifBlank { "—" }, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

/** Shares the audio file itself through its MediaStore content URI (read permission is granted to the chosen app only). */
private fun shareTrack(context: Context, track: Track) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = track.mimeType.ifBlank { "audio/*" }
        putExtra(Intent.EXTRA_STREAM, track.uri)
        putExtra(Intent.EXTRA_TITLE, track.title)
        clipData = ClipData.newRawUri(track.title, track.uri) // lets the chooser pass the grant on to the target app
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching { context.startActivity(Intent.createChooser(send, "Share ${track.title}").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}
