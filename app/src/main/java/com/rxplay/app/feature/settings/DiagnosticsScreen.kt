package com.rxplay.app.feature.settings

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import com.rxplay.app.core.designsystem.rxPopIn
import com.rxplay.app.core.designsystem.rxStaggerIn
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rxplay.app.core.permissions.AudioPermission
import com.rxplay.app.scheduler.DiagAction
import com.rxplay.app.scheduler.DiagItem
import com.rxplay.app.scheduler.DiagLevel
import java.text.DateFormat
import java.util.Date

@Composable
fun DiagnosticsScreen(padding: PaddingValues, onBack: () -> Unit, vm: DiagnosticsViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val state by vm.state.collectAsStateWithLifecycle()
    // Returning from a system settings screen: statuses may have changed.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refresh() }

    SettingsPage("Schedule diagnostics", padding, onBack) {
        SummaryCard(state)

        SectionCard("Checks") {
            if (!state.loaded) {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            }
            state.items.forEachIndexed { i, item ->
                DiagRow(item, Modifier.rxStaggerIn(i + 1)) { action -> handle(context, vm, action) }
                if (i < state.items.lastIndex) RowDivider()
            }
        }

        Text(
            "Android can't guarantee exact timing in every situation (deep sleep, battery limits, some phone brands). " +
                "RxPlay re-registers alarms after a restart and records a “missed” result instead of pretending a schedule ran.",
            Modifier.padding(horizontal = 12.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SummaryCard(state: DiagState) {
    val (icon, tint, title) = when (state.overall) {
        DiagLevel.Error -> Triple(Icons.Rounded.Error, MaterialTheme.colorScheme.tertiary, "Action needed")
        DiagLevel.Warning -> Triple(Icons.Rounded.Warning, MaterialTheme.colorScheme.secondary, "Needs attention")
        else -> Triple(Icons.Rounded.CheckCircle, MaterialTheme.colorScheme.secondary, "Schedules look healthy")
    }
    val surfaceTint by animateColorAsState(tint.copy(alpha = 0.16f), tween(300), label = "summary-bg")
    Surface(Modifier.rxStaggerIn(rememberSectionIndex() + 1), shape = RoundedCornerShape(28.dp), color = surfaceTint) {
        Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.rxPopIn(0).size(40.dp), tint = tint)
            Column(Modifier.padding(start = 16.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                val next = state.nextTriggerMs
                Text(
                    when {
                        !state.loaded -> "Checking…"
                        next != null -> "${state.activeSchedules} active · next ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(next))}"
                        else -> "No upcoming schedule"
                    },
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun DiagRow(item: DiagItem, modifier: Modifier = Modifier, onAction: (DiagAction) -> Unit) {
    val (icon, tint) = levelStyle(item.level)
    Row(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.Top) {
        Box(Modifier.size(40.dp).background(tint.copy(alpha = 0.18f), RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(22.dp), tint = tint)
        }
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(item.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(item.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (item.action != null && item.actionLabel != null) {
                TextButton(onClick = { onAction(item.action) }, contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp)) { Text(item.actionLabel) }
            }
        }
    }
}

@Composable
private fun levelStyle(level: DiagLevel): Pair<ImageVector, Color> = when (level) {
    DiagLevel.Ok -> Icons.Rounded.CheckCircle to MaterialTheme.colorScheme.secondary
    DiagLevel.Info -> Icons.Rounded.Info to MaterialTheme.colorScheme.onSurfaceVariant
    DiagLevel.Warning -> Icons.Rounded.Warning to MaterialTheme.colorScheme.secondary
    DiagLevel.Error -> Icons.Rounded.Error to MaterialTheme.colorScheme.tertiary
}

private fun handle(context: Context, vm: DiagnosticsViewModel, action: DiagAction) {
    val intent: Intent? = when (action) {
        DiagAction.OpenExactAlarmSettings -> vm.exactAlarmIntent()
        DiagAction.OpenNotificationSettings -> Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        DiagAction.OpenBatterySettings -> Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        DiagAction.OpenAppSettings -> { AudioPermission.openAppSettings(context); null }
        DiagAction.ReRegisterAlarms -> { vm.reRegister(); null }
    }
    intent?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)?.let { runCatching { context.startActivity(it) } }
}
