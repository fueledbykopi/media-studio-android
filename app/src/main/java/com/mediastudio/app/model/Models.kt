package com.mediastudio.app.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
}

@Serializable
data class MediaInfo(
    val path: String,
    val displayName: String = "",
    val durationSec: Double = 0.0,
    val width: Int = 0,
    val height: Int = 0,
    val fps: Double = 30.0,
    val videoCodec: String = "",
    val audioCodec: String = "",
    val hasVideo: Boolean = true,
    val hasAudio: Boolean = true,
    val bitrateKbps: Int = 0,
    val sizeBytes: Long = 0L,
    val pixFmt: String = "",
    val colorSpace: String = "",
    val rotation: Int = 0,
    val waveformPeaks: List<Float> = emptyList(),
)

@Serializable
data class Keyframe(
    val time: Double,
    val value: Double,
    val easing: String = "ease-in-out",
)

@Serializable
data class Clip(
    val id: String,
    val source: String,
    val kind: String = "video",
    val inPoint: Double = 0.0,
    val outPoint: Double? = null,
    val timelineStart: Double = 0.0,
    val speed: Double = 1.0,
    val volume: Double = 1.0,
    val muted: Boolean = false,
    val opacity: Double = 1.0,
    val transform: Map<String, String> = emptyMap(),
    val keyframes: Map<String, List<Keyframe>> = emptyMap(),
)

@Serializable
data class Track(
    val id: String,
    val kind: String = "video",
    val clips: List<Clip> = emptyList(),
    val muted: Boolean = false,
    val locked: Boolean = false,
    val zIndex: Int = 0,
)

@Serializable
data class ExportProfile(
    val format: String = "mp4",
    val width: Int? = null,
    val height: Int? = null,
    val aspectRatio: String? = null,
    val fitMode: String = "crop",
    val fps: Double? = null,
    val crf: Int? = 20,
    val targetSizeMb: Double? = null,
    val audioBitrate: String = "128k",
    val presetName: String? = null,
    val videoFilters: List<String> = emptyList(),
)

@Serializable
data class Timeline(
    val schemaVersion: String = "4.0",
    val name: String = "studio_project",
    val width: Int = 1080,
    val height: Int = 1920,
    val fps: Double = 30.0,
    val theme: String = "editorial_glass",
    val tracks: List<Track> = emptyList(),
    val export: ExportProfile = ExportProfile(),
) {
    @Transient
    private val undoStack = ArrayDeque<String>()
    @Transient
    private val redoStack = ArrayDeque<String>()

    fun snapshot() {
        undoStack.addLast(prettyJson.encodeToString(this))
        redoStack.clear()
    }

    fun withSnapshot(update: (Timeline) -> Timeline): Timeline {
        val next = update(this)
        next.undoStack.addAll(this.undoStack)
        next.undoStack.addLast(prettyJson.encodeToString(this))
        next.redoStack.clear()
        return next
    }

    fun canUndo(): Boolean = undoStack.isNotEmpty()
    fun canRedo(): Boolean = redoStack.isNotEmpty()

    fun undo(): Timeline? {
        if (undoStack.isEmpty()) return null
        redoStack.addLast(prettyJson.encodeToString(this))
        val prev = prettyJson.decodeFromString<Timeline>(undoStack.removeLast())
        prev.undoStack.addAll(this.undoStack)
        prev.redoStack.addAll(this.redoStack)
        return prev
    }

    fun redo(): Timeline? {
        if (redoStack.isEmpty()) return null
        undoStack.addLast(prettyJson.encodeToString(this))
        val nxt = prettyJson.decodeFromString<Timeline>(redoStack.removeLast())
        nxt.undoStack.addAll(this.undoStack)
        nxt.redoStack.addAll(this.redoStack)
        return nxt
    }

    fun toJson(): String = prettyJson.encodeToString(this)

    companion object {
        val prettyJson = Json {
            prettyPrint = true
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        fun fromJson(raw: String): Timeline = prettyJson.decodeFromString(raw)
    }
}

enum class JobStatus {
    PENDING,
    RUNNING,
    PAUSED,
    COMPLETED,
    FAILED,
    CANCELLED,
}

@Serializable
data class RenderJob(
    val id: String,
    val title: String,
    val inputPath: String,
    val outputPath: String,
    val commands: List<String>,
    val status: JobStatus = JobStatus.PENDING,
    val createdAt: String = "",
    val errorMessage: String? = null,
)

data class FFmpegStep(
    val label: String,
    val command: String,
    val expectedDurationSec: Double? = null,
    val outputPath: String? = null,
)

data class FFmpegPlan(
    val steps: List<FFmpegStep>,
    val outputPath: String,
    val summary: Map<String, String> = emptyMap(),
)

enum class ToolCategory(val title: String) {
    EDIT("Edit"),
    AUDIO("Audio"),
    VISUAL("Visual"),
    AI_CREATOR("AI & Creator"),
    NLE_POWER("NLE & Power"),
}

enum class ToolId(
    val title: String,
    val subtitle: String,
    val category: ToolCategory,
    val moduleNumber: Int,
) {
    // Module 1
    TRIM("Trim & Cut", "Cut video by start and end timestamps", ToolCategory.EDIT, 1),
    MERGE("Merge Clips", "Concatenate two videos seamlessly", ToolCategory.EDIT, 1),
    RESIZE_RATIO("Crop & Aspect Ratio", "9:16, 16:9, 1:1 with crop, pad, or blur BG", ToolCategory.EDIT, 1),
    SPEED("Speed Control", "Timelapse or slow-mo with pitch preservation", ToolCategory.EDIT, 1),
    TRANSFORM("Rotate & Flip", "Rotate 90/180/270 or mirror flip", ToolCategory.EDIT, 1),

    // Module 2
    EXTRACT_AUDIO("Extract Audio", "Save audio track as MP3, WAV, or AAC", ToolCategory.AUDIO, 2),
    MUTE_AUDIO("Mute Video", "Strip audio track cleanly without re-encode", ToolCategory.AUDIO, 2),
    VOLUME_FADE("Volume & Fade", "Boost volume and add fade-in/fade-out", ToolCategory.AUDIO, 2),
    BGM_MIX("BGM Mixer", "Mix or replace background music track", ToolCategory.AUDIO, 2),

    // Module 3
    WATERMARK("Image Watermark", "Overlay brand logo with scale & opacity", ToolCategory.VISUAL, 3),
    SUBTITLE_BURN("Burn Subtitles", "Hardcode .srt or .ass subtitles", ToolCategory.VISUAL, 3),
    VISUAL_FILTERS("Color & Blur", "Brightness, contrast, saturation, B&W, blur", ToolCategory.VISUAL, 3),
    THUMBNAIL("Auto Thumbnail", "Extract sharp JPEG frame or auto-best shot", ToolCategory.VISUAL, 3),

    // Module 4
    CONVERT("Format Converter", "Export MP4, MKV, WebM, or 2-pass GIF", ToolCategory.EDIT, 4),
    COMPRESS("Smart Compress", "Hit exact MB target (2-pass) or CRF", ToolCategory.EDIT, 4),

    // Module 6
    SILENCE_CUT("Auto-Silence Cut", "Detect silence and jump-cut dead air", ToolCategory.AI_CREATOR, 6),
    WHISPER_CAPTION("AI Captions (Whisper)", "Transcribe speech via Groq/OpenAI to SRT/ASS", ToolCategory.AI_CREATOR, 6),
    SCENE_SPLIT("Scene Auto-Split", "Detect scene cuts and split into clips", ToolCategory.AI_CREATOR, 6),
    SMART_REFRAME("Smart Reframe 9:16", "Subject-centered vertical crop", ToolCategory.AI_CREATOR, 6),

    // Module 7
    TRANSITIONS("Xfade Transitions", "Merge 2 clips with wipe, fade, or slide", ToolCategory.VISUAL, 7),
    SPLIT_SCREEN("Split Screen", "Side-by-side or stacked 2-up video", ToolCategory.VISUAL, 7),
    PIP("Picture-in-Picture", "Floating overlay window with border", ToolCategory.VISUAL, 7),
    LUT_3D("3D LUT (.cube)", "Apply film .cube LUT with intensity", ToolCategory.VISUAL, 7),
    CHROMAKEY("Chroma Key", "Green/blue screen composite over background", ToolCategory.VISUAL, 7),
    STABILIZE("Video Stabilizer", "2-pass vidstab shake removal", ToolCategory.VISUAL, 7),
    KEN_BURNS("Ken Burns Photo", "Animated pan & zoom photo motion", ToolCategory.VISUAL, 7),

    // Module 8
    LOUDNORM("Loudnorm -14 LUFS", "Broadcast EBU R128 loudness standard", ToolCategory.AUDIO, 8),
    DENOISE("Audio Denoise", "FFT background noise & hiss cleanup", ToolCategory.AUDIO, 8),
    AUTO_DUCK("Auto-Duck BGM", "Sidechain-lower music when voice speaks", ToolCategory.AUDIO, 8),
    VISUALIZER("Audio Visualizer", "Render waveform or spectrum video", ToolCategory.AUDIO, 8),

    // Module 9
    METADATA("Metadata & Chapters", "Embed title, artist, and chapter tags", ToolCategory.NLE_POWER, 9),
    STRIP_META("Strip EXIF / GPS", "Remove private device & location metadata", ToolCategory.NLE_POWER, 9),
    REVERSE("Reverse Video", "Play video and audio backwards", ToolCategory.VISUAL, 9),
    BOOMERANG("Boomerang Loop", "Seamless forward + reverse loop", ToolCategory.VISUAL, 9),
    STREAM_PACKAGE("HLS / DASH Stream", "Package .m3u8 + .ts or .mpd segments", ToolCategory.NLE_POWER, 9),

    // Module 10–15
    KINETIC_SUB("Kinetic Subtitles", "Word-by-word pop-up TikTok/Reels captions", ToolCategory.AI_CREATOR, 13),
    PROCEDURAL_HUD("Procedural HUD", "Progress bar, countdown timer, lower-third", ToolCategory.VISUAL, 13),
    MASS_RENDER("Mass Render (CSV/JSON)", "Generate N variations from 1 template", ToolCategory.NLE_POWER, 13),
    VIRAL_CLIPPER("AI Viral Clipper", "Extract high-energy 9:16 highlight clips", ToolCategory.AI_CREATOR, 14),
    SAFE_ZONE("Safe-Zone Guide", "Preview TikTok, Reels, or Shorts UI bounds", ToolCategory.AI_CREATOR, 14),
    EXPORT_MATRIX("Export Matrix", "Export 16:9, 9:16, and 1:1 in one tap", ToolCategory.AI_CREATOR, 14),
    NLE_MULTITRACK("Multi-Track NLE & Proxy", "Keyframe overlay + proxy + undo/redo", ToolCategory.NLE_POWER, 11),
    RAW_FFMPEG("Raw FFmpeg", "Run custom FFmpeg command directly", ToolCategory.NLE_POWER, 10),
    SSH_OFFLOAD("SSH Cloud Offload", "Generate SSH/SCP render script for PC", ToolCategory.NLE_POWER, 15),
}
