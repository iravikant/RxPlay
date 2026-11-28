package com.rxplay.app.feature.online

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rxplay.app.core.util.NetworkMonitor
import com.rxplay.app.data.local.MediaSourcesDao
import com.rxplay.app.data.local.StreamHistoryEntity
import com.rxplay.app.domain.StreamUrlResult
import com.rxplay.app.domain.StreamUrlValidator
import com.rxplay.app.domain.YouTubeRef
import com.rxplay.app.domain.YouTubeUrlParser
import com.rxplay.app.core.util.SharedLinkBus
import com.rxplay.app.playback.PlayerController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class OnlineViewModel @Inject constructor(
    private val dao: MediaSourcesDao,
    private val player: PlayerController,
    monitor: NetworkMonitor,
    private val sharedLinks: SharedLinkBus,
) : ViewModel() {
    val input = MutableStateFlow("")
    val message = MutableStateFlow<String?>(null)
    val history: StateFlow<List<StreamHistoryEntity>> = dao.streams().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val online: StateFlow<Boolean> = monitor.isOnline.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    /** Video currently shown in the embedded YouTube player (null = none). */
    val youtube = MutableStateFlow<YouTubeRef?>(null)
    val youtubeTitle = MutableStateFlow<String?>(null)
    val youtubeError = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch {
            sharedLinks.pending.collect { link ->
                if (link != null) { input.value = link; play(extractUrl(link)); sharedLinks.consume() }
            }
        }
    }

    /** Share sheets often send "Title https://…" — pick the first URL. */
    private fun extractUrl(text: String): String =
        Regex("https?://\\S+").find(text)?.value ?: text

    fun playTyped() = play(input.value)

    fun play(raw: String) {
        when (val r = StreamUrlValidator.validate(raw)) {
            is StreamUrlResult.Valid -> {
                closeYouTube()
                message.value = null
                viewModelScope.launch { dao.upsertStream(StreamHistoryEntity(r.url, r.label, System.currentTimeMillis())) }
                player.playUri(Uri.parse(r.url), "stream:${r.url}", r.label, r.host)
            }
            is StreamUrlResult.Invalid -> message.value = r.reason
            StreamUrlResult.YouTube -> openYouTube(raw)
        }
    }

    private fun openYouTube(raw: String) {
        val ref = YouTubeUrlParser.parse(raw)
        if (ref == null) {
            message.value = "That YouTube link can't be opened in the embedded player. Paste a normal video, Shorts or playlist link."
            return
        }
        message.value = null
        player.pause() // one thing at a time: local audio yields to the visible video
        youtubeError.value = null; youtubeTitle.value = null
        youtube.value = ref
        viewModelScope.launch { dao.upsertStream(StreamHistoryEntity(ref.canonicalUrl, "YouTube · ${ref.shortLabel}", System.currentTimeMillis())) }
    }

    fun onYouTubeTitle(title: String) {
        val ref = youtube.value ?: return
        youtubeTitle.value = title
        viewModelScope.launch { dao.upsertStream(StreamHistoryEntity(ref.canonicalUrl, "YouTube · $title", System.currentTimeMillis())) }
    }

    fun onYouTubeFailure(msg: String) { youtubeError.value = msg }
    fun closeYouTube() { youtube.value = null; youtubeTitle.value = null; youtubeError.value = null }

    fun retry() = player.retry()
    fun remove(url: String) { viewModelScope.launch { dao.deleteStream(url) } }
}
