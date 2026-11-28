package com.rxplay.app.domain

import android.net.Uri

enum class BrowseKind(val label: String) { Albums("Albums"), Artists("Artists"), Genres("Genres"), Folders("Folders") }

data class TrackGroup(val key: String, val title: String, val subtitle: String, val artwork: Uri?, val tracks: List<Track>)

fun List<Track>.groupFor(kind: BrowseKind): List<TrackGroup> {
    val grouped: Map<String, List<Track>> = when (kind) {
        BrowseKind.Albums -> groupBy { "${it.albumId}|${it.album}" }
        BrowseKind.Artists -> groupBy { it.artist }
        BrowseKind.Genres -> groupBy { it.genre }
        BrowseKind.Folders -> groupBy { it.folder }
    }
    return grouped.map { (key, tracks) ->
        val ordered = if (kind == BrowseKind.Albums) tracks.sortedWith(compareBy({ it.trackNumber }, { it.title.lowercase() }))
        else tracks.sortedBy { it.title.lowercase() }
        val first = ordered.first()
        val count = "${tracks.size} song" + if (tracks.size == 1) "" else "s"
        when (kind) {
            BrowseKind.Albums -> {
                val artists = tracks.map { it.artist }.distinct()
                TrackGroup(key, first.album, (if (artists.size == 1) artists[0] else "Various artists") + " · $count", first.artworkUri, ordered)
            }
            BrowseKind.Artists -> TrackGroup(key, key, count, first.artworkUri, ordered)
            BrowseKind.Genres -> TrackGroup(key, key, count, first.artworkUri, ordered)
            BrowseKind.Folders -> TrackGroup(key, key.substringAfterLast('/'), "$key · $count", first.artworkUri, ordered)
        }
    }.sortedBy { it.title.lowercase() }
}
