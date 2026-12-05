package com.auramusic.core.audio.automix

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class BeatDetectionResult(
    val bpm: Float,
    val beatIntervalSec: Float,
    val beatConfidence: Float,
    val beatsSec: List<Float>,
    val onsetEnvelope: FloatArray,
    val hopSec: Float
)

/**
 * Clean-room Kotlin DSP Beat & Tempo Detector:
 * 1. Dual-band onset envelope (full-band + <=150 Hz bass energy flux)
 * 2. Energy-normalized autocorrelation (70-200 BPM) with log-Gaussian metrical prior around 120 BPM
 * 3. Quadratic peak interpolation + two-pass PLL beat-grid tracker
 */
object BeatDetector {
    private const val MIN_BPM = 70f
    private const val MAX_BPM = 200f
    private const val HOP_SIZE = 256
    private const val FRAME_SIZE = 512

    fun detect(samples: FloatArray, sampleRateHz: Int): BeatDetectionResult {
        if (samples.size < sampleRateHz * 4) {
            return BeatDetectionResult(0f, 0f, 0f, emptyList(), FloatArray(0), 0f)
        }

        val hopSec = HOP_SIZE.toFloat() / sampleRateHz.toFloat()
        val numFrames = ((samples.size - FRAME_SIZE) / HOP_SIZE).coerceAtLeast(1)
        val onset = FloatArray(numFrames)

        // One-pole low-pass state for <=150 Hz bass band
        val lpAlpha = (1f - exp(-2f * PI.toFloat() * 150f / sampleRateHz.toFloat())).coerceIn(0.01f, 0.99f)
        var lpState = 0f
        var prevFullEnergy = 0f
        var prevBassEnergy = 0f

        for (f in 0 until numFrames) {
            val start = f * HOP_SIZE
            var fullE = 0f
            var bassE = 0f
            for (i in 0 until FRAME_SIZE) {
                val x = samples[start + i]
                lpState += lpAlpha * (x - lpState)
                fullE += x * x
                bassE += lpState * lpState
            }
            fullE = sqrt(fullE / FRAME_SIZE)
            bassE = sqrt(bassE / FRAME_SIZE)

            val fullFlux = max(0f, fullE - prevFullEnergy)
            val bassFlux = max(0f, bassE - prevBassEnergy)
            onset[f] = fullFlux * 0.55f + bassFlux * 0.85f
            prevFullEnergy = fullE
            prevBassEnergy = bassE
        }

        // Local mean subtraction + half-wave rectification
        val normOnset = FloatArray(numFrames)
        val win = 16
        for (i in 0 until numFrames) {
            var sum = 0f
            val lo = max(0, i - win)
            val hi = min(numFrames - 1, i + win)
            for (j in lo..hi) sum += onset[j]
            val mean = sum / (hi - lo + 1)
            normOnset[i] = max(0f, onset[i] - mean)
        }

        val minLag = max(2, (60f / (MAX_BPM * hopSec)).roundToInt())
        val maxLag = min(numFrames / 3, (60f / (MIN_BPM * hopSec)).roundToInt())
        if (maxLag <= minLag + 2) {
            return BeatDetectionResult(0f, 0f, 0f, emptyList(), normOnset, hopSec)
        }

        val acf = FloatArray(maxLag + 1)
        var bestLag = minLag
        var bestScore = -1f
        var meanAcf = 0f
        var countAcf = 0

        for (lag in minLag..maxLag) {
            var num = 0f
            var denA = 0f
            var denB = 0f
            val limit = numFrames - lag
            for (i in 0 until limit) {
                val a = normOnset[i]
                val b = normOnset[i + lag]
                num += a * b
                denA += a * a
                denB += b * b
            }
            val denom = sqrt(denA * denB) + 1e-6f
            val corr = num / denom

            // Log-Gaussian metrical prior centered at 120 BPM
            val candidateBpm = 60f / (lag * hopSec)
            val logDist = ln((candidateBpm / 120f).toDouble()).toFloat()
            val prior = exp(-0.5f * (logDist / 0.42f) * (logDist / 0.42f))
            val weighted = corr * (0.65f + 0.35f * prior)

            acf[lag] = weighted
            meanAcf += weighted
            countAcf++
            if (weighted > bestScore) {
                bestScore = weighted
                bestLag = lag
            }
        }

        // Quadratic peak refinement
        val refinedLag = if (bestLag in (minLag + 1) until maxLag) {
            val y0 = acf[bestLag - 1]
            val y1 = acf[bestLag]
            val y2 = acf[bestLag + 1]
            val denom = 2f * (y0 - 2f * y1 + y2)
            if (abs(denom) > 1e-6f) bestLag + ((y0 - y2) / denom).coerceIn(-0.5f, 0.5f) else bestLag.toFloat()
        } else {
            bestLag.toFloat()
        }

        val bpm = (60f / (refinedLag * hopSec)).coerceIn(MIN_BPM, MAX_BPM)
        val beatIntervalSec = 60f / bpm
        val avgAcf = if (countAcf > 0) meanAcf / countAcf else 0f
        val confidence = ((bestScore - avgAcf) / max(bestScore, 0.1f)).coerceIn(0f, 1f)

        // Two-pass PLL beat grid tracking
        val periodFrames = beatIntervalSec / hopSec
        var bestPhase = 0f
        var bestPhaseScore = -1f
        val steps = max(8, periodFrames.roundToInt())
        for (p in 0 until steps) {
            var s = 0f
            var pos = p.toFloat()
            while (pos < numFrames) {
                val idx = pos.roundToInt().coerceIn(0, numFrames - 1)
                s += normOnset[idx]
                pos += periodFrames
            }
            if (s > bestPhaseScore) {
                bestPhaseScore = s
                bestPhase = p.toFloat()
            }
        }

        val beats = ArrayList<Float>()
        var cursor = bestPhase
        while (cursor < numFrames) {
            // Local ±2 frame peak snap
            val cIdx = cursor.roundToInt().coerceIn(0, numFrames - 1)
            var peakIdx = cIdx
            for (k in max(0, cIdx - 2)..min(numFrames - 1, cIdx + 2)) {
                if (normOnset[k] > normOnset[peakIdx]) peakIdx = k
            }
            beats.add(peakIdx * hopSec)
            val err = peakIdx - cursor
            cursor += periodFrames + err * 0.18f
        }

        return BeatDetectionResult(
            bpm = bpm,
            beatIntervalSec = beatIntervalSec,
            beatConfidence = confidence,
            beatsSec = beats,
            onsetEnvelope = normOnset,
            hopSec = hopSec
        )
    }
}
