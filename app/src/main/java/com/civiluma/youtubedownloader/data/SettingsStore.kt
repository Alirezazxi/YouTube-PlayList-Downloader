package com.civiluma.youtubedownloader.data

import android.content.Context
import com.civiluma.youtubedownloader.model.AppFontChoice
import com.civiluma.youtubedownloader.model.AppLanguage
import com.civiluma.youtubedownloader.model.AppSettings
import com.civiluma.youtubedownloader.model.ContainerFormat
import com.civiluma.youtubedownloader.model.QualityPreset

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("yt_downloader_prefs", Context.MODE_PRIVATE)

    fun load(): AppSettings {
        val langStr = prefs.getString("language", AppLanguage.FA.name) ?: AppLanguage.FA.name
        val fontStr = prefs.getString("fontChoice", AppFontChoice.GOHAR.name) ?: AppFontChoice.GOHAR.name
        val qualStr = prefs.getString("defaultQuality", QualityPreset.Q_4K.id) ?: QualityPreset.Q_4K.id
        val contStr = prefs.getString("containerFormat", ContainerFormat.MP4.name) ?: ContainerFormat.MP4.name

        return AppSettings(
            language = runCatching { AppLanguage.valueOf(langStr) }.getOrDefault(AppLanguage.FA),
            isDarkTheme = prefs.getBoolean("isDarkTheme", false),
            fontChoice = runCatching { AppFontChoice.valueOf(fontStr) }.getOrDefault(AppFontChoice.GOHAR),
            textSizeSp = prefs.getFloat("textSizeSp", 14f).coerceIn(12f, 20f),
            defaultQuality = QualityPreset.fromId(qualStr),
            containerFormat = runCatching { ContainerFormat.valueOf(contStr) }.getOrDefault(ContainerFormat.MP4),
            maxRetries = prefs.getInt("maxRetries", 5).coerceIn(1, 15),
            timeoutSeconds = prefs.getInt("timeoutSeconds", 30).coerceIn(10, 120),
            speedLimitKbps = prefs.getInt("speedLimitKbps", 0).coerceAtLeast(0),
            createPlaylistSubfolder = prefs.getBoolean("createPlaylistSubfolder", true),
            customTreeUri = prefs.getString("customTreeUri", null),
            customFolderDisplayName = prefs.getString("customFolderDisplayName", "Downloads/YouTubeDownloader")
                ?: "Downloads/YouTubeDownloader"
        )
    }

    fun save(settings: AppSettings) {
        prefs.edit()
            .putString("language", settings.language.name)
            .putBoolean("isDarkTheme", settings.isDarkTheme)
            .putString("fontChoice", settings.fontChoice.name)
            .putFloat("textSizeSp", settings.textSizeSp)
            .putString("defaultQuality", settings.defaultQuality.id)
            .putString("containerFormat", settings.containerFormat.name)
            .putInt("maxRetries", settings.maxRetries)
            .putInt("timeoutSeconds", settings.timeoutSeconds)
            .putInt("speedLimitKbps", settings.speedLimitKbps)
            .putBoolean("createPlaylistSubfolder", settings.createPlaylistSubfolder)
            .putString("customTreeUri", settings.customTreeUri)
            .putString("customFolderDisplayName", settings.customFolderDisplayName)
            .apply()
    }
}
