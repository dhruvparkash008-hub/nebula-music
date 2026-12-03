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
        val cleanEndpoint = endpointUrl.trim().trimEnd('/')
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
    suspend fun resolveLosslessStream(track: Track): ResolvedStream? = withContext(Dispatchers.IO) {
        val currentAddons = decodeAddons(context.addonsDataStore.data.first()[Keys.ADDONS_JSON])
        val enabledAddons = currentAddons
            .filter { it.enabled && it.endpointUrl.isNotBlank() }
            .sortedBy { it.priority }

        val encTitle = URLEncoder.encode(track.title, "UTF-8")
        val encArtist = URLEncoder.encode(track.artist, "UTF-8")
        val encVideoId = URLEncoder.encode(track.videoId.orEmpty(), "UTF-8")
        val encQuery = URLEncoder.encode("${track.artist} ${track.title}".trim(), "UTF-8")

        for (addon in enabledAddons) {
            val rawEndpoint = addon.endpointUrl.trim()
            if (!isSafeExternalHttpsUrl(rawEndpoint)) continue
            if (rawEndpoint.contains("{title}") || rawEndpoint.contains("{artist}") || rawEndpoint.contains("{videoId}") || rawEndpoint.contains("{query}")) {
                val templated = rawEndpoint
                    .replace("{title}", encTitle)
                    .replace("{artist}", encArtist)
                    .replace("{videoId}", encVideoId)
                    .replace("{query}", encQuery)
                queryAddonUrl(templated, addon)?.let { return@withContext it }
                continue
            }

            val baseUrl = rawEndpoint.trimEnd('/')
            val candidates = buildList {
                if (baseUrl.endsWith("/resolve") || baseUrl.contains("?")) {
                    add(baseUrl)
                } else {
                    add("$baseUrl/resolve")
                    add("$baseUrl/stream")
                    add(baseUrl)
                }
            }

            for (candidate in candidates) {
                val resolved = runCatching {
                    val response = httpClient.get(candidate) {
                        header("User-Agent", "AuraMusic/1.0 (Android)")
                        if (!candidate.contains("title=")) parameter("title", track.title)
                        if (!candidate.contains("artist=")) parameter("artist", track.artist)
                        if (!candidate.contains("videoId=")) parameter("videoId", track.videoId.orEmpty())
                        if (!candidate.contains("q=")) parameter("q", "${track.artist} ${track.title}".trim())
                    }
                    if (!response.status.isSuccess()) return@runCatching null
                    val body = response.bodyAsText().trim()
                    parseAddonBody(body, addon)
                }.getOrNull()

                if (resolved != null) return@withContext resolved
            }

            // Fallback: BitChord-style HiFi / Tidal API (/search/?s=... -> /track/?id=...&quality=LOSSLESS)
            val hifiResolved = resolveViaHifiApi(baseUrl, track, addon)
            if (hifiResolved != null) return@withContext hifiResolved
        }
        null
    }

    private suspend fun resolveViaHifiApi(
        baseUrl: String,
        track: Track,
        addon: MusicAddon
    ): ResolvedStream? = runCatching {
        val searchQuery = "${track.artist} ${track.title}".trim()
        val searchUrl = "$baseUrl/search/"
        val searchResponse = httpClient.get(searchUrl) {
            header("User-Agent", "AuraMusic/1.0 (Android)")
            parameter("s", searchQuery)
        }
        if (!searchResponse.status.isSuccess()) return@runCatching null
        val searchJson = runCatching { json.parseToJsonElement(searchResponse.bodyAsText()) }.getOrNull() ?: return@runCatching null
        val rootObj = searchJson as? JsonObject ?: return@runCatching null
        val dataObj = rootObj["data"] as? JsonObject ?: rootObj
        val items = (dataObj["items"] as? JsonArray) ?: (rootObj["items"] as? JsonArray) ?: return@runCatching null
        val firstItem = items.firstOrNull() as? JsonObject ?: return@runCatching null
        val trackId = (firstItem["id"] as? JsonPrimitive)?.contentOrNull ?: return@runCatching null

        val quality = if (addon.supportsLossless) "LOSSLESS" else "HIGH"
        val trackResponse = httpClient.get("$baseUrl/track/") {
            header("User-Agent", "AuraMusic/1.0 (Android)")
            parameter("id", trackId)
            parameter("quality", quality)
        }
        if (!trackResponse.status.isSuccess()) return@runCatching null
        parseAddonBody(trackResponse.bodyAsText().trim(), addon)
    }.getOrNull()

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
            return ResolvedStream(
                uri = body.lines().first().trim(),
                mimeType = "audio/flac",
                codec = "FLAC",
                bitrateKbps = 1411,
                sampleRateHz = 44100,
                bitDepth = 16,
                isLossless = addon.supportsLossless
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
