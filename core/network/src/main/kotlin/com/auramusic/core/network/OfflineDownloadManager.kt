package com.auramusic.core.network

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.auramusic.core.database.dao.TrackDao
import com.auramusic.core.model.AudioQuality
import com.auramusic.core.model.DownloadProgress
import com.auramusic.core.model.DownloadStatus
import com.auramusic.core.model.Track
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Coordinates offline track downloads using [WorkManager] and exposes live
 * download progress via [downloads].
 */
@Singleton
class OfflineDownloadManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val workManager: WorkManager,
    private val trackDao: TrackDao,
    private val progressStore: DownloadProgressStore,
    private val json: Json
) {
    val downloads: StateFlow<Map<String, DownloadProgress>> = progressStore.downloads

    fun enqueueDownload(track: Track, quality: AudioQuality = AudioQuality.VERY_HIGH) {
        progressStore.update(
            DownloadProgress(
                trackId = track.id,
                title = track.title,
                progress = 0f,
                status = DownloadStatus.QUEUED
            )
        )

        val request = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
            .setInputData(
                workDataOf(
                    DownloadWorker.KEY_TRACK_JSON to json.encodeToString(track),
                    DownloadWorker.KEY_QUALITY to quality.name
                )
            )
            .addTag(workTagFor(track.id))
            .build()

        workManager.enqueueUniqueWork(
            uniqueWorkName(track.id),
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun cancelDownload(trackId: String) {
        workManager.cancelUniqueWork(uniqueWorkName(trackId))
        progressStore.remove(trackId)
    }

    suspend fun removeDownload(trackId: String) = withContext(Dispatchers.IO) {
        workManager.cancelUniqueWork(uniqueWorkName(trackId))
        val file = DownloadWorker.downloadFileForTrack(context, trackId)
        if (file.exists()) {
            file.delete()
        }
        trackDao.setDownloaded(id = trackId, downloaded = false, path = null)
        progressStore.remove(trackId)
    }

    private fun uniqueWorkName(trackId: String): String = "offline_download_$trackId"
    private fun workTagFor(trackId: String): String = "download_$trackId"
}
