package com.civiluma.youtubedownloader

import com.civiluma.youtubedownloader.engine.YtDlpManager
import com.civiluma.youtubedownloader.model.QualityPreset
import com.civiluma.youtubedownloader.model.UrlKind
import com.civiluma.youtubedownloader.parsing.YouTubeUrlParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreTests {

    @Test
    fun parseYouTubeUrls() {
        val v1 = YouTubeUrlParser.parse("https://www.youtube.com/watch?v=dQw4w9WgXcQ")
        assertEquals(UrlKind.VIDEO, v1.kind)
        assertEquals("dQw4w9WgXcQ", v1.videoId)

        val v2 = YouTubeUrlParser.parse("https://youtu.be/dQw4w9WgXcQ?list=PL123456")
        assertEquals(UrlKind.VIDEO, v2.kind)
        assertEquals("dQw4w9WgXcQ", v2.videoId)
        assertEquals("PL123456", v2.playlistId)

        val shorts = YouTubeUrlParser.parse("https://youtube.com/shorts/abcDEF123")
        assertEquals(UrlKind.VIDEO, shorts.kind)
        assertEquals("abcDEF123", shorts.videoId)

        val pl = YouTubeUrlParser.parse("https://www.youtube.com/playlist?list=PL999888777")
        assertEquals(UrlKind.PLAYLIST, pl.kind)
        assertEquals("PL999888777", pl.playlistId)

        val bad = YouTubeUrlParser.parse("https://example.com/watch?v=123456")
        assertEquals(UrlKind.UNKNOWN, bad.kind)
    }

    @Test
    fun verifyQualityPresetSelectorsUpTo8K() {
        assertEquals(4320, QualityPreset.Q_8K.maxHeight)
        assertTrue(QualityPreset.Q_8K.toYtDlpFormatSelector().contains("height<=4320"))
        assertTrue(QualityPreset.Q_4K.toYtDlpFormatSelector().contains("height<=2160"))
        assertTrue(QualityPreset.AUDIO_MP3.isAudioOnly)
    }

    @Test
    fun parseSingleVideoJsonUpTo8K() {
        val json = """
            {
              "id": "test8k123",
              "title": "8K Nature Demo",
              "uploader": "DemoChannel",
              "duration": 240,
              "formats": [
                {"format_id": "137", "height": 1080, "ext": "mp4", "vcodec": "avc1", "acodec": "none", "filesize": 50000000},
                {"format_id": "313", "height": 2160, "ext": "webm", "vcodec": "vp9", "acodec": "none", "filesize": 200000000},
                {"format_id": "402", "height": 4320, "ext": "mp4", "vcodec": "av01", "acodec": "none", "filesize": 950000000}
              ]
            }
        """.trimIndent()

        val meta = YtDlpManager.parseSingleVideoJson("https://www.youtube.com/watch?v=test8k123", json)
        assertEquals("8K Nature Demo", meta.title)
        assertEquals(listOf(4320, 2160, 1080), meta.availableHeights)
        assertEquals(3, meta.formats.size)
    }

    @Test
    fun parsePlaylistJsonFiltersDeleted() {
        val json = """
            {
              "title": "Coding Series",
              "entries": [
                {"id": "vid1", "title": "Lesson 1", "duration": 300},
                {"id": "vid2", "title": "[Deleted video]", "duration": 0},
                {"id": "vid3", "title": "Lesson 2", "duration": 420}
              ]
            }
        """.trimIndent()

        val pl = YtDlpManager.parsePlaylistJson("https://www.youtube.com/playlist?list=PL1", "PL1", json)
        assertEquals("Coding Series", pl.title)
        assertEquals(2, pl.items.size)
        assertEquals("vid3", pl.items[1].videoId)
    }
}
