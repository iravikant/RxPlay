package com.rxplay.app.playback

import android.net.Uri

data class PlaybackUiState(
    val hasMedia: Boolean = false,
    val connected: Boolean = false,
    val mediaId: String? = null,
    val title: String = "",
    val artist: String = "",
    val artworkUri: Uri? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val durationMs: Long = 0L,
    val shuffle: Boolean = false,
    val repeatMode: Int = 0, // Player.REPEAT_MODE_*
    val speed: Float = 1f,
    val error: String? = null,
)

data class QueueItem(val mediaId: String, val title: String, val artist: String, val artworkUri: Uri?)
data class QueueState(val items: List<QueueItem> = emptyList(), val currentIndex: Int = -1)
