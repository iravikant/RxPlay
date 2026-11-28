package com.rxplay.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

/** daysMask: bit0=Mon … bit6=Sun. 0 means one-time on [oneTimeEpochDay]. */
@Entity(tableName = "schedules")
data class ScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val trackId: Long,
    val trackUri: String,
    val title: String,
    val artist: String,
    val artworkUri: String?,
    val hour: Int,
    val minute: Int,
    val daysMask: Int,
    val oneTimeEpochDay: Long?,
    val durationMin: Int,      // 0 = play until the track/queue ends
    val fadeInSec: Int,        // 0 = no fade
    val startVolume: Float,    // 0..1, start of the fade-in ramp (player gain, not system volume)
    val repeatTrack: Boolean,
    val enabled: Boolean,
    val lastTriggerMs: Long,   // idempotency guard against duplicate execution
    @ColumnInfo(defaultValue = "NULL") val playlistId: Long? = null, // non-null => play this playlist (trackId unused)
    @ColumnInfo(defaultValue = "0") val shufflePlaylist: Boolean = false,
)

@Entity(tableName = "schedule_log")
data class ScheduleLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val scheduleId: Long,
    val atMs: Long,
    val status: String,        // STARTED | MISSED | FILE_MISSING
    val message: String,
)

@Dao
interface ScheduleDao {
    @Query("SELECT * FROM schedules ORDER BY hour, minute") fun all(): Flow<List<ScheduleEntity>>
    @Query("SELECT * FROM schedules") suspend fun allOnce(): List<ScheduleEntity>
    @Query("SELECT * FROM schedules WHERE id = :id") suspend fun get(id: Long): ScheduleEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(e: ScheduleEntity): Long
    @Query("DELETE FROM schedules WHERE id = :id") suspend fun delete(id: Long)
    @Query("DELETE FROM schedule_log WHERE scheduleId = :id") suspend fun deleteLogs(id: Long)
    @Insert suspend fun insertLog(l: ScheduleLogEntity)
    @Query("DELETE FROM schedule_log WHERE id NOT IN (SELECT id FROM schedule_log ORDER BY id DESC LIMIT 200)") suspend fun pruneLogs()
    @Query("SELECT * FROM schedule_log WHERE id IN (SELECT MAX(id) FROM schedule_log GROUP BY scheduleId)")
    fun latestLogs(): Flow<List<ScheduleLogEntity>>
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `schedules` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `trackId` INTEGER NOT NULL, `trackUri` TEXT NOT NULL, `title` TEXT NOT NULL, `artist` TEXT NOT NULL, `artworkUri` TEXT, `hour` INTEGER NOT NULL, `minute` INTEGER NOT NULL, `daysMask` INTEGER NOT NULL, `oneTimeEpochDay` INTEGER, `durationMin` INTEGER NOT NULL, `fadeInSec` INTEGER NOT NULL, `startVolume` REAL NOT NULL, `repeatTrack` INTEGER NOT NULL, `enabled` INTEGER NOT NULL, `lastTriggerMs` INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `schedule_log` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `scheduleId` INTEGER NOT NULL, `atMs` INTEGER NOT NULL, `status` TEXT NOT NULL, `message` TEXT NOT NULL)")
    }
}
