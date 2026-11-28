package com.rxplay.app.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "favorites")
data class FavoriteEntity(@PrimaryKey val trackId: Long, val addedAt: Long)

@Entity(tableName = "play_history")
data class HistoryEntity(
    @PrimaryKey val trackId: Long,
    val lastPlayedAt: Long,
    val playCount: Int,
    val lastPositionMs: Long,
)

@Dao
interface UserDataDao {
    @Query("SELECT trackId FROM favorites") fun favoriteIds(): Flow<List<Long>>
    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE trackId = :id)") suspend fun isFavorite(id: Long): Boolean
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun addFavorite(entity: FavoriteEntity)
    @Query("DELETE FROM favorites WHERE trackId = :id") suspend fun removeFavorite(id: Long)

    @Query("SELECT * FROM play_history") fun history(): Flow<List<HistoryEntity>>
    @Query(
        "INSERT INTO play_history(trackId, lastPlayedAt, playCount, lastPositionMs) VALUES(:id, :now, 1, 0) " +
            "ON CONFLICT(trackId) DO UPDATE SET lastPlayedAt = :now, playCount = playCount + 1"
    )
    suspend fun recordPlay(id: Long, now: Long)
    @Query("UPDATE play_history SET lastPositionMs = :positionMs WHERE trackId = :id")
    suspend fun savePosition(id: Long, positionMs: Long)
}

@Database(
    entities = [FavoriteEntity::class, HistoryEntity::class, ScheduleEntity::class, ScheduleLogEntity::class, PlaylistEntity::class, PlaylistTrackEntity::class, OpenedDocEntity::class, StreamHistoryEntity::class],
    version = 4, exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDataDao(): UserDataDao
    abstract fun scheduleDao(): ScheduleDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun mediaSourcesDao(): MediaSourcesDao
}
