package com.rxplay.app.feature.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rxplay.app.core.util.SettingsStore
import com.rxplay.app.core.util.SleepDefaults
import com.rxplay.app.data.LibraryRepository
import com.rxplay.app.data.UserDataRepository
import com.rxplay.app.domain.Track
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import com.rxplay.app.playback.PlayerController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val controller: PlayerController,
    private val userData: UserDataRepository,
    library: LibraryRepository,
    settings: SettingsStore,
) : ViewModel() {
    val state = controller.state
    val position = controller.position
    val queue = controller.queue
    val sleepRemaining = controller.sleepRemaining
    val sleepDefaults: StateFlow<SleepDefaults> = settings.sleepDefaults.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SleepDefaults())
    val favoriteIds: StateFlow<Set<Long>> =
        userData.favoriteIds.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    /** The library Track behind the current queue item (null for streams or before the library loads). */
    val currentTrack: StateFlow<Track?> = combine(controller.state.map { it.mediaId }.distinctUntilChanged(), library.tracks) { id, all ->
        val tid = id?.toLongOrNull()
        if (tid == null) null else all?.firstOrNull { it.id == tid }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun togglePlayPause() = controller.togglePlayPause()
    fun next() = controller.next()
    fun previous() = controller.previous()
    fun seekTo(ms: Long) = controller.seekTo(ms)
    fun toggleShuffle() = controller.toggleShuffle()
    fun cycleRepeat() = controller.cycleRepeat()
    fun setSpeed(s: Float) = controller.setSpeed(s)
    fun clearError() = controller.clearError()
    fun retry() = controller.retry()
    fun playQueueIndex(i: Int) = controller.playQueueIndex(i)
    fun removeQueueItem(i: Int) = controller.removeQueueItem(i)
    fun moveQueueItem(from: Int, to: Int) = controller.moveQueueItem(from, to)
    fun clearQueue() = controller.clearQueue()
    fun stop() = controller.stopPlayback()
    fun startSleepTimer(minutes: Int, fade: Boolean) = controller.startSleepTimer(minutes, fade)
    fun cancelSleepTimer() = controller.cancelSleepTimer()
    fun toggleFavorite() {
        state.value.mediaId?.toLongOrNull()?.let { id -> viewModelScope.launch { userData.toggleFavorite(id) } }
    }
}
