package com.mediastudio.app

import com.mediastudio.app.engine.NleProjectCompiler
import com.mediastudio.app.model.AudioLayerItem
import com.mediastudio.app.model.ColorAdjustments
import com.mediastudio.app.model.EditorProject
import com.mediastudio.app.model.ExportSettings
import com.mediastudio.app.model.Keyframe
import com.mediastudio.app.model.OverlayItem
import com.mediastudio.app.model.TextLayerItem
import com.mediastudio.app.model.VideoClipItem
import com.mediastudio.app.model.VideoFxItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorProjectCompilerTest {

    @Test
    fun editorProjectUndoRedoAndDuration() {
        val base = EditorProject(
            name = "Edits Reel",
            videoClips = listOf(
                VideoClipItem(sourcePath = "a.mp4", displayName = "a", durationSec = 4.0, speed = 2.0, transitionOut = "fade", transitionDurSec = 0.5),
                VideoClipItem(sourcePath = "b.mp4", displayName = "b", durationSec = 3.0),
            ),
        )
        assertEquals(4.5, base.totalDurationSec, 0.05)

        val updated = base.withSnapshot { it.copy(aspectRatio = "16:9") }
        assertEquals("16:9", updated.aspectRatio)
        val undone = updated.undo()
        assertNotNull(undone)
        assertEquals("9:16", undone!!.aspectRatio)
        val redone = undone.redo()
        assertNotNull(redone)
        assertEquals("16:9", redone!!.aspectRatio)
    }

    @Test
    fun compileFullCapCutAndEditsTimeline() {
        val proj = EditorProject(
            name = "Full Pro Edit",
            aspectRatio = "9:16",
            fitMode = "blur_bg",
            videoClips = listOf(
                VideoClipItem(sourcePath = "clip1.mp4", displayName = "c1", durationSec = 5.0, trimStartSec = 0.5, trimEndSec = 4.5, speed = 1.5, transitionOut = "wipeleft", transitionDurSec = 0.5),
                VideoClipItem(sourcePath = "clip2.mp4", displayName = "c2", durationSec = 3.0, rotateDeg = 90, hflip = true),
            ),
            overlays = listOf(
                OverlayItem(
                    sourcePath = "gs.mp4",
                    displayName = "greenscreen",
                    isImage = false,
                    chromaKeyEnabled = true,
                    keyframesX = listOf(Keyframe(0.0, 40.0), Keyframe(2.0, 400.0, "spring")),
                )
            ),
            textLayers = listOf(
                TextLayerItem(text = "Vox Highlight!", stylePreset = "vox_highlight", startSec = 0.0, endSec = 2.5),
                TextLayerItem(text = "", stylePreset = "progress_bar"),
            ),
            audioLayers = listOf(
                AudioLayerItem(sourcePath = "voice.m4a", displayName = "VO", voiceEffect = "deep", autoDuck = true, isVoiceover = true),
            ),
            colorAdjust = ColorAdjustments(contrast = 1.12, saturation = 1.15, presetKey = "vox_media"),
            effects = listOf(VideoFxItem(fxType = "film_grain", intensity = 0.7, startSec = 0.0, endSec = 3.0)),
            exportSettings = ExportSettings(resolution = "1080p", fps = 30, format = "mp4", loudnormEnabled = true, denoiseStrength = "medium", stripMetadata = true),
        )

        val plan = NleProjectCompiler.compile(proj, "out_pro.mp4")
        val cmd = plan.steps.first().command
        assertTrue(cmd.contains("xfade=transition=wipeleft"))
        assertTrue(cmd.contains("chromakey="))
        assertTrue(cmd.contains("0xFACC15"))
        assertTrue(cmd.contains("sidechaincompress"))
        assertTrue(cmd.contains("loudnorm=I=-14.0"))
        assertTrue(cmd.contains("afftdn=nf=-25"))
        assertTrue(cmd.contains("-map_metadata -1"))

        val matrixProj = proj.copy(exportSettings = proj.exportSettings.copy(multiRatioMatrix = true))
        val matrixPlan = NleProjectCompiler.compile(matrixProj, "out_pro.mp4", "/tmp/matrix")
        assertEquals(3, matrixPlan.steps.size)
    }
}
