package com.auramusic.core.network.addons

import com.auramusic.core.model.Track
import com.auramusic.core.network.AddonResolutionOutcome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AddonStreamResolver @Inject constructor(
    private val repository: AddonRepository,
    private val validator: AddonValidator,
    private val protocolAdapter: BitChordProtocolAdapter,
    private val searchEngine: AddonSearchEngine,
    private val okHttpClient: OkHttpClient
) {
    private val _upgradeProgress = MutableStateFlow<AddonUpgradeProgress>(AddonUpgradeProgress.Idle)
    val upgradeProgress: StateFlow<AddonUpgradeProgress> = _upgradeProgress.asStateFlow()

    private val proberClient: OkHttpClient by lazy {
        okHttpClient.newBuilder()
            .callTimeout(5, TimeUnit.SECONDS)
            .build()
    }

    suspend fun resolveLossless(track: Track): AddonResolutionOutcome = withContext(Dispatchers.IO) {
        val records = repository.getSnapshotRecords()
        if (records.isEmpty()) {
            return@withContext AddonResolutionOutcome.NoAddonConfigured
        }
        val enabled = records.filter { it.addon.enabled && it.addon.endpointUrl.isNotBlank() }
            .sortedBy { it.addon.priority }
        if (enabled.isEmpty()) {
            return@withContext AddonResolutionOutcome.AllAddonsDisabled
        }

        _upgradeProgress.value = AddonUpgradeProgress.SearchingSources
        val query = searchEngine.buildCleanQuery(track)
        val semaphore = Semaphore(3)

        val searchResults = coroutineScope {
            enabled.map { rec ->
                async {
                    semaphore.withPermit {
                        val baseUrl = validator.normalizeBaseUrl(rec.addon.endpointUrl)
                        if (baseUrl.isBlank() || !validator.isSafeEndpointUrl(baseUrl)) {
                            return@withPermit rec to ProtocolSearchResult.NetworkFailure("Invalid or insecure URL")
                        }
                        val manifest = rec.manifest ?: (validator.discoverAndValidate(baseUrl) as? AddonValidationResult.Valid)?.manifest
                        val quality = manifest?.supportedQualityValues()
                            ?.firstOrNull { it.contains("lossless", ignoreCase = true) }
                            ?: "lossless"
                        rec to protocolAdapter.search(baseUrl, query, quality)
                    }
                }
            }.awaitAll()
        }

        _upgradeProgress.value = AddonUpgradeProgress.MatchingRecording
        var lastFailure: AddonResolutionOutcome = AddonResolutionOutcome.TrackNotFound("Addons", query)

        for ((rec, result) in searchResults) {
            when (result) {
                is ProtocolSearchResult.Tracks -> {
                    val match = searchEngine.pickBestMatch(track, result.tracks)
                    if (match == null) {
                        lastFailure = AddonResolutionOutcome.TrackNotFound(rec.addon.name, query)
                        continue
                    }
                    _upgradeProgress.value = AddonUpgradeProgress.ResolvingStream
                    val baseUrl = validator.normalizeBaseUrl(rec.addon.endpointUrl)
                    val quality = rec.manifest?.supportedQualityValues()
                        ?.firstOrNull { it.contains("lossless", ignoreCase = true) }
                        ?: "lossless"
                    when (val streamRes = protocolAdapter.resolveStream(baseUrl, match.track.id, quality)) {
                        is ProtocolStreamResult.Stream -> {
                            val stream = streamRes.stream
                            if (!stream.isLossless) {
                                lastFailure = AddonResolutionOutcome.LosslessUnavailable(
                                    rec.addon.name,
                                    "Stream codec is ${stream.codec}, not lossless."
                                )
                                continue
                            }
                            if (!probePlayable(stream.uri, stream.headers)) {
                                lastFailure = AddonResolutionOutcome.InvalidStreamUrl(rec.addon.name, stream.uri)
                                continue
                            }
                            repository.updateHealth(rec.addon.id, AddonHealthStatus.HEALTHY, null)
                            _upgradeProgress.value = AddonUpgradeProgress.PreparingPlayback
                            return@withContext AddonResolutionOutcome.Success(stream)
                        }
                        is ProtocolStreamResult.Error -> {
                            val health = when (streamRes.status) {
                                401, 403 -> AddonHealthStatus.UNAUTHORIZED
                                429 -> AddonHealthStatus.DEGRADED
                                404 -> AddonHealthStatus.UNSUPPORTED
                                null -> AddonHealthStatus.UNAVAILABLE
                                else -> AddonHealthStatus.DEGRADED
                            }
                            repository.updateHealth(rec.addon.id, health, streamRes.message)
                            lastFailure = if (streamRes.isUnsupportedCodec) {
                                AddonResolutionOutcome.LosslessUnavailable(rec.addon.name, streamRes.message)
                            } else if (streamRes.status != null) {
                                AddonResolutionOutcome.UnsupportedApi(rec.addon.name, streamRes.status)
                            } else {
                                AddonResolutionOutcome.EndpointUnavailable(rec.addon.name, streamRes.message)
                            }
                        }
                    }
                }
                is ProtocolSearchResult.HttpError -> {
                    val health = when (result.status) {
                        401, 403 -> AddonHealthStatus.UNAUTHORIZED
                        429 -> AddonHealthStatus.DEGRADED
                        else -> AddonHealthStatus.UNSUPPORTED
                    }
                    repository.updateHealth(rec.addon.id, health, result.message)
                    lastFailure = AddonResolutionOutcome.UnsupportedApi(rec.addon.name, result.status)
                }
                is ProtocolSearchResult.NetworkFailure -> {
                    repository.updateHealth(rec.addon.id, AddonHealthStatus.UNAVAILABLE, result.message)
                    lastFailure = AddonResolutionOutcome.EndpointUnavailable(rec.addon.name, result.message)
                }
            }
        }

        lastFailure
    }

    fun reportUpgraded(codec: String, sampleRateHz: Int, bitDepth: Int) {
        _upgradeProgress.value = AddonUpgradeProgress.Upgraded(codec, sampleRateHz, bitDepth)
    }

    fun reportFailed(title: String, reason: String) {
        _upgradeProgress.value = AddonUpgradeProgress.Failed(title, reason)
    }

    fun resetProgress() {
        _upgradeProgress.value = AddonUpgradeProgress.Idle
    }

    private fun probePlayable(url: String, headers: Map<String, String>): Boolean {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", "NebulaMusic/3.0 (Android)")
            .header("Range", "bytes=0-1")
            .get()
        headers.forEach { (k, v) -> builder.header(k, v) }
        return runCatching {
            proberClient.newCall(builder.build()).execute().use { resp ->
                val ok = resp.code in 200..299 || resp.code == 416
                val ct = resp.header("Content-Type").orEmpty()
                ok && !ct.startsWith("text/html", ignoreCase = true)
            }
        }.getOrDefault(false)
    }
}
