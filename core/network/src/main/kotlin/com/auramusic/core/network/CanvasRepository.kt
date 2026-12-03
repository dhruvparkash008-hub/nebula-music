package com.auramusic.core.network

import com.auramusic.core.model.Track
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Resolves animated album/track canvas video URLs (Apple Music editorialVideo
 * & community canvas) for BitChord-style motion artwork on the Now Playing screen.
 */
@Singleton
class CanvasRepository @Inject constructor(
    private val httpClient: HttpClient,
    private val json: Json
) {
    private val cache = ConcurrentHashMap<String, String?>()

    @Volatile
    private var appleBearerToken: String? = null

    suspend fun canvasFor(track: Track): String? = withContext(Dispatchers.IO) {
        cache[track.id]?.let { return@withContext it }

        val bearer = getAppleToken() ?: return@withContext null
        val term = "${track.artist} ${track.title}".trim()
        val body = runCatching {
            val resp = httpClient.get("https://amp-api.music.apple.com/v1/catalog/us/search") {
                header(HttpHeaders.Authorization, "Bearer $bearer")
                header(HttpHeaders.Origin, "https://music.apple.com")
                parameter("term", term)
                parameter("types", "songs")
                parameter("limit", "5")
                parameter("extend", "editorialVideo")
            }
            if (resp.status.isSuccess()) resp.bodyAsText() else null
        }.getOrNull() ?: return@withContext null

        val url = extractEditorialVideoUrl(body)
        cache[track.id] = url
        url
    }

    private suspend fun getAppleToken(): String? {
        appleBearerToken?.let { return it }
        val html = runCatching {
            val resp = httpClient.get("https://music.apple.com/us/browse") {
                header(HttpHeaders.UserAgent, "Mozilla/5.0")
            }
            if (resp.status.isSuccess()) resp.bodyAsText() else null
        }.getOrNull() ?: return null

        val jsPath = Regex("""/assets/index[^"']+\.js""").find(html)?.value ?: return null
        val js = runCatching {
            val resp = httpClient.get("https://music.apple.com$jsPath")
            if (resp.status.isSuccess()) resp.bodyAsText() else null
        }.getOrNull() ?: return null

        val token = Regex("""eyJhbGciOiJFUzI1NiIsInR5cCI6IkpXVCIsImtpZCI6[A-Za-z0-9._-]+""")
            .find(js)?.value
        if (token != null) appleBearerToken = token
        return token
    }

    private fun extractEditorialVideoUrl(body: String): String? {
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
        val hits = root["results"]?.jsonObject?.get("songs")?.jsonObject?.get("data")?.jsonArray ?: return null
        for (hit in hits) {
            val video = (hit as? JsonObject)?.get("attributes")?.jsonObject?.get("editorialVideo")?.jsonObject ?: continue
            val candidate = video["motionDetailTall"]?.jsonObject?.get("video")?.jsonPrimitive?.contentOrNull
                ?: video["motionDetailSquare"]?.jsonObject?.get("video")?.jsonPrimitive?.contentOrNull
                ?: video["motionSquareVideo1x1"]?.jsonObject?.get("video")?.jsonPrimitive?.contentOrNull
            if (!candidate.isNullOrBlank()) return candidate
        }
        return null
    }
}
