package com.auramusic.core.network

import android.net.Uri
import android.util.Base64
import com.auramusic.core.model.AudioSourceType
import com.auramusic.core.model.Playlist
import com.auramusic.core.model.Track
import io.ktor.client.HttpClient
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import io.ktor.http.parameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

@Serializable
data class SpotifySyncResult(
    val savedTracks: List<Track>,
    val playlists: List<Playlist>,
    val matchedCount: Int,
    val totalCount: Int
)

@Serializable
private data class SpotifyTokenResponse(
    @SerialName("access_token") val accessToken: String,
    @SerialName("token_type") val tokenType: String = "Bearer",
    @SerialName("expires_in") val expiresIn: Long = 3600L,
    @SerialName("refresh_token") val refreshToken: String? = null
)

@Serializable
private data class SpotifyUserProfile(
    val id: String = "",
    @SerialName("display_name") val displayName: String? = null
)

@Serializable
private data class SpotifySavedTracksPage(
    val items: List<SpotifySavedTrackItem> = emptyList(),
    val next: String? = null
)

@Serializable
private data class SpotifySavedTrackItem(
    val track: SpotifyTrackDto? = null
)

@Serializable
private data class SpotifyPlaylistsPage(
    val items: List<SpotifyPlaylistDto> = emptyList(),
    val next: String? = null
)

@Serializable
private data class SpotifyPlaylistDto(
    val id: String,
    val name: String,
    val description: String? = null,
    val images: List<SpotifyImageDto> = emptyList(),
    val tracks: SpotifyPlaylistTracksRef? = null
)

@Serializable
private data class SpotifyPlaylistTracksRef(
    val total: Int = 0
)

@Serializable
private data class SpotifyPlaylistTracksPage(
    val items: List<SpotifySavedTrackItem> = emptyList(),
    val next: String? = null
)

@Serializable
private data class SpotifyTrackDto(
    val id: String? = null,
    val name: String = "",
    @SerialName("duration_ms") val durationMs: Long = 0L,
    val artists: List<SpotifyArtistDto> = emptyList(),
    val album: SpotifyAlbumDto? = null
)

@Serializable
private data class SpotifyArtistDto(
    val name: String = ""
)

@Serializable
private data class SpotifyAlbumDto(
    val name: String = "",
    val images: List<SpotifyImageDto> = emptyList()
)

@Serializable
private data class SpotifyImageDto(
    val url: String = ""
)

/**
 * Handles Spotify OAuth 2.0 PKCE authentication and library synchronization
 * (Saved Tracks & Playlists) with fuzzy YouTube Music track matching.
 */
@Singleton
class SpotifySyncManager @Inject constructor(
    private val httpClient: HttpClient,
    private val json: Json,
    private val accountPreferences: AccountPreferences,
    private val ytClient: YouTubeMusicClient
) {
    companion object {
        const val REDIRECT_URI = "auramusic://callback"
        private const val AUTH_URL = "https://accounts.spotify.com/authorize"
        private const val TOKEN_URL = "https://accounts.spotify.com/api/token"
        private const val API_BASE = "https://api.spotify.com/v1"
        private const val SCOPES =
            "user-library-read playlist-read-private playlist-read-collaborative user-read-private"
    }

    suspend fun buildAuthorizationUrl(clientId: String): String {
        val verifier = generateCodeVerifier()
        val challenge = generateCodeChallenge(verifier)
        accountPreferences.savePkceVerifier(verifier, clientId)

        return Uri.parse(AUTH_URL).buildUpon()
            .appendQueryParameter("client_id", clientId)
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("redirect_uri", REDIRECT_URI)
            .appendQueryParameter("code_challenge_method", "S256")
            .appendQueryParameter("code_challenge", challenge)
            .appendQueryParameter("scope", SCOPES)
            .build()
            .toString()
    }

    suspend fun exchangeCodeForToken(clientId: String, code: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val verifier = accountPreferences.consumePkceVerifier()
                    ?: error("Missing PKCE code verifier; restart Spotify sign-in.")

                val response = httpClient.submitForm(
                    url = TOKEN_URL,
                    formParameters = parameters {
                        append("client_id", clientId)
                        append("grant_type", "authorization_code")
                        append("code", code)
                        append("redirect_uri", REDIRECT_URI)
                        append("code_verifier", verifier)
                    }
                )
                if (!response.status.isSuccess()) {
                    error("Spotify token exchange failed: HTTP ${response.status.value}")
                }
                val token = json.decodeFromString<SpotifyTokenResponse>(response.bodyAsText())
                val displayName = fetchDisplayName(token.accessToken)
                accountPreferences.setSpotifyTokens(
                    accessToken = token.accessToken,
                    refreshToken = token.refreshToken,
                    expiresInSeconds = token.expiresIn,
                    displayName = displayName,
                    clientId = clientId
                )
            }
        }

    suspend fun syncSpotifyLibrary(): Result<SpotifySyncResult> = withContext(Dispatchers.IO) {
        runCatching {
            val accessToken = getValidAccessToken()
                ?: error("Spotify account is not connected.")

            val savedDtos = fetchAllSavedTracks(accessToken)
            val playlistDtos = fetchAllPlaylists(accessToken)

            val semaphore = Semaphore(4)
            val matchCache = ConcurrentHashMap<String, Track>()

            val savedTracks = coroutineScope {
                savedDtos.map { dto ->
                    async {
                        matchSpotifyTrack(dto, semaphore, matchCache, isLiked = true)
                    }
                }.awaitAll()
            }

            val playlists = mutableListOf<Playlist>()
            for (playlistDto in playlistDtos) {
                val rawTracks = fetchPlaylistTracks(accessToken, playlistDto.id)
                val matchedTracks = coroutineScope {
                    rawTracks.map { dto ->
                        async {
                            matchSpotifyTrack(dto, semaphore, matchCache, isLiked = false)
                        }
                    }.awaitAll()
                }
                playlists.add(
                    Playlist(
                        id = "sp_pl_${playlistDto.id}",
                        title = playlistDto.name,
                        description = playlistDto.description.orEmpty(),
                        artworkUrl = playlistDto.images.firstOrNull()?.url
                            ?: matchedTracks.firstOrNull()?.artworkUrl,
                        source = AudioSourceType.SPOTIFY_MATCHED,
                        trackCount = matchedTracks.size,
                        tracks = matchedTracks
                    )
                )
            }

            val allUnique = (savedTracks + playlists.flatMap { it.tracks }).distinctBy { it.id }
            val matchedCount = allUnique.count { !it.videoId.isNullOrBlank() }

            SpotifySyncResult(
                savedTracks = savedTracks,
                playlists = playlists,
                matchedCount = matchedCount,
                totalCount = allUnique.size
            )
        }
    }

    private suspend fun getValidAccessToken(): String? {
        val current = accountPreferences.getSpotifyAccessToken() ?: return null
        val expiresAt = accountPreferences.getSpotifyTokenExpiresAt()
        if (System.currentTimeMillis() < expiresAt) {
            return current
        }
        val refreshToken = accountPreferences.getSpotifyRefreshToken() ?: return current
        val clientId = accountPreferences.getSpotifyClientId() ?: return current

        val refreshed = runCatching {
            val response = httpClient.submitForm(
                url = TOKEN_URL,
                formParameters = parameters {
                    append("client_id", clientId)
                    append("grant_type", "refresh_token")
                    append("refresh_token", refreshToken)
                }
            )
            if (!response.status.isSuccess()) return@runCatching null
            val token = json.decodeFromString<SpotifyTokenResponse>(response.bodyAsText())
            accountPreferences.setSpotifyTokens(
                accessToken = token.accessToken,
                refreshToken = token.refreshToken ?: refreshToken,
                expiresInSeconds = token.expiresIn,
                clientId = clientId
            )
            token.accessToken
        }.getOrNull()

        return refreshed ?: current
    }

    private suspend fun fetchDisplayName(accessToken: String): String? {
        val response = runCatching {
            httpClient.get("$API_BASE/me") {
                header(HttpHeaders.Authorization, "Bearer $accessToken")
            }
        }.getOrNull() ?: return null
        if (!response.status.isSuccess()) return null
        return runCatching {
            json.decodeFromString<SpotifyUserProfile>(response.bodyAsText()).displayName
        }.getOrNull()
    }

    private suspend fun fetchAllSavedTracks(accessToken: String): List<SpotifyTrackDto> {
        val result = mutableListOf<SpotifyTrackDto>()
        var nextUrl: String? = "$API_BASE/me/tracks?limit=50"
        while (nextUrl != null) {
            val response = httpClient.get(nextUrl) {
                header(HttpHeaders.Authorization, "Bearer $accessToken")
            }
            if (!response.status.isSuccess()) break
            val page = json.decodeFromString<SpotifySavedTracksPage>(response.bodyAsText())
            page.items.mapNotNull { it.track }.forEach { result.add(it) }
            nextUrl = page.next
        }
        return result
    }

    private suspend fun fetchAllPlaylists(accessToken: String): List<SpotifyPlaylistDto> {
        val result = mutableListOf<SpotifyPlaylistDto>()
        var nextUrl: String? = "$API_BASE/me/playlists?limit=50"
        while (nextUrl != null) {
            val response = httpClient.get(nextUrl) {
                header(HttpHeaders.Authorization, "Bearer $accessToken")
            }
            if (!response.status.isSuccess()) break
            val page = json.decodeFromString<SpotifyPlaylistsPage>(response.bodyAsText())
            result.addAll(page.items)
            nextUrl = page.next
        }
        return result
    }

    private suspend fun fetchPlaylistTracks(
        accessToken: String,
        playlistId: String
    ): List<SpotifyTrackDto> {
        val result = mutableListOf<SpotifyTrackDto>()
        var nextUrl: String? = "$API_BASE/playlists/$playlistId/tracks?limit=100"
        while (nextUrl != null) {
            val response = httpClient.get(nextUrl) {
                header(HttpHeaders.Authorization, "Bearer $accessToken")
            }
            if (!response.status.isSuccess()) break
            val page = json.decodeFromString<SpotifyPlaylistTracksPage>(response.bodyAsText())
            page.items.mapNotNull { it.track }.forEach { result.add(it) }
            nextUrl = page.next
        }
        return result
    }

    private suspend fun matchSpotifyTrack(
        dto: SpotifyTrackDto,
        semaphore: Semaphore,
        cache: ConcurrentHashMap<String, Track>,
        isLiked: Boolean
    ): Track {
        val spotifyId = dto.id ?: "${dto.name}_${dto.artists.firstOrNull()?.name.orEmpty()}"
        cache[spotifyId]?.let { cached ->
            return if (isLiked && !cached.isLiked) cached.copy(isLiked = true) else cached
        }

        val primaryArtist = dto.artists.firstOrNull()?.name.orEmpty()
        val allArtists = dto.artists.joinToString(", ") { it.name }.ifBlank { "Unknown Artist" }
        val query = "${dto.name} $primaryArtist".trim()

        val candidates = semaphore.withPermit {
            runCatching { ytClient.searchTracks(query) }.getOrDefault(emptyList())
        }

        val bestMatch = pickBestMatch(dto.name, primaryArtist, dto.durationMs, candidates)
        val track = Track(
            id = "sp_$spotifyId",
            title = dto.name,
            artist = allArtists,
            album = dto.album?.name.orEmpty(),
            durationMs = dto.durationMs.takeIf { it > 0L } ?: (bestMatch?.durationMs ?: 0L),
            artworkUrl = dto.album?.images?.firstOrNull()?.url ?: bestMatch?.artworkUrl,
            sourceType = AudioSourceType.SPOTIFY_MATCHED,
            videoId = bestMatch?.videoId,
            spotifyId = dto.id,
            formatLabel = bestMatch?.formatLabel ?: "OPUS",
            sampleRateHz = bestMatch?.sampleRateHz ?: 48000,
            bitDepth = bestMatch?.bitDepth ?: 16,
            bitrateKbps = bestMatch?.bitrateKbps ?: 160,
            isLiked = isLiked
        )
        cache[spotifyId] = track
        return track
    }

    private fun pickBestMatch(
        targetTitle: String,
        targetArtist: String,
        targetDurationMs: Long,
        candidates: List<Track>
    ): Track? {
        if (candidates.isEmpty()) return null
        val normTitle = normalize(targetTitle)
        val normArtist = normalize(targetArtist)

        return candidates.maxByOrNull { candidate ->
            var score = 0.0
            val candTitle = normalize(candidate.title)
            val candArtist = normalize(candidate.artist)

            if (candTitle == normTitle) score += 60.0
            else if (candTitle.contains(normTitle) || normTitle.contains(candTitle)) score += 35.0
            else score += tokenOverlap(normTitle, candTitle) * 35.0

            if (normArtist.isNotEmpty()) {
                if (candArtist == normArtist) score += 30.0
                else if (candArtist.contains(normArtist) || normArtist.contains(candArtist)) score += 20.0
                else score += tokenOverlap(normArtist, candArtist) * 20.0
            }

            if (targetDurationMs > 0L && candidate.durationMs > 0L) {
                val diffSec = abs(targetDurationMs - candidate.durationMs) / 1000.0
                score += (10.0 - (diffSec / 2.0)).coerceAtLeast(-15.0)
            }
            val lowerTarget = targetTitle.lowercase()
            val lowerCand = candidate.title.lowercase()
            for (mod in listOf("live", "cover", "remix", "slowed", "reverb", "karaoke", "instrumental", "nightcore", "sped up", "8d", "mashup")) {
                val candHas = lowerCand.contains(mod)
                val targetHas = lowerTarget.contains(mod)
                if (candHas && !targetHas) score -= 35.0
                else if (candHas && targetHas) score += 15.0
            }
            score
        }
    }

    private fun normalize(value: String): String =
        value.lowercase()
            .replace(Regex("""\([^)]*\)|\[[^\]]*]"""), "")
            .replace(Regex("""[^a-z0-9\s]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()

    private fun tokenOverlap(a: String, b: String): Double {
        val setA = a.split(" ").filter { it.isNotBlank() }.toSet()
        val setB = b.split(" ").filter { it.isNotBlank() }.toSet()
        if (setA.isEmpty() || setB.isEmpty()) return 0.0
        val intersection = setA.intersect(setB).size.toDouble()
        return intersection / maxOf(setA.size, setB.size).toDouble()
    }

    private fun generateCodeVerifier(): String {
        val bytes = ByteArray(64)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    private fun generateCodeChallenge(verifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
        return Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }
}
