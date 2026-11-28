package com.rxplay.app.feature.scheduler

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rxplay.app.core.designsystem.Artwork
import com.rxplay.app.core.designsystem.EmptyState
import com.rxplay.app.core.designsystem.InfoBanner
import com.rxplay.app.core.designsystem.ScreenGutter
import com.rxplay.app.core.designsystem.ScreenHeader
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
                ScreenHeader(
                    "Schedules",
                    subtitle = if (items.isEmpty()) "Wake up or wind down to your music" else "${items.count { it.entity.enabled }} of ${items.size} active",
                )
                if (!exact) InfoBanner(
                    Icons.Rounded.Warning, "Exact alarms are off, so schedules may start a few minutes late. Allow “Alarms & reminders” for precise timing.",
                    warning = true, actionLabel = "Allow", onAction = { vm.exactSettingsIntent()?.let { runCatching { context.startActivity(it) } } },
                )
                if (items.isEmpty()) {
                    EmptyState(
                        Icons.Rounded.Alarm, "Wake up to your music", "Pick a song and a time — RxPlay starts it for you, even when the app is closed.",
                        actionLabel = "Create a schedule", onAction = { creating = true },
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = padding.calculateBottomPadding() + 96.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(items, key = { it.entity.id }) { item ->
                            ScheduleCard(item, exact, onToggle = { vm.setEnabled(item.entity.id, it) }, onEdit = { editing = item.entity }, onDelete = { vm.delete(item.entity.id) })
                        }
                    }
                }
            }
            if (items.isNotEmpty()) ExtendedFloatingActionButton(
                onClick = { creating = true },
                icon = { Icon(Icons.Rounded.Add, null) }, text = { Text("New schedule") },
                containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = ScreenGutter, bottom = padding.calculateBottomPadding() + 16.dp),
            )
        }
        if (creating || editing != null) {
            ScheduleEditorSheet(initial = editing, onDismiss = { creating = false; editing = null }, onSave = { vm.save(it); creating = false; editing = null })
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScheduleCard(item: ScheduleItem, exact: Boolean, onToggle: (Boolean) -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    val e = item.entity
    val timeFmt = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
    Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 1.dp) {
        Column(Modifier.padding(18.dp)) {
            // Time + recurrence on the left, enable switch on the right.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).alpha(if (e.enabled) 1f else 0.55f)) {
                    Text(LocalTime.of(e.hour, e.minute).format(timeFmt), style = MaterialTheme.typography.headlineMedium)
                    Text(ScheduleCalc.describeDays(e.daysMask, e.oneTimeEpochDay), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = e.enabled, onCheckedChange = onToggle)
            }

            // What will play
            Row(
                Modifier.padding(top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceContainer).padding(10.dp).alpha(if (e.enabled) 1f else 0.55f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Artwork(e.artworkUri?.let(Uri::parse), Modifier.size(48.dp), corner = 14.dp)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(e.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(e.artist.ifBlank { if (e.playlistId != null) "Playlist" else "Unknown artist" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            val options = buildList {
                if (e.durationMin > 0) add("Stops after ${e.durationMin} min")
                if (e.fadeInSec > 0) add("${e.fadeInSec}s fade-in")
                if (e.playlistId != null) add(if (e.shufflePlaylist) "Playlist · shuffle" else "Playlist")
                if (e.repeatTrack) add("Repeat")
                if (!exact) add("Approximate time")
            }
            if (options.isNotEmpty()) FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                options.forEach { OptionChip(it) }
            }

            // Next run + last result
            Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Schedule, null, Modifier.size(18.dp), tint = if (e.enabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    when {
                        !e.enabled -> "Off"
                        item.next == null -> "No upcoming run"
                        else -> "Next: " + item.next.format(DateTimeFormatter.ofPattern("EEE, d MMM")) + ", " + item.next.format(timeFmt)
                    },
                    Modifier.padding(start = 8.dp), style = MaterialTheme.typography.labelLarge,
                    color = if (e.enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item.lastLog?.let { log ->
                val bad = log.status != "STARTED"
                Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.Top) {
                    if (bad) Icon(Icons.Rounded.ErrorOutline, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.tertiary)
                    Text(
                        (if (bad) "Last run failed: " else "Last run: ") + log.message,
                        Modifier.padding(start = if (bad) 8.dp else 0.dp), style = MaterialTheme.typography.bodySmall,
                        color = if (bad) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            HorizontalDivider(Modifier.padding(top = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onEdit) { Icon(Icons.Rounded.Edit, null, Modifier.size(18.dp)); Text("  Edit") }
                TextButton(onClick = onDelete, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.tertiary)) {
                    Icon(Icons.Rounded.Delete, null, Modifier.size(18.dp)); Text("  Delete")
                }
            }
        }
    }
}

@Composable
private fun OptionChip(text: String) {
    Text(
        text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(horizontal = 12.dp, vertical = 6.dp),
    )
}
