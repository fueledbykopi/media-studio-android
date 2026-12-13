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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mediastudio.app.engine.FFmpegCommandBuilder
import com.mediastudio.app.model.FFmpegPlan
import com.mediastudio.app.model.ToolId
import com.mediastudio.app.ui.components.IosDryRunCard
import com.mediastudio.app.ui.components.IosGroupedCard
import com.mediastudio.app.ui.components.IosPillBadge
import com.mediastudio.app.ui.components.IosPrimaryButton
import com.mediastudio.app.ui.components.IosSecondaryButton
import com.mediastudio.app.ui.components.IosSegmentedControl
import com.mediastudio.app.ui.theme.IosTheme
import com.mediastudio.app.viewmodel.StudioUiState
import com.mediastudio.app.viewmodel.StudioViewModel

@Composable
fun ToolWorkspaceScreen(
    tool: ToolId,
    state: StudioUiState,
    viewModel: StudioViewModel,
    onBack: () -> Unit,
    onPickPrimary: () -> Unit,
    onPickSecondary: () -> Unit,
) {
    val colors = IosTheme.colors
    val media = state.selectedMedia
    val srcPath = media?.path ?: "/sdcard/Download/sample.mp4"
    val dur = media?.durationSec?.takeIf { it > 0 } ?: 10.0
    val secondary = state.secondaryMediaPath ?: "/sdcard/Download/secondary_media"

    // Focused Tool State
    var startTs by remember { mutableStateOf("0") }
    var endTs by remember { mutableStateOf("5") }
    var copyCodec by remember { mutableStateOf(false) }
    var ratio by remember { mutableStateOf("9:16") }
    var fitMode by remember { mutableStateOf("blur_bg") }
    var speedFactor by remember { mutableDoubleStateOf(1.5) }
    var keepPitch by remember { mutableStateOf(true) }
    var rotateDeg by remember { mutableIntStateOf(90) }
    var hflip by remember { mutableStateOf(false) }
    var audioFmt by remember { mutableStateOf("mp3") }
    var volumeLevel by remember { mutableDoubleStateOf(1.2) }
    var bgmVol by remember { mutableDoubleStateOf(0.25) }
    var brightness by remember { mutableDoubleStateOf(0.0) }
    var contrast by remember { mutableDoubleStateOf(1.1) }
    var saturation by remember { mutableDoubleStateOf(1.1) }
    var grayscale by remember { mutableStateOf(false) }
    var blurSigma by remember { mutableDoubleStateOf(0.0) }
    var convertFmt by remember { mutableStateOf("mp4") }
    var targetSizeMb by remember { mutableStateOf("10") }
    var useTargetSize by remember { mutableStateOf(true) }
    var transitionName by remember { mutableStateOf("fade") }
    var splitLayout by remember { mutableStateOf("hstack") }
    var denoiseStrength by remember { mutableStateOf("medium") }
    var visStyle by remember { mutableStateOf("waveform") }
    var metaTitle by remember { mutableStateOf("Media Studio") }
    var metaArtist by remember { mutableStateOf("Viee") }
    var procType by remember { mutableStateOf("progress_bar") }
    var safePlatform by remember { mutableStateOf("tiktok") }
    var streamFmt by remember { mutableStateOf("hls") }
    var rawCmd by remember { mutableStateOf("-y -i \"$srcPath\" -vf hflip \"out.mp4\"") }
    var sshHost by remember { mutableStateOf("user@192.168.1.10") }
    var focusX by remember { mutableDoubleStateOf(0.5) }

    val previewPlan: FFmpegPlan = remember(
        tool, srcPath, secondary, startTs, endTs, copyCodec, ratio, fitMode,
        speedFactor, keepPitch, rotateDeg, hflip, audioFmt, volumeLevel, bgmVol,
        brightness, contrast, saturation, grayscale, blurSigma, convertFmt,
        targetSizeMb, useTargetSize, transitionName, splitLayout, denoiseStrength,
        visStyle, metaTitle, metaArtist, procType, safePlatform, streamFmt, rawCmd, focusX,
    ) {
        buildPlanForTool(
            tool = tool,
            src = srcPath,
            secondary = secondary,
            dur = dur,
            viewModel = viewModel,
            startTs = startTs,
            endTs = endTs,
            copyCodec = copyCodec,
            ratio = ratio,
            fitMode = fitMode,
            speedFactor = speedFactor,
            keepPitch = keepPitch,
            rotateDeg = rotateDeg,
            hflip = hflip,
            audioFmt = audioFmt,
            volumeLevel = volumeLevel,
            bgmVol = bgmVol,
            brightness = brightness,
            contrast = contrast,
            saturation = saturation,
            grayscale = grayscale,
            blurSigma = blurSigma,
            convertFmt = convertFmt,
            targetSizeMb = targetSizeMb,
            useTargetSize = useTargetSize,
            transitionName = transitionName,
            splitLayout = splitLayout,
            denoiseStrength = denoiseStrength,
            visStyle = visStyle,
            metaTitle = metaTitle,
            metaArtist = metaArtist,
            procType = procType,
            safePlatform = safePlatform,
            streamFmt = streamFmt,
            rawCmd = rawCmd,
            focusX = focusX,
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Top Navigation Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .clickable(onClick = onBack)
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = colors.blue,
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Tools",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.blue,
                    )
                }
                Spacer(Modifier.weight(1f))
                IosPillBadge("Module ${tool.moduleNumber}", colors.indigo)
            }
        }

        item {
            Column {
                Text(
                    text = tool.title,
                    style = MaterialTheme.typography.displaySmall,
                    color = colors.labelPrimary,
                )
                Text(
                    text = tool.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.labelSecondary,
                )
            }
        }

        // Source Media Picker Card
        item {
            IosGroupedCard(contentPadding = PaddingValues(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Primary Input",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.labelSecondary,
                        )
                        Text(
                            text = media?.displayName ?: "No file selected (previewing dry-run)",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = colors.labelPrimary,
                        )
                    }
                    Text(
                        text = if (media == null) "Select" else "Change",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.blue,
                        modifier = Modifier.clickable(onClick = onPickPrimary),
                    )
                }

                if (tool in setOf(ToolId.MERGE, ToolId.BGM_MIX, ToolId.WATERMARK, ToolId.SUBTITLE_BURN, ToolId.TRANSITIONS, ToolId.SPLIT_SCREEN, ToolId.PIP, ToolId.LUT_3D, ToolId.CHROMAKEY, ToolId.AUTO_DUCK)) {
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Secondary Asset (Clip / Music / Logo / LUT / Sub)",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.labelSecondary,
                            )
                            Text(
                                text = state.secondaryMediaPath?.substringAfterLast('/') ?: "Tap Pick to choose file",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.labelPrimary,
                            )
                        }
                        Text(
                            text = "Pick",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.blue,
                            modifier = Modifier.clickable(onClick = onPickSecondary),
                        )
                    }
                }
            }
        }

        // Focused Parameters Card
        item {
            IosGroupedCard(contentPadding = PaddingValues(16.dp)) {
                when (tool) {
                    ToolId.TRIM -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(value = startTs, onValueChange = { startTs = it }, label = { Text("Start (s / MM:SS)") }, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = endTs, onValueChange = { endTs = it }, label = { Text("End (s / MM:SS)") }, modifier = Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("Stream Copy (Instant)", style = MaterialTheme.typography.bodyLarge)
                            Switch(checked = copyCodec, onCheckedChange = { copyCodec = it })
                        }
                    }
                    ToolId.RESIZE_RATIO -> {
                        Text("Aspect Ratio", style = MaterialTheme.typography.labelMedium, color = colors.labelSecondary)
                        Spacer(Modifier.height(6.dp))
                        IosSegmentedControl(listOf("9:16" to "9:16", "16:9" to "16:9", "1:1" to "1:1", "4:5" to "4:5"), ratio, { ratio = it })
                        Spacer(Modifier.height(12.dp))
                        Text("Fit Mode", style = MaterialTheme.typography.labelMedium, color = colors.labelSecondary)
                        Spacer(Modifier.height(6.dp))
                        IosSegmentedControl(listOf("blur_bg" to "Blur BG", "crop" to "Crop", "pad" to "Pad"), fitMode, { fitMode = it })
                    }
                    ToolId.SPEED -> {
                        Text("Speed: ${String.format("%.2fx", speedFactor)}", style = MaterialTheme.typography.titleMedium)
                        Slider(value = speedFactor.toFloat(), onValueChange = { speedFactor = it.toDouble() }, valueRange = 0.25f..4.0f)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("Preserve Audio Pitch", style = MaterialTheme.typography.bodyLarge)
                            Switch(checked = keepPitch, onCheckedChange = { keepPitch = it })
                        }
                    }
                    ToolId.TRANSFORM -> {
                        Text("Rotation", style = MaterialTheme.typography.labelMedium, color = colors.labelSecondary)
                        Spacer(Modifier.height(6.dp))
                        IosSegmentedControl(listOf(0 to "0°", 90 to "90°", 180 to "180°", 270 to "270°"), rotateDeg, { rotateDeg = it })
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("Mirror Flip Horizontal", style = MaterialTheme.typography.bodyLarge)
                            Switch(checked = hflip, onCheckedChange = { hflip = it })
                        }
                    }
                    ToolId.EXTRACT_AUDIO -> {
                        IosSegmentedControl(listOf("mp3" to "MP3", "wav" to "WAV", "aac" to "AAC"), audioFmt, { audioFmt = it })
                    }
                    ToolId.VOLUME_FADE -> {
                        Text("Volume Multiplier: ${String.format("%.2fx", volumeLevel)}", style = MaterialTheme.typography.titleMedium)
                        Slider(value = volumeLevel.toFloat(), onValueChange = { volumeLevel = it.toDouble() }, valueRange = 0.1f..3.0f)
                    }
                    ToolId.BGM_MIX, ToolId.AUTO_DUCK -> {
                        Text("BGM Volume: ${String.format("%.0f%%", bgmVol * 100)}", style = MaterialTheme.typography.titleMedium)
                        Slider(value = bgmVol.toFloat(), onValueChange = { bgmVol = it.toDouble() }, valueRange = 0.05f..1.0f)
                    }
                    ToolId.VISUAL_FILTERS -> {
                        Text("Contrast: ${String.format("%.2f", contrast)}", style = MaterialTheme.typography.bodyMedium)
                        Slider(value = contrast.toFloat(), onValueChange = { contrast = it.toDouble() }, valueRange = 0.5f..1.8f)
                        Text("Saturation: ${String.format("%.2f", saturation)}", style = MaterialTheme.typography.bodyMedium)
                        Slider(value = saturation.toFloat(), onValueChange = { saturation = it.toDouble() }, valueRange = 0.0f..2.0f)
                        Text("Blur: ${String.format("%.1f", blurSigma)}", style = MaterialTheme.typography.bodyMedium)
                        Slider(value = blurSigma.toFloat(), onValueChange = { blurSigma = it.toDouble() }, valueRange = 0.0f..10.0f)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("Black & White", style = MaterialTheme.typography.bodyLarge)
                            Switch(checked = grayscale, onCheckedChange = { grayscale = it })
                        }
                    }
                    ToolId.CONVERT -> {
                        IosSegmentedControl(listOf("mp4" to "MP4", "mkv" to "MKV", "webm" to "WebM", "gif" to "GIF"), convertFmt, { convertFmt = it })
                    }
                    ToolId.COMPRESS -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("2-Pass Target Size (MB)", style = MaterialTheme.typography.bodyLarge)
                            Switch(checked = useTargetSize, onCheckedChange = { useTargetSize = it })
                        }
                        if (useTargetSize) {
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(value = targetSizeMb, onValueChange = { targetSizeMb = it }, label = { Text("Target Size (MB)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        }
                    }
                    ToolId.SMART_REFRAME -> {
                        IosSegmentedControl(listOf("9:16" to "9:16", "1:1" to "1:1", "4:5" to "4:5"), ratio, { ratio = it })
                        Spacer(Modifier.height(10.dp))
                        Text("Horizontal Focus: ${String.format("%.0f%%", focusX * 100)}", style = MaterialTheme.typography.bodyMedium)
                        Slider(value = focusX.toFloat(), onValueChange = { focusX = it.toDouble() }, valueRange = 0f..1f)
                    }
                    ToolId.TRANSITIONS -> {
                        IosSegmentedControl(listOf("fade" to "Fade", "wipeleft" to "Wipe", "slideleft" to "Slide", "dissolve" to "Dissolve"), transitionName, { transitionName = it })
                    }
                    ToolId.SPLIT_SCREEN -> {
                        IosSegmentedControl(listOf("hstack" to "Side-by-Side", "vstack" to "Top / Bottom"), splitLayout, { splitLayout = it })
                    }
                    ToolId.DENOISE -> {
                        IosSegmentedControl(listOf("light" to "Light", "medium" to "Medium", "strong" to "Strong"), denoiseStrength, { denoiseStrength = it })
                    }
                    ToolId.VISUALIZER -> {
                        IosSegmentedControl(listOf("waveform" to "Waveform", "spectrum" to "Spectrum"), visStyle, { visStyle = it })
                    }
                    ToolId.METADATA -> {
                        OutlinedTextField(value = metaTitle, onValueChange = { metaTitle = it }, label = { Text("Title Tag") }, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(value = metaArtist, onValueChange = { metaArtist = it }, label = { Text("Artist Tag") }, modifier = Modifier.fillMaxWidth())
                    }
                    ToolId.PROCEDURAL_HUD -> {
                        IosSegmentedControl(listOf("progress_bar" to "Progress Bar", "countdown" to "Countdown", "lower_third" to "Lower Third"), procType, { procType = it })
                    }
                    ToolId.SAFE_ZONE -> {
                        IosSegmentedControl(listOf("tiktok" to "TikTok", "reels" to "Reels", "shorts" to "Shorts"), safePlatform, { safePlatform = it })
                    }
                    ToolId.STREAM_PACKAGE -> {
                        IosSegmentedControl(listOf("hls" to "HLS (.m3u8)", "dash" to "DASH (.mpd)"), streamFmt, { streamFmt = it })
                    }
                    ToolId.RAW_FFMPEG -> {
                        OutlinedTextField(value = rawCmd, onValueChange = { rawCmd = it }, label = { Text("Raw FFmpeg Arguments") }, modifier = Modifier.fillMaxWidth())
                    }
                    ToolId.SSH_OFFLOAD -> {
                        OutlinedTextField(value = sshHost, onValueChange = { sshHost = it }, label = { Text("SSH Host (user@ip)") }, modifier = Modifier.fillMaxWidth())
                    }
                    else -> {
                        Text(
                            text = "Ready with optimal defaults for ${tool.title}. Tap Render Now to process or inspect the FFmpeg command below.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.labelSecondary,
                        )
                    }
                }
            }
        }

        // Dry-Run FFmpeg Command Card
        item {
            val previewCmd = if (tool == ToolId.SSH_OFFLOAD) {
                FFmpegCommandBuilder.buildSshOffloadScript(sshHost, "~/media_studio", srcPath, com.mediastudio.app.model.PresetCatalog.all.first())
            } else {
                previewPlan.steps.joinToString("\n\n") { "ffmpeg ${it.command}" }
            }
            IosDryRunCard(command = previewCmd)
        }

        // Action Buttons
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                IosSecondaryButton(
                    text = "Add to Queue",
                    onClick = { viewModel.enqueuePlan(tool.title, previewPlan) },
                    enabled = media != null,
                    modifier = Modifier.weight(1f),
                )
                IosPrimaryButton(
                    text = if (state.isRendering) "Rendering..." else "Render Now",
                    enabled = media != null && !state.isRendering,
                    onClick = {
                        when (tool) {
                            ToolId.SILENCE_CUT -> viewModel.runAutoSilenceCut()
                            ToolId.SCENE_SPLIT -> viewModel.runSceneSplit()
                            ToolId.WHISPER_CAPTION -> viewModel.runWhisperCaption()
                            else -> viewModel.executePlan(previewPlan)
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

private fun buildPlanForTool(
    tool: ToolId,
    src: String,
    secondary: String,
    dur: Double,
    viewModel: StudioViewModel,
    startTs: String,
    endTs: String,
    copyCodec: Boolean,
    ratio: String,
    fitMode: String,
    speedFactor: Double,
    keepPitch: Boolean,
    rotateDeg: Int,
    hflip: Boolean,
    audioFmt: String,
    volumeLevel: Double,
    bgmVol: Double,
    brightness: Double,
    contrast: Double,
    saturation: Double,
    grayscale: Boolean,
    blurSigma: Double,
    convertFmt: String,
    targetSizeMb: String,
    useTargetSize: Boolean,
    transitionName: String,
    splitLayout: String,
    denoiseStrength: String,
    visStyle: String,
    metaTitle: String,
    metaArtist: String,
    procType: String,
    safePlatform: String,
    streamFmt: String,
    rawCmd: String,
    focusX: Double,
): FFmpegPlan {
    fun out(tag: String, ext: String? = null) = viewModel.makeOutputFile(tag, ext).absolutePath
    fun outDir(tag: String) = viewModel.makeOutputDir(tag).absolutePath

    return when (tool) {
        ToolId.TRIM -> FFmpegCommandBuilder.buildTrim(src, out("trim"), FFmpegCommandBuilder.parseTimestamp(startTs), FFmpegCommandBuilder.parseTimestamp(endTs), copyCodec)
        ToolId.MERGE -> FFmpegCommandBuilder.buildMerge(src, secondary, out("merged"))
        ToolId.RESIZE_RATIO -> FFmpegCommandBuilder.buildCropResize(src, out("resized"), ratio, fitMode, durationSec = dur)
        ToolId.SPEED -> FFmpegCommandBuilder.buildSpeed(src, out("speed"), speedFactor, keepPitch, dur)
        ToolId.TRANSFORM -> FFmpegCommandBuilder.buildTransform(src, out("transformed"), rotateDeg, hflip, false, dur)
        ToolId.EXTRACT_AUDIO -> FFmpegCommandBuilder.buildExtractAudio(src, out("audio", audioFmt), audioFmt, "192k", dur)
        ToolId.MUTE_AUDIO -> FFmpegCommandBuilder.buildMute(src, out("muted"), dur)
        ToolId.VOLUME_FADE -> FFmpegCommandBuilder.buildAudioVolumeFade(src, out("vol"), volumeLevel, 0.5, 0.5, dur)
        ToolId.BGM_MIX -> FFmpegCommandBuilder.buildBgmMix(src, secondary, out("bgm"), false, bgmVol, 1.0, dur)
        ToolId.WATERMARK -> FFmpegCommandBuilder.buildWatermark(src, secondary, out("wm"), durationSec = dur)
        ToolId.SUBTITLE_BURN -> FFmpegCommandBuilder.buildSubtitleBurn(src, secondary, out("sub"), durationSec = dur)
        ToolId.VISUAL_FILTERS -> FFmpegCommandBuilder.buildVisualFilters(src, out("filtered"), brightness, contrast, saturation, grayscale, blurSigma, dur)
        ToolId.THUMBNAIL -> FFmpegCommandBuilder.buildThumbnail(src, out("thumb", "jpg"))
        ToolId.CONVERT -> FFmpegCommandBuilder.buildConvert(src, out("conv", convertFmt), convertFmt, durationSec = dur)
        ToolId.COMPRESS -> FFmpegCommandBuilder.buildCompress(src, out("cmp", "mp4"), if (useTargetSize) targetSizeMb.toDoubleOrNull() ?: 10.0 else null, 26, dur)
        ToolId.SILENCE_CUT -> FFmpegCommandBuilder.buildRemoveSilence(src, out("jumpcut"), listOf(0.0 to dur), true)
        ToolId.WHISPER_CAPTION -> FFmpegCommandBuilder.buildExtractAudio(src, out("whisper", "mp3"), "mp3", "64k", dur)
        ToolId.SCENE_SPLIT -> FFmpegCommandBuilder.buildSceneSplit(src, outDir("scenes"), listOf(dur / 2.0), dur)
        ToolId.SMART_REFRAME -> FFmpegCommandBuilder.buildSmartReframe(src, out("reframe"), ratio, focusX, durationSec = dur)
        ToolId.TRANSITIONS -> FFmpegCommandBuilder.buildTransitionMerge(src, secondary, out("xfade"), transitionName, 0.6, dur)
        ToolId.SPLIT_SCREEN -> FFmpegCommandBuilder.buildSplitScreen(src, secondary, out("split"), splitLayout)
        ToolId.PIP -> FFmpegCommandBuilder.buildPip(src, secondary, out("pip"))
        ToolId.LUT_3D -> FFmpegCommandBuilder.buildLut(src, secondary, out("lut"), 1.0, dur)
        ToolId.CHROMAKEY -> FFmpegCommandBuilder.buildChromakey(src, secondary, out("keyed"))
        ToolId.STABILIZE -> FFmpegCommandBuilder.buildStabilize(src, out("stab"), durationSec = dur)
        ToolId.KEN_BURNS -> FFmpegCommandBuilder.buildKenBurns(src, out("kenburns", "mp4"))
        ToolId.LOUDNORM -> FFmpegCommandBuilder.buildLoudnorm(src, out("loudnorm"), -14.0, false, dur)
        ToolId.DENOISE -> FFmpegCommandBuilder.buildDenoise(src, out("denoise"), denoiseStrength, dur)
        ToolId.AUTO_DUCK -> FFmpegCommandBuilder.buildAutoDuck(src, secondary, out("duck"), bgmVol, dur)
        ToolId.VISUALIZER -> FFmpegCommandBuilder.buildVisualizer(src, out("vis", "mp4"), visStyle, durationSec = dur)
        ToolId.METADATA -> FFmpegCommandBuilder.buildMetadata(src, out("meta"), metaTitle, metaArtist, "", dur)
        ToolId.STRIP_META -> FFmpegCommandBuilder.buildStripMetadata(src, out("clean"), dur)
        ToolId.REVERSE -> FFmpegCommandBuilder.buildReverse(src, out("rev"), true, dur)
        ToolId.BOOMERANG -> FFmpegCommandBuilder.buildBoomerang(src, out("boing"), 1, dur)
        ToolId.STREAM_PACKAGE -> FFmpegCommandBuilder.buildStreamPackage(src, outDir("stream"), streamFmt, 4, dur)
        ToolId.KINETIC_SUB -> FFmpegCommandBuilder.buildKineticSubtitles(src, secondary, out("kinetic"), dur)
        ToolId.PROCEDURAL_HUD -> FFmpegCommandBuilder.buildProceduralOverlay(src, out("hud"), procType, metaTitle, metaArtist, dur)
        ToolId.MASS_RENDER -> FFmpegCommandBuilder.buildRawPassthrough(rawCmd, out("mass"))
        ToolId.VIRAL_CLIPPER -> FFmpegCommandBuilder.buildViralClip(src, outDir("viral"), listOf(0.0 to minOf(15.0, dur)))
        ToolId.SAFE_ZONE -> FFmpegCommandBuilder.buildSafeZone(src, out("safezone"), safePlatform, dur)
        ToolId.EXPORT_MATRIX -> FFmpegCommandBuilder.buildExportMatrix(src, outDir("matrix"), listOf("16:9", "9:16", "1:1"), "blur_bg", dur)
        ToolId.NLE_MULTITRACK -> FFmpegCommandBuilder.buildMultitrackNle(viewModel.uiState.value.timeline, out("nle"))
        ToolId.RAW_FFMPEG -> FFmpegCommandBuilder.buildRawPassthrough(rawCmd, out("raw"))
        ToolId.SSH_OFFLOAD -> FFmpegCommandBuilder.buildRawPassthrough("-version", "")
    }
}
