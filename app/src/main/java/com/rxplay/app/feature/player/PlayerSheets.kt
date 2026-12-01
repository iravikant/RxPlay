package com.rxplay.app.feature.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rxplay.app.core.designsystem.Artwork
import com.rxplay.app.core.util.formatDuration

/** Top-right of the full player: sleep timer · queue. */
@Composable
fun PlayerTopActions(vm: PlayerViewModel) {
    val sleep by vm.sleepRemaining.collectAsStateWithLifecycle()
    var showQueue by remember { mutableStateOf(false) }
    var showSleep by remember { mutableStateOf(false) }
    val muted = MaterialTheme.colorScheme.onSurface

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        GlassChip(onClick = { showSleep = true }, label = "Sleep timer", active = sleep != null) {
            Icon(Icons.Rounded.Bedtime, null, Modifier.size(20.dp), tint = if (sleep != null) MaterialTheme.colorScheme.secondary else muted)
            sleep?.let { Text(formatDuration(it), Modifier.padding(start = 6.dp), style = MaterialTheme.typography.labelSmall) }
        }
        GlassChip(onClick = { showQueue = true }, label = "Queue") {
            Icon(Icons.AutoMirrored.Rounded.QueueMusic, null, Modifier.size(20.dp), tint = muted)
        }
    }
    if (showQueue) QueueSheet(vm) { showQueue = false }
    if (showSleep) SleepDialog(vm, active = sleep != null) { showSleep = false }
}

/** Sits between the artwork and the track title: speed · favorite · stop. */
@Composable
fun PlayerQuickActions(
    vm: PlayerViewModel,
    mediaId: String?,
    speed: Float,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    var showSpeed by remember { mutableStateOf(false) }
    val isFav = mediaId?.toLongOrNull()?.let { it in favs } == true
    val muted = MaterialTheme.colorScheme.onSurface

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            GlassChip(onClick = { showSpeed = true }, label = "Playback speed ${speedLabel(speed)}", active = speed != 1f) {
                Text(speedLabel(speed), style = MaterialTheme.typography.labelLarge)
            }
            DropdownMenu(expanded = showSpeed, onDismissRequest = { showSpeed = false }) {
                listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f).forEach { sp ->
                    DropdownMenuItem(
                        text = { Text(speedLabel(sp), fontWeight = if (sp == speed) FontWeight.Bold else FontWeight.Normal) },
                        trailingIcon = { if (sp == speed) Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.secondary) },
                        onClick = { vm.setSpeed(sp); showSpeed = false },
                    )
                }
            }
        }
        GlassChip(
            onClick = vm::toggleFavorite,
            label = if (isFav) "Remove favorite" else "Add favorite",
            active = isFav,
            activeTint = MaterialTheme.colorScheme.tertiary,
        ) {
            Icon(
                if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, null, Modifier.size(20.dp),
                tint = if (isFav) MaterialTheme.colorScheme.tertiary else muted,
            )
        }
        GlassChip(onClick = onStop, label = "Stop playback") {
            Icon(Icons.Rounded.Stop, null, Modifier.size(20.dp), tint = muted)
        }
    }
}

private fun speedLabel(sp: Float) = "${if (sp % 1f == 0f) sp.toInt().toString() else sp.toString().trimEnd('0')}x"

@Composable
private fun GlassChip(
    onClick: () -> Unit,
    label: String,
    active: Boolean = false,
    activeTint: Color = MaterialTheme.colorScheme.secondary,
    content: @Composable RowScope.() -> Unit,
) {
    val bg by animateColorAsState(
        if (active) activeTint.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
        label = "chip-bg",
    )
    Row(
        Modifier.height(40.dp).clip(CircleShape).background(bg).clickable(onClick = onClick, role = Role.Button)
            .semantics { contentDescription = label }.padding(horizontal = 11.dp).defaultMinSize(minWidth = 18.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, content = content,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QueueSheet(vm: PlayerViewModel, onDismiss: () -> Unit) {
    val q by vm.queue.collectAsStateWithLifecycle()
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Up next · ${q.items.size}", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            TextButton(onClick = { vm.clearQueue(); onDismiss() }) { Text("Clear") }
        }
        LazyColumn {
            itemsIndexed(q.items, key = { i, it -> "$i-${it.mediaId}" }) { i, item ->
                val current = i == q.currentIndex
                Row(
                    Modifier.fillMaxWidth().clickable { vm.playQueueIndex(i) }.padding(horizontal = 20.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Artwork(item.artworkUri, Modifier.size(44.dp), corner = 10.dp)
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(
                            item.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            color = if (current) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
                        )
                        Text(item.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = { vm.moveQueueItem(i, i - 1) }, enabled = i > 0) { Icon(Icons.Rounded.KeyboardArrowUp, "Move up") }
                    IconButton(onClick = { vm.moveQueueItem(i, i + 1) }, enabled = i < q.items.lastIndex) { Icon(Icons.Rounded.KeyboardArrowDown, "Move down") }
                    IconButton(onClick = { vm.removeQueueItem(i) }) { Icon(Icons.Rounded.Close, "Remove") }
                }
            }
        }
    }
}

@Composable
private fun SleepDialog(vm: PlayerViewModel, active: Boolean, onDismiss: () -> Unit) {
    val defaults by vm.sleepDefaults.collectAsStateWithLifecycle()
    var fade by remember(defaults.fadeOut) { mutableStateOf(defaults.fadeOut) }
    var custom by remember { mutableStateOf("") }
    val customMinutes = custom.toIntOrNull()?.takeIf { it in 1..720 }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sleep timer") },
        text = {
            Column {
                listOf(5, 10, 15, 30, 60).forEach { m ->
                    TextButton(onClick = { vm.startSleepTimer(m, fade); onDismiss() }) {
                        Text(if (m == defaults.minutes) "$m minutes  ★ default" else "$m minutes")
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        custom, { custom = it.filter(Char::isDigit).take(3) }, singleLine = true,
                        label = { Text("Custom (min)") }, modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                    Spacer(Modifier.width(8.dp))
                    TextButton(enabled = customMinutes != null, onClick = { vm.startSleepTimer(customMinutes!!, fade); onDismiss() }) { Text("Start") }
                }
                Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Fade out", Modifier.weight(1f)); Switch(fade, { fade = it })
                }
            }
        },
        confirmButton = { if (active) TextButton(onClick = { vm.cancelSleepTimer(); onDismiss() }) { Text("Turn off") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

/** Sleep-timer dialog for callers outside this file (the redesigned player's "Sleep" tile). */
@Composable
fun PlayerSleepDialog(vm: PlayerViewModel, onDismiss: () -> Unit) {
    val sleep by vm.sleepRemaining.collectAsStateWithLifecycle()
    SleepDialog(vm, active = sleep != null, onDismiss = onDismiss)
}
