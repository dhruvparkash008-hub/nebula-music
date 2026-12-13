package com.auramusic.core.network.addons

import com.auramusic.core.model.Track
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

data class AddonMatchCandidate(
    val track: AddonSearchTrack,
    val confidenceScore: Double
)

/**
 * Scores addon search results against the target recording using title, primary artist,
 * featured artists, album, duration, and version indicators. Never blindly selects index 0.
 */
@Singleton
class AddonSearchEngine @Inject constructor() {

    private val strongModifiers = setOf(
        "live", "remix", "acoustic", "instrumental", "cover",
        "karaoke", "slowed", "reverb", "nightcore", "sped up", "8d", "extended", "music video"
    )
    private val softModifiers = setOf("remaster", "remastered")

    fun buildCleanQuery(track: Track): String {
        val cleanTitle = cleanText(track.title)
        val cleanArtist = track.artist
            .substringBefore(",")
            .substringBefore("&")
            .replace(" - Topic", "", ignoreCase = true)
            .replace("Unknown Artist", "", ignoreCase = true)
            .trim()
        return "$cleanArtist $cleanTitle".trim().ifBlank { cleanTitle }
    }

    fun pickBestMatch(
        target: Track,
        candidates: List<AddonSearchTrack>,
        minConfidence: Double = 45.0
    ): AddonMatchCandidate? {
        if (candidates.isEmpty()) return null
        val normTargetTitle = normalize(cleanText(target.title))
        val normTargetArtist = normalize(target.artist)
        val normTargetAlbum = normalize(target.album)
        val lowerTarget = target.title.lowercase()
        val targetDurationSec = (target.durationMs / 1000L).toInt().coerceAtLeast(0)
        val artistTokens = normTargetArtist.split(" ").filter { it.length > 1 }.toSet()

        val best = candidates.map { cand ->
            var score = 0.0
            val candTitle = normalize(cleanText(cand.title))
            val candArtist = normalize(cand.artist)
            val candAlbum = normalize(cand.album)

            if (candTitle == normTargetTitle && normTargetTitle.isNotEmpty()) score += 60.0
            else if (normTargetTitle.isNotEmpty() && (candTitle.contains(normTargetTitle) || normTargetTitle.contains(candTitle))) score += 35.0
            else score += tokenOverlap(normTargetTitle, candTitle) * 35.0

            if (normTargetArtist.isNotEmpty()) {
                if (candArtist == normTargetArtist) score += 30.0
                else if (candArtist.contains(normTargetArtist) || normTargetArtist.contains(candArtist)) score += 22.0
                else if (artistTokens.isNotEmpty()) {
                    val candTokens = candArtist.split(" ").filter { it.length > 1 }.toSet()
                    if (candTokens.isNotEmpty()) {
                        val overlap = artistTokens.intersect(candTokens).size.toDouble() /
                            maxOf(artistTokens.size, candTokens.size)
                        score += overlap * 24.0
                    }
                }
            }

            if (normTargetAlbum.isNotEmpty() && candAlbum.isNotEmpty()) {
                if (candAlbum == normTargetAlbum || candAlbum.contains(normTargetAlbum) || normTargetAlbum.contains(candAlbum)) {
                    score += 8.0
                }
            }

            if (targetDurationSec > 0 && cand.duration > 0) {
                val toleranceSec = (targetDurationSec * 0.12).toInt().coerceAtLeast(12)
                val diff = abs(targetDurationSec - cand.duration)
                if (diff <= toleranceSec) {
                    score += 14.0 * (1.0 - diff.toDouble() / toleranceSec.toDouble())
                } else {
                    score -= (10.0 + (diff - toleranceSec) * 0.8).coerceAtMost(35.0)
                }
            }

            val lowerCand = "${cand.title} ${cand.album}".lowercase()
            for (mod in strongModifiers + softModifiers) {
                val candHas = lowerCand.contains(mod)
                val targetHas = lowerTarget.contains(mod)
                if (candHas && !targetHas) {
                    score -= if (mod in strongModifiers) 35.0 else 12.0
                } else if (candHas && targetHas) {
                    score += 15.0
                }
            }

            if (cand.format.equals("flac", ignoreCase = true) ||
                cand.audioQuality.contains("LOSSLESS", ignoreCase = true)
            ) {
                score += 6.0
            }

            AddonMatchCandidate(cand, score)
        }.maxByOrNull { it.confidenceScore } ?: return null

        return best.takeIf { it.confidenceScore >= minConfidence }
    }

    private fun cleanText(raw: String): String = raw
        .replace(
            Regex("""\s*[\(\[]\s*(?:official\s*(?:music\s*)?(?:video|audio|lyric\s*video|visualizer)|lyrics?|audio|hd|4k|from\s+["“']?[^\)\]]+|movie:\s*[^\)\]]+|feat\.?\s+[^\)\]]+|ft\.?\s+[^\)\]]+)\s*[\)\]]""", RegexOption.IGNORE_CASE),
            ""
        )
        .replace(Regex("""\s+(?:feat\.?|ft\.?)\s+.+$""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""\s{2,}"""), " ")
        .trim()
        .ifBlank { raw.trim() }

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
        return setA.intersect(setB).size.toDouble() / maxOf(setA.size, setB.size).toDouble()
    }
}
