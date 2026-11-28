package com.rxplay.app

import com.rxplay.app.scheduler.DiagAction
import com.rxplay.app.scheduler.DiagInputs
import com.rxplay.app.scheduler.DiagLevel
import com.rxplay.app.scheduler.DiagLog
import com.rxplay.app.scheduler.ScheduleDiagnostics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleDiagnosticsTest {
    private val now = 1_800_000_000_000L
    private fun inputs(
        sdk: Int = 34, exact: Boolean = true, notif: Boolean? = true, battery: Boolean = true, audio: Boolean = true,
        enabled: Int = 1, armed: Int = 1, maker: String = "google", logs: List<DiagLog> = emptyList(),
    ) = DiagInputs(sdk, exact, notif, battery, audio, enabled, armed, maker, logs, now)

    private fun List<com.rxplay.app.scheduler.DiagItem>.item(id: String) = first { it.id == id }

    @Test fun healthySetupIsAllOk() {
        val items = ScheduleDiagnostics.evaluate(inputs())
        assertEquals(DiagLevel.Ok, ScheduleDiagnostics.overall(items))
    }
    @Test fun exactAlarmDeniedWithSchedulesIsErrorWithAction() {
        val i = ScheduleDiagnostics.evaluate(inputs(exact = false)).item("exact")
        assertEquals(DiagLevel.Error, i.level); assertEquals(DiagAction.OpenExactAlarmSettings, i.action)
    }
    @Test fun exactAlarmDeniedWithoutSchedulesIsOnlyWarning() =
        assertEquals(DiagLevel.Warning, ScheduleDiagnostics.evaluate(inputs(exact = false, enabled = 0, armed = 0)).item("exact").level)
    @Test fun exactAlarmsAlwaysOkBeforeAndroid12() =
        assertEquals(DiagLevel.Ok, ScheduleDiagnostics.evaluate(inputs(sdk = 30, exact = false)).item("exact").level)
    @Test fun unregisteredAlarmsOfferReRegister() {
        val i = ScheduleDiagnostics.evaluate(inputs(enabled = 3, armed = 1)).item("armed")
        assertEquals(DiagLevel.Warning, i.level); assertEquals(DiagAction.ReRegisterAlarms, i.action)
    }
    @Test fun noSchedulesIsInfoNotProblem() {
        val items = ScheduleDiagnostics.evaluate(inputs(enabled = 0, armed = 0))
        assertEquals(DiagLevel.Info, items.item("armed").level)
        assertEquals(DiagLevel.Ok, ScheduleDiagnostics.overall(items))
    }
    @Test fun missingAudioPermissionIsErrorWhenSchedulesExist() =
        assertEquals(DiagLevel.Error, ScheduleDiagnostics.evaluate(inputs(audio = false)).item("audio").level)
    @Test fun deniedNotificationsOnlyWarns() {
        val i = ScheduleDiagnostics.evaluate(inputs(notif = false)).item("notif")
        assertEquals(DiagLevel.Warning, i.level)
        assertTrue(i.detail.contains("Playback still works"))
    }
    @Test fun notificationsNotApplicableBeforeAndroid13() =
        assertEquals(DiagLevel.Ok, ScheduleDiagnostics.evaluate(inputs(sdk = 30, notif = null)).item("notif").level)
    @Test fun batteryOptimizationWarnsOnlyWithSchedules() {
        assertEquals(DiagLevel.Warning, ScheduleDiagnostics.evaluate(inputs(battery = false)).item("battery").level)
        assertEquals(DiagLevel.Info, ScheduleDiagnostics.evaluate(inputs(battery = false, enabled = 0, armed = 0)).item("battery").level)
    }
    @Test fun oemHintOnlyForKnownBrands() {
        assertTrue(ScheduleDiagnostics.evaluate(inputs(maker = "Xiaomi")).any { it.id == "oem" })
        assertTrue(ScheduleDiagnostics.evaluate(inputs(maker = "Google")).none { it.id == "oem" })
    }
    @Test fun recentMissedAndMissingFilesAreListedOldOnesIgnored() {
        val recent = DiagLog("Morning", "MISSED", "Device was off", now - 3_600_000)
        val missing = DiagLog("Gym", "FILE_MISSING", "File deleted", now - 7_200_000)
        val old = DiagLog("Old", "MISSED", "x", now - ScheduleDiagnostics.RECENT_WINDOW_MS - 1)
        val started = DiagLog("Ok", "STARTED", "", now - 1000)
        val items = ScheduleDiagnostics.evaluate(inputs(logs = listOf(recent, missing, old, started)))
        val logItems = items.filter { it.id.startsWith("log-") }
        assertEquals(2, logItems.size)
        assertTrue(logItems.any { it.title.contains("Morning") && it.title.contains("missed") })
        assertTrue(logItems.any { it.title.contains("Gym") && it.title.contains("couldn't start") })
        assertEquals(DiagLevel.Warning, ScheduleDiagnostics.overall(items))
    }
    @Test fun overallPrefersErrorOverWarning() =
        assertEquals(DiagLevel.Error, ScheduleDiagnostics.overall(ScheduleDiagnostics.evaluate(inputs(exact = false, battery = false))))
    @Test fun actionlessItemsHaveNoActionLabel() = assertNull(ScheduleDiagnostics.evaluate(inputs()).item("audio").action)
}
