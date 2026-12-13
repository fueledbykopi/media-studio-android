package com.mediastudio.app.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

@Serializable
data class VideoClipItem(
    val id: String = UUID.randomUUID().toString().take(8),
    val sourcePath: String,
    val displayName: String,
    val durationSec: Double,
    val trimStartSec: Double = 0.0,
    val trimEndSec: Double = durationSec,
    val speed: Double = 1.0,
    val keepPitch: Boolean = true,
    val volume: Double = 1.0,
    val muted: Boolean = false,
    val rotateDeg: Int = 0,
    val hflip: Boolean = false,
    val vflip: Boolean = false,
    val reversed: Boolean = false,
    val boomerang: Boolean = false,
    val stabilize: Boolean = false,
    val transitionOut: String = "none", // none, fade, dissolve, wipeleft, slideleft, circleopen, zoomin
    val transitionDurSec: Double = 0.5,
) {
    val effectiveDurationSec: Double
        get() {
            val base = ((trimEndSec - trimStartSec).coerceAtLeast(0.1)) / speed.coerceIn(0.1, 10.0)
            return if (boomerang) base * 2.0 else base
        }
}

@Serializable
data class OverlayItem(
    val id: String = UUID.randomUUID().toString().take(8),
    val sourcePath: String,
    val displayName: String,
    val isImage: Boolean = true,
    val startSec: Double = 0.0,
    val endSec: Double = 5.0,
    val xNorm: Double = 0.5,
    val yNorm: Double = 0.5,
    val scale: Double = 0.28,
    val opacity: Double = 1.0,
    val chromaKeyEnabled: Boolean = false,
    val chromaColor: String = "0x00FF00",
    val chromaSimilarity: Double = 0.25,
    val keyframesX: List<Keyframe> = emptyList(),
    val keyframesY: List<Keyframe> = emptyList(),
)

@Serializable
data class TextLayerItem(
    val id: String = UUID.randomUUID().toString().take(8),
    val text: String,
    val stylePreset: String = "capcut_pop", // capcut_pop, hormozi_bold, vox_highlight, editorial_glass, neon_glow, lower_third, countdown, progress_bar
    val startSec: Double = 0.0,
    val endSec: Double = 3.0,
    val yNorm: Double = 0.72,
    val fontSize: Int = 42,
    val colorHex: String = "#FFFFFF",
    val bgHex: String = "#000000",
    val highlightSweep: Boolean = false,
)

@Serializable
data class AudioLayerItem(
    val id: String = UUID.randomUUID().toString().take(8),
    val sourcePath: String,
    val displayName: String,
    val startSec: Double = 0.0,
    val volume: Double = 0.65,
    val fadeInSec: Double = 0.0,
    val fadeOutSec: Double = 0.0,
    val autoDuck: Boolean = false,
    val voiceEffect: String = "none", // none, deep, chipmunk, robot, echo, radio
    val isVoiceover: Boolean = false,
)

@Serializable
data class ColorAdjustments(
    val exposure: Double = 0.0,       // -0.5 .. 0.5
    val contrast: Double = 1.0,       // 0.5 .. 1.8
    val saturation: Double = 1.0,     // 0.0 .. 2.0
    val temperature: Double = 0.0,    // -1.0 .. 1.0
    val sharpen: Double = 0.0,        // 0.0 .. 1.5
    val vignette: Double = 0.0,       // 0.0 .. 1.0
    val blur: Double = 0.0,           // 0.0 .. 10.0
    val grayscale: Boolean = false,
    val lutPath: String? = null,
    val lutIntensity: Double = 1.0,
    val presetKey: String? = null,
)

@Serializable
data class VideoFxItem(
    val id: String = UUID.randomUUID().toString().take(8),
    val fxType: String, // vhs_retro, film_grain, glow_bloom, chromatic_glitch, zoom_pulse, ken_burns
    val intensity: Double = 0.6,
    val startSec: Double = 0.0,
    val endSec: Double = 5.0,
)

@Serializable
data class ExportSettings(
    val resolution: String = "1080p", // 720p, 1080p, 2k, 4k
    val fps: Int = 30,                // 24, 30, 60
    val format: String = "mp4",       // mp4, hevc, webm, gif, mp3
    val qualityCrf: Int = 19,         // 16=Master, 19=High, 23=Standard
    val targetSizeMb: Double? = null,
    val multiRatioMatrix: Boolean = false,
    val stripMetadata: Boolean = false,
    val loudnormEnabled: Boolean = false,
    val denoiseStrength: String = "off", // off, light, medium, strong
)

@Serializable
data class EditorProject(
    val id: String = UUID.randomUUID().toString().take(8),
    val name: String = "Untitled Edit",
    val aspectRatio: String = "9:16", // 9:16, 16:9, 1:1, 4:5, 21:9
    val fitMode: String = "blur_bg",  // crop, pad, blur_bg
    val videoClips: List<VideoClipItem> = emptyList(),
    val overlays: List<OverlayItem> = emptyList(),
    val textLayers: List<TextLayerItem> = emptyList(),
    val audioLayers: List<AudioLayerItem> = emptyList(),
    val colorAdjust: ColorAdjustments = ColorAdjustments(),
    val effects: List<VideoFxItem> = emptyList(),
    val exportSettings: ExportSettings = ExportSettings(),
    val updatedAt: String = "",
) {
    @Transient
    private val undoStack = ArrayDeque<String>()

    @Transient
    private val redoStack = ArrayDeque<String>()

    val totalDurationSec: Double
        get() {
            if (videoClips.isEmpty()) return 0.0
            var total = 0.0
            videoClips.forEachIndexed { idx, clip ->
                total += clip.effectiveDurationSec
                if (idx < videoClips.lastIndex && clip.transitionOut != "none") {
                    total -= clip.transitionDurSec.coerceAtMost(clip.effectiveDurationSec * 0.4)
                }
            }
            return total.coerceAtLeast(0.1)
        }

    fun canUndo(): Boolean = undoStack.isNotEmpty()
    fun canRedo(): Boolean = redoStack.isNotEmpty()

    fun withSnapshot(update: (EditorProject) -> EditorProject): EditorProject {
        val next = update(this)
        next.undoStack.addAll(this.undoStack)
        if (next.undoStack.size >= 25) next.undoStack.removeFirst()
        next.undoStack.addLast(jsonCodec.encodeToString(this))
        next.redoStack.clear()
        return next
    }

    fun undo(): EditorProject? {
        if (undoStack.isEmpty()) return null
        val prev = jsonCodec.decodeFromString<EditorProject>(undoStack.removeLast())
        prev.undoStack.addAll(this.undoStack)
        prev.redoStack.addAll(this.redoStack)
        prev.redoStack.addLast(jsonCodec.encodeToString(this))
        return prev
    }

    fun redo(): EditorProject? {
        if (redoStack.isEmpty()) return null
        val nxt = jsonCodec.decodeFromString<EditorProject>(redoStack.removeLast())
        nxt.undoStack.addAll(this.undoStack)
        nxt.undoStack.addLast(jsonCodec.encodeToString(this))
        nxt.redoStack.addAll(this.redoStack)
        return nxt
    }

    fun toJson(): String = jsonCodec.encodeToString(this)

    companion object {
        val jsonCodec = Json {
            prettyPrint = true
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        fun fromJson(raw: String): EditorProject = jsonCodec.decodeFromString(raw)
    }
}

@Serializable
data class IdeaNote(
    val id: String = UUID.randomUUID().toString().take(8),
    val title: String,
    val body: String,
    val tag: String = "Hook",
    val updatedAt: String = "",
)

enum class EditorDockTab(val label: String) {
    EDIT("Edit"),
    AUDIO("Audio"),
    TEXT("Text"),
    OVERLAY("Overlay"),
    EFFECTS("Effects"),
    FILTERS("Filters"),
    FORMAT("Format"),
    AI_PRO("AI Pro"),
}
