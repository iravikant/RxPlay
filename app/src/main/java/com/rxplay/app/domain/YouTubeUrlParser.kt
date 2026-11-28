package com.rxplay.app.domain

import java.net.URI
import java.net.URLDecoder

/** What the official embedded player needs. Never a media stream URL. */
data class YouTubeRef(val videoId: String?, val playlistId: String?, val startSec: Int = 0) {
    init { require(videoId != null || playlistId != null) }

    /** Stable, normalized URL used for history and "Open in YouTube". */
    val canonicalUrl: String
        get() = when {
            videoId != null -> "https://www.youtube.com/watch?v=$videoId" + (playlistId?.let { "&list=$it" } ?: "") + if (startSec > 0) "&t=${startSec}s" else ""
            else -> "https://www.youtube.com/playlist?list=$playlistId"
        }

    val shortLabel: String get() = videoId ?: "playlist"
}

object YouTubeUrlParser {
    private val hosts = setOf("youtube.com", "www.youtube.com", "m.youtube.com", "music.youtube.com", "youtube-nocookie.com", "www.youtube-nocookie.com", "youtu.be")
    private val videoIdRe = Regex("^[A-Za-z0-9_-]{11}$")
    private val listIdRe = Regex("^[A-Za-z0-9_-]{10,64}$")
    private val pathIdPrefixes = listOf("shorts", "embed", "live", "v")

    /** Returns null for anything that is not a recognizable, embeddable YouTube video/playlist link. */
    fun parse(raw: String): YouTubeRef? {
        val text = raw.trim().let { if (it.contains("://")) it else "https://$it" }
        if (text.length > 2048) return null
        val uri = try { URI(text) } catch (e: Exception) { return null }
        if (uri.scheme?.lowercase() !in setOf("http", "https") || uri.userInfo != null) return null
        val host = uri.host?.lowercase() ?: return null
        if (host !in hosts) return null

        val query = parseQuery(uri.rawQuery)
        val segments = uri.path.orEmpty().split('/').filter { it.isNotEmpty() }

        val videoId: String? = when {
            host == "youtu.be" -> segments.firstOrNull()
            segments.firstOrNull() == "watch" -> query["v"]
            segments.size >= 2 && segments[0] in pathIdPrefixes -> segments[1]
            else -> null
        }?.takeIf { videoIdRe.matches(it) }

        // "RD…" mixes and other auto-generated lists are not embeddable as playlists.
        val listId = query["list"]?.takeIf { listIdRe.matches(it) && !it.startsWith("RD") }

        if (videoId == null && listId == null) return null
        return YouTubeRef(videoId, listId, parseStart(query["t"] ?: query["start"]))
    }

    private fun parseQuery(raw: String?): Map<String, String> =
        raw.orEmpty().split('&').mapNotNull {
            val i = it.indexOf('=')
            if (i <= 0) null else URLDecoder.decode(it.substring(0, i), "UTF-8") to URLDecoder.decode(it.substring(i + 1), "UTF-8")
        }.toMap()

    /** Accepts "90", "90s" and "1h2m3s". */
    internal fun parseStart(t: String?): Int {
        if (t.isNullOrBlank()) return 0
        t.toIntOrNull()?.let { return it.coerceIn(0, 86_400) }
        val m = Regex("^(?:(\\d+)h)?(?:(\\d+)m)?(?:(\\d+)s)?$").matchEntire(t) ?: return 0
        val (h, mi, s) = m.destructured
        return ((h.toIntOrNull() ?: 0) * 3600 + (mi.toIntOrNull() ?: 0) * 60 + (s.toIntOrNull() ?: 0)).coerceIn(0, 86_400)
    }
}
