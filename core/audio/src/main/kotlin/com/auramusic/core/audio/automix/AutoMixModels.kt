package com.auramusic.core.audio.automix

enum class TransitionTier {
    BEATMATCHED,
    DJ_ASSISTED,
    EQUAL_POWER,
    GAPLESS
}

enum class FilterSweepType {
    NONE,
    BASS_HANDOFF,
    LOW_PASS_SWEEP,
    HIGH_PASS_EXIT
}

data class TrackAnalysis(
    val trackId: String,
    val durationMs: Long,
    val sampleRateHz: Int = 11025,
    val bpm: Float = 0f,
    val beatIntervalSec: Float = 0f,
    val beatConfidence: Float = 0f,
    val beatsSec: List<Float> = emptyList(),
    val downbeatsSec: List<Float> = emptyList(),
    val phraseBoundariesSec: List<Float> = emptyList(),
    val audibleStartSec: Float = 0f,
    val audibleEndSec: Float = 0f,
    val integratedRmsDb: Float = -14f,
    val lowEnergyCurve: List<Float> = emptyList(),
    val midEnergyCurve: List<Float> = emptyList(),
    val highEnergyCurve: List<Float> = emptyList(),
    val vocalActivityMask: List<Float> = emptyList(),
    val mixOutCueSec: Float = 0f,
    val mixInCueSec: Float = 0f
)

data class TransitionPlan(
    val tier: TransitionTier,
    val outgoingTrackId: String,
    val incomingTrackId: String,
    val outgoingStartSec: Float,
    val incomingStartSec: Float,
    val overlapDurationSec: Float,
    val outgoingBpm: Float,
    val incomingBpm: Float,
    val targetStretchRatio: Float,
    val loudnessTrimDb: Float,
    val filterSweep: FilterSweepType,
    val bassSwapFraction: Float,
    val vocalClashScore: Float
)

data class AutoMixTelemetry(
    val isActive: Boolean = false,
    val tier: TransitionTier = TransitionTier.EQUAL_POWER,
    val phaseLabel: String? = null,
    val outgoingBpm: Float = 0f,
    val incomingBpm: Float = 0f,
    val stretchRatio: Float = 1f
)
