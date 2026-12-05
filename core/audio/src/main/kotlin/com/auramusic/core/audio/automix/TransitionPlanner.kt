package com.auramusic.core.audio.automix

import kotlin.math.abs
import kotlin.math.max

/**
 * Confidence-gated AutoMix TransitionPlanner:
 * - Folds octave BPMs (e.g. 72 <-> 144 BPM) to minimize pitch-preserving stretch ratio
 * - Gates BEATMATCHED on beatConfidence >= 0.55 and stretchRatio in 0.90..1.25
 * - Checks vocal clash mask to shorten overlap or engage BASS_HANDOFF / LOW_PASS_SWEEP
 */
object TransitionPlanner {
    private const val BEATMATCH_CONFIDENCE_THRESHOLD = 0.55f
    private const val DJ_ASSISTED_THRESHOLD = 0.25f
    private const val VOCAL_ACTIVE_THRESHOLD = 0.28f

    fun plan(
        outgoing: TrackAnalysis?,
        incoming: TrackAnalysis?,
        outgoingTrackId: String,
        incomingTrackId: String,
        outgoingDurationSec: Float,
        userCrossfadeSec: Float
    ): TransitionPlan {
        if (outgoing == null || incoming == null || outgoingDurationSec < 25f) {
            return TransitionPlan(
                tier = TransitionTier.EQUAL_POWER,
                outgoingTrackId = outgoingTrackId,
                incomingTrackId = incomingTrackId,
                outgoingStartSec = max(0f, outgoingDurationSec - userCrossfadeSec.coerceIn(4f, 10f)),
                incomingStartSec = 0f,
                overlapDurationSec = userCrossfadeSec.coerceIn(4f, 10f),
                outgoingBpm = outgoing?.bpm ?: 0f,
                incomingBpm = incoming?.bpm ?: 0f,
                targetStretchRatio = 1f,
                loudnessTrimDb = 0f,
                filterSweep = FilterSweepType.NONE,
                bassSwapFraction = 0.5f,
                vocalClashScore = 0f
            )
        }

        val foldedIncomingBpm = foldBpmToMatch(outgoing.bpm, incoming.bpm)
        val rawStretch = if (foldedIncomingBpm > 1f && outgoing.bpm > 1f) {
            outgoing.bpm / foldedIncomingBpm
        } else 1f

        val minConf = minOf(outgoing.beatConfidence, incoming.beatConfidence)
        val canBeatmatch = minConf >= BEATMATCH_CONFIDENCE_THRESHOLD && rawStretch in 0.90f..1.25f

        val tier = when {
            canBeatmatch -> TransitionTier.BEATMATCHED
            minConf >= DJ_ASSISTED_THRESHOLD -> TransitionTier.DJ_ASSISTED
            else -> TransitionTier.EQUAL_POWER
        }

        val overlapBars = if (tier == TransitionTier.BEATMATCHED) 16 else 8
        val barSec = if (outgoing.beatIntervalSec > 0.1f) outgoing.beatIntervalSec * 4f else 2f
        val idealOverlap = (overlapBars * barSec).coerceIn(6f, 14f)

        // Check vocal activity in incoming intro & outgoing outro
        val vocalClash = estimateVocalClash(outgoing.vocalActivityMask, incoming.vocalActivityMask)
        val adjustedOverlap = if (vocalClash > 0.45f) (idealOverlap * 0.65f).coerceAtLeast(4.5f) else idealOverlap

        val outgoingStart = (outgoingDurationSec - adjustedOverlap).coerceAtLeast(outgoingDurationSec * 0.72f)
        val incomingStart = incoming.mixInCueSec.coerceIn(0f, 8f)

        val filterSweep = when {
            tier == TransitionTier.BEATMATCHED -> FilterSweepType.BASS_HANDOFF
            vocalClash > 0.35f -> FilterSweepType.LOW_PASS_SWEEP
            else -> FilterSweepType.NONE
        }

        val loudnessTrimDb = (outgoing.integratedRmsDb - incoming.integratedRmsDb).coerceIn(-6f, 6f)

        return TransitionPlan(
            tier = tier,
            outgoingTrackId = outgoingTrackId,
            incomingTrackId = incomingTrackId,
            outgoingStartSec = outgoingStart,
            incomingStartSec = incomingStart,
            overlapDurationSec = adjustedOverlap,
            outgoingBpm = outgoing.bpm,
            incomingBpm = foldedIncomingBpm,
            targetStretchRatio = if (tier == TransitionTier.BEATMATCHED) rawStretch else 1f,
            loudnessTrimDb = loudnessTrimDb,
            filterSweep = filterSweep,
            bassSwapFraction = if (vocalClash > 0.4f) 0.42f else 0.52f,
            vocalClashScore = vocalClash
        )
    }

    private fun foldBpmToMatch(targetBpm: Float, candidateBpm: Float): Float {
        if (targetBpm <= 1f || candidateBpm <= 1f) return candidateBpm
        val options = listOf(candidateBpm, candidateBpm * 2f, candidateBpm * 0.5f)
        return options.minByOrNull { abs(it - targetBpm) } ?: candidateBpm
    }

    private fun estimateVocalClash(outMask: List<Float>, inMask: List<Float>): Float {
        if (outMask.isEmpty() || inMask.isEmpty()) return 0f
        val outTail = outMask.takeLast(16)
        val inHead = inMask.take(16)
        val n = minOf(outTail.size, inHead.size)
        if (n == 0) return 0f
        var clash = 0f
        for (i in 0 until n) {
            if (outTail[i] > VOCAL_ACTIVE_THRESHOLD && inHead[i] > VOCAL_ACTIVE_THRESHOLD) {
                clash += 1f
            }
        }
        return (clash / n.toFloat()).coerceIn(0f, 1f)
    }
}
