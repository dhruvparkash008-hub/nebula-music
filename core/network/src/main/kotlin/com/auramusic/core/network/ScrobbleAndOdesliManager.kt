package com.auramusic.core.network

import com.auramusic.core.model.Track
import io.ktor.client.HttpClient
import io.ktor.client.request.forms.FormDataContent
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.Parameters
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Handles ListenBrainz & Last.fm scrobbling as well as Odesli / Song.link
 * cross-platform URL resolution for sharing tracks.
 */
@Singleton
class ScrobbleAndOdesliManager @Inject constructor(
    private val httpClient: HttpClient,
    private val json: Json
) {
    companion object {
        private const val LISTENBRAINZ_SUBMIT_URL = "https://api.listenbrainz.org/1/submit-listens"
        private const val LASTFM_API_URL = "https://ws.audioscrobbler.com/2.0/"
        private const val ODESLI_API_URL = "https://api.song.link/v1-alpha.1/links"
    }

    /**
     * Submits a single listen to ListenBrainz (`POST /1/submit-listens`).
     */
    suspend fun scrobbleListenBrainz(track: Track, token: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val trimmedToken = token.trim()
                require(trimmedToken.isNotBlank()) { "ListenBrainz token is blank." }
                require(track.title.isNotBlank()) { "Track title is blank." }

                val listenedAt = System.currentTimeMillis() / 1000L
                val payload = buildJsonObject {
                    put("listen_type", "single")
                    put("payload", buildJsonArray {
                        add(buildJsonObject {
                            put("listened_at", listenedAt)
                            putJsonObject("track_metadata") {
                                put("artist_name", track.artist.ifBlank { "Unknown Artist" })
                                put("track_name", track.title)
                                if (track.album.isNotBlank()) {
                                    put("release_name", track.album)
                                }
                                putJsonObject("additional_info") {
                                    put("media_player", "AuraMusic")
                                    if (track.durationMs > 0L) {
                                        put("duration_ms", track.durationMs)
                                    }
                                }
                            }
                        })
                    })
                }

                val response = httpClient.post(LISTENBRAINZ_SUBMIT_URL) {
                    contentType(ContentType.Application.Json)
                    header(HttpHeaders.Authorization, "Token $trimmedToken")
                    setBody(payload.toString())
                }
                if (!response.status.isSuccess()) {
                    val body = runCatching { response.bodyAsText() }.getOrDefault("")
                    error("ListenBrainz scrobble failed (${response.status.value}): $body")
                }
            }
        }

    /**
     * Submits a scrobble to Last.fm (`POST https://ws.audioscrobbler.com/2.0/`)
     * when a valid [sessionKey] is configured.
     */
    suspend fun scrobbleLastFm(
        track: Track,
        sessionKey: String,
        apiKey: String = "",
        apiSecret: String = ""
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmedSk = sessionKey.trim()
            require(trimmedSk.isNotBlank()) { "Last.fm session key is blank." }
            require(track.title.isNotBlank()) { "Track title is blank." }

            val timestamp = (System.currentTimeMillis() / 1000L).toString()
            val params = linkedMapOf(
                "method" to "track.scrobble",
                "artist" to track.artist.ifBlank { "Unknown Artist" },
                "track" to track.title,
                "timestamp" to timestamp,
                "sk" to trimmedSk
            ).apply {
                if (track.album.isNotBlank()) {
                    put("album", track.album)
                }
                if (track.durationMs > 0L) {
                    put("duration", (track.durationMs / 1000L).toString())
                }
                if (apiKey.isNotBlank()) {
                    put("api_key", apiKey.trim())
                }
            }

            val signature = apiSecret.trim().takeIf { it.isNotBlank() }?.let { secret ->
                computeLastFmSignature(params, secret)
            }

            val formParameters = Parameters.build {
                params.forEach { (k, v) -> append(k, v) }
                signature?.let { append("api_sig", it) }
                append("format", "json")
            }

            val response = httpClient.post(LASTFM_API_URL) {
                setBody(FormDataContent(formParameters))
            }
            val body = runCatching { response.bodyAsText() }.getOrDefault("")
            if (!response.status.isSuccess()) {
                error("Last.fm scrobble failed (${response.status.value}): $body")
            }
            val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
            val errorCode = root?.get("error")?.jsonPrimitive?.contentOrNull
            if (errorCode != null) {
                val message = root["message"]?.jsonPrimitive?.contentOrNull ?: "Unknown error"
                error("Last.fm API error ($errorCode): $message")
            }
        }
    }

    /**
     * Resolves a universal Odesli / Song.link `pageUrl` for cross-platform sharing.
     */
    suspend fun resolveSongLink(track: Track): String? = withContext(Dispatchers.IO) {
        val targetUrl = buildSourceUrl(track) ?: return@withContext null
        runCatching {
            val response = httpClient.get(ODESLI_API_URL) {
                url {
                    parameters.append("url", targetUrl)
                }
            }
            if (!response.status.isSuccess()) return@runCatching null
            val root = json.parseToJsonElement(response.bodyAsText()).jsonObject
            root["pageUrl"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    private fun buildSourceUrl(track: Track): String? {
        val videoId = track.videoId?.takeIf { it.isNotBlank() }
            ?: track.id.takeIf { it.startsWith("ytm_") }?.removePrefix("ytm_")?.takeIf { it.isNotBlank() }
        if (videoId != null) {
            return "https://music.youtube.com/watch?v=$videoId"
        }
        val spotifyId = track.spotifyId?.takeIf { it.isNotBlank() }
            ?: track.id.takeIf { it.startsWith("spotify_") }?.removePrefix("spotify_")?.takeIf { it.isNotBlank() }
        if (spotifyId != null) {
            return "https://open.spotify.com/track/$spotifyId"
        }
        return track.id.takeIf { it.startsWith("http://") || it.startsWith("https://") }
    }

    private fun computeLastFmSignature(params: Map<String, String>, secret: String): String {
        val concatenated = params.entries
            .sortedBy { it.key }
            .joinToString("") { "${it.key}${it.value}" } + secret
        val digest = MessageDigest.getInstance("MD5")
            .digest(concatenated.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
