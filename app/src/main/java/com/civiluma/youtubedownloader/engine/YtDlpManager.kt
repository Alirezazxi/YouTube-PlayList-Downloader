package com.civiluma.youtubedownloader.engine

import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
import androidx.documentfile.provider.DocumentFile
import com.civiluma.youtubedownloader.model.AppSettings
import com.civiluma.youtubedownloader.model.DownloadTaskItem
import com.civiluma.youtubedownloader.model.PlaylistItemSummary
import com.civiluma.youtubedownloader.model.PlaylistMetadata
import com.civiluma.youtubedownloader.model.VideoFormatInfo
import com.civiluma.youtubedownloader.model.VideoMetadata
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

class YtDlpManager(private val context: Context) {
    private val initMutex = Mutex()
    @Volatile
    private var initialized = false

    suspend fun ensureInitialized(): Result<Unit> = withContext(Dispatchers.IO) {
        if (initialized) return@withContext Result.success(Unit)
        initMutex.withLock {
            if (initialized) return@withLock Result.success(Unit)
            try {
                YoutubeDL.getInstance().init(context.applicationContext)
                FFmpeg.getInstance().init(context.applicationContext)
                initialized = true
                Result.success(Unit)
            } catch (t: Throwable) {
                Result.failure(t)
            }
        }
    }

    suspend fun getYtDlpVersion(): String = withContext(Dispatchers.IO) {
        ensureInitialized()
        runCatching { YoutubeDL.getInstance().version(context.applicationContext) ?: "unknown" }
            .getOrDefault("unknown")
    }

    suspend fun updateYtDlp(useNightly: Boolean = false): Result<String> = withContext(Dispatchers.IO) {
        ensureInitialized().onFailure { return@withContext Result.failure(it) }
        try {
            val channel = if (useNightly) YoutubeDL.UpdateChannel.NIGHTLY else YoutubeDL.UpdateChannel.STABLE
            val status = YoutubeDL.getInstance().updateYoutubeDL(
                context.applicationContext,
                channel
            )
            val ver = YoutubeDL.getInstance().version(context.applicationContext) ?: "latest"
            Result.success("${status?.name ?: "DONE"} ($ver)")
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun inspectSingleVideo(url: String): Result<VideoMetadata> = withContext(Dispatchers.IO) {
        ensureInitialized().onFailure { return@withContext Result.failure(it) }
        try {
            val req = YoutubeDLRequest(url).apply {
                addOption("--dump-single-json")
                addOption("--no-playlist")
                addOption("--no-warnings")
            }
            val resp = YoutubeDL.getInstance().execute(req, null, null)
            val json = resp.out?.trim().orEmpty()
            if (json.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Empty yt-dlp metadata response"))
            }
            Result.success(parseSingleVideoJson(url, json))
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun inspectPlaylist(url: String, playlistId: String): Result<PlaylistMetadata> = withContext(Dispatchers.IO) {
        ensureInitialized().onFailure { return@withContext Result.failure(it) }
        try {
            val req = YoutubeDLRequest(url).apply {
                addOption("--flat-playlist")
                addOption("--dump-single-json")
                addOption("--no-warnings")
            }
            val resp = YoutubeDL.getInstance().execute(req, null, null)
            val json = resp.out?.trim().orEmpty()
            if (json.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Empty yt-dlp playlist response"))
            }
            Result.success(parsePlaylistJson(url, playlistId, json))
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun executeDownload(
        task: DownloadTaskItem,
        settings: AppSettings,
        processId: String,
        onProgress: (percent: Float, etaSeconds: Long, line: String) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        ensureInitialized().onFailure { return@withContext Result.failure(it) }
        try {
            // Write into app-owned external staging folder first to avoid Scoped Storage Errno 13
            val stagingRoot = File(
                context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
                "yt_staging/${task.id}"
            ).apply {
                if (!exists()) mkdirs()
            }

            val prefix = if (task.index > 0 && task.destinationRelativeSubdir.isNotBlank()) {
                String.format("%02d - ", task.index)
            } else ""

            val outputTemplate = File(stagingRoot, "${prefix}%(title).85B.%(ext)s").absolutePath

            val req = YoutubeDLRequest(task.url).apply {
                addOption("--no-playlist")
                addOption("--continue")
                addOption("--no-mtime")
                addOption("--retries", settings.maxRetries.coerceIn(1, 15).toString())
                addOption("--fragment-retries", settings.maxRetries.coerceIn(1, 15).toString())
                addOption("--socket-timeout", settings.timeoutSeconds.coerceIn(10, 120).toString())
                if (settings.speedLimitKbps > 0) {
                    addOption("--limit-rate", "${settings.speedLimitKbps}K")
                }

                addOption("-f", task.qualityPreset.toYtDlpFormatSelector())
                if (task.qualityPreset.isAudioOnly) {
                    addOption("-x")
                    addOption("--audio-format", if (task.qualityPreset.id == "mp3") "mp3" else "m4a")
                    addOption("--audio-quality", "0")
                } else {
                    addOption("--merge-output-format", task.containerFormat.ext)
                }

                addOption("-o", outputTemplate)
            }

            YoutubeDL.getInstance().execute(req, processId) { progress, etaInSeconds, line ->
                onProgress(progress.coerceIn(0f, 100f), etaInSeconds, line ?: "")
            }

            val producedFile = stagingRoot.listFiles()
                ?.filter { it.isFile && !it.name.endsWith(".part") && !it.name.endsWith(".ytdl") }
                ?.maxByOrNull { it.lastModified() }
                ?: return@withContext Result.failure(IllegalStateException("Output file not found after merge"))

            val finalPath = publishOutputFile(
                sourceFile = producedFile,
                subdir = task.destinationRelativeSubdir,
                settings = settings
            )

            stagingRoot.deleteRecursively()
            Result.success(finalPath)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    fun cancelProcess(processId: String) {
        runCatching {
            YoutubeDL.getInstance().destroyProcessById(processId)
        }
    }

    private fun publishOutputFile(
        sourceFile: File,
        subdir: String,
        settings: AppSettings
    ): String {
        val safeSubdir = subdir
            .replace(Regex("[\\\\/:*?\"<>|\\x00-\\x1F]"), "_")
            .trim()
            .trim('.')

        // 1. If user chose a custom SAF folder, write directly into it
        settings.customTreeUri?.let { treeUriStr ->
            val treeUri = Uri.parse(treeUriStr)
            var dirDoc = DocumentFile.fromTreeUri(context, treeUri)
            if (dirDoc != null) {
                if (safeSubdir.isNotBlank()) {
                    dirDoc = dirDoc.findFile(safeSubdir) ?: dirDoc.createDirectory(safeSubdir) ?: dirDoc
                }
                val mime = if (sourceFile.extension.equals("mp3", true)) "audio/mpeg" else "video/*"
                val destDoc = dirDoc.createFile(mime, sourceFile.name)
                if (destDoc != null) {
                    context.contentResolver.openOutputStream(destDoc.uri)?.use { out ->
                        FileInputStream(sourceFile).use { input ->
                            input.copyTo(out)
                        }
                    }
                    return "${settings.customFolderDisplayName}/$safeSubdir/${sourceFile.name}"
                }
            }
        }

        // 2. Default: Public Downloads/YouTubeDownloader (fallback to app external Downloads)
        val publicBase = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            "YouTubeDownloader"
        )
        val targetDir = if (safeSubdir.isNotBlank()) File(publicBase, safeSubdir) else publicBase
        if (!targetDir.exists()) targetDir.mkdirs()

        val finalDir = if (targetDir.exists() && targetDir.canWrite()) {
            targetDir
        } else {
            val appBase = File(
                context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
                "YouTubeDownloader"
            )
            val fallback = if (safeSubdir.isNotBlank()) File(appBase, safeSubdir) else appBase
            if (!fallback.exists()) fallback.mkdirs()
            fallback
        }

        var destFile = File(finalDir, sourceFile.name)
        if (destFile.exists()) {
            val base = sourceFile.nameWithoutExtension
            val ext = sourceFile.extension
            var idx = 1
            while (destFile.exists() && idx < 1000) {
                destFile = File(finalDir, "${base}_($idx).$ext")
                idx++
            }
        }

        FileInputStream(sourceFile).use { input ->
            FileOutputStream(destFile).use { output ->
                input.copyTo(output)
            }
        }
        MediaScannerConnection.scanFile(context, arrayOf(destFile.absolutePath), null, null)
        return destFile.absolutePath
    }

    companion object {
        fun parseSingleVideoJson(url: String, jsonText: String): VideoMetadata {
            val obj = JSONObject(jsonText)
            val id = obj.optString("id").ifBlank { "video" }
            val title = obj.optString("title").ifBlank { "YouTube_$id" }
            val uploader = obj.optString("uploader").ifBlank { obj.optString("channel") }
            val duration = obj.optInt("duration", 0)

            val formatsArr = obj.optJSONArray("formats")
            val parsedFormats = mutableListOf<VideoFormatInfo>()
            val heightSet = sortedSetOf(compareByDescending<Int> { it })

            if (formatsArr != null) {
                for (i in 0 until formatsArr.length()) {
                    val f = formatsArr.optJSONObject(i) ?: continue
                    val h = f.optInt("height", 0)
                    val vcodec = f.optString("vcodec", "none")
                    val acodec = f.optString("acodec", "none")
                    if (h > 0 && vcodec != "none") {
                        heightSet.add(h)
                        val size = f.optLong("filesize", -1L).takeIf { it > 0L }
                            ?: f.optLong("filesize_approx", -1L).takeIf { it > 0L }
                        parsedFormats.add(
                            VideoFormatInfo(
                                formatId = f.optString("format_id"),
                                resolutionLabel = "${h}p",
                                height = h,
                                ext = f.optString("ext", "mp4"),
                                vcodec = vcodec,
                                acodec = acodec,
                                filesizeBytes = size
                            )
                        )
                    }
                }
            }

            return VideoMetadata(
                videoId = id,
                url = url,
                title = title,
                uploader = uploader,
                durationSeconds = duration,
                availableHeights = heightSet.toList(),
                formats = parsedFormats
            )
        }

        fun parsePlaylistJson(url: String, playlistId: String, jsonText: String): PlaylistMetadata {
            val obj = JSONObject(jsonText)
            val title = obj.optString("title").ifBlank { "Playlist_$playlistId" }
            val entries = obj.optJSONArray("entries")
            val items = mutableListOf<PlaylistItemSummary>()

            if (entries != null) {
                var idx = 1
                for (i in 0 until entries.length()) {
                    val entry = entries.optJSONObject(i) ?: continue
                    val vid = entry.optString("id").trim()
                    if (vid.isBlank()) continue
                    val vTitle = entry.optString("title").ifBlank { "Video_$vid" }
                    if (vTitle == "[Deleted video]" || vTitle == "[Private video]") continue
                    val vUrl = entry.optString("url")
                        .takeIf { it.startsWith("http") }
                        ?: "https://www.youtube.com/watch?v=$vid"
                    val duration = entry.optInt("duration", 0)
                    items.add(
                        PlaylistItemSummary(
                            index = idx++,
                            videoId = vid,
                            url = vUrl,
                            title = vTitle,
                            durationSeconds = duration
                        )
                    )
                }
            }

            return PlaylistMetadata(
                playlistId = playlistId,
                url = url,
                title = title,
                items = items
            )
        }
    }
}
