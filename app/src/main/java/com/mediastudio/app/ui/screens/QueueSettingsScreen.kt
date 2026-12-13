package com.mediastudio.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cached
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mediastudio.app.model.JobStatus
import com.mediastudio.app.model.ThemeMode
import com.mediastudio.app.ui.components.IosGroupedCard
import com.mediastudio.app.ui.components.IosPillBadge
import com.mediastudio.app.ui.components.IosPrimaryButton
import com.mediastudio.app.ui.components.IosSectionHeader
import com.mediastudio.app.ui.components.IosSegmentedControl
import com.mediastudio.app.ui.components.IosSettingRow
import com.mediastudio.app.ui.theme.IosTheme
import com.mediastudio.app.viewmodel.StudioUiState
import com.mediastudio.app.viewmodel.StudioViewModel
import java.io.File
import java.util.Locale

@Composable
fun QueueSettingsScreen(
    state: StudioUiState,
    viewModel: StudioViewModel,
    onShareFile: (File) -> Unit,
) {
    val colors = IosTheme.colors
    var subTab by remember { mutableStateOf(0) }

    var ghRepo by remember(state.settings.githubRepo) { mutableStateOf(state.settings.githubRepo) }
    var ghToken by remember(state.settings.githubToken) { mutableStateOf(state.settings.githubToken) }
    var whisperProvider by remember(state.settings.whisperProvider) { mutableStateOf(state.settings.whisperProvider) }
    var whisperKey by remember(state.settings.whisperApiKey) { mutableStateOf(state.settings.whisperApiKey) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column {
                Text(
                    text = if (subTab == 0) "Queue & Exports" else "Settings",
                    style = MaterialTheme.typography.displaySmall,
                    color = colors.labelPrimary,
                )
                Text(
                    text = "Background Jobs, Downloads & Appearance",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.labelSecondary,
                )
            }
        }

        item {
            IosSegmentedControl(
                options = listOf(0 to "Queue & Files", 1 to "Settings"),
                selected = subTab,
                onSelect = { subTab = it },
            )
        }

        if (subTab == 0) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IosSectionHeader("Render Queue (${state.jobs.size})")
                    if (state.jobs.any { it.status == JobStatus.PENDING }) {
                        Text(
                            text = "Run All",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.blue,
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .clickable { viewModel.runPendingQueue() },
                        )
                    }
                }
            }

            if (state.jobs.isEmpty()) {
                item {
                    IosGroupedCard(contentPadding = PaddingValues(20.dp)) {
                        Text(
                            text = "Queue is empty. Add any tool via 'Add to Queue' to batch process.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.labelSecondary,
                        )
                    }
                }
            } else {
                items(state.jobs, key = { it.id }) { job ->
                    IosGroupedCard(contentPadding = PaddingValues(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(job.title, style = MaterialTheme.typography.titleMedium, color = colors.labelPrimary)
                                Text("${job.createdAt} • ${job.status.name}", style = MaterialTheme.typography.bodyMedium, color = colors.labelSecondary)
                            }
                            if (job.status == JobStatus.PENDING) {
                                IosPillBadge("Pause", colors.orange)
                                Text(
                                    text = "  Pause",
                                    color = colors.orange,
                                    modifier = Modifier.clickable { viewModel.pauseJob(job.id) },
                                )
                            } else if (job.status == JobStatus.PAUSED) {
                                Text(
                                    text = "Resume",
                                    color = colors.blue,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.clickable { viewModel.resumeJob(job.id) },
                                )
                            }
                        }
                    }
                }
            }

            item { IosSectionHeader("Recent Renders (Saved to Download/MediaStudio)") }
            if (state.recentOutputs.isEmpty()) {
                item {
                    IosGroupedCard(contentPadding = PaddingValues(20.dp)) {
                        Text(
                            text = "Rendered videos, audio & thumbnails will appear here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.labelSecondary,
                        )
                    }
                }
            } else {
                items(state.recentOutputs, key = { it.absolutePath }) { file ->
                    IosGroupedCard {
                        IosSettingRow(
                            title = file.name,
                            subtitle = String.format(Locale.US, "%.2f MB", file.length() / 1_048_576.0),
                            icon = Icons.Rounded.FolderOpen,
                            iconTint = colors.green,
                            trailingText = "Share",
                            onClick = { onShareFile(file) },
                        )
                    }
                }
            }
        } else {
            // Settings Tab
            item {
                IosSectionHeader("Appearance")
                IosGroupedCard(contentPadding = PaddingValues(16.dp)) {
                    IosSegmentedControl(
                        options = listOf(
                            ThemeMode.SYSTEM to "System",
                            ThemeMode.LIGHT to "Light",
                            ThemeMode.DARK to "Dark",
                        ),
                        selected = state.settings.themeMode,
                        onSelect = { viewModel.setThemeMode(it) },
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Hardware Acceleration (Auto)", style = MaterialTheme.typography.bodyLarge, color = colors.labelPrimary)
                        Switch(checked = state.settings.hwAccelEnabled, onCheckedChange = { viewModel.setHwAccel(it) })
                    }
                }
            }

            item {
                IosSectionHeader("GitHub Actions Cloud Remotion")
                IosGroupedCard(contentPadding = PaddingValues(16.dp)) {
                    OutlinedTextField(
                        value = ghRepo,
                        onValueChange = { ghRepo = it },
                        label = { Text("GitHub Repo (owner/repo)") },
                        leadingIcon = { androidx.compose.material3.Icon(Icons.Rounded.Cloud, null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = ghToken,
                        onValueChange = { ghToken = it },
                        label = { Text("GitHub Token (workflow scope)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(12.dp))
                    IosPrimaryButton(
                        text = "Save Cloud Config",
                        onClick = { viewModel.saveCloudConfig(ghRepo, ghToken) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            item {
                IosSectionHeader("AI Whisper Transcription")
                IosGroupedCard(contentPadding = PaddingValues(16.dp)) {
                    IosSegmentedControl(
                        options = listOf("groq" to "Groq Whisper", "openai" to "OpenAI"),
                        selected = whisperProvider,
                        onSelect = { whisperProvider = it },
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = whisperKey,
                        onValueChange = { whisperKey = it },
                        label = { Text("API Key") },
                        leadingIcon = { androidx.compose.material3.Icon(Icons.Rounded.Mic, null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(12.dp))
                    IosPrimaryButton(
                        text = "Save Whisper Key",
                        onClick = { viewModel.saveWhisperConfig(whisperProvider, whisperKey) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            item {
                IosSectionHeader("Storage & About")
                IosGroupedCard {
                    IosSettingRow(
                        title = "Clear Segment Cache",
                        subtitle = "${state.cacheFileCount} files (${state.cacheBytes / 1024} KB)",
                        icon = Icons.Rounded.DeleteSweep,
                        iconTint = colors.red,
                        showDivider = true,
                        onClick = { viewModel.clearSegmentCache() },
                    )
                    IosSettingRow(
                        title = "Media Studio ULTIMATE v4.0",
                        subtitle = "made with love by Viee • @codingmom.ai",
                        icon = Icons.Rounded.Info,
                        iconTint = colors.blue,
                        showChevron = false,
                        onClick = {},
                    )
                }
            }
        }
    }
}
