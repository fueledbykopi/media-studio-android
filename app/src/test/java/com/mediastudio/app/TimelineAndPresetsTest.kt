package com.mediastudio.app

import com.mediastudio.app.model.Clip
import com.mediastudio.app.model.PresetCatalog
import com.mediastudio.app.model.Timeline
import com.mediastudio.app.model.ToolId
import com.mediastudio.app.model.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineAndPresetsTest {

    @Test
    fun timelineSerializationAndUndoRedo() {
        val tl = Timeline(
            name = "demo",
            tracks = listOf(Track("v1", "video", listOf(Clip("c1", "a.mp4")))),
        )
        val edited = tl.withSnapshot { it.copy(name = "edited") }
        val restored = edited.undo()
        assertNotNull(restored)
        assertEquals("demo", restored!!.name)

        val redone = restored.redo()
        assertNotNull(redone)
        assertEquals("edited", redone!!.name)

        val json = restored.toJson()
        val decoded = Timeline.fromJson(json)
        assertEquals("demo", decoded.name)
        assertEquals(1, decoded.tracks.size)
    }

    @Test
    fun all18PresetsAndAllToolsExist() {
        assertEquals(18, PresetCatalog.all.size)
        assertEquals(13, PresetCatalog.remotionThemes.size)
        assertTrue(ToolId.entries.size >= 40)
    }
}
