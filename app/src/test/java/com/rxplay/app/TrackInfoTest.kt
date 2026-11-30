package com.rxplay.app

import com.rxplay.app.domain.TrackInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TrackInfoTest {
    @Test fun formatLabels() {
        assertEquals("MP3", TrackInfo.formatLabel("audio/mpeg"))
        assertEquals("FLAC", TrackInfo.formatLabel("audio/flac"))
        assertEquals("AAC / M4A", TrackInfo.formatLabel("audio/mp4"))
        assertEquals("AAC / M4A", TrackInfo.formatLabel("audio/aac"))
        assertEquals("OGG Vorbis", TrackInfo.formatLabel("audio/ogg"))
        assertEquals("WAV", TrackInfo.formatLabel("audio/x-wav"))
        assertEquals("Audio", TrackInfo.formatLabel(""))
        assertEquals("X-CUSTOM", TrackInfo.formatLabel("audio/x-custom"))
    }
    @Test fun bitrateIsBitsPerMillisecond() {
        // 4 MB over 3 minutes ≈ 186 kbit/s
        assertEquals(186, TrackInfo.approxBitrateKbps(4_000_000, 180_000))
        assertNull(TrackInfo.approxBitrateKbps(0, 1000)); assertNull(TrackInfo.approxBitrateKbps(1000, 0))
    }
    @Test fun sizeFormatting() {
        assertEquals("512 B", TrackInfo.formatSize(512))
        assertEquals("2 KB", TrackInfo.formatSize(2048))
        assertEquals("4.0 MB", TrackInfo.formatSize(4L * 1024 * 1024))
        assertEquals("1.50 GB", TrackInfo.formatSize((1.5 * 1024 * 1024 * 1024).toLong()))
    }
}
