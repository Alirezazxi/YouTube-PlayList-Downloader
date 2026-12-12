package com.civiluma.youtubedownloader

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.lifecycleScope
import com.civiluma.youtubedownloader.data.SettingsStore
import com.civiluma.youtubedownloader.engine.DownloadQueueManager
import com.civiluma.youtubedownloader.engine.YtDlpManager
import com.civiluma.youtubedownloader.model.AppSettings
import com.civiluma.youtubedownloader.ui.MainScreen
import com.civiluma.youtubedownloader.ui.theme.SoftwareMeTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private lateinit var settingsStore: SettingsStore
    private lateinit var ytDlpManager: YtDlpManager
    private lateinit var queueManager: DownloadQueueManager

    private var currentSettings by mutableStateOf(AppSettings())

    private val folderPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            val displayName = DocumentFile.fromTreeUri(this, uri)?.name ?: uri.lastPathSegment ?: "Selected Folder"
            val updated = currentSettings.copy(
                customTreeUri = uri.toString(),
                customFolderDisplayName = displayName
            )
            currentSettings = updated
            settingsStore.save(updated)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        settingsStore = SettingsStore(this)
        currentSettings = settingsStore.load()

        ytDlpManager = YtDlpManager(this)
        queueManager = DownloadQueueManager(ytDlpManager, lifecycleScope)

        lifecycleScope.launch {
            ytDlpManager.ensureInitialized()
        }

        setContent {
            SoftwareMeTheme(
                isDark = currentSettings.isDarkTheme,
                fontChoice = currentSettings.fontChoice,
                baseTextSizeSp = currentSettings.textSizeSp
            ) {
                MainScreen(
                    settings = currentSettings,
                    onUpdateSettings = { updated ->
                        currentSettings = updated
                        settingsStore.save(updated)
                    },
                    onPickFolder = { folderPickerLauncher.launch(null) },
                    ytDlpManager = ytDlpManager,
                    queueManager = queueManager
                )
            }
        }
    }
}
