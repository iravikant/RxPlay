package com.rxplay.app.feature.scheduler

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rxplay.app.data.local.ScheduleDao
import com.rxplay.app.data.local.ScheduleEntity
import com.rxplay.app.data.local.ScheduleLogEntity
import com.rxplay.app.scheduler.ScheduleManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.ZonedDateTime
import javax.inject.Inject

data class ScheduleItem(val entity: ScheduleEntity, val next: ZonedDateTime?, val lastLog: ScheduleLogEntity?)

@HiltViewModel
class ScheduleViewModel @Inject constructor(
    dao: ScheduleDao,
    private val manager: ScheduleManager,
) : ViewModel() {
    val exactAllowed = MutableStateFlow(manager.canScheduleExact())

    val items: StateFlow<List<ScheduleItem>> = combine(dao.all(), dao.latestLogs()) { list, logs ->
        list.map { ScheduleItem(it, if (it.enabled) manager.nextTrigger(it) else null, logs.firstOrNull { l -> l.scheduleId == it.id }) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun refreshPermission() {
        val now = manager.canScheduleExact()
        // Granting/revoking changes how alarms are registered, so re-register.
        if (now != exactAllowed.value) viewModelScope.launch { manager.rescheduleAll() }
        exactAllowed.value = now
    }
    fun exactSettingsIntent(): Intent? = manager.exactAlarmSettingsIntent()
    fun save(e: ScheduleEntity) { viewModelScope.launch { manager.save(e) } }
    fun setEnabled(id: Long, on: Boolean) { viewModelScope.launch { manager.setEnabled(id, on) } }
    fun delete(id: Long) { viewModelScope.launch { manager.delete(id) } }
}
