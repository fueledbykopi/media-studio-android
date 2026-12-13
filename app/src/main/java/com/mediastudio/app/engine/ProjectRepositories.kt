package com.mediastudio.app.engine

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import com.mediastudio.app.model.EditorProject
import com.mediastudio.app.model.IdeaNote
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class ProjectRepository(private val context: Context) {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = true }
    private val file: File get() = File(context.filesDir, "editor_projects.json")

    fun loadAll(): List<EditorProject> {
        if (!file.exists()) return emptyList()
        return runCatching { json.decodeFromString<List<EditorProject>>(file.readText()) }.getOrDefault(emptyList())
    }

    fun saveProject(project: EditorProject): List<EditorProject> {
        val existing = loadAll().filterNot { it.id == project.id }
        val updated = listOf(project) + existing
        file.writeText(json.encodeToString(updated))
        return updated
    }

    fun deleteProject(projectId: String): List<EditorProject> {
        val updated = loadAll().filterNot { it.id == projectId }
        file.writeText(json.encodeToString(updated))
        return updated
    }
}

class IdeasRepository(private val context: Context) {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = true }
    private val file: File get() = File(context.filesDir, "editor_ideas.json")

    fun loadAll(): List<IdeaNote> {
        if (!file.exists()) {
            val defaults = listOf(
                IdeaNote(
                    id = "idea_1",
                    title = "Viral Hook Formula (3s)",
                    body = "Stop scrolling! Here is the exact 3-step workflow I use to edit Reels in under 5 minutes using Vox-style highlighters and kinetic captions.",
                    tag = "Hook",
                    updatedAt = "Starter",
                ),
                IdeaNote(
                    id = "idea_2",
                    title = "Vox Explainer Script",
                    body = "78% of mobile viewers watch vertical video without sound for the first 2 seconds. That is why bold visual hooks and kinetic word highlights boost retention by 3.4x.",
                    tag = "Teleprompter",
                    updatedAt = "Starter",
                ),
            )
            file.writeText(json.encodeToString(defaults))
            return defaults
        }
        return runCatching { json.decodeFromString<List<IdeaNote>>(file.readText()) }.getOrDefault(emptyList())
    }

    fun saveNote(note: IdeaNote): List<IdeaNote> {
        val existing = loadAll().filterNot { it.id == note.id }
        val updated = listOf(note) + existing
        file.writeText(json.encodeToString(updated))
        return updated
    }

    fun deleteNote(noteId: String): List<IdeaNote> {
        val updated = loadAll().filterNot { it.id == noteId }
        file.writeText(json.encodeToString(updated))
        return updated
    }
}

class VoiceoverRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null

    fun startRecording(): Result<File> = runCatching {
        val dir = File(context.cacheDir, "voiceovers").apply { mkdirs() }
        val out = File(dir, "vo_${System.currentTimeMillis()}.m4a")
        val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        rec.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioEncodingBitRate(128_000)
            setAudioSamplingRate(44_100)
            setOutputFile(out.absolutePath)
            prepare()
            start()
        }
        recorder = rec
        outputFile = out
        out
    }

    fun stopRecording(): File? {
        runCatching {
            recorder?.stop()
            recorder?.release()
        }
        recorder = null
        return outputFile
    }
}
