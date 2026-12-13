package com.mediastudio.app.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

class CloudRemotionClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(90, TimeUnit.SECONDS)
        .build()

    suspend fun dispatchRemotionRender(
        repo: String,
        token: String,
        mode: String,
        composition: String,
        ratio: String,
        theme: String,
        title: String,
        subtitle: String,
        eyebrow: String,
        watermark: String,
        crf: String = "18",
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanRepo = repo.trim().removePrefix("https://github.com/").trim('/')
            require(cleanRepo.contains('/')) { "Repo must be 'owner/name' (e.g. fueledbykopi/media-studio)" }
            require(token.isNotBlank()) { "GitHub Personal Access Token is required in Settings" }

            val inputs = JSONObject().apply {
                put("mode", mode)
                put("composition", composition)
                put("ratio", ratio)
                put("theme", theme)
                put("title", title)
                put("subtitle", subtitle)
                put("eyebrow", eyebrow)
                put("watermark", watermark)
                put("crf", crf)
            }
            val payload = JSONObject().apply {
                put("ref", "main")
                put("inputs", inputs)
            }

            val req = Request.Builder()
                .url("https://api.github.com/repos/$cleanRepo/actions/workflows/render.yml/dispatches")
                .addHeader("Authorization", "Bearer ${token.trim()}")
                .addHeader("Accept", "application/vnd.github+json")
                .addHeader("X-GitHub-Api-Version", "2022-11-28")
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val errBody = resp.body?.string().orEmpty()
                    error("GitHub API ${resp.code}: $errBody")
                }
            }
            "Cloud render dispatched to $cleanRepo ($composition • $theme • $ratio)"
        }
    }

    suspend fun transcribeWhisperApi(
        audioFile: File,
        provider: String,
        apiKey: String,
        language: String = "",
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(apiKey.isNotBlank()) { "Whisper API key is required in Settings" }
            val isGroq = provider.equals("groq", ignoreCase = true)
            val url = if (isGroq) {
                "https://api.groq.com/openai/v1/audio/transcriptions"
            } else {
                "https://api.openai.com/v1/audio/transcriptions"
            }
            val model = if (isGroq) "whisper-large-v3-turbo" else "whisper-1"

            val bodyBuilder = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("model", model)
                .addFormDataPart("response_format", "srt")
                .addFormDataPart("file", audioFile.name, audioFile.asRequestBody("audio/mpeg".toMediaType()))
            if (language.isNotBlank()) {
                bodyBuilder.addFormDataPart("language", language.trim())
            }

            val req = Request.Builder()
                .url(url)
                .addHeader("Authorization", "Bearer ${apiKey.trim()}")
                .post(bodyBuilder.build())
                .build()

            client.newCall(req).execute().use { resp ->
                val txt = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("Whisper API ${resp.code}: $txt")
                txt
            }
        }
    }
}
