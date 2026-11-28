package com.rxplay.app

import com.rxplay.app.domain.StreamUrlResult
import com.rxplay.app.domain.StreamUrlValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamUrlValidatorTest {
    @Test fun acceptsHttpsStream() {
        val r = StreamUrlValidator.validate("  https://radio.example.com/live/morning%20mix.mp3 ") as StreamUrlResult.Valid
        assertEquals("radio.example.com", r.host)
        assertEquals("morning mix", r.label)
    }
    @Test fun acceptsHls() = assertTrue(StreamUrlValidator.validate("https://cdn.example.com/a/index.m3u8") is StreamUrlResult.Valid)
    @Test fun rejectsCleartextHttp() = assertTrue(StreamUrlValidator.validate("http://example.com/a.mp3") is StreamUrlResult.Invalid)
    @Test fun rejectsGarbageAndEmpty() {
        assertTrue(StreamUrlValidator.validate("") is StreamUrlResult.Invalid)
        assertTrue(StreamUrlValidator.validate("not a url") is StreamUrlResult.Invalid)
        assertTrue(StreamUrlValidator.validate("javascript:alert(1)") is StreamUrlResult.Invalid)
        assertTrue(StreamUrlValidator.validate("file:///sdcard/a.mp3") is StreamUrlResult.Invalid)
    }
    @Test fun rejectsEmbeddedCredentials() = assertTrue(StreamUrlValidator.validate("https://user:pw@example.com/a.mp3") is StreamUrlResult.Invalid)
    @Test fun youtubeIsNeverStreamedAsAudio() {
        listOf("https://www.youtube.com/watch?v=abc", "https://youtu.be/abc", "https://music.youtube.com/watch?v=x", "https://rr1.googlevideo.com/x")
            .forEach { assertEquals(StreamUrlResult.YouTube, StreamUrlValidator.validate(it)) }
    }
    @Test fun lookalikeHostIsNotYouTube() = assertTrue(StreamUrlValidator.validate("https://notyoutube.com/a.mp3") is StreamUrlResult.Valid)
}
