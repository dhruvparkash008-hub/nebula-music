package com.auramusic.core.network

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.auramusic.core.database.dao.TrackDao
import com.auramusic.core.database.entity.TrackEntity
import com.auramusic.core.model.AudioQuality
import com.auramusic.core.model.DownloadProgress
import com.auramusic.core.model.DownloadStatus
import com.auramusic.core.model.Track
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DownloadProgressStore @Inject constructor() {
    private val _downloads = MutableStateFlow<Map<String, DownloadProgress>>(emptyMap())
    val downloads: StateFlow<Map<String, DownloadProgress>> = _downloads.asStateFlow()

    fun update(progress: DownloadProgress) {
        _downloads.update { current -> current + (progress.trackId to progress) }
    }

    fun remove(trackId: String) {
        _downloads.update { current -> current - trackId }
    }
}

/**
 * WorkManager worker that resolves a track's stream, downloads it in chunks via OkHttp
 * into `filesDir/downloads/<trackId>.audio`, and updates Room's [TrackDao].
 */
@HiltWorker
class DownloadWorker @AssistedInject constructor(
    @Assisted private val appContext: Context,
    @Assisted params: WorkerParameters,
    private val okHttpClient: OkHttpClient,
    private val streamResolver: StreamResolver,
    private val trackDao: TrackDao,
    private val progressStore: DownloadProgressStore,
    private val json: Json
) : CoroutineWorker(appContext, params) {

    companion object {
        const val KEY_TRACK_JSON = "track_json"
        const val KEY_QUALITY = "audio_quality"
        const val KEY_PROGRESS = "progress"
        const val KEY_TRACK_ID = "track_id"
        private const val CHUNK_SIZE_BYTES = 32 * 1024
        private const val MAX_RETRIES = 3

        fun downloadFileForTrack(context: Context, trackId: String): File {
            val dir = File(context.filesDir, "downloads").apply { mkdirs() }
            val safeId = trackId.replace(Regex("""[^a-zA-Z0-9._-]"""), "_")
            return File(dir, "$safeId.audio")
        }
    }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val trackJson = inputData.getString(KEY_TRACK_JSON) ?: return@withContext Result.failure()
        val track = runCatching { json.decodeFromString<Track>(trackJson) }.getOrNull()
            ?: return@withContext Result.failure()
        val qualityName = inputData.getString(KEY_QUALITY) ?: AudioQuality.VERY_HIGH.name
        val quality = runCatching { AudioQuality.valueOf(qualityName) }
            .getOrDefault(AudioQuality.VERY_HIGH)

        val destFile = downloadFileForTrack(appContext, track.id)
        val tempFile = File(destFile.parentFile, "${destFile.name}.tmp")

        progressStore.update(
            DownloadProgress(
                trackId = track.id,
                title = track.title,
                progress = 0f,
                status = DownloadStatus.DOWNLOADING
            )
        )

        try {
            val resolved = streamResolver.resolveStream(track, quality)
            val requestBuilder = Request.Builder()
                .url(resolved.uri)
                .get()
            var hasUserAgent = false
            resolved.headers.forEach { (key, value) ->
                if (key.equals("User-Agent", ignoreCase = true)) hasUserAgent = true
                requestBuilder.header(key, value)
            }
            if (!hasUserAgent) {
                requestBuilder.header(
                    "User-Agent",
                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/141.0.0.0 Safari/537.36"
                )
            }
            val request = requestBuilder.build()

            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("HTTP ${response.code} while downloading ${track.id}")
                }
                val body = response.body ?: throw IOException("Empty response body")
                val totalBytes = body.contentLength()

                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(CHUNK_SIZE_BYTES)
                        var bytesReadTotal = 0L
                        var lastReportedPct = -1

                        while (true) {
                            if (isStopped) {
                                tempFile.delete()
                                progressStore.update(
                                    DownloadProgress(track.id, track.title, 0f, DownloadStatus.FAILED)
                                )
                                return@withContext Result.failure()
                            }
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            bytesReadTotal += read

                            val fraction = if (totalBytes > 0L) {
                                (bytesReadTotal.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                            } else {
                                0.5f
                            }
                            val pct = (fraction * 100).toInt()
                            if (pct != lastReportedPct && (pct - lastReportedPct >= 2 || pct == 100)) {
                                lastReportedPct = pct
                                progressStore.update(
                                    DownloadProgress(
                                        trackId = track.id,
                                        title = track.title,
                                        progress = fraction,
                                        status = DownloadStatus.DOWNLOADING
                                    )
                                )
                                setProgress(
                                    workDataOf(
                                        KEY_TRACK_ID to track.id,
                                        KEY_PROGRESS to fraction
                                    )
                                )
                            }
                        }
                        output.fd.sync()
                    }
                }
            }

            if (destFile.exists()) destFile.delete()
            if (!tempFile.renameTo(destFile)) {
                tempFile.copyTo(destFile, overwrite = true)
                tempFile.delete()
            }

            val existing = trackDao.getById(track.id)
            if (existing == null) {
                trackDao.upsert(
                    TrackEntity.fromModel(
                        track = track.copy(isDownloaded = true),
                        downloadedFilePath = destFile.absolutePath
                    )
                )
            } else {
                trackDao.setDownloaded(
                    id = track.id,
                    downloaded = true,
                    path = destFile.absolutePath
                )
            }

            progressStore.update(
                DownloadProgress(
                    trackId = track.id,
                    title = track.title,
                    progress = 1f,
                    status = DownloadStatus.COMPLETED
                )
            )
            Result.success()
        } catch (e: IOException) {
            tempFile.delete()
            if (runAttemptCount < MAX_RETRIES) {
                Result.retry()
            } else {
                progressStore.update(
                    DownloadProgress(track.id, track.title, 0f, DownloadStatus.FAILED)
                )
                Result.failure()
            }
        } catch (_: Throwable) {
            tempFile.delete()
            progressStore.update(
                DownloadProgress(track.id, track.title, 0f, DownloadStatus.FAILED)
            )
            Result.failure()
        }
    }
}
