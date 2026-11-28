package com.rxplay.app.domain

import java.net.URI
import java.net.URISyntaxException

sealed interface StreamUrlResult {
    data class Valid(val url: String, val host: String, val label: String) : StreamUrlResult
    data class Invalid(val reason: String) : StreamUrlResult
    /** YouTube is never streamed as raw audio; it is handled by the embedded player instead. */
    data object YouTube : StreamUrlResult
}

object StreamUrlValidator {
    private val youtubeHosts = listOf("youtube.com", "youtu.be", "youtube-nocookie.com", "googlevideo.com")

    fun isYouTubeHost(host: String) = youtubeHosts.any { host == it || host.endsWith(".$it") }

    fun validate(raw: String): StreamUrlResult {
        val text = raw.trim()
        if (text.isEmpty()) return StreamUrlResult.Invalid("Paste an audio stream URL.")
        if (text.length > 2048) return StreamUrlResult.Invalid("That URL is too long.")
        val uri = try { URI(text) } catch (e: URISyntaxException) { return StreamUrlResult.Invalid("That doesn't look like a valid URL.") }
        when (uri.scheme?.lowercase()) {
            "https" -> Unit
            "http" -> return StreamUrlResult.Invalid("Only secure https:// streams are supported.")
            else -> return StreamUrlResult.Invalid("Enter a full https:// URL.")
        }
        val host = uri.host?.lowercase()?.takeIf { it.isNotBlank() } ?: return StreamUrlResult.Invalid("That URL has no valid host.")
        if (uri.userInfo != null) return StreamUrlResult.Invalid("URLs with embedded credentials aren't supported.")
        if (isYouTubeHost(host)) return StreamUrlResult.YouTube
        val label = uri.path?.substringAfterLast('/')?.substringBeforeLast('.')?.takeIf { it.isNotBlank() } ?: host
        return StreamUrlResult.Valid(uri.toString(), host, label)
    }
}
