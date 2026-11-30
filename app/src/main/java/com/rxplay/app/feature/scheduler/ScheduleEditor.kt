package com.rxplay.app.feature.scheduler

import android.net.Uri
import android.text.format.DateFormat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rxplay.app.core.designsystem.Artwork
import com.rxplay.app.core.designsystem.IconTile
import com.rxplay.app.core.designsystem.RxCard
import com.rxplay.app.core.designsystem.RxMotion
import com.rxplay.app.core.designsystem.RxSegmented
import com.rxplay.app.core.designsystem.rememberRxReduceMotion
import com.rxplay.app.core.designsystem.rxFadeThrough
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
private val DurationOptions = listOf(0, 10, 20, 30, 60)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleEditorSheet(initial: ScheduleEntity?, onDismiss: () -> Unit, onSave: (ScheduleEntity) -> Unit) {
    val context = LocalContext.current
    val reduce = rememberRxReduceMotion()
    val is24 = remember { DateFormat.is24HourFormat(context) }
    val libVm: LibraryViewModel = hiltViewModel()
    val plVm: PlaylistViewModel = hiltViewModel()
    val playlists by plVm.playlists.collectAsStateWithLifecycle()
    val now = remember { LocalTime.now() }

    var usePlaylist by remember { mutableStateOf(initial?.playlistId != null) }
    var playlistId by remember { mutableStateOf(initial?.playlistId) }
    var playlistName by remember { mutableStateOf(initial?.takeIf { it.playlistId != null }?.title) }
    var shuffle by remember { mutableStateOf(initial?.shufflePlaylist ?: false) }
    var track by remember { mutableStateOf(initial?.takeIf { it.playlistId == null }?.let { Picked(it.trackId, it.trackUri, it.title, it.artist, it.artworkUri) }) }
    val timeState = rememberTimePickerState(initial?.hour ?: now.hour, initial?.minute ?: now.minute, is24)
    var repeat by remember {
        mutableStateOf(when (initial?.daysMask) { null, 0 -> Repeat.Once; ScheduleCalc.DAILY -> Repeat.Daily; ScheduleCalc.WEEKDAYS -> Repeat.Weekdays; else -> Repeat.Custom })
    }
    var customMask by remember { mutableIntStateOf(initial?.daysMask ?: 0) }
    var date by remember { mutableStateOf(initial?.oneTimeEpochDay?.let(LocalDate::ofEpochDay) ?: LocalDate.now()) }
    var durationMin by remember { mutableIntStateOf(initial?.durationMin ?: 0) }
    var fadeInSec by remember { mutableFloatStateOf((initial?.fadeInSec ?: 0).toFloat()) }
    var startVolume by remember { mutableFloatStateOf(initial?.startVolume ?: 0.1f) }
    var repeatTrack by remember { mutableStateOf(initial?.repeatTrack ?: false) }
    var showPicker by remember { mutableStateOf(false) }
    var showPlaylistPicker by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }
    var showDate by remember { mutableStateOf(false) }

    val mask = when (repeat) { Repeat.Once -> 0; Repeat.Daily -> ScheduleCalc.DAILY; Repeat.Weekdays -> ScheduleCalc.WEEKDAYS; Repeat.Custom -> customMask }
    val zonedNow = ZonedDateTime.now()
    val next = ScheduleCalc.nextTrigger(timeState.hour, timeState.minute, mask, if (repeat == Repeat.Once) date.toEpochDay() else null, zonedNow)
    val sourceOk = if (usePlaylist) playlistId != null else track != null
    val valid = sourceOk && next != null && (repeat != Repeat.Custom || customMask != 0)

    val summary = when {
        !sourceOk -> "Choose what to play"
        repeat == Repeat.Custom && customMask == 0 -> "Select at least one day"
        next == null -> "That time has already passed"
        else -> ScheduleCalc.describeDays(mask, if (repeat == Repeat.Once) date.toEpochDay() else null) + " · " + countdownText(zonedNow, next)
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(22.dp)) {
            // Header with a live one-line summary of what will happen.
            Column {
                Text(if (initial == null) "New schedule" else "Edit schedule", style = MaterialTheme.typography.headlineSmall)
                AnimatedContent(summary, transitionSpec = { fadeIn(tween(RxMotion.Medium)) togetherWith fadeOut(tween(RxMotion.Short)) }, label = "summary") {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = if (valid) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            TimeHero(timeState.hour, timeState.minute, is24) { showTime = true }

            Section("What to play") {
                RxSegmented(listOf("Single track", "Playlist"), if (usePlaylist) 1 else 0, { usePlaylist = it == 1 })
                AnimatedContent(usePlaylist, transitionSpec = { rxFadeThrough(reduce) }, label = "source") { isPlaylist ->
                    if (isPlaylist) Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        PickCard(
                            onClick = { showPlaylistPicker = true }, title = playlistName ?: "Choose a playlist", subtitle = if (playlistName == null) "Tap to pick one of your playlists" else "Tap to change",
                            leading = { IconTile(Icons.Rounded.QueueMusic, size = 48.dp) },
                        )
                        ToggleLine("Shuffle playlist", shuffle) { shuffle = it }
                    } else PickCard(
                        onClick = { showPicker = true }, title = track?.title ?: "Choose a track", subtitle = track?.artist ?: "Tap to browse your library",
                        leading = { Artwork(track?.artwork?.let(Uri::parse), Modifier.size(48.dp), corner = 12.dp) },
                    )
                }
            }

            Section("When") {
                RxSegmented(Repeat.entries.map { it.label }, repeat.ordinal, { repeat = Repeat.entries[it] })
                AnimatedVisibility(repeat == Repeat.Once) {
                    PickCard(
                        onClick = { showDate = true }, title = date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy")), subtitle = "Tap to change the date",
                        leading = { IconTile(Icons.Rounded.CalendarMonth, size = 48.dp) },
                    )
                }
                AnimatedVisibility(repeat == Repeat.Custom) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        DayOfWeek.values().forEach { d ->
                            DayDot(d.getDisplayName(TextStyle.NARROW, Locale.getDefault()), (customMask and ScheduleCalc.bit(d)) != 0) { customMask = customMask xor ScheduleCalc.bit(d) }
                        }
                    }
                }
            }

            Section("Playback options") {
                Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OptionHeader("Stop automatically", if (durationMin == 0) "Off" else "After $durationMin min")
                            RxSegmented(DurationOptions.map { if (it == 0) "Off" else "$it min" }, DurationOptions.indexOf(durationMin), { durationMin = DurationOptions[it] })
                        }
                        Column {
                            OptionHeader("Fade-in", if (fadeInSec.toInt() == 0) "Off" else "${fadeInSec.toInt()} s")
                            Slider(fadeInSec, { fadeInSec = it }, valueRange = 0f..60f, steps = 11)
                            AnimatedVisibility(fadeInSec.toInt() > 0) {
                                Column {
                                    OptionHeader("Starting volume", "${(startVolume * 100).toInt()}%")
                                    Slider(startVolume, { startVolume = it }, valueRange = 0f..1f)
                                }
                            }
                        }
                        ToggleLine(if (usePlaylist) "Repeat playlist" else "Repeat this track", repeatTrack) { repeatTrack = it }
                    }
                }
            }

            Button(
                enabled = valid, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(18.dp),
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
            ) { Text(if (initial == null) "Create schedule" else "Save changes", style = MaterialTheme.typography.titleSmall) }
        }
    }

    if (showPicker) TrackPicker(libVm, onDismiss = { showPicker = false }) { t: Track ->
        track = Picked(t.id, t.uri.toString(), t.title, t.artist, t.artworkUri.toString()); showPicker = false
    }
    if (showPlaylistPicker) AlertDialog(
        onDismissRequest = { showPlaylistPicker = false }, title = { Text("Choose a playlist") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (playlists.isEmpty()) Text("Create a playlist in Library → Playlists first.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                playlists.forEach { pl ->
                    TextButton(onClick = { playlistId = pl.id; playlistName = pl.name; showPlaylistPicker = false }) { Text("${pl.name} (${pl.count})") }
                }
            }
        },
        confirmButton = {}, dismissButton = { TextButton(onClick = { showPlaylistPicker = false }) { Text("Close") } },
    )
    if (showTime) AlertDialog(
        onDismissRequest = { showTime = false }, title = { Text("Start time") },
        confirmButton = { TextButton(onClick = { showTime = false }) { Text("Done") } },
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

// ───────────────────────── Building blocks ─────────────────────────

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title.uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 1.sp)
        content()
    }
}

/** Big tappable time; digits slide when the time changes. */
@Composable
private fun TimeHero(hour: Int, minute: Int, is24: Boolean, onClick: () -> Unit) {
    val (big, suffix) = timeParts(hour, minute, is24)
    RxCard(onClick, Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.primaryContainer, shadowElevation = 0.dp) {
        Row(Modifier.padding(horizontal = 24.dp, vertical = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            AnimatedContent(
                big, label = "time-digits",
                transitionSpec = { (slideInVertically(tween(RxMotion.Medium)) { it / 2 } + fadeIn(tween(RxMotion.Medium))) togetherWith (slideOutVertically(tween(RxMotion.Short)) { -it / 2 } + fadeOut(tween(RxMotion.Short))) },
            ) { Text(it, style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onPrimaryContainer) }
            if (suffix != null) Text(suffix, Modifier.padding(start = 8.dp, top = 14.dp), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f))
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                Text("Start time", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Text("Tap to change", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f))
            }
        }
    }
}

@Composable
private fun PickCard(onClick: () -> Unit, title: String, subtitle: String?, leading: @Composable () -> Unit) {
    RxCard(onClick, Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer, shadowElevation = 0.dp) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            leading()
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun DayDot(letter: String, on: Boolean, onToggle: () -> Unit) {
    val bg by animateColorAsState(if (on) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surfaceContainerHigh, tween(180), label = "day-bg")
    val fg by animateColorAsState(if (on) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurfaceVariant, tween(180), label = "day-fg")
    val scale by animateFloatAsState(if (on) 1.08f else 1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "day-scale")
    Box(
        Modifier.size(40.dp).graphicsLayer { scaleX = scale; scaleY = scale }.clip(CircleShape).background(bg)
            .toggleable(value = on, role = Role.Checkbox, onValueChange = { onToggle() }),
        contentAlignment = Alignment.Center,
    ) { Text(letter, style = MaterialTheme.typography.labelLarge, color = fg) }
}

@Composable
private fun OptionHeader(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        AnimatedContent(value, transitionSpec = { fadeIn(tween(RxMotion.Medium)) togetherWith fadeOut(tween(RxMotion.Short)) }, label = "option-value") {
            Text(it, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
        }
    }
}

@Composable
private fun ToggleLine(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().toggleable(value = checked, role = Role.Switch, onValueChange = onChange), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = null)
    }
}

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
