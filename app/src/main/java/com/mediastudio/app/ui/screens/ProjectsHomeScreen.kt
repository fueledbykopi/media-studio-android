package com.mediastudio.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Subtitles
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mediastudio.app.model.EditorProject
import com.mediastudio.app.ui.components.IosGroupedCard
import com.mediastudio.app.ui.components.IosPillBadge
import com.mediastudio.app.ui.components.IosPrimaryButton
import com.mediastudio.app.ui.components.IosSectionHeader
import com.mediastudio.app.ui.components.IosSquircleIcon
import com.mediastudio.app.ui.theme.IosTheme
import com.mediastudio.app.viewmodel.EditorUiState
import java.util.Locale

@Composable
fun ProjectsHomeScreen(
    state: EditorUiState,
    onNewProject: () -> Unit,
    onOpenProject: (EditorProject) -> Unit,
    onDeleteProject: (String) -> Unit,
    onOpenIdeas: () -> Unit,
    onOpenTemplates: () -> Unit,
    onToggleTheme: () -> Unit,
    onDismissStatus: () -> Unit,
) {
    val colors = IosTheme.colors

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Clean Apple Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("Media Studio", style = MaterialTheme.typography.displaySmall, color = colors.labelPrimary)
                    Text("Edits & Pro Timeline Studio", style = MaterialTheme.typography.bodyMedium, color = colors.labelSecondary)
                }
                Surface(
                    shape = CircleShape,
                    color = colors.cardBackground,
                    modifier = Modifier.size(42.dp).clip(CircleShape).clickable(onClick = onToggleTheme),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (colors.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = "Toggle Theme",
                            tint = colors.blue,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        if (!state.statusMessage.isNullOrBlank()) {
            item {
                IosGroupedCard(contentPadding = PaddingValues(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(state.statusMessage, color = colors.labelPrimary, modifier = Modifier.weight(1f))
                        Icon(Icons.Rounded.Close, null, tint = colors.labelSecondary, modifier = Modifier.size(18.dp).clickable(onClick = onDismissStatus))
                    }
                }
            }
        }

        // Hero + New Project Card (CapCut / Instagram Edits Style)
        item {
            IosGroupedCard(contentPadding = PaddingValues(22.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.blue.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Add, null, tint = colors.blue, modifier = Modifier.size(30.dp))
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("New Video Project", style = MaterialTheme.typography.headlineSmall, color = colors.labelPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Multi-track timeline, keyframes, captions, voiceover & 4K export",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.labelSecondary,
                    )
                    Spacer(Modifier.height(16.dp))
                    IosPrimaryButton(
                        text = "+ New Project",
                        onClick = onNewProject,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // Quick Start Chips
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                QuickShortcutChip("Auto Captions", Icons.Rounded.Subtitles, colors.orange, onNewProject)
                QuickShortcutChip("Teleprompter", Icons.Rounded.RecordVoiceOver, colors.indigo, onOpenIdeas)
                QuickShortcutChip("Vox & Templates", Icons.Rounded.AutoAwesome, colors.pink, onOpenTemplates)
            }
        }

        // Saved Projects
        item { IosSectionHeader("Projects (${state.projects.size})") }
        if (state.projects.isEmpty()) {
            item {
                IosGroupedCard(contentPadding = PaddingValues(20.dp)) {
                    Text(
                        text = "No saved projects yet. Tap '+ New Project' to open the multi-track editor.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.labelSecondary,
                    )
                }
            }
        } else {
            items(state.projects, key = { it.id }) { proj ->
                IosGroupedCard(
                    modifier = Modifier.clickable { onOpenProject(proj) },
                    contentPadding = PaddingValues(14.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        IosSquircleIcon(Icons.Rounded.MovieCreation, colors.blue)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = proj.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.labelPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${proj.videoClips.size} clip(s) • ${String.format(Locale.US, "%.1fs", proj.totalDurationSec)} • ${proj.updatedAt}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.labelSecondary,
                            )
                        }
                        IosPillBadge(proj.aspectRatio, colors.blue)
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Delete project",
                            tint = colors.red,
                            modifier = Modifier.size(20.dp).clickable { onDeleteProject(proj.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickShortcutChip(
    label: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
) {
    val colors = IosTheme.colors
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(colors.cardBackground)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(18.dp))
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.labelPrimary)
    }
}
