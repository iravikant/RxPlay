package com.rxplay.app.feature.settings

import android.Manifest
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.drawable.Icon as PlatformIcon
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rxplay.app.BuildConfig
import com.rxplay.app.R
import com.rxplay.app.core.designsystem.RxMotion
import com.rxplay.app.core.designsystem.RxSegmented
import com.rxplay.app.core.designsystem.rememberRxReduceMotion
import com.rxplay.app.core.designsystem.rxDrillTransition
import com.rxplay.app.core.designsystem.rxStaggerIn
import com.rxplay.app.core.permissions.AudioPermission
import com.rxplay.app.core.util.SleepDefaults
import com.rxplay.app.playback.RxQuickSettingsTile
import com.rxplay.app.scheduler.DiagLevel

private enum class Page { Main, Equalizer, Diagnostics }

@Composable
fun SettingsScreen(padding: PaddingValues) {
    var page by rememberSaveable { mutableStateOf(Page.Main) }
    val reduceMotion = rememberRxReduceMotion()
    BackHandler(enabled = page != Page.Main) { page = Page.Main }
    // Drilling into Equalizer / Diagnostics slides in; going back slides out.
    AnimatedContent(
        targetState = page, label = "settings-pages",
        transitionSpec = { rxDrillTransition(forward = targetState != Page.Main, reduce = reduceMotion) },
    ) { p ->
        when (p) {
            Page.Main -> SettingsMain(padding, openEqualizer = { page = Page.Equalizer }, openDiagnostics = { page = Page.Diagnostics })
            Page.Equalizer -> EqualizerScreen(padding, onBack = { page = Page.Main })
            Page.Diagnostics -> DiagnosticsScreen(padding, onBack = { page = Page.Main })
        }
    }
}

@Composable
private fun SettingsMain(
    padding: PaddingValues, openEqualizer: () -> Unit, openDiagnostics: () -> Unit,
    vm: SettingsViewModel = hiltViewModel(), diagVm: DiagnosticsViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val theme by vm.themeMode.collectAsStateWithLifecycle()
    val resume by vm.resumeQueue.collectAsStateWithLifecycle()
    val sleep by vm.sleepDefaults.collectAsStateWithLifecycle()
    val trackCount by vm.trackCount.collectAsStateWithLifecycle()
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    val diag by diagVm.state.collectAsStateWithLifecycle()

    // Permission states can change while we are in system settings, so re-read on resume.
    var audioGranted by remember { mutableStateOf(AudioPermission.isGranted(context)) }
    var notificationsOn by remember { mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        audioGranted = AudioPermission.isGranted(context)
        notificationsOn = NotificationManagerCompat.from(context).areNotificationsEnabled()
        diagVm.refresh()
    }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notificationsOn = NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    SettingsPage("Settings", padding) {
        SettingsHero(
            title = "RxPlay", subtitle = "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
            stats = listOf(
                HeroStat("Music", if (audioGranted) "Allowed" else "Off", audioGranted),
                HeroStat("Alerts", if (notificationsOn) "On" else "Off", notificationsOn),
                HeroStat("Library", trackCount?.let { "$it songs" } ?: "—", trackCount != null),
            ),
            modifier = Modifier.rxStaggerIn(rememberSectionIndex() + 1),
        )

        SectionCard("Appearance") {
            ThemeSelector(selected = theme, onSelect = vm::setTheme)
        }

        SectionCard("Playback") {
            SwitchRow(Icons.Rounded.History, "Resume last queue", "Restore your songs and position (paused) when RxPlay opens.", resume, vm::setResumeQueue)
            RowDivider()
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(Icons.Rounded.Bedtime, accent = true)
                    Column(Modifier.padding(start = 14.dp)) {
                        Text("Default sleep timer", style = MaterialTheme.typography.bodyLarge)
                        Text("Highlighted in the player's sleep timer.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                RxSegmented(
                    options = SleepDefaults.OPTIONS.map { "$it min" },
                    selectedIndex = SleepDefaults.OPTIONS.indexOf(sleep.minutes),
                    onSelect = { vm.setSleepMinutes(SleepDefaults.OPTIONS[it]) },
                )
            }
            RowDivider()
            SwitchRow(Icons.Rounded.VolumeDown, "Fade out at the end", "Lower the volume gently before the timer stops playback.", sleep.fadeOut, vm::setSleepFade)
            RowDivider()
            SettingRow(Icons.Rounded.Equalizer, "Equalizer", "Bands, presets, bass boost and surround.", onClick = openEqualizer)
        }

        SectionCard("Library & storage") {
            SettingRow(
                Icons.Rounded.Refresh, "Refresh music library",
                when { refreshing -> "Scanning…"; trackCount != null -> "$trackCount songs found"; else -> "Not loaded yet" },
                onClick = if (audioGranted && !refreshing) vm::refreshLibrary else null, showChevron = false, iconAccent = refreshing,
            ) {
                AnimatedContent(refreshing, transitionSpec = { fadeIn(tween(RxMotion.Medium)) togetherWith fadeOut(tween(RxMotion.Short)) }, label = "refresh-trailing") { busy ->
                    if (busy) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp, color = MaterialTheme.colorScheme.secondary)
                    else Text("Rescan", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            AnimatedVisibility(refreshing) {
                LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).clip(CircleShape), color = MaterialTheme.colorScheme.secondary)
            }
            RowDivider()
            SettingRow(
                Icons.Rounded.FolderOpen, "Music access",
                if (audioGranted) "RxPlay can read your audio files. No broad storage access is requested." else "Allow audio access to see your music.",
                onClick = { AudioPermission.openAppSettings(context) },
            ) { StatusPill(if (audioGranted) "Allowed" else "Off", audioGranted) }
        }

        SectionCard("Notifications & Quick Settings") {
            SettingRow(
                Icons.Rounded.Notifications, "Playback notification",
                if (notificationsOn) "Controls show in the notification shade and on the lock screen." else "Playback works without it, but the controls may be hidden.",
                onClick = {
                    if (!notificationsOn && Build.VERSION.SDK_INT >= 33) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else openNotificationSettings(context)
                },
            ) { StatusPill(if (notificationsOn) "On" else "Off", notificationsOn) }
            RowDivider()
            SettingRow(
                Icons.Rounded.Tune, "Quick Settings tile",
                if (Build.VERSION.SDK_INT >= 33) "Play or pause RxPlay from the notification shade."
                else "Swipe down twice, tap the pencil, and drag RxPlay into your tiles.",
                onClick = if (Build.VERSION.SDK_INT >= 33) ({ requestAddTile(context) }) else null,
                showChevron = Build.VERSION.SDK_INT >= 33,
            )
        }

        SectionCard("Schedules") {
            val (diagText, diagTone) = when (diag.overall) {
                DiagLevel.Ok -> "Healthy" to PillTone.Good
                DiagLevel.Info -> "OK" to PillTone.Neutral
                DiagLevel.Warning -> "Check" to PillTone.Warn
                DiagLevel.Error -> "Fix now" to PillTone.Bad
            }
            val pill: (@Composable () -> Unit)? = if (diag.loaded) ({ StatusPill(diagText, diagTone) }) else null
            SettingRow(
                Icons.Rounded.HealthAndSafety, "Schedule diagnostics", "Check exact alarms, battery limits and recent missed schedules.",
                onClick = openDiagnostics, trailing = pill,
            )
        }

        SectionCard("About") {
            var expanded by rememberSaveable { mutableStateOf(false) }
            val turn by animateFloatAsState(if (expanded) 180f else 0f, tween(RxMotion.Medium), label = "chevron-turn")
            SettingRow(
                Icons.Rounded.Info, "RxPlay", "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                onClick = { expanded = !expanded }, showChevron = false, iconAccent = expanded,
            ) { Icon(Icons.Rounded.ExpandMore, if (expanded) "Hide device details" else "Show device details", Modifier.graphicsLayer { rotationZ = turn }, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
            AnimatedVisibility(expanded) {
                Column {
                    RowDivider()
                    SettingRow(Icons.Rounded.PhoneAndroid, "This device", "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                }
            }
            RowDivider()
            SettingRow(Icons.Rounded.SmartDisplay, "YouTube", "Videos play in YouTube's official embedded player and only while visible. For background audio use the YouTube app.")
        }
    }
}

private fun openNotificationSettings(context: android.content.Context) {
    val i = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(i) }
}

private fun requestAddTile(context: android.content.Context) {
    if (Build.VERSION.SDK_INT < 33) return
    runCatching {
        context.getSystemService(StatusBarManager::class.java).requestAddTileService(
            ComponentName(context, RxQuickSettingsTile::class.java), "RxPlay",
            PlatformIcon.createWithResource(context, R.drawable.ic_tile), context.mainExecutor,
        ) { }
    }
}
