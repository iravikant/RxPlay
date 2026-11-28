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

/**
 * Re-registers alarms after reboot, app update, clock/time-zone change, or exact-alarm permission change.
 * It deliberately NEVER starts playback (Android 15 forbids mediaPlayback FGS from BOOT_COMPLETED).
 */
@AndroidEntryPoint
class ScheduleBootReceiver : BroadcastReceiver() {
    @Inject lateinit var manager: ScheduleManager

    override fun onReceive(context: Context, intent: Intent) {
       // super.onReceive(context, intent)
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try { manager.rescheduleAll() } catch (e: Exception) { Log.e("ScheduleBoot", "Reschedule failed", e) } finally { pending.finish() }
        }
    }
}
