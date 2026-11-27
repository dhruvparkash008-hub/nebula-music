package com.auramusic.core.audio

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheKeyFactory
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import com.auramusic.core.model.AudioQuality
import com.auramusic.core.model.Track
import com.auramusic.core.network.StreamResolver
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@OptIn(UnstableApi::class)
@Singleton
class AudioCacheManager @Inject constructor(
    @ApplicationContext context: Context,
    @AudioOkHttpClient okHttpClient: OkHttpClient,
    private val streamResolver: StreamResolver
) {
    private val cacheDir = File(context.cacheDir, CACHE_DIR_NAME)
    private val databaseProvider = StandaloneDatabaseProvider(context)
    private val cacheEvictor = LeastRecentlyUsedCacheEvictor(MAX_CACHE_SIZE_BYTES)
    private val simpleCache = SimpleCache(cacheDir, cacheEvictor, databaseProvider)

    private val trackKeyFactory = CacheKeyFactory { dataSpec ->
        dataSpec.key ?: dataSpec.uri.toString()
    }

    private val okHttpDataSourceFactory = OkHttpDataSource.Factory(okHttpClient)

    private val downloadCacheDataSourceFactory = CacheDataSource.Factory()
        .setCache(simpleCache)
        .setUpstreamDataSourceFactory(okHttpDataSourceFactory)
        .setCacheKeyFactory(trackKeyFactory)
        .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var preCacheJob: Job? = null

    fun createCacheDataSourceFactory(upstreamFactory: DataSource.Factory): CacheDataSource.Factory {
        return CacheDataSource.Factory()
            .setCache(simpleCache)
            .setUpstreamDataSourceFactory(upstreamFactory)
            .setCacheKeyFactory(trackKeyFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    /**
     * Pre-fetches the first [PRE_CACHE_BYTES] (1.5 MB) of the next [maxCount] upcoming tracks
     * in the queue keyed by [Track.id], so track skipping is instant and stutter-free.
     */
    fun preCacheUpcoming(
        tracks: List<Track>,
        quality: AudioQuality,
        maxCount: Int = DEFAULT_PRE_CACHE_COUNT
    ) {
        preCacheJob?.cancel()
        if (maxCount <= 0 || tracks.isEmpty()) return

        val targets = tracks.take(maxCount)
        preCacheJob = scope.launch {
            for (track in targets) {
                ensureActive()
                if (!track.localUri.isNullOrBlank()) continue
                if (isTrackPartiallyCached(track.id)) continue

                runCatching {
                    val resolved = streamResolver.resolveStream(track, quality)
                    val dataSpec = DataSpec.Builder()
                        .setUri(Uri.parse(resolved.uri))
                        .setKey(track.id)
                        .setLength(PRE_CACHE_BYTES)
                        .build()

                    val dataSource = downloadCacheDataSourceFactory.createDataSourceForDownloading()
                    val writer = CacheWriter(dataSource, dataSpec, null, null)
                    writer.cache()
                }
            }
        }
    }

    fun isTrackPartiallyCached(trackId: String): Boolean {
        return runCatching {
            simpleCache.isCached(trackId, 0L, PRE_CACHE_BYTES)
        }.getOrDefault(false)
    }

    fun getCacheSizeBytes(): Long = simpleCache.cacheSpace

    fun clearCache() {
        runCatching {
            simpleCache.keys.toList().forEach { key ->
                simpleCache.removeResource(key)
            }
        }
    }

    fun release() {
        preCacheJob?.cancel()
        scope.cancel()
        runCatching { simpleCache.release() }
        runCatching { databaseProvider.close() }
    }

    companion object {
        private const val CACHE_DIR_NAME = "aura_audio_cache"
        private const val MAX_CACHE_SIZE_BYTES = 512L * 1024L * 1024L // 512 MB
        private const val PRE_CACHE_BYTES = 1_572_864L // 1.5 MB
        private const val DEFAULT_PRE_CACHE_COUNT = 3
    }
}
