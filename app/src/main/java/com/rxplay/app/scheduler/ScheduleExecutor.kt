package com.rxplay.app.scheduler

import com.rxplay.app.data.MediaStoreAudioSource
import com.rxplay.app.data.local.PlaylistDao
import com.rxplay.app.data.local.ScheduleDao
import com.rxplay.app.domain.Track
import com.rxplay.app.playback.PlayerController
import dagger.Lazy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ScheduleExecutor @Inject constructor(
    private val dao: ScheduleDao,
    private val playlistDao: PlaylistDao,
    private val manager: ScheduleManager,
    private val source: MediaStoreAudioSource,
    private val player: Lazy<PlayerController>, // lazy: a stop alarm in a fresh process must not bind the service
) {
    suspend fun fire(id: Long, triggerMs: Long) {
        val s = dao.get(id) ?: return
        if (!s.enabled || triggerMs <= s.lastTriggerMs) return // disabled, or duplicate delivery

        // Record the run and chain the next occurrence first, so a playback failure never breaks recurrence.
        val after = s.copy(lastTriggerMs = triggerMs, enabled = s.daysMask != 0)
        dao.upsert(after)
        if (after.enabled) manager.arm(after)

        val lateMs = System.currentTimeMillis() - triggerMs
        if (lateMs > ScheduleActions.GRACE_MS) {
            manager.log(id, "MISSED", "Delivered ${lateMs / 60_000} min late (Doze or battery restrictions)"); return
        }
        val tracks: List<Track> = if (s.playlistId != null)
            source.findByIds(playlistDao.entriesOnce(s.playlistId).map { it.trackId })
        else listOfNotNull(source.findById(s.trackId))
        if (tracks.isEmpty()) {
            manager.log(id, "FILE_MISSING", if (s.playlistId != null) "Playlist is empty or its files are unavailable" else "“${s.title}” is no longer available on this device")
            return
        }

        withContext(Dispatchers.Main) { player.get().playScheduled(tracks, s) }
        manager.log(id, "STARTED", if (manager.canScheduleExact()) "Started on time" else "Started (approximate alarm)")
        if (s.durationMin > 0) manager.armStop(id, System.currentTimeMillis() + s.durationMin * 60_000L)
    }

    suspend fun stop(id: Long) {
        if (ScheduleRuntime.active.get() != id) return
        withContext(Dispatchers.Main) { player.get().stopScheduled(id) }
    }
}
