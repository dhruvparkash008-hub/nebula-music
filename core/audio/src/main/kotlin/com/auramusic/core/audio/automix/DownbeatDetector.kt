package com.auramusic.core.audio.automix

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Estimates 4/4 downbeat phase from the detected beat grid using low-frequency kick energy
 * and builds 8-bar musical phrase boundaries.
 */
object DownbeatDetector {
    fun detectDownbeats(
        beatsSec: List<Float>,
        onsetEnvelope: FloatArray,
        hopSec: Float
    ): Pair<List<Float>, List<Float>> {
        if (beatsSec.size < 4 || onsetEnvelope.isEmpty() || hopSec <= 0f) {
            return emptyList<Float>() to emptyList()
        }

        val phaseScores = FloatArray(4)
        beatsSec.forEachIndexed { idx, tSec ->
            val frame = (tSec / hopSec).roundToInt().coerceIn(0, onsetEnvelope.lastIndex)
            var localPeak = 0f
            for (k in max(0, frame - 1)..min(onsetEnvelope.lastIndex, frame + 1)) {
                localPeak = max(localPeak, onsetEnvelope[k])
            }
            phaseScores[idx % 4] += localPeak
        }

        var bestPhase = 0
        for (p in 1..3) {
            if (phaseScores[p] > phaseScores[bestPhase]) bestPhase = p
        }

        val downbeats = ArrayList<Float>()
        for (i in bestPhase until beatsSec.size step 4) {
            downbeats.add(beatsSec[i])
        }

        // Musical phrases every 8 bars (8 downbeats)
        val phrases = ArrayList<Float>()
        for (i in 0 until downbeats.size step 8) {
            phrases.add(downbeats[i])
        }

        return downbeats to phrases
    }
}
