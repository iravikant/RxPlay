package com.rxplay.app.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.rxplay.app.core.util.moved
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "playlists")
data class PlaylistEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String, val createdAt: Long)

@Entity(tableName = "playlist_tracks", indices = [Index("playlistId")])
data class PlaylistTrackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val playlistId: Long,
    val trackId: Long,
    val position: Int,
)

data class PlaylistWithCount(val id: Long, val name: String, val count: Int)

@Dao
abstract class PlaylistDao {
    @Query("SELECT p.id AS id, p.name AS name, (SELECT COUNT(*) FROM playlist_tracks t WHERE t.playlistId = p.id) AS count FROM playlists p ORDER BY p.name COLLATE NOCASE")
    abstract fun playlists(): Flow<List<PlaylistWithCount>>
    @Query("SELECT * FROM playlist_tracks WHERE playlistId = :id ORDER BY position") abstract fun entries(id: Long): Flow<List<PlaylistTrackEntity>>
    @Query("SELECT * FROM playlist_tracks WHERE playlistId = :id ORDER BY position") abstract suspend fun entriesOnce(id: Long): List<PlaylistTrackEntity>
    @Insert abstract suspend fun insertPlaylist(p: PlaylistEntity): Long
    @Insert abstract suspend fun insertEntry(e: PlaylistTrackEntity)
    @Query("UPDATE playlists SET name = :name WHERE id = :id") abstract suspend fun rename(id: Long, name: String)
    @Query("DELETE FROM playlists WHERE id = :id") abstract suspend fun deletePlaylist(id: Long)
    @Query("DELETE FROM playlist_tracks WHERE playlistId = :id") abstract suspend fun clearEntries(id: Long)
    @Query("DELETE FROM playlist_tracks WHERE id = :entryId") abstract suspend fun deleteEntry(entryId: Long)
    @Query("UPDATE playlist_tracks SET position = :pos WHERE id = :entryId") abstract suspend fun setPosition(entryId: Long, pos: Int)
    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM playlist_tracks WHERE playlistId = :id") abstract suspend fun nextPosition(id: Long): Int

    @Transaction open suspend fun deleteWithEntries(id: Long) { clearEntries(id); deletePlaylist(id) }
    @Transaction open suspend fun addTracks(id: Long, trackIds: List<Long>) {
        var pos = nextPosition(id)
        trackIds.forEach { insertEntry(PlaylistTrackEntity(playlistId = id, trackId = it, position = pos++)) }
    }
    @Transaction open suspend fun reorder(id: Long, from: Int, to: Int) {
        entriesOnce(id).moved(from, to).forEachIndexed { i, e -> setPosition(e.id, i) }
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `playlists` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `playlist_tracks` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `playlistId` INTEGER NOT NULL, `trackId` INTEGER NOT NULL, `position` INTEGER NOT NULL)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_playlist_tracks_playlistId` ON `playlist_tracks` (`playlistId`)")
        db.execSQL("ALTER TABLE `schedules` ADD COLUMN `playlistId` INTEGER DEFAULT NULL")
        db.execSQL("ALTER TABLE `schedules` ADD COLUMN `shufflePlaylist` INTEGER NOT NULL DEFAULT 0")
    }
}
