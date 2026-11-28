package com.rxplay.app.scheduler

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import com.rxplay.app.data.local.ScheduleDao
import com.rxplay.app.data.local.ScheduleEntity
import com.rxplay.app.data.local.ScheduleLogEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

object ScheduleActions {
    const val FIRE = "com.rxplay.app.action.SCHEDULE_FIRE"
    const val STOP = "com.rxplay.app.action.SCHEDULE_STOP"
    const val EXTRA_ID = "schedule_id"
    const val EXTRA_TRIGGER_MS = "trigger_ms"
    /** A late alarm (Doze, battery limits, inexact fallback) beyond this is reported as MISSED, not played. */
    const val GRACE_MS = 10 * 60_000L
}

/** In-process marker for "the current playback was started by schedule N". */
object ScheduleRuntime { val active = AtomicLong(-1) }

@Singleton
class ScheduleManager @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val dao: ScheduleDao,
) {
    private val alarm: AlarmManager = ctx.getSystemService(AlarmManager::class.java)

    fun canScheduleExact(): Boolean = Build.VERSION.SDK_INT < 31 || alarm.canScheduleExactAlarms()

    fun exactAlarmSettingsIntent(): Intent? =
        if (Build.VERSION.SDK_INT >= 31)
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        else null

    fun nextTrigger(e: ScheduleEntity, after: ZonedDateTime = ZonedDateTime.now()): ZonedDateTime? =
        ScheduleCalc.nextTrigger(e.hour, e.minute, e.daysMask, e.oneTimeEpochDay, after)

    suspend fun save(e: ScheduleEntity): Long {
        val rowId = dao.upsert(e)
        val saved = e.copy(id = if (e.id == 0L) rowId else e.id)
        arm(saved)
        return saved.id
    }

    suspend fun setEnabled(id: Long, enabled: Boolean) {
        val s = dao.get(id) ?: return
        val updated = s.copy(enabled = enabled, lastTriggerMs = if (enabled) 0L else s.lastTriggerMs)
        dao.upsert(updated)
        if (enabled) arm(updated) else cancel(id)
    }

    suspend fun delete(id: Long) {
        cancel(id); dao.delete(id); dao.deleteLogs(id)
    }

    /** Re-registers every valid future alarm. Safe to call repeatedly; never starts playback itself. */
    suspend fun rescheduleAll() {
        val now = System.currentTimeMillis()
        for (s in dao.allOnce()) {
            if (!s.enabled) { cancel(s.id); continue }
            if (nextTrigger(s) == null && s.daysMask == 0) {
                val due = s.oneTimeEpochDay?.let { ZonedDateTime.of(java.time.LocalDate.ofEpochDay(it), java.time.LocalTime.of(s.hour, s.minute), ZoneId.systemDefault()).toInstant().toEpochMilli() } ?: 0L
                // Only flag as missed once it is clearly overdue and never ran (avoids racing a firing alarm).
                if (now - due > ScheduleActions.GRACE_MS && s.lastTriggerMs < due) {
                    dao.upsert(s.copy(enabled = false))
                    log(s.id, "MISSED", "Device was off or the time passed before RxPlay could start it")
                }
                continue
            }
            arm(s)
        }
    }

    fun arm(e: ScheduleEntity) {
        cancel(e.id)
        if (!e.enabled) return
        val next = nextTrigger(e) ?: return
        setAlarm(pending(e.id, ScheduleActions.FIRE, next.toInstant().toEpochMilli(), true)!!, next.toInstant().toEpochMilli())
    }

    fun armStop(id: Long, atMs: Long) = setAlarm(pending(id, ScheduleActions.STOP, atMs, true)!!, atMs)

    /** True if Android currently holds a registered start alarm for this schedule. */
    fun isArmed(id: Long): Boolean = pending(id, ScheduleActions.FIRE, 0, create = false) != null

    fun cancel(id: Long) {
        for (action in listOf(ScheduleActions.FIRE, ScheduleActions.STOP)) {
            pending(id, action, 0, create = false)?.let { alarm.cancel(it); it.cancel() }
        }
    }

    suspend fun log(id: Long, status: String, message: String) {
        dao.insertLog(ScheduleLogEntity(scheduleId = id, atMs = System.currentTimeMillis(), status = status, message = message))
        dao.pruneLogs()
    }

    private fun setAlarm(pi: PendingIntent, atMs: Long) {
        try {
            if (canScheduleExact()) alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMs, pi)
            else alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMs, pi) // approximate fallback
        } catch (e: SecurityException) {
            Log.w(TAG, "Exact alarm denied; using inexact", e)
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMs, pi)
        }
    }

    private fun pending(id: Long, action: String, triggerMs: Long, create: Boolean): PendingIntent? {
        val intent = Intent(ctx, ScheduleReceiver::class.java).setAction(action)
            .putExtra(ScheduleActions.EXTRA_ID, id).putExtra(ScheduleActions.EXTRA_TRIGGER_MS, triggerMs)
        val code = id.toInt() * 2 + if (action == ScheduleActions.STOP) 1 else 0
        val flags = PendingIntent.FLAG_IMMUTABLE or (if (create) PendingIntent.FLAG_UPDATE_CURRENT else PendingIntent.FLAG_NO_CREATE)
        return PendingIntent.getBroadcast(ctx, code, intent, flags)
    }

    private companion object { const val TAG = "ScheduleManager" }
}
