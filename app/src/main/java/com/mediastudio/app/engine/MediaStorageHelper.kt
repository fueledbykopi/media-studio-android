package com.mediastudio.app.engine

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import java.io.File
import java.io.FileOutputStream

class MediaStorageHelper(private val context: Context) {

    fun importUriToCache(uri: Uri): File {
        val displayName = queryDisplayName(uri) ?: "media_${System.currentTimeMillis()}.mp4"
        val safeName = displayName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val importDir = File(context.cacheDir, "imports").apply { mkdirs() }
        val target = File(importDir, safeName)
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(target).use { out ->
                input.copyTo(out)
            }
        } ?: error("Cannot read selected media URI")
        return target
    }

    fun queryDisplayName(uri: Uri): String? {
        if (uri.scheme == "file") return uri.lastPathSegment
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return cursor.getString(idx)
            }
        }
        return uri.lastPathSegment
    }

    fun workingOutputFile(sourcePath: String, suffix: String, ext: String? = null): File {
        val srcFile = File(sourcePath)
        val stem = srcFile.nameWithoutExtension.ifBlank { "media_studio" }
        val chosenExt = ext ?: srcFile.extension.ifBlank { "mp4" }
        val workDir = File(context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir, "renders").apply { mkdirs() }
        return File(workDir, "${stem}_${suffix}_${System.currentTimeMillis() % 10000}.$chosenExt")
    }

    fun workingOutputDir(name: String): File =
        File(context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir, "${name}_${System.currentTimeMillis() % 10000}").apply { mkdirs() }

    /**
     * Publishes a rendered file to Android's Downloads/MediaStudio folder via MediaStore (API 29+)
     * or public Download directory (API 26-28) so it appears immediately in the File Manager.
     */
    fun publishToDownloads(renderedFile: File): String {
        if (!renderedFile.exists()) return renderedFile.absolutePath
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val mime = when (renderedFile.extension.lowercase()) {
                "mp3" -> "audio/mpeg"
                "wav" -> "audio/wav"
                "gif" -> "image/gif"
                "jpg", "jpeg" -> "image/jpeg"
                "png" -> "image/png"
                "webm" -> "video/webm"
                "mkv" -> "video/x-matroska"
                else -> "video/mp4"
            }
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, renderedFile.name)
                put(MediaStore.Downloads.MIME_TYPE, mime)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/MediaStudio")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                resolver.openOutputStream(uri)?.use { out ->
                    renderedFile.inputStream().use { inp -> inp.copyTo(out) }
                }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                return "Download/MediaStudio/${renderedFile.name}"
            }
        }
        val dlDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "MediaStudio").apply { mkdirs() }
        val dest = File(dlDir, renderedFile.name)
        renderedFile.copyTo(dest, overwrite = true)
        MediaScannerConnection.scanFile(context, arrayOf(dest.absolutePath), null, null)
        return dest.absolutePath
    }

    fun listRecentOutputs(): List<File> {
        val workDir = File(context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir, "renders")
        if (!workDir.exists()) return emptyList()
        return workDir.listFiles()
            ?.filter { it.isFile }
            ?.sortedByDescending { it.lastModified() }
            ?.take(25)
            ?: emptyList()
    }

    fun extractVideoFrame(path: String, timeSec: Double): Bitmap? {
        return runCatching {
            val retriever = MediaMetadataRetriever()
            retriever.setDataSource(path)
            val bmp = retriever.getFrameAtTime((timeSec * 1_000_000).toLong(), MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            retriever.release()
            bmp
        }.getOrNull()
    }
}
