package com.mediastudio.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mediastudio.app.model.PresetCatalog
import com.mediastudio.app.model.StudioPreset
import com.mediastudio.app.ui.components.IosGroupedCard
import com.mediastudio.app.ui.components.IosPillBadge
import com.mediastudio.app.ui.components.IosPrimaryButton
import com.mediastudio.app.ui.components.IosSectionHeader
import com.mediastudio.app.ui.components.IosSegmentedControl
import com.mediastudio.app.ui.theme.IosTheme
import com.mediastudio.app.viewmodel.StudioUiState

@Composable
fun PresetsCloudScreen(
    state: StudioUiState,
    onApplyPreset: (StudioPreset) -> Unit,
    onDispatchCloud: (
        mode: String,
        composition: String,
        ratio: String,
        theme: String,
        title: String,
        subtitle: String,
        eyebrow: String,
        watermark: String,
    ) -> Unit,
) {
    val colors = IosTheme.colors
    var activeTab by remember { mutableStateOf(0) }

    // Remotion Cloud Form State
    var composition by remember { mutableStateOf("EditorialExplainer") }
    var ratio by remember { mutableStateOf("16:9") }
    var theme by remember { mutableStateOf("vox_media") }
    var title by remember { mutableStateOf("Why Vertical Video Took Over") }
    var subtitle by remember { mutableStateOf("Crafted in Media Studio v4") }
    var eyebrow by remember { mutableStateOf("EXPLAINER") }
    var watermark by remember { mutableStateOf("@codingmom.ai") }

    val groupedPresets = remember { PresetCatalog.all.groupBy { it.group } }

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
                    text = "Presets & Cloud",
                    style = MaterialTheme.typography.displaySmall,
                    color = colors.labelPrimary,
                )
                Text(
                    text = "18 Looks + Remotion v4 GitHub Renderer",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.labelSecondary,
                )
            }
        }

        item {
            IosSegmentedControl(
                options = listOf(0 to "18 Presets", 1 to "Remotion Cloud"),
                selected = activeTab,
                onSelect = { activeTab = it },
            )
        }

        if (activeTab == 0) {
            groupedPresets.forEach { (group, list) ->
                item { IosSectionHeader(group) }
                items(list, key = { it.key }) { preset ->
                    IosGroupedCard(
                        modifier = Modifier.clickable { onApplyPreset(preset) },
                        contentPadding = PaddingValues(16.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(preset.swatchBgHex)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(Color(preset.swatchAccentHex)),
                                )
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = preset.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.labelPrimary,
                                )
                                Text(
                                    text = preset.tagline,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.labelSecondary,
                                )
                            }
                            IosPillBadge(preset.profile.aspectRatio ?: preset.profile.format.uppercase(), colors.blue)
                        }
                    }
                }
            }
        } else {
            item {
                IosGroupedCard(contentPadding = PaddingValues(16.dp)) {
                    Text(
                        text = "Composition",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.labelSecondary,
                    )
                    Spacer(Modifier.height(6.dp))
                    IosSegmentedControl(
                        options = listOf(
                            "EditorialExplainer" to "Explainer",
                            "StudioFrame" to "Studio",
                            "PromoCard" to "Promo",
                            "ThumbnailCard" to "Thumb",
                        ),
                        selected = composition,
                        onSelect = { composition = it },
                    )

                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "Aspect Ratio",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.labelSecondary,
                    )
                    Spacer(Modifier.height(6.dp))
                    IosSegmentedControl(
                        options = listOf("16:9" to "16:9", "9:16" to "9:16", "1:1" to "1:1", "4:5" to "4:5"),
                        selected = ratio,
                        onSelect = { ratio = it },
                    )

                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "Theme (${PresetCatalog.remotionThemes.size} Available)",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.labelSecondary,
                    )
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        PresetCatalog.remotionThemes.chunked(3).forEach { rowThemes ->
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                rowThemes.forEach { t ->
                                    val sel = t == theme
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (sel) colors.blue else colors.secondaryFill.copy(alpha = 0.7f))
                                            .clickable { theme = t }
                                            .padding(vertical = 8.dp, horizontal = 6.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = t.replace("_", " "),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (sel) Color.White else colors.labelPrimary,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Headline Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = subtitle,
                        onValueChange = { subtitle = it },
                        label = { Text("Subtitle") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = eyebrow,
                            onValueChange = { eyebrow = it },
                            label = { Text("Eyebrow") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = watermark,
                            onValueChange = { watermark = it },
                            label = { Text("Watermark") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    IosPrimaryButton(
                        text = "Dispatch GitHub Cloud Render",
                        onClick = {
                            val mode = if (composition == "ThumbnailCard") "remotion_thumbnail" else "remotion_video"
                            onDispatchCloud(mode, composition, ratio, theme, title, subtitle, eyebrow, watermark)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (state.settings.githubToken.isBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Add your GitHub Token in Queue > Settings to trigger cloud renders.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.orange,
                        )
                    }
                }
            }
        }
    }
}
