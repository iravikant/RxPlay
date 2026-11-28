package com.rxplay.app.data

import com.rxplay.app.domain.Track
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/** In-memory library cache fed by MediaStore. Room-backed caching arrives in Phase 2. */
@Singleton
class LibraryRepository @Inject constructor(private val source: MediaStoreAudioSource) {
    private val _tracks = MutableStateFlow<List<Track>?>(null) // null = not loaded yet
    val tracks: StateFlow<List<Track>?> = _tracks.asStateFlow()
    private val mutex = Mutex()

    suspend fun refresh() = mutex.withLock {
        _tracks.value = runCatching { source.loadAll() }.getOrElse { emptyList() }
    }
}
