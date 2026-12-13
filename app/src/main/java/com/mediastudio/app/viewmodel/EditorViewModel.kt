package com.mediastudio.app.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mediastudio.app.engine.CloudRemotionClient
import com.mediastudio.app.engine.FFmpegCommandBuilder
import com.mediastudio.app.engine.FFmpegExecutor
import com.mediastudio.app.engine.IdeasRepository
import com.mediastudio.app.engine.MediaStorageHelper
import com.mediastudio.app.engine.NleProjectCompiler
import com.mediastudio.app.engine.ProjectRepository
import com.mediastudio.app.engine.SegmentCacheManager
import com.mediastudio.app.engine.SettingsRepository
import com.mediastudio.app.engine.StudioSettings
import com.mediastudio.app.engine.VoiceoverRecorder
import com.mediastudio.app.model.AudioLayerItem
import com.mediastudio.app.model.ColorAdjustments
import com.mediastudio.app.model.EditorDockTab
import com.mediastudio.app.model.EditorProject
import com.mediastudio.app.model.ExportSettings
import com.mediastudio.app.model.FFmpegPlan
import com.mediastudio.app.model.IdeaNote
import com.mediastudio.app.model.Keyframe
import com.mediastudio.app.model.OverlayItem
import com.mediastudio.app.model.StudioPreset
import com.mediastudio.app.model.TextLayerItem
import com.mediastudio.app.model.ThemeMode
import com.mediastudio.app.model.VideoClipItem
import com.mediastudio.app.model.VideoFxItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class EditorUiState(
    val settings: StudioSettings = StudioSettings(),
    val projects: List<EditorProject> = emptyList(),
    val ideas: List<IdeaNote> = emptyList(),
    val activeProject: EditorProject? = null,
    val selectedClipId: String? = null,
    val activeDockTab: EditorDockTab? = null,
    val playheadSec: Double = 0.0,
    val isPlaying: Boolean = false,
    val showSafeZone: Boolean = false,
    val safeZonePlatform: String = "tiktok",
    val isRecordingVoiceover: Boolean = false,
    val showExportSheet: Boolean = false,
    val isExporting: Boolean = false,
    val exportProgress: Float = 0f,
    val exportLabel: String = "",
    val statusMessage: String? = null,
    val recentOutputs: List<File> = emptyList(),
    val cacheCount: Int = 0,
    val cacheBytes: Long = 0L,
)

class EditorViewModel(application: Application) : AndroidViewModel(application) {

    private val storage = MediaStorageHelper(application)
    private val executor = FFmpegExecutor()
    private val cloudClient = CloudRemotionClient()
    private val settingsRepo = SettingsRepository(application)
    private val projectRepo = ProjectRepository(application)
    private val ideasRepo = IdeasRepository(application)
    private val cacheManager = SegmentCacheManager(application)
    private val voiceRecorder = VoiceoverRecorder(application)

    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            settingsRepo.settingsFlow.collect { s ->
                _uiState.update { it.copy(settings = s) }
            }
        }
        reloadAll()
    }

    fun reloadAll() {
        viewModelScope.launch(Dispatchers.IO) {
            val projs = projectRepo.loadAll()
            val ideas = ideasRepo.loadAll()
            val outs = storage.listRecentOutputs()
            val (cnt, bytes) = cacheManager.stats()
            _uiState.update {
                it.copy(
                    projects = projs,
                    ideas = ideas,
                    recentOutputs = outs,
                    cacheCount = cnt,
                    cacheBytes = bytes,
                )
            }
        }
    }

    private fun nowLabel(): String = SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date())

    // --- Settings & Theme ---
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { settingsRepo.setThemeMode(mode) }
    fun cycleLightDark() {
        val next = if (_uiState.value.settings.themeMode == ThemeMode.DARK) ThemeMode.LIGHT else ThemeMode.DARK
        setThemeMode(next)
    }

    fun setHwAccel(enabled: Boolean) = viewModelScope.launch { settingsRepo.setHwAccel(enabled) }
    fun saveCloudConfig(repo: String, token: String) = viewModelScope.launch {
        settingsRepo.setCloudConfig(repo, token)
        setStatus("Cloud settings saved")
    }

    fun saveWhisperConfig(provider: String, key: String) = viewModelScope.launch {
        settingsRepo.setWhisperConfig(provider, key)
        setStatus("Whisper API settings saved")
    }

    fun clearSegmentCache() = viewModelScope.launch(Dispatchers.IO) {
        val n = cacheManager.clear()
        setStatus("Cleared $n cached segment(s)")
        reloadAll()
    }

    fun setStatus(msg: String?) {
        _uiState.update { it.copy(statusMessage = msg) }
    }

    // --- Ideas & Teleprompter ---
    fun saveIdea(id: String?, title: String, body: String, tag: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val note = IdeaNote(
                id = id ?: UUID.randomUUID().toString().take(8),
                title = title.ifBlank { "Untitled Idea" },
                body = body,
                tag = tag,
                updatedAt = nowLabel(),
            )
            val updated = ideasRepo.saveNote(note)
            _uiState.update { it.copy(ideas = updated) }
        }
    }

    fun deleteIdea(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val updated = ideasRepo.deleteNote(id)
            _uiState.update { it.copy(ideas = updated) }
        }
    }

    // --- Project Lifecycle ---
    fun createProjectFromUri(uri: Uri, initialRatio: String = "9:16") {
        viewModelScope.launch {
            setStatus("Importing media...")
            val file = withContext(Dispatchers.IO) { storage.importUriToCache(uri) }
            val info = executor.probeMedia(file.absolutePath)
            val dur = info.durationSec.takeIf { it > 0.2 } ?: 5.0
            val clip = VideoClipItem(
                sourcePath = file.absolutePath,
                displayName = file.nameWithoutExtension,
                durationSec = dur,
                trimStartSec = 0.0,
                trimEndSec = dur,
                muted = !info.hasAudio,
            )
            val proj = EditorProject(
                name = file.nameWithoutExtension.take(24),
                aspectRatio = initialRatio,
                fitMode = "blur_bg",
                videoClips = listOf(clip),
                updatedAt = nowLabel(),
            )
            val updatedList = withContext(Dispatchers.IO) { projectRepo.saveProject(proj) }
            _uiState.update {
                it.copy(
                    projects = updatedList,
                    activeProject = proj,
                    selectedClipId = clip.id,
                    playheadSec = 0.0,
                    isPlaying = false,
                    activeDockTab = null,
                    statusMessage = null,
                )
            }
        }
    }

    fun openProject(proj: EditorProject) {
        _uiState.update {
            it.copy(
                activeProject = proj,
                selectedClipId = proj.videoClips.firstOrNull()?.id,
                playheadSec = 0.0,
                isPlaying = false,
                activeDockTab = null,
            )
        }
    }

    fun closeProject() {
        _uiState.value.activeProject?.let { proj ->
            viewModelScope.launch(Dispatchers.IO) {
                val updated = projectRepo.saveProject(proj.copy(updatedAt = nowLabel()))
                _uiState.update { it.copy(projects = updated) }
            }
        }
        _uiState.update { it.copy(activeProject = null, isPlaying = false, activeDockTab = null, showExportSheet = false) }
    }

    fun deleteProject(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val updated = projectRepo.deleteProject(id)
            _uiState.update { it.copy(projects = updated) }
        }
    }

    private fun updateProject(transform: (EditorProject) -> EditorProject) {
        val cur = _uiState.value.activeProject ?: return
        val next = cur.withSnapshot { transform(it).copy(updatedAt = nowLabel()) }
        _uiState.update { it.copy(activeProject = next) }
        viewModelScope.launch(Dispatchers.IO) {
            val list = projectRepo.saveProject(next)
            _uiState.update { it.copy(projects = list) }
        }
    }

    fun undo() {
        val prev = _uiState.value.activeProject?.undo() ?: return
        _uiState.update { it.copy(activeProject = prev) }
    }

    fun redo() {
        val nxt = _uiState.value.activeProject?.redo() ?: return
        _uiState.update { it.copy(activeProject = nxt) }
    }

    // --- Playback & UI Controls ---
    fun setPlayhead(sec: Double) {
        val maxDur = _uiState.value.activeProject?.totalDurationSec ?: 10.0
        _uiState.update { it.copy(playheadSec = sec.coerceIn(0.0, maxDur)) }
    }

    fun togglePlay() {
        _uiState.update { it.copy(isPlaying = !it.isPlaying) }
    }

    fun setPlaying(playing: Boolean) {
        _uiState.update { it.copy(isPlaying = playing) }
    }

    fun selectDockTab(tab: EditorDockTab?) {
        _uiState.update { it.copy(activeDockTab = if (it.activeDockTab == tab) null else tab) }
    }

    fun selectClip(clipId: String) {
        _uiState.update { it.copy(selectedClipId = clipId) }
    }

    fun toggleSafeZone(platform: String? = null) {
        _uiState.update {
            it.copy(
                showSafeZone = if (platform != null) true else !it.showSafeZone,
                safeZonePlatform = platform ?: it.safeZonePlatform,
            )
        }
    }

    fun toggleExportSheet(show: Boolean) {
        _uiState.update { it.copy(showExportSheet = show, isPlaying = false) }
    }

    // --- Video Track Actions (CapCut / Edits Parity) ---
    fun appendVideoClip(uri: Uri) {
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) { storage.importUriToCache(uri) }
            val info = executor.probeMedia(file.absolutePath)
            val dur = info.durationSec.takeIf { it > 0.2 } ?: 5.0
            val newClip = VideoClipItem(
                sourcePath = file.absolutePath,
                displayName = file.nameWithoutExtension,
                durationSec = dur,
                trimEndSec = dur,
                muted = !info.hasAudio,
            )
            updateProject { it.copy(videoClips = it.videoClips + newClip) }
            _uiState.update { it.copy(selectedClipId = newClip.id) }
        }
    }

    fun splitSelectedClipAtPlayhead() {
        val proj = _uiState.value.activeProject ?: return
        val targetId = _uiState.value.selectedClipId ?: proj.videoClips.firstOrNull()?.id ?: return
        var cursor = 0.0
        var splitIdx = -1
        var localSplit = 0.0
        for ((idx, c) in proj.videoClips.withIndex()) {
            val eff = c.effectiveDurationSec
            if (_uiState.value.playheadSec >= cursor && _uiState.value.playheadSec <= cursor + eff) {
                splitIdx = idx
                localSplit = (_uiState.value.playheadSec - cursor) * c.speed
                break
            }
            cursor += eff
        }
        if (splitIdx == -1) {
            val idx = proj.videoClips.indexOfFirst { it.id == targetId }
            if (idx == -1) return
            val c = proj.videoClips[idx]
            splitIdx = idx
            localSplit = (c.trimEndSec - c.trimStartSec) / 2.0
        }
        val orig = proj.videoClips[splitIdx]
        val cutPoint = (orig.trimStartSec + localSplit).coerceIn(orig.trimStartSec + 0.1, orig.trimEndSec - 0.1)
        if (cutPoint <= orig.trimStartSec + 0.08 || cutPoint >= orig.trimEndSec - 0.08) return

        val left = orig.copy(trimEndSec = cutPoint)
        val right = orig.copy(id = UUID.randomUUID().toString().take(8), trimStartSec = cutPoint)
        val newList = proj.videoClips.toMutableList().apply {
            removeAt(splitIdx)
            add(splitIdx, left)
            add(splitIdx + 1, right)
        }
        updateProject { it.copy(videoClips = newList) }
        _uiState.update { it.copy(selectedClipId = right.id) }
    }

    fun updateSelectedClip(mutate: (VideoClipItem) -> VideoClipItem) {
        val proj = _uiState.value.activeProject ?: return
        val id = _uiState.value.selectedClipId ?: proj.videoClips.firstOrNull()?.id ?: return
        updateProject { p ->
            p.copy(videoClips = p.videoClips.map { if (it.id == id) mutate(it) else it })
        }
    }

    fun duplicateSelectedClip() {
        val proj = _uiState.value.activeProject ?: return
        val id = _uiState.value.selectedClipId ?: return
        val idx = proj.videoClips.indexOfFirst { it.id == id }
        if (idx == -1) return
        val copyClip = proj.videoClips[idx].copy(id = UUID.randomUUID().toString().take(8))
        val newList = proj.videoClips.toMutableList().apply { add(idx + 1, copyClip) }
        updateProject { it.copy(videoClips = newList) }
        _uiState.update { it.copy(selectedClipId = copyClip.id) }
    }

    fun deleteSelectedClip() {
        val proj = _uiState.value.activeProject ?: return
        if (proj.videoClips.size <= 1) {
            setStatus("Cannot delete the only clip in timeline")
            return
        }
        val id = _uiState.value.selectedClipId ?: return
        val remaining = proj.videoClips.filterNot { it.id == id }
        updateProject { it.copy(videoClips = remaining) }
        _uiState.update { it.copy(selectedClipId = remaining.firstOrNull()?.id) }
    }

    // --- Overlays & Keyframes ---
    fun addOverlayFromUri(uri: Uri, chromaKey: Boolean = false) {
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) { storage.importUriToCache(uri) }
            val ext = file.extension.lowercase()
            val isImg = ext in setOf("png", "jpg", "jpeg", "webp")
            val total = _uiState.value.activeProject?.totalDurationSec ?: 5.0
            val ov = OverlayItem(
                sourcePath = file.absolutePath,
                displayName = file.nameWithoutExtension,
                isImage = isImg,
                startSec = _uiState.value.playheadSec,
                endSec = (_uiState.value.playheadSec + 4.0).coerceAtMost(total),
                chromaKeyEnabled = chromaKey,
            )
            updateProject { it.copy(overlays = it.overlays + ov) }
        }
    }

    fun addKeyframeMotionToLastOverlay() {
        val proj = _uiState.value.activeProject ?: return
        val last = proj.overlays.lastOrNull() ?: return
        val kfsX = listOf(Keyframe(last.startSec, 60.0, "ease-in-out"), Keyframe(last.endSec, 560.0, "spring"))
        updateProject { p ->
            p.copy(overlays = p.overlays.map { if (it.id == last.id) it.copy(keyframesX = kfsX) else it })
        }
        setStatus("Added spring keyframe animation to ${last.displayName}")
    }

    fun removeOverlay(id: String) {
        updateProject { it.copy(overlays = it.overlays.filterNot { o -> o.id == id }) }
    }

    // --- Text, Vox Highlighter, Procedural HUD & Auto-Captions ---
    fun addTextLayer(text: String, stylePreset: String) {
        val proj = _uiState.value.activeProject ?: return
        val st = _uiState.value.playheadSec
        val en = (st + 3.0).coerceAtMost(proj.totalDurationSec.coerceAtLeast(st + 1.0))
        val item = TextLayerItem(
            text = text.ifBlank { "Your Hook Here" },
            stylePreset = stylePreset,
            startSec = st,
            endSec = en,
            highlightSweep = stylePreset == "vox_highlight",
        )
        updateProject { it.copy(textLayers = it.textLayers + item) }
    }

    fun removeTextLayer(id: String) {
        updateProject { it.copy(textLayers = it.textLayers.filterNot { t -> t.id == id }) }
    }

    fun runAutoCaptionsToTimeline(language: String = "") {
        val proj = _uiState.value.activeProject ?: return
        val clip = proj.videoClips.firstOrNull() ?: return
        val s = _uiState.value.settings
        if (s.whisperApiKey.isBlank()) {
            setStatus("Add Groq or OpenAI Whisper key in Settings for Auto Captions")
            return
        }
        viewModelScope.launch {
            setStatus("Extracting audio & transcribing via ${s.whisperProvider}...")
            val mp3 = storage.workingOutputFile(clip.sourcePath, "cap_tmp", "mp3")
            val extPlan = FFmpegCommandBuilder.buildExtractAudio(clip.sourcePath, mp3.absolutePath, "mp3", "64k", clip.durationSec)
            val extRes = executor.executePlan(extPlan) { _, _ -> }
            if (extRes.isFailure) {
                setStatus("Audio extract failed")
                return@launch
            }
            val res = cloudClient.transcribeWhisperApi(mp3, s.whisperProvider, s.whisperApiKey, language)
            mp3.delete()
            res.onSuccess { srt ->
                val parsed = parseSrtToTextLayers(srt)
                updateProject { it.copy(textLayers = it.textLayers + parsed) }
                setStatus("Added ${parsed.size} auto-caption blocks to timeline")
            }.onFailure { err ->
                setStatus("Caption error: ${err.message}")
            }
        }
    }

    private fun parseSrtToTextLayers(srt: String): List<TextLayerItem> {
        val blocks = srt.trim().split(Regex("\\r?\\n\\r?\\n"))
        val rx = Regex("""(\d{2}:\d{2}:\d{2}[,.]\d{3})\s*-->\s*(\d{2}:\d{2}:\d{2}[,.]\d{3})""")
        val out = mutableListOf<TextLayerItem>()
        for (b in blocks) {
            val lines = b.lines()
            val timeLine = lines.firstOrNull { rx.containsMatchIn(it) } ?: continue
            val m = rx.find(timeLine) ?: continue
            val st = FFmpegCommandBuilder.parseTimestamp(m.groupValues[1].replace(',', '.'))
            val en = FFmpegCommandBuilder.parseTimestamp(m.groupValues[2].replace(',', '.'))
            val txt = lines.dropWhile { it != timeLine }.drop(1).joinToString(" ").trim()
            if (txt.isNotBlank()) {
                out += TextLayerItem(text = txt, stylePreset = "capcut_pop", startSec = st, endSec = en)
            }
        }
        return out
    }

    // --- Audio & Voiceover ---
    fun addAudioFromUri(uri: Uri) {
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) { storage.importUriToCache(uri) }
            val layer = AudioLayerItem(
                sourcePath = file.absolutePath,
                displayName = file.nameWithoutExtension,
                startSec = _uiState.value.playheadSec,
            )
            updateProject { it.copy(audioLayers = it.audioLayers + layer) }
        }
    }

    fun toggleVoiceoverRecording() {
        if (!_uiState.value.isRecordingVoiceover) {
            val res = voiceRecorder.startRecording()
            if (res.isSuccess) {
                _uiState.update { it.copy(isRecordingVoiceover = true, statusMessage = "Recording voiceover...") }
            } else {
                setStatus("Mic permission required to record voiceover")
            }
        } else {
            val file = voiceRecorder.stopRecording()
            _uiState.update { it.copy(isRecordingVoiceover = false, statusMessage = null) }
            if (file != null && file.exists()) {
                val layer = AudioLayerItem(
                    sourcePath = file.absolutePath,
                    displayName = "Voiceover",
                    startSec = _uiState.value.playheadSec,
                    volume = 1.0,
                    isVoiceover = true,
                )
                updateProject { it.copy(audioLayers = it.audioLayers + layer) }
                setStatus("Voiceover added to Audio Track")
            }
        }
    }

    fun updateAudioLayer(id: String, mutate: (AudioLayerItem) -> AudioLayerItem) {
        updateProject { p -> p.copy(audioLayers = p.audioLayers.map { if (it.id == id) mutate(it) else it }) }
    }

    fun removeAudioLayer(id: String) {
        updateProject { it.copy(audioLayers = it.audioLayers.filterNot { a -> a.id == id }) }
    }

    // --- Color, FX & Canvas Format ---
    fun applyColorPreset(preset: StudioPreset) {
        updateProject {
            it.copy(
                aspectRatio = preset.profile.aspectRatio?.takeIf { r -> r != "original" } ?: it.aspectRatio,
                fitMode = preset.profile.fitMode,
                colorAdjust = it.colorAdjust.copy(presetKey = preset.key),
            )
        }
        setStatus("Applied ${preset.name} look")
    }

    fun updateColorAdjust(mutate: (ColorAdjustments) -> ColorAdjustments) {
        updateProject { it.copy(colorAdjust = mutate(it.colorAdjust)) }
    }

    fun addVideoFx(fxType: String) {
        val proj = _uiState.value.activeProject ?: return
        val fx = VideoFxItem(
            fxType = fxType,
            startSec = _uiState.value.playheadSec,
            endSec = (_uiState.value.playheadSec + 3.0).coerceAtMost(proj.totalDurationSec.coerceAtLeast(1.0)),
        )
        updateProject { it.copy(effects = it.effects + fx) }
    }

    fun removeVideoFx(id: String) {
        updateProject { it.copy(effects = it.effects.filterNot { f -> f.id == id }) }
    }

    fun setCanvasFormat(ratio: String, fitMode: String) {
        updateProject { it.copy(aspectRatio = ratio, fitMode = fitMode) }
    }

    fun updateExportSettings(mutate: (ExportSettings) -> ExportSettings) {
        updateProject { it.copy(exportSettings = mutate(it.exportSettings)) }
    }

    // --- AI Pro Actions ---
    fun runAiSilenceCutOnSelectedClip() {
        val proj = _uiState.value.activeProject ?: return
        val clip = proj.videoClips.firstOrNull() ?: return
        viewModelScope.launch {
            setStatus("AI analyzing audio silence...")
            val silences = executor.detectSilences(clip.sourcePath, -30.0, 0.4)
            if (silences.isEmpty()) {
                setStatus("No silent gaps detected")
                return@launch
            }
            val keeps = computeKeepSegments(silences, clip.durationSec)
            val newClips = keeps.map { (st, en) ->
                clip.copy(
                    id = UUID.randomUUID().toString().take(8),
                    trimStartSec = st,
                    trimEndSec = en,
                )
            }
            updateProject { it.copy(videoClips = newClips) }
            setStatus("Jump-cut into ${newClips.size} active speech clips!")
        }
    }

    private fun computeKeepSegments(silences: List<Pair<Double, Double>>, total: Double): List<Pair<Double, Double>> {
        val sorted = silences.sortedBy { it.first }
        val keeps = mutableListOf<Pair<Double, Double>>()
        var cursor = 0.0
        for ((s, e) in sorted) {
            val ks = maxOf(0.0, cursor - 0.08)
            val ke = minOf(total, s + 0.08)
            if (ke - ks >= 0.2) keeps += ks to ke
            cursor = maxOf(cursor, e)
        }
        if (total - cursor >= 0.2) keeps += maxOf(0.0, cursor - 0.08) to total
        return if (keeps.isEmpty()) listOf(0.0 to total) else keeps
    }

    // --- Export & Cloud ---
    fun buildDryRunPlan(): FFmpegPlan {
        val proj = _uiState.value.activeProject ?: return FFmpegPlan(emptyList(), "out.mp4")
        val ext = when (proj.exportSettings.format) {
            "gif" -> "gif"
            "mp3" -> "mp3"
            "webm" -> "webm"
            else -> "mp4"
        }
        val out = storage.workingOutputFile(proj.name, "edit", ext)
        val matrixDir = if (proj.exportSettings.multiRatioMatrix) storage.workingOutputDir("matrix") else null
        return NleProjectCompiler.compile(proj, out.absolutePath, matrixDir?.absolutePath)
    }

    fun exportActiveProject() {
        val proj = _uiState.value.activeProject ?: return
        if (_uiState.value.isExporting) return
        val plan = buildDryRunPlan()
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true, exportProgress = 0f, exportLabel = "Preparing export...") }
            val res = executor.executePlan(plan) { pct, lbl ->
                _uiState.update { it.copy(exportProgress = pct, exportLabel = lbl) }
            }
            res.onSuccess { outPath ->
                val f = File(outPath)
                val published = withContext(Dispatchers.IO) {
                    if (f.isFile) storage.publishToDownloads(f) else outPath
                }
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        exportProgress = 1f,
                        showExportSheet = false,
                        statusMessage = "Exported to $published",
                    )
                }
                reloadAll()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        statusMessage = "Export error: ${err.message}",
                    )
                }
            }
        }
    }

    fun cancelExport() {
        executor.cancelAll()
        _uiState.update { it.copy(isExporting = false, statusMessage = "Export cancelled") }
    }

    fun dispatchCloudRemotion(
        mode: String,
        composition: String,
        ratio: String,
        theme: String,
        title: String,
        subtitle: String,
        eyebrow: String,
        watermark: String,
    ) {
        val s = _uiState.value.settings
        viewModelScope.launch {
            setStatus("Dispatching Remotion cloud render...")
            val res = cloudClient.dispatchRemotionRender(
                repo = s.githubRepo,
                token = s.githubToken,
                mode = mode,
                composition = composition,
                ratio = ratio,
                theme = theme,
                title = title,
                subtitle = subtitle,
                eyebrow = eyebrow,
                watermark = watermark,
            )
            res.onSuccess { setStatus(it) }.onFailure { setStatus("Cloud error: ${it.message}") }
        }
    }
}
