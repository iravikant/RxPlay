package com.rxplay.app.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.rxplay.app.domain.Track
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MediaStoreAudioSource @Inject constructor(@ApplicationContext private val context: Context) {

    private val albumArtBase = Uri.parse("content://media/external/audio/albumart")

    /** Queries MediaStore on Dispatchers.IO; the cursor is always closed via `use`. */
    suspend fun loadAll(): List<Track> = query(
        "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} > 0", null,
        "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC",
    )

    /** Returns null when the file was deleted or is no longer accessible. */
    suspend fun findById(id: Long): Track? = query("${MediaStore.Audio.Media._ID} = ?", arrayOf(id.toString()), null).firstOrNull()

    private suspend fun query(selection: String, args: Array<String>?, sort: String?): List<Track> = withContext(Dispatchers.IO) {
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM, MediaStore.Audio.Media.ALBUM_ID, MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.SIZE, MediaStore.Audio.Media.DATE_ADDED, MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.MIME_TYPE,
        ) + extraColumns()
        val pathCol = pathColumn()
        val out = ArrayList<Track>(1024)
        context.contentResolver.query(collection, projection, selection, args, sort)
            ?.use { c ->
                val iId = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val iTitle = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val iArtist = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val iAlbum = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val iAlbumId = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val iDur = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val iSize = c.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val iAdded = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val iTrack = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
                val iMime = c.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val iPath = c.getColumnIndex(pathCol)
                val iGenre = if (Build.VERSION.SDK_INT >= 30) c.getColumnIndex(MediaStore.Audio.AudioColumns.GENRE) else -1
                while (c.moveToNext()) {
                    val id = c.getLong(iId)
                    val albumId = c.getLong(iAlbumId)
                    out += Track(
                        id = id,
                        uri = ContentUris.withAppendedId(collection, id),
                        title = c.getString(iTitle).cleanOr("Unknown title"),
                        artist = c.getString(iArtist).cleanOr("Unknown artist"),
                        album = c.getString(iAlbum).cleanOr("Unknown album"),
                        albumId = albumId,
                        durationMs = c.getLong(iDur),
                        sizeBytes = c.getLong(iSize),
                        dateAddedSec = c.getLong(iAdded),
                        trackNumber = c.getInt(iTrack) % 1000,
                        mimeType = c.getString(iMime) ?: "audio/*",
                        genre = if (iGenre >= 0) c.getString(iGenre).cleanOr("Unknown genre") else "Unknown genre",
                        folder = if (iPath < 0) "Unknown folder" else folderOf(c.getString(iPath)),
                        artworkUri = ContentUris.withAppendedId(albumArtBase, albumId),
                    )
                }
            }
        out
    }

    private fun pathColumn(): String =
        if (Build.VERSION.SDK_INT >= 29) MediaStore.MediaColumns.RELATIVE_PATH else MediaStore.Audio.Media.DATA

    private fun extraColumns(): Array<String> = buildList {
        add(pathColumn())
        if (Build.VERSION.SDK_INT >= 30) add(MediaStore.Audio.AudioColumns.GENRE)
    }.toTypedArray()

    /** RELATIVE_PATH is already a folder ("Music/Albums/"); DATA (API < 29) is a file path. */
    private fun folderOf(raw: String?): String {
        if (raw.isNullOrBlank()) return "Unknown folder"
        val folder = if (Build.VERSION.SDK_INT >= 29) raw else raw.substringBeforeLast('/', "")
        return folder.trim('/').ifEmpty { "Storage root" }
    }

    suspend fun findByIds(ids: List<Long>): List<Track> {
        if (ids.isEmpty()) return emptyList()
        val found = ids.distinct().chunked(500).flatMap { chunk ->
            query("${MediaStore.Audio.Media._ID} IN (${chunk.joinToString(",") { "?" }})", chunk.map { it.toString() }.toTypedArray(), null)
        }.associateBy { it.id }
        return ids.mapNotNull { found[it] }
    }

    // MediaStore reports "<unknown>" for missing tags.
    private fun String?.cleanOr(fallback: String): String =
        if (this.isNullOrBlank() || this == "<unknown>") fallback else this
}
