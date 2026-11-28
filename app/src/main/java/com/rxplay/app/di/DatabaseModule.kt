package com.rxplay.app.di

import android.content.Context
import androidx.room.Room
import com.rxplay.app.data.local.AppDatabase
import com.rxplay.app.data.local.MIGRATION_1_2
import com.rxplay.app.data.local.MIGRATION_2_3
import com.rxplay.app.data.local.MIGRATION_3_4
import com.rxplay.app.data.local.MediaSourcesDao
import com.rxplay.app.data.local.PlaylistDao
import com.rxplay.app.data.local.ScheduleDao
import com.rxplay.app.data.local.UserDataDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides @Singleton
    fun database(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "rxplay.db")
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).build()

    @Provides fun userDataDao(db: AppDatabase): UserDataDao = db.userDataDao()
    @Provides fun mediaSourcesDao(db: AppDatabase): MediaSourcesDao = db.mediaSourcesDao()
    @Provides fun playlistDao(db: AppDatabase): PlaylistDao = db.playlistDao()
    @Provides fun scheduleDao(db: AppDatabase): ScheduleDao = db.scheduleDao()
}
