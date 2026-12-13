package com.mediastudio.app

import com.mediastudio.app.engine.FFmpegCommandBuilder
import com.mediastudio.app.model.Clip
import com.mediastudio.app.model.Keyframe
import com.mediastudio.app.model.PresetCatalog
import com.mediastudio.app.model.Timeline
import com.mediastudio.app.model.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FFmpegCommandBuilderTest {

    @Test
    fun parseTimestampAndAtempoChain() {
        assertEquals(3723.5, FFmpegCommandBuilder.parseTimestamp("01:02:03.5"), 0.01)
        assertEquals(90.0, FFmpegCommandBuilder.parseTimestamp("01:30"), 0.01)

        val slow = FFmpegCommandBuilder.buildAtempoChain(0.25)
        assertEquals(listOf("atempo=0.5", "atempo=0.5"), slow)

        val fast = FFmpegCommandBuilder.buildAtempoChain(4.0)
        assertEquals(listOf("atempo=2.0", "atempo=2.0"), fast)
    }

    @Test
    fun phase1BuildersGenerateValidCommands() {
        val trim = FFmpegCommandBuilder.buildTrim("in.mp4", "out.mp4", 2.0, 8.0, copyCodec = true)
        assertTrue(trim.steps.first().command.contains("-c:v copy"))

        val blur = FFmpegCommandBuilder.buildCropResize("in.mp4", "vert.mp4", "9:16", "blur_bg")
        assertTrue(blur.steps.first().command.contains("gblur=sigma=22"))

        val gif = FFmpegCommandBuilder.buildConvert("in.mp4", "out.gif", "gif")
        assertEquals(2, gif.steps.size)
        assertTrue(gif.steps[0].command.contains("palettegen"))
        assertTrue(gif.steps[1].command.contains("paletteuse"))

        val cmp = FFmpegCommandBuilder.buildCompress("in.mp4", "small.mp4", 10.0, 26, 30.0)
        assertEquals(2, cmp.steps.size)
        assertTrue(cmp.steps[0].command.contains("-pass 1"))
        assertTrue(cmp.steps[1].command.contains("-pass 2"))
    }

    @Test
    fun editorialPresetsIncludeGradeFilters() {
        val vox = PresetCatalog.find("vox_media")!!
        val plan = FFmpegCommandBuilder.buildPreset("in.mp4", "vox.mp4", vox, 5.0)
        assertTrue(plan.steps.first().command.contains("vignette=PI/5"))

        val creator = PresetCatalog.find("creator_pro")!!
        val cPlan = FFmpegCommandBuilder.buildPreset("in.mp4", "cp.mp4", creator, 5.0)
        assertTrue(cPlan.steps.first().command.contains("gblur=sigma=22"))
        assertTrue(cPlan.steps.first().command.contains("eq=contrast=1.10"))
    }

    @Test
    fun phase2AndPhase3Builders() {
        val sil = FFmpegCommandBuilder.buildRemoveSilence("in.mp4", "jump.mp4", listOf(0.0 to 1.0, 2.0 to 3.0))
        assertTrue(sil.steps.first().command.contains("concat=n=2:v=1:a=1"))

        val reframe = FFmpegCommandBuilder.buildSmartReframe("in.mp4", "ref.mp4", "9:16", 0.75, 1920, 1080)
        assertTrue(reframe.steps.first().command.contains("crop=608:1080"))

        val stab = FFmpegCommandBuilder.buildStabilize("in.mp4", "stab.mp4")
        assertEquals(2, stab.steps.size)
        assertTrue(stab.steps[0].command.contains("vidstabdetect"))
        assertTrue(stab.steps[1].command.contains("vidstabtransform"))

        val duck = FFmpegCommandBuilder.buildAutoDuck("in.mp4", "bgm.mp3", "duck.mp4")
        assertTrue(duck.steps.first().command.contains("sidechaincompress"))

        val hls = FFmpegCommandBuilder.buildStreamPackage("in.mp4", "/tmp/hls", "hls")
        assertTrue(hls.outputPath.endsWith("index.m3u8"))

        val tl = Timeline(
            name = "nle",
            tracks = listOf(
                Track("v1", "video", listOf(Clip("c1", "main.mp4"))),
                Track("o1", "overlay", listOf(Clip("ov", "logo.png", "image", keyframes = mapOf("x" to listOf(Keyframe(0.0, 10.0), Keyframe(2.0, 200.0)))))),
            ),
        )
        val nle = FFmpegCommandBuilder.buildMultitrackNle(tl, "nle.mp4")
        assertTrue(nle.steps.first().command.contains("between(t,0.000,2.000)"))

        val matrix = FFmpegCommandBuilder.buildExportMatrix("in.mp4", "/tmp/m")
        assertEquals(3, matrix.steps.size)
    }
}
