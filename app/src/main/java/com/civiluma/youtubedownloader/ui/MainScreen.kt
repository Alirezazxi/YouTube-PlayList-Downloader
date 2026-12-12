package com.civiluma.youtubedownloader.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.civiluma.youtubedownloader.R
import com.civiluma.youtubedownloader.engine.DownloadQueueManager
import com.civiluma.youtubedownloader.engine.YtDlpManager
import com.civiluma.youtubedownloader.model.AppLanguage
import com.civiluma.youtubedownloader.model.AppSettings
import com.civiluma.youtubedownloader.model.DownloadStatus
import com.civiluma.youtubedownloader.model.DownloadTaskItem
import com.civiluma.youtubedownloader.model.PlaylistMetadata
import com.civiluma.youtubedownloader.model.QualityPreset
import com.civiluma.youtubedownloader.model.UrlKind
import com.civiluma.youtubedownloader.model.VideoMetadata
import com.civiluma.youtubedownloader.parsing.YouTubeUrlParser
import com.civiluma.youtubedownloader.ui.theme.LocalSoftwareMePalette
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun MainScreen(
    settings: AppSettings,
    onUpdateSettings: (AppSettings) -> Unit,
    onPickFolder: () -> Unit,
    ytDlpManager: YtDlpManager,
    queueManager: DownloadQueueManager
) {
    val palette = LocalSoftwareMePalette.current
    val strings = getStrings(settings.language)
    val layoutDir = if (settings.language == AppLanguage.FA) LayoutDirection.Rtl else LayoutDirection.Ltr
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var urlInput by remember { mutableStateOf("") }
    var isAnalyzing by remember { mutableStateOf(false) }
    var analyzeError by remember { mutableStateOf("") }
    var analyzedVideo by remember { mutableStateOf<VideoMetadata?>(null) }
    var analyzedPlaylist by remember { mutableStateOf<PlaylistMetadata?>(null) }
    var detectedPlaylistIdFromVideo by remember { mutableStateOf<String?>(null) }
    var selectedQuality by remember(settings.defaultQuality) { mutableStateOf(settings.defaultQuality) }
    val playlistSelection = remember { mutableStateMapOf<String, Boolean>() }

    var showSettings by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }

    val tasks by queueManager.tasks.collectAsState()

    fun openUrl(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    fun analyzeUrl(forcePlaylist: Boolean = false) {
        val parsed = YouTubeUrlParser.parse(urlInput)
        if (parsed.kind == UrlKind.UNKNOWN) {
            analyzeError = strings.invalidUrlError
            analyzedVideo = null
            analyzedPlaylist = null
            return
        }

        analyzeError = ""
        isAnalyzing = true
        analyzedVideo = null
        analyzedPlaylist = null
        detectedPlaylistIdFromVideo = parsed.playlistId
        playlistSelection.clear()

        scope.launch {
            try {
                if (parsed.kind == UrlKind.PLAYLIST || (forcePlaylist && parsed.playlistId != null)) {
                    val pid = parsed.playlistId ?: throw IllegalStateException("Missing playlist ID")
                    val plUrl = "https://www.youtube.com/playlist?list=$pid"
                    val res = ytDlpManager.inspectPlaylist(plUrl, pid)
                    res.fold(
                        onSuccess = { pl ->
                            if (pl.items.isEmpty()) {
                                analyzeError = strings.noVideoFoundError
                            } else {
                                analyzedPlaylist = pl
                                pl.items.forEach { playlistSelection[it.videoId] = true }
                            }
                        },
                        onFailure = { err ->
                            analyzeError = err.message ?: strings.noVideoFoundError
                        }
                    )
                } else {
                    val res = ytDlpManager.inspectSingleVideo(parsed.canonicalUrl)
                    res.fold(
                        onSuccess = { vm -> analyzedVideo = vm },
                        onFailure = { err -> analyzeError = err.message ?: strings.noVideoFoundError }
                    )
                }
            } finally {
                isAnalyzing = false
            }
        }
    }

    if (showSettings) {
        SettingsDialog(
            currentSettings = settings,
            strings = strings,
            ytDlpManager = ytDlpManager,
            onPickFolder = onPickFolder,
            onSave = { updated ->
                onUpdateSettings(updated)
                showSettings = false
            },
            onDismiss = { showSettings = false }
        )
    }

    if (showAbout) {
        AboutDialog(onDismiss = { showAbout = false })
    }

    Scaffold(
        containerColor = palette.canvas,
        topBar = {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Surface(
                    color = palette.topBarBg,
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_app_logo),
                                contentDescription = "Logo",
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = strings.appTitle,
                                color = palette.topBarText,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val nextLang = if (settings.language == AppLanguage.FA) AppLanguage.EN else AppLanguage.FA
                                    onUpdateSettings(settings.copy(language = nextLang))
                                },
                                border = BorderStroke(1.dp, palette.accent),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = palette.topBarBg,
                                    contentColor = palette.accent
                                ),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Text(if (settings.language == AppLanguage.FA) "EN" else "FA", fontSize = 11.sp)
                            }

                            OutlinedButton(
                                onClick = { onUpdateSettings(settings.copy(isDarkTheme = !settings.isDarkTheme)) },
                                border = BorderStroke(1.dp, palette.accent),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = palette.topBarBg,
                                    contentColor = palette.topBarText
                                ),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Text(if (settings.isDarkTheme) "☀" else "☾", fontSize = 12.sp)
                            }

                            OutlinedButton(
                                onClick = { showSettings = true },
                                border = BorderStroke(1.dp, palette.accent),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = palette.topBarBg,
                                    contentColor = palette.topBarText
                                ),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Text("⚙", fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        },
        bottomBar = {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Surface(
                    color = palette.card,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_telegram),
                            contentDescription = "Telegram",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            text = "@Alirezazxi",
                            color = palette.accentDark,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.clickable { openUrl("https://t.me/Alirezazxi") }
                        )
                        Text("  |  ", color = palette.textMuted, fontSize = 12.sp)
                        Text(
                            text = "@CivilUMA",
                            color = palette.accentDark,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.clickable { openUrl("https://t.me/CivilUMA") }
                        )
                        Text("  |  ", color = palette.textMuted, fontSize = 12.sp)
                        Text(
                            text = "About Us",
                            color = palette.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { showAbout = true }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // URL Input Card
                item {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = palette.card,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = urlInput,
                                onValueChange = { urlInput = it },
                                placeholder = { Text(strings.urlHint, color = palette.textMuted) },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = palette.inputBg,
                                    unfocusedContainerColor = palette.inputBg,
                                    focusedTextColor = palette.textPrimary,
                                    unfocusedTextColor = palette.textPrimary,
                                    focusedBorderColor = palette.accent,
                                    unfocusedBorderColor = palette.border
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { clipboard.getText()?.text?.let { urlInput = it.trim() } },
                                    border = BorderStroke(1.dp, palette.strongBorder),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = palette.secondaryBtnBg,
                                        contentColor = palette.secondaryBtnText
                                    )
                                ) {
                                    Text(strings.paste)
                                }

                                OutlinedButton(
                                    onClick = {
                                        urlInput = ""
                                        analyzeError = ""
                                        analyzedVideo = null
                                        analyzedPlaylist = null
                                        detectedPlaylistIdFromVideo = null
                                    },
                                    border = BorderStroke(1.dp, palette.strongBorder),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = palette.secondaryBtnBg,
                                        contentColor = palette.secondaryBtnText
                                    )
                                ) {
                                    Text(strings.clear)
                                }

                                Button(
                                    onClick = { analyzeUrl(forcePlaylist = false) },
                                    enabled = !isAnalyzing && urlInput.isNotBlank(),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.primaryBtnBg,
                                        contentColor = palette.primaryBtnText,
                                        disabledContainerColor = palette.disabledBtnBg,
                                        disabledContentColor = palette.disabledBtnText
                                    ),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(if (isAnalyzing) strings.analyzing else strings.analyze)
                                }
                            }

                            Text(
                                text = "${strings.destinationLabel} ${settings.customFolderDisplayName} (${settings.containerFormat.name})",
                                color = palette.textMuted,
                                fontSize = 12.sp
                            )

                            if (analyzeError.isNotBlank()) {
                                Text(
                                    text = analyzeError,
                                    color = palette.error,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                OutlinedButton(
                                    onClick = {
                                        isAnalyzing = true
                                        scope.launch {
                                            val res = ytDlpManager.updateYtDlp(useNightly = true)
                                            analyzeError = res.fold(
                                                onSuccess = { msg -> "yt-dlp updated: $msg — try Analyze again." },
                                                onFailure = { err -> err.message ?: "yt-dlp update failed" }
                                            )
                                            isAnalyzing = false
                                        }
                                    },
                                    enabled = !isAnalyzing,
                                    border = BorderStroke(1.dp, palette.accent),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = palette.secondaryBtnBg,
                                        contentColor = palette.secondaryBtnText
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(strings.updateYtDlpNightlyBtn, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }

                // Quality Selector Card (8K down to 360p + Audio)
                item {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = palette.card,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(strings.preferredQuality, fontWeight = FontWeight.Bold, color = palette.textPrimary, fontSize = 13.sp)
                            val rows = QualityPreset.entries.chunked(3)
                            rows.forEach { rowPresets ->
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    rowPresets.forEach { preset ->
                                        val isSel = selectedQuality == preset
                                        Button(
                                            onClick = { selectedQuality = preset },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (isSel) palette.primaryBtnBg else palette.secondaryBtnBg,
                                                contentColor = if (isSel) palette.primaryBtnText else palette.secondaryBtnText
                                            ),
                                            border = BorderStroke(1.dp, if (isSel) palette.accent else palette.border),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(preset.label, fontSize = 10.sp, maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Analyzed Single Video Card
                analyzedVideo?.let { vm ->
                    item {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = palette.card,
                            border = BorderStroke(1.dp, palette.accent),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(vm.title, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                                if (vm.uploader.isNotBlank()) {
                                    Text("${strings.channelPrefix} ${vm.uploader}", color = palette.textMuted, fontSize = 12.sp)
                                }
                                Text(
                                    "${strings.videoDurationPrefix} ${formatDuration(vm.durationSeconds)}",
                                    color = palette.textMuted,
                                    fontSize = 12.sp
                                )
                                if (vm.availableHeights.isNotEmpty()) {
                                    Text(
                                        "${strings.detectedResolutionsPrefix} ${vm.availableHeights.joinToString(", ") { "${it}p" }}",
                                        color = palette.accentDark,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }

                                if (detectedPlaylistIdFromVideo != null) {
                                    OutlinedButton(
                                        onClick = { analyzeUrl(forcePlaylist = true) },
                                        enabled = !isAnalyzing,
                                        border = BorderStroke(1.dp, palette.accent),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = palette.secondaryBtnBg,
                                            contentColor = palette.secondaryBtnText
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(strings.analyzePlaylistToo)
                                    }
                                }

                                Button(
                                    onClick = {
                                        val task = DownloadTaskItem(
                                            id = UUID.randomUUID().toString(),
                                            index = 0,
                                            videoId = vm.videoId,
                                            url = vm.url,
                                            title = vm.title,
                                            durationSeconds = vm.durationSeconds,
                                            qualityPreset = selectedQuality,
                                            containerFormat = settings.containerFormat
                                        )
                                        queueManager.setQueue(listOf(task))
                                        queueManager.startQueue(settings)
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.primaryBtnBg,
                                        contentColor = palette.primaryBtnText
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("${strings.downloadVideo} (${selectedQuality.label})")
                                }
                            }
                        }
                    }
                }

                // Analyzed Playlist Card
                analyzedPlaylist?.let { pl ->
                    item {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = palette.card,
                            border = BorderStroke(1.dp, palette.accent),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    "${strings.playlistTitlePrefix} ${pl.title} (${pl.items.size})",
                                    fontWeight = FontWeight.Bold,
                                    color = palette.textPrimary
                                )

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { pl.items.forEach { playlistSelection[it.videoId] = true } },
                                        border = BorderStroke(1.dp, palette.strongBorder),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = palette.secondaryBtnBg,
                                            contentColor = palette.secondaryBtnText
                                        )
                                    ) {
                                        Text(strings.selectAll, fontSize = 12.sp)
                                    }
                                    OutlinedButton(
                                        onClick = { pl.items.forEach { playlistSelection[it.videoId] = false } },
                                        border = BorderStroke(1.dp, palette.strongBorder),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = palette.secondaryBtnBg,
                                            contentColor = palette.secondaryBtnText
                                        )
                                    ) {
                                        Text(strings.deselectAll, fontSize = 12.sp)
                                    }
                                }

                                pl.items.forEach { item ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                playlistSelection[item.videoId] = !(playlistSelection[item.videoId] ?: false)
                                            }
                                            .padding(vertical = 2.dp)
                                    ) {
                                        Checkbox(
                                            checked = playlistSelection[item.videoId] == true,
                                            onCheckedChange = { checked -> playlistSelection[item.videoId] = checked },
                                            colors = CheckboxDefaults.colors(
                                                checkedColor = palette.accent,
                                                uncheckedColor = palette.textMuted,
                                                checkmarkColor = palette.primaryBtnText
                                            )
                                        )
                                        Text(
                                            text = "${item.index}. ${item.title} (${formatDuration(item.durationSeconds)})",
                                            color = palette.textPrimary,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }

                                val selectedCount = pl.items.count { playlistSelection[it.videoId] == true }
                                Button(
                                    onClick = {
                                        val subdir = if (settings.createPlaylistSubfolder) pl.title else ""
                                        val queueItems = pl.items
                                            .filter { playlistSelection[it.videoId] == true }
                                            .map { item ->
                                                DownloadTaskItem(
                                                    id = UUID.randomUUID().toString(),
                                                    index = item.index,
                                                    videoId = item.videoId,
                                                    url = item.url,
                                                    title = item.title,
                                                    durationSeconds = item.durationSeconds,
                                                    qualityPreset = selectedQuality,
                                                    containerFormat = settings.containerFormat,
                                                    destinationRelativeSubdir = subdir
                                                )
                                            }
                                        queueManager.setQueue(queueItems)
                                        queueManager.startQueue(settings)
                                    },
                                    enabled = selectedCount > 0,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.primaryBtnBg,
                                        contentColor = palette.primaryBtnText,
                                        disabledContainerColor = palette.disabledBtnBg,
                                        disabledContentColor = palette.disabledBtnText
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("${strings.downloadSelected} ($selectedCount) • ${selectedQuality.label}")
                                }
                            }
                        }
                    }
                }

                // Queue Header
                item {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = palette.card,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(strings.queueHeader, fontWeight = FontWeight.Bold, color = palette.textPrimary)

                            if (tasks.isNotEmpty()) {
                                val completedCount = tasks.count { it.status == DownloadStatus.COMPLETED }
                                val totalCount = tasks.size
                                val overallFraction = if (totalCount > 0) completedCount.toFloat() / totalCount.toFloat() else 0f

                                Text(
                                    text = "${strings.overallProgress}: $completedCount / $totalCount",
                                    color = palette.textMuted,
                                    fontSize = 12.sp
                                )
                                LinearProgressIndicator(
                                    progress = { overallFraction },
                                    color = palette.accent,
                                    trackColor = palette.border,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                )

                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(
                                        onClick = { queueManager.pauseQueue() },
                                        border = BorderStroke(1.dp, palette.strongBorder),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = palette.secondaryBtnBg,
                                            contentColor = palette.secondaryBtnText
                                        ),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(strings.pauseAll, fontSize = 11.sp, maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = { queueManager.resumeQueue(settings) },
                                        border = BorderStroke(1.dp, palette.strongBorder),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = palette.secondaryBtnBg,
                                            contentColor = palette.secondaryBtnText
                                        ),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(strings.resumeAll, fontSize = 11.sp, maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = { queueManager.retryFailedOnly(settings) },
                                        border = BorderStroke(1.dp, palette.strongBorder),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = palette.secondaryBtnBg,
                                            contentColor = palette.secondaryBtnText
                                        ),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(strings.retryFailed, fontSize = 11.sp, maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = { queueManager.cancelAll() },
                                        border = BorderStroke(1.dp, palette.error),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = palette.secondaryBtnBg,
                                            contentColor = palette.error
                                        ),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(strings.cancelAll, fontSize = 11.sp, maxLines = 1)
                                    }
                                }
                            } else {
                                Text(strings.noItemsInQueue, color = palette.textMuted, fontSize = 13.sp)
                            }
                        }
                    }
                }

                // Queue Items
                items(tasks, key = { it.id }) { task ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = palette.card,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (task.index > 0) "${task.index}. ${task.title}" else task.title,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = taskStatusLabel(task.status, strings),
                                    color = when (task.status) {
                                        DownloadStatus.COMPLETED -> palette.success
                                        DownloadStatus.FAILED -> palette.error
                                        DownloadStatus.PAUSED -> palette.warning
                                        else -> palette.accentDark
                                    },
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }

                            LinearProgressIndicator(
                                progress = { (task.progressPercent / 100f).coerceIn(0f, 1f) },
                                color = palette.accent,
                                trackColor = palette.border,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                            )

                            val etaPart = if (task.etaSeconds > 0L) " • ETA ${formatDuration(task.etaSeconds.toInt())}" else ""
                            Text(
                                text = "${task.qualityPreset.label} • ${String.format("%.1f", task.progressPercent)}%$etaPart",
                                color = palette.textMuted,
                                fontSize = 11.sp
                            )

                            if (task.statusLine.isNotBlank() && task.status == DownloadStatus.DOWNLOADING) {
                                Text(
                                    text = task.statusLine,
                                    color = palette.textMuted,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (task.errorMessage.isNotBlank()) {
                                Text(
                                    text = task.errorMessage,
                                    color = palette.error,
                                    fontSize = 11.sp
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (task.status == DownloadStatus.DOWNLOADING || task.status == DownloadStatus.QUEUED) {
                                    OutlinedButton(
                                        onClick = { queueManager.pauseItem(task.id) },
                                        border = BorderStroke(1.dp, palette.strongBorder),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = palette.secondaryBtnBg,
                                            contentColor = palette.secondaryBtnText
                                        )
                                    ) {
                                        Text(strings.pause, fontSize = 11.sp)
                                    }
                                }
                                if (task.status == DownloadStatus.PAUSED || task.status == DownloadStatus.FAILED) {
                                    OutlinedButton(
                                        onClick = { queueManager.resumeItem(task.id, settings) },
                                        border = BorderStroke(1.dp, palette.accent),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = palette.secondaryBtnBg,
                                            contentColor = palette.secondaryBtnText
                                        )
                                    ) {
                                        Text(strings.resume, fontSize = 11.sp)
                                    }
                                }
                                if (task.status != DownloadStatus.COMPLETED && task.status != DownloadStatus.CANCELED) {
                                    OutlinedButton(
                                        onClick = { queueManager.cancelItem(task.id) },
                                        border = BorderStroke(1.dp, palette.error),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = palette.secondaryBtnBg,
                                            contentColor = palette.error
                                        )
                                    ) {
                                        Text(strings.cancel, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun taskStatusLabel(status: DownloadStatus, s: UiStrings): String = when (status) {
    DownloadStatus.QUEUED -> s.statusQueued
    DownloadStatus.DOWNLOADING -> s.statusDownloading
    DownloadStatus.PAUSED -> s.statusPaused
    DownloadStatus.COMPLETED -> s.statusCompleted
    DownloadStatus.FAILED -> s.statusFailed
    DownloadStatus.CANCELED -> s.statusCanceled
}

private fun formatDuration(totalSec: Int): String {
    if (totalSec <= 0) return "00:00"
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) String.format("%d:%02d:%02d", h, m, s) else String.format("%02d:%02d", m, s)
}
