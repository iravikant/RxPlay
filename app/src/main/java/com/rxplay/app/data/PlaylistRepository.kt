package com.rxplay.app.data

import com.rxplay.app.data.local.PlaylistDao
import com.rxplay.app.data.local.PlaylistEntity
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlaylistRepository @Inject constructor(private val dao: PlaylistDao) {
    val playlists = dao.playlists()
    fun entries(id: Long) = dao.entries(id)
    suspend fun create(name: String): Long = dao.insertPlaylist(PlaylistEntity(name = name.trim().ifEmpty { "New playlist" }, createdAt = System.currentTimeMillis()))
    suspend fun rename(id: Long, name: String) {
        val clean = name.trim()
        if (clean.isNotEmpty()) dao.rename(id, clean)
    }
    suspend fun delete(id: Long) = dao.deleteWithEntries(id)
    suspend fun add(id: Long, trackIds: List<Long>) = dao.addTracks(id, trackIds)
    suspend fun remove(entryId: Long) = dao.deleteEntry(entryId)
    suspend fun move(id: Long, from: Int, to: Int) = dao.reorder(id, from, to)
}
