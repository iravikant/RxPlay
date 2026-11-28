package com.rxplay.app.feature.scheduler

import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rxplay.app.core.designsystem.Artwork
import com.rxplay.app.data.local.ScheduleEntity
import com.rxplay.app.domain.Track
import com.rxplay.app.domain.filterByQuery
import com.rxplay.app.feature.library.LibraryViewModel
import com.rxplay.app.feature.library.TrackRow
import com.rxplay.app.feature.playlists.PlaylistViewModel
import com.rxplay.app.scheduler.ScheduleCalc
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private enum class Repeat(val label: String) { Once("Once"), Daily("Daily"), Weekdays("Weekdays"), Custom("Custom") }
private data class Picked(val id: Long, val uri: String, val title: String, val artist: String, val artwork: String?)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleEditorSheet(initial: ScheduleEntity?, onDismiss: () -> Unit, onSave: (ScheduleEntity) -> Unit) {
    val context = LocalContext.current
    val libVm: LibraryViewModel = hiltViewModel()
    val plVm: PlaylistViewModel = hiltViewModel()
    val playlists by plVm.playlists.collectAsStateWithLifecycle()
    var usePlaylist by remember { mutableStateOf(initial?.playlistId != null) }
    var playlistId by remember { mutableStateOf(initial?.playlistId) }
    var playlistName by remember { mutableStateOf(initial?.takeIf { it.playlistId != null }?.title) }
    var shuffle by remember { mutableStateOf(initial?.shufflePlaylist ?: false) }
    var showPlaylistPicker by remember { mutableStateOf(false) }
    val now = remember { LocalTime.now() }

    var track by remember { mutableStateOf(initial?.takeIf { it.playlistId == null }?.let { Picked(it.trackId, it.trackUri, it.title, it.artist, it.artworkUri) }) }
    val timeState = rememberTimePickerState(initial?.hour ?: now.hour, initial?.minute ?: now.minute, DateFormat.is24HourFormat(context))
    var repeat by remember {
        mutableStateOf(when (initial?.daysMask) { null, 0 -> Repeat.Once; ScheduleCalc.DAILY -> Repeat.Daily; ScheduleCalc.WEEKDAYS -> Repeat.Weekdays; else -> Repeat.Custom })
    }
    var customMask by remember { mutableIntStateOf(initial?.daysMask ?: 0) }
    var date by remember {
        mutableStateOf(initial?.oneTimeEpochDay?.let(LocalDate::ofEpochDay) ?: LocalDate.now())
    }
    var durationMin by remember { mutableIntStateOf(initial?.durationMin ?: 0) }
    var fadeInSec by remember { mutableFloatStateOf((initial?.fadeInSec ?: 0).toFloat()) }
    var startVolume by remember { mutableFloatStateOf(initial?.startVolume ?: 0.1f) }
    var repeatTrack by remember { mutableStateOf(initial?.repeatTrack ?: false) }
    var showPicker by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }
    var showDate by remember { mutableStateOf(false) }

    val mask = when (repeat) { Repeat.Once -> 0; Repeat.Daily -> ScheduleCalc.DAILY; Repeat.Weekdays -> ScheduleCalc.WEEKDAYS; Repeat.Custom -> customMask }
    val hasFutureRun = ScheduleCalc.nextTrigger(timeState.hour, timeState.minute, mask, if (repeat == Repeat.Once) date.toEpochDay() else null, ZonedDateTime.now()) != null
    val sourceOk = if (usePlaylist) playlistId != null else track != null
    val valid = sourceOk && hasFutureRun && (repeat != Repeat.Custom || customMask != 0)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(if (initial == null) "New schedule" else "Edit schedule", style = MaterialTheme.typography.titleLarge)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !usePlaylist, onClick = { usePlaylist = false }, label = { Text("Single track") })
                FilterChip(selected = usePlaylist, onClick = { usePlaylist = true }, label = { Text("Playlist") })
            }
            if (usePlaylist) {
                Surface(Modifier.fillMaxWidth().clickable { showPlaylistPicker = true }, shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)) {
                    Text(playlistName ?: "Choose a playlist", Modifier.padding(16.dp), style = MaterialTheme.typography.bodyLarge)
                }
                Row(verticalAlignment = Alignment.CenterVertically) { Text("Shuffle playlist", Modifier.weight(1f)); Switch(shuffle, { shuffle = it }) }
            }
            if (!usePlaylist) Surface(Modifier.fillMaxWidth().clickable { showPicker = true }, shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Artwork(track?.artwork?.let(android.net.Uri::parse), Modifier.size(48.dp), corner = 12.dp)
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(track?.title ?: "Choose a track", style = MaterialTheme.typography.bodyLarge)
                        track?.let { Text(it.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { showTime = true }) {
                    Text(LocalTime.of(timeState.hour, timeState.minute).format(DateTimeFormatter.ofLocalizedTime(java.time.format.FormatStyle.SHORT)))
                }
                if (repeat == Repeat.Once) OutlinedButton(onClick = { showDate = true }) { Text(date.format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy"))) }
            }

            Label("Repeat")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Repeat.entries.forEach { r -> FilterChip(selected = repeat == r, onClick = { repeat = r }, label = { Text(r.label) }) }
            }
            if (repeat == Repeat.Custom) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    DayOfWeek.values().forEach { d ->
                        val on = (customMask and ScheduleCalc.bit(d)) != 0
                        FilterChip(selected = on, onClick = { customMask = customMask xor ScheduleCalc.bit(d) }, label = { Text(d.getDisplayName(TextStyle.NARROW, Locale.getDefault())) })
                    }
                }
            }

            Label("Stop automatically")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0, 10, 20, 30, 60).forEach { m -> FilterChip(selected = durationMin == m, onClick = { durationMin = m }, label = { Text(if (m == 0) "Off" else "$m min") }) }
            }

            Label(if (fadeInSec.toInt() == 0) "Fade-in: off" else "Fade-in: ${fadeInSec.toInt()} s")
            Slider(fadeInSec, { fadeInSec = it }, valueRange = 0f..60f, steps = 11)
            if (fadeInSec.toInt() > 0) {
                Label("Starting volume: ${(startVolume * 100).toInt()}%")
                Slider(startVolume, { startVolume = it }, valueRange = 0f..1f)
            }
            Row(verticalAlignment = Alignment.CenterVertically) { Text("Repeat this track", Modifier.weight(1f)); Switch(repeatTrack, { repeatTrack = it }) }

            if (!valid) Text(
                when {
                    !sourceOk -> "Choose a track or playlist to continue."
                    repeat == Repeat.Custom && customMask == 0 -> "Select at least one day."
                    else -> "That time has already passed — pick a later time or date."
                },
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary,
            )
            Button(
                enabled = valid, modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val t = track
                    onSave(ScheduleEntity(
                        id = initial?.id ?: 0,
                        trackId = if (usePlaylist) 0L else t!!.id, trackUri = if (usePlaylist) "" else t!!.uri,
                        title = if (usePlaylist) playlistName.orEmpty() else t!!.title,
                        artist = if (usePlaylist) "Playlist" else t!!.artist,
                        artworkUri = if (usePlaylist) null else t!!.artwork,
                        playlistId = if (usePlaylist) playlistId else null, shufflePlaylist = usePlaylist && shuffle,
                        hour = timeState.hour, minute = timeState.minute, daysMask = mask,
                        oneTimeEpochDay = if (repeat == Repeat.Once) date.toEpochDay() else null,
                        durationMin = durationMin, fadeInSec = fadeInSec.toInt(), startVolume = startVolume,
                        repeatTrack = repeatTrack, enabled = true, lastTriggerMs = 0L,
                    ))
                },
            ) { Text("Save schedule") }
        }
    }

    if (showPicker) TrackPicker(libVm, onDismiss = { showPicker = false }) { t: Track ->
        track = Picked(t.id, t.uri.toString(), t.title, t.artist, t.artworkUri.toString()); showPicker = false
    }
    if (showPlaylistPicker) AlertDialog(
        onDismissRequest = { showPlaylistPicker = false }, title = { Text("Choose a playlist") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (playlists.isEmpty()) Text("Create a playlist in Library → Playlists first.")
                playlists.forEach { pl ->
                    TextButton(onClick = { playlistId = pl.id; playlistName = pl.name; showPlaylistPicker = false }) { Text("${pl.name} (${pl.count})") }
                }
            }
        },
        confirmButton = {}, dismissButton = { TextButton(onClick = { showPlaylistPicker = false }) { Text("Close") } },
    )
    if (showTime) AlertDialog(
        onDismissRequest = { showTime = false },
        confirmButton = { TextButton(onClick = { showTime = false }) { Text("OK") } },
        text = { TimePicker(timeState) },
    )
    if (showDate) {
        val todayUtc = LocalDate.now().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val dp = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selectableDates = object : SelectableDates { override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= todayUtc },
        )
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = { TextButton(onClick = { dp.selectedDateMillis?.let { date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }; showDate = false }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { showDate = false }) { Text("Cancel") } },
        ) { DatePicker(dp) }
    }
}

@Composable
private fun Label(text: String) = Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun TrackPicker(vm: LibraryViewModel, onDismiss: () -> Unit, onPick: (Track) -> Unit) {
    LaunchedEffect(Unit) { vm.ensureLoaded() }
    val all by vm.allTracks.collectAsStateWithLifecycle()
    var q by remember { mutableStateOf("") }
    val shown = remember(all, q) { all.filterByQuery(q) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.systemBarsPadding()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "Close") }
                    Text("Choose a track", style = MaterialTheme.typography.titleLarge)
                }
                OutlinedTextField(q, { q = it }, singleLine = true, placeholder = { Text("Search") }, shape = RoundedCornerShape(28.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp))
                LazyColumn { items(shown, key = { it.id }) { TrackRow(it, onClick = { onPick(it) }) } }
            }
        }
    }
}
