package com.mediastudio.app.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mediastudio.app.model.EditorDockTab
import com.mediastudio.app.model.EditorProject
import com.mediastudio.app.model.PresetCatalog
import com.mediastudio.app.ui.components.IosDryRunCard
import com.mediastudio.app.ui.components.IosGroupedCard
import com.mediastudio.app.ui.components.IosPrimaryButton
import com.mediastudio.app.ui.components.IosSegmentedControl
import com.mediastudio.app.ui.theme.IosTheme
import com.mediastudio.app.viewmodel.EditorUiState
import com.mediastudio.app.viewmodel.EditorViewModel
import java.util.Locale

@Composable
fun EditorDockPanel(
    tab: EditorDockTab,
    project: EditorProject,
    state: EditorUiState,
    viewModel: EditorViewModel,
    onPickAudio: () -> Unit,
    onPickOverlay: (Boolean) -> Unit,
    onPickLut: () -> Unit,
    onClose: () -> Unit,
) {
    val colors = IosTheme.colors
    val selectedClip = project.videoClips.firstOrNull { it.id == state.selectedClipId } ?: project.videoClips.firstOrNull()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 260.dp)
            .background(colors.cardBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(tab.label, style = MaterialTheme.typography.titleMedium, color = colors.labelPrimary)
            Icon(
                Icons.Rounded.Close,
                contentDescription = "Close",
                tint = colors.labelSecondary,
                modifier = Modifier.size(20.dp).clickable(onClick = onClose),
            )
        }

        when (tab) {
            EditorDockTab.EDIT -> {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    DockChip("Split", Icons.Rounded.ContentCut, colors.blue) { viewModel.splitSelectedClipAtPlayhead() }
                    DockChip("Rotate 90°", Icons.Rounded.RotateRight, colors.indigo) {
                        viewModel.updateSelectedClip { it.copy(rotateDeg = (it.rotateDeg + 90) % 360) }
                    }
                    DockChip("Mirror", Icons.Rounded.Flip, colors.teal) {
                        viewModel.updateSelectedClip { it.copy(hflip = !it.hflip) }
                    }
                    DockChip(
                        if (selectedClip?.reversed == true) "Reversed ✓" else "Reverse",
                        Icons.Rounded.SwapHoriz,
                        colors.orange,
                    ) { viewModel.updateSelectedClip { it.copy(reversed = !it.reversed) } }
                    DockChip(
                        if (selectedClip?.boomerang == true) "Boomerang ✓" else "Boomerang",
                        Icons.Rounded.Loop,
                        colors.purple,
                    ) { viewModel.updateSelectedClip { it.copy(boomerang = !it.boomerang) } }
                    DockChip("Duplicate", Icons.Rounded.ContentCopy, colors.green) { viewModel.duplicateSelectedClip() }
                    DockChip("Delete", Icons.Rounded.Delete, colors.red) { viewModel.deleteSelectedClip() }
                }

                if (selectedClip != null) {
                    Text(
                        "Speed: ${String.format(Locale.US, "%.2fx", selectedClip.speed)} • Pitch Lock: ${if (selectedClip.keepPitch) "On" else "Off"}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.labelSecondary,
                    )
                    Slider(
                        value = selectedClip.speed.toFloat(),
                        onValueChange = { s -> viewModel.updateSelectedClip { it.copy(speed = s.toDouble()) } },
                        valueRange = 0.25f..4.0f,
                    )
                    Text("Transition Out", style = MaterialTheme.typography.labelMedium, color = colors.labelSecondary)
                    IosSegmentedControl(
                        options = listOf("none" to "None", "fade" to "Fade", "wipeleft" to "Wipe", "slideleft" to "Slide", "dissolve" to "Dissolve"),
                        selected = selectedClip.transitionOut,
                        onSelect = { tr -> viewModel.updateSelectedClip { it.copy(transitionOut = tr) } },
                    )
                }
            }

            EditorDockTab.AUDIO -> {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    IosPrimaryButton(
                        text = "Add Music / BGM",
                        onClick = onPickAudio,
                        modifier = Modifier.weight(1f),
                    )
                    IosPrimaryButton(
                        text = if (state.isRecordingVoiceover) "Stop Mic" else "Record Voice",
                        onClick = { viewModel.toggleVoiceoverRecording() },
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Loudnorm (-14 LUFS)", style = MaterialTheme.typography.bodyLarge, color = colors.labelPrimary)
                    Switch(
                        checked = project.exportSettings.loudnormEnabled,
                        onCheckedChange = { on -> viewModel.updateExportSettings { it.copy(loudnormEnabled = on) } },
                    )
                }
                IosSegmentedControl(
                    options = listOf("off" to "No Denoise", "light" to "Light", "medium" to "Medium", "strong" to "Strong"),
                    selected = project.exportSettings.denoiseStrength,
                    onSelect = { d -> viewModel.updateExportSettings { it.copy(denoiseStrength = d) } },
                )
                project.audioLayers.forEach { al ->
                    IosGroupedCard(contentPadding = PaddingValues(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Icon(if (al.isVoiceover) Icons.Rounded.Mic else Icons.Rounded.MusicNote, null, tint = colors.pink)
                            Spacer(Modifier.width(8.dp))
                            Text(al.displayName, modifier = Modifier.weight(1f), color = colors.labelPrimary)
                            Text("Duck", color = if (al.autoDuck) colors.blue else colors.labelSecondary, modifier = Modifier.clickable {
                                viewModel.updateAudioLayer(al.id) { it.copy(autoDuck = !it.autoDuck) }
                            })
                            Spacer(Modifier.width(10.dp))
                            Icon(Icons.Rounded.Delete, null, tint = colors.red, modifier = Modifier.size(18.dp).clickable { viewModel.removeAudioLayer(al.id) })
                        }
                        Spacer(Modifier.height(6.dp))
                        IosSegmentedControl(
                            options = listOf("none" to "Normal", "deep" to "Deep", "chipmunk" to "High", "robot" to "Robot", "radio" to "Radio"),
                            selected = al.voiceEffect,
                            onSelect = { fx -> viewModel.updateAudioLayer(al.id) { it.copy(voiceEffect = fx) } },
                        )
                    }
                }
            }

            EditorDockTab.TEXT -> {
                var newTxt by remember { mutableStateOf("") }
                var style by remember { mutableStateOf("capcut_pop") }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newTxt,
                        onValueChange = { newTxt = it },
                        placeholder = { Text("Type caption or hook...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    IosPrimaryButton(
                        text = "Add",
                        onClick = {
                            viewModel.addTextLayer(newTxt, style)
                            newTxt = ""
                        },
                    )
                }
                IosSegmentedControl(
                    options = listOf(
                        "capcut_pop" to "Pop",
                        "vox_highlight" to "Vox Yellow",
                        "lower_third" to "Lower 3rd",
                        "progress_bar" to "Bar",
                        "countdown" to "Timer",
                    ),
                    selected = style,
                    onSelect = { style = it },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    IosPrimaryButton(
                        text = "Auto Captions (Whisper AI)",
                        onClick = { viewModel.runAutoCaptionsToTimeline() },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                project.textLayers.forEach { tl ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("${tl.text} (${tl.stylePreset})", style = MaterialTheme.typography.bodyMedium, color = colors.labelPrimary, modifier = Modifier.weight(1f))
                        Icon(Icons.Rounded.Delete, null, tint = colors.red, modifier = Modifier.size(18.dp).clickable { viewModel.removeTextLayer(tl.id) })
                    }
                }
            }

            EditorDockTab.OVERLAY -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    IosPrimaryButton("Add PiP / Logo", { onPickOverlay(false) }, Modifier.weight(1f))
                    IosPrimaryButton("Green Screen Cutout", { onPickOverlay(true) }, Modifier.weight(1f))
                }
                if (project.overlays.isNotEmpty()) {
                    IosPrimaryButton(
                        text = "Add Spring Keyframe to Last Overlay",
                        onClick = { viewModel.addKeyframeMotionToLastOverlay() },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    project.overlays.forEach { ov ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("${ov.displayName} ${if (ov.chromaKeyEnabled) "• Chroma" else ""}", color = colors.labelPrimary)
                            Icon(Icons.Rounded.Delete, null, tint = colors.red, modifier = Modifier.size(18.dp).clickable { viewModel.removeOverlay(ov.id) })
                        }
                    }
                }
            }

            EditorDockTab.EFFECTS -> {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                        "film_grain" to "35mm Grain",
                        "vhs_retro" to "Retro VHS",
                        "chromatic_glitch" to "Glitch",
                        "glow_bloom" to "Glow Bloom",
                    ).forEach { (fxKey, fxLabel) ->
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.blue.copy(alpha = 0.14f))
                                .clickable { viewModel.addVideoFx(fxKey) }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Text("+ $fxLabel", color = colors.blue, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        }
                    }
                }
                project.effects.forEach { fx ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(fx.fxType.replace("_", " "), color = colors.labelPrimary)
                        Icon(Icons.Rounded.Delete, null, tint = colors.red, modifier = Modifier.size(18.dp).clickable { viewModel.removeVideoFx(fx.id) })
                    }
                }
            }

            EditorDockTab.FILTERS -> {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PresetCatalog.all.filter { it.profile.format == "mp4" }.forEach { preset ->
                        val sel = project.colorAdjust.presetKey == preset.key
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (sel) colors.blue else colors.groupedBackground)
                                .clickable { viewModel.applyColorPreset(preset) }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = preset.name,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (sel) Color.White else colors.labelPrimary,
                            )
                        }
                    }
                }
                Text("Contrast: ${String.format(Locale.US, "%.2f", project.colorAdjust.contrast)}", style = MaterialTheme.typography.labelMedium, color = colors.labelSecondary)
                Slider(
                    value = project.colorAdjust.contrast.toFloat(),
                    onValueChange = { c -> viewModel.updateColorAdjust { it.copy(contrast = c.toDouble()) } },
                    valueRange = 0.6f..1.6f,
                )
                Text("Saturation: ${String.format(Locale.US, "%.2f", project.colorAdjust.saturation)}", style = MaterialTheme.typography.labelMedium, color = colors.labelSecondary)
                Slider(
                    value = project.colorAdjust.saturation.toFloat(),
                    onValueChange = { s -> viewModel.updateColorAdjust { it.copy(saturation = s.toDouble()) } },
                    valueRange = 0.0f..2.0f,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    IosPrimaryButton("Import .cube LUT", onClick = onPickLut, modifier = Modifier.weight(1f))
                    IosPrimaryButton(
                        text = if (project.colorAdjust.grayscale) "B&W: ON" else "B&W: OFF",
                        onClick = { viewModel.updateColorAdjust { it.copy(grayscale = !it.grayscale) } },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            EditorDockTab.FORMAT -> {
                Text("Canvas Ratio", style = MaterialTheme.typography.labelMedium, color = colors.labelSecondary)
                IosSegmentedControl(
                    options = listOf("9:16" to "9:16", "16:9" to "16:9", "1:1" to "1:1", "4:5" to "4:5", "21:9" to "21:9"),
                    selected = project.aspectRatio,
                    onSelect = { r -> viewModel.setCanvasFormat(r, project.fitMode) },
                )
                Text("Fit Mode", style = MaterialTheme.typography.labelMedium, color = colors.labelSecondary)
                IosSegmentedControl(
                    options = listOf("blur_bg" to "Blur BG", "crop" to "Fill Crop", "pad" to "Fit Pad"),
                    selected = project.fitMode,
                    onSelect = { f -> viewModel.setCanvasFormat(project.aspectRatio, f) },
                )
            }

            EditorDockTab.AI_PRO -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    IosPrimaryButton("Auto-Silence Jump Cut", { viewModel.runAiSilenceCutOnSelectedClip() }, Modifier.weight(1f))
                    IosPrimaryButton("Auto Captions", { viewModel.runAutoCaptionsToTimeline() }, Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Strip EXIF / GPS Metadata", style = MaterialTheme.typography.bodyLarge, color = colors.labelPrimary)
                    Switch(
                        checked = project.exportSettings.stripMetadata,
                        onCheckedChange = { s -> viewModel.updateExportSettings { it.copy(stripMetadata = s) } },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Safe-Zone HUD Overlay", style = MaterialTheme.typography.bodyLarge, color = colors.labelPrimary)
                    Switch(
                        checked = state.showSafeZone,
                        onCheckedChange = { viewModel.toggleSafeZone() },
                    )
                }
            }
        }
    }
}

@Composable
private fun DockChip(
    label: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
) {
    val colors = IosTheme.colors
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.groupedBackground)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(4.dp))
        Text(label, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = colors.labelPrimary)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportSheet(
    project: EditorProject,
    state: EditorUiState,
    viewModel: EditorViewModel,
    onDismiss: () -> Unit,
) {
    val colors = IosTheme.colors
    val exp = project.exportSettings
    var showDryRun by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.cardBackground,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Export Video", style = MaterialTheme.typography.headlineSmall, color = colors.labelPrimary)

            Text("Resolution", style = MaterialTheme.typography.labelMedium, color = colors.labelSecondary)
            IosSegmentedControl(
                options = listOf("720p" to "720p", "1080p" to "1080p", "2k" to "2K", "4k" to "4K"),
                selected = exp.resolution,
                onSelect = { r -> viewModel.updateExportSettings { it.copy(resolution = r) } },
            )

            Text("Frame Rate (FPS)", style = MaterialTheme.typography.labelMedium, color = colors.labelSecondary)
            IosSegmentedControl(
                options = listOf(24 to "24 fps", 30 to "30 fps", 60 to "60 fps"),
                selected = exp.fps,
                onSelect = { f -> viewModel.updateExportSettings { it.copy(fps = f) } },
            )

            Text("Format", style = MaterialTheme.typography.labelMedium, color = colors.labelSecondary)
            IosSegmentedControl(
                options = listOf("mp4" to "MP4", "hevc" to "HEVC", "webm" to "WebM", "gif" to "GIF", "mp3" to "MP3"),
                selected = exp.format,
                onSelect = { fmt -> viewModel.updateExportSettings { it.copy(format = fmt) } },
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Multi-Ratio Matrix (9:16 + 16:9 + 1:1)", style = MaterialTheme.typography.bodyLarge, color = colors.labelPrimary)
                Switch(
                    checked = exp.multiRatioMatrix,
                    onCheckedChange = { m -> viewModel.updateExportSettings { it.copy(multiRatioMatrix = m) } },
                )
            }

            Text(
                text = if (showDryRun) "Hide FFmpeg Dry-Run" else "Inspect FFmpeg Dry-Run Command",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.blue,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable { showDryRun = !showDryRun },
            )

            if (showDryRun) {
                val plan = remember(project) { viewModel.buildDryRunPlan() }
                IosDryRunCard(command = plan.steps.joinToString("\n\n") { "ffmpeg ${it.command}" })
            }

            if (state.isExporting) {
                Text("${state.exportLabel} (${(state.exportProgress * 100).toInt()}%)", color = colors.blue, fontWeight = FontWeight.SemiBold)
                LinearProgressIndicator(
                    progress = { state.exportProgress },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                )
                IosPrimaryButton("Cancel Export", { viewModel.cancelExport() }, Modifier.fillMaxWidth())
            } else {
                IosPrimaryButton(
                    text = "Export to Download/MediaStudio",
                    onClick = { viewModel.exportActiveProject() },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
