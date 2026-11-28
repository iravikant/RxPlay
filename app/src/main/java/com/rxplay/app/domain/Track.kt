package com.rxplay.app.domain

import android.net.Uri

data class Track(
    val id: Long,
    val uri: Uri,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateAddedSec: Long,
    val trackNumber: Int,
    val mimeType: String,
    val artworkUri: Uri,
    val genre: String = "Unknown genre",
    val folder: String = "Unknown folder",
)

enum class SortOrder(val label: String) {
    Title("Title"), Artist("Artist"), Duration("Duration"), DateAdded("Date added"), Size("File size")
}

fun List<Track>.sortedWith(order: SortOrder): List<Track> = when (order) {
    SortOrder.Title -> sortedBy { it.title.lowercase() }
    SortOrder.Artist -> sortedWith(compareBy({ it.artist.lowercase() }, { it.title.lowercase() }))
    SortOrder.Duration -> sortedByDescending { it.durationMs }
    SortOrder.DateAdded -> sortedByDescending { it.dateAddedSec }
    SortOrder.Size -> sortedByDescending { it.sizeBytes }
}

fun List<Track>.filterByQuery(query: String): List<Track> {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return this
    return filter { it.title.lowercase().contains(q) || it.artist.lowercase().contains(q) || it.album.lowercase().contains(q) }
}
