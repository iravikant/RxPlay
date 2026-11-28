package com.rxplay.app.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

/** Audio files the user picked through the system document picker (read permission is persisted). */
@Entity(tableName = "opened_documents")
data class OpenedDocEntity(@PrimaryKey val uri: String, val title: String, val artist: String, val durationMs: Long, val addedAt: Long)

@Entity(tableName = "stream_history")
data class StreamHistoryEntity(@PrimaryKey val url: String, val title: String, val lastPlayedAt: Long)

@Dao
interface MediaSourcesDao {
    @Query("SELECT * FROM opened_documents ORDER BY addedAt DESC") fun documents(): Flow<List<OpenedDocEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertDocument(d: OpenedDocEntity)
    @Query("DELETE FROM opened_documents WHERE uri = :uri") suspend fun deleteDocument(uri: String)

    @Query("SELECT * FROM stream_history ORDER BY lastPlayedAt DESC LIMIT 30") fun streams(): Flow<List<StreamHistoryEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertStream(s: StreamHistoryEntity)
    @Query("DELETE FROM stream_history WHERE url = :url") suspend fun deleteStream(url: String)
}

val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `opened_documents` (`uri` TEXT NOT NULL, `title` TEXT NOT NULL, `artist` TEXT NOT NULL, `durationMs` INTEGER NOT NULL, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`uri`))")
        db.execSQL("CREATE TABLE IF NOT EXISTS `stream_history` (`url` TEXT NOT NULL, `title` TEXT NOT NULL, `lastPlayedAt` INTEGER NOT NULL, PRIMARY KEY(`url`))")
    }
}
