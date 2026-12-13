package com.mediastudio.app.engine

import com.mediastudio.app.model.EditorProject
import com.mediastudio.app.model.FFmpegPlan
import com.mediastudio.app.model.FFmpegStep
import com.mediastudio.app.model.PresetCatalog
import java.io.File
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Pure JVM compiler translating a full CapCut / Instagram Edits [EditorProject]
 * (multi-clip timeline, transitions, overlays, chroma cutouts, keyframes, text/highlights,
 * voiceovers, voice effects, auto-duck, color grading, LUTs, FX, and export profiles)
 * into deterministic [FFmpegPlan] steps.
 */
object NleProjectCompiler {

    fun targetDimensions(aspectRatio: String, resolution: String): Pair<Int, Int> {
        val shortEdge = when (resolution.lowercase()) {
            "720p" -> 720
            "2k" -> 1440
            "4k" -> 2160
            else -> 1080
        }
        val (rw, rh) = when (aspectRatio) {
            "16:9" -> 16 to 9
            "1:1" -> 1 to 1
            "4:5" -> 4 to 5
            "21:9" -> 21 to 9
            else -> 9 to 16
        }
        val w: Int
        val h: Int
        if (rw >= rh) {
            h = shortEdge
            w = ((shortEdge.toDouble() * rw) / rh).roundToInt()
        } else {
            w = shortEdge
            h = ((shortEdge.toDouble() * rh) / rw).roundToInt()
        }
        return even(w) to even(h)
    }

    private fun even(n: Int): Int {
        val v = max(16, n)
        return v - (v % 2)
    }

    fun compile(
        project: EditorProject,
        outputPath: String,
        outDirForMatrix: String? = null,
    ): FFmpegPlan {
        if (project.videoClips.isEmpty()) {
            return FFmpegPlan(emptyList(), outputPath)
        }
        val exp = project.exportSettings
        if (exp.format == "mp3") {
            return FFmpegCommandBuilder.buildExtractAudio(
                project.videoClips.first().sourcePath,
                outputPath,
                "mp3",
                "192k",
                project.totalDurationSec,
            )
        }

        if (exp.multiRatioMatrix && !outDirForMatrix.isNullOrBlank()) {
            val stem = File(outputPath).nameWithoutExtension
            val ratios = listOf("9:16", "16:9", "1:1")
            val allSteps = mutableListOf<FFmpegStep>()
            ratios.forEach { r ->
                val tag = r.replace(":", "x")
                val out = "$outDirForMatrix/${stem}_$tag.mp4"
                val subProj = project.copy(aspectRatio = r, exportSettings = exp.copy(multiRatioMatrix = false))
                allSteps += compileSingle(subProj, out).steps
            }
            return FFmpegPlan(allSteps, allSteps.last().outputPath ?: outputPath)
        }

        return compileSingle(project, outputPath)
    }

    private fun compileSingle(project: EditorProject, outputPath: String): FFmpegPlan {
        val exp = project.exportSettings
        val (tw, th) = targetDimensions(project.aspectRatio, exp.resolution)
        val fps = exp.fps.coerceIn(15, 60)

        val inputArgs = mutableListOf<String>()
        val fc = mutableListOf<String>()
        var inputIdx = 0

        // 1. Video Clips Track
        val vPads = mutableListOf<String>()
        val aPads = mutableListOf<String>()
        val clipEffDurs = mutableListOf<Double>()
        val hasAnyBaseAudio = project.videoClips.any { !it.muted }

        project.videoClips.forEachIndexed { idx, clip ->
            val ss = if (clip.trimStartSec > 0.0) String.format(Locale.US, "-ss %.3f ", clip.trimStartSec) else ""
            val to = if (clip.trimEndSec > clip.trimStartSec) String.format(Locale.US, "-to %.3f ", clip.trimEndSec) else ""
            inputArgs += "$ss$to-i ${FFmpegCommandBuilder.q(clip.sourcePath)}"
            val iIdx = inputIdx++

            val vChain = mutableListOf<String>()
            vChain += when (project.fitMode) {
                "pad" -> "scale=$tw:$th:force_original_aspect_ratio=decrease,pad=$tw:$th:(ow-iw)/2:(oh-ih)/2:black"
                "crop" -> "scale=$tw:$th:force_original_aspect_ratio=increase,crop=$tw:$th"
                else -> "scale=$tw:$th:force_original_aspect_ratio=increase,crop=$tw:$th"
            }
            vChain += "setsar=1,fps=$fps,format=yuv420p,settb=AVTB"

            when (clip.rotateDeg % 360) {
                90 -> vChain += "transpose=1"
                180 -> vChain += "transpose=2,transpose=2"
                270 -> vChain += "transpose=2"
            }
            if (clip.hflip) vChain += "hflip"
            if (clip.vflip) vChain += "vflip"
            if (kotlin.math.abs(clip.speed - 1.0) > 1e-3) {
                vChain += String.format(Locale.US, "setpts=%.6f*PTS", 1.0 / clip.speed.coerceIn(0.1, 10.0))
            }
            if (clip.reversed) vChain += "reverse"

            if (clip.boomerang) {
                fc += "[$iIdx:v]${vChain.joinToString(",")}[bfwd$idx]"
                fc += "[bfwd$idx]split[bf$idx][br$idx];[br$idx]reverse[brev$idx];[bf$idx][brev$idx]concat=n=2:v=1:a=0[vc$idx]"
            } else {
                fc += "[$iIdx:v]${vChain.joinToString(",")}[vc$idx]"
            }
            vPads += "vc$idx"
            clipEffDurs += clip.effectiveDurationSec

            if (hasAnyBaseAudio) {
                if (clip.muted || clip.boomerang) {
                    fc += String.format(Locale.US, "anullsrc=r=44100:cl=stereo:d=%.3f[ac$idx]", clip.effectiveDurationSec)
                } else {
                    val aChain = mutableListOf("aresample=async=1")
                    if (kotlin.math.abs(clip.speed - 1.0) > 1e-3) {
                        if (clip.keepPitch) {
                            aChain += FFmpegCommandBuilder.buildAtempoChain(clip.speed)
                        } else {
                            aChain += String.format(Locale.US, "asetrate=44100*%.4f,aresample=44100", clip.speed)
                        }
                    }
                    if (clip.reversed) aChain += "areverse"
                    aChain += String.format(Locale.US, "volume=%.3f", clip.volume)
                    fc += "[$iIdx:a]${aChain.joinToString(",")}[ac$idx]"
                }
                aPads += "ac$idx"
            }
        }

        // Join multiple video clips (with xfade transitions or concat)
        var curV: String
        var curA: String?
        if (vPads.size == 1) {
            curV = vPads.first()
            curA = aPads.firstOrNull()
        } else {
            val anyTrans = project.videoClips.dropLast(1).any { it.transitionOut != "none" }
            if (anyTrans) {
                curV = vPads[0]
                curA = aPads.getOrNull(0)
                var offset = 0.0
                for (i in 0 until vPads.size - 1) {
                    val clip = project.videoClips[i]
                    val tr = if (clip.transitionOut == "none") "fade" else clip.transitionOut
                    val td = if (clip.transitionOut == "none") 0.05 else clip.transitionDurSec.coerceIn(0.1, clipEffDurs[i] * 0.4)
                    offset += max(0.05, clipEffDurs[i] - td)
                    val outV = "xfv$i"
                    fc += String.format(Locale.US, "[$curV][${vPads[i + 1]}]xfade=transition=%s:duration=%.2f:offset=%.2f[$outV]", tr, td, offset)
                    curV = outV
                    if (curA != null && i + 1 < aPads.size) {
                        val outA = "xfa$i"
                        fc += String.format(Locale.US, "[$curA][${aPads[i + 1]}]acrossfade=d=%.2f[$outA]", td)
                        curA = outA
                    }
                }
            } else {
                curV = "vcat"
                if (hasAnyBaseAudio && aPads.size == vPads.size) {
                    curA = "acat"
                    val pairs = vPads.zip(aPads).joinToString("") { (vp, ap) -> "[$vp][$ap]" }
                    fc += "${pairs}concat=n=${vPads.size}:v=1:a=1[$curV][$curA]"
                } else {
                    curA = null
                    fc += "${vPads.joinToString("") { "[$it]" }}concat=n=${vPads.size}:v=1:a=0[$curV]"
                }
            }
        }

        // Blur BG wrap if single/multi-clip needs blur_bg aesthetic
        if (project.fitMode == "blur_bg") {
            val fgPad = "fbg_fg"
            val bgPad = "fbg_bg"
            fc += "[$curV]split[$fgPad][$bgPad]"
            fc += "[$bgPad]gblur=sigma=22,eq=brightness=-0.12[$bgPad" + "b]"
            fc += "[${bgPad}b][$fgPad]overlay=(W-w)/2:(H-h)/2[vblurbg]"
            curV = "vblurbg"
        }

        // 2. Color Grading, Preset Look & LUT
        val adj = project.colorAdjust
        val gradeParts = mutableListOf<String>()
        adj.presetKey?.let { key ->
            PresetCatalog.find(key)?.profile?.videoFilters?.let { gradeParts += it }
        }
        if (!adj.lutPath.isNullOrBlank()) {
            gradeParts += "lut3d=file=${FFmpegCommandBuilder.escapeFilterPath(adj.lutPath)}:interp=tetrahedral"
        }
        if (kotlin.math.abs(adj.exposure) > 1e-3 || kotlin.math.abs(adj.contrast - 1.0) > 1e-3 || kotlin.math.abs(adj.saturation - 1.0) > 1e-3 || adj.grayscale) {
            val sat = if (adj.grayscale) 0.0 else adj.saturation
            gradeParts += String.format(Locale.US, "eq=brightness=%.3f:contrast=%.3f:saturation=%.3f", adj.exposure, adj.contrast, sat)
        }
        if (adj.sharpen > 0.05) {
            gradeParts += String.format(Locale.US, "unsharp=3:3:%.2f:3:3:0.2", adj.sharpen)
        }
        if (adj.vignette > 0.05) {
            gradeParts += "vignette=PI/4"
        }
        if (adj.blur > 0.1) {
            gradeParts += String.format(Locale.US, "gblur=sigma=%.2f", adj.blur)
        }

        // 3. Video FX Track
        project.effects.forEach { fx ->
            val en = String.format(Locale.US, ":enable='between(t,%.2f,%.2f)'", fx.startSec, fx.endSec)
            when (fx.fxType) {
                "film_grain" -> gradeParts += "noise=alls=${(fx.intensity * 26).roundToInt()}:allf=t+u$en"
                "vhs_retro" -> gradeParts += "eq=saturation=0.82:contrast=1.12,noise=alls=14:allf=t+u$en"
                "chromatic_glitch" -> gradeParts += "rgbashift=rh=-6:bh=6$en"
                "glow_bloom" -> gradeParts += "gblur=sigma=3:steps=1$en"
            }
        }
        if (gradeParts.isNotEmpty()) {
            val gOut = "vgraded"
            fc += "[$curV]${gradeParts.joinToString(",")}[$gOut]"
            curV = gOut
        }

        // 4. Overlays / PiP / Watermark / Chroma Key Cutouts
        project.overlays.forEachIndexed { idx, ov ->
            val extra = if (ov.isImage) "-loop 1 " else ""
            inputArgs += "${extra}-i ${FFmpegCommandBuilder.q(ov.sourcePath)}"
            val oIdx = inputIdx++
            val scPad = "ovs$idx"
            val basePass = "ovb$idx"
            fc += String.format(Locale.US, "[$oIdx:v][$curV]scale2ref=w=main_w*%.3f:h=-1[$scPad][$basePass]", ov.scale)
            var ovCur = scPad
            if (ov.chromaKeyEnabled) {
                val ckPad = "ovck$idx"
                fc += String.format(Locale.US, "[$ovCur]format=yuva420p,chromakey=color=%s:similarity=%.2f:blend=0.10[$ckPad]", ov.chromaColor, ov.chromaSimilarity)
                ovCur = ckPad
            }
            if (ov.opacity < 0.99) {
                val opPad = "ovop$idx"
                fc += String.format(Locale.US, "[$ovCur]format=rgba,colorchannelmixer=aa=%.2f[$opPad]", ov.opacity)
                ovCur = opPad
            }
            val xExpr = if (ov.keyframesX.isNotEmpty()) "'${FFmpegCommandBuilder.compileKeyframeExpr(ov.keyframesX, ov.xNorm * tw)}'" else "(W-w)*${String.format(Locale.US, "%.2f", ov.xNorm)}"
            val yExpr = if (ov.keyframesY.isNotEmpty()) "'${FFmpegCommandBuilder.compileKeyframeExpr(ov.keyframesY, ov.yNorm * th)}'" else "(H-h)*${String.format(Locale.US, "%.2f", ov.yNorm)}"
            val ovOut = "ovout$idx"
            val sh = if (ov.isImage) ":shortest=1" else ""
            val en = String.format(Locale.US, ":enable='between(t,%.2f,%.2f)'", ov.startSec, ov.endSec)
            fc += "[$basePass][$ovCur]overlay=x=$xExpr:y=$yExpr$sh$en[$ovOut]"
            curV = ovOut
        }

        // 5. Text Layers, Vox Highlighter & Procedural HUD
        if (project.textLayers.isNotEmpty()) {
            val txtFilters = mutableListOf<String>()
            val totalDur = max(0.5, project.totalDurationSec)
            project.textLayers.forEach { tl ->
                val en = String.format(Locale.US, ":enable='between(t,%.2f,%.2f)'", tl.startSec, tl.endSec)
                val safeTxt = tl.text.replace("'", "\\'").replace(":", "\\:")
                when (tl.stylePreset) {
                    "progress_bar" -> {
                        txtFilters += String.format(Locale.US, "drawbox=x=0:y=ih-12:w='iw*min(1,t/%.2f)':h=12:color=0x38BDF8@0.95:t=fill", totalDur)
                    }
                    "countdown" -> {
                        txtFilters += String.format(Locale.US, "drawtext=text='%%{eif\\:max(0,ceil(%.2f-t))\\:d}s':x=w-tw-36:y=44:fontsize=44:fontcolor=white:box=1:boxcolor=black@0.65:boxborderw=14", totalDur)
                    }
                    "vox_highlight" -> {
                        txtFilters += "drawtext=text='$safeTxt':x=(w-tw)/2:y=${String.format(Locale.US, "h*%.2f", tl.yNorm)}:fontsize=${tl.fontSize}:fontcolor=0x18181B:box=1:boxcolor=0xFACC15@0.98:boxborderw=14$en"
                    }
                    "lower_third" -> {
                        txtFilters += "drawbox=x=36:y=ih-170:w='min(680,iw-72)':h=112:color=0x0F172A@0.85:t=fill$en"
                        txtFilters += "drawtext=text='$safeTxt':x=60:y=h-142:fontsize=${tl.fontSize}:fontcolor=white$en"
                    }
                    else -> {
                        txtFilters += "drawtext=text='$safeTxt':x=(w-tw)/2:y=${String.format(Locale.US, "h*%.2f", tl.yNorm)}:fontsize=${tl.fontSize}:fontcolor=white:borderw=3:bordercolor=black@0.85:box=1:boxcolor=black@0.45:boxborderw=10$en"
                    }
                }
            }
            if (txtFilters.isNotEmpty()) {
                val tOut = "vtext"
                fc += "[$curV]${txtFilters.joinToString(",")}[$tOut]"
                curV = tOut
            }
        }

        // 6. Extra Audio Layers, Voiceover Effects, Auto-Duck, Denoise & Loudnorm
        val mixPads = mutableListOf<String>()
        if (curA != null) mixPads += curA

        project.audioLayers.forEachIndexed { idx, al ->
            inputArgs += "-i ${FFmpegCommandBuilder.q(al.sourcePath)}"
            val aIdx = inputIdx++
            val aNodes = mutableListOf("aresample=async=1")
            when (al.voiceEffect) {
                "deep" -> aNodes += "asetrate=44100*0.78,aresample=44100,atempo=1.28"
                "chipmunk" -> aNodes += "asetrate=44100*1.35,aresample=44100,atempo=0.74"
                "robot" -> aNodes += "aecho=0.8:0.88:12:0.6"
                "echo" -> aNodes += "aecho=0.8:0.75:220:0.45"
                "radio" -> aNodes += "highpass=f=350,lowpass=f=3200,acompressor"
            }
            if (al.startSec > 0.05) {
                val ms = (al.startSec * 1000).roundToInt()
                aNodes += "adelay=$ms|$ms"
            }
            aNodes += String.format(Locale.US, "volume=%.2f", al.volume)
            if (al.fadeInSec > 0.05) aNodes += String.format(Locale.US, "afade=t=in:st=%.2f:d=%.2f", al.startSec, al.fadeInSec)
            val aPad = "aul$idx"
            fc += "[$aIdx:a]${aNodes.joinToString(",")}[$aPad]"

            if (al.autoDuck && curA != null) {
                val scVoice = "scv$idx"
                val scRef = "scr$idx"
                val ducked = "duck$idx"
                fc += "[$curA]asplit=2[$scVoice][$scRef]"
                fc += "[$aPad][$scRef]sidechaincompress=threshold=0.03:ratio=6:attack=20:release=300[$ducked]"
                mixPads[0] = scVoice
                mixPads += ducked
            } else {
                mixPads += aPad
            }
        }

        var finalAudioPad: String? = when {
            mixPads.isEmpty() -> null
            mixPads.size == 1 -> mixPads.first()
            else -> {
                val amixOut = "amixed"
                fc += "${mixPads.joinToString("") { "[$it]" }}amix=inputs=${mixPads.size}:duration=first:dropout_transition=2[$amixOut]"
                amixOut
            }
        }

        if (finalAudioPad != null && (exp.denoiseStrength != "off" || exp.loudnormEnabled)) {
            val proNodes = mutableListOf<String>()
            when (exp.denoiseStrength) {
                "light" -> proNodes += "highpass=f=80,afftdn=nf=-20"
                "medium" -> proNodes += "highpass=f=80,afftdn=nf=-25"
                "strong" -> proNodes += "highpass=f=90,afftdn=nf=-35"
            }
            if (exp.loudnormEnabled) {
                proNodes += "loudnorm=I=-14.0:TP=-1.5:LRA=11.0"
            }
            val apOut = "apro"
            fc += "[$finalAudioPad]${proNodes.joinToString(",")}[$apOut]"
            finalAudioPad = apOut
        }

        // 7. Build Final Command(s)
        val filterComplex = fc.joinToString(";")
        val mapAudio = if (finalAudioPad != null) "-map \"[$finalAudioPad]\" -c:a aac -b:a 160k" else "-an"
        val metaFlag = if (exp.stripMetadata) "-map_metadata -1 -map_chapters -1 " else ""
        val dur = project.totalDurationSec

        if (exp.format == "gif") {
            return FFmpegCommandBuilder.buildConvert(project.videoClips.first().sourcePath, outputPath, "gif", 15.0, 480, 21, dur)
        }

        val vCodec = when (exp.format) {
            "hevc" -> "-c:v libx265 -preset veryfast -crf ${exp.qualityCrf} -pix_fmt yuv420p"
            "webm" -> "-c:v libvpx-vp9 -crf ${exp.qualityCrf} -b:v 0"
            else -> "-c:v libx264 -preset veryfast -crf ${exp.qualityCrf} -pix_fmt yuv420p"
        }

        if (exp.targetSizeMb != null && exp.targetSizeMb > 0.0 && exp.format == "mp4") {
            val (vKbps, aKbps) = FFmpegCommandBuilder.computeTargetBitrates(exp.targetSizeMb, dur)
            val log = "$outputPath.2pass"
            val s1 = FFmpegStep(
                "Export Pass 1 (${vKbps}k)",
                "-y ${inputArgs.joinToString(" ")} -filter_complex ${FFmpegCommandBuilder.q(filterComplex)} -map \"[$curV]\" -c:v libx264 -preset veryfast -b:v ${vKbps}k -pass 1 -passlogfile ${FFmpegCommandBuilder.q(log)} -an -f mp4 /dev/null",
                dur,
                null,
            )
            val aMap2 = if (finalAudioPad != null) "-map \"[$finalAudioPad]\" -c:a aac -b:a ${aKbps}k" else "-an"
            val s2 = FFmpegStep(
                "Export Pass 2 (${exp.targetSizeMb}MB)",
                "-y ${inputArgs.joinToString(" ")} -filter_complex ${FFmpegCommandBuilder.q(filterComplex)} -map \"[$curV]\" $aMap2 -c:v libx264 -preset veryfast -b:v ${vKbps}k -pass 2 -passlogfile ${FFmpegCommandBuilder.q(log)} $metaFlag-movflags +faststart ${FFmpegCommandBuilder.q(outputPath)}",
                dur,
                outputPath,
            )
            return FFmpegPlan(listOf(s1, s2), outputPath)
        }

        val cmd = "-y ${inputArgs.joinToString(" ")} -filter_complex ${FFmpegCommandBuilder.q(filterComplex)} -map \"[$curV]\" $mapAudio $vCodec $metaFlag-movflags +faststart ${FFmpegCommandBuilder.q(outputPath)}"
        return FFmpegPlan(listOf(FFmpegStep("Export ${project.name}", cmd, dur, outputPath)), outputPath)
    }
}
