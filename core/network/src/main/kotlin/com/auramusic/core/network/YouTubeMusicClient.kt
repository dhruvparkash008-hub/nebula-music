package com.auramusic.core.network

import com.auramusic.core.model.AudioSourceType
import com.auramusic.core.model.Playlist
import com.auramusic.core.model.Track
import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class InnerTubeAudioFormat(
    val itag: Int,
    val url: String,
    val mimeType: String,
    val codec: String,
    val bitrateBps: Long,
    val bitrateKbps: Int,
    val sampleRateHz: Int,
    val channels: Int = 2,
    val contentLength: Long? = null,
    val approxDurationMs: Long? = null
)

data class ArtistPageData(
    val name: String,
    val browseId: String? = null,
    val imageUrl: String? = null,
    val description: String = "",
    val subscribers: String = "",
    val topTracks: List<Track> = emptyList(),
    val albums: List<Playlist> = emptyList()
)

data class CategorizedSearchResult(
    val artists: List<ArtistPageData> = emptyList(),
    val tracks: List<Track> = emptyList(),
    val albums: List<Playlist> = emptyList(),
    val playlists: List<Playlist> = emptyList()
)

enum class InnerTubeClient(
    val clientName: String,
    val clientVersion: String,
    val userAgent: String,
    val osName: String? = null,
    val osVersion: String? = null,
    val deviceModel: String? = null
) {
    WEB_REMIX(
        clientName = "WEB_REMIX",
        clientVersion = "1.20250310.01.00",
        userAgent = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.0.0 Safari/537.36"
    ),
    ANDROID_VR(
        clientName = "ANDROID_VR",
        clientVersion = "1.60.19",
        userAgent = "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
        osName = "Android",
        osVersion = "12L",
        deviceModel = "Quest 3"
    ),
    IOS(
        clientName = "IOS",
        clientVersion = "20.10.4",
        userAgent = "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_1 like Mac OS X;)",
        osName = "iPhone",
        osVersion = "18.3.1.22D72",
        deviceModel = "iPhone16,2"
    )
}

/**
 * Ktor-based YouTube Music InnerTube API client supporting `browse`, `search`,
 * `next`, and `player` endpoints with optional `Cookie` / `SAPISIDHASH` authentication.
 */
@Singleton
class YouTubeMusicClient @Inject constructor(
    private val httpClient: HttpClient,
    private val json: Json,
    private val accountPreferences: AccountPreferences
) {
    companion object {
        private const val BASE_URL = "https://music.youtube.com/youtubei/v1"
        private const val ORIGIN = "https://music.youtube.com"
        private const val SEARCH_SONGS_PARAMS = "EgWKAQIIAWoKEAMQBBAJEAoQBQ=="
        private const val HOME_BROWSE_ID = "FEmusic_home"
        private const val CHARTS_BROWSE_ID = "FEmusic_charts"
        private const val EXPLORE_BROWSE_ID = "FEmusic_explore"

        private val BRACKET_CONTENT_REGEX = Regex("""\s*[\(\[\{][^\)\]\}]*[\)\]\}]""")
        private val FEAT_SUFFIX_REGEX = Regex("""\b(feat\.?|ft\.?|featuring)\b.*$""", RegexOption.IGNORE_CASE)
        private val NON_ALNUM_REGEX = Regex("""[^a-z0-9\s]""")
        private val MULTISPACE_REGEX = Regex("""\s+""")

        private val CURATED_HOME_QUERIES = listOf(
            "ytm_curated_trending" to ("Trending Hits" to "Top Hits 2025"),
            "ytm_curated_lofi" to ("Lo-Fi & Focus" to "Chill Lo-Fi Beats"),
            "ytm_curated_electronic" to ("Electronic Pulse" to "Electronic Dance Hits"),
            "ytm_curated_indie" to ("Indie & Alt" to "Indie Pop Essentials")
        )

        private val CURATED_CHART_QUERIES = listOf(
            "ytm_chart_global" to ("Global Top 50" to "Global Top Charts 2025"),
            "ytm_chart_viral" to ("Viral Hits" to "Viral Music Charts"),
            "ytm_chart_new" to ("New Music Friday" to "New Music Releases 2025")
        )
    }

    @Volatile
    private var cachedVisitorData: String? = null

    suspend fun getArtistPhotoUrl(artistName: String): String? = withContext(Dispatchers.IO) {
        val primaryArtist = artistName.split(",", "&", "feat.", "ft.", "•")
            .firstOrNull()
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: return@withContext null

        val artistBody = buildContextBody(InnerTubeClient.WEB_REMIX) {
            put("query", primaryArtist)
            put("params", "EgWKAQIgAWoKEAkQChADEAUQBA%3D%3D")
        }
        val root = postInnerTube("search", artistBody, InnerTubeClient.WEB_REMIX) ?: return@withContext null
        val items = mutableListOf<JsonObject>()
        collectObjectsByKey(root, "musicResponsiveListItemRenderer", items)
        items.firstNotNullOfOrNull { item ->
            extractThumbnailUrl(item)
        }
    }

    suspend fun searchTracks(query: String): List<Track> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return@withContext emptyList()

        val songBody = buildContextBody(InnerTubeClient.WEB_REMIX) {
            put("query", trimmed)
            put("params", SEARCH_SONGS_PARAMS)
        }
        val songRoot = postInnerTube("search", songBody, InnerTubeClient.WEB_REMIX)
        val songTracks = songRoot?.let { extractSearchTracks(it) }.orEmpty()
        if (songTracks.isNotEmpty()) return@withContext rankTracksForQuery(trimmed, songTracks)

        // Fallback to unfiltered search when song-scoped params return empty
        val generalBody = buildContextBody(InnerTubeClient.WEB_REMIX) {
            put("query", trimmed)
        }
        val generalRoot = postInnerTube("search", generalBody, InnerTubeClient.WEB_REMIX)
            ?: return@withContext emptyList()
        rankTracksForQuery(trimmed, extractSearchTracks(generalRoot))
    }

    suspend fun searchCategorized(query: String): CategorizedSearchResult = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return@withContext CategorizedSearchResult()

        coroutineScope {
            val generalDeferred = async {
                val generalBody = buildContextBody(InnerTubeClient.WEB_REMIX) {
                    put("query", trimmed)
                }
                postInnerTube("search", generalBody, InnerTubeClient.WEB_REMIX)
            }
            val songTracksDeferred = async {
                runCatching { searchTracks(trimmed) }.getOrDefault(emptyList())
            }

            val generalRoot = generalDeferred.await()
            val songTracks = songTracksDeferred.await()

            val artists = mutableListOf<ArtistPageData>()
            val albums = mutableListOf<Playlist>()
            val playlists = mutableListOf<Playlist>()
            val responsiveTracks = mutableListOf<Track>()

            if (generalRoot != null) {
                val items = mutableListOf<JsonObject>()
                collectObjectsByKey(generalRoot, "musicResponsiveListItemRenderer", items)
                for (item in items) {
                    val browseId = item["navigationEndpoint"]?.jsonObject
                        ?.get("browseEndpoint")?.jsonObject
                        ?.get("browseId")?.jsonPrimitive?.contentOrNull

                    when {
                        browseId?.startsWith("UC") == true -> {
                            val name = extractFlexColumnText(item, 0)
                            if (name.isNotBlank()) {
                                artists.add(
                                    ArtistPageData(
                                        name = name,
                                        browseId = browseId,
                                        imageUrl = extractThumbnailUrl(item["thumbnail"])
                                    )
                                )
                            }
                        }
                        browseId?.startsWith("MPRE") == true || browseId?.startsWith("OLAK") == true -> {
                            val title = extractFlexColumnText(item, 0)
                            if (title.isNotBlank()) {
                                albums.add(
                                    Playlist(
                                        id = browseId,
                                        title = title,
                                        description = extractFlexColumnText(item, 1),
                                        artworkUrl = extractThumbnailUrl(item["thumbnail"]),
                                        source = AudioSourceType.YOUTUBE_MUSIC
                                    )
                                )
                            }
                        }
                        browseId?.startsWith("VL") == true ||
                            browseId?.startsWith("PL") == true ||
                            browseId?.startsWith("RDCLAK") == true -> {
                            val title = extractFlexColumnText(item, 0)
                            if (title.isNotBlank()) {
                                playlists.add(
                                    Playlist(
                                        id = browseId,
                                        title = title,
                                        description = extractFlexColumnText(item, 1),
                                        artworkUrl = extractThumbnailUrl(item["thumbnail"]),
                                        source = AudioSourceType.YOUTUBE_MUSIC
                                    )
                                )
                            }
                        }
                        else -> {
                            parseResponsiveTrack(item)?.let { responsiveTracks.add(it) }
                        }
                    }
                }
            }

            val combinedTracks = rankTracksForQuery(
                trimmed,
                deduplicateTracks(
                    (songTracks + responsiveTracks).distinctBy { it.videoId ?: it.id }
                )
            )

            CategorizedSearchResult(
                artists = artists.distinctBy { it.browseId ?: it.name },
                tracks = combinedTracks,
                albums = albums.distinctBy { it.id },
                playlists = playlists.distinctBy { it.id }
            )
        }
    }

    private fun extractFlexColumnText(item: JsonObject, index: Int): String =
        item["flexColumns"]?.jsonArray
            ?.getOrNull(index)?.jsonObject
            ?.get("musicResponsiveListItemFlexColumnRenderer")?.jsonObject
            ?.get("text")?.let { extractRunsText(it) }
            .orEmpty()

    private fun extractSearchTracks(root: JsonObject): List<Track> {
        val items = mutableListOf<JsonObject>()
        collectObjectsByKey(root, "musicResponsiveListItemRenderer", items)
        val responsiveTracks = items.mapNotNull { parseResponsiveTrack(it) }
        if (responsiveTracks.isNotEmpty()) {
            return deduplicateTracks(responsiveTracks.distinctBy { it.videoId ?: it.id })
        }
        val twoRowItems = mutableListOf<JsonObject>()
        collectObjectsByKey(root, "musicTwoRowItemRenderer", twoRowItems)
        return deduplicateTracks(
            twoRowItems.mapNotNull { parseTwoRowTrack(it) }
                .distinctBy { it.videoId ?: it.id }
        )
    }

    suspend fun getHomeFeed(): List<Playlist> = withContext(Dispatchers.IO) {
        val body = buildContextBody(InnerTubeClient.WEB_REMIX) {
            put("browseId", HOME_BROWSE_ID)
        }
        val root = postInnerTube("browse", body, InnerTubeClient.WEB_REMIX)
        val playlists = root?.let { parseBrowsePlaylists(it, "ytm_shelf") }.orEmpty().toMutableList()

        if (playlists.isEmpty()) {
            playlists.addAll(fetchCuratedPlaylists(CURATED_HOME_QUERIES, "Curated YouTube Music Mix"))
        }

        playlists.distinctBy { it.id }
    }

    /**
     * Fetches YouTube Music Explore / Charts playlists (`FEmusic_charts` with
     * `FEmusic_explore` and curated chart fallbacks).
     */
    suspend fun getExploreCharts(): List<Playlist> = withContext(Dispatchers.IO) {
        val chartsBody = buildContextBody(InnerTubeClient.WEB_REMIX) {
            put("browseId", CHARTS_BROWSE_ID)
        }
        val chartsRoot = postInnerTube("browse", chartsBody, InnerTubeClient.WEB_REMIX)
        val playlists = chartsRoot?.let { parseBrowsePlaylists(it, "ytm_chart") }.orEmpty().toMutableList()

        if (playlists.isEmpty()) {
            val exploreBody = buildContextBody(InnerTubeClient.WEB_REMIX) {
                put("browseId", EXPLORE_BROWSE_ID)
            }
            val exploreRoot = postInnerTube("browse", exploreBody, InnerTubeClient.WEB_REMIX)
            if (exploreRoot != null) {
                playlists.addAll(parseBrowsePlaylists(exploreRoot, "ytm_explore"))
            }
        }

        if (playlists.isEmpty()) {
            playlists.addAll(fetchCuratedPlaylists(CURATED_CHART_QUERIES, "YouTube Music Charts"))
        }

        playlists.distinctBy { it.id }
    }

    /**
     * Deduplicates [tracks] by normalizing remixes, bracketed tags, featured-artist
     * suffixes, and extra whitespace in titles and artist names.
     */
    fun deduplicateTracks(tracks: List<Track>): List<Track> {
        if (tracks.size <= 1) return tracks
        val seenKeys = HashSet<String>(tracks.size)
        val result = ArrayList<Track>(tracks.size)
        for (track in tracks) {
            val normTitle = normalizeForDedup(track.title)
            val normArtist = normalizeForDedup(track.artist)
            val key = if (normTitle.isNotBlank()) {
                "$normTitle|$normArtist"
            } else {
                track.videoId ?: track.id
            }
            if (seenKeys.add(key)) {
                result.add(track)
            }
        }
        return result
    }

    private val studioAudioVideoIds = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val musicVideoIds = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    private val strongVersionModifiers = setOf(
        "live", "cover", "remix", "karaoke", "slowed", "reverb",
        "8d", "nightcore", "sped up", "mashup", "extended", "instrumental"
    )
    private val softVersionModifiers = setOf(
        "remaster", "remastered", "acoustic", "unplugged",
        "lyric video", "official video", "music video", "official music video"
    )

    fun rankTracksForQuery(query: String, candidates: List<Track>): List<Track> {
        if (candidates.size <= 1) return candidates
        val lowerQuery = query.lowercase()
        val allModifiers = strongVersionModifiers + softVersionModifiers
        return candidates.sortedByDescending { track ->
            var score = 0
            val lowerTitle = track.title.lowercase()
            for (mod in allModifiers) {
                val candHas = lowerTitle.contains(mod)
                val queryHas = lowerQuery.contains(mod)
                if (candHas && !queryHas) {
                    score -= if (mod in strongVersionModifiers) 35 else 15
                } else if (candHas && queryHas) {
                    score += 18
                }
            }
            if (track.album.isNotBlank()) score += 4
            if (track.durationMs > 0L) score += 5
            val vid = track.videoId
            if (vid != null) {
                if (vid in studioAudioVideoIds) score += 40
                if (vid in musicVideoIds && !lowerQuery.contains("video")) score -= 45
            }
            score
        }
    }

    fun pickBestTrackMatch(
        targetTitle: String,
        targetArtist: String,
        targetAlbum: String = "",
        targetDurationMs: Long = 0L,
        candidates: List<Track>,
        durationToleranceMs: Long = ((targetDurationMs * 0.12).toLong()).coerceAtLeast(12_000L),
        minConfidenceScore: Double = 15.0
    ): Track? {
        if (candidates.isEmpty()) return null
        val normTitle = normalizeForDedup(targetTitle)
        val normArtist = normalizeForDedup(targetArtist)
        val normAlbum = normalizeForDedup(targetAlbum)
        val lowerTarget = targetTitle.lowercase()
        val allModifiers = strongVersionModifiers + softVersionModifiers
        val targetArtistTokens = normArtist.split(" ").filter { it.length > 1 }.toSet()

        val scored = candidates.map { cand ->
            var score = 0.0
            val candTitle = normalizeForDedup(cand.title)
            val candArtist = normalizeForDedup(cand.artist)
            val candAlbum = normalizeForDedup(cand.album)

            if (candTitle == normTitle && normTitle.isNotEmpty()) score += 60.0
            else if (normTitle.isNotEmpty() && (candTitle.contains(normTitle) || normTitle.contains(candTitle))) score += 35.0
            else if (normTitle.isNotEmpty()) {
                val a = normTitle.split(" ").filter { it.isNotBlank() }.toSet()
                val b = candTitle.split(" ").filter { it.isNotBlank() }.toSet()
                if (a.isNotEmpty() && b.isNotEmpty()) {
                    score += (a.intersect(b).size.toDouble() / maxOf(a.size, b.size)) * 35.0
                }
            }

            if (normArtist.isNotEmpty()) {
                if (candArtist == normArtist) score += 30.0
                else if (candArtist.contains(normArtist) || normArtist.contains(candArtist)) score += 20.0
                else if (targetArtistTokens.isNotEmpty()) {
                    val candArtistTokens = candArtist.split(" ").filter { it.length > 1 }.toSet()
                    if (candArtistTokens.isNotEmpty()) {
                        val overlap = targetArtistTokens.intersect(candArtistTokens).size.toDouble() /
                            maxOf(targetArtistTokens.size, candArtistTokens.size)
                        score += overlap * 24.0
                    }
                }
            }

            if (normAlbum.isNotEmpty() && candAlbum.isNotEmpty()) {
                if (candAlbum == normAlbum || candAlbum.contains(normAlbum) || normAlbum.contains(candAlbum)) {
                    score += 10.0
                }
            }

            if (targetDurationMs > 0L && cand.durationMs > 0L) {
                val diffMs = kotlin.math.abs(targetDurationMs - cand.durationMs)
                if (diffMs <= durationToleranceMs) {
                    val ratio = 1.0 - (diffMs.toDouble() / durationToleranceMs.toDouble())
                    score += 14.0 * ratio
                } else {
                    val overSec = (diffMs - durationToleranceMs) / 1000.0
                    score -= (8.0 + overSec * 0.75).coerceAtMost(32.0)
                }
            }

            val lowerCand = cand.title.lowercase()
            for (mod in allModifiers) {
                val candHas = lowerCand.contains(mod)
                val targetHas = lowerTarget.contains(mod)
                if (candHas && !targetHas) {
                    score -= if (mod in strongVersionModifiers) 35.0 else 15.0
                } else if (candHas && targetHas) {
                    score += 18.0
                }
            }
            val vid = cand.videoId
            if (vid != null) {
                if (vid in studioAudioVideoIds) score += 40.0
                if (vid in musicVideoIds && !lowerTarget.contains("video")) score -= 45.0
            }
            cand to score
        }

        val best = scored.maxByOrNull { it.second } ?: return null
        if (normTitle.isNotEmpty() && best.second < minConfidenceScore) {
            return candidates.firstOrNull()
        }
        return best.first
    }

    private fun normalizeForDedup(raw: String): String {
        if (raw.isBlank()) return ""
        return raw
            .replace(BRACKET_CONTENT_REGEX, " ")
            .replace(FEAT_SUFFIX_REGEX, " ")
            .lowercase()
            .replace(NON_ALNUM_REGEX, " ")
            .replace(MULTISPACE_REGEX, " ")
            .trim()
    }

    private fun parseBrowsePlaylists(root: JsonObject, idPrefix: String): List<Playlist> {
        val playlists = mutableListOf<Playlist>()
        val shelves = mutableListOf<JsonObject>()
        collectObjectsByKey(root, "musicCarouselShelfRenderer", shelves)
        collectObjectsByKey(root, "musicShelfRenderer", shelves)

        for (shelf in shelves) {
            val shelfTitle = extractRunsText(
                shelf["header"]?.jsonObject
                    ?.get("musicCarouselShelfBasicHeaderRenderer")?.jsonObject
                    ?.get("title")
                    ?: shelf["title"]
            ).ifBlank { "Recommended" }

            val contents = shelf["contents"]?.jsonArray ?: continue
            val shelfTracks = mutableListOf<Track>()
            for (entry in contents) {
                val obj = (entry as? JsonObject) ?: continue
                val twoRow = obj["musicTwoRowItemRenderer"]?.jsonObject
                if (twoRow != null) {
                    val playlist = parseTwoRowPlaylist(twoRow)
                    if (playlist != null) {
                        playlists.add(playlist)
                    } else {
                        parseTwoRowTrack(twoRow)?.let { shelfTracks.add(it) }
                    }
                }
                val responsive = obj["musicResponsiveListItemRenderer"]?.jsonObject
                if (responsive != null) {
                    parseResponsiveTrack(responsive)?.let { shelfTracks.add(it) }
                }
            }
            val dedupedTracks = deduplicateTracks(shelfTracks)
            if (dedupedTracks.isNotEmpty()) {
                playlists.add(
                    Playlist(
                        id = "${idPrefix}_${shelfTitle.lowercase().replace(Regex("[^a-z0-9]+"), "_")}",
                        title = shelfTitle,
                        description = "YouTube Music",
                        artworkUrl = dedupedTracks.firstOrNull()?.artworkUrl,
                        source = AudioSourceType.YOUTUBE_MUSIC,
                        trackCount = dedupedTracks.size,
                        tracks = dedupedTracks
                    )
                )
            }
        }
        return playlists
    }

    private suspend fun fetchCuratedPlaylists(
        queries: List<Pair<String, Pair<String, String>>>,
        defaultDescription: String
    ): List<Playlist> = coroutineScope {
        queries.map { (id, titleAndQuery) ->
            async {
                val (title, query) = titleAndQuery
                val tracks = deduplicateTracks(
                    runCatching { searchTracks(query) }.getOrDefault(emptyList())
                )
                if (tracks.isEmpty()) {
                    null
                } else {
                    Playlist(
                        id = id,
                        title = title,
                        description = defaultDescription,
                        artworkUrl = tracks.firstOrNull()?.artworkUrl,
                        source = AudioSourceType.YOUTUBE_MUSIC,
                        trackCount = tracks.size,
                        tracks = tracks
                    )
                }
            }
        }.awaitAll().filterNotNull()
    }

    suspend fun getPlaylistTracks(
        browseId: String,
        fallbackTitle: String = "",
        fallbackArtworkUrl: String? = null
    ): List<Track> = withContext(Dispatchers.IO) {
        if (browseId.isBlank() && fallbackTitle.isBlank()) return@withContext emptyList()
        val tracks = runCatching {
            var result: List<Track> = emptyList()
            if (browseId.isNotBlank()) {
                val effectiveBrowseId = if (
                    browseId.startsWith("PL") ||
                    browseId.startsWith("OLAK") ||
                    browseId.startsWith("RDCLAK")
                ) {
                    "VL$browseId"
                } else {
                    browseId
                }
                val body = buildContextBody(InnerTubeClient.WEB_REMIX) {
                    put("browseId", effectiveBrowseId)
                }
                val root = postInnerTube("browse", body, InnerTubeClient.WEB_REMIX)
                if (root != null) {
                    val headerArtist = extractHeaderArtist(root)
                    val items = mutableListOf<JsonObject>()
                    collectObjectsByKey(root, "musicResponsiveListItemRenderer", items)
                    result = deduplicateTracks(
                        items.mapNotNull { parseResponsiveTrack(it) }.map { track ->
                            if (headerArtist != null && (track.artist.isBlank() || track.artist == "Unknown Artist")) {
                                track.copy(artist = headerArtist)
                            } else {
                                track
                            }
                        }
                    )
                }
                if (result.isEmpty()) {
                    val nextBody = buildContextBody(InnerTubeClient.WEB_REMIX) {
                        put("playlistId", browseId.removePrefix("VL"))
                    }
                    val nextRoot = postInnerTube("next", nextBody, InnerTubeClient.WEB_REMIX)
                    if (nextRoot != null) {
                        val panelItems = mutableListOf<JsonObject>()
                        collectObjectsByKey(nextRoot, "playlistPanelVideoRenderer", panelItems)
                        result = deduplicateTracks(panelItems.mapNotNull { parsePanelTrack(it) })
                    }
                }
            }
            if (result.isEmpty() && fallbackTitle.isNotBlank()) {
                result = searchTracks(fallbackTitle).take(20)
            }
            result
        }.getOrDefault(emptyList())

        if (fallbackArtworkUrl != null) {
            tracks.map { if (it.artworkUrl == null) it.copy(artworkUrl = fallbackArtworkUrl) else it }
        } else {
            tracks
        }
    }

    suspend fun getArtistDetails(artistName: String): ArtistPageData = withContext(Dispatchers.IO) {
        val primaryArtist = artistName.split(",", "&", "feat.", "ft.", "•")
            .firstOrNull()
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: return@withContext ArtistPageData(name = artistName)

        var artistBrowseId: String? = null
        var searchThumb: String? = null

        runCatching {
            val artistBody = buildContextBody(InnerTubeClient.WEB_REMIX) {
                put("query", primaryArtist)
                put("params", "EgWKAQIgAWoKEAkQChADEAUQBA%3D%3D")
            }
            val searchRoot = postInnerTube("search", artistBody, InnerTubeClient.WEB_REMIX)
            if (searchRoot != null) {
                val items = mutableListOf<JsonObject>()
                collectObjectsByKey(searchRoot, "musicResponsiveListItemRenderer", items)
                val match = items.firstOrNull { item ->
                    item["navigationEndpoint"]?.jsonObject
                        ?.get("browseEndpoint")?.jsonObject
                        ?.get("browseId")?.jsonPrimitive?.contentOrNull
                        ?.startsWith("UC") == true
                } ?: items.firstOrNull()

                artistBrowseId = match?.get("navigationEndpoint")?.jsonObject
                    ?.get("browseEndpoint")?.jsonObject
                    ?.get("browseId")?.jsonPrimitive?.contentOrNull
                    ?.takeIf { it.startsWith("UC") }
                searchThumb = match?.let { extractThumbnailUrl(it["thumbnail"]) }
            }
        }

        var resolvedName = primaryArtist
        var description = ""
        var subscribers = ""
        var headerImage: String? = null
        var topTracks: List<Track> = emptyList()
        var albums: List<Playlist> = emptyList()

        if (artistBrowseId != null) {
            runCatching {
                val browseBody = buildContextBody(InnerTubeClient.WEB_REMIX) {
                    put("browseId", artistBrowseId)
                }
                val browseRoot = postInnerTube("browse", browseBody, InnerTubeClient.WEB_REMIX)
                if (browseRoot != null) {
                    val immersiveHeaders = mutableListOf<JsonObject>()
                    collectObjectsByKey(browseRoot, "musicImmersiveHeaderRenderer", immersiveHeaders)
                    val visualHeaders = mutableListOf<JsonObject>()
                    collectObjectsByKey(browseRoot, "musicVisualHeaderRenderer", visualHeaders)
                    val header = immersiveHeaders.firstOrNull() ?: visualHeaders.firstOrNull()

                    if (header != null) {
                        resolvedName = extractRunsText(header["title"]).ifBlank { primaryArtist }
                        description = extractRunsText(header["description"])
                        val subBtn = header["subscriptionButton"]?.jsonObject
                            ?.get("subscribeButtonRenderer")?.jsonObject
                        subscribers = extractRunsText(subBtn?.get("subscriberCountText")).ifBlank {
                            extractRunsText(subBtn?.get("longSubscriberCountText"))
                        }
                        headerImage = extractThumbnailUrl(header["thumbnail"])
                    }

                    val trackItems = mutableListOf<JsonObject>()
                    collectObjectsByKey(browseRoot, "musicResponsiveListItemRenderer", trackItems)
                    topTracks = deduplicateTracks(trackItems.mapNotNull { parseResponsiveTrack(it) })

                    val twoRowItems = mutableListOf<JsonObject>()
                    collectObjectsByKey(browseRoot, "musicTwoRowItemRenderer", twoRowItems)
                    albums = twoRowItems.mapNotNull { parseTwoRowPlaylist(it) }.distinctBy { it.id }
                }
            }
        }

        if (topTracks.isEmpty()) {
            topTracks = runCatching { searchTracks(primaryArtist) }.getOrDefault(emptyList())
        }
        val finalImage = headerImage ?: searchThumb ?: runCatching { getArtistPhotoUrl(primaryArtist) }.getOrNull()

        ArtistPageData(
            name = resolvedName,
            browseId = artistBrowseId,
            imageUrl = finalImage,
            description = description,
            subscribers = subscribers,
            topTracks = topTracks,
            albums = albums
        )
    }

    suspend fun getUpNext(videoId: String): List<Track> = withContext(Dispatchers.IO) {
        if (videoId.isBlank()) return@withContext emptyList()
        val body = buildContextBody(InnerTubeClient.WEB_REMIX) {
            put("videoId", videoId)
            put("isAudioOnly", true)
        }
        val root = postInnerTube("next", body, InnerTubeClient.WEB_REMIX) ?: return@withContext emptyList()
        val items = mutableListOf<JsonObject>()
        collectObjectsByKey(root, "playlistPanelVideoRenderer", items)
        items.mapNotNull { parsePanelTrack(it) }
            .filter { it.videoId != videoId }
            .distinctBy { it.videoId ?: it.id }
    }

    /**
     * Resolves playable audio formats for [videoId] using `WEB_REMIX` -> `ANDROID_VR` -> `IOS`
     * fallback clients.
     */
    suspend fun getPlayerFormats(videoId: String): List<InnerTubeAudioFormat> = withContext(Dispatchers.IO) {
        if (videoId.isBlank()) return@withContext emptyList()
        val clients = listOf(
            InnerTubeClient.WEB_REMIX,
            InnerTubeClient.ANDROID_VR,
            InnerTubeClient.IOS
        )
        for (client in clients) {
            val formats = fetchPlayerFormatsForClient(videoId, client)
            if (formats.isNotEmpty()) {
                return@withContext formats
            }
        }
        emptyList()
    }

    /**
     * Attempts to fetch plain lyrics from YouTube Music's `next` + `browse` lyrics tab.
     */
    suspend fun getLyricsText(videoId: String): String? = withContext(Dispatchers.IO) {
        if (videoId.isBlank()) return@withContext null
        val nextBody = buildContextBody(InnerTubeClient.WEB_REMIX) {
            put("videoId", videoId)
        }
        val nextRoot = postInnerTube("next", nextBody, InnerTubeClient.WEB_REMIX) ?: return@withContext null
        val tabs = mutableListOf<JsonObject>()
        collectObjectsByKey(nextRoot, "tabRenderer", tabs)

        val lyricsBrowseId = tabs.firstNotNullOfOrNull { tab ->
            val title = tab["title"]?.jsonPrimitive?.contentOrNull
            val browseId = tab["endpoint"]?.jsonObject
                ?.get("browseEndpoint")?.jsonObject
                ?.get("browseId")?.jsonPrimitive?.contentOrNull
            if (browseId != null && (title.equals("Lyrics", ignoreCase = true) || browseId.startsWith("MPLYt"))) {
                browseId
            } else {
                null
            }
        } ?: return@withContext null

        val browseBody = buildContextBody(InnerTubeClient.WEB_REMIX) {
            put("browseId", lyricsBrowseId)
        }
        val browseRoot = postInnerTube("browse", browseBody, InnerTubeClient.WEB_REMIX) ?: return@withContext null
        val lyricRenderers = mutableListOf<JsonObject>()
        collectObjectsByKey(browseRoot, "musicDescriptionShelfRenderer", lyricRenderers)
        lyricRenderers.firstOrNull()?.let { renderer ->
            extractRunsText(renderer["description"]).takeIf { it.isNotBlank() }
        }
    }

    private suspend fun fetchPlayerFormatsForClient(
        videoId: String,
        client: InnerTubeClient
    ): List<InnerTubeAudioFormat> {
        val body = buildContextBody(client) {
            put("videoId", videoId)
            put("contentCheckOk", true)
            put("racyCheckOk", true)
        }
        val root = postInnerTube("player", body, client) ?: return emptyList()
        val status = root["playabilityStatus"]?.jsonObject?.get("status")?.jsonPrimitive?.contentOrNull
        if (status != null && status != "OK") {
            return emptyList()
        }
        val streamingData = root["streamingData"]?.jsonObject ?: return emptyList()
        val adaptive = streamingData["adaptiveFormats"]?.jsonArray ?: JsonArray(emptyList())
        val combined = streamingData["formats"]?.jsonArray ?: JsonArray(emptyList())

        return (adaptive + combined)
            .mapNotNull { it as? JsonObject }
            .mapNotNull { parseAudioFormat(it) }
            .sortedByDescending { it.bitrateBps }
    }

    private fun parseAudioFormat(obj: JsonObject): InnerTubeAudioFormat? {
        val url = obj["url"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return null
        val mimeTypeRaw = obj["mimeType"]?.jsonPrimitive?.contentOrNull ?: return null
        if (!mimeTypeRaw.startsWith("audio/", ignoreCase = true)) return null

        val itag = obj["itag"]?.jsonPrimitive?.intOrNull ?: 0
        val bitrateBps = obj["bitrate"]?.jsonPrimitive?.longOrNull ?: 0L
        val sampleRateHz = obj["audioSampleRate"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: 48000
        val channels = obj["audioChannels"]?.jsonPrimitive?.intOrNull ?: 2
        val contentLength = obj["contentLength"]?.jsonPrimitive?.contentOrNull?.toLongOrNull()
        val approxDurationMs = obj["approxDurationMs"]?.jsonPrimitive?.contentOrNull?.toLongOrNull()

        val mimeType = mimeTypeRaw.substringBefore(";").trim()
        val codec = Regex("""codecs="([^"]+)"""")
            .find(mimeTypeRaw)
            ?.groupValues
            ?.getOrNull(1)
            ?.uppercase()
            ?: when {
                mimeType.contains("webm", ignoreCase = true) -> "OPUS"
                mimeType.contains("mp4", ignoreCase = true) -> "AAC"
                else -> "AUDIO"
            }

        return InnerTubeAudioFormat(
            itag = itag,
            url = url,
            mimeType = mimeType,
            codec = codec,
            bitrateBps = bitrateBps,
            bitrateKbps = (bitrateBps / 1000L).toInt().coerceAtLeast(1),
            sampleRateHz = sampleRateHz,
            channels = channels,
            contentLength = contentLength,
            approxDurationMs = approxDurationMs
        )
    }

    private suspend fun postInnerTube(
        endpoint: String,
        body: JsonObject,
        client: InnerTubeClient
    ): JsonObject? {
        val cookie = accountPreferences.getYtmCookie()
        val response = runCatching {
            httpClient.post("$BASE_URL/$endpoint?prettyPrint=false") {
                contentType(ContentType.Application.Json)
                header(HttpHeaders.UserAgent, client.userAgent)
                header("X-YouTube-Client-Name", when (client) {
                    InnerTubeClient.WEB_REMIX -> "67"
                    InnerTubeClient.ANDROID_VR -> "28"
                    InnerTubeClient.IOS -> "5"
                })
                header("X-YouTube-Client-Version", client.clientVersion)
                header("Origin", ORIGIN)
                header("X-Origin", ORIGIN)
                header("Referer", "$ORIGIN/")
                header("X-Goog-AuthUser", "0")
                header("Accept-Language", "en-US,en;q=0.9")
                cachedVisitorData?.let { header("X-Goog-Visitor-Id", it) }
                if (!cookie.isNullOrBlank()) {
                    header(HttpHeaders.Cookie, cookie)
                    computeSapisidHash(cookie)?.let { hash ->
                        header(HttpHeaders.Authorization, "SAPISIDHASH $hash")
                    }
                }
                setBody(body.toString())
            }
        }.getOrNull() ?: return null

        if (!response.status.isSuccess()) return null
        val text = runCatching { response.bodyAsText() }.getOrNull() ?: return null
        val parsed = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull() ?: return null
        parsed["responseContext"]?.jsonObject
            ?.get("visitorData")?.jsonPrimitive?.contentOrNull
            ?.takeIf { it.isNotBlank() }
            ?.let { cachedVisitorData = it }
        return parsed
    }

    private fun buildContextBody(
        client: InnerTubeClient,
        extra: kotlinx.serialization.json.JsonObjectBuilder.() -> Unit
    ): JsonObject = buildJsonObject {
        putJsonObject("context") {
            putJsonObject("client") {
                put("clientName", client.clientName)
                put("clientVersion", client.clientVersion)
                put("hl", "en")
                put("gl", "US")
                if (client == InnerTubeClient.WEB_REMIX) {
                    put("originalUrl", ORIGIN)
                    put("platform", "DESKTOP")
                    put("clientFormFactor", "UNKNOWN_FORM_FACTOR")
                    put("userAgent", client.userAgent)
                }
                cachedVisitorData?.let { put("visitorData", it) }
                client.osName?.let { put("osName", it) }
                client.osVersion?.let { put("osVersion", it) }
                client.deviceModel?.let { put("deviceModel", it) }
            }
        }
        extra()
    }

    private fun computeSapisidHash(cookie: String): String? {
        val sapisid = cookie.split(";")
            .map { it.trim() }
            .firstOrNull { it.startsWith("SAPISID=") || it.startsWith("__Secure-3PAPISID=") }
            ?.substringAfter("=")
            ?.takeIf { it.isNotBlank() }
            ?: return null

        val timestamp = System.currentTimeMillis() / 1000L
        val raw = "$timestamp $sapisid $ORIGIN"
        val digest = MessageDigest.getInstance("SHA-1").digest(raw.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }
        return "${timestamp}_$hex"
    }

    private fun parseResponsiveTrack(obj: JsonObject): Track? {
        val flexColumns = obj["flexColumns"]?.jsonArray ?: return null
        val videoId = obj["playlistItemData"]?.jsonObject?.get("videoId")?.jsonPrimitive?.contentOrNull
            ?: obj["overlay"]?.jsonObject
                ?.get("musicItemThumbnailOverlayRenderer")?.jsonObject
                ?.get("content")?.jsonObject
                ?.get("musicPlayButtonRenderer")?.jsonObject
                ?.get("playNavigationEndpoint")?.jsonObject
                ?.get("watchEndpoint")?.jsonObject
                ?.get("videoId")?.jsonPrimitive?.contentOrNull
            ?: flexColumns.getOrNull(0)?.jsonObject
                ?.get("musicResponsiveListItemFlexColumnRenderer")?.jsonObject
                ?.get("text")?.jsonObject
                ?.get("runs")?.jsonArray
                ?.firstOrNull()?.jsonObject
                ?.get("navigationEndpoint")?.jsonObject
                ?.get("watchEndpoint")?.jsonObject
                ?.get("videoId")?.jsonPrimitive?.contentOrNull
            ?: return null

        val title = flexColumns.getOrNull(0)?.jsonObject
            ?.get("musicResponsiveListItemFlexColumnRenderer")?.jsonObject
            ?.get("text")?.let { extractRunsText(it) }
            ?.takeIf { it.isNotBlank() }
            ?: return null

        val artist = extractArtistFromFlexColumns(flexColumns)
            ?: inferArtistFromTitle(title)
            ?: "Unknown Artist"
        val rawRuns = (1..2).flatMap { colIdx ->
            flexColumns.getOrNull(colIdx)?.jsonObject
                ?.get("musicResponsiveListItemFlexColumnRenderer")?.jsonObject
                ?.get("text")?.jsonObject
                ?.get("runs")?.jsonArray
                ?.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull?.trim() }
                ?: emptyList()
        }
        val secondaryRuns = cleanMetadataRuns(rawRuns)
        val durationText = rawRuns.lastOrNull { it.matches(Regex("\\d+:\\d{2}(:\\d{2})?")) }
        val album = secondaryRuns.drop(1).firstOrNull { !it.matches(Regex("\\d+:\\d{2}(:\\d{2})?")) } ?: ""
        val durationMs = durationText?.let { parseDurationMs(it) } ?: 0L
        val artworkUrl = extractThumbnailUrl(obj["thumbnail"])

        val watchEp = obj["overlay"]?.jsonObject
            ?.get("musicItemThumbnailOverlayRenderer")?.jsonObject
            ?.get("content")?.jsonObject
            ?.get("musicPlayButtonRenderer")?.jsonObject
            ?.get("playNavigationEndpoint")?.jsonObject
            ?.get("watchEndpoint")?.jsonObject
            ?: flexColumns.getOrNull(0)?.jsonObject
                ?.get("musicResponsiveListItemFlexColumnRenderer")?.jsonObject
                ?.get("text")?.jsonObject
                ?.get("runs")?.jsonArray
                ?.firstOrNull()?.jsonObject
                ?.get("navigationEndpoint")?.jsonObject
                ?.get("watchEndpoint")?.jsonObject
        val mvType = watchEp?.get("watchEndpointMusicSupportedConfigs")?.jsonObject
            ?.get("watchEndpointMusicConfig")?.jsonObject
            ?.get("musicVideoType")?.jsonPrimitive?.contentOrNull.orEmpty()
        val hasVideoMeta = rawRuns.any { it.equals("Video", ignoreCase = true) || it.lowercase().endsWith(" views") }
        if (mvType == "MUSIC_VIDEO_TYPE_ATV") {
            studioAudioVideoIds.add(videoId)
        } else if (mvType == "MUSIC_VIDEO_TYPE_OMV" || mvType == "MUSIC_VIDEO_TYPE_UGC" || (mvType.isBlank() && hasVideoMeta)) {
            musicVideoIds.add(videoId)
        }

        return Track(
            id = "ytm_$videoId",
            title = title,
            artist = artist,
            album = album,
            durationMs = durationMs,
            artworkUrl = artworkUrl,
            sourceType = AudioSourceType.YOUTUBE_MUSIC,
            videoId = videoId,
            formatLabel = "OPUS",
            sampleRateHz = 48000,
            bitDepth = 16,
            bitrateKbps = 160
        )
    }

    private fun parseTwoRowTrack(obj: JsonObject): Track? {
        val videoId = obj["navigationEndpoint"]?.jsonObject
            ?.get("watchEndpoint")?.jsonObject
            ?.get("videoId")?.jsonPrimitive?.contentOrNull
            ?: return null
        val title = extractRunsText(obj["title"]).takeIf { it.isNotBlank() } ?: return null
        val artist = extractArtistFromElement(obj["subtitle"])
            ?: inferArtistFromTitle(title)
            ?: "Unknown Artist"
        val subtitleRuns = (obj["subtitle"] as? JsonObject)
            ?.get("runs")?.let { it as? JsonArray }
            ?.mapNotNull { (it as? JsonObject)?.get("text")?.jsonPrimitive?.contentOrNull?.trim() }
            .orEmpty()
        val durationMs = subtitleRuns.lastOrNull { it.matches(Regex("\\d+:\\d{2}(:\\d{2})?")) }
            ?.let { parseDurationMs(it) } ?: 0L
        return Track(
            id = "ytm_$videoId",
            title = title,
            artist = artist,
            durationMs = durationMs,
            artworkUrl = extractThumbnailUrl(obj["thumbnailRenderer"]),
            sourceType = AudioSourceType.YOUTUBE_MUSIC,
            videoId = videoId
        )
    }

    private fun parseTwoRowPlaylist(obj: JsonObject): Playlist? {
        val browseEndpoint = obj["navigationEndpoint"]?.jsonObject
            ?.get("browseEndpoint")?.jsonObject
        val browseId = browseEndpoint?.get("browseId")?.jsonPrimitive?.contentOrNull
            ?.takeIf {
                it.startsWith("VL") ||
                    it.startsWith("PL") ||
                    it.startsWith("MPRE") ||
                    it.startsWith("OLAK") ||
                    it.startsWith("RDCLAK")
            }
            ?: return null
        val title = extractRunsText(obj["title"]).takeIf { it.isNotBlank() } ?: return null
        val description = extractRunsText(obj["subtitle"])
        return Playlist(
            id = browseId,
            title = title,
            description = description,
            artworkUrl = extractThumbnailUrl(obj["thumbnailRenderer"]),
            source = AudioSourceType.YOUTUBE_MUSIC
        )
    }

    private fun parsePanelTrack(obj: JsonObject): Track? {
        val videoId = obj["videoId"]?.jsonPrimitive?.contentOrNull ?: return null
        val title = extractRunsText(obj["title"]).takeIf { it.isNotBlank() } ?: return null
        val artist = extractArtistFromElement(obj["shortBylineText"])
            ?: extractArtistFromElement(obj["longBylineText"])
            ?: inferArtistFromTitle(title)
            ?: "Unknown Artist"
        val durationText = extractRunsText(obj["lengthText"])
        return Track(
            id = "ytm_$videoId",
            title = title,
            artist = artist,
            durationMs = parseDurationMs(durationText),
            artworkUrl = extractThumbnailUrl(obj["thumbnail"]),
            sourceType = AudioSourceType.YOUTUBE_MUSIC,
            videoId = videoId
        )
    }

    private fun extractArtistFromFlexColumns(flexColumns: JsonArray): String? {
        for (colIdx in 1 until flexColumns.size) {
            val textObj = flexColumns[colIdx].jsonObject["musicResponsiveListItemFlexColumnRenderer"]
                ?.jsonObject?.get("text")
            val artist = extractArtistFromElement(textObj)
            if (!artist.isNullOrBlank()) return artist
        }
        return null
    }

    private fun extractHeaderArtist(root: JsonObject): String? {
        val headers = mutableListOf<JsonObject>()
        collectObjectsByKey(root, "musicResponsiveHeaderRenderer", headers)
        collectObjectsByKey(root, "musicDetailHeaderRenderer", headers)
        for (header in headers) {
            extractArtistFromElement(header["straplineTextOne"])?.let { return it }
            extractArtistFromElement(header["subtitle"])?.let { return it }
        }
        return null
    }

    private fun extractArtistFromElement(element: JsonElement?): String? {
        val obj = element as? JsonObject ?: return null
        val runs = obj["runs"] as? JsonArray
        if (runs != null) {
            // Prefer runs linked to an artist channel (UC...) or MUSIC_PAGE_TYPE_ARTIST
            val linkedArtists = runs.mapNotNull { runEl ->
                val runObj = runEl as? JsonObject ?: return@mapNotNull null
                val text = runObj["text"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                val browseEndpoint = runObj["navigationEndpoint"]?.jsonObject
                    ?.get("browseEndpoint")?.jsonObject
                val browseId = browseEndpoint?.get("browseId")?.jsonPrimitive?.contentOrNull.orEmpty()
                val pageType = browseEndpoint
                    ?.get("browseEndpointContextSupportedConfigs")?.jsonObject
                    ?.get("browseEndpointContextMusicConfig")?.jsonObject
                    ?.get("pageType")?.jsonPrimitive?.contentOrNull.orEmpty()
                val isArtistLink = browseId.startsWith("UC") ||
                    browseId.startsWith("FEmusic") ||
                    pageType == "MUSIC_PAGE_TYPE_ARTIST"
                if (text.isNotBlank() && isArtistLink) {
                    text.replace(" - Topic", "", ignoreCase = true).trim()
                } else {
                    null
                }
            }
            if (linkedArtists.isNotEmpty()) {
                return linkedArtists.distinct().joinToString(", ")
            }
            // Fallback to unlinked text runs before any metadata bullet ("•" / "|") after media-type prefix,
            // excluding runs explicitly linked to albums/playlists
            val unlinkedNonAlbumRuns = runs.mapNotNull { runEl ->
                val runObj = runEl as? JsonObject ?: return@mapNotNull null
                val browseEndpoint = runObj["navigationEndpoint"]?.jsonObject
                    ?.get("browseEndpoint")?.jsonObject
                val browseId = browseEndpoint?.get("browseId")?.jsonPrimitive?.contentOrNull.orEmpty()
                val pageType = browseEndpoint
                    ?.get("browseEndpointContextSupportedConfigs")?.jsonObject
                    ?.get("browseEndpointContextMusicConfig")?.jsonObject
                    ?.get("pageType")?.jsonPrimitive?.contentOrNull.orEmpty()
                val isAlbumOrPlaylist = browseId.startsWith("MPRE") ||
                    browseId.startsWith("OLAK") ||
                    browseId.startsWith("VL") ||
                    browseId.startsWith("PL") ||
                    browseId.startsWith("RDCLAK") ||
                    pageType == "MUSIC_PAGE_TYPE_ALBUM" ||
                    pageType == "MUSIC_PAGE_TYPE_PLAYLIST"
                if (isAlbumOrPlaylist) return@mapNotNull null
                runObj["text"]?.jsonPrimitive?.contentOrNull?.trim()
            }
            extractJoinedArtistsFromRuns(unlinkedNonAlbumRuns)?.let { return it }
        }
        val simple = obj["simpleText"]?.jsonPrimitive?.contentOrNull?.trim()
        if (!simple.isNullOrBlank()) {
            val parts = simple.split("•", "|").map { it.trim() }
            val cleaned = cleanMetadataRuns(parts)
            cleaned.firstOrNull { !it.matches(Regex("\\d+:\\d{2}(:\\d{2})?")) }
                ?.replace(" - Topic", "", ignoreCase = true)
                ?.trim()
                ?.takeIf { it.isNotBlank() }
                ?.let { return it }
        }
        return null
    }

    private fun extractJoinedArtistsFromRuns(rawRuns: List<String>): String? {
        if (rawRuns.isEmpty()) return null
        val segments = mutableListOf<MutableList<String>>(mutableListOf())
        for (run in rawRuns) {
            if (run == "•" || run == "|") {
                if (segments.last().isNotEmpty()) {
                    segments.add(mutableListOf())
                }
            } else {
                segments.last().add(run)
            }
        }
        for (segment in segments) {
            val cleaned = cleanMetadataRuns(segment)
                .filterNot { it.matches(Regex("\\d+:\\d{2}(:\\d{2})?")) }
                .map { it.replace(" - Topic", "", ignoreCase = true).trim() }
                .filter { it.isNotBlank() }
                .distinct()
            if (cleaned.isNotEmpty()) {
                return cleaned.joinToString(", ")
            }
        }
        return null
    }

    private fun cleanMetadataRuns(rawRuns: List<String>): List<String> {
        val ignoredMeta = setOf(
            "song", "video", "single", "ep", "album", "playlist", "artist",
            "podcast", "episode", "explicit", "e", "•", "&", ",", "|", "-"
        )
        return rawRuns.filter { run ->
            val lower = run.lowercase()
            run.isNotBlank() &&
                lower !in ignoredMeta &&
                !lower.endsWith(" views") &&
                !lower.endsWith(" plays") &&
                !lower.endsWith(" streams") &&
                !lower.endsWith(" likes") &&
                !lower.endsWith(" subscribers") &&
                !lower.endsWith(" listeners") &&
                !lower.matches(Regex("\\d{4}")) &&
                !lower.matches(Regex("\\d+\\s+(?:tracks?|songs?|minutes?|hours?)"))
        }
    }

    private fun inferArtistFromTitle(title: String): String? {
        val dashIdx = title.indexOf(" - ")
        if (dashIdx > 1) {
            return title.substring(0, dashIdx).trim().takeIf { it.isNotBlank() }
        }
        return null
    }

    private fun extractRunsText(element: JsonElement?): String {
        val obj = element as? JsonObject ?: return ""
        obj["simpleText"]?.jsonPrimitive?.contentOrNull?.let { return it }
        val runs = obj["runs"] as? JsonArray ?: return ""
        return runs.mapNotNull { (it as? JsonObject)?.get("text")?.jsonPrimitive?.contentOrNull }
            .joinToString("")
            .trim()
    }

    private fun extractThumbnailUrl(element: JsonElement?): String? {
        val obj = element as? JsonObject ?: return null
        val direct = obj["musicThumbnailRenderer"]?.jsonObject
            ?.get("thumbnail")?.jsonObject
            ?.get("thumbnails")?.jsonArray
            ?: obj["thumbnails"]?.jsonArray
            ?: obj["thumbnail"]?.jsonObject?.get("thumbnails")?.jsonArray
        val array = direct ?: return null
        val raw = array.mapNotNull { (it as? JsonObject)?.get("url")?.jsonPrimitive?.contentOrNull }
            .lastOrNull() ?: return null
        return upgradeArtworkUrl(raw)
    }

    private fun upgradeArtworkUrl(url: String): String {
        val clean = url.trim()
        return when {
            clean.contains("googleusercontent.com") || clean.contains("ggpht.com") -> {
                val base = clean.substringBefore("=")
                "$base=w1080-h1080-l90-rj"
            }
            clean.contains("i.ytimg.com") || clean.contains("img.youtube.com") -> {
                clean.substringBefore("?")
                    .replace("/default.jpg", "/hq720.jpg")
                    .replace("/mqdefault.jpg", "/hq720.jpg")
                    .replace("/hqdefault.jpg", "/hq720.jpg")
                    .replace("/sddefault.jpg", "/hq720.jpg")
            }
            else -> clean
        }
    }

    private fun collectObjectsByKey(
        element: JsonElement,
        targetKey: String,
        out: MutableList<JsonObject>
    ) {
        when (element) {
            is JsonObject -> {
                for ((key, value) in element) {
                    if (key == targetKey && value is JsonObject) {
                        out.add(value)
                    } else {
                        collectObjectsByKey(value, targetKey, out)
                    }
                }
            }
            is JsonArray -> {
                for (item in element) {
                    collectObjectsByKey(item, targetKey, out)
                }
            }
            is JsonPrimitive -> Unit
        }
    }

    private fun parseDurationMs(text: String): Long {
        if (text.isBlank()) return 0L
        val parts = text.trim().split(":").mapNotNull { it.toLongOrNull() }
        return when (parts.size) {
            2 -> (parts[0] * 60 + parts[1]) * 1000L
            3 -> (parts[0] * 3600 + parts[1] * 60 + parts[2]) * 1000L
            else -> 0L
        }
    }
}
