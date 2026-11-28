package com.rxplay.app.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rxplay.app.core.util.SettingsStore
import com.rxplay.app.core.util.SleepDefaults
import com.rxplay.app.core.util.ThemeMode
import com.rxplay.app.data.LibraryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val store: SettingsStore,
    private val library: LibraryRepository,
) : ViewModel() {
    private fun <T> kotlinx.coroutines.flow.Flow<T>.eager(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)

    val themeMode = store.themeMode.eager(ThemeMode.System)
    val resumeQueue = store.resumeQueue.eager(true)
    val sleepDefaults = store.sleepDefaults.eager(SleepDefaults())
    /** null = library not loaded yet */
    val trackCount: StateFlow<Int?> = library.tracks.map { it?.size }.eager(null)
    val refreshing = MutableStateFlow(false)

    fun setTheme(m: ThemeMode) { viewModelScope.launch { store.setThemeMode(m) } }
    fun setResumeQueue(v: Boolean) { viewModelScope.launch { store.setResumeQueue(v) } }
    fun setSleepMinutes(m: Int) { viewModelScope.launch { store.setSleepMinutes(m) } }
    fun setSleepFade(v: Boolean) { viewModelScope.launch { store.setSleepFade(v) } }

    fun refreshLibrary() {
        if (refreshing.value) return
        viewModelScope.launch { refreshing.value = true; runCatching { library.refresh() }; refreshing.value = false }
    }
}
