package com.mediastudio.app.engine

import com.mediastudio.app.model.FFmpegPlan
import com.mediastudio.app.model.FFmpegStep
import com.mediastudio.app.model.Keyframe
import com.mediastudio.app.model.PresetCatalog
import com.mediastudio.app.model.StudioPreset
import com.mediastudio.app.model.Timeline
import java.io.File
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure JVM FFmpeg command-plan builder covering all 15 Media Studio modules.
 * No Android framework imports so every builder is 100% unit-testable.
 */
object FFmpegCommandBuilder {

    private val ratioMap = mapOf(
        "9:16" to (1080 to 1920),
        "16:9" to (1920 to 1080),
        "1:1" to (1080 to 1080),
        "4:5" to (1080 to 1350),
        "21:9" to (1920 to 820),
    )

    fun q(path: String): String = "\"${path.replace("\"", "\\\"")}\""

    fun escapeFilterPath(path: String): String = path
        .replace("\\", "\\\\")
        .replace(":", "\\:")
        .replace("'", "\\'")
        .replace(",", "\\,")
        .replace(";", "\\;")
        .replace("[", "\\[")
        .replace("]", "\\]")

    fun parseTimestamp(raw: String): Double {
        val s = raw.trim()
        if (s.isEmpty()) return 0.0
        if (!s.contains(":")) return max(0.0, s.toDoubleOrNull() ?: 0.0)
        val parts = s.split(":")
        return when (parts.size) {
            2 -> max(0.0, (parts[0].toIntOrNull() ?: 0) * 60.0 + (parts[1].toDoubleOrNull() ?: 0.0))
            3 -> max(
                0.0,
                (parts[0].toIntOrNull() ?: 0) * 3600.0 +
                    (parts[1].toIntOrNull() ?: 0) * 60.0 +
                    (parts[2].toDoubleOrNull() ?: 0.0),
            )
            else -> 0.0
        }
    }

    fun buildAtempoChain(speed: Double): List<String> {
        if (speed <= 0.0 || kotlin.math.abs(speed - 1.0) < 1e-4) return emptyList()
        val nodes = mutableListOf<String>()
        var rem = speed
        while (rem >= 2.0 - 1e-4) {
            nodes += "atempo=2.0"
            rem /= 2.0
        }
        while (rem <= 0.5 + 1e-4) {
            nodes += "atempo=0.5"
            rem /= 0.5
        }
        if (kotlin.math.abs(rem - 1.0) >= 1e-4) {
            nodes += String.format(Locale.US, "atempo=%.4f", rem)
        }
        return nodes
    }

    fun computeTargetBitrates(
        targetMb: Double,
        durationSec: Double,
        audioKbps: Int = 96,
        safetyMargin: Double = 0.94,
    ): Pair<Int, Int> {
        val dur = max(0.5, durationSec)
        val totalBits = targetMb * 8.0 * 1024.0 * 1024.0 * safetyMargin
        val totalKbps = totalBits / dur / 1000.0
        var finalAudio = max(0, audioKbps)
        if (totalKbps - finalAudio < 100 && finalAudio > 64) {
            finalAudio = 64
        }
        val videoKbps = max(100, (totalKbps - finalAudio).roundToInt())
        return videoKbps to finalAudio
    }

    fun compileKeyframeExpr(keyframes: List<Keyframe>, defaultVal: Double = 0.0): String {
        if (keyframes.isEmpty()) return String.format(Locale.US, "%.3f", defaultVal)
        val ordered = keyframes.sortedBy { it.time }
        if (ordered.size == 1) return String.format(Locale.US, "%.3f", ordered.first().value)

        var expr = String.format(Locale.US, "%.3f", ordered.last().value)
        for (idx in ordered.size - 2 downTo 0) {
            val k0 = ordered[idx]
            val k1 = ordered[idx + 1]
            val span = max(0.001, k1.time - k0.time)
            val u = String.format(Locale.US, "((t-%.3f)/%.3f)", k0.time, span)
            val eased = when (k0.easing) {
                "linear" -> u
                "ease-in" -> "pow($u,3)"
                "ease-out" -> "(1-pow(1-$u,3))"
                "spring" -> "(1-exp(-6*$u)*cos(7.854*$u))"
                "bounce" -> "(1-abs(cos(9.42*$u))*exp(-4*$u))"
                else -> "(3*pow($u,2)-2*pow($u,3))"
            }
            val seg = String.format(Locale.US, "(%.3f+(%.3f)*%s)", k0.value, k1.value - k0.value, eased)
            expr = String.format(Locale.US, "if(between(t,%.3f,%.3f),%s,%s)", k0.time, k1.time, seg, expr)
        }
        return String.format(Locale.US, "if(lt(t,%.3f),%.3f,%s)", ordered.first().time, ordered.first().value, expr)
    }

    private fun even(n: Int): Int {
        val v = max(16, n)
        return v - (v % 2)
    }

    private fun encArgs(crf: Int = 20): String =
        "-c:v libx264 -preset veryfast -crf $crf -pix_fmt yuv420p"

    // --- Module 1: Basic Editing ---

    fun buildTrim(
        input: String,
        output: String,
        startSec: Double?,
        endSec: Double?,
        copyCodec: Boolean = false,
    ): FFmpegPlan {
        val ss = startSec?.let { String.format(Locale.US, "-ss %.3f ", it) } ?: ""
        val to = endSec?.let { String.format(Locale.US, "-to %.3f ", it) } ?: ""
        val codec = if (copyCodec) "-c:v copy -c:a copy" else "${encArgs(20)} -c:a aac -b:a 128k"
        val cmd = "-y $ss$to-i ${q(input)} $codec -movflags +faststart ${q(output)}"
        val dur = if (endSec != null) max(0.1, endSec - (startSec ?: 0.0)) else null
        return FFmpegPlan(listOf(FFmpegStep("Trim / Cut", cmd, dur, output)), output)
    }

    fun buildMerge(
        inputA: String,
        inputB: String,
        output: String,
        width: Int = 1080,
        height: Int = 1920,
        fps: Double = 30.0,
    ): FFmpegPlan {
        val w = even(width)
        val h = even(height)
        val fc = "[0:v]scale=$w:$h:force_original_aspect_ratio=decrease,pad=$w:$h:(ow-iw)/2:(oh-ih)/2:black,setsar=1,fps=${fps.toInt()}[v0];" +
            "[1:v]scale=$w:$h:force_original_aspect_ratio=decrease,pad=$w:$h:(ow-iw)/2:(oh-ih)/2:black,setsar=1,fps=${fps.toInt()}[v1];" +
            "[0:a]aresample=async=1[a0];[1:a]aresample=async=1[a1];" +
            "[v0][a0][v1][a1]concat=n=2:v=1:a=1[vout][aout]"
        val cmd = "-y -i ${q(inputA)} -i ${q(inputB)} -filter_complex ${q(fc)} -map \"[vout]\" -map \"[aout]\" ${encArgs(20)} -c:a aac -b:a 128k -movflags +faststart ${q(output)}"
        return FFmpegPlan(listOf(FFmpegStep("Merge Clips", cmd, null, output)), output)
    }

    fun buildCropResize(
        input: String,
        output: String,
        aspectRatio: String = "9:16",
        fitMode: String = "blur_bg",
        cropRect: String? = null,
        extraVideoFilters: List<String> = emptyList(),
        fps: Double? = null,
        crf: Int = 20,
        durationSec: Double? = null,
    ): FFmpegPlan {
        val dims = ratioMap[aspectRatio] ?: (1080 to 1920)
        val w = even(dims.first)
        val h = even(dims.second)
        val gradeSuffix = if (extraVideoFilters.isNotEmpty()) "," + extraVideoFilters.joinToString(",") else ""
        val fpsArg = fps?.let { " -r ${it.toInt()}" } ?: ""

        val cmd = if (!cropRect.isNullOrBlank()) {
            "-y -i ${q(input)} -vf ${q("crop=$cropRect,setsar=1$gradeSuffix")} ${encArgs(crf)}$fpsArg -c:a copy -movflags +faststart ${q(output)}"
        } else if (aspectRatio == "original") {
            val vf = if (extraVideoFilters.isNotEmpty()) "-vf ${q(extraVideoFilters.joinToString(","))}" else ""
            "-y -i ${q(input)} $vf ${encArgs(crf)}$fpsArg -c:a copy -movflags +faststart ${q(output)}"
        } else when (fitMode) {
            "blur_bg" -> {
                val fc = "[0:v]split[fg][bg];" +
                    "[bg]scale=$w:$h:force_original_aspect_ratio=increase,crop=$w:$h,gblur=sigma=22,eq=brightness=-0.12[bgb];" +
                    "[fg]scale=$w:$h:force_original_aspect_ratio=decrease[fgf];" +
                    "[bgb][fgf]overlay=(W-w)/2:(H-h)/2,setsar=1$gradeSuffix[vout]"
                "-y -i ${q(input)} -filter_complex ${q(fc)} -map \"[vout]\" -map \"0:a?\" ${encArgs(crf)}$fpsArg -c:a copy -movflags +faststart ${q(output)}"
            }
            "pad" -> {
                val vf = "scale=$w:$h:force_original_aspect_ratio=decrease,pad=$w:$h:(ow-iw)/2:(oh-ih)/2:black,setsar=1$gradeSuffix"
                "-y -i ${q(input)} -vf ${q(vf)} ${encArgs(crf)}$fpsArg -c:a copy -movflags +faststart ${q(output)}"
            }
            else -> {
                val vf = "scale=$w:$h:force_original_aspect_ratio=increase,crop=$w:$h,setsar=1$gradeSuffix"
                "-y -i ${q(input)} -vf ${q(vf)} ${encArgs(crf)}$fpsArg -c:a copy -movflags +faststart ${q(output)}"
            }
        }
        return FFmpegPlan(listOf(FFmpegStep("Resize ($aspectRatio $fitMode)", cmd, durationSec, output)), output)
    }

    fun buildSpeed(
        input: String,
        output: String,
        factor: Double,
        keepPitch: Boolean = true,
        durationSec: Double? = null,
    ): FFmpegPlan {
        val safeFactor = max(0.1, min(10.0, factor))
        val vf = String.format(Locale.US, "setpts=%.6f*PTS", 1.0 / safeFactor)
        val af = if (keepPitch) {
            val chain = buildAtempoChain(safeFactor)
            if (chain.isEmpty()) "anull" else chain.joinToString(",")
        } else {
            String.format(Locale.US, "asetrate=48000*%.4f,aresample=48000", safeFactor)
        }
        val cmd = "-y -i ${q(input)} -vf ${q(vf)} -af ${q(af)} ${encArgs(20)} -c:a aac -b:a 128k -movflags +faststart ${q(output)}"
        return FFmpegPlan(listOf(FFmpegStep("Speed ${safeFactor}x", cmd, durationSec?.div(safeFactor), output)), output)
    }

    fun buildTransform(
        input: String,
        output: String,
        rotateDeg: Int = 0,
        hflip: Boolean = false,
        vflip: Boolean = false,
        durationSec: Double? = null,
    ): FFmpegPlan {
        val parts = mutableListOf<String>()
        when (rotateDeg % 360) {
            90 -> parts += "transpose=1"
            180 -> {
                parts += "transpose=2"
                parts += "transpose=2"
            }
            270 -> parts += "transpose=2"
        }
        if (hflip) parts += "hflip"
        if (vflip) parts += "vflip"
        val vf = if (parts.isEmpty()) "null" else parts.joinToString(",")
        val cmd = "-y -i ${q(input)} -vf ${q(vf)} ${encArgs(20)} -c:a copy -movflags +faststart ${q(output)}"
        return FFmpegPlan(listOf(FFmpegStep("Rotate / Flip", cmd, durationSec, output)), output)
    }

    // --- Module 2: Audio Management ---

    fun buildExtractAudio(input: String, output: String, format: String = "mp3", bitrate: String = "192k", durationSec: Double? = null): FFmpegPlan {
        val ac = when (format.lowercase()) {
            "wav" -> "-c:a pcm_s16le"
            "aac", "m4a" -> "-c:a aac -b:a $bitrate"
            else -> "-c:a libmp3lame -b:a $bitrate"
        }
        val cmd = "-y -i ${q(input)} -vn $ac ${q(output)}"
        return FFmpegPlan(listOf(FFmpegStep("Extract ${format.uppercase()}", cmd, durationSec, output)), output)
    }

    fun buildMute(input: String, output: String, durationSec: Double? = null): FFmpegPlan {
        val cmd = "-y -i ${q(input)} -c:v copy -an -movflags +faststart ${q(output)}"
        return FFmpegPlan(listOf(FFmpegStep("Mute Audio", cmd, durationSec, output)), output)
    }

    fun buildAudioVolumeFade(
        input: String,
        output: String,
        level: Double = 1.0,
        fadeIn: Double = 0.0,
        fadeOut: Double = 0.0,
        durationSec: Double? = null,
    ): FFmpegPlan {
        val af = mutableListOf(String.format(Locale.US, "volume=%.3f", level))
        if (fadeIn > 0.0) af += String.format(Locale.US, "afade=t=in:st=0:d=%.3f", fadeIn)
        if (fadeOut > 0.0) {
            val st = max(0.0, (durationSec ?: 5.0) - fadeOut)
            af += String.format(Locale.US, "afade=t=out:st=%.3f:d=%.3f", st, fadeOut)
        }
        val cmd = "-y -i ${q(input)} -c:v copy -af ${q(af.joinToString(","))} -c:a aac -b:a 128k -movflags +faststart ${q(output)}"
        return FFmpegPlan(listOf(FFmpegStep("Volume & Fade", cmd, durationSec, output)), output)
    }

    fun buildBgmMix(
        input: String,
        bgmPath: String,
        output: String,
        replace: Boolean = false,
        bgmVolume: Double = 0.25,
        origVolume: Double = 1.0,
        durationSec: Double? = null,
    ): FFmpegPlan {
        val fc = if (replace) {
            String.format(Locale.US, "[1:a]volume=%.3f[aout]", bgmVolume)
        } else {
            String.format(Locale.US, "[0:a]volume=%.3f[orig];[1:a]volume=%.3f[bgm];[orig][bgm]amix=inputs=2:duration=first:dropout_transition=2[aout]", origVolume, bgmVolume)
        }
        val cmd = "-y -i ${q(input)} -stream_loop -1 -i ${q(bgmPath)} -filter_complex ${q(fc)} -map \"0:v:0\" -map \"[aout]\" -c:v copy -c:a aac -b:a 128k -shortest -movflags +faststart ${q(output)}"
        return FFmpegPlan(listOf(FFmpegStep("BGM Mixer", cmd, durationSec, output)), output)
    }

    // --- Module 3: Visual, Text & Overlay ---

    fun buildWatermark(
        input: String,
        imagePath: String,
        output: String,
        position: String = "bottom-right",
        scale: Double = 0.18,
        opacity: Double = 0.85,
        margin: Int = 24,
        durationSec: Double? = null,
    ): FFmpegPlan {
        val (ox, oy) = when (position) {
            "top-left" -> "$margin" to "$margin"
            "top-right" -> "W-w-$margin" to "$margin"
            "bottom-left" -> "$margin" to "H-h-$margin"
            "center" -> "(W-w)/2" to "(H-h)/2"
            else -> "W-w-$margin" to "H-h-$margin"
        }
        val fc = String.format(
            Locale.US,
            "[1:v][0:v]scale2ref=w=main_w*%.3f:h=-1[wm][base];[wm]format=rgba,colorchannelmixer=aa=%.2f[wma];[base][wma]overlay=%s:%s[vout]",
            scale,
            opacity,
            ox,
            oy,
        )
        val cmd = "-y -i ${q(input)} -i ${q(imagePath)} -filter_complex ${q(fc)} -map \"[vout]\" -map \"0:a?\" ${encArgs(20)} -c:a copy -movflags +faststart ${q(output)}"
        return FFmpegPlan(listOf(FFmpegStep("Watermark Overlay", cmd, durationSec, output)), output)
    }

    fun buildSubtitleBurn(input: String, subPath: String, output: String, fontSize: Int = 24, durationSec: Double? = null): FFmpegPlan {
        val esc = escapeFilterPath(subPath)
        val vf = if (subPath.lowercase().endsWith(".ass")) {
            "ass=filename=$esc"
        } else {
            "subtitles=filename=$esc:force_style='FontSize=$fontSize'"
        }
        val cmd = "-y -i ${q(input)} -vf ${q(vf)} ${encArgs(20)} -c:a copy -movflags +faststart ${q(output)}"
        return FFmpegPlan(listOf(FFmpegStep("Burn Subtitles", cmd, durationSec, output)), output)
    }

    fun buildVisualFilters(
        input: String,
        output: String,
        brightness: Double = 0.0,
        contrast: Double = 1.0,
        saturation: Double = 1.0,
        grayscale: Boolean = false,
        blur: Double = 0.0,
        durationSec: Double? = null,
    ): FFmpegPlan {
        val filters = mutableListOf(
            String.format(Locale.US, "eq=brightness=%.3f:contrast=%.3f:saturation=%.3f", brightness, contrast, if (grayscale) 0.0 else saturation)
        )
        if (grayscale) filters += "hue=s=0"
        if (blur > 0.0) filters += String.format(Locale.US, "gblur=sigma=%.2f", blur)
        val cmd = "-y -i ${q(input)} -vf ${q(filters.joinToString(","))} ${encArgs(20)} -c:a copy -movflags +faststart ${q(output)}"
        return FFmpegPlan(listOf(FFmpegStep("Color & Blur", cmd, durationSec, output)), output)
    }

    fun buildThumbnail(input: String, output: String, timestampSec: Double? = null, width: Int = 1280): FFmpegPlan {
        val cmd = if (timestampSec != null) {
            String.format(Locale.US, "-y -ss %.3f -i %s -vf %s -frames:v 1 -q:v 2 %s", timestampSec, q(input), q("scale=$width:-2"), q(output))
        } else {
            "-y -i ${q(input)} -vf ${q("thumbnail=n=100,scale=$width:-2")} -frames:v 1 -q:v 2 ${q(output)}"
        }
        return FFmpegPlan(listOf(FFmpegStep("Generate Thumbnail", cmd, 1.0, output)), output)
    }

    // --- Module 4: Convert & Compress ---

    fun buildConvert(
        input: String,
        output: String,
        format: String = "mp4",
        fps: Double = 15.0,
        width: Int = 480,
        crf: Int = 21,
        durationSec: Double? = null,
    ): FFmpegPlan {
        if (format.lowercase() == "gif") {
            val palette = "${output}.palette.png"
            val s1 = FFmpegStep(
                "GIF Pass 1 (Palette)",
                "-y -i ${q(input)} -vf ${q("fps=${fps.toInt()},scale=$width:-1:flags=lanczos,palettegen=stats_mode=diff")} -an ${q(palette)}",
                durationSec,
                palette,
            )
            val s2 = FFmpegStep(
                "GIF Pass 2 (Render)",
                "-y -i ${q(input)} -i ${q(palette)} -filter_complex ${q("[0:v]fps=${fps.toInt()},scale=$width:-1:flags=lanczos[g];[g][1:v]paletteuse=dither=bayer:bayer_scale=5[vout]")} -map \"[vout]\" -an ${q(output)}",
                durationSec,
                output,
            )
            return FFmpegPlan(listOf(s1, s2), output)
        }
        val codec = if (format.lowercase() == "webm") "-c:v libvpx-vp9 -crf $crf -b:v 0 -c:a libopus -b:a 112k" else "${encArgs(crf)} -c:a aac -b:a 128k"
        val cmd = "-y -i ${q(input)} $codec ${q(output)}"
        return FFmpegPlan(listOf(FFmpegStep("Convert ${format.uppercase()}", cmd, durationSec, output)), output)
    }

    fun buildCompress(
        input: String,
        output: String,
        targetSizeMb: Double?,
        crf: Int = 26,
        durationSec: Double = 10.0,
        passLogPrefix: String? = null,
    ): FFmpegPlan {
        if (targetSizeMb != null && targetSizeMb > 0.0) {
            val (vKbps, aKbps) = computeTargetBitrates(targetSizeMb, durationSec)
            val log = passLogPrefix ?: "${output}.2pass"
            val s1 = FFmpegStep(
                "Compress Pass 1 (${vKbps}k)",
                "-y -i ${q(input)} -c:v libx264 -preset veryfast -b:v ${vKbps}k -pass 1 -passlogfile ${q(log)} -an -f mp4 /dev/null",
                durationSec,
                null,
            )
            val s2 = FFmpegStep(
                "Compress Pass 2 (${targetSizeMb}MB)",
                "-y -i ${q(input)} -c:v libx264 -preset veryfast -b:v ${vKbps}k -pass 2 -passlogfile ${q(log)} -c:a aac -b:a ${aKbps}k -movflags +faststart ${q(output)}",
                durationSec,
                output,
            )
            return FFmpegPlan(listOf(s1, s2), output, mapOf("videoKbps" to "$vKbps", "audioKbps" to "$aKbps"))
        }
        val cmd = "-y -i ${q(input)} ${encArgs(crf)} -c:a aac -b:a 96k -movflags +faststart ${q(output)}"
        return FFmpegPlan(listOf(FFmpegStep("Compress (CRF $crf)", cmd, durationSec, output)), output)
    }

    // --- Module 5: Presets ---

    fun buildPreset(input: String, output: String, preset: StudioPreset, durationSec: Double? = null): FFmpegPlan {
        val prof = preset.profile
        if (prof.format == "mp3") return buildExtractAudio(input, output, "mp3", prof.audioBitrate, durationSec)
        if (prof.format == "gif") return buildConvert(input, output, "gif", prof.fps ?: 15.0, prof.width ?: 480, 21, durationSec)
        if (prof.targetSizeMb != null) return buildCompress(input, output, prof.targetSizeMb, 24, durationSec ?: 15.0)
        return buildCropResize(
            input = input,
            output = output,
            aspectRatio = prof.aspectRatio ?: "16:9",
            fitMode = prof.fitMode,
            extraVideoFilters = prof.videoFilters,
            fps = prof.fps,
            crf = prof.crf ?: 20,
            durationSec = durationSec,
        )
    }

    // --- Module 6: AI & Smart Automation ---

    fun buildRemoveSilence(input: String, output: String, keepSegments: List<Pair<Double, Double>>, hasAudio: Boolean = true): FFmpegPlan {
        val segs = if (keepSegments.isEmpty()) listOf(0.0 to 5.0) else keepSegments
        val parts = mutableListOf<String>()
        val inputsList = mutableListOf<String>()
        segs.forEachIndexed { i, (st, en) ->
            parts += String.format(Locale.US, "[0:v]trim=start=%.3f:end=%.3f,setpts=PTS-STARTPTS[v%d]", st, en, i)
            inputsList += "[v$i]"
            if (hasAudio) {
                parts += String.format(Locale.US, "[0:a]atrim=start=%.3f:end=%.3f,asetpts=PTS-STARTPTS[a%d]", st, en, i)
                inputsList += "[a$i]"
            }
        }
        val fc = if (segs.size == 1) {
            parts.joinToString(";")
        } else {
            val aFlag = if (hasAudio) 1 else 0
            val outPads = if (hasAudio) "[vout][aout]" else "[vout]"
            parts.joinToString(";") + ";${inputsList.joinToString("")}concat=n=${segs.size}:v=1:a=$aFlag$outPads"
        }
        val mapV = if (segs.size == 1) "[v0]" else "[vout]"
        val mapA = if (!hasAudio) "-an" else if (segs.size == 1) "-map \"[a0]\" -c:a aac -b:a 128k" else "-map \"[aout]\" -c:a aac -b:a 128k"
        val total = segs.sumOf { max(0.0, it.second - it.first) }
        val cmd = "-y -i ${q(input)} -filter_complex ${q(fc)} -map ${q(mapV)} $mapA ${encArgs(20)} -movflags +faststart ${q(output)}"
        return FFmpegPlan(listOf(FFmpegStep("Auto-Silence Cut (${segs.size} segments)", cmd, total, output)), output)
    }

    fun buildSceneSplit(input: String, outDir: String, sceneTimes: List<Double>, durationSec: Double): FFmpegPlan {
        val cuts = sceneTimes.filter { it > 0.1 && it < durationSec - 0.1 }.sorted()
        val bounds = listOf(0.0) + cuts + listOf(durationSec)
        val stem = File(input).nameWithoutExtension
        val steps = mutableListOf<FFmpegStep>()
        for (i in 0 until bounds.size - 1) {
            val st = bounds[i]
            val en = bounds[i + 1]
            val out = "$outDir/${stem}_scene_${String.format(Locale.US, "%03d", i + 1)}.mp4"
            val cmd = String.format(Locale.US, "-y -ss %.3f -to %.3f -i %s -c copy -movflags +faststart %s", st, en, q(input), q(out))
            steps += FFmpegStep("Scene ${i + 1}", cmd, en - st, out)
        }
        return FFmpegPlan(steps, steps.lastOrNull()?.outputPath ?: outDir)
    }

    fun buildSmartReframe(
        input: String,
        output: String,
        targetRatio: String = "9:16",
        focusX: Double = 0.5,
        srcW: Int = 1920,
        srcH: Int = 1080,
        durationSec: Double? = null,
    ): FFmpegPlan {
        val (tw, th) = ratioMap[targetRatio] ?: (1080 to 1920)
        val targetAr = tw.toDouble() / th.toDouble()
        val srcAr = srcW.toDouble() / max(1, srcH).toDouble()
        val cw: Int
        val ch: Int
        val cx: Int
        val cy: Int
        if (srcAr >= targetAr) {
            ch = even(srcH)
            cw = min(srcW, even((ch * targetAr).roundToInt()))
            cx = max(0, min(srcW - cw, (focusX * srcW - cw / 2.0).roundToInt()))
            cy = max(0, (srcH - ch) / 2)
        } else {
            cw = even(srcW)
            ch = min(srcH, even((cw / targetAr).roundToInt()))
            cx = max(0, (srcW - cw) / 2)
            cy = max(0, (srcH - ch) / 2)
        }
        val vf = "crop=$cw:$ch:$cx:$cy,scale=$tw:$th,setsar=1"
        val cmd = "-y -i ${q(input)} -vf ${q(vf)} ${encArgs(20)} -c:a copy -movflags +faststart ${q(output)}"
        return FFmpegPlan(listOf(FFmpegStep("Smart Reframe $targetRatio", cmd, durationSec, output)), output)
    }

    // --- Module 7: Advanced Visual & Compositing ---

    fun buildTransitionMerge(
        inputA: String,
        inputB: String,
        output: String,
        transition: String = "fade",
        td: Double = 0.6,
        durA: Double = 3.0,
        w: Int = 1080,
        h: Int = 1920,
    ): FFmpegPlan {
        val offset = max(0.1, durA - td)
        val fc = String.format(
            Locale.US,
            "[0:v]scale=%d:%d:force_original_aspect_ratio=decrease,pad=%d:%d:(ow-iw)/2:(oh-ih)/2,setsar=1,fps=30,format=yuv420p,settb=AVTB[v0];" +
                "[1:v]scale=%d:%d:force_original_aspect_ratio=decrease,pad=%d:%d:(ow-iw)/2:(oh-ih)/2,setsar=1,fps=30,format=yuv420p,settb=AVTB[v1];" +
                "[v0][v1]xfade=transition=%s:duration=%.2f:offset=%.2f[vout];" +
                "[0:a][1:a]acrossfade=d=%.2f[aout]",
            even(w), even(h), even(w), even(h), even(w), even(h), even(w), even(h), transition, td, offset, td,
        )
        val cmd = "-y -i ${q(inputA)} -i ${q(inputB)} -filter_complex ${q(fc)} -map \"[vout]\" -map \"[aout]\" ${encArgs(20)} -c:a aac -b:a 128k -movflags +faststart ${q(output)}"
        return FFmpegPlan(listOf(FFmpegStep("Transition ($transition)", cmd, null, output)), output)
    }

    fun buildSplitScreen(inputA: String, inputB: String, output: String, layout: String = "hstack", w: Int = 1080, h: Int = 1920): FFmpegPlan {
        val pw = if (layout == "hstack") even(w / 2) else even(w)
        val ph = if (layout == "hstack") even(h) else even(h / 2)
        val fc = "[0:v]scale=$pw:$ph:force_original_aspect_ratio=increase,crop=$pw:$ph,setsar=1[a];" +
            "[1:v]scale=$pw:$ph:force_original_aspect_ratio=increase,crop=$pw:$ph,setsar=1[b];" +
            "[a][b]$layout=inputs=2:shortest=1[vout]"
        val cmd = "-y -i ${q(inputA)} -i ${q(inputB)} -filter_complex ${q(fc)} -map \"[vout]\" -map \"0:a?\" ${encArgs(20)} -c:a copy -movflags +faststart ${q(output)}"
        return FFmpegPlan(listOf(FFmpegStep("Split Screen ($layout)", cmd, null, output)), output)
    }

    fun buildPip(main: String, pip: String, output: String, pos: String = "bottom-right", scale: Double = 0.30, border: Int = 4): FFmpegPlan {
        val (ox, oy) = when (pos) {
            "top-left" -> "24" to "24"
            "top-right" -> "W-w-24" to "24"
            "bottom-left" -> "24" to "H-h-24"
            else -> "W-w-24" to "H-h-24"
        }
        val pad = if (border > 0) ",pad=iw+${border * 2}:ih+${border * 2}:$border:$border:white" else ""
        val fc = String.format(Locale.US, "[1:v][0:v]scale2ref=w=main_w*%.2f:h=-1[p][base];[p]format=rgba%s[pb];[base][pb]overlay=%s:%s:shortest=1[vout]", scale, pad, ox, oy)
        val cmd = "-y -i ${q(main)} -i ${q(pip)} -filter_complex ${q(fc)} -map \"[vout]\" -map \"0:a?\" ${encArgs(20)} -c:a copy -movflags +faststart ${q(output)}"
        return FFmpegPlan(listOf(FFmpegStep("Picture-in-Picture", cmd, null, output)), output)
    }

    fun buildLut(input: String, lutPath: String, output: String, intensity: Double = 1.0, durationSec: Double? = null): FFmpegPlan {
        val esc = escapeFilterPath(lutPath)
        val cmd = if (intensity >= 0.99) {
            "-y -i ${q(input)} -vf ${q("lut3d=file=$esc:interp=tetrahedral")} ${encArgs(19)} -c:a copy -movflags +faststart ${q(output)}"
        } else {
            val fc = String.format(Locale.US, "[0:v]split[orig][tl];[tl]lut3d=file=%s:interp=tetrahedral[gr];[orig][gr]blend=all_expr='A*%.2f+B*%.2f'[vout]", esc, 1.0 - intensity, intensity)
            "-y -i ${q(input)} -filter_complex ${q(fc)} -map \"[vout]\" -map \"0:a?\" ${encArgs(19)} -c:a copy -movflags +faststart ${q(output)}"
        }
        return FFmpegPlan(listOf(FFmpegStep("3D LUT Grade", cmd, durationSec, output)), output)
    }

    fun buildChromakey(fg: String, bg: String, output: String, color: String = "0x00FF00", similarity: Double = 0.25, blend: Double = 0.10): FFmpegPlan {
        val fc = String.format(Locale.US, "[1:v][0:v]scale2ref=w=main_w:h=main_h[bgs][fgs];[fgs]format=yuva420p,chromakey=color=%s:similarity=%.2f:blend=%.2f[keyed];[bgs][keyed]overlay=0:0:shortest=1[vout]", color, similarity, blend)
        val cmd = "-y -i ${q(fg)} -i ${q(bg)} -filter_complex ${q(fc)} -map \"[vout]\" -map \"0:a?\" ${encArgs(20)} -c:a copy -movflags +faststart ${q(output)}"
        return FFmpegPlan(listOf(FFmpegStep("Chroma Key", cmd, null, output)), output)
    }

    fun buildStabilize(input: String, output: String, shakiness: Int = 5, smoothing: Int = 10, durationSec: Double? = null): FFmpegPlan {
        val trf = "${output}.trf"
        val esc = escapeFilterPath(trf)
        val s1 = FFmpegStep("Stabilize Pass 1", "-y -i ${q(input)} -vf ${q("vidstabdetect=shakiness=$shakiness:accuracy=15:result=$esc")} -an -f null /dev/null", durationSec, null)
        val s2 = FFmpegStep("Stabilize Pass 2", "-y -i ${q(input)} -vf ${q("vidstabtransform=input=$esc:smoothing=$smoothing:interpol=bicubic,unsharp=5:5:0.8:3:3:0.4")} ${encArgs(20)} -c:a copy -movflags +faststart ${q(output)}", durationSec, output)
        return FFmpegPlan(listOf(s1, s2), output)
    }

    fun buildKenBurns(imagePath: String, output: String, durationSec: Double = 4.0, w: Int = 1080, h: Int = 1920): FFmpegPlan {
        val frames = max(15, (durationSec * 30).roundToInt())
        val vf = "scale=${w * 2}:${h * 2}:force_original_aspect_ratio=increase,crop=${w * 2}:${h * 2},zoompan=z='min(zoom+0.001,1.15)':x='iw/2-(iw/zoom/2)':y='ih/2-(ih/zoom/2)':d=$frames:s=${w}x${h}:fps=30,setsar=1"
        val cmd = "-y -i ${q(imagePath)} -vf ${q(vf)} ${encArgs(20)} -an -movflags +faststart ${q(output)}"
        return FFmpegPlan(listOf(FFmpegStep("Ken Burns Pan/Zoom", cmd, durationSec, output)), output)
    }

    // --- Module 8: Pro Audio ---

    fun buildLoudnorm(input: String, output: String, lufs: Double = -14.0, audioOnly: Boolean = false, durationSec: Double? = null): FFmpegPlan {
        val af = String.format(Locale.US, "loudnorm=I=%.1f:TP=-1.5:LRA=11.0", lufs)
        val cmd = if (audioOnly) {
            "-y -i ${q(input)} -vn -af ${q(af)} -c:a libmp3lame -b:a 192k ${q(output)}"
        } else {
            "-y -i ${q(input)} -c:v copy -af ${q(af)} -c:a aac -b:a 160k -movflags +faststart ${q(output)}"
        }
        return FFmpegPlan(listOf(FFmpegStep("Loudnorm ($lufs LUFS)", cmd, durationSec, output)), output)
    }

    fun buildDenoise(input: String, output: String, strength: String = "medium", durationSec: Double? = null): FFmpegPlan {
        val nf = when (strength) {
            "light" -> -20
            "strong" -> -35
            else -> -25
        }
        val cmd = "-y -i ${q(input)} -c:v copy -af ${q("highpass=f=80,lowpass=f=12000,afftdn=nf=$nf")} -c:a aac -b:a 160k -movflags +faststart ${q(output)}"
        return FFmpegPlan(listOf(FFmpegStep("Audio Denoise ($strength)", cmd, durationSec, output)), output)
    }

    fun buildAutoDuck(input: String, bgmPath: String, output: String, bgmVol: Double = 0.35, durationSec: Double? = null): FFmpegPlan {
        val fc = String.format(
            Locale.US,
            "[0:a]asplit=2[voice][sc];[1:a]volume=%.2f[bgm];[bgm][sc]sidechaincompress=threshold=0.03:ratio=6:attack=20:release=300[duck];[voice][duck]amix=inputs=2:duration=first[aout]",
            bgmVol,
        )
        val cmd = "-y -i ${q(input)} -stream_loop -1 -i ${q(bgmPath)} -filter_complex ${q(fc)} -map \"0:v:0\" -map \"[aout]\" -c:v copy -c:a aac -b:a 160k -shortest -movflags +faststart ${q(output)}"
        return FFmpegPlan(listOf(FFmpegStep("Auto-Duck BGM", cmd, durationSec, output)), output)
    }

    fun buildVisualizer(input: String, output: String, style: String = "waveform", w: Int = 1280, h: Int = 720, durationSec: Double? = null): FFmpegPlan {
        val fc = if (style == "spectrum") {
            "[0:a]showspectrum=s=${w}x${h}:mode=combined:slide=scroll:color=intensity[vout]"
        } else {
            "color=c=0x090D16:s=${w}x${h}:r=30[bg];[0:a]showwaves=s=${w}x${(h * 0.45).roundToInt()}:mode=cline:rate=30:colors=0x00E5FF|0x7C4DFF[vis];[bg][vis]overlay=0:(H-h)/2:shortest=1[vout]"
        }
        val cmd = "-y -i ${q(input)} -filter_complex ${q(fc)} -map \"[vout]\" -map \"0:a\" ${encArgs(20)} -c:a aac -b:a 160k -shortest -movflags +faststart ${q(output)}"
        return FFmpegPlan(listOf(FFmpegStep("Audio Visualizer ($style)", cmd, durationSec, output)), output)
    }

    // --- Module 9: Metadata, Privacy & Streaming ---

    fun buildMetadata(input: String, output: String, title: String = "", artist: String = "", comment: String = "", durationSec: Double? = null): FFmpegPlan {
        val args = mutableListOf<String>()
        if (title.isNotBlank()) args += "-metadata title=${q(title)}"
        if (artist.isNotBlank()) args += "-metadata artist=${q(artist)}"
        if (comment.isNotBlank()) args += "-metadata comment=${q(comment)}"
        val cmd = "-y -i ${q(input)} -map 0 -c copy ${args.joinToString(" ")} -movflags +faststart ${q(output)}"
        return FFmpegPlan(listOf(FFmpegStep("Edit Metadata", cmd, durationSec, output)), output)
    }

    fun buildStripMetadata(input: String, output: String, durationSec: Double? = null): FFmpegPlan {
        val cmd = "-y -i ${q(input)} -map 0 -map_metadata -1 -map_chapters -1 -fflags +bitexact -c copy -movflags +faststart ${q(output)}"
        return FFmpegPlan(listOf(FFmpegStep("Strip EXIF/GPS", cmd, durationSec, output)), output)
    }

    fun buildReverse(input: String, output: String, hasAudio: Boolean = true, durationSec: Double? = null): FFmpegPlan {
        val af = if (hasAudio) "-af areverse -c:a aac -b:a 128k" else "-an"
        val cmd = "-y -i ${q(input)} -vf reverse $af ${encArgs(20)} -movflags +faststart ${q(output)}"
        return FFmpegPlan(listOf(FFmpegStep("Reverse Video", cmd, durationSec, output)), output)
    }

    fun buildBoomerang(input: String, output: String, loops: Int = 1, durationSec: Double? = null): FFmpegPlan {
        val lp = max(1, loops)
        val fc = if (lp > 1) {
            "[0:v]split[fwd][r];[r]reverse[rev];[fwd][rev]concat=n=2:v=1:a=0[b];[b]loop=loop=${lp - 1}:size=32767:start=0[vout]"
        } else {
            "[0:v]split[fwd][r];[r]reverse[rev];[fwd][rev]concat=n=2:v=1:a=0[vout]"
        }
        val cmd = "-y -i ${q(input)} -filter_complex ${q(fc)} -map \"[vout]\" -an ${encArgs(20)} -movflags +faststart ${q(output)}"
        return FFmpegPlan(listOf(FFmpegStep("Boomerang Loop", cmd, durationSec?.times(2 * lp), output)), output)
    }

    fun buildStreamPackage(input: String, outDir: String, format: String = "hls", segTime: Int = 4, durationSec: Double? = null): FFmpegPlan {
        val isHls = format.lowercase() == "hls"
        val manifest = if (isHls) "$outDir/index.m3u8" else "$outDir/manifest.mpd"
        val args = if (isHls) {
            "-f hls -hls_time $segTime -hls_playlist_type vod -hls_segment_filename ${q("$outDir/seg_%03d.ts")}"
        } else {
            "-f dash -seg_duration $segTime -use_template 1 -use_timeline 1"
        }
        val cmd = "-y -i ${q(input)} ${encArgs(22)} -c:a aac -b:a 128k $args ${q(manifest)}"
        return FFmpegPlan(listOf(FFmpegStep("Package ${format.uppercase()}", cmd, durationSec, manifest)), manifest)
    }

    // --- Module 10–15: NLE, Kinetic, Procedural, Creator & Offload ---

    fun buildProxy(input: String, output: String, maxWidth: Int = 640): FFmpegPlan {
        val cmd = "-y -i ${q(input)} -vf ${q("scale='min(iw,$maxWidth)':-2")} -c:v libx264 -preset ultrafast -crf 28 -c:a aac -b:a 64k -movflags +faststart ${q(output)}"
        return FFmpegPlan(listOf(FFmpegStep("Generate NLE Proxy", cmd, null, output)), output)
    }

    fun buildMultitrackNle(timeline: Timeline, output: String): FFmpegPlan {
        val vTrack = timeline.tracks.firstOrNull { it.kind == "video" && it.clips.isNotEmpty() }
            ?: return FFmpegPlan(emptyList(), output)
        val clip = vTrack.clips.first()
        val ss = if (clip.inPoint > 0.0) String.format(Locale.US, "-ss %.3f ", clip.inPoint) else ""
        val to = clip.outPoint?.let { String.format(Locale.US, "-to %.3f ", it) } ?: ""
        val w = even(timeline.width)
        val h = even(timeline.height)
        val overlays = timeline.tracks.filter { it.kind == "overlay" && !it.muted }.flatMap { it.clips }

        return if (overlays.isEmpty()) {
            val vf = "scale=$w:$h:force_original_aspect_ratio=decrease,pad=$w:$h:(ow-iw)/2:(oh-ih)/2:black,setsar=1,fps=${timeline.fps.toInt()}"
            val cmd = "-y $ss$to-i ${q(clip.source)} -vf ${q(vf)} ${encArgs(timeline.export.crf ?: 20)} -c:a aac -b:a 128k -movflags +faststart ${q(output)}"
            FFmpegPlan(listOf(FFmpegStep("NLE Render (${timeline.name})", cmd, null, output)), output)
        } else {
            val ov = overlays.first()
            val xExpr = ov.keyframes["x"]?.let { "'${compileKeyframeExpr(it, 24.0)}'" } ?: "24"
            val yExpr = ov.keyframes["y"]?.let { "'${compileKeyframeExpr(it, 24.0)}'" } ?: "24"
            val fc = "[0:v]scale=$w:$h:force_original_aspect_ratio=decrease,pad=$w:$h:(ow-iw)/2:(oh-ih)/2:black,setsar=1[base];" +
                "[1:v][base]scale2ref=w=main_w*0.22:h=-1[ov][b];[b][ov]overlay=x=$xExpr:y=$yExpr:shortest=1[vout]"
            val cmd = "-y $ss$to-i ${q(clip.source)} -loop 1 -i ${q(ov.source)} -filter_complex ${q(fc)} -map \"[vout]\" -map \"0:a?\" ${encArgs(timeline.export.crf ?: 20)} -c:a aac -b:a 128k -movflags +faststart ${q(output)}"
            FFmpegPlan(listOf(FFmpegStep("NLE Multi-Track (${timeline.name})", cmd, null, output)), output)
        }
    }

    fun buildKineticSubtitles(input: String, assPath: String, output: String, durationSec: Double? = null): FFmpegPlan {
        val cmd = "-y -i ${q(input)} -vf ${q("ass=filename=${escapeFilterPath(assPath)}")} ${encArgs(20)} -c:a copy -movflags +faststart ${q(output)}"
        return FFmpegPlan(listOf(FFmpegStep("Kinetic Subtitles", cmd, durationSec, output)), output)
    }

    fun buildProceduralOverlay(
        input: String,
        output: String,
        overlayType: String = "progress_bar",
        title: String = "Media Studio",
        subtitle: String = "Pro Edit",
        durationSec: Double = 5.0,
    ): FFmpegPlan {
        val vf = when (overlayType) {
            "countdown" -> String.format(Locale.US, "drawtext=text='%%{eif\\:max(0,ceil(%.2f-t))\\:d}s':x=w-tw-36:y=36:fontsize=44:fontcolor=white:box=1:boxcolor=black@0.65:boxborderw=14", durationSec)
            "lower_third" -> "drawbox=x=36:y=ih-150:w='min(620,iw-72)':h=110:color=0x0F172A@0.82:t=fill,drawtext=text='$title':x=58:y=h-134:fontsize=32:fontcolor=white,drawtext=text='$subtitle':x=58:y=h-90:fontsize=22:fontcolor=0xCBD5E1"
            else -> String.format(Locale.US, "drawbox=x=0:y=ih-10:w='iw*min(1,t/%.3f)':h=10:color=0x38BDF8@0.92:t=fill", max(0.1, durationSec))
        }
        val cmd = "-y -i ${q(input)} -vf ${q(vf)} ${encArgs(20)} -c:a copy -movflags +faststart ${q(output)}"
        return FFmpegPlan(listOf(FFmpegStep("Procedural ($overlayType)", cmd, durationSec, output)), output)
    }

    fun buildSafeZone(input: String, output: String, platform: String = "tiktok", durationSec: Double? = null): FFmpegPlan {
        val vf = "drawbox=x=0:y=0:w=iw:h=ih*0.12:color=red@0.22:t=fill," +
            "drawbox=x=iw*0.84:y=ih*0.45:w=iw*0.16:h=ih*0.38:color=yellow@0.22:t=fill," +
            "drawbox=x=0:y=ih*0.80:w=iw:h=ih*0.20:color=red@0.22:t=fill," +
            "drawbox=x=iw*0.04:y=ih*0.13:w=iw*0.79:h=ih*0.66:color=0x38BDF8@0.75:t=4"
        val cmd = "-y -i ${q(input)} -vf ${q(vf)} ${encArgs(22)} -c:a copy -movflags +faststart ${q(output)}"
        return FFmpegPlan(listOf(FFmpegStep("Safe-Zone ($platform)", cmd, durationSec, output)), output)
    }

    fun buildExportMatrix(input: String, outDir: String, ratios: List<String> = listOf("16:9", "9:16", "1:1"), fitMode: String = "blur_bg", durationSec: Double? = null): FFmpegPlan {
        val stem = File(input).nameWithoutExtension
        val steps = ratios.map { ratio ->
            val tag = ratio.replace(":", "x")
            val out = "$outDir/${stem}_$tag.mp4"
            buildCropResize(input, out, aspectRatio = ratio, fitMode = fitMode, durationSec = durationSec).steps.first()
        }
        return FFmpegPlan(steps, steps.lastOrNull()?.outputPath ?: outDir)
    }

    fun buildViralClip(input: String, outDir: String, windows: List<Pair<Double, Double>>, ratio: String = "9:16", fitMode: String = "blur_bg"): FFmpegPlan {
        val stem = File(input).nameWithoutExtension
        val steps = windows.mapIndexed { idx, (st, en) ->
            val out = "$outDir/${stem}_viral_${String.format(Locale.US, "%02d", idx + 1)}.mp4"
            val base = buildCropResize(input, out, aspectRatio = ratio, fitMode = fitMode, durationSec = en - st).steps.first()
            val withSeek = base.command.replaceFirst("-i ", String.format(Locale.US, "-ss %.3f -to %.3f -i ", st, en))
            FFmpegStep("Viral Clip ${idx + 1}", withSeek, en - st, out)
        }
        return FFmpegPlan(steps, steps.lastOrNull()?.outputPath ?: outDir)
    }

    fun buildRawPassthrough(rawArgs: String, output: String): FFmpegPlan =
        FFmpegPlan(listOf(FFmpegStep("Raw FFmpeg", rawArgs.trim(), null, output.ifBlank { null })), output)

    fun buildSshOffloadScript(host: String, remoteDir: String, input: String, preset: StudioPreset): String {
        val name = File(input).name
        val plan = buildPreset(name, "out_$name", preset)
        return buildString {
            appendLine("ssh $host mkdir -p $remoteDir")
            appendLine("scp ${q(input)} $host:$remoteDir/$name")
            plan.steps.forEach { step ->
                appendLine("ssh $host \"cd $remoteDir && ffmpeg ${step.command}\"")
            }
            appendLine("scp $host:$remoteDir/out_$name ./")
        }.trim()
    }
}
