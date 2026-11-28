package com.rxplay.app.feature.scheduler

import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rxplay.app.core.designsystem.Artwork
import com.rxplay.app.core.permissions.AudioPermissionGate
import com.rxplay.app.data.local.ScheduleEntity
import com.rxplay.app.scheduler.ScheduleCalc
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun ScheduleScreen(padding: PaddingValues, vm: ScheduleViewModel = hiltViewModel()) {
    AudioPermissionGate {
        val items by vm.items.collectAsStateWithLifecycle()
        val exact by vm.exactAllowed.collectAsStateWithLifecycle()
        val context = LocalContext.current
        var editing by remember { mutableStateOf<ScheduleEntity?>(null) }
        var creating by remember { mutableStateOf(false) }

        LifecycleResumeEffect(Unit) { vm.refreshPermission(); onPauseOrDispose { } }

        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                Text("Schedules", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(start = 20.dp, top = 20.dp, bottom = 8.dp))
                if (!exact) ExactAlarmBanner { vm.exactSettingsIntent()?.let { runCatching { context.startActivity(it) } } }
                if (items.isEmpty()) {
                    Column(Modifier.fillMaxSize().padding(32.dp), Arrangement.Center, Alignment.CenterHorizontally) {
                        Icon(Icons.Rounded.Alarm, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(40.dp))
                        Spacer(Modifier.height(12.dp))
                        Text("Wake up to your music", style = MaterialTheme.typography.titleMedium)
                        Text("Pick a track and a time — RxPlay starts it for you.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = padding.calculateBottomPadding() + 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(items, key = { it.entity.id }) { item ->
                            ScheduleCard(item, exact, onToggle = { vm.setEnabled(item.entity.id, it) }, onEdit = { editing = item.entity }, onDelete = { vm.delete(item.entity.id) })
                        }
                    }
                }
            }
            FloatingActionButton(
                onClick = { creating = true },
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = padding.calculateBottomPadding() + 16.dp),
            ) { Icon(Icons.Rounded.Add, "New schedule") }
        }
        if (creating || editing != null) {
            ScheduleEditorSheet(initial = editing, onDismiss = { creating = false; editing = null }, onSave = { vm.save(it); creating = false; editing = null })
        }
    }
}

@Composable
private fun ExactAlarmBanner(onAllow: () -> Unit) {
    Surface(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.primaryContainer) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Warning, null, tint = MaterialTheme.colorScheme.tertiary)
            Text(
                "Exact alarms are off, so schedules may start a few minutes late. Allow “Alarms & reminders” for precise timing.",
                Modifier.weight(1f).padding(horizontal = 12.dp), style = MaterialTheme.typography.bodySmall,
            )
            TextButton(onClick = onAllow) { Text("Allow") }
        }
    }
}

@Composable
private fun ScheduleCard(item: ScheduleItem, exact: Boolean, onToggle: (Boolean) -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    val e = item.entity
    val timeFmt = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp, shadowElevation = 2.dp) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Artwork(e.artworkUri?.let(Uri::parse), Modifier.size(56.dp), corner = 14.dp)
                Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                    Text(LocalTime.of(e.hour, e.minute).format(timeFmt), style = MaterialTheme.typography.headlineSmall)
                    Text(e.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                    Text(ScheduleCalc.describeDays(e.daysMask, e.oneTimeEpochDay), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = e.enabled, onCheckedChange = onToggle)
            }
            Spacer(Modifier.height(10.dp))
            val options = buildList {
                if (e.durationMin > 0) add("Stops after ${e.durationMin} min")
                if (e.fadeInSec > 0) add("${e.fadeInSec}s fade-in")
                if (e.playlistId != null) add(if (e.shufflePlaylist) "Playlist · shuffle" else "Playlist")
                if (e.repeatTrack) add("Repeat")
                if (!exact) add("Approximate time")
            }
            if (options.isNotEmpty()) Text(options.joinToString(" · "), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                when {
                    !e.enabled -> "Off"
                    item.next == null -> "No upcoming run"
                    else -> "Next: " + item.next.format(DateTimeFormatter.ofPattern("EEE, d MMM")) + ", " + item.next.format(timeFmt)
                },
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary,
            )
            item.lastLog?.let { log ->
                val bad = log.status != "STARTED"
                Text(
                    (if (bad) "Last run failed: " else "Last run: ") + log.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (bad) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                IconButton(onClick = onEdit) { Icon(Icons.Rounded.Edit, "Edit schedule") }
                IconButton(onClick = onDelete) { Icon(Icons.Rounded.Delete, "Delete schedule") }
            }
        }
    }
}
