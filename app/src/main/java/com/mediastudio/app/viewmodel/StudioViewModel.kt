package com.mediastudio.app.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mediastudio.app.engine.CloudRemotionClient
import com.mediastudio.app.engine.FFmpegCommandBuilder
import com.mediastudio.app.engine.FFmpegExecutor
import com.mediastudio.app.engine.JobQueueRepository
import com.mediastudio.app.engine.MediaStorageHelper
import com.mediastudio.app.engine.SegmentCacheManager
import com.mediastudio.app.engine.SettingsRepository
import com.mediastudio.app.engine.StudioSettings
import com.mediastudio.app.model.Clip
import com.mediastudio.app.model.FFmpegPlan
import com.mediastudio.app.model.JobStatus
import com.mediastudio.app.model.MediaInfo
import com.mediastudio.app.model.PresetCatalog
import com.mediastudio.app.model.RenderJob
import com.mediastudio.app.model.StudioPreset
import com.mediastudio.app.model.ThemeMode
import com.mediastudio.app.model.Timeline
import com.mediastudio.app.model.Track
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

data class StudioUiState(
    val settings: StudioSettings = StudioSettings(),
    val selectedMedia: MediaInfo? = null,
    val secondaryMediaPath: String? = null,
    val previewBitmap: Bitmap? = null,
    val scrubPositionSec: Double = 0.0,
    val isRendering: Boolean = false,
    val renderProgress: Float = 0f,
    val renderStepLabel: String = "",
    val statusBanner: String? = null,
    val lastOutputDisplay: String? = null,
    val lastOutputFile: File? = null,
    val jobs: List<RenderJob> = emptyList(),
    val recentOutputs: List<File> = emptyList(),
    val cacheFileCount: Int = 0,
    val cacheBytes: Long = 0L,
    val timeline: Timeline = Timeline(),
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
)

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    private val storage = MediaStorageHelper(application)
    private val executor = FFmpegExecutor()
    private val cloudClient = CloudRemotionClient()
    private val settingsRepo = SettingsRepository(application)
    private val cacheManager = SegmentCacheManager(application)
    private val queueRepo = JobQueueRepository(application)

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            settingsRepo.settingsFlow.collect { s ->
                _uiState.update { it.copy(settings = s) }
            }
        }
        refreshStorageState()
    }

    fun refreshStorageState() {
        viewModelScope.launch(Dispatchers.IO) {
            val (cnt, bytes) = cacheManager.stats()
            val jobs = queueRepo.load()
            val outs = storage.listRecentOutputs()
            _uiState.update {
                it.copy(
                    cacheFileCount = cnt,
                    cacheBytes = bytes,
                    jobs = jobs,
                    recentOutputs = outs,
                )
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepo.setThemeMode(mode) }
    }

    fun cycleLightDark() {
        val next = when (_uiState.value.settings.themeMode) {
            ThemeMode.DARK -> ThemeMode.LIGHT
            ThemeMode.LIGHT -> ThemeMode.DARK
            ThemeMode.SYSTEM -> ThemeMode.DARK
        }
        setThemeMode(next)
    }

    fun setHwAccel(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setHwAccel(enabled) }
    }

    fun saveCloudConfig(repo: String, token: String) {
        viewModelScope.launch {
            settingsRepo.setCloudConfig(repo, token)
            _uiState.update { it.copy(statusBanner = "Cloud settings saved") }
        }
    }

    fun saveWhisperConfig(provider: String, apiKey: String) {
        viewModelScope.launch {
            settingsRepo.setWhisperConfig(provider, apiKey)
            _uiState.update { it.copy(statusBanner = "Whisper settings saved") }
        }
    }

    fun importPrimaryMedia(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(statusBanner = "Importing media...") }
            val file = withContext(Dispatchers.IO) { storage.importUriToCache(uri) }
            val info = executor.probeMedia(file.absolutePath)
            val bmp = withContext(Dispatchers.IO) { storage.extractVideoFrame(file.absolutePath, 0.2) }
            val tl = Timeline(
                name = file.nameWithoutExtension,
                width = if (info.width > 0) info.width else 1080,
                height = if (info.height > 0) info.height else 1920,
                fps = if (info.fps > 0) info.fps else 30.0,
                tracks = listOf(
                    Track(
                        id = "v1",
                        kind = "video",
                        clips = listOf(
                            Clip(
                                id = "c1",
                                source = file.absolutePath,
                                outPoint = info.durationSec.takeIf { it > 0 },
                            )
                        ),
                    )
                ),
            )
            _uiState.update {
                it.copy(
                    selectedMedia = info,
                    previewBitmap = bmp,
                    scrubPositionSec = 0.0,
                    statusBanner = null,
                    timeline = tl,
                    canUndo = false,
                    canRedo = false,
                )
            }
        }
    }

    fun importSecondaryMedia(uri: Uri) {
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) { storage.importUriToCache(uri) }
            _uiState.update {
                it.copy(
                    secondaryMediaPath = file.absolutePath,
                    statusBanner = "Secondary media ready: ${file.name}",
                )
            }
        }
    }

    fun scrubTo(sec: Double) {
        val media = _uiState.value.selectedMedia ?: return
        _uiState.update { it.copy(scrubPositionSec = sec) }
        viewModelScope.launch(Dispatchers.IO) {
            val bmp = storage.extractVideoFrame(media.path, sec)
            if (bmp != null) {
                _uiState.update { it.copy(previewBitmap = bmp) }
            }
        }
    }

    fun makeOutputFile(suffix: String, ext: String? = null): File {
        val src = _uiState.value.selectedMedia?.path ?: "studio"
        return storage.workingOutputFile(src, suffix, ext)
    }

    fun makeOutputDir(name: String): File = storage.workingOutputDir(name)

    fun executePlan(plan: FFmpegPlan) {
        if (_uiState.value.isRendering) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isRendering = true,
                    renderProgress = 0f,
                    renderStepLabel = plan.steps.firstOrNull()?.label ?: "Rendering...",
                    statusBanner = null,
                )
            }
            val result = executor.executePlan(plan) { pct, label ->
                _uiState.update { it.copy(renderProgress = pct, renderStepLabel = label) }
            }
            result.onSuccess { outPath ->
                val outFile = File(outPath)
                val published = withContext(Dispatchers.IO) {
                    if (outFile.isFile) storage.publishToDownloads(outFile) else outPath
                }
                _uiState.update {
                    it.copy(
                        isRendering = false,
                        renderProgress = 1f,
                        lastOutputDisplay = published,
                        lastOutputFile = outFile.takeIf { f -> f.isFile },
                        statusBanner = "Saved to $published",
                    )
                }
                refreshStorageState()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isRendering = false,
                        statusBanner = "Error: ${err.message}",
                    )
                }
            }
        }
    }

    fun cancelActiveRender() {
        executor.cancelAll()
        _uiState.update { it.copy(isRendering = false, statusBanner = "Render cancelled") }
    }

    fun applyPreset(preset: StudioPreset) {
        val media = _uiState.value.selectedMedia
        if (media == null) {
            _uiState.update { it.copy(statusBanner = "Import a video first to apply ${preset.name}") }
            return
        }
        val ext = preset.profile.format
        val out = storage.workingOutputFile(media.path, preset.key, ext)
        val plan = FFmpegCommandBuilder.buildPreset(media.path, out.absolutePath, preset, media.durationSec)
        executePlan(plan)
    }

    fun runAutoSilenceCut(noiseDb: Double = -30.0, minSilence: Double = 0.4) {
        val media = _uiState.value.selectedMedia ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isRendering = true, renderProgress = 0.1f, renderStepLabel = "Detecting silence...") }
            val silences = executor.detectSilences(media.path, noiseDb, minSilence)
            val dur = media.durationSec.coerceAtLeast(1.0)
            val keeps = computeKeepSegments(silences, dur)
            val out = makeOutputFile("jumpcut")
            val plan = FFmpegCommandBuilder.buildRemoveSilence(media.path, out.absolutePath, keeps, media.hasAudio)
            _uiState.update { it.copy(isRendering = false) }
            executePlan(plan)
        }
    }

    fun runSceneSplit(threshold: Double = 10.0) {
        val media = _uiState.value.selectedMedia ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isRendering = true, renderProgress = 0.1f, renderStepLabel = "Detecting scenes...") }
            val times = executor.detectScenes(media.path, threshold)
            val dir = makeOutputDir("scenes")
            val plan = FFmpegCommandBuilder.buildSceneSplit(media.path, dir.absolutePath, times, media.durationSec.coerceAtLeast(1.0))
            _uiState.update { it.copy(isRendering = false) }
            executePlan(plan)
        }
    }

    fun runWhisperCaption(language: String = "") {
        val media = _uiState.value.selectedMedia ?: return
        val s = _uiState.value.settings
        viewModelScope.launch {
            _uiState.update { it.copy(isRendering = true, renderProgress = 0.15f, renderStepLabel = "Extracting audio for Whisper...") }
            val mp3 = makeOutputFile("whisper_tmp", "mp3")
            val extractPlan = FFmpegCommandBuilder.buildExtractAudio(media.path, mp3.absolutePath, "mp3", "64k", media.durationSec)
            val extRes = executor.executePlan(extractPlan) { p, _ ->
                _uiState.update { it.copy(renderProgress = p * 0.4f) }
            }
            if (extRes.isFailure) {
                _uiState.update { it.copy(isRendering = false, statusBanner = "Audio extract failed") }
                return@launch
            }
            _uiState.update { it.copy(renderProgress = 0.6f, renderStepLabel = "Transcribing via ${s.whisperProvider}...") }
            val srtRes = cloudClient.transcribeWhisperApi(mp3, s.whisperProvider, s.whisperApiKey, language)
            mp3.delete()
            srtRes.onSuccess { srt ->
                val srtOut = makeOutputFile("captions", "srt")
                withContext(Dispatchers.IO) { srtOut.writeText(srt) }
                val published = withContext(Dispatchers.IO) { storage.publishToDownloads(srtOut) }
                _uiState.update { it.copy(isRendering = false, renderProgress = 1f, statusBanner = "Captions saved: $published") }
            }.onFailure { err ->
                _uiState.update { it.copy(isRendering = false, statusBanner = "Whisper error: ${err.message}") }
            }
        }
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
            _uiState.update { it.copy(statusBanner = "Dispatching cloud render...") }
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
            res.onSuccess { msg ->
                _uiState.update { it.copy(statusBanner = msg) }
            }.onFailure { err ->
                _uiState.update { it.copy(statusBanner = "Cloud error: ${err.message}") }
            }
        }
    }

    fun enqueuePlan(title: String, plan: FFmpegPlan) {
        val src = _uiState.value.selectedMedia?.path ?: ""
        val now = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        val job = RenderJob(
            id = UUID.randomUUID().toString().take(8),
            title = title,
            inputPath = src,
            outputPath = plan.outputPath,
            commands = plan.steps.map { it.command },
            status = JobStatus.PENDING,
            createdAt = now,
        )
        val updated = _uiState.value.jobs + job
        viewModelScope.launch(Dispatchers.IO) { queueRepo.save(updated) }
        _uiState.update { it.copy(jobs = updated, statusBanner = "Added '$title' to Queue") }
    }

    fun pauseJob(id: String) = updateJobStatus(id, JobStatus.PAUSED)
    fun resumeJob(id: String) = updateJobStatus(id, JobStatus.PENDING)
    fun cancelJob(id: String) = updateJobStatus(id, JobStatus.CANCELLED)

    private fun updateJobStatus(id: String, status: JobStatus) {
        viewModelScope.launch(Dispatchers.IO) {
            val updated = queueRepo.updateStatus(id, status)
            _uiState.update { it.copy(jobs = updated) }
        }
    }

    fun runPendingQueue() {
        val pending = _uiState.value.jobs.firstOrNull { it.status == JobStatus.PENDING } ?: return
        viewModelScope.launch {
            updateJobStatus(pending.id, JobStatus.RUNNING)
            val steps = pending.commands.map { com.mediastudio.app.model.FFmpegStep(pending.title, it, null, pending.outputPath) }
            val plan = FFmpegPlan(steps, pending.outputPath)
            val res = executor.executePlan(plan) { p, lbl ->
                _uiState.update { it.copy(isRendering = true, renderProgress = p, renderStepLabel = lbl) }
            }
            _uiState.update { it.copy(isRendering = false) }
            res.onSuccess {
                val f = File(pending.outputPath)
                if (f.isFile) withContext(Dispatchers.IO) { storage.publishToDownloads(f) }
                updateJobStatus(pending.id, JobStatus.COMPLETED)
                refreshStorageState()
                runPendingQueue()
            }.onFailure { err ->
                viewModelScope.launch(Dispatchers.IO) {
                    val updated = queueRepo.updateStatus(pending.id, JobStatus.FAILED, err.message)
                    _uiState.update { it.copy(jobs = updated) }
                }
            }
        }
    }

    fun clearSegmentCache() {
        viewModelScope.launch(Dispatchers.IO) {
            val n = cacheManager.clear()
            _uiState.update { it.copy(statusBanner = "Cleared $n cached segment(s)") }
            refreshStorageState()
        }
    }

    fun timelineSnapshotAndUpdate(block: (Timeline) -> Timeline) {
        val cur = _uiState.value.timeline
        cur.snapshot()
        val next = block(cur)
        _uiState.update { it.copy(timeline = next, canUndo = cur.canUndo(), canRedo = cur.canRedo()) }
    }

    fun timelineUndo() {
        val cur = _uiState.value.timeline
        val prev = cur.undo() ?: return
        _uiState.update { it.copy(timeline = prev, canUndo = prev.canUndo(), canRedo = prev.canRedo()) }
    }

    fun timelineRedo() {
        val cur = _uiState.value.timeline
        val nxt = cur.redo() ?: return
        _uiState.update { it.copy(timeline = nxt, canUndo = nxt.canUndo(), canRedo = nxt.canRedo()) }
    }

    fun clearBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    private fun computeKeepSegments(silences: List<Pair<Double, Double>>, total: Double): List<Pair<Double, Double>> {
        if (silences.isEmpty()) return listOf(0.0 to total)
        val sorted = silences.sortedBy { it.first }
        val keeps = mutableListOf<Pair<Double, Double>>()
        var cursor = 0.0
        for ((s, e) in sorted) {
            val ks = maxOf(0.0, cursor - 0.08)
            val ke = minOf(total, s + 0.08)
            if (ke - ks >= 0.15) keeps += ks to ke
            cursor = maxOf(cursor, e)
        }
        if (total - cursor >= 0.15) keeps += maxOf(0.0, cursor - 0.08) to total
        return if (keeps.isEmpty()) listOf(0.0 to total) else keeps
    }
}
