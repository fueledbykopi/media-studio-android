package com.mediastudio.app.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Filter
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mediastudio.app.model.EditorDockTab
import com.mediastudio.app.model.EditorProject
import com.mediastudio.app.ui.theme.IosTheme
import com.mediastudio.app.viewmodel.EditorUiState
import com.mediastudio.app.viewmodel.EditorViewModel
import java.util.Locale

@Composable
fun EditorScreen(
    project: EditorProject,
    state: EditorUiState,
    viewModel: EditorViewModel,
    onBack: () -> Unit,
    onAppendClip: () -> Unit,
    onPickAudio: () -> Unit,
    onPickOverlay: (Boolean) -> Unit,
    onPickLut: () -> Unit,
) {
    val colors = IosTheme.colors

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Top CapCut / Edits Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.cardBackground)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = colors.labelPrimary,
                modifier = Modifier
                    .size(28.dp)
                    .clickable(onClick = onBack)
                    .padding(2.dp),
            )
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.secondaryFill)
                    .clickable { viewModel.selectDockTab(EditorDockTab.FORMAT) }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = project.aspectRatio,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.labelPrimary,
                )
            }
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.secondaryFill)
                    .clickable { viewModel.toggleExportSheet(true) }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "${project.exportSettings.resolution} ${project.exportSettings.fps}fps",
                    fontSize = 12.sp,
                    color = colors.labelSecondary,
                )
            }
            Spacer(Modifier.weight(1f))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Undo,
                contentDescription = "Undo",
                tint = if (project.canUndo()) colors.labelPrimary else colors.labelTertiary,
                modifier = Modifier
                    .size(24.dp)
                    .clickable(enabled = project.canUndo()) { viewModel.undo() },
            )
            Spacer(Modifier.width(10.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Redo,
                contentDescription = "Redo",
                tint = if (project.canRedo()) colors.labelPrimary else colors.labelTertiary,
                modifier = Modifier
                    .size(24.dp)
                    .clickable(enabled = project.canRedo()) { viewModel.redo() },
            )
            Spacer(Modifier.width(12.dp))
            Surface(
                shape = CircleShape,
                color = colors.blue,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { viewModel.toggleExportSheet(true) },
            ) {
                Text(
                    text = "Export",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
        }

        // Status Toast inside Editor
        if (!state.statusMessage.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.blue.copy(alpha = 0.14f))
                    .clickable { viewModel.setStatus(null) }
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            ) {
                Text(
                    text = state.statusMessage,
                    fontSize = 12.sp,
                    color = colors.blue,
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        // Live Media3 ExoPlayer Preview Canvas
        ExoPreviewPlayer(
            project = project,
            playheadSec = state.playheadSec,
            isPlaying = state.isPlaying,
            showSafeZone = state.showSafeZone,
            onPlayheadTick = { viewModel.setPlayhead(it) },
            onPlaybackEnded = { viewModel.setPlaying(false) },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        )

        // Playback + Safe-Zone Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.cardBackground)
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${String.format(Locale.US, "%.1f", state.playheadSec)}s / ${String.format(Locale.US, "%.1f", project.totalDurationSec)}s",
                fontSize = 12.sp,
                color = colors.labelSecondary,
                modifier = Modifier.weight(1f),
            )
            Surface(
                shape = CircleShape,
                color = colors.blue,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable { viewModel.togglePlay() },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Play/Pause",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = "Safe-Zone Guide",
                    tint = if (state.showSafeZone) colors.blue else colors.labelSecondary,
                    modifier = Modifier
                        .size(22.dp)
                        .clickable { viewModel.toggleSafeZone() },
                )
            }
        }

        // 5-Track Interactive Timeline
        MultiTrackTimeline(
            project = project,
            selectedClipId = state.selectedClipId,
            playheadSec = state.playheadSec,
            onScrub = { viewModel.setPlayhead(it) },
            onSelectClip = { viewModel.selectClip(it) },
            onAppendClip = onAppendClip,
            onOpenDock = { viewModel.selectDockTab(it) },
        )

        // Active Context Dock Panel (if a dock tab is open)
        val openTab = state.activeDockTab
        if (openTab != null) {
            EditorDockPanel(
                tab = openTab,
                project = project,
                state = state,
                viewModel = viewModel,
                onPickAudio = onPickAudio,
                onPickOverlay = onPickOverlay,
                onPickLut = onPickLut,
                onClose = { viewModel.selectDockTab(null) },
            )
        }

        // Bottom CapCut / Instagram Edits Tool Dock
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.navBarBackground)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            EditorDockTab.entries.forEach { tab ->
                val selected = tab == state.activeDockTab
                val tint = if (selected) colors.blue else colors.labelPrimary
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) colors.blue.copy(alpha = 0.14f) else Color.Transparent)
                        .clickable { viewModel.selectDockTab(tab) }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = iconForDockTab(tab),
                        contentDescription = tab.label,
                        tint = tint,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = tab.label,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = tint,
                    )
                }
            }
        }
    }

    if (state.showExportSheet) {
        ExportSheet(
            project = project,
            state = state,
            viewModel = viewModel,
            onDismiss = { viewModel.toggleExportSheet(false) },
        )
    }
}

private fun iconForDockTab(tab: EditorDockTab): ImageVector = when (tab) {
    EditorDockTab.EDIT -> Icons.Rounded.ContentCut
    EditorDockTab.AUDIO -> Icons.Rounded.MusicNote
    EditorDockTab.TEXT -> Icons.Rounded.TextFields
    EditorDockTab.OVERLAY -> Icons.Rounded.Layers
    EditorDockTab.EFFECTS -> Icons.Rounded.AutoFixHigh
    EditorDockTab.FILTERS -> Icons.Rounded.Filter
    EditorDockTab.FORMAT -> Icons.Rounded.AspectRatio
    EditorDockTab.AI_PRO -> Icons.Rounded.AutoAwesome
}
