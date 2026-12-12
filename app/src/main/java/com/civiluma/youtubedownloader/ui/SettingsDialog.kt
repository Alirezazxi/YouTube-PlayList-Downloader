package com.civiluma.youtubedownloader.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.civiluma.youtubedownloader.engine.YtDlpManager
import com.civiluma.youtubedownloader.model.AppFontChoice
import com.civiluma.youtubedownloader.model.AppSettings
import com.civiluma.youtubedownloader.model.ContainerFormat
import com.civiluma.youtubedownloader.model.QualityPreset
import com.civiluma.youtubedownloader.ui.theme.LocalSoftwareMePalette
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun SettingsDialog(
    currentSettings: AppSettings,
    strings: UiStrings,
    ytDlpManager: YtDlpManager,
    onPickFolder: () -> Unit,
    onSave: (AppSettings) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalSoftwareMePalette.current
    val scope = rememberCoroutineScope()
    var draft by remember(currentSettings) { mutableStateOf(currentSettings) }
    var retriesText by remember(currentSettings) { mutableStateOf(currentSettings.maxRetries.toString()) }
    var timeoutText by remember(currentSettings) { mutableStateOf(currentSettings.timeoutSeconds.toString()) }
    var speedText by remember(currentSettings) { mutableStateOf(currentSettings.speedLimitKbps.toString()) }

    var ytDlpVersion by remember { mutableStateOf("...") }
    var isUpdatingYtDlp by remember { mutableStateOf(false) }
    var updateStatusText by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        ytDlpVersion = ytDlpManager.getYtDlpVersion()
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = palette.card,
            border = BorderStroke(1.dp, palette.accent),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = strings.settingsTitle,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = palette.textPrimary
                )

                HorizontalDivider(color = palette.border)

                // Destination folder
                Text(
                    text = "${strings.destinationLabel} ${draft.customFolderDisplayName}",
                    fontSize = 13.sp,
                    color = palette.textPrimary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onPickFolder,
                        border = BorderStroke(1.dp, palette.strongBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = palette.secondaryBtnBg,
                            contentColor = palette.secondaryBtnText
                        )
                    ) {
                        Text(strings.chooseFolder, fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            draft = draft.copy(
                                customTreeUri = null,
                                customFolderDisplayName = "Downloads/YouTubeDownloader"
                            )
                        },
                        border = BorderStroke(1.dp, palette.strongBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = palette.secondaryBtnBg,
                            contentColor = palette.secondaryBtnText
                        )
                    ) {
                        Text(strings.resetDefaultFolder, fontSize = 12.sp)
                    }
                }

                // Font choice (ONLY in Settings)
                Text(strings.fontFamilyLabel, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = palette.textPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        AppFontChoice.GOHAR to "Gohar",
                        AppFontChoice.IRAN_NASTALIQ to "IranNastaliq",
                        AppFontChoice.CLASSIC_SERIF to "Serif"
                    ).forEach { (choice, label) ->
                        val selected = draft.fontChoice == choice
                        Button(
                            onClick = { draft = draft.copy(fontChoice = choice) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (selected) palette.primaryBtnBg else palette.secondaryBtnBg,
                                contentColor = if (selected) palette.primaryBtnText else palette.secondaryBtnText
                            ),
                            border = BorderStroke(1.dp, if (selected) palette.accent else palette.border),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(label, fontSize = 11.sp, maxLines = 1)
                        }
                    }
                }

                // Text Size slider (ONLY in Settings)
                Text(
                    text = "${strings.textSizeLabel}: ${draft.textSizeSp.roundToInt()} sp",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = palette.textPrimary
                )
                Slider(
                    value = draft.textSizeSp,
                    onValueChange = { draft = draft.copy(textSizeSp = it.roundToInt().toFloat()) },
                    valueRange = 12f..20f,
                    steps = 7,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.accent,
                        activeTrackColor = palette.accent,
                        inactiveTrackColor = palette.border
                    )
                )

                // Default Quality up to 8K
                Text(strings.preferredQuality, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = palette.textPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        QualityPreset.Q_8K to "8K",
                        QualityPreset.Q_4K to "4K",
                        QualityPreset.Q_1440P to "2K",
                        QualityPreset.Q_1080P to "1080p",
                        QualityPreset.Q_720P to "720p"
                    ).forEach { (preset, label) ->
                        val selected = draft.defaultQuality == preset
                        Button(
                            onClick = { draft = draft.copy(defaultQuality = preset) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (selected) palette.primaryBtnBg else palette.secondaryBtnBg,
                                contentColor = if (selected) palette.primaryBtnText else palette.secondaryBtnText
                            ),
                            border = BorderStroke(1.dp, if (selected) palette.accent else palette.border),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(label, fontSize = 10.sp, maxLines = 1)
                        }
                    }
                }

                // Container Format (MP4 / MKV)
                Text(strings.containerFormatLabel, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = palette.textPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ContainerFormat.entries.forEach { fmt ->
                        val selected = draft.containerFormat == fmt
                        Button(
                            onClick = { draft = draft.copy(containerFormat = fmt) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (selected) palette.primaryBtnBg else palette.secondaryBtnBg,
                                contentColor = if (selected) palette.primaryBtnText else palette.secondaryBtnText
                            ),
                            border = BorderStroke(1.dp, if (selected) palette.accent else palette.border),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(fmt.name, fontSize = 12.sp)
                        }
                    }
                }

                val fieldColors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = palette.inputBg,
                    unfocusedContainerColor = palette.inputBg,
                    focusedTextColor = palette.textPrimary,
                    unfocusedTextColor = palette.textPrimary,
                    focusedBorderColor = palette.accent,
                    unfocusedBorderColor = palette.border,
                    focusedLabelColor = palette.accent,
                    unfocusedLabelColor = palette.textMuted
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = retriesText,
                        onValueChange = { retriesText = it.filter(Char::isDigit) },
                        label = { Text(strings.maxRetriesLabel, fontSize = 11.sp) },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = timeoutText,
                        onValueChange = { timeoutText = it.filter(Char::isDigit) },
                        label = { Text(strings.timeoutLabel, fontSize = 11.sp) },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = speedText,
                    onValueChange = { speedText = it.filter(Char::isDigit) },
                    label = { Text(strings.speedLimitLabel, fontSize = 11.sp) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = strings.playlistSubfolderLabel,
                        fontSize = 13.sp,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = draft.createPlaylistSubfolder,
                        onCheckedChange = { draft = draft.copy(createPlaylistSubfolder = it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = palette.primaryBtnText,
                            checkedTrackColor = palette.accent,
                            uncheckedThumbColor = palette.textMuted,
                            uncheckedTrackColor = palette.inputBg
                        )
                    )
                }

                HorizontalDivider(color = palette.border)

                // yt-dlp Engine Version & Self-Update (Stable & Nightly)
                Text(
                    text = "yt-dlp Engine: $ytDlpVersion",
                    fontSize = 12.sp,
                    color = palette.textMuted
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            isUpdatingYtDlp = true
                            updateStatusText = ""
                            scope.launch {
                                ytDlpManager.updateYtDlp(useNightly = false).fold(
                                    onSuccess = { msg ->
                                        updateStatusText = msg
                                        ytDlpVersion = ytDlpManager.getYtDlpVersion()
                                    },
                                    onFailure = { err ->
                                        updateStatusText = err.message ?: "Update failed"
                                    }
                                )
                                isUpdatingYtDlp = false
                            }
                        },
                        enabled = !isUpdatingYtDlp,
                        border = BorderStroke(1.dp, palette.accent),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = palette.secondaryBtnBg,
                            contentColor = palette.secondaryBtnText,
                            disabledContainerColor = palette.disabledBtnBg,
                            disabledContentColor = palette.disabledBtnText
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (isUpdatingYtDlp) strings.updatingYtDlp else strings.updateYtDlpBtn, fontSize = 11.sp, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            isUpdatingYtDlp = true
                            updateStatusText = ""
                            scope.launch {
                                ytDlpManager.updateYtDlp(useNightly = true).fold(
                                    onSuccess = { msg ->
                                        updateStatusText = msg
                                        ytDlpVersion = ytDlpManager.getYtDlpVersion()
                                    },
                                    onFailure = { err ->
                                        updateStatusText = err.message ?: "Update failed"
                                    }
                                )
                                isUpdatingYtDlp = false
                            }
                        },
                        enabled = !isUpdatingYtDlp,
                        border = BorderStroke(1.dp, palette.strongBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = palette.secondaryBtnBg,
                            contentColor = palette.secondaryBtnText,
                            disabledContainerColor = palette.disabledBtnBg,
                            disabledContentColor = palette.disabledBtnText
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (isUpdatingYtDlp) strings.updatingYtDlp else strings.updateYtDlpNightlyBtn, fontSize = 11.sp, maxLines = 1)
                    }
                }
                if (updateStatusText.isNotBlank()) {
                    Text(updateStatusText, fontSize = 11.sp, color = palette.accentDark)
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        border = BorderStroke(1.dp, palette.strongBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = palette.secondaryBtnBg,
                            contentColor = palette.secondaryBtnText
                        ),
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Text(strings.close)
                    }
                    Button(
                        onClick = {
                            val updated = draft.copy(
                                maxRetries = retriesText.toIntOrNull()?.coerceIn(1, 15) ?: draft.maxRetries,
                                timeoutSeconds = timeoutText.toIntOrNull()?.coerceIn(10, 120) ?: draft.timeoutSeconds,
                                speedLimitKbps = speedText.toIntOrNull()?.coerceAtLeast(0) ?: draft.speedLimitKbps
                            )
                            onSave(updated)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primaryBtnBg,
                            contentColor = palette.primaryBtnText
                        )
                    ) {
                        Text(strings.saveSettings)
                    }
                }
            }
        }
    }
}
