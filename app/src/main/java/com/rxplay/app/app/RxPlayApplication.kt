package com.rxplay.app.app

import android.app.Application
import com.rxplay.app.scheduler.ScheduleManager
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class RxPlayApplication : Application() {
    @Inject lateinit var scheduleManager: ScheduleManager

    override fun onCreate() {
        super.onCreate()
        // Self-heal alarm registrations on every process start.
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch { runCatching { scheduleManager.rescheduleAll() } }
    }
}
