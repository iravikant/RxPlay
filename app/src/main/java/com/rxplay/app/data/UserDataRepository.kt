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

    suspend fun toggleFavorite(id: Long) {
        if (dao.isFavorite(id)) dao.removeFavorite(id) else dao.addFavorite(FavoriteEntity(id, System.currentTimeMillis()))
    }
    suspend fun recordPlay(id: Long) = dao.recordPlay(id, System.currentTimeMillis())
}
