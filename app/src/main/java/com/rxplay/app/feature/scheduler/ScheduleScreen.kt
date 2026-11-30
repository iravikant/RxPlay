package com.rxplay.app.feature.scheduler

import android.net.Uri
import android.text.format.DateFormat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rxplay.app.core.designsystem.Artwork
import com.rxplay.app.core.designsystem.RxCard
import com.rxplay.app.core.designsystem.RxGradients
import com.rxplay.app.core.designsystem.RxMotion
import com.rxplay.app.core.designsystem.rxAnimatedGradient
import com.rxplay.app.core.designsystem.rxGlow
import com.rxplay.app.core.designsystem.rxPopIn
import com.rxplay.app.core.designsystem.rxStaggerIn
import com.rxplay.app.core.permissions.AudioPermissionGate
import com.rxplay.app.data.local.ScheduleEntity
import com.rxplay.app.scheduler.ScheduleCalc
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

private val Success = Color(0xFF5E9B72)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(padding: PaddingValues, vm: ScheduleViewModel = hiltViewModel()) {
    AudioPermissionGate {
        val items by vm.items.collectAsStateWithLifecycle()
        val exact by vm.exactAllowed.collectAsStateWithLifecycle()
        val context = LocalContext.current
        val is24 = remember { DateFormat.is24HourFormat(context) }
        val listState = rememberLazyListState()
        val snackbar = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()
        var editing by remember { mutableStateOf<ScheduleEntity?>(null) }
        var creating by remember { mutableStateOf(false) }

        LifecycleResumeEffect(Unit) { vm.refreshPermission(); onPauseOrDispose { } }
        // Keeps the countdown fresh without recomposing every frame.
        val now by produceState(ZonedDateTime.now()) { while (true) { delay(30_000); value = ZonedDateTime.now() } }

        val upcoming = remember(items) { items.filter { it.entity.enabled && it.next != null }.sortedBy { it.next!!.toInstant() } }
        val paused = remember(items) { items.filter { !it.entity.enabled || it.next == null } }
        val hero = upcoming.firstOrNull()
        val later = upcoming.drop(1)
        val fabExpanded by remember { derivedStateOf { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset < 60 } }

        fun delete(item: ScheduleItem) {
            vm.delete(item.entity.id)
            scope.launch {
                snackbar.currentSnackbarData?.dismiss()
                if (snackbar.showSnackbar("Schedule deleted", actionLabel = "Undo", duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) vm.save(item.entity)
            }
        }

        Box(Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState, modifier = Modifier.fillMaxSize().statusBarsPadding(),
                contentPadding = PaddingValues(bottom = padding.calculateBottomPadding() + 112.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item(key = "header") {
                    Column(Modifier.rxStaggerIn(0).padding(start = 20.dp, end = 20.dp, top = 24.dp)) {
                        Text("Schedules", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onBackground)
                        Text(
                            if (items.isEmpty()) "Play your music automatically" else "Your automatic playback, at a glance",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (items.isNotEmpty()) item(key = "stats") {
                    Row(Modifier.rxStaggerIn(1).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatChip("Active", upcoming.size.toString(), Modifier.weight(1f))
                        StatChip("Paused", paused.size.toString(), Modifier.weight(1f))
                        StatChip("Next", hero?.next?.let { countdownText(now, it).removePrefix("in ") } ?: "—", Modifier.weight(1f))
                    }
                }

                if (!exact) item(key = "banner") { ExactAlarmBanner(Modifier.rxStaggerIn(2)) { vm.exactSettingsIntent()?.let { runCatching { context.startActivity(it) } } } }

                if (items.isEmpty()) item(key = "empty") { EmptyHero(Modifier.rxStaggerIn(1)) { creating = true } }

                hero?.let { h -> item(key = "hero") { NextUpHero(h, now, is24, Modifier.animateItem().rxStaggerIn(2)) { editing = h.entity } } }

                if (later.isNotEmpty()) item(key = "label-later") { SectionLabel("Later") }
                itemsIndexed(later, key = { _, row -> row.entity.id }) { index, item ->
                    SwipeableCard(item, exact, is24, Modifier.animateItem().rxStaggerIn(index + 3), { vm.setEnabled(item.entity.id, it) }, { editing = item.entity }, { delete(item) })
                }

                if (paused.isNotEmpty()) item(key = "label-paused") { SectionLabel("Paused") }
                itemsIndexed(paused, key = { _, row -> row.entity.id }) { index, item ->
                    SwipeableCard(item, exact, is24, Modifier.animateItem().rxStaggerIn(index + 3), { vm.setEnabled(item.entity.id, it) }, { editing = item.entity }, { delete(item) })
                }
            }

            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = padding.calculateBottomPadding() + 84.dp))
            ExtendedFloatingActionButton(
                onClick = { creating = true }, expanded = fabExpanded,
                icon = { Icon(Icons.Rounded.Add, null) }, text = { Text("New schedule") },
                containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = padding.calculateBottomPadding() + 16.dp),
            )
        }

        if (creating || editing != null) {
            ScheduleEditorSheet(initial = editing, onDismiss = { creating = false; editing = null }, onSave = { vm.save(it); creating = false; editing = null })
        }
    }
}

@Composable
private fun SectionLabel(text: String) =
    Text(text.uppercase(), Modifier.padding(start = 24.dp, top = 8.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 1.sp)

/** Number/label tile; the value slides vertically when it changes. */
@Composable
private fun StatChip(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(modifier, shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            AnimatedContent(
                targetState = value, label = "stat-$label",
                transitionSpec = { (slideInVertically(tween(RxMotion.Medium)) { it / 2 } + fadeIn(tween(RxMotion.Medium))) togetherWith (slideOutVertically(tween(RxMotion.Short)) { -it / 2 } + fadeOut(tween(RxMotion.Short))) },
            ) { Text(it, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ───────────────────────── Next-up hero ─────────────────────────

@Composable
private fun NextUpHero(item: ScheduleItem, now: ZonedDateTime, is24: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val e = item.entity
    val next = item.next ?: return
    val (big, suffix) = timeParts(next.hour, next.minute, is24)
    RxCard(onClick, modifier.padding(horizontal = 16.dp).fillMaxWidth(), shape = RoundedCornerShape(28.dp), color = Color.Transparent, shadowElevation = 4.dp) {
        // Living gradient + a soft corner glow (fades out, so it can never sit on top of the text).
        Box(Modifier.rxAnimatedGradient().rxGlow(alpha = 0.16f, anchorX = 1f, anchorY = 0f, radius = 220.dp)) {
            Column(Modifier.padding(start = 24.dp, top = 24.dp, end = 24.dp, bottom = 24.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("NEXT UP", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.75f), letterSpacing = 1.sp)
                    Spacer(Modifier.width(10.dp))
                    AnimatedContent(
                        targetState = countdownText(now, next), label = "countdown",
                        transitionSpec = { ((slideInVertically(tween(RxMotion.Medium)) { it } + fadeIn(tween(RxMotion.Medium))) togetherWith (slideOutVertically(tween(RxMotion.Short)) { -it } + fadeOut(tween(RxMotion.Short)))).using(SizeTransform(clip = false)) },
                    ) { text ->
                        Text(
                            text, style = MaterialTheme.typography.labelMedium, color = Color.White, maxLines = 1,
                            modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.18f)).padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
                Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.Bottom) {
                    Text(big, style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.SemiBold, color = Color.White)
                    if (suffix != null) Text(suffix, Modifier.padding(start = 8.dp, bottom = 10.dp), style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.85f))
                }
                Text(next.format(DateTimeFormatter.ofPattern("EEEE, d MMMM")), style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.85f))
                Row(Modifier.padding(top = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Artwork(e.artworkUri?.let(Uri::parse), Modifier.size(48.dp), corner = 14.dp)
                    Column(Modifier.padding(start = 14.dp)) {
                        Text(e.title, style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(ScheduleCalc.describeDays(e.daysMask, e.oneTimeEpochDay), style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.8f))
                    }
                }
            }
        }
    }
}

// ───────────────────────── Cards ─────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableCard(item: ScheduleItem, exact: Boolean, is24: Boolean, modifier: Modifier, onToggle: (Boolean) -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    val state = rememberSwipeToDismissBoxState(confirmValueChange = { if (it == SwipeToDismissBoxValue.EndToStart) { onDelete(); true } else false })
    SwipeToDismissBox(
        state = state, modifier = modifier.padding(horizontal = 16.dp), enableDismissFromStartToEnd = false,
        backgroundContent = {
            val armed = state.targetValue == SwipeToDismissBoxValue.EndToStart
            val bg by animateColorAsState(if (armed) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.tertiary.copy(alpha = 0.22f), tween(160), label = "swipe-bg")
            val pop by animateFloatAsState(if (armed) 1.2f else 0.9f, tween(160), label = "swipe-icon")
            Box(Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp)).background(bg).padding(end = 26.dp), contentAlignment = Alignment.CenterEnd) {
                Icon(Icons.Rounded.Delete, "Delete schedule", Modifier.graphicsLayer { scaleX = pop; scaleY = pop }, tint = MaterialTheme.colorScheme.onTertiary)
            }
        },
    ) { ScheduleCard(item, exact, is24, onToggle, onEdit, onDelete) }
}

@Composable
private fun ScheduleCard(item: ScheduleItem, exact: Boolean, is24: Boolean, onToggle: (Boolean) -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    val e = item.entity
    val (big, suffix) = timeParts(e.hour, e.minute, is24)
    val dim by animateFloatAsState(if (e.enabled) 1f else 0.55f, tween(250), label = "dim")
    var menu by remember { mutableStateOf(false) }

    RxCard(onEdit, Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), shadowElevation = 1.dp) {
        Column(Modifier.padding(start = 18.dp, top = 18.dp, end = 12.dp, bottom = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Artwork(e.artworkUri?.let(Uri::parse), Modifier.size(56.dp).alpha(dim), corner = 16.dp)
                Column(Modifier.weight(1f).padding(horizontal = 14.dp).alpha(dim)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(big, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
                        if (suffix != null) Text(suffix, Modifier.padding(start = 4.dp, bottom = 4.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(e.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Switch(checked = e.enabled, onCheckedChange = onToggle, modifier = Modifier.padding(end = 6.dp))
            }

            Spacer(Modifier.height(14.dp))
            Column(Modifier.padding(end = 6.dp).alpha(dim)) {
                if (e.daysMask == 0) Pill(ScheduleCalc.describeDays(0, e.oneTimeEpochDay), MaterialTheme.colorScheme.secondary) else WeekStrip(e.daysMask)
                val options = buildList {
                    if (e.playlistId != null) add(if (e.shufflePlaylist) "Playlist · shuffle" else "Playlist")
                    if (e.durationMin > 0) add("Stops after ${e.durationMin} min")
                    if (e.fadeInSec > 0) add("${e.fadeInSec}s fade-in")
                    if (e.repeatTrack) add("Repeat")
                }
                if (options.isNotEmpty() || (!exact && e.enabled)) {
                    FlowRowCompat(Modifier.padding(top = 10.dp)) {
                        options.forEach { Pill(it, MaterialTheme.colorScheme.onSurfaceVariant) }
                        if (!exact && e.enabled) Pill("Approximate time", MaterialTheme.colorScheme.tertiary, icon = true)
                    }
                }
            }

            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    val status = when {
                        !e.enabled -> "Paused"
                        item.next == null -> "No upcoming run"
                        else -> "Next: " + item.next.format(DateTimeFormatter.ofPattern("EEE, d MMM")) + " · " + item.next.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
                    }
                    AnimatedContent(status, transitionSpec = { fadeIn(tween(RxMotion.Medium)) togetherWith fadeOut(tween(RxMotion.Short)) }, label = "status") {
                        Text(it, style = MaterialTheme.typography.labelLarge, color = if (e.enabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    item.lastLog?.let { log ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(7.dp).clip(CircleShape).background(if (log.status == "STARTED") Success else MaterialTheme.colorScheme.tertiary))
                            Text("  Last run: ${log.message}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "More options") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Edit") }, leadingIcon = { Icon(Icons.Rounded.Edit, null) }, onClick = { menu = false; onEdit() })
                        DropdownMenuItem(text = { Text("Delete") }, leadingIcon = { Icon(Icons.Rounded.Delete, null) }, onClick = { menu = false; onDelete() })
                    }
                }
            }
        }
    }
}

/** Wraps pills onto a second line on narrow screens without needing experimental FlowRow. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowRowCompat(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { content() }
}

/** M T W T F S S: active days fill with amber and pop in one after another. */
@Composable
private fun WeekStrip(mask: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        activeDays(mask).forEachIndexed { i, (day, on) ->
            val bg by animateColorAsState(if (on) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f), tween(200), label = "day-bg")
            Box(Modifier.rxPopIn(i).size(30.dp).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
                Text(
                    day.getDisplayName(TextStyle.NARROW, Locale.getDefault()), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold,
                    color = if (on) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun Pill(text: String, tint: Color, icon: Boolean = false) {
    Row(Modifier.clip(CircleShape).background(tint.copy(alpha = 0.12f)).padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon) { Icon(Icons.Rounded.WarningAmber, null, Modifier.size(13.dp), tint = tint); Spacer(Modifier.width(4.dp)) }
        Text(text, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1)
    }
}

// ───────────────────────── Banner & empty state ─────────────────────────

@Composable
private fun ExactAlarmBanner(modifier: Modifier, onAllow: () -> Unit) {
    Surface(modifier.fillMaxWidth().padding(horizontal = 16.dp), shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.12f)) {
        Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.WarningAmber, null, tint = MaterialTheme.colorScheme.tertiary)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text("Exact timing is off", style = MaterialTheme.typography.titleSmall)
                Text("Schedules may start a few minutes late. Allow “Alarms & reminders” for precise timing.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = onAllow) { Text("Allow") }
        }
    }
}

@Composable
private fun EmptyHero(modifier: Modifier, onCreate: () -> Unit) {
    Column(modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(104.dp).clip(CircleShape).background(RxGradients.accent), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Alarm, null, Modifier.size(46.dp), tint = Color.White)
        }
        Spacer(Modifier.height(24.dp))
        Text("Wake up to your music", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
        Text(
            "Pick a song or playlist, a time and the days. RxPlay starts it for you, with an optional fade-in and auto-stop.",
            Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onCreate) { Icon(Icons.Rounded.Add, null, Modifier.size(18.dp)); Text("  Create schedule") }
    }
}
