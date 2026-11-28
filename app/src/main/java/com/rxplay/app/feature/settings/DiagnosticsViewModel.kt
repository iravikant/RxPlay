package com.rxplay.app.feature.settings

import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rxplay.app.core.permissions.AudioPermission
import com.rxplay.app.data.local.ScheduleDao
import com.rxplay.app.scheduler.DiagInputs
import com.rxplay.app.scheduler.DiagItem
import com.rxplay.app.scheduler.DiagLevel
import com.rxplay.app.scheduler.DiagLog
import com.rxplay.app.scheduler.ScheduleDiagnostics
import com.rxplay.app.scheduler.ScheduleManager
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DiagState(
    val loaded: Boolean = false,
    val items: List<DiagItem> = emptyList(),
    val overall: DiagLevel = DiagLevel.Ok,
    val activeSchedules: Int = 0,
    val nextTriggerMs: Long? = null,
)

@HiltViewModel
class DiagnosticsViewModel @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val manager: ScheduleManager,
    private val dao: ScheduleDao,
) : ViewModel() {
    private val tick = MutableStateFlow(0)

    val state: StateFlow<DiagState> = combine(dao.all(), dao.latestLogs(), tick) { schedules, logs, _ ->
        // "Active" = enabled AND still has a future trigger (a finished one-time schedule is not a problem).
        val active = schedules.filter { it.enabled && manager.nextTrigger(it) != null }
        val titles = schedules.associate { it.id to it.title }
        val inputs = DiagInputs(
            sdk = Build.VERSION.SDK_INT,
            canScheduleExact = manager.canScheduleExact(),
            notificationsGranted = NotificationManagerCompat.from(ctx).areNotificationsEnabled(),
            ignoringBatteryOptimizations = ctx.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(ctx.packageName),
            audioPermissionGranted = AudioPermission.isGranted(ctx),
            enabledSchedules = active.size,
            armedAlarms = active.count { manager.isArmed(it.id) },
            manufacturer = Build.MANUFACTURER.orEmpty(),
            recentLogs = logs.map { DiagLog(titles[it.scheduleId] ?: "Schedule", it.status, it.message, it.atMs) },
            nowMs = System.currentTimeMillis(),
        )
        val items = ScheduleDiagnostics.evaluate(inputs)
        DiagState(
            loaded = true, items = items, overall = ScheduleDiagnostics.overall(items), activeSchedules = active.size,
            nextTriggerMs = active.mapNotNull { manager.nextTrigger(it)?.toInstant()?.toEpochMilli() }.minOrNull(),
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DiagState())

    /** Call when returning from a system settings screen so statuses update immediately. */
    fun refresh() { tick.value++ }

    fun reRegister() { viewModelScope.launch { manager.rescheduleAll(); refresh() } }
    fun exactAlarmIntent() = manager.exactAlarmSettingsIntent()
}
