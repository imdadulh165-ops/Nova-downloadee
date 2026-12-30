package com.example.data.download

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.data.local.DownloadEntity
import com.example.data.local.NovaDao
import com.example.data.model.DownloadStatus
import com.example.data.model.DownloadTask
import com.example.data.model.MediaKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class DownloadEngine(
    private val context: Context,
    private val dao: NovaDao,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jobs = ConcurrentHashMap<String, Job>()
    private val referers = ConcurrentHashMap<String, String>()
    private val liveProgress = MutableStateFlow<Map<String, LiveStats>>(emptyMap())

    data class LiveStats(
        val downloadedBytes: Long,
        val totalBytes: Long,
        val speedBytesPerSec: Long
    )

    val downloads: Flow<List<DownloadTask>> =
        combine(dao.observeDownloads(), liveProgress) { entities, statsMap ->
            entities.map { entity ->
                val live = statsMap[entity.id]
                if (live != null && entity.status == DownloadStatus.DOWNLOADING.name) {
                    entity.toTask(speedBytesPerSec = live.speedBytesPerSec).copy(
                        downloadedBytes = live.downloadedBytes,
                        totalBytes = live.totalBytes
                    )
                } else {
                    entity.toTask(0L)
                }
            }
        }

    fun enqueue(
        title: String,
        subtitle: String,
        url: String,
        kind: MediaKind,
        fileExtension: String,
        coverUrl: String = "",
        referer: String = ""
    ): DownloadTask {
        val safeName = sanitizeFileName(title)
        val ext = fileExtension.trimStart('.').ifBlank {
            when (kind) {
                MediaKind.VIDEO -> "mp4"
                MediaKind.AUDIO -> "mp3"
                MediaKind.FILE -> "bin"
            }
        }
        val fileName = "${safeName}_${System.currentTimeMillis() % 10000}.$ext"
        val mime = when (ext.lowercase()) {
            "mp4", "m4v" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            "mp3" -> "audio/mpeg"
            "m4a", "mp4a" -> "audio/mp4"
            "aac" -> "audio/aac"
            "flac" -> "audio/flac"
            "srt" -> "application/x-subrip"
            else -> "application/octet-stream"
        }
        val task = DownloadTask(
            id = UUID.randomUUID().toString(),
            title = title,
            subtitle = subtitle,
            url = url,
            fileName = fileName,
            kind = kind,
            coverUrl = coverUrl,
            mimeType = mime,
            status = DownloadStatus.QUEUED
        )
        startTask(task, referer)
        return task
    }

    fun retry(task: DownloadTask) {
        if (jobs[task.id]?.isActive == true) return
        val reset = task.copy(
            status = DownloadStatus.QUEUED,
            downloadedBytes = 0,
            errorMessage = ""
        )
        val savedReferer = referers[task.id].orEmpty().ifBlank {
            if (task.url.contains("hakunaymatata", ignoreCase = true) ||
                task.url.contains("aoneroom", ignoreCase = true)
            ) {
                "https://videodownloader.site/"
            } else ""
        }
        startTask(reset, referer = savedReferer)
    }

    fun cancel(taskId: String) {
        jobs.remove(taskId)?.cancel()
    }

    fun delete(task: DownloadTask) {
        jobs.remove(task.id)?.cancel()
        referers.remove(task.id)
        scope.launch {
            if (task.localPath.isNotBlank()) {
                runCatching { File(task.localPath).delete() }
            }
            if (task.mediaStoreUri.isNotBlank()) {
                runCatching { context.contentResolver.delete(Uri.parse(task.mediaStoreUri), null, null) }
            }
            dao.deleteDownload(task.id)
            liveProgress.update { it - task.id }
        }
    }

    fun clearFinished() {
        scope.launch { dao.clearFinishedDownloads() }
    }

    private fun startTask(task: DownloadTask, referer: String) {
        if (referer.isNotBlank()) {
            referers[task.id] = referer
        }
        val job = scope.launch {
            var tempFile: File? = null
            try {
                dao.upsertDownload(DownloadEntity.fromTask(task.copy(status = DownloadStatus.DOWNLOADING)))

                val reqBuilder = Request.Builder().url(task.url)
                if (referer.isNotBlank()) {
                    com.example.data.remote.OmniSaveClient.applyBrowserMediaHeaders(reqBuilder)
                        .header("Referer", referer)
                } else {
                    reqBuilder.header("User-Agent", "Mozilla/5.0 (Linux; Android 14) NovaDownloader/1.0")
                }

                client.newCall(reqBuilder.build()).execute().use { res ->
                    if (!res.isSuccessful) {
                        throw IllegalStateException("Server returned HTTP ${res.code}")
                    }
                    val body = res.body ?: throw IllegalStateException("Empty response body")
                    val total = body.contentLength().coerceAtLeast(0L)
                    val targetDir = File(
                        context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
                        "Nova"
                    ).apply { mkdirs() }
                    val outFile = File(targetDir, task.fileName)
                    tempFile = outFile

                    var downloaded = 0L
                    var lastEmit = System.currentTimeMillis()
                    var bytesSinceEmit = 0L
                    val buf = ByteArray(16 * 1024)

                    body.byteStream().use { input ->
                        FileOutputStream(outFile).use { output ->
                            while (true) {
                                val read = input.read(buf)
                                if (read == -1) break
                                output.write(buf, 0, read)
                                downloaded += read
                                bytesSinceEmit += read

                                val now = System.currentTimeMillis()
                                val elapsed = now - lastEmit
                                if (elapsed >= 350L) {
                                    val speed = (bytesSinceEmit * 1000L) / elapsed.coerceAtLeast(1L)
                                    liveProgress.update {
                                        it + (task.id to LiveStats(downloaded, total, speed))
                                    }
                                    lastEmit = now
                                    bytesSinceEmit = 0L
                                }
                            }
                            output.flush()
                        }
                    }

                    val mediaUri = exportToPublicDownloads(outFile, task.fileName, task.mimeType)
                    val done = task.copy(
                        localPath = outFile.absolutePath,
                        mediaStoreUri = mediaUri?.toString().orEmpty(),
                        downloadedBytes = downloaded,
                        totalBytes = if (total > 0) total else downloaded,
                        speedBytesPerSec = 0L,
                        status = DownloadStatus.COMPLETED,
                        errorMessage = ""
                    )
                    dao.upsertDownload(DownloadEntity.fromTask(done))
                }
            } catch (_: CancellationException) {
                runCatching { tempFile?.delete() }
                dao.upsertDownload(
                    DownloadEntity.fromTask(
                        task.copy(status = DownloadStatus.CANCELLED, errorMessage = "Cancelled")
                    )
                )
            } catch (e: Exception) {
                runCatching { tempFile?.delete() }
                dao.upsertDownload(
                    DownloadEntity.fromTask(
                        task.copy(
                            status = DownloadStatus.FAILED,
                            errorMessage = e.message ?: "Download failed"
                        )
                    )
                )
            } finally {
                liveProgress.update { it - task.id }
                jobs.remove(task.id)
            }
        }
        jobs[task.id] = job
    }

    private fun exportToPublicDownloads(file: File, fileName: String, mimeType: String): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Nova")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
            resolver.openOutputStream(uri)?.use { out ->
                file.inputStream().use { inp -> inp.copyTo(out) }
            }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri
        }.getOrNull()
    }

    private fun sanitizeFileName(raw: String): String {
        val cleaned = raw.replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_").trim('_')
        return cleaned.take(48).ifBlank { "nova_media" }
    }
}
