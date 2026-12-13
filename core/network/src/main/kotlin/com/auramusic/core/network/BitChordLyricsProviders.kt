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
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.net.URLEncoder
import java.util.Base64
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

/**
 * Unified 12-provider lyrics fetcher & word/syllable-sync parser ported from BitChord:
 * BetterLyrics, LyricsPlus, BiniLyrics, lrc.red, PaxSenix, SimpMusic, Unison,
 * KuGou, LRCLIB, Megalobiz, Musixmatch, and Genius.
 */
@Singleton
class BitChordLyricsProviders @Inject constructor(
    private val httpClient: HttpClient,
    private val json: Json
) {
    private val lastLyricsPlusMirror = AtomicReference<String?>(null)

    companion object {
        private const val UA = "NebulaMusic/1.0 (Android)"
        private val LYRICS_PLUS_MIRRORS = listOf(
            "https://lyricsplus.prjktla.my.id",
            "https://lyricsplus.atomix.one",
            "https://lyricsplus.binimum.org",
            "https://lyricsplus.prjktla.workers.dev",
            "https://lyricsplus-seven.vercel.app",
            "https://lyrics-plus-backend.vercel.app"
        )
        private val TTML_P_REGEX = Regex(
            """<p\b([^>]*)>(.*?)</p>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        private val TTML_SPAN_REGEX = Regex(
            """<span\b([^>]*)>(.*?)</span>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        private val ATTR_BEGIN = Regex("""begin=["']([^"']+)["']""")
        private val ATTR_END = Regex("""end=["']([^"']+)["']""")
        private val LINE_TS_REGEX = Regex("""\[(\d{1,3}):(\d{2})(?:\.(\d{1,3}))?]""")
        private val WORD_TS_REGEX = Regex("""<(\d{1,3}):(\d{2})(?:\.(\d{1,3}))?>\s*([^<\r\n]+)""")
    }

    suspend fun fetchBestLyrics(
        track: Track,
        cleanTitle: String,
        cleanArtist: String
    ): LyricsResult? = withContext(Dispatchers.IO) {
        val durationMs = track.durationMs
        val durationSec = (durationMs / 1000L).toInt().coerceAtLeast(0)
        val album = track.album.takeIf { it.isNotBlank() }

        // 1. BiniLyrics (also gives us ISRC for lrc.red / LyricsPlus)
        val biniMatch = withTimeoutOrNull(4000L) { fetchBiniLyrics(track.id, cleanTitle, cleanArtist, durationMs, album) }
        val biniLyrics = biniMatch?.second?.takeIf { matchesDuration(it, durationMs) }
        if (biniLyrics != null) return@withContext biniLyrics
        val isrc = biniMatch?.first

        // 2. lrc.red by ISRC or search
        withTimeoutOrNull(3500L) { fetchLrcRed(track.id, cleanTitle, cleanArtist, durationMs, isrc) }
            ?.takeIf { matchesDuration(it, durationMs) }
            ?.let { return@withContext it }

        // 3. BetterLyrics (Apple TTML word/syllable-synced) + Portato
        withTimeoutOrNull(3500L) { fetchBetterLyrics(track.id, cleanTitle, cleanArtist, durationSec, album) }
            ?.takeIf { matchesDuration(it, durationMs) }
            ?.let { return@withContext it }

        // 4. LyricsPlus / YouLy+ (6-mirror race, syllable-synced)
        withTimeoutOrNull(4500L) { fetchLyricsPlus(track.id, cleanTitle, cleanArtist, durationSec, album, isrc) }
            ?.takeIf { matchesDuration(it, durationMs) }
            ?.let { return@withContext it }

        // 5. SimpMusic (keyed by YouTube videoId)
        val videoId = track.videoId?.takeIf { it.isNotBlank() }
        if (videoId != null) {
            withTimeoutOrNull(3000L) { fetchSimpMusic(track.id, videoId, durationSec) }
                ?.takeIf { matchesDuration(it, durationMs) }
                ?.let { return@withContext it }
        }

        // 6. PaxSenix (public Apple Music route)
        withTimeoutOrNull(3500L) { fetchPaxSenix(track.id, cleanTitle, cleanArtist, durationMs) }
            ?.takeIf { matchesDuration(it, durationMs) }
            ?.let { return@withContext it }

        // 7. Unison
        withTimeoutOrNull(3000L) { fetchUnison(track.id, cleanTitle, cleanArtist, durationSec, album) }
            ?.takeIf { matchesDuration(it, durationMs) }
            ?.let { return@withContext it }

        // 8. KuGou
        withTimeoutOrNull(4000L) { fetchKuGou(track.id, cleanTitle, cleanArtist, durationSec) }?.let { return@withContext it }

        // 9. Megalobiz
        withTimeoutOrNull(3500L) { fetchMegalobiz(track.id, cleanTitle, cleanArtist) }?.let { return@withContext it }

        // 10. Genius (plain lyrics fallback)
        withTimeoutOrNull(3500L) { fetchGenius(track.id, cleanTitle, cleanArtist) }?.let { return@withContext it }

        null
    }

    private suspend fun getText(url: String, headers: Map<String, String> = emptyMap()): String? =
        runCatching {
            val resp = httpClient.get(url) {
                header(HttpHeaders.UserAgent, UA)
                headers.forEach { (k, v) -> header(k, v) }
            }
            if (resp.status.isSuccess()) resp.bodyAsText() else null
        }.getOrNull()

    private suspend fun fetchBetterLyrics(
        trackId: String,
        title: String,
        artist: String,
        durationSec: Int,
        album: String?
    ): LyricsResult? {
        val endpoints = listOf(
            "https://lyrics-api.boidu.dev/getLyrics",
            "https://lyrics-api.boidu.dev/qq/getLyrics"
        )
        for (ep in endpoints) {
            val body = runCatching {
                val resp = httpClient.get(ep) {
                    header(HttpHeaders.UserAgent, UA)
                    parameter("s", title)
                    parameter("a", artist)
                    if (durationSec > 0) parameter("d", durationSec)
                    if (!album.isNullOrBlank()) parameter("al", album)
                }
                if (resp.status.isSuccess()) resp.bodyAsText() else null
            }.getOrNull() ?: continue
            parseProviderPayload(trackId, "BetterLyrics", body)?.let { return it }
        }
        return null
    }

    private suspend fun fetchBiniLyrics(
        trackId: String,
        title: String,
        artist: String,
        durationMs: Long,
        album: String?
    ): Pair<String?, LyricsResult?>? {
        val body = runCatching {
            val resp = httpClient.get("https://lyrics-api.binimum.org/") {
                header(HttpHeaders.UserAgent, UA)
                parameter("title", title)
                parameter("artist", artist)
                if (durationMs > 0) parameter("duration", durationMs / 1000)
                if (!album.isNullOrBlank()) parameter("album", album)
            }
            if (resp.status.isSuccess()) resp.bodyAsText() else null
        }.getOrNull() ?: return null

        val obj = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
        if (obj != null) {
            val isrc = obj["isrc"]?.jsonPrimitive?.contentOrNull
            val lyricsUrl = obj["lyricsUrl"]?.jsonPrimitive?.contentOrNull
            val ttmlInline = obj["ttml"]?.jsonPrimitive?.contentOrNull ?: obj["lyrics"]?.jsonPrimitive?.contentOrNull
            val doc = ttmlInline ?: lyricsUrl?.let { getText(it) }
            val parsed = doc?.let { parseProviderPayload(trackId, "BiniLyrics", it) }
            return isrc to parsed
        }
        return null to parseProviderPayload(trackId, "BiniLyrics", body)
    }

    private suspend fun fetchLrcRed(
        trackId: String,
        title: String,
        artist: String,
        durationMs: Long,
        isrc: String?
    ): LyricsResult? {
        if (!isrc.isNullOrBlank()) {
            val cleanIsrc = isrc.trim().uppercase()
            getText("https://lrc.red/s/$cleanIsrc.ttml")?.let { doc ->
                parseProviderPayload(trackId, "lrc.red", doc)?.let { return it }
            }
        }
        val q = URLEncoder.encode("$artist $title".trim(), "UTF-8")
        val searchBody = getText("https://lrc.red/search.json?q=$q") ?: return null
        val arr = runCatching { json.parseToJsonElement(searchBody).jsonArray }.getOrNull() ?: return null
        val firstIsrc = arr.firstOrNull()?.jsonObject?.get("isrc")?.jsonPrimitive?.contentOrNull ?: return null
        val doc = getText("https://lrc.red/s/${firstIsrc.trim().uppercase()}.ttml") ?: return null
        return parseProviderPayload(trackId, "lrc.red", doc)
    }

    private suspend fun fetchLyricsPlus(
        trackId: String,
        title: String,
        artist: String,
        durationSec: Int,
        album: String?,
        isrc: String?
    ): LyricsResult? = coroutineScope {
        val hosts = lastLyricsPlusMirror.get()
            ?.let { listOf(it) + LYRICS_PLUS_MIRRORS.filterNot { m -> m == it } }
            ?: LYRICS_PLUS_MIRRORS

        val pending = hosts.map { host ->
            host to async(Dispatchers.IO) {
                val body = runCatching {
                    val resp = httpClient.get("$host/v2/lyrics/get") {
                        header(HttpHeaders.UserAgent, UA)
                        parameter("title", title)
                        parameter("artist", artist)
                        if (durationSec > 0) parameter("duration", durationSec)
                        if (!album.isNullOrBlank()) parameter("album", album)
                        if (!isrc.isNullOrBlank()) parameter("isrc", isrc)
                    }
                    if (resp.status.isSuccess()) resp.bodyAsText() else null
                }.getOrNull() ?: return@async null
                parseLyricsPlusJson(trackId, body)
            }
        }.toMutableList()

        try {
            while (pending.isNotEmpty()) {
                val (host, res) = select {
                    pending.forEach { (h, job) -> job.onAwait { h to it } }
                }
                pending.removeAll { it.first == host }
                if (res != null && res.lines.isNotEmpty()) {
                    lastLyricsPlusMirror.set(host)
                    return@coroutineScope res
                }
            }
            null
        } finally {
            pending.forEach { it.second.cancel() }
        }
    }

    private suspend fun fetchSimpMusic(trackId: String, videoId: String, durationSec: Int): LyricsResult? {
        val body = getText("https://api-lyrics.simpmusic.org/v1/$videoId") ?: return null
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
        if (root["success"]?.jsonPrimitive?.booleanOrNull != true) return null
        val data = root["data"]?.jsonArray ?: return null
        val best = data.mapNotNull { it as? JsonObject }
            .filter { durationSec <= 0 || abs((it["duration"]?.jsonPrimitive?.intOrNull ?: 0) - durationSec) <= 10 }
            .minByOrNull { abs((it["duration"]?.jsonPrimitive?.intOrNull ?: 0) - durationSec) }
            ?: return null

        val rich = best["richSyncLyrics"]?.jsonPrimitive?.contentOrNull?.let(::decodeHtmlEntities)
        val synced = best["syncedLyrics"]?.jsonPrimitive?.contentOrNull
        return (rich ?: synced)?.let { parseLrcOrEnhanced(trackId, "SimpMusic", it) }
    }

    private suspend fun fetchPaxSenix(trackId: String, title: String, artist: String, durationMs: Long): LyricsResult? {
        val body = runCatching {
            val resp = httpClient.get("https://lyrics.paxsenix.org/lyrics") {
                header(HttpHeaders.UserAgent, UA)
                parameter("t", title)
                parameter("a", artist)
                if (durationMs > 0) parameter("d", durationMs / 1000)
            }
            if (resp.status.isSuccess()) resp.bodyAsText() else null
        }.getOrNull() ?: return null
        return parseProviderPayload(trackId, "PaxSenix", body)
    }

    private suspend fun fetchUnison(
        trackId: String,
        title: String,
        artist: String,
        durationSec: Int,
        album: String?
    ): LyricsResult? {
        val body = runCatching {
            val resp = httpClient.get("https://unison.boidu.dev/lyrics") {
                header(HttpHeaders.UserAgent, UA)
                parameter("song", title)
                parameter("artist", artist)
                if (!album.isNullOrBlank()) parameter("album", album)
                if (durationSec > 0) parameter("duration", durationSec)
            }
            if (resp.status.isSuccess()) resp.bodyAsText() else null
        }.getOrNull() ?: return null
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
        if (root["success"]?.jsonPrimitive?.booleanOrNull != true) return null
        val data = root["data"]?.jsonObject ?: return null
        val content = data["lyrics"]?.jsonPrimitive?.contentOrNull
            ?: data["ttml"]?.jsonPrimitive?.contentOrNull
            ?: data["lrc"]?.jsonPrimitive?.contentOrNull
            ?: return null
        return parseProviderPayload(trackId, "Unison", content)
    }

    private suspend fun fetchKuGou(trackId: String, title: String, artist: String, durationSec: Int): LyricsResult? {
        val keyword = "$artist $title".trim()
        val searchBody = runCatching {
            val resp = httpClient.get("https://mobileservice.kugou.com/api/v3/search/song") {
                header(HttpHeaders.UserAgent, UA)
                parameter("version", "9108")
                parameter("plat", "0")
                parameter("pagesize", "6")
                parameter("keyword", keyword)
            }
            if (resp.status.isSuccess()) resp.bodyAsText() else null
        }.getOrNull() ?: return null

        val hashes = runCatching {
            json.parseToJsonElement(searchBody).jsonObject["data"]?.jsonObject?.get("info")?.jsonArray
                ?.mapNotNull { it as? JsonObject }
                ?.filter { durationSec <= 0 || abs((it["duration"]?.jsonPrimitive?.intOrNull ?: 0) - durationSec) <= 8 }
                ?.mapNotNull { it["hash"]?.jsonPrimitive?.contentOrNull }
        }.getOrNull().orEmpty()

        for (hash in hashes) {
            val candBody = runCatching {
                val resp = httpClient.get("https://lyrics.kugou.com/search") {
                    parameter("ver", "1")
                    parameter("man", "yes")
                    parameter("client", "mobi")
                    parameter("hash", hash)
                }
                if (resp.status.isSuccess()) resp.bodyAsText() else null
            }.getOrNull() ?: continue

            val cand = runCatching {
                json.parseToJsonElement(candBody).jsonObject["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
            }.getOrNull() ?: continue

            val id = cand["id"]?.jsonPrimitive?.contentOrNull ?: continue
            val key = cand["accesskey"]?.jsonPrimitive?.contentOrNull ?: continue
            val dlBody = runCatching {
                val resp = httpClient.get("https://lyrics.kugou.com/download") {
                    parameter("ver", "1")
                    parameter("client", "pc")
                    parameter("id", id)
                    parameter("accesskey", key)
                    parameter("fmt", "lrc")
                    parameter("charset", "utf8")
                }
                if (resp.status.isSuccess()) resp.bodyAsText() else null
            }.getOrNull() ?: continue

            val b64 = runCatching {
                json.parseToJsonElement(dlBody).jsonObject["content"]?.jsonPrimitive?.contentOrNull
            }.getOrNull() ?: continue
            val lrc = runCatching { String(Base64.getDecoder().decode(b64), Charsets.UTF_8) }.getOrNull() ?: continue
            parseLrcOrEnhanced(trackId, "KuGou", lrc)?.let { return it }
        }
        return null
    }

    private suspend fun fetchMegalobiz(trackId: String, title: String, artist: String): LyricsResult? {
        val q = URLEncoder.encode("$artist $title".trim(), "UTF-8")
        val results = getText("https://www.megalobiz.com/searchall?qry=$q") ?: return null
        val path = Regex("""href=["'](/lrc/maker/download/[^"']+)["']""", RegexOption.IGNORE_CASE)
            .find(results)?.groupValues?.get(1) ?: return null
        val page = getText("https://www.megalobiz.com" + path.replace("&amp;", "&")) ?: return null
        val raw = Regex(
            """id=["']lrc_[^"']*_details["'][^>]*>(.*?)</span>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        ).find(page)?.groupValues?.get(1) ?: return null
        val lrc = decodeHtmlEntities(raw.replace(Regex("""(?i)<br\s*/?>"""), "\n").replace(Regex("""<[^>]+>"""), ""))
        return parseLrcOrEnhanced(trackId, "Megalobiz", lrc)
    }

    private suspend fun fetchGenius(trackId: String, title: String, artist: String): LyricsResult? {
        val q = URLEncoder.encode("$artist $title".trim(), "UTF-8")
        val searchBody = getText("https://genius.com/api/search/multi?q=$q") ?: return null
        val path = runCatching {
            val sections = json.parseToJsonElement(searchBody).jsonObject["response"]?.jsonObject?.get("sections")?.jsonArray
            sections?.firstOrNull { it.jsonObject["type"]?.jsonPrimitive?.contentOrNull == "song" }
                ?.jsonObject?.get("hits")?.jsonArray?.firstOrNull()
                ?.jsonObject?.get("result")?.jsonObject?.get("path")?.jsonPrimitive?.contentOrNull
        }.getOrNull() ?: return null
        val html = getText("https://genius.com$path") ?: return null
        val chunks = Regex("""data-lyrics-container="true"[^>]*>(.*?)</div>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
            .findAll(html)
            .map {
                decodeHtmlEntities(
                    it.groupValues[1]
                        .replace(Regex("""(?i)<br\s*/?>"""), "\n")
                        .replace(Regex("""<[^>]+>"""), "")
                ).trim()
            }
            .filter { it.isNotBlank() }
            .toList()
        if (chunks.isEmpty()) return null
        val plain = chunks.joinToString("\n")
        val lines = plain.lines().map { it.trim() }.filter { it.isNotBlank() }.mapIndexed { idx, line ->
            LyricLine(startTimeMs = idx * 3000L, endTimeMs = (idx + 1) * 3000L, text = line)
        }
        return LyricsResult(trackId = trackId, provider = "Genius", isSynced = false, isWordSynced = false, lines = lines)
    }

    // ─── Parsers: TTML (Apple syllable/word-sync), LyricsPlus JSON, Enhanced LRC ───

    private fun parseProviderPayload(trackId: String, provider: String, body: String): LyricsResult? {
        val trimmed = body.trim()
        if (trimmed.isBlank()) return null
        if (trimmed.startsWith("<") && trimmed.contains("<p", ignoreCase = true)) {
            return parseTtml(trackId, provider, trimmed)
        }
        if (trimmed.startsWith("{")) {
            val obj = runCatching { json.parseToJsonElement(trimmed).jsonObject }.getOrNull()
            if (obj != null) {
                val ttml = obj["ttml"]?.jsonPrimitive?.contentOrNull
                if (!ttml.isNullOrBlank()) return parseTtml(trackId, provider, ttml)
                val lrc = obj["syncedLyrics"]?.jsonPrimitive?.contentOrNull
                    ?: obj["lrc"]?.jsonPrimitive?.contentOrNull
                    ?: obj["lyrics"]?.jsonPrimitive?.contentOrNull
                if (!lrc.isNullOrBlank()) return parseProviderPayload(trackId, provider, lrc)
            }
        }
        return parseLrcOrEnhanced(trackId, provider, trimmed)
    }

    private fun parseLyricsPlusJson(trackId: String, body: String): LyricsResult? {
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
        val rawLines = root["lyrics"]?.jsonArray ?: return null
        val lines = mutableListOf<LyricLine>()
        var hasWords = false

        for (el in rawLines) {
            val obj = el as? JsonObject ?: continue
            val startMs = obj["time"]?.jsonPrimitive?.longOrNull ?: 0L
            val durMs = obj["duration"]?.jsonPrimitive?.longOrNull ?: 3000L
            val text = obj["text"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val syllabus = obj["syllabus"] as? JsonArray
            val words = syllabus?.mapNotNull { s ->
                val so = s as? JsonObject ?: return@mapNotNull null
                val wText = so["text"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val wStart = so["time"]?.jsonPrimitive?.longOrNull ?: startMs
                val wDur = so["duration"]?.jsonPrimitive?.longOrNull ?: 300L
                LyricWord(text = wText, startTimeMs = wStart, endTimeMs = wStart + wDur)
            }.orEmpty()
            if (words.isNotEmpty()) hasWords = true
            val displayText = if (text.isNotBlank()) text else words.joinToString("") { it.text }.trim()
            if (displayText.isNotBlank()) {
                lines += LyricLine(
                    startTimeMs = startMs,
                    endTimeMs = startMs + durMs.coerceAtLeast(300L),
                    text = displayText,
                    words = words
                )
            }
        }
        val sorted = lines.sortedBy { it.startTimeMs }
        return if (sorted.isEmpty()) null else LyricsResult(trackId, "LyricsPlus", isSynced = true, isWordSynced = hasWords, lines = sorted)
    }

    private fun parseTtml(trackId: String, provider: String, ttml: String): LyricsResult? {
        val lines = mutableListOf<LyricLine>()
        var anyWords = false
        for (match in TTML_P_REGEX.findAll(ttml)) {
            val attrs = match.groupValues[1]
            val inner = match.groupValues[2]
            val pBegin = ATTR_BEGIN.find(attrs)?.groupValues?.get(1)?.let(::parseTtmlTimeMs) ?: continue
            val pEnd = ATTR_END.find(attrs)?.groupValues?.get(1)?.let(::parseTtmlTimeMs) ?: (pBegin + 3500L)

            val words = mutableListOf<LyricWord>()
            for (span in TTML_SPAN_REGEX.findAll(inner)) {
                val sAttrs = span.groupValues[1]
                val sText = decodeHtmlEntities(span.groupValues[2].replace(Regex("<[^>]+>"), ""))
                val sBegin = ATTR_BEGIN.find(sAttrs)?.groupValues?.get(1)?.let(::parseTtmlTimeMs) ?: continue
                val sEnd = ATTR_END.find(sAttrs)?.groupValues?.get(1)?.let(::parseTtmlTimeMs) ?: (sBegin + 250L)
                if (sText.isNotEmpty()) {
                    words += LyricWord(text = "$sText ", startTimeMs = sBegin, endTimeMs = sEnd.coerceAtLeast(sBegin + 50L))
                }
            }
            if (words.isNotEmpty()) anyWords = true
            val plain = decodeHtmlEntities(inner.replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim())
            if (plain.isNotBlank()) {
                lines += LyricLine(startTimeMs = pBegin, endTimeMs = pEnd.coerceAtLeast(pBegin + 300L), text = plain, words = words)
            }
        }
        val sorted = lines.sortedBy { it.startTimeMs }
        return if (sorted.isEmpty()) null else LyricsResult(trackId, provider, isSynced = true, isWordSynced = anyWords, lines = sorted)
    }

    private fun matchesDuration(result: LyricsResult, durationMs: Long): Boolean {
        if (!result.isSynced || durationMs <= 0L) return true
        val lastLine = result.lines.lastOrNull() ?: return false
        return lastLine.startTimeMs <= durationMs + 15_000L &&
            lastLine.endTimeMs >= (durationMs - 45_000L).coerceAtLeast(5_000L)
    }

    private fun parseLrcOrEnhanced(trackId: String, provider: String, raw: String): LyricsResult? {
        val lines = mutableListOf<LyricLine>()
        var hasWords = false
        for (rawLine in raw.lines()) {
            val lineMatches = LINE_TS_REGEX.findAll(rawLine).toList()
            if (lineMatches.isEmpty()) continue
            val content = rawLine.replace(LINE_TS_REGEX, "").trim()
            if (content.isBlank()) continue
            val wordMatches = WORD_TS_REGEX.findAll(content).toList()
            for (lineMatch in lineMatches) {
                val startMs = parseLrcTimestamp(lineMatch.groupValues[1], lineMatch.groupValues[2], lineMatch.groupValues[3])
                if (wordMatches.isNotEmpty() && lineMatches.size == 1) {
                    hasWords = true
                    val words = wordMatches.mapIndexed { i, wm ->
                        val wStart = parseLrcTimestamp(wm.groupValues[1], wm.groupValues[2], wm.groupValues[3])
                        val wEnd = wordMatches.getOrNull(i + 1)?.let {
                            parseLrcTimestamp(it.groupValues[1], it.groupValues[2], it.groupValues[3])
                        } ?: (wStart + 400L)
                        LyricWord(text = wm.groupValues[4].trim() + " ", startTimeMs = wStart, endTimeMs = wEnd)
                    }
                    val text = words.joinToString("") { it.text }.trim()
                    if (text.isNotBlank()) lines += LyricLine(startTimeMs = startMs, endTimeMs = words.last().endTimeMs, text = text, words = words)
                } else {
                    val plainContent = if (wordMatches.isNotEmpty()) {
                        content.replace(WORD_TS_REGEX) { it.groupValues[4] }.trim()
                    } else {
                        content
                    }
                    if (plainContent.isNotBlank()) {
                        lines += LyricLine(startTimeMs = startMs, endTimeMs = startMs + 3500L, text = plainContent)
                    }
                }
            }
        }
        if (lines.isEmpty()) return null
        val sortedByStart = lines.sortedBy { it.startTimeMs }
        val sorted = sortedByStart.mapIndexed { idx, line ->
            val nextStart = sortedByStart.getOrNull(idx + 1)?.startTimeMs
            if (nextStart != null && nextStart > line.startTimeMs) line.copy(endTimeMs = nextStart) else line
        }
        return LyricsResult(trackId = trackId, provider = provider, isSynced = true, isWordSynced = hasWords, lines = sorted)
    }

    private fun parseLrcTimestamp(min: String, sec: String, frac: String): Long {
        val m = min.toLongOrNull() ?: 0L
        val s = sec.toLongOrNull() ?: 0L
        val ms = when (frac.length) {
            0 -> 0L
            1 -> (frac.toLongOrNull() ?: 0L) * 100L
            2 -> (frac.toLongOrNull() ?: 0L) * 10L
            else -> frac.take(3).toLongOrNull() ?: 0L
        }
        return m * 60_000L + s * 1000L + ms
    }

    private fun parseTtmlTimeMs(raw: String): Long? {
        val s = raw.trim()
        if (s.endsWith("s")) {
            return (s.removeSuffix("s").toDoubleOrNull()?.times(1000.0))?.toLong()
        }
        val parts = s.split(":")
        return when (parts.size) {
            1 -> (parts[0].toDoubleOrNull()?.times(1000.0))?.toLong()
            2 -> ((parts[0].toLongOrNull() ?: 0L) * 60_000L) + ((parts[1].toDoubleOrNull() ?: 0.0) * 1000.0).toLong()
            3 -> ((parts[0].toLongOrNull() ?: 0L) * 3_600_000L) + ((parts[1].toLongOrNull() ?: 0L) * 60_000L) + ((parts[2].toDoubleOrNull() ?: 0.0) * 1000.0).toLong()
            else -> null
        }
    }

    private fun decodeHtmlEntities(input: String): String = input
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
}
