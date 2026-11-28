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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rxplay.app.BuildConfig
import com.rxplay.app.R
import com.rxplay.app.core.permissions.AudioPermission
import com.rxplay.app.core.util.SleepDefaults
import com.rxplay.app.core.util.ThemeMode
import com.rxplay.app.playback.RxQuickSettingsTile

private enum class Page { Main, Equalizer, Diagnostics }

@Composable
fun SettingsScreen(padding: PaddingValues) {
    var page by rememberSaveable { mutableStateOf(Page.Main) }
    BackHandler(enabled = page != Page.Main) { page = Page.Main }
    when (page) {
        Page.Main -> SettingsMain(padding, openEqualizer = { page = Page.Equalizer }, openDiagnostics = { page = Page.Diagnostics })
        Page.Equalizer -> EqualizerScreen(padding, onBack = { page = Page.Main })
        Page.Diagnostics -> DiagnosticsScreen(padding, onBack = { page = Page.Main })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsMain(padding: PaddingValues, openEqualizer: () -> Unit, openDiagnostics: () -> Unit, vm: SettingsViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val theme by vm.themeMode.collectAsStateWithLifecycle()
    val resume by vm.resumeQueue.collectAsStateWithLifecycle()
    val sleep by vm.sleepDefaults.collectAsStateWithLifecycle()
    val trackCount by vm.trackCount.collectAsStateWithLifecycle()
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()

    // Permission states can change while we are in system settings, so re-read on resume.
    var audioGranted by remember { mutableStateOf(AudioPermission.isGranted(context)) }
    var notificationsOn by remember { mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        audioGranted = AudioPermission.isGranted(context)
        notificationsOn = NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notificationsOn = NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    SettingsPage("Settings", padding) {
        SectionCard("Appearance") {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(Icons.Rounded.Palette)
                    Text("Theme", Modifier.padding(start = 14.dp), style = MaterialTheme.typography.bodyLarge)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { m ->
                        FilterChip(selected = theme == m, onClick = { vm.setTheme(m) }, label = { Text(m.label) })
                    }
                }
            }
        }

        SectionCard("Playback") {
            SwitchRow(Icons.Rounded.History, "Resume last queue", "Restore your songs and position (paused) when RxPlay opens.", resume, vm::setResumeQueue)
            RowDivider()
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(Icons.Rounded.Bedtime)
                    Column(Modifier.padding(start = 14.dp)) {
                        Text("Default sleep timer", style = MaterialTheme.typography.bodyLarge)
                        Text("Highlighted in the player's sleep timer.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SleepDefaults.OPTIONS.forEach { m ->
                        FilterChip(selected = sleep.minutes == m, onClick = { vm.setSleepMinutes(m) }, label = { Text("$m min") })
                    }
                }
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
                onClick = if (audioGranted && !refreshing) vm::refreshLibrary else null, showChevron = false,
            ) {
                if (refreshing) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp)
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
            SettingRow(Icons.Rounded.HealthAndSafety, "Schedule diagnostics", "Check exact alarms, battery limits and recent missed schedules.", onClick = openDiagnostics)
        }

        SectionCard("About") {
            SettingRow(Icons.Rounded.Info, "RxPlay", "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            RowDivider()
            SettingRow(Icons.Rounded.PhoneAndroid, "This device", "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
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
