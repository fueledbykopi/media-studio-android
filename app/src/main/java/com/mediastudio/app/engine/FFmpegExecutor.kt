package com.mediastudio.app.engine

import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.FFprobeKit
import com.arthenica.ffmpegkit.ReturnCode
import com.mediastudio.app.model.FFmpegPlan
import com.mediastudio.app.model.MediaInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.math.abs

class FFmpegExecutor {

    suspend fun probeMedia(path: String): MediaInfo = withContext(Dispatchers.IO) {
        val file = File(path)
        val session = FFprobeKit.getMediaInformation(path)
        val info = session.mediaInformation
        if (info == null) {
            return@withContext MediaInfo(
                path = path,
                displayName = file.name,
                sizeBytes = file.length(),
            )
        }
        val streams = info.streams ?: emptyList()
        val vStream = streams.firstOrNull { it.type == "video" }
        val aStream = streams.firstOrNull { it.type == "audio" }
        val dur = info.duration?.toDoubleOrNull() ?: 0.0
        val bitrate = ((info.bitrate?.toDoubleOrNull() ?: 0.0) / 1000.0).toInt()
        val fps = parseFps(vStream?.averageFrameRate ?: vStream?.realFrameRate ?: "30/1")
        val w = vStream?.width?.toInt() ?: 0
        val h = vStream?.height?.toInt() ?: 0
        val peaks = if (aStream != null) extractWaveformPeaks(path, 48) else emptyList()

        MediaInfo(
            path = path,
            displayName = file.name,
            durationSec = dur,
            width = w,
            height = h,
            fps = fps,
            videoCodec = vStream?.codec ?: "",
            audioCodec = aStream?.codec ?: "",
            hasVideo = vStream != null,
            hasAudio = aStream != null,
            bitrateKbps = bitrate,
            sizeBytes = file.length(),
            pixFmt = vStream?.format ?: "",
            colorSpace = vStream?.getStringProperty("color_space") ?: "",
            waveformPeaks = peaks,
        )
    }

    private fun parseFps(rate: String): Double {
        if (!rate.contains("/")) return rate.toDoubleOrNull() ?: 30.0
        val parts = rate.split("/")
        val num = parts.getOrNull(0)?.toDoubleOrNull() ?: 30.0
        val den = parts.getOrNull(1)?.toDoubleOrNull() ?: 1.0
        return if (den != 0.0) ((num / den) * 100.0).toInt() / 100.0 else 30.0
    }

    private fun extractWaveformPeaks(path: String, bins: Int): List<Float> {
        return runCatching {
            val tmpPcm = File.createTempFile("ms_wave_", ".pcm")
            val cmd = "-y -i ${FFmpegCommandBuilder.q(path)} -vn -ac 1 -ar 4000 -f s16le ${FFmpegCommandBuilder.q(tmpPcm.absolutePath)}"
            val res = FFmpegKit.execute(cmd)
            if (!ReturnCode.isSuccess(res.returnCode) || !tmpPcm.exists()) {
                tmpPcm.delete()
                return emptyList()
            }
            val bytes = tmpPcm.readBytes()
            tmpPcm.delete()
            val totalSamples = bytes.size / 2
            if (totalSamples == 0) return emptyList()
            val step = maxOf(1, totalSamples / bins)
            val peaks = ArrayList<Float>(bins)
            var maxPeak = 1f
            for (b in 0 until bins) {
                val start = b * step
                val end = minOf(totalSamples, (b + 1) * step)
                var sum = 0f
                var count = 0
                for (i in start until end) {
                    val lo = bytes[i * 2].toInt() and 0xFF
                    val hi = bytes[i * 2 + 1].toInt()
                    val sample = ((hi shl 8) or lo).toShort().toInt()
                    sum += abs(sample.toFloat())
                    count++
                }
                val avg = if (count > 0) sum / count else 0f
                if (avg > maxPeak) maxPeak = avg
                peaks += avg
            }
            peaks.map { (it / maxPeak).coerceIn(0.08f, 1f) }
        }.getOrDefault(emptyList())
    }

    suspend fun detectSilences(path: String, noiseDb: Double = -30.0, minDur: Double = 0.4): List<Pair<Double, Double>> =
        withContext(Dispatchers.IO) {
            val cmd = "-i ${FFmpegCommandBuilder.q(path)} -af silencedetect=noise=${noiseDb}dB:d=$minDur -f null /dev/null"
            val session = FFmpegKit.execute(cmd)
            val logs = session.allLogsAsString ?: ""
            val silences = mutableListOf<Pair<Double, Double>>()
            var curStart: Double? = null
            val startRx = Regex("""silence_start:\s*([0-9.]+)""")
            val endRx = Regex("""silence_end:\s*([0-9.]+)""")
            logs.lineSequence().forEach { line ->
                val ms = startRx.find(line)
                if (ms != null) {
                    curStart = ms.groupValues[1].toDoubleOrNull()
                } else {
                    val me = endRx.find(line)
                    if (me != null && curStart != null) {
                        val en = me.groupValues[1].toDoubleOrNull()
                        if (en != null && en > curStart!!) silences += curStart!! to en
                        curStart = null
                    }
                }
            }
            silences
        }

    suspend fun detectScenes(path: String, threshold: Double = 10.0): List<Double> =
        withContext(Dispatchers.IO) {
            val cmd = "-i ${FFmpegCommandBuilder.q(path)} -vf scdet=threshold=$threshold -f null /dev/null"
            val session = FFmpegKit.execute(cmd)
            val logs = session.allLogsAsString ?: ""
            val rx = Regex("""lavfi\.scd\.time:\s*([0-9.]+)""")
            rx.findAll(logs).mapNotNull { it.groupValues[1].toDoubleOrNull() }.toList()
        }

    suspend fun executePlan(
        plan: FFmpegPlan,
        onProgress: (Float, String) -> Unit,
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val totalSteps = maxOf(1, plan.steps.size)
            for ((index, step) in plan.steps.withIndex()) {
                onProgress(index.toFloat() / totalSteps, step.label)
                val expectedMs = ((step.expectedDurationSec ?: 0.0) * 1000.0).coerceAtLeast(1000.0)
                val ok = executeStepAsync(step.command) { timeMs ->
                    val stepFrac = (timeMs / expectedMs).toFloat().coerceIn(0f, 0.99f)
                    val overall = (index + stepFrac) / totalSteps
                    onProgress(overall, step.label)
                }
                if (!ok) {
                    return@withContext Result.failure(IllegalStateException("FFmpeg failed on step: ${step.label}"))
                }
            }
            onProgress(1f, "Completed")
            Result.success(plan.outputPath)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private suspend fun executeStepAsync(
        command: String,
        onTimeMs: (Double) -> Unit,
    ): Boolean = suspendCancellableCoroutine { cont ->
        val session = FFmpegKit.executeAsync(
            command,
            { completed ->
                if (cont.isActive) {
                    cont.resume(ReturnCode.isSuccess(completed.returnCode))
                }
            },
            { _ -> },
            { stats ->
                onTimeMs(stats.time.toDouble())
            },
        )
        cont.invokeOnCancellation {
            FFmpegKit.cancel(session.sessionId)
        }
    }

    fun cancelAll() {
        FFmpegKit.cancel()
    }
}
