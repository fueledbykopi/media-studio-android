package com.mediastudio.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mediastudio.app.model.PresetCatalog
import com.mediastudio.app.model.StudioPreset
import com.mediastudio.app.model.ToolId
import com.mediastudio.app.ui.components.IosGroupedCard
import com.mediastudio.app.ui.components.IosPillBadge
import com.mediastudio.app.ui.components.IosPrimaryButton
import com.mediastudio.app.ui.components.IosSectionHeader
import com.mediastudio.app.ui.components.IosSquircleIcon
import com.mediastudio.app.ui.components.IosWaveformView
import com.mediastudio.app.ui.theme.IosTheme
import com.mediastudio.app.viewmodel.StudioUiState
import java.util.Locale

@Composable
fun StudioHomeScreen(
    state: StudioUiState,
    onPickMedia: () -> Unit,
    onToggleTheme: () -> Unit,
    onScrub: (Double) -> Unit,
    onOpenTool: (ToolId) -> Unit,
    onApplyPreset: (StudioPreset) -> Unit,
    onCancelRender: () -> Unit,
    onDismissBanner: () -> Unit,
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
        // Clean Apple Large Title Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Media Studio",
                        style = MaterialTheme.typography.displaySmall,
                        color = colors.labelPrimary,
                    )
                    Text(
                        text = "15-Module Pro Terminal Engine",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.labelSecondary,
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = colors.cardBackground,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onToggleTheme),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (colors.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = "Toggle Light/Dark Mode",
                            tint = colors.blue,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        // Status Banner
        if (!state.statusBanner.isNullOrBlank()) {
            item {
                IosGroupedCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = state.statusBanner,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.labelPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss",
                            tint = colors.labelSecondary,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable(onClick = onDismissBanner),
                        )
                    }
                }
            }
        }

        // Active Render Progress
        if (state.isRendering) {
            item {
                IosGroupedCard(contentPadding = PaddingValues(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = state.renderStepLabel,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.labelPrimary,
                        )
                        Text(
                            text = "${(state.renderProgress * 100).toInt()}%",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.blue,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { state.renderProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape),
                        color = colors.blue,
                        trackColor = colors.secondaryFill,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Cancel",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.red,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable(onClick = onCancelRender),
                    )
                }
            }
        }

        // Hero Media Card
        item {
            val media = state.selectedMedia
            if (media == null) {
                IosGroupedCard(contentPadding = PaddingValues(28.dp)) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(colors.blue.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VideoLibrary,
                                contentDescription = null,
                                tint = colors.blue,
                                modifier = Modifier.size(32.dp),
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = "Import Video, Audio, or Photo",
                            style = MaterialTheme.typography.headlineSmall,
                            color = colors.labelPrimary,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Outputs automatically save to Download/MediaStudio",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.labelSecondary,
                        )
                        Spacer(Modifier.height(20.dp))
                        IosPrimaryButton(
                            text = "Choose Media",
                            onClick = onPickMedia,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            } else {
                IosGroupedCard(contentPadding = PaddingValues(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = media.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.labelPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Change",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.blue,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clickable(onClick = onPickMedia),
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    // Frame Preview
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.Black),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (state.previewBitmap != null) {
                            Image(
                                bitmap = state.previewBitmap.asImageBitmap(),
                                contentDescription = "Video frame preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.MovieCreation,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.5f),
                                modifier = Modifier.size(40.dp),
                            )
                        }
                    }

                    // Frame Scrubber
                    if (media.durationSec > 0.1) {
                        Spacer(Modifier.height(8.dp))
                        Slider(
                            value = state.scrubPositionSec.toFloat().coerceIn(0f, media.durationSec.toFloat()),
                            onValueChange = { onScrub(it.toDouble()) },
                            valueRange = 0f..media.durationSec.toFloat(),
                            colors = SliderDefaults.colors(
                                thumbColor = colors.blue,
                                activeTrackColor = colors.blue,
                                inactiveTrackColor = colors.secondaryFill,
                            ),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = String.format(Locale.US, "%.1fs", state.scrubPositionSec),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.labelSecondary,
                            )
                            Text(
                                text = String.format(Locale.US, "%.1fs", media.durationSec),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.labelSecondary,
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // Clean 4-pill inspector readout
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (media.width > 0) IosPillBadge("${media.width}x${media.height}", colors.blue)
                        if (media.fps > 0) IosPillBadge("${media.fps.toInt()} fps", colors.indigo)
                        if (media.videoCodec.isNotBlank()) IosPillBadge(media.videoCodec.uppercase(), colors.teal)
                        IosPillBadge(String.format(Locale.US, "%.1f MB", media.sizeBytes / 1_048_576.0), colors.green)
                    }

                    if (media.waveformPeaks.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        IosWaveformView(peaks = media.waveformPeaks)
                    }
                }
            }
        }

        // Quick Actions 2x2 Grid
        item {
            IosSectionHeader("Quick Actions")
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    QuickActionTile("Trim & Cut", "Start / End", Icons.Rounded.ContentCut, colors.blue, Modifier.weight(1f)) {
                        onOpenTool(ToolId.TRIM)
                    }
                    QuickActionTile("9:16 Reframe", "Reels / TikTok", Icons.Rounded.AspectRatio, colors.indigo, Modifier.weight(1f)) {
                        onOpenTool(ToolId.RESIZE_RATIO)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    QuickActionTile("Smart Compress", "Target MB", Icons.Rounded.Compress, colors.green, Modifier.weight(1f)) {
                        onOpenTool(ToolId.COMPRESS)
                    }
                    QuickActionTile("Auto-Silence Cut", "Jump-Cut AI", Icons.Rounded.Add, colors.orange, Modifier.weight(1f)) {
                        onOpenTool(ToolId.SILENCE_CUT)
                    }
                }
            }
        }

        // Editorial Presets Strip
        item {
            IosSectionHeader("Editorial Presets (Vox Media & Beyond)")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(PresetCatalog.all.filter { it.group == "Editorial & Documentary" }) { preset ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = colors.cardBackground,
                        modifier = Modifier
                            .width(190.dp)
                            .clickable { onApplyPreset(preset) },
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(Color(preset.swatchBgHex)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(Color(preset.swatchAccentHex)),
                                    )
                                }
                                Text(
                                    text = preset.profile.aspectRatio ?: "16:9",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.blue,
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = preset.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.labelPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = preset.tagline,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.labelSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = IosTheme.colors
    IosGroupedCard(
        modifier = modifier.clickable(onClick = onClick),
        contentPadding = PaddingValues(14.dp),
    ) {
        IosSquircleIcon(icon = icon, tint = tint)
        Spacer(Modifier.height(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = colors.labelPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.labelSecondary,
            maxLines = 1,
        )
    }
}
