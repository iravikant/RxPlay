package com.rxplay.app.feature.online

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rxplay.app.core.util.NetworkMonitor
import com.rxplay.app.core.util.SharedLinkBus
import com.rxplay.app.data.local.MediaSourcesDao
import com.rxplay.app.data.local.StreamHistoryEntity
import com.rxplay.app.domain.StreamUrlResult
import com.rxplay.app.domain.StreamUrlValidator
import com.rxplay.app.domain.YouTubeUrlParser
import com.rxplay.app.playback.PlayerController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * URL intake is separate from the Media3 player. YouTube URLs launch one visible
 * YouTubeVideoActivity, while legitimate direct streams are owned by Media3.
 * This prevents a stale local-media Play action from being mistaken for YouTube playback.
 */
@HiltViewModel
class OnlineViewModel @Inject constructor(
    private val dao: MediaSourcesDao,
    private val player: PlayerController,
    monitor: NetworkMonitor,
    private val sharedLinks: SharedLinkBus,
) : ViewModel() {
    val input = MutableStateFlow("")
    val message = MutableStateFlow<String?>(null)
    val history: StateFlow<List<StreamHistoryEntity>> = dao.streams()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val online: StateFlow<Boolean> = monitor.isOnline
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    // A conflated one-shot event survives the gap between accepting a shared URL
    // and the Online tab starting to collect. It never reopens on recomposition.
    private val launchRequests = Channel<String>(Channel.CONFLATED)
    val videoLaunches = launchRequests.receiveAsFlow()

    init {
        viewModelScope.launch {
            sharedLinks.pending.collect { shared ->
                if (shared != null) {
                    input.value = extractUrl(shared)
                    sharedLinks.consume()
                    // Shared YouTube links follow the exact same path as pasted links.
                    play(input.value)
                }
            }
        }
    }

    /** Share sheets often contain a video title followed by a URL. */
    private fun extractUrl(text: String): String =
        Regex("https?://\\S+").find(text)?.value ?: text.trim()

    fun playTyped() = play(input.value)

    fun play(raw: String) {
        val url = extractUrl(raw)
        when (val result = StreamUrlValidator.validate(url)) {
            is StreamUrlResult.Valid -> {
                message.value = null
                input.value = ""
                viewModelScope.launch {
                    dao.upsertStream(StreamHistoryEntity(result.url, result.label, System.currentTimeMillis()))
                }
                player.playUri(Uri.parse(result.url), "stream:${result.url}", result.label, result.host)
            }
            is StreamUrlResult.Invalid -> message.value = result.reason
            StreamUrlResult.YouTube -> openYouTube(url)
        }
    }

    private fun openYouTube(raw: String) {
        val ref = YouTubeUrlParser.parse(raw)
        if (ref == null) {
            message.value = "This YouTube URL isn't supported. Paste a video, Shorts, or playlist link."
            return
        }
        message.value = null
        input.value = "" // clear immediately after a valid Play request

        // Pausing was not enough: notification/headset/Quick Settings Play could
        // restart the old local song. Stop and clear that media session's queue.
        player.relinquishForExternalVideo()

        viewModelScope.launch {
            dao.upsertStream(
                StreamHistoryEntity(ref.canonicalUrl, "YouTube · ${ref.shortLabel}", System.currentTimeMillis()),
            )
        }
        launchRequests.trySend(ref.canonicalUrl)
    }

    /** Restore the URL if Android cannot open its dedicated PiP activity. */
    fun onVideoLaunchFailed(url: String) {
        input.value = url
        message.value = "Couldn't open the floating video player on this device."
    }

    fun retry() = player.retry()
    fun remove(url: String) { viewModelScope.launch { dao.deleteStream(url) } }
}
