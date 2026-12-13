package com.auramusic.core.network

import com.auramusic.core.model.LyricLine
import com.auramusic.core.model.LyricWord
import com.auramusic.core.model.LyricsResult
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
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
private data class LrcLibRecord(
    val id: Long = 0,
    val trackName: String? = null,
    val artistName: String? = null,
    val albumName: String? = null,
    val duration: Double? = null,
    val instrumental: Boolean? = null,
    @SerialName("plainLyrics") val plainLyrics: String? = null,
    @SerialName("syncedLyrics") val syncedLyrics: String? = null
)

/**
 * Multi-provider synced lyrics repository:
 * 1. LRCLIB exact match (`/api/get`)
 * 2. LRCLIB fuzzy search (`/api/search`)
 * 3. YouTube Music InnerTube lyrics tab fallback
 */
@Singleton
class LyricsRepository @Inject constructor(
    private val httpClient: HttpClient,
    private val json: Json,
    private val ytClient: YouTubeMusicClient,
    private val bitChordProviders: BitChordLyricsProviders
) {
    companion object {
        private const val LRCLIB_GET_URL = "https://lrclib.net/api/get"
        private const val LRCLIB_SEARCH_URL = "https://lrclib.net/api/search"
        private const val USER_AGENT = "AuraMusic/1.0 (https://auramusic.app)"

        private val LINE_TIMESTAMP_REGEX = Regex("""\[(\d{1,3}):(\d{2})(?:\.(\d{1,3}))?]""")
        private val WORD_TIMESTAMP_REGEX = Regex("""<(\d{1,3}):(\d{2})(?:\.(\d{1,3}))?>\s*([^<]+)""")
        private val NOISE_BRACKETS_REGEX = Regex(
            """\s*[\(\[]\s*(?:official\s*(?:music\s*)?(?:video|audio|lyric\s*video|visualizer)|lyrics?|lyric\s*video|audio|hd|4k|remaster(?:ed)?(?:\s*\d{4})?|explicit|clean|live(?:\s+at\s+[^\)\]]+)?|from\s+["“']?[^\)\]]+|movie:\s*[^\)\]]+|feat\.?\s+[^\)\]]+|ft\.?\s+[^\)\]]+)\s*[\)\]]""",
            RegexOption.IGNORE_CASE
        )
        private val FEAT_SUFFIX_REGEX = Regex("""\s+(?:feat\.?|ft\.?)\s+.+$""", RegexOption.IGNORE_CASE)
    }

    suspend fun getLyrics(track: Track): LyricsResult? = withContext(Dispatchers.IO) {
        val cleanTitle = sanitizeTitle(track.title)
        val cleanArtist = sanitizeArtist(track.artist)
        val durationSec = (track.durationMs / 1000L).takeIf { it > 0L }

        // BitChord 12-provider word/syllable-synced chain (BiniLyrics, lrc.red, BetterLyrics, LyricsPlus, SimpMusic, PaxSenix, Unison, KuGou, Megalobiz, Genius)
        bitChordProviders.fetchBestLyrics(track, cleanTitle, cleanArtist)?.let { return@withContext it }

        fetchFromLrcLibGet(track, cleanTitle, cleanArtist, durationSec)?.let { return@withContext it }
        fetchFromLrcLibSearch(track, cleanTitle, cleanArtist, durationSec)?.let { return@withContext it }

        val videoId = track.videoId?.takeIf { it.isNotBlank() }
        if (videoId != null) {
            val ytmText = ytClient.getLyricsText(videoId)
            if (!ytmText.isNullOrBlank()) {
                return@withContext parsePlainLyrics(track.id, "YouTube Music", ytmText)
            }
        }
        null
    }

    fun sanitizeTitle(rawTitle: String): String {
        var cleaned = rawTitle
            .replace(NOISE_BRACKETS_REGEX, "")
            .replace(FEAT_SUFFIX_REGEX, "")
            .replace(Regex("""\s{2,}"""), " ")
            .trim()
        if (cleaned.isBlank()) cleaned = rawTitle.trim()
        return cleaned
    }

    fun sanitizeArtist(rawArtist: String): String {
        return rawArtist
            .substringBefore(",")
            .substringBefore("&")
            .replace(FEAT_SUFFIX_REGEX, "")
            .replace(" - Topic", "", ignoreCase = true)
            .trim()
            .ifBlank { rawArtist.trim() }
    }

    private suspend fun fetchFromLrcLibGet(
        track: Track,
        title: String,
        artist: String,
        durationSec: Long?
    ): LyricsResult? {
        val response = runCatching {
            httpClient.get(LRCLIB_GET_URL) {
                header(HttpHeaders.UserAgent, USER_AGENT)
                parameter("track_name", title)
                parameter("artist_name", artist)
                if (track.album.isNotBlank()) parameter("album_name", track.album)
                if (durationSec != null) parameter("duration", durationSec)
            }
        }.getOrNull() ?: return null

        if (!response.status.isSuccess()) return null
        val record = runCatching {
            json.decodeFromString<LrcLibRecord>(response.bodyAsText())
        }.getOrNull() ?: return null

        return recordToResult(track.id, record)
    }

    private suspend fun fetchFromLrcLibSearch(
        track: Track,
        title: String,
        artist: String,
        durationSec: Long?
    ): LyricsResult? {
        val response = runCatching {
            httpClient.get(LRCLIB_SEARCH_URL) {
                header(HttpHeaders.UserAgent, USER_AGENT)
                parameter("track_name", title)
                parameter("artist_name", artist)
            }
        }.getOrNull() ?: return null

        if (!response.status.isSuccess()) return null
        val records = runCatching {
            json.decodeFromString<List<LrcLibRecord>>(response.bodyAsText())
        }.getOrNull() ?: return null

        val normTargetTitle = title.lowercase().trim()
        val normTargetArtist = artist.lowercase().trim()
        val best = records
            .filter { !it.syncedLyrics.isNullOrBlank() || !it.plainLyrics.isNullOrBlank() }
            .filter { record ->
                val recTitle = record.trackName.orEmpty().lowercase().trim()
                val recArtist = record.artistName.orEmpty().lowercase().trim()
                val titleOk = normTargetTitle.isBlank() || recTitle.contains(normTargetTitle) || normTargetTitle.contains(recTitle)
                val artistOk = normTargetArtist.isBlank() || normTargetArtist == "unknown artist" ||
                    recArtist.contains(normTargetArtist) || normTargetArtist.contains(recArtist)
                val durOk = durationSec == null || record.duration == null ||
                    kotlin.math.abs(durationSec - record.duration) <= 15.0
                titleOk && artistOk && durOk
            }
            .minByOrNull { record ->
                val syncedPenalty = if (record.syncedLyrics.isNullOrBlank()) 10_000.0 else 0.0
                val durDiff = if (durationSec != null && record.duration != null) {
                    kotlin.math.abs(durationSec - record.duration)
                } else {
                    0.0
                }
                syncedPenalty + durDiff
            } ?: return null

        return recordToResult(track.id, best)
    }

    private fun recordToResult(trackId: String, record: LrcLibRecord): LyricsResult? {
        val synced = record.syncedLyrics
        if (!synced.isNullOrBlank()) {
            return parseSyncedLrc(trackId, "LRCLIB", synced)
        }
        val plain = record.plainLyrics
        if (!plain.isNullOrBlank()) {
            return parsePlainLyrics(trackId, "LRCLIB", plain)
        }
        return null
    }

    internal fun parseSyncedLrc(trackId: String, provider: String, lrcText: String): LyricsResult {
        data class RawEntry(val timeMs: Long, val content: String)

        val entries = mutableListOf<RawEntry>()
        for (rawLine in lrcText.lines()) {
            val matches = LINE_TIMESTAMP_REGEX.findAll(rawLine).toList()
            if (matches.isEmpty()) continue
            val content = rawLine.replace(LINE_TIMESTAMP_REGEX, "").trim()
            for (match in matches) {
                val timeMs = parseTimestampMs(
                    match.groupValues[1],
                    match.groupValues[2],
                    match.groupValues.getOrNull(3)
                )
                entries.add(RawEntry(timeMs, content))
            }
        }

        entries.sortBy { it.timeMs }
        var hasWordTags = false

        val lines = entries.mapIndexed { index, entry ->
            val nextStart = entries.getOrNull(index + 1)?.timeMs ?: (entry.timeMs + 4000L)
            val endMs = nextStart.coerceAtLeast(entry.timeMs + 400L)

            val wordMatches = WORD_TIMESTAMP_REGEX.findAll(entry.content).toList()
            if (wordMatches.isNotEmpty()) {
                hasWordTags = true
                val words = wordMatches.mapIndexed { wIdx, wMatch ->
                    val wStart = parseTimestampMs(
                        wMatch.groupValues[1],
                        wMatch.groupValues[2],
                        wMatch.groupValues.getOrNull(3)
                    )
                    val wNext = wordMatches.getOrNull(wIdx + 1)?.let { nextMatch ->
                        parseTimestampMs(
                            nextMatch.groupValues[1],
                            nextMatch.groupValues[2],
                            nextMatch.groupValues.getOrNull(3)
                        )
                    } ?: endMs
                    LyricWord(
                        text = wMatch.groupValues[4].trim(),
                        startTimeMs = wStart,
                        endTimeMs = wNext.coerceAtLeast(wStart + 80L)
                    )
                }.filter { it.text.isNotEmpty() }

                LyricLine(
                    startTimeMs = entry.timeMs,
                    endTimeMs = endMs,
                    text = words.joinToString(" ") { it.text },
                    words = words,
                    isInstrumental = words.isEmpty()
                )
            } else {
                val cleanText = entry.content.trim()
                val isInstrumental = cleanText.isEmpty() || cleanText == "♪" || cleanText == "..."
                val interpolatedWords = if (isInstrumental) {
                    emptyList()
                } else {
                    interpolateWords(cleanText, entry.timeMs, endMs)
                }
                LyricLine(
                    startTimeMs = entry.timeMs,
                    endTimeMs = endMs,
                    text = cleanText,
                    words = interpolatedWords,
                    isInstrumental = isInstrumental
                )
            }
        }

        return LyricsResult(
            trackId = trackId,
            provider = provider,
            isSynced = lines.isNotEmpty(),
            isWordSynced = hasWordTags,
            lines = lines
        )
    }

    private fun parsePlainLyrics(trackId: String, provider: String, plainText: String): LyricsResult {
        val lines = plainText.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { line ->
                LyricLine(
                    startTimeMs = 0L,
                    endTimeMs = 0L,
                    text = line,
                    words = emptyList(),
                    isInstrumental = false
                )
            }
        return LyricsResult(
            trackId = trackId,
            provider = provider,
            isSynced = false,
            isWordSynced = false,
            lines = lines
        )
    }

    private fun interpolateWords(text: String, startMs: Long, endMs: Long): List<LyricWord> {
        val tokens = text.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return emptyList()
        val totalChars = tokens.sumOf { it.length }.coerceAtLeast(1)
        val totalDuration = (endMs - startMs).coerceAtLeast(tokens.size * 80L)

        var cursor = startMs
        return tokens.mapIndexed { idx, token ->
            val slice = if (idx == tokens.lastIndex) {
                (startMs + totalDuration) - cursor
            } else {
                (totalDuration * token.length) / totalChars
            }.coerceAtLeast(60L)
            val wordEnd = cursor + slice
            LyricWord(text = token, startTimeMs = cursor, endTimeMs = wordEnd).also {
                cursor = wordEnd
            }
        }
    }

    private fun parseTimestampMs(minStr: String, secStr: String, fracStr: String?): Long {
        val minutes = minStr.toLongOrNull() ?: 0L
        val seconds = secStr.toLongOrNull() ?: 0L
        val millis = when (fracStr?.length ?: 0) {
            0 -> 0L
            1 -> (fracStr!!.toLongOrNull() ?: 0L) * 100L
            2 -> (fracStr!!.toLongOrNull() ?: 0L) * 10L
            else -> fracStr!!.take(3).toLongOrNull() ?: 0L
        }
        return (minutes * 60_000L) + (seconds * 1000L) + millis
    }
}
