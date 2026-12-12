package com.civiluma.youtubedownloader.parsing

import com.civiluma.youtubedownloader.model.ParsedYouTubeUrl
import com.civiluma.youtubedownloader.model.UrlKind
import java.net.URI

object YouTubeUrlParser {
    private val SHORTS_REGEX = Regex("^/?shorts/([A-Za-z0-9_-]{6,})")
    private val LIVE_REGEX = Regex("^/?live/([A-Za-z0-9_-]{6,})")
    private val EMBED_REGEX = Regex("^/?embed/([A-Za-z0-9_-]{6,})")

    fun parse(rawInput: String): ParsedYouTubeUrl {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return ParsedYouTubeUrl(rawInput, UrlKind.UNKNOWN)

        val normalized = when {
            trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            trimmed.startsWith("youtube.com", ignoreCase = true) ||
                trimmed.startsWith("www.youtube.com", ignoreCase = true) ||
                trimmed.startsWith("m.youtube.com", ignoreCase = true) ||
                trimmed.startsWith("music.youtube.com", ignoreCase = true) ||
                trimmed.startsWith("youtu.be", ignoreCase = true) -> "https://$trimmed"
            else -> return ParsedYouTubeUrl(rawInput, UrlKind.UNKNOWN)
        }

        val uri = try {
            URI(normalized)
        } catch (_: Exception) {
            return ParsedYouTubeUrl(rawInput, UrlKind.UNKNOWN)
        }

        val host = uri.host?.lowercase() ?: return ParsedYouTubeUrl(rawInput, UrlKind.UNKNOWN)
        val path = (uri.path ?: "").trim('/')
        val query = parseQuery(uri.rawQuery)

        if (host == "youtu.be") {
            val vid = path.substringBefore('/').takeIf { it.isNotBlank() }
                ?: return ParsedYouTubeUrl(rawInput, UrlKind.UNKNOWN)
            val listId = query["list"]?.takeIf { it.isNotBlank() }
            return ParsedYouTubeUrl(
                originalUrl = rawInput,
                kind = UrlKind.VIDEO,
                videoId = vid,
                playlistId = listId,
                canonicalUrl = "https://www.youtube.com/watch?v=$vid"
            )
        }

        val isYouTubeHost = host == "youtube.com" ||
            host == "www.youtube.com" ||
            host == "m.youtube.com" ||
            host == "music.youtube.com" ||
            host.endsWith(".youtube.com")

        if (!isYouTubeHost) return ParsedYouTubeUrl(rawInput, UrlKind.UNKNOWN)

        val listId = query["list"]?.takeIf { it.isNotBlank() }
        if (path == "playlist" && listId != null) {
            return ParsedYouTubeUrl(
                originalUrl = rawInput,
                kind = UrlKind.PLAYLIST,
                playlistId = listId,
                canonicalUrl = "https://www.youtube.com/playlist?list=$listId"
            )
        }

        if (path == "watch") {
            val vid = query["v"]?.takeIf { it.isNotBlank() }
            if (vid != null) {
                return ParsedYouTubeUrl(
                    originalUrl = rawInput,
                    kind = UrlKind.VIDEO,
                    videoId = vid,
                    playlistId = listId,
                    canonicalUrl = "https://www.youtube.com/watch?v=$vid"
                )
            }
        }

        SHORTS_REGEX.find(path)?.let { m ->
            val vid = m.groupValues[1]
            return ParsedYouTubeUrl(
                originalUrl = rawInput,
                kind = UrlKind.VIDEO,
                videoId = vid,
                playlistId = listId,
                canonicalUrl = "https://www.youtube.com/watch?v=$vid"
            )
        }

        LIVE_REGEX.find(path)?.let { m ->
            val vid = m.groupValues[1]
            return ParsedYouTubeUrl(
                originalUrl = rawInput,
                kind = UrlKind.VIDEO,
                videoId = vid,
                playlistId = listId,
                canonicalUrl = "https://www.youtube.com/watch?v=$vid"
            )
        }

        EMBED_REGEX.find(path)?.let { m ->
            val vid = m.groupValues[1]
            return ParsedYouTubeUrl(
                originalUrl = rawInput,
                kind = UrlKind.VIDEO,
                videoId = vid,
                playlistId = listId,
                canonicalUrl = "https://www.youtube.com/watch?v=$vid"
            )
        }

        return ParsedYouTubeUrl(rawInput, UrlKind.UNKNOWN)
    }

    private fun parseQuery(rawQuery: String?): Map<String, String> {
        if (rawQuery.isNullOrBlank()) return emptyMap()
        val out = mutableMapOf<String, String>()
        for (pair in rawQuery.split('&')) {
            val idx = pair.indexOf('=')
            if (idx > 0) {
                out[pair.substring(0, idx)] = pair.substring(idx + 1)
            }
        }
        return out
    }
}
