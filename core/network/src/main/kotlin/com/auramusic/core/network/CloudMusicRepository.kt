package com.auramusic.core.network

import com.auramusic.core.model.AudioSourceType
import com.auramusic.core.model.IntegrationsConfig
import com.auramusic.core.model.Track
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.URLBuilder
import io.ktor.http.isSuccess
import io.ktor.http.takeFrom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Searches self-hosted Navidrome (Subsonic API) and Jellyfin libraries and builds
 * direct authenticated stream URLs for playback.
 */
@Singleton
class CloudMusicRepository @Inject constructor(
    private val httpClient: HttpClient,
    private val json: Json
) {
    companion object {
        private const val SUBSONIC_API_VERSION = "1.16.1"
        private const val SUBSONIC_CLIENT_NAME = "AuraMusic"
    }

    /**
     * Searches Navidrome via `/rest/search3.view` and maps results to [Track]s with
     * `/rest/stream.view` playback URLs.
     */
    suspend fun searchNavidrome(
        query: String,
        config: IntegrationsConfig
    ): List<Track> = withContext(Dispatchers.IO) {
        val baseUrl = config.navidromeUrl.trim().trimEnd('/')
        val user = config.navidromeUser.trim()
        val trimmedQuery = query.trim()
        if (baseUrl.isBlank() || user.isBlank() || trimmedQuery.isBlank()) {
            return@withContext emptyList()
        }

        runCatching {
            val response = httpClient.get("$baseUrl/rest/search3.view") {
                url {
                    parameters.append("u", user)
                    parameters.append("p", config.navidromePassword)
                    parameters.append("v", SUBSONIC_API_VERSION)
                    parameters.append("c", SUBSONIC_CLIENT_NAME)
                    parameters.append("f", "json")
                    parameters.append("query", trimmedQuery)
                }
            }
            if (!response.status.isSuccess()) return@runCatching emptyList()

            val root = json.parseToJsonElement(response.bodyAsText()).jsonObject
            val subsonic = root["subsonic-response"]?.jsonObject ?: return@runCatching emptyList()
            if (subsonic["status"]?.jsonPrimitive?.contentOrNull != "ok") {
                return@runCatching emptyList()
            }
            val songs = subsonic["searchResult3"]?.jsonObject
                ?.get("song")?.jsonArray
                ?: return@runCatching emptyList()

            songs.mapNotNull { it as? JsonObject }
                .mapNotNull { song -> parseNavidromeSong(song, baseUrl, user, config.navidromePassword) }
        }.getOrDefault(emptyList())
    }

    /**
     * Searches Jellyfin via `/Items?searchTerm=...&IncludeItemTypes=Audio&Recursive=true`
     * with `X-Emby-Token` authentication.
     */
    suspend fun searchJellyfin(
        query: String,
        config: IntegrationsConfig
    ): List<Track> = withContext(Dispatchers.IO) {
        val baseUrl = config.jellyfinUrl.trim().trimEnd('/')
        val apiKey = config.jellyfinApiKey.trim()
        val trimmedQuery = query.trim()
        if (baseUrl.isBlank() || apiKey.isBlank() || trimmedQuery.isBlank()) {
            return@withContext emptyList()
        }

        runCatching {
            val response = httpClient.get("$baseUrl/Items") {
                header("X-Emby-Token", apiKey)
                url {
                    parameters.append("searchTerm", trimmedQuery)
                    parameters.append("IncludeItemTypes", "Audio")
                    parameters.append("Recursive", "true")
                    parameters.append("Fields", "MediaSources")
                }
            }
            if (!response.status.isSuccess()) return@runCatching emptyList()

            val root = json.parseToJsonElement(response.bodyAsText()).jsonObject
            val items = root["Items"]?.jsonArray ?: return@runCatching emptyList()
            items.mapNotNull { it as? JsonObject }
                .mapNotNull { item -> parseJellyfinItem(item, baseUrl, apiKey) }
        }.getOrDefault(emptyList())
    }

    private fun parseNavidromeSong(
        song: JsonObject,
        baseUrl: String,
        user: String,
        password: String
    ): Track? {
        val songId = song["id"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return null
        val title = song["title"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return null
        val artist = song["artist"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: song["albumArtist"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: "Unknown Artist"
        val album = song["album"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val albumId = song["albumId"]?.jsonPrimitive?.contentOrNull
        val durationSec = song["duration"]?.jsonPrimitive?.longOrNull ?: 0L
        val coverArtId = song["coverArt"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
        val suffix = song["suffix"]?.jsonPrimitive?.contentOrNull?.uppercase()?.takeIf { it.isNotBlank() } ?: "FLAC"
        val bitRate = song["bitRate"]?.jsonPrimitive?.intOrNull ?: 320
        val sampleRate = song["samplingRate"]?.jsonPrimitive?.intOrNull ?: 44100
        val bitDepth = song["bitDepth"]?.jsonPrimitive?.intOrNull ?: 16

        val streamUrl = URLBuilder().apply {
            takeFrom("$baseUrl/rest/stream.view")
            parameters.append("u", user)
            parameters.append("p", password)
            parameters.append("v", SUBSONIC_API_VERSION)
            parameters.append("c", SUBSONIC_CLIENT_NAME)
            parameters.append("id", songId)
        }.buildString()

        val artworkUrl = coverArtId?.let { artId ->
            URLBuilder().apply {
                takeFrom("$baseUrl/rest/getCoverArt.view")
                parameters.append("u", user)
                parameters.append("p", password)
                parameters.append("v", SUBSONIC_API_VERSION)
                parameters.append("c", SUBSONIC_CLIENT_NAME)
                parameters.append("id", artId)
            }.buildString()
        }

        return Track(
            id = "navidrome_$songId",
            title = title,
            artist = artist,
            album = album,
            albumId = albumId,
            durationMs = durationSec * 1000L,
            artworkUrl = artworkUrl,
            sourceType = AudioSourceType.LOSSLESS_PROVIDER,
            localUri = streamUrl,
            formatLabel = suffix,
            sampleRateHz = sampleRate,
            bitDepth = bitDepth,
            bitrateKbps = bitRate
        )
    }

    private fun parseJellyfinItem(
        item: JsonObject,
        baseUrl: String,
        apiKey: String
    ): Track? {
        val itemId = item["Id"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return null
        val title = item["Name"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return null
        val artists = (item["Artists"] as? JsonArray)
            ?.mapNotNull { it.jsonPrimitive.contentOrNull?.takeIf(String::isNotBlank) }
            ?.joinToString(", ")
            ?.takeIf { it.isNotBlank() }
        val albumArtist = item["AlbumArtist"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
        val artist = artists ?: albumArtist ?: "Unknown Artist"
        val album = item["Album"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val albumId = item["AlbumId"]?.jsonPrimitive?.contentOrNull
        val runTimeTicks = item["RunTimeTicks"]?.jsonPrimitive?.longOrNull ?: 0L
        val durationMs = if (runTimeTicks > 0L) runTimeTicks / 10_000L else 0L

        val primaryTag = item["ImageTags"]?.jsonObject?.get("Primary")?.jsonPrimitive?.contentOrNull
        val artworkUrl = if (!primaryTag.isNullOrBlank()) {
            "$baseUrl/Items/$itemId/Images/Primary?tag=$primaryTag"
        } else {
            null
        }

        val mediaSource = (item["MediaSources"] as? JsonArray)
            ?.firstOrNull() as? JsonObject
        val container = mediaSource?.get("Container")?.jsonPrimitive?.contentOrNull
            ?.uppercase()?.takeIf { it.isNotBlank() } ?: "AUDIO"
        val bitrateBps = mediaSource?.get("Bitrate")?.jsonPrimitive?.longOrNull ?: 320_000L
        val bitrateKbps = (bitrateBps / 1000L).toInt().coerceAtLeast(1)

        val streamUrl = URLBuilder().apply {
            takeFrom("$baseUrl/Audio/$itemId/stream")
            parameters.append("static", "true")
            parameters.append("api_key", apiKey)
        }.buildString()

        return Track(
            id = "jellyfin_$itemId",
            title = title,
            artist = artist,
            album = album,
            albumId = albumId,
            durationMs = durationMs,
            artworkUrl = artworkUrl,
            sourceType = AudioSourceType.LOSSLESS_PROVIDER,
            localUri = streamUrl,
            formatLabel = container,
            bitrateKbps = bitrateKbps
        )
    }
}
