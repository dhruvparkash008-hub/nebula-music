package com.auramusic.core.network

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.auramusic.core.model.MusicAddon
import com.auramusic.core.model.Track
import dagger.hilt.android.qualifiers.ApplicationContext
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import io.ktor.client.request.header
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.InetAddress
import java.net.URI
import java.net.URLEncoder
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

private val Context.addonsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "aura_addons"
)

@Serializable
private data class AddonResolveResponse(
    val url: String = "",
    val mimeType: String = "audio/flac",
    val codec: String = "FLAC",
    val bitrateKbps: Int = 1411,
    val sampleRateHz: Int = 44100,
    val bitDepth: Int = 16
)

sealed class AddonResolutionOutcome {
    data object NoAddonConfigured : AddonResolutionOutcome()
    data object AllAddonsDisabled : AddonResolutionOutcome()
    data class InvalidEndpoint(val addonName: String, val reason: String) : AddonResolutionOutcome()
    data class EndpointUnavailable(val addonName: String, val reason: String) : AddonResolutionOutcome()
    data class UnsupportedApi(val addonName: String, val httpStatus: Int) : AddonResolutionOutcome()
    data class TrackNotFound(val addonName: String, val query: String) : AddonResolutionOutcome()
    data class LosslessUnavailable(val addonName: String, val reason: String) : AddonResolutionOutcome()
    data class InvalidStreamUrl(val addonName: String, val url: String) : AddonResolutionOutcome()
    data class Success(val stream: ResolvedStream) : AddonResolutionOutcome()
}

/**
 * Manages Echo-style external lossless/Hi-Res stream addons persisted in DataStore (`aura_addons`)
 * and resolves lossless streams from enabled addon endpoints.
 */
@Singleton
class AddonManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val httpClient: HttpClient,
    private val json: Json
) {
    private object Keys {
        val ADDONS_JSON = stringPreferencesKey("addons_json")
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    var lastFailureReason: String? = null
        private set

    val addons: StateFlow<List<MusicAddon>> = context.addonsDataStore.data
        .map { prefs -> decodeAddons(prefs[Keys.ADDONS_JSON]) }
        .stateIn(
            scope = scope,
            started = SharingStarted.Eagerly,
            initialValue = emptyList()
        )

    suspend fun addAddon(
        name: String,
        description: String,
        endpointUrl: String,
        supportsLossless: Boolean = true
    ): MusicAddon = withContext(Dispatchers.IO) {
        val trimmed = endpointUrl.trim().trimEnd('/')
        val cleanEndpoint = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
        var created: MusicAddon? = null
        context.addonsDataStore.edit { prefs ->
            val current = decodeAddons(prefs[Keys.ADDONS_JSON])
            val nextPriority = (current.maxOfOrNull { it.priority } ?: -1) + 1
            val addon = MusicAddon(
                id = "addon_${UUID.randomUUID()}",
                name = name.trim().ifBlank { "Custom Addon" },
                description = description.trim(),
                endpointUrl = cleanEndpoint,
                supportsLossless = supportsLossless,
                enabled = true,
                priority = nextPriority
            )
            created = addon
            prefs[Keys.ADDONS_JSON] = json.encodeToString(current + addon)
        }
        created!!
    }

    suspend fun toggleAddon(id: String, enabled: Boolean) {
        withContext(Dispatchers.IO) {
            context.addonsDataStore.edit { prefs ->
                val current = decodeAddons(prefs[Keys.ADDONS_JSON])
                val updated = current.map { addon ->
                    if (addon.id == id) addon.copy(enabled = enabled) else addon
                }
                prefs[Keys.ADDONS_JSON] = json.encodeToString(updated)
            }
        }
    }

    suspend fun removeAddon(id: String) {
        withContext(Dispatchers.IO) {
            context.addonsDataStore.edit { prefs ->
                val current = decodeAddons(prefs[Keys.ADDONS_JSON])
                val updated = current.filterNot { it.id == id }
                prefs[Keys.ADDONS_JSON] = json.encodeToString(updated)
            }
        }
    }

    /**
     * Queries enabled addons in priority order for a lossless stream matching [track].
     * Supports `/resolve`, direct query URLs, template URLs (`{title}`, `{artist}`, `{videoId}`),
     * and flexible JSON payloads (`url`, `streamUrl`, `stream_url`, `audioUrl`, `data.url`, etc.).
     */
    suspend fun resolveLosslessStream(track: Track): ResolvedStream? =
        (resolveLosslessWithDiagnostics(track) as? AddonResolutionOutcome.Success)?.stream

    suspend fun resolveLosslessWithDiagnostics(track: Track): AddonResolutionOutcome = withContext(Dispatchers.IO) {
        lastFailureReason = null
        val currentAddons = decodeAddons(context.addonsDataStore.data.first()[Keys.ADDONS_JSON])
        if (currentAddons.isEmpty()) {
            lastFailureReason = "No lossless add-ons configured."
            return@withContext AddonResolutionOutcome.NoAddonConfigured
        }
        val enabledAddons = currentAddons
            .filter { it.enabled && it.endpointUrl.isNotBlank() }
            .sortedBy { it.priority }
        if (enabledAddons.isEmpty()) {
            lastFailureReason = "All configured lossless add-ons are disabled."
            return@withContext AddonResolutionOutcome.AllAddonsDisabled
        }

        val cleanTitle = cleanQueryTitle(track.title)
        val cleanArtist = cleanQueryArtist(track.artist)
        val encTitle = URLEncoder.encode(cleanTitle, "UTF-8")
        val encArtist = URLEncoder.encode(cleanArtist, "UTF-8")
        val encVideoId = URLEncoder.encode(track.videoId.orEmpty(), "UTF-8")
        val encQuery = URLEncoder.encode("$cleanArtist $cleanTitle".trim(), "UTF-8")

        val failures = mutableListOf<String>()
        var lastOutcome: AddonResolutionOutcome? = null

        for (addon in enabledAddons) {
            val rawEndpoint = addon.endpointUrl.trim().let { raw ->
                if (raw.startsWith("http://", true) || raw.startsWith("https://", true)) raw else "https://$raw"
            }
            if (!isSafeExternalHttpsUrl(rawEndpoint)) {
                val msg = "Invalid or insecure endpoint URL (use HTTPS)."
                failures.add("${addon.name}: $msg")
                lastOutcome = AddonResolutionOutcome.InvalidEndpoint(addon.name, msg)
                continue
            }
            if (rawEndpoint.contains("{title}") || rawEndpoint.contains("{artist}") || rawEndpoint.contains("{videoId}") || rawEndpoint.contains("{query}")) {
                val templated = rawEndpoint
                    .replace("{title}", encTitle)
                    .replace("{artist}", encArtist)
                    .replace("{videoId}", encVideoId)
                    .replace("{query}", encQuery)
                val resolved = withTimeoutOrNull(8000L) { queryAddonUrl(templated, addon) }
                if (resolved != null) {
                    if (!resolved.isLossless) {
                        lastOutcome = AddonResolutionOutcome.LosslessUnavailable(addon.name, "Endpoint returned lossy ${resolved.codec} stream.")
                        continue
                    }
                    return@withContext AddonResolutionOutcome.Success(resolved)
                }
                failures.add("${addon.name}: templated endpoint returned no lossless stream")
                lastOutcome = AddonResolutionOutcome.LosslessUnavailable(addon.name, "Templated endpoint returned no stream.")
                continue
            }

            val baseUrl = rawEndpoint.trimEnd('/')
            val candidates = buildList {
                if (baseUrl.endsWith("/resolve") || baseUrl.endsWith("/stream") || baseUrl.contains("?")) {
                    add(baseUrl)
                } else {
                    add("$baseUrl/resolve")
                    add("$baseUrl/stream")
                    add(baseUrl)
                }
            }

            var saw404 = false
            var sawNetworkError: String? = null
            for (candidate in candidates) {
                val outcome = withTimeoutOrNull(7000L) {
                    runCatching {
                        val response = httpClient.get(candidate) {
                            header("User-Agent", "AuraMusic/1.0 (Android)")
                            if (!candidate.contains("title=")) parameter("title", cleanTitle)
                            if (!candidate.contains("artist=")) parameter("artist", cleanArtist)
                            if (!candidate.contains("videoId=")) parameter("videoId", track.videoId.orEmpty())
                            if (!candidate.contains("q=")) parameter("q", "$cleanArtist $cleanTitle".trim())
                        }
                        when {
                            response.status.value == 404 || response.status.value == 405 -> {
                                saw404 = true
                                null
                            }
                            !response.status.isSuccess() -> {
                                sawNetworkError = "HTTP ${response.status.value}"
                                null
                            }
                            else -> parseAddonBody(response.bodyAsText().trim(), addon)
                        }
                    }.getOrElse { err ->
                        sawNetworkError = err.message ?: "Network error"
                        null
                    }
                }
                if (outcome != null) {
                    if (!outcome.isLossless) {
                        lastOutcome = AddonResolutionOutcome.LosslessUnavailable(addon.name, "Returned lossy ${outcome.codec} stream.")
                        continue
                    }
                    if (!isSafeExternalHttpsUrl(outcome.uri)) {
                        lastOutcome = AddonResolutionOutcome.InvalidStreamUrl(addon.name, outcome.uri)
                        continue
                    }
                    return@withContext AddonResolutionOutcome.Success(outcome)
                }
            }

            // 1. Echo Music Lossless API (/search?q=...&quality=LOSSLESS&atmos=auto -> /stream/<id>)
            val echoResolved = withTimeoutOrNull(9000L) {
                resolveViaEchoLosslessApi(baseUrl, cleanTitle, cleanArtist, track.durationMs, addon, failures)
            }
            if (echoResolved != null) {
                if (echoResolved.isLossless && isSafeExternalHttpsUrl(echoResolved.uri)) {
                    return@withContext AddonResolutionOutcome.Success(echoResolved)
                }
                lastOutcome = if (!echoResolved.isLossless) {
                    AddonResolutionOutcome.LosslessUnavailable(addon.name, "Only lossy ${echoResolved.codec} available.")
                } else {
                    AddonResolutionOutcome.InvalidStreamUrl(addon.name, echoResolved.uri)
                }
                continue
            }

            // 2. Fallback: HiFi / Tidal API (/search/?s=... -> /track/?id=...&quality=LOSSLESS)
            val hifiResolved = withTimeoutOrNull(8000L) {
                resolveViaHifiApi(baseUrl, cleanTitle, cleanArtist, addon, failures)
            }
            if (hifiResolved != null) {
                if (hifiResolved.isLossless && isSafeExternalHttpsUrl(hifiResolved.uri)) {
                    return@withContext AddonResolutionOutcome.Success(hifiResolved)
                }
                lastOutcome = if (!hifiResolved.isLossless) {
                    AddonResolutionOutcome.LosslessUnavailable(addon.name, "Only lossy ${hifiResolved.codec} available.")
                } else {
                    AddonResolutionOutcome.InvalidStreamUrl(addon.name, hifiResolved.uri)
                }
                continue
            }

            lastOutcome = when {
                failures.any { it.contains("no match", ignoreCase = true) } ->
                    AddonResolutionOutcome.TrackNotFound(addon.name, "$cleanArtist $cleanTitle".trim())
                saw404 || failures.any { it.contains("HTTP 404") } ->
                    AddonResolutionOutcome.UnsupportedApi(addon.name, 404)
                sawNetworkError != null ->
                    AddonResolutionOutcome.EndpointUnavailable(addon.name, sawNetworkError!!)
                else ->
                    AddonResolutionOutcome.LosslessUnavailable(addon.name, "No lossless stream returned for \"$cleanTitle\".")
            }
        }

        lastFailureReason = failures.joinToString("; ").ifBlank {
            "Configured add-ons did not return a playable FLAC stream for \"$cleanTitle\"."
        }
        lastOutcome ?: AddonResolutionOutcome.LosslessUnavailable("Addons", lastFailureReason!!)
    }

    private fun cleanQueryTitle(raw: String): String = raw
        .replace(
            Regex("""\s*[\(\[]\s*(?:official\s*(?:music\s*)?(?:video|audio|lyric\s*video|visualizer)|lyrics?|audio|hd|4k|from\s+["“']?[^\)\]]+|movie:\s*[^\)\]]+|feat\.?\s+[^\)\]]+|ft\.?\s+[^\)\]]+)\s*[\)\]]""", RegexOption.IGNORE_CASE),
            ""
        )
        .replace(Regex("""\s+(?:feat\.?|ft\.?)\s+.+$""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""\s{2,}"""), " ")
        .trim()
        .ifBlank { raw.trim() }

    private fun cleanQueryArtist(raw: String): String = raw
        .substringBefore(",")
        .substringBefore("&")
        .replace(" - Topic", "", ignoreCase = true)
        .replace("Unknown Artist", "", ignoreCase = true)
        .trim()

    private suspend fun resolveViaHifiApi(
        baseUrl: String,
        cleanTitle: String,
        cleanArtist: String,
        addon: MusicAddon,
        failures: MutableList<String>
    ): ResolvedStream? = runCatching {
        val searchQuery = "$cleanArtist $cleanTitle".trim().ifBlank { cleanTitle }
        val searchResponse = httpClient.get("$baseUrl/search/") {
            header("User-Agent", "AuraMusic/1.0 (Android)")
            parameter("s", searchQuery)
        }
        if (!searchResponse.status.isSuccess()) {
            failures.add("${addon.name}: /search/ HTTP ${searchResponse.status.value}")
            return@runCatching null
        }
        val searchJson = runCatching { json.parseToJsonElement(searchResponse.bodyAsText()) }.getOrNull()
        val items = when (searchJson) {
            is JsonArray -> searchJson
            is JsonObject -> {
                val dataObj = searchJson["data"] as? JsonObject ?: searchJson
                (dataObj["items"] as? JsonArray)
                    ?: ((dataObj["tracks"] as? JsonObject)?.get("items") as? JsonArray)
                    ?: ((searchJson["tracks"] as? JsonObject)?.get("items") as? JsonArray)
                    ?: (searchJson["items"] as? JsonArray)
                    ?: (searchJson["results"] as? JsonArray)
            }
            else -> null
        }
        val bestItem = pickBestHifiItem(items, cleanTitle, cleanArtist)
        val trackId = (bestItem?.get("id") as? JsonPrimitive)?.contentOrNull
        if (trackId == null) {
            failures.add("${addon.name}: no match for \"$searchQuery\"")
            return@runCatching null
        }

        val qualities = if (addon.supportsLossless) listOf("HI_RES_LOSSLESS", "LOSSLESS") else listOf("HIGH")
        for (quality in qualities) {
            val trackResponse = httpClient.get("$baseUrl/track/") {
                header("User-Agent", "AuraMusic/1.0 (Android)")
                parameter("id", trackId)
                parameter("quality", quality)
            }
            if (!trackResponse.status.isSuccess()) continue
            val parsed = parseAddonBody(trackResponse.bodyAsText().trim(), addon)
            if (parsed != null) return@runCatching parsed
        }
        failures.add("${addon.name}: /track/ returned no stream for id=$trackId")
        null
    }.getOrElse { err ->
        failures.add("${addon.name}: ${err.message ?: "network error"}")
        null
    }

    private suspend fun resolveViaEchoLosslessApi(
        baseUrl: String,
        cleanTitle: String,
        cleanArtist: String,
        targetDurationMs: Long,
        addon: MusicAddon,
        failures: MutableList<String>
    ): ResolvedStream? = runCatching {
        val searchQuery = "$cleanArtist $cleanTitle".trim().ifBlank { cleanTitle }
        val qualityParam = if (addon.supportsLossless) "LOSSLESS" else "HIGH"
        val searchResponse = httpClient.get("$baseUrl/search") {
            header("User-Agent", "AuraMusic/1.0 (Android)")
            parameter("q", searchQuery)
            parameter("quality", qualityParam)
            parameter("atmos", "auto")
        }
        if (searchResponse.status.value == 404 || searchResponse.status.value == 405) {
            return@runCatching null
        }
        if (!searchResponse.status.isSuccess()) {
            failures.add("${addon.name}: /search HTTP ${searchResponse.status.value}")
            return@runCatching null
        }
        val searchJson = runCatching { json.parseToJsonElement(searchResponse.bodyAsText()) }.getOrNull()
        val tracksArr = (searchJson as? JsonObject)?.get("tracks") as? JsonArray ?: return@runCatching null
        val candidates = tracksArr.mapNotNull { it as? JsonObject }
        if (candidates.isEmpty()) {
            failures.add("${addon.name}: no match for \"$searchQuery\"")
            return@runCatching null
        }

        val normTargetTitle = cleanTitle.lowercase().trim()
        val normTargetArtist = cleanArtist.lowercase().trim()
        val bestItem = candidates.maxByOrNull { item ->
            var score = 0.0
            val title = (item["title"] as? JsonPrimitive)?.contentOrNull?.lowercase()?.trim().orEmpty()
            val artist = (item["artist"] as? JsonPrimitive)?.contentOrNull?.lowercase()?.trim().orEmpty()
            val durSec = (item["duration"] as? JsonPrimitive)?.intOrNull ?: 0
            if (title == normTargetTitle) score += 60.0
            else if (title.contains(normTargetTitle) || normTargetTitle.contains(title)) score += 35.0
            if (normTargetArtist.isNotEmpty()) {
                if (artist == normTargetArtist) score += 30.0
                else if (artist.contains(normTargetArtist) || normTargetArtist.contains(artist)) score += 20.0
            }
            if (targetDurationMs > 0L && durSec > 0) {
                val diffSec = kotlin.math.abs((targetDurationMs / 1000L) - durSec)
                score += (12.0 - diffSec / 2.0).coerceAtLeast(-20.0)
            }
            val fmt = (item["format"] as? JsonPrimitive)?.contentOrNull?.lowercase().orEmpty()
            if (fmt == "flac") score += 10.0
            score
        } ?: return@runCatching null

        val trackId = (bestItem["id"] as? JsonPrimitive)?.contentOrNull ?: return@runCatching null
        val encodedId = URLEncoder.encode(trackId, "UTF-8")
        val streamResponse = httpClient.get("$baseUrl/stream/$encodedId") {
            header("User-Agent", "AuraMusic/1.0 (Android)")
            parameter("quality", qualityParam)
            parameter("atmos", "auto")
        }
        if (!streamResponse.status.isSuccess()) {
            failures.add("${addon.name}: /stream/$trackId HTTP ${streamResponse.status.value}")
            return@runCatching null
        }
        parseAddonBody(streamResponse.bodyAsText().trim(), addon)
    }.getOrElse { err ->
        failures.add("${addon.name}: ${err.message ?: "network error"}")
        null
    }

    private fun pickBestHifiItem(
        items: JsonArray?,
        targetTitle: String,
        targetArtist: String
    ): JsonObject? {
        if (items == null || items.isEmpty()) return null
        val candidates = items.mapNotNull { it as? JsonObject }
        if (candidates.size <= 1) return candidates.firstOrNull()
        val normTargetTitle = targetTitle.lowercase().trim()
        val normTargetArtist = targetArtist.lowercase().trim()

        return candidates.maxByOrNull { item ->
            var score = 0.0
            val title = (item["title"] ?: item["name"])?.jsonPrimitive?.contentOrNull?.lowercase()?.trim().orEmpty()
            val artist = (item["artist"] as? JsonObject)?.get("name")?.jsonPrimitive?.contentOrNull?.lowercase()?.trim()
                ?: (item["artists"] as? JsonArray)?.firstOrNull()?.let {
                    (it as? JsonObject)?.get("name")?.jsonPrimitive?.contentOrNull?.lowercase()?.trim()
                }
                ?: item["artistName"]?.jsonPrimitive?.contentOrNull?.lowercase()?.trim().orEmpty()

            if (title == normTargetTitle) score += 60.0
            else if (title.contains(normTargetTitle) || normTargetTitle.contains(title)) score += 35.0
            if (normTargetArtist.isNotEmpty()) {
                if (artist == normTargetArtist) score += 30.0
                else if (artist.contains(normTargetArtist) || normTargetArtist.contains(artist)) score += 18.0
            }
            val version = (item["version"] as? JsonPrimitive)?.contentOrNull?.lowercase().orEmpty()
            if (version.contains("live") || version.contains("remix")) {
                if (!normTargetTitle.contains("live") && !normTargetTitle.contains("remix")) score -= 20.0
            }
            score
        }
    }

    private suspend fun queryAddonUrl(url: String, addon: MusicAddon): ResolvedStream? = runCatching {
        val response = httpClient.get(url) {
            header("User-Agent", "AuraMusic/1.0 (Android)")
        }
        if (!response.status.isSuccess()) return@runCatching null
        parseAddonBody(response.bodyAsText().trim(), addon)
    }.getOrNull()

    private fun parseAddonBody(body: String, addon: MusicAddon): ResolvedStream? {
        if (body.isBlank()) return null
        if (body.startsWith("http://") || body.startsWith("https://")) {
            val rawUri = body.lines().first().trim()
            if (!isSafeExternalHttpsUrl(rawUri)) return null
            val lower = rawUri.lowercase().substringBefore("?")
            val (codec, mime, bitrate) = when {
                lower.endsWith(".flac") -> Triple("FLAC", "audio/flac", 1411)
                lower.endsWith(".wav") -> Triple("WAV", "audio/wav", 1411)
                lower.endsWith(".opus") -> Triple("OPUS", "audio/opus", 160)
                lower.endsWith(".m4a") || lower.endsWith(".aac") -> Triple("AAC", "audio/mp4", 256)
                lower.endsWith(".mp3") -> Triple("MP3", "audio/mpeg", 320)
                else -> Triple("FLAC", "audio/flac", 1411)
            }
            return ResolvedStream(
                uri = rawUri,
                mimeType = mime,
                codec = codec,
                bitrateKbps = bitrate,
                sampleRateHz = 44100,
                bitDepth = 16,
                isLossless = addon.supportsLossless && isLosslessFormat(codec, mime)
            )
        }

        val parsed = runCatching { json.decodeFromString<AddonResolveResponse>(body) }.getOrNull()
        if (parsed != null && parsed.url.isNotBlank()) {
            val codec = parsed.codec.ifBlank { "FLAC" }.uppercase()
            val mimeType = parsed.mimeType.ifBlank { inferMimeType(codec) }
            val isLossless = addon.supportsLossless && isLosslessFormat(codec, mimeType)
            return ResolvedStream(
                uri = parsed.url,
                mimeType = mimeType,
                codec = codec,
                bitrateKbps = parsed.bitrateKbps.coerceAtLeast(1),
                sampleRateHz = parsed.sampleRateHz.coerceAtLeast(44100),
                bitDepth = parsed.bitDepth.coerceAtLeast(16),
                isLossless = isLossless
            )
        }

        val root = runCatching { json.parseToJsonElement(body) }.getOrNull() ?: return null
        val obj = when (root) {
            is JsonObject -> root["data"] as? JsonObject ?: root
            is JsonArray -> root.firstOrNull() as? JsonObject ?: return null
            else -> return null
        }

        // Handle HiFi API base64-encoded manifest if present
        val manifestB64 = (obj["manifest"] as? JsonPrimitive)?.contentOrNull
        if (!manifestB64.isNullOrBlank()) {
            val decodedManifest = runCatching {
                String(android.util.Base64.decode(manifestB64, android.util.Base64.DEFAULT))
            }.getOrNull()
            if (!decodedManifest.isNullOrBlank()) {
                val manifestObj = runCatching { json.parseToJsonElement(decodedManifest) as? JsonObject }.getOrNull()
                val manifestUrl = (manifestObj?.get("urls") as? JsonArray)
                    ?.firstOrNull()
                    ?.let { (it as? JsonPrimitive)?.contentOrNull }
                    ?.takeIf { isSafeExternalHttpsUrl(it) }
                if (manifestUrl != null) {
                    val mimeType = (manifestObj["mimeType"] as? JsonPrimitive)?.contentOrNull ?: "audio/flac"
                    val codecs = (manifestObj["codecs"] as? JsonPrimitive)?.contentOrNull?.uppercase() ?: "FLAC"
                    val bitrate = ((obj["bitDepth"] as? JsonPrimitive)?.intOrNull ?: 16) * 44100 / 1000
                    return ResolvedStream(
                        uri = manifestUrl,
                        mimeType = mimeType,
                        codec = codecs,
                        bitrateKbps = bitrate.coerceAtLeast(1411),
                        sampleRateHz = (obj["sampleRate"] as? JsonPrimitive)?.intOrNull ?: 44100,
                        bitDepth = (obj["bitDepth"] as? JsonPrimitive)?.intOrNull ?: 16,
                        isLossless = addon.supportsLossless && isLosslessFormat(codecs, mimeType)
                    )
                }
            }
        }

        val streamUrl = listOf("url", "streamUrl", "stream_url", "audioUrl", "audio_url", "link", "OriginalTrackUrl")
            .firstNotNullOfOrNull { key ->
                (obj[key] as? JsonPrimitive)?.contentOrNull?.takeIf { isSafeExternalHttpsUrl(it) }
            }
            ?: return null

        val codec = ((obj["codec"] ?: obj["audioQuality"] ?: obj["format"]) as? JsonPrimitive)
            ?.contentOrNull?.ifBlank { "FLAC" }?.uppercase() ?: "FLAC"
        val mimeType = ((obj["mimeType"] ?: obj["mime_type"]) as? JsonPrimitive)
            ?.contentOrNull?.ifBlank { inferMimeType(codec) } ?: inferMimeType(codec)
        val bitrate = ((obj["bitrateKbps"] ?: obj["bitrate"]) as? JsonPrimitive)?.intOrNull ?: 1411
        val sampleRate = ((obj["sampleRateHz"] ?: obj["sampleRate"]) as? JsonPrimitive)?.intOrNull ?: 44100
        val bitDepth = ((obj["bitDepth"]) as? JsonPrimitive)?.intOrNull ?: 16

        return ResolvedStream(
            uri = streamUrl,
            mimeType = mimeType,
            codec = codec,
            bitrateKbps = bitrate.coerceAtLeast(1),
            sampleRateHz = sampleRate.coerceAtLeast(44100),
            bitDepth = bitDepth.coerceAtLeast(16),
            isLossless = addon.supportsLossless && isLosslessFormat(codec, mimeType)
        )
    }

    private fun inferMimeType(codec: String): String = when (codec) {
        "FLAC" -> "audio/flac"
        "ALAC" -> "audio/mp4"
        "WAV", "PCM" -> "audio/wav"
        "OPUS" -> "audio/opus"
        "AAC" -> "audio/mp4"
        else -> "audio/*"
    }

    private fun isLosslessFormat(codec: String, mimeType: String): Boolean =
        codec in setOf("FLAC", "ALAC", "WAV", "PCM", "HI_RES_LOSSLESS", "LOSSLESS") ||
            mimeType.contains("flac", ignoreCase = true) ||
            mimeType.contains("wav", ignoreCase = true)

    private fun isSafeExternalHttpsUrl(rawUrl: String): Boolean {
        val uri = runCatching { URI(rawUrl.trim()) }.getOrNull() ?: return false
        val isHttps = uri.scheme.equals("https", ignoreCase = true)
        val isHttp = uri.scheme.equals("http", ignoreCase = true)
        if (!isHttps && !isHttp) return false
        val host = uri.host?.lowercase() ?: return false
        if (host == "localhost" || host.endsWith(".local")) return isHttp
        val addr = runCatching { InetAddress.getByName(host) }.getOrNull() ?: return isHttps
        if (isHttp) {
            return addr.isSiteLocalAddress || addr.isLoopbackAddress
        }
        return !addr.isLoopbackAddress && !addr.isSiteLocalAddress && !addr.isLinkLocalAddress && !addr.isAnyLocalAddress
    }

    private fun decodeAddons(raw: String?): List<MusicAddon> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<MusicAddon>>(raw) }.getOrDefault(emptyList())
    }
}
