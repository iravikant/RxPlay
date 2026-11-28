package com.rxplay.app.scheduler

enum class DiagLevel { Ok, Info, Warning, Error }

enum class DiagAction { OpenExactAlarmSettings, OpenNotificationSettings, OpenBatterySettings, OpenAppSettings, ReRegisterAlarms }

data class DiagItem(val id: String, val level: DiagLevel, val title: String, val detail: String, val action: DiagAction? = null, val actionLabel: String? = null)

data class DiagLog(val scheduleTitle: String, val status: String, val message: String, val atMs: Long)

/** Everything the evaluator needs, gathered by the ViewModel so the rules stay pure and unit-testable. */
data class DiagInputs(
    val sdk: Int,
    val canScheduleExact: Boolean,
    val notificationsGranted: Boolean?,   // null = permission not applicable on this Android version
    val ignoringBatteryOptimizations: Boolean,
    val audioPermissionGranted: Boolean,
    val enabledSchedules: Int,
    val armedAlarms: Int,                 // enabled schedules that actually have a registered alarm
    val manufacturer: String,
    val recentLogs: List<DiagLog>,
    val nowMs: Long,
)

object ScheduleDiagnostics {
    private val aggressiveOems = setOf("xiaomi", "redmi", "poco", "oppo", "realme", "oneplus", "vivo", "iqoo", "huawei", "honor", "tecno", "infinix", "samsung", "asus", "meizu")
    const val RECENT_WINDOW_MS = 7L * 24 * 3600 * 1000

    fun evaluate(i: DiagInputs): List<DiagItem> = buildList {
        val hasSchedules = i.enabledSchedules > 0

        // 1. Exact alarms
        add(
            when {
                i.sdk < 31 -> DiagItem("exact", DiagLevel.Ok, "Exact alarms", "Available on this Android version.")
                i.canScheduleExact -> DiagItem("exact", DiagLevel.Ok, "Exact alarms", "Allowed. Schedules start at the chosen minute.")
                hasSchedules -> DiagItem("exact", DiagLevel.Error, "Exact alarms are off",
                    "Schedules can start several minutes late (or be skipped) while the phone is idle. Allow “Alarms & reminders” for RxPlay.",
                    DiagAction.OpenExactAlarmSettings, "Allow exact alarms")
                else -> DiagItem("exact", DiagLevel.Warning, "Exact alarms are off",
                    "You have no active schedules yet, but new ones won't be precise until this is allowed.",
                    DiagAction.OpenExactAlarmSettings, "Allow exact alarms")
            }
        )

        // 2. Registered alarms vs. enabled schedules
        if (hasSchedules) {
            add(
                if (i.armedAlarms >= i.enabledSchedules)
                    DiagItem("armed", DiagLevel.Ok, "Alarms registered", "${i.armedAlarms} of ${i.enabledSchedules} active schedules are registered with Android.")
                else
                    DiagItem("armed", DiagLevel.Warning, "Some alarms aren't registered",
                        "${i.armedAlarms} of ${i.enabledSchedules} active schedules are registered. This can happen after a restart or an app update.",
                        DiagAction.ReRegisterAlarms, "Re-register now")
            )
        } else add(DiagItem("armed", DiagLevel.Info, "No active schedules", "Create a schedule on the Schedule tab and it will be checked here."))

        // 3. Audio access
        add(
            if (i.audioPermissionGranted) DiagItem("audio", DiagLevel.Ok, "Music access", "RxPlay can read your audio files.")
            else DiagItem("audio", if (hasSchedules) DiagLevel.Error else DiagLevel.Warning, "Music access is off",
                "Scheduled songs can't be played without permission to read audio files.", DiagAction.OpenAppSettings, "Open app settings")
        )

        // 4. Notifications (playback still works; the media notification may be hidden)
        when (i.notificationsGranted) {
            null -> add(DiagItem("notif", DiagLevel.Ok, "Notifications", "No permission needed on this Android version."))
            true -> add(DiagItem("notif", DiagLevel.Ok, "Notifications", "Allowed. Playback controls show in the notification shade."))
            false -> add(DiagItem("notif", DiagLevel.Warning, "Notifications are off",
                "Playback still works, but the notification with play/pause controls may be hidden.", DiagAction.OpenNotificationSettings, "Notification settings"))
        }

        // 5. Battery optimization
        add(
            if (i.ignoringBatteryOptimizations) DiagItem("battery", DiagLevel.Ok, "Battery", "RxPlay is not restricted by battery optimization.")
            else DiagItem("battery", if (hasSchedules) DiagLevel.Warning else DiagLevel.Info, "Battery optimization is on",
                "Aggressive battery saving can delay alarms on some phones. Setting RxPlay to “Unrestricted” makes schedules more reliable.",
                DiagAction.OpenBatterySettings, "Battery settings")
        )

        // 6. OEM background limits
        if (i.manufacturer.lowercase() in aggressiveOems) {
            add(DiagItem("oem", DiagLevel.Info, "${i.manufacturer.replaceFirstChar { it.uppercase() }} background limits",
                "This brand may stop background apps. If schedules don't fire, allow Autostart / background activity for RxPlay in the system app settings.",
                DiagAction.OpenAppSettings, "Open app settings"))
        }

        // 7. Recent problems
        i.recentLogs.filter { it.status != "STARTED" && i.nowMs - it.atMs in 0..RECENT_WINDOW_MS }.forEach { l ->
            add(DiagItem("log-${l.atMs}", DiagLevel.Warning,
                if (l.status == "FILE_MISSING") "“${l.scheduleTitle}” couldn't start" else "“${l.scheduleTitle}” was missed",
                l.message.ifBlank { "No details recorded." }))
        }
    }

    /** Worst level wins; Info doesn't degrade the overall status. */
    fun overall(items: List<DiagItem>): DiagLevel = when {
        items.any { it.level == DiagLevel.Error } -> DiagLevel.Error
        items.any { it.level == DiagLevel.Warning } -> DiagLevel.Warning
        else -> DiagLevel.Ok
    }
}
