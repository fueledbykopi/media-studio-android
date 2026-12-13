package com.mediastudio.app.engine

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.mediastudio.app.model.JobStatus
import com.mediastudio.app.model.RenderJob
import com.mediastudio.app.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

private val Context.studioDataStore by preferencesDataStore(name = "media_studio_prefs")

data class StudioSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val hwAccelEnabled: Boolean = true,
    val githubRepo: String = "fueledbykopi/media-studio",
    val githubToken: String = "",
    val whisperProvider: String = "groq",
    val whisperApiKey: String = "",
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val HW_ACCEL = booleanPreferencesKey("hw_accel")
        val GH_REPO = stringPreferencesKey("github_repo")
        val GH_TOKEN = stringPreferencesKey("github_token")
        val WHISPER_PROVIDER = stringPreferencesKey("whisper_provider")
        val WHISPER_KEY = stringPreferencesKey("whisper_key")
    }

    val settingsFlow: Flow<StudioSettings> = context.studioDataStore.data.map { prefs ->
        StudioSettings(
            themeMode = runCatching { ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: "SYSTEM") }.getOrDefault(ThemeMode.SYSTEM),
            hwAccelEnabled = prefs[Keys.HW_ACCEL] ?: true,
            githubRepo = prefs[Keys.GH_REPO] ?: "fueledbykopi/media-studio",
            githubToken = prefs[Keys.GH_TOKEN] ?: "",
            whisperProvider = prefs[Keys.WHISPER_PROVIDER] ?: "groq",
            whisperApiKey = prefs[Keys.WHISPER_KEY] ?: "",
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.studioDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setHwAccel(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.HW_ACCEL] = enabled }
    }

    suspend fun setCloudConfig(repo: String, token: String) {
        context.studioDataStore.edit {
            it[Keys.GH_REPO] = repo.trim()
            it[Keys.GH_TOKEN] = token.trim()
        }
    }

    suspend fun setWhisperConfig(provider: String, apiKey: String) {
        context.studioDataStore.edit {
            it[Keys.WHISPER_PROVIDER] = provider
            it[Keys.WHISPER_KEY] = apiKey.trim()
        }
    }
}

class SegmentCacheManager(private val context: Context) {
    private val cacheDir: File
        get() = File(context.cacheDir, "segment_cache").apply { mkdirs() }

    fun stats(): Pair<Int, Long> {
        val files = cacheDir.listFiles()?.filter { it.isFile } ?: emptyList()
        return files.size to files.sumOf { it.length() }
    }

    fun clear(): Int {
        val files = cacheDir.listFiles()?.filter { it.isFile } ?: emptyList()
        var removed = 0
        files.forEach { if (it.delete()) removed++ }
        return removed
    }
}

class JobQueueRepository(private val context: Context) {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }
    private val queueFile: File
        get() = File(context.filesDir, "render_queue.json")

    fun load(): List<RenderJob> {
        if (!queueFile.exists()) return emptyList()
        return runCatching {
            json.decodeFromString<List<RenderJob>>(queueFile.readText())
        }.getOrDefault(emptyList())
    }

    fun save(jobs: List<RenderJob>) {
        queueFile.writeText(json.encodeToString(jobs))
    }

    fun updateStatus(jobId: String, status: JobStatus, error: String? = null): List<RenderJob> {
        val updated = load().map { j ->
            if (j.id == jobId) j.copy(status = status, errorMessage = error) else j
        }
        save(updated)
        return updated
    }
}
