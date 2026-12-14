package com.auramusic.core.network.addons

import com.auramusic.core.network.ResolvedStream
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton

sealed class ProtocolSearchResult {
    data class Tracks(val tracks: List<AddonSearchTrack>) : ProtocolSearchResult()
    data class HttpError(val status: Int, val message: String) : ProtocolSearchResult()
    data class NetworkFailure(val message: String) : ProtocolSearchResult()
}

sealed class ProtocolStreamResult {
    data class Stream(val stream: ResolvedStream) : ProtocolStreamResult()
    data class Error(val status: Int?, val message: String, val isUnsupportedCodec: Boolean = false) : ProtocolStreamResult()
}

/**
 * Implements the documented BitChord Addon HTTP protocol:
 * - GET /manifest.json (handled by AddonValidator)
 * - GET /search?q={query}&quality={quality}
 * - GET /stream/{encodedTrackId}?quality={quality}
 */
@Singleton
class BitChordProtocolAdapter @Inject constructor(
    private val httpClient: HttpClient,
    private val json: Json,
    private val cache: AddonCache,
    private val validator: AddonValidator
) {
    companion object {
        private const val USER_AGENT = "NebulaMusic/3.0 (Android)"
        private const val SEARCH_TIMEOUT_MS = 7000L
        private const val STREAM_TIMEOUT_MS = 7500L
    }

    suspend fun search(
        baseUrl: String,
        query: String,
        quality: String = "lossless"
    ): ProtocolSearchResult {
        val cacheKey = "$baseUrl|$quality|${query.lowercase().trim()}"
        cache.getSearch(cacheKey)?.let { return ProtocolSearchResult.Tracks(it) }

        val result = withTimeoutOrNull(SEARCH_TIMEOUT_MS) {
            runCatching {
                val response = httpClient.get("$baseUrl/search") {
                    header(HttpHeaders.UserAgent, USER_AGENT)
                    parameter("q", query)
                    parameter("quality", quality)
                }
                when (response.status.value) {
                    in 200..299 -> {
                        val body = response.bodyAsText().trim()
                        val tracks = parseSearchTracks(body)
                            ?: return@runCatching ProtocolSearchResult.HttpError(
                                200,
                                "Invalid JSON returned from /search"
                            )
                        cache.putSearch(cacheKey, tracks)
                        ProtocolSearchResult.Tracks(tracks)
                    }
                    400 -> ProtocolSearchResult.HttpError(400, "Invalid search request (HTTP 400)")
                    401 -> ProtocolSearchResult.HttpError(401, "Addon authentication required (HTTP 401)")
                    403 -> ProtocolSearchResult.HttpError(403, "Access forbidden by addon (HTTP 403)")
                    404 -> ProtocolSearchResult.HttpError(404, "Search endpoint or track not found (HTTP 404)")
                    429 -> ProtocolSearchResult.HttpError(429, "Addon rate limit exceeded (HTTP 429)")
                    in 500..599 -> ProtocolSearchResult.HttpError(response.status.value, "Addon server failure (HTTP ${response.status.value})")
                    else -> ProtocolSearchResult.HttpError(response.status.value, "Unexpected HTTP ${response.status.value}")
                }
            }.getOrElse { err ->
                ProtocolSearchResult.NetworkFailure(err.message ?: "Network error during search")
            }
        }
        return result ?: ProtocolSearchResult.NetworkFailure("Search timed out")
    }

    suspend fun resolveStream(
        baseUrl: String,
        trackId: String,
        quality: String = "lossless"
    ): ProtocolStreamResult {
        val cacheKey = "$baseUrl|$quality|$trackId"
        cache.getStream(cacheKey)?.let { return ProtocolStreamResult.Stream(it) }

        val encodedId = URLEncoder.encode(trackId, "UTF-8").replace("+", "%20")
        val result = withTimeoutOrNull(STREAM_TIMEOUT_MS) {
            runCatching {
                val response = httpClient.get("$baseUrl/stream/$encodedId") {
                    header(HttpHeaders.UserAgent, USER_AGENT)
                    parameter("quality", quality)
                }
                when (response.status.value) {
                    in 200..299 -> {
                        val body = response.bodyAsText().trim()
                        val payload = parseStreamPayload(body)
                            ?: return@runCatching ProtocolStreamResult.Error(200, "Invalid stream JSON payload")
                        if (payload.encrypted) {
                            return@runCatching ProtocolStreamResult.Error(200, "Stream is DRM-encrypted and cannot be played")
                        }
                        if (payload.url.isBlank() || !validator.isSafeEndpointUrl(payload.url)) {
                            return@runCatching ProtocolStreamResult.Error(200, "Addon returned an invalid or unsafe stream URL")
                        }
                        val codec = normalizeCodec(payload.codec, payload.container, payload.url)
                        val mimeType = inferMimeType(codec, payload.container)
                        val isLossless = isLosslessCodec(codec, mimeType)
                        if (!isLossless && quality.contains("lossless", ignoreCase = true)) {
                            return@runCatching ProtocolStreamResult.Error(
                                status = 200,
                                message = "Addon returned lossy $codec instead of lossless",
                                isUnsupportedCodec = true
                            )
                        }
                        val stream = ResolvedStream(
                            uri = payload.url,
                            mimeType = mimeType,
                            codec = codec,
                            bitrateKbps = if (payload.bitrate > 10_000) payload.bitrate / 1000 else payload.bitrate.coerceAtLeast(0),
                            sampleRateHz = payload.sampleRate.coerceAtLeast(0),
                            bitDepth = payload.bitDepth.coerceAtLeast(0),
                            isLossless = isLossless,
                            headers = payload.headers
                        )
                        val noStore = response.headers[HttpHeaders.CacheControl]?.contains("no-store", ignoreCase = true) == true
                        cache.putStream(cacheKey, stream, noStore = noStore)
                        ProtocolStreamResult.Stream(stream)
                    }
                    400 -> ProtocolStreamResult.Error(400, "Invalid stream request (HTTP 400)")
                    401 -> ProtocolStreamResult.Error(401, "Addon authentication required (HTTP 401)")
                    403 -> ProtocolStreamResult.Error(403, "Forbidden by addon (HTTP 403)")
                    404 -> ProtocolStreamResult.Error(404, "Track stream unavailable (HTTP 404)")
                    429 -> ProtocolStreamResult.Error(429, "Addon rate limit exceeded (HTTP 429)")
                    in 500..599 -> ProtocolStreamResult.Error(response.status.value, "Addon server error (HTTP ${response.status.value})")
                    else -> ProtocolStreamResult.Error(response.status.value, "Unexpected HTTP ${response.status.value}")
                }
            }.getOrElse { err ->
                ProtocolStreamResult.Error(null, err.message ?: "Network error resolving stream")
            }
        }
        return result ?: ProtocolStreamResult.Error(null, "Stream resolution timed out")
    }

    private fun parseSearchTracks(body: String): List<AddonSearchTrack>? {
        val root = runCatching { json.parseToJsonElement(body) as? JsonObject }.getOrNull() ?: return null
        val arr = root["tracks"] as? JsonArray ?: return null
        return arr.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val id = (obj["id"] as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
            val title = (obj["title"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            val artist = (obj["artist"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            val album = (obj["album"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            val duration = (obj["duration"] as? JsonPrimitive)?.intOrNull ?: 0
            val format = (obj["format"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            val audioQuality = (obj["audioQuality"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            val artwork = (obj["artworkURL"] as? JsonPrimitive)?.contentOrNull
            AddonSearchTrack(
                id = id,
                title = title,
                artist = artist,
                album = album,
                duration = duration,
                format = format,
                audioQuality = audioQuality,
                artworkURL = artwork
            )
        }
    }

    internal fun parseStreamPayload(body: String): AddonStreamPayload? {
        val root = runCatching { json.parseToJsonElement(body) as? JsonObject }.getOrNull() ?: return null
        val url = (root["url"] as? JsonPrimitive)?.contentOrNull.orEmpty()
        val codec = ((root["codec"] ?: root["format"]) as? JsonPrimitive)?.contentOrNull.orEmpty()
        val container = ((root["container"] ?: root["format"]) as? JsonPrimitive)?.contentOrNull.orEmpty()
        val manifest = (root["manifest"] as? JsonPrimitive)?.contentOrNull ?: "none"
        val encrypted = (root["encrypted"] as? JsonPrimitive)?.booleanOrNull ?: false
        val sampleRate = (root["sampleRate"] as? JsonPrimitive)?.intOrNull ?: 0
        val bitDepth = (root["bitDepth"] as? JsonPrimitive)?.intOrNull ?: 0
        val bitrate = (root["bitrate"] as? JsonPrimitive)?.intOrNull ?: 0
        val headersObj = root["headers"] as? JsonObject
        val headers = headersObj?.entries?.mapNotNull { (k, v) ->
            (v as? JsonPrimitive)?.contentOrNull?.let { k to it }
        }?.toMap().orEmpty()
        return AddonStreamPayload(
            url = url,
            codec = codec,
            container = container,
            manifest = manifest,
            encrypted = encrypted,
            sampleRate = sampleRate,
            bitDepth = bitDepth,
            bitrate = bitrate,
            headers = headers
        )
    }

    private fun normalizeCodec(rawCodec: String, rawContainer: String, url: String): String {
        val combined = "$rawCodec $rawContainer".uppercase()
        return when {
            combined.contains("FLAC") -> "FLAC"
            combined.contains("ALAC") -> "ALAC"
            combined.contains("WAV") || combined.contains("PCM") -> "WAV"
            combined.contains("OPUS") -> "OPUS"
            combined.contains("AAC") || combined.contains("MP4A") -> "AAC"
            combined.contains("MP3") || combined.contains("MPEG") -> "MP3"
            combined.contains("VORBIS") -> "VORBIS"
            else -> {
                val path = url.lowercase().substringBefore('?')
                when {
                    path.endsWith(".flac") -> "FLAC"
                    path.endsWith(".wav") -> "WAV"
                    path.endsWith(".alac") -> "ALAC"
                    path.endsWith(".opus") -> "OPUS"
                    path.endsWith(".m4a") || path.endsWith(".aac") -> "AAC"
                    path.endsWith(".mp3") -> "MP3"
                    else -> rawCodec.ifBlank { rawContainer }.uppercase().ifBlank { "UNKNOWN" }
                }
            }
        }
    }

    private fun inferMimeType(codec: String, container: String): String = when (codec) {
        "FLAC" -> "audio/flac"
        "ALAC" -> "audio/mp4"
        "WAV" -> "audio/wav"
        "OPUS" -> "audio/opus"
        "AAC" -> "audio/mp4"
        "MP3" -> "audio/mpeg"
        else -> if (container.isNotBlank()) "audio/${container.lowercase()}" else "audio/*"
    }

    private fun isLosslessCodec(codec: String, mimeType: String): Boolean =
        codec in setOf("FLAC", "ALAC", "WAV", "PCM") ||
            mimeType.contains("flac", ignoreCase = true) ||
            mimeType.contains("wav", ignoreCase = true)
}
