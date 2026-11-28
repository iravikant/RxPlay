package com.rxplay.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rxplay.app.data.local.AppDatabase
import com.rxplay.app.data.local.PlaylistEntity
import com.rxplay.app.data.local.ScheduleEntity
import com.rxplay.app.data.local.ScheduleLogEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Runs on a device/emulator against a real (in-memory) Room database. */
@RunWith(AndroidJUnit4::class)
class DatabaseInstrumentedTest {
    private lateinit var db: AppDatabase

    @Before fun open() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java).allowMainThreadQueries().build()
    }
    @After fun close() = db.close()

    private fun schedule(hour: Int = 6, minute: Int = 30, title: String = "Morning") = ScheduleEntity(
        trackId = 7, trackUri = "content://media/external/audio/media/7", title = title, artist = "Artist", artworkUri = null,
        hour = hour, minute = minute, daysMask = 0b0011111, oneTimeEpochDay = null, durationMin = 20, fadeInSec = 10,
        startVolume = 0.2f, repeatTrack = true, enabled = true, lastTriggerMs = 0L,
    )

    // ---- schedule persistence ----
    @Test fun scheduleSurvivesWriteAndReadWithAllFields() = runBlocking {
        val id = db.scheduleDao().upsert(schedule())
        val read = db.scheduleDao().get(id)!!
        assertEquals("Morning", read.title); assertEquals(0b0011111, read.daysMask)
        assertEquals(20, read.durationMin); assertEquals(10, read.fadeInSec); assertEquals(0.2f, read.startVolume, 0f)
        assertEquals(true, read.repeatTrack); assertNull(read.playlistId)
    }

    @Test fun editingAScheduleReplacesItInsteadOfDuplicating() = runBlocking {
        val id = db.scheduleDao().upsert(schedule())
        db.scheduleDao().upsert(db.scheduleDao().get(id)!!.copy(hour = 7, minute = 5, enabled = false))
        val all = db.scheduleDao().allOnce()
        assertEquals(1, all.size); assertEquals(7, all[0].hour); assertEquals(false, all[0].enabled)
    }

    @Test fun schedulesAreListedInTimeOrder() = runBlocking {
        db.scheduleDao().upsert(schedule(22, 0, "Night")); db.scheduleDao().upsert(schedule(6, 30, "Morning")); db.scheduleDao().upsert(schedule(6, 5, "Early"))
        assertEquals(listOf("Early", "Morning", "Night"), db.scheduleDao().all().first().map { it.title })
    }

    @Test fun deletingRemovesScheduleAndItsLogs() = runBlocking {
        val id = db.scheduleDao().upsert(schedule())
        db.scheduleDao().insertLog(ScheduleLogEntity(scheduleId = id, atMs = 1, status = "MISSED", message = "x"))
        db.scheduleDao().delete(id); db.scheduleDao().deleteLogs(id)
        assertNull(db.scheduleDao().get(id)); assertEquals(0, db.scheduleDao().latestLogs().first().size)
    }

    @Test fun latestLogIsReportedPerSchedule() = runBlocking {
        val a = db.scheduleDao().upsert(schedule(title = "A")); val b = db.scheduleDao().upsert(schedule(title = "B"))
        db.scheduleDao().insertLog(ScheduleLogEntity(scheduleId = a, atMs = 1, status = "MISSED", message = "old"))
        db.scheduleDao().insertLog(ScheduleLogEntity(scheduleId = a, atMs = 2, status = "STARTED", message = "new"))
        db.scheduleDao().insertLog(ScheduleLogEntity(scheduleId = b, atMs = 3, status = "FILE_MISSING", message = "gone"))
        val latest = db.scheduleDao().latestLogs().first().associateBy { it.scheduleId }
        assertEquals("new", latest[a]!!.message); assertEquals("FILE_MISSING", latest[b]!!.status)
    }

    @Test fun logHistoryIsPrunedToTheNewest200() = runBlocking {
        val id = db.scheduleDao().upsert(schedule())
        repeat(250) { db.scheduleDao().insertLog(ScheduleLogEntity(scheduleId = id, atMs = it.toLong(), status = "STARTED", message = "$it")) }
        db.scheduleDao().pruneLogs()
        // only the latest per schedule is exposed, so check the surviving newest entry plus the cap through the raw table
        val count = db.openHelper.readableDatabase.query("SELECT COUNT(*) FROM schedule_log").use { it.moveToFirst(); it.getInt(0) }
        assertEquals(200, count)
        assertEquals("249", db.scheduleDao().latestLogs().first().single().message)
    }

    // ---- playlists ----
    @Test fun playlistKeepsOrderAfterAddingAndReordering() = runBlocking {
        val dao = db.playlistDao()
        val pid = dao.insertPlaylist(PlaylistEntity(name = "Road trip", createdAt = 1))
        dao.addTracks(pid, listOf(10, 20, 30))
        assertEquals(listOf(10L, 20L, 30L), dao.entriesOnce(pid).map { it.trackId })
        dao.reorder(pid, 2, 0)
        assertEquals(listOf(30L, 10L, 20L), dao.entriesOnce(pid).map { it.trackId })
        assertEquals(listOf(0, 1, 2), dao.entriesOnce(pid).map { it.position })
    }

    @Test fun addingToExistingPlaylistAppendsAfterTheLastPosition() = runBlocking {
        val dao = db.playlistDao()
        val pid = dao.insertPlaylist(PlaylistEntity(name = "P", createdAt = 1))
        dao.addTracks(pid, listOf(1, 2)); dao.addTracks(pid, listOf(3))
        assertEquals(listOf(1L, 2L, 3L), dao.entriesOnce(pid).map { it.trackId })
    }

    @Test fun deletingAPlaylistRemovesItsEntriesOnly() = runBlocking {
        val dao = db.playlistDao()
        val a = dao.insertPlaylist(PlaylistEntity(name = "A", createdAt = 1)); val b = dao.insertPlaylist(PlaylistEntity(name = "B", createdAt = 2))
        dao.addTracks(a, listOf(1, 2)); dao.addTracks(b, listOf(9))
        dao.deleteWithEntries(a)
        assertEquals(0, dao.entriesOnce(a).size); assertEquals(1, dao.entriesOnce(b).size)
        assertNotEquals(a, b)
    }
}
