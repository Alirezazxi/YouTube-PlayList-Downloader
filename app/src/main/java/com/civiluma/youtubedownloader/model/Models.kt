package com.civiluma.youtubedownloader.model

enum class UrlKind {
    VIDEO,
    PLAYLIST,
    UNKNOWN
}

data class ParsedYouTubeUrl(
    val originalUrl: String,
    val kind: UrlKind,
    val videoId: String? = null,
    val playlistId: String? = null,
    val canonicalUrl: String = ""
)

enum class QualityPreset(
    val id: String,
    val label: String,
    val maxHeight: Int,
    val isAudioOnly: Boolean = false
) {
    Q_8K("8k", "8K (4320p)", 4320),
    Q_4K("4k", "4K (2160p)", 2160),
    Q_1440P("1440p", "2K (1440p)", 1440),
    Q_1080P("1080p", "Full HD (1080p)", 1080),
    Q_720P("720p", "HD (720p)", 720),
    Q_480P("480p", "SD (480p)", 480),
    Q_360P("360p", "360p", 360),
    AUDIO_MP3("mp3", "Audio MP3", 0, isAudioOnly = true),
    AUDIO_M4A("m4a", "Audio M4A", 0, isAudioOnly = true);

    fun toYtDlpFormatSelector(): String {
        return when (this) {
            AUDIO_MP3, AUDIO_M4A -> "bestaudio/best"
            else -> "bestvideo[height<=${maxHeight}]+bestaudio/best[height<=${maxHeight}]/best"
        }
    }

    companion object {
        fun fromId(id: String): QualityPreset =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: Q_1080P
    }
}

data class VideoFormatInfo(
    val formatId: String,
    val resolutionLabel: String,
    val height: Int,
    val ext: String,
    val vcodec: String,
    val acodec: String,
    val filesizeBytes: Long?
)

data class VideoMetadata(
    val videoId: String,
    val url: String,
    val title: String,
    val uploader: String = "",
    val durationSeconds: Int = 0,
    val availableHeights: List<Int> = emptyList(),
    val formats: List<VideoFormatInfo> = emptyList()
)

data class PlaylistItemSummary(
    val index: Int,
    val videoId: String,
    val url: String,
    val title: String,
    val durationSeconds: Int = 0
)

data class PlaylistMetadata(
    val playlistId: String,
    val url: String,
    val title: String,
    val items: List<PlaylistItemSummary> = emptyList()
)

enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    FAILED,
    CANCELED
}

enum class ContainerFormat(val ext: String) {
    MP4("mp4"),
    MKV("mkv")
}

enum class AppLanguage {
    FA,
    EN
}

enum class AppFontChoice {
    GOHAR,
    IRAN_NASTALIQ,
    CLASSIC_SERIF
}

data class AppSettings(
    val language: AppLanguage = AppLanguage.FA,
    val isDarkTheme: Boolean = false,
    val fontChoice: AppFontChoice = AppFontChoice.GOHAR,
    val textSizeSp: Float = 14f,
    val defaultQuality: QualityPreset = QualityPreset.Q_4K,
    val containerFormat: ContainerFormat = ContainerFormat.MP4,
    val maxRetries: Int = 5,
    val timeoutSeconds: Int = 30,
    val speedLimitKbps: Int = 0,
    val createPlaylistSubfolder: Boolean = true,
    val customTreeUri: String? = null,
    val customFolderDisplayName: String = "Downloads/YouTubeDownloader"
)

data class DownloadTaskItem(
    val id: String,
    val index: Int,
    val videoId: String,
    val url: String,
    val title: String,
    val durationSeconds: Int = 0,
    val qualityPreset: QualityPreset,
    val containerFormat: ContainerFormat = ContainerFormat.MP4,
    val destinationRelativeSubdir: String = "",
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val progressPercent: Float = 0f,
    val etaSeconds: Long = -1L,
    val statusLine: String = "",
    val outputFilePath: String = "",
    val errorMessage: String = ""
)
