package com.rxplay.app.feature.library

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rxplay.app.data.local.MediaSourcesDao
import com.rxplay.app.data.local.OpenedDocEntity
import com.rxplay.app.playback.PlayerController
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class FilesViewModel @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val dao: MediaSourcesDao,
    private val player: PlayerController,
) : ViewModel() {
    val files: StateFlow<List<OpenedDocEntity>> = dao.documents().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Plays [uri]. It is remembered in "Files" only if read permission could be persisted. */
    fun open(uri: Uri) {
        viewModelScope.launch {
            val persisted = runCatching { ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }.isSuccess
            val doc = withContext(Dispatchers.IO) { readMetadata(uri) }
            if (persisted) dao.upsertDocument(doc)
            player.playUri(uri, "doc:$uri", doc.title, doc.artist)
        }
    }

    fun play(doc: OpenedDocEntity) = player.playUri(Uri.parse(doc.uri), "doc:${doc.uri}", doc.title, doc.artist)

    fun remove(doc: OpenedDocEntity) {
        viewModelScope.launch {
            dao.deleteDocument(doc.uri)
            runCatching { ctx.contentResolver.releasePersistableUriPermission(Uri.parse(doc.uri), Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        }
    }

    private fun readMetadata(uri: Uri): OpenedDocEntity {
        var title: String? = null; var artist: String? = null; var duration = 0L
        val mmr = MediaMetadataRetriever()
        try {
            mmr.setDataSource(ctx, uri)
            title = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
            artist = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
            duration = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
        } finally { runCatching { mmr.release() } }
        if (title.isNullOrBlank()) title = displayName(uri)?.substringBeforeLast('.') ?: "Audio file"
        return OpenedDocEntity(uri.toString(), title, artist?.takeIf { it.isNotBlank() } ?: "Unknown artist", duration, System.currentTimeMillis())
    }

    private fun displayName(uri: Uri): String? = runCatching {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
    }.getOrNull()
}
