package com.rxplay.app.scheduler

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Not exported: only our own PendingIntents can reach it. */
@AndroidEntryPoint
class ScheduleReceiver : BroadcastReceiver() {
    @Inject lateinit var executor: ScheduleExecutor

    override fun onReceive(context: Context, intent: Intent) {
      //  super.onReceive(context, intent)
        val id = intent.getLongExtra(ScheduleActions.EXTRA_ID, -1L)
        if (id < 0) return
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                when (intent.action) {
                    ScheduleActions.FIRE -> executor.fire(id, intent.getLongExtra(ScheduleActions.EXTRA_TRIGGER_MS, 0L))
                    ScheduleActions.STOP -> executor.stop(id)
                }
            } catch (e: Exception) {
                Log.e("ScheduleReceiver", "Schedule action failed", e)
            } finally {
                pending.finish()
            }
        }
    }
}
