package com.rxplay.app.data

import com.rxplay.app.data.local.FavoriteEntity
import com.rxplay.app.data.local.HistoryEntity
import com.rxplay.app.data.local.UserDataDao
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UserDataRepository @Inject constructor(private val dao: UserDataDao) {
    val favoriteIds: Flow<Set<Long>> = dao.favoriteIds().map { it.toSet() }
    val history: Flow<List<HistoryEntity>> = dao.history()

    /** Flips the favorite flag and returns the new state (true = now a favorite). */
    suspend fun toggleFavorite(id: Long): Boolean =
        if (dao.isFavorite(id)) { dao.removeFavorite(id); false }
        else { dao.addFavorite(FavoriteEntity(id, System.currentTimeMillis())); true }
    suspend fun recordPlay(id: Long) = dao.recordPlay(id, System.currentTimeMillis())
}
