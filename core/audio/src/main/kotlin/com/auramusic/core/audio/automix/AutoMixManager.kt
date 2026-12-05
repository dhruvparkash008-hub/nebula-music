package com.auramusic.core.audio.automix

import androidx.media3.exoplayer.ExoPlayer
import com.auramusic.core.audio.TrackQueueRegistry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Coordinates background DSP analysis for active & upcoming tracks, plans transitions
 * via [TransitionPlanner], and drives [TempoMatcher] + [TransitionFilterAudioProcessor]
 * on dual ExoPlayer decks without blocking the real-time audio thread.
 */
@Singleton
class AutoMixManager @Inject constructor(
    private val trackAnalyzer: TrackAnalyzer,
    private val trackQueueRegistry: TrackQueueRegistry
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val analyses = ConcurrentHashMap<String, TrackAnalysis>()
    private val inFlight = ConcurrentHashMap<String, Job>()

    private val _telemetry = MutableStateFlow(AutoMixTelemetry())
    val telemetry: StateFlow<AutoMixTelemetry> = _telemetry.asStateFlow()

    val primaryProcessor = TransitionFilterAudioProcessor()
    val secondaryProcessor = TransitionFilterAudioProcessor()

    fun processorFor(isPrimary: Boolean): TransitionFilterAudioProcessor =
        if (isPrimary) primaryProcessor else secondaryProcessor

    fun scheduleAnalysis(trackId: String?, resolvedUri: String?, durationMs: Long) {
        if (trackId.isNullOrBlank() || resolvedUri.isNullOrBlank()) return
        if (analyses.containsKey(trackId) || inFlight.containsKey(trackId)) return

        val job = scope.launch {
            val result = runCatching {
                trackAnalyzer.analyze(trackId, resolvedUri, durationMs)
            }.getOrNull()
            if (result != null) {
                analyses[trackId] = result
            }
            inFlight.remove(trackId)
        }
        inFlight[trackId] = job
    }

    fun getAnalysis(trackId: String?): TrackAnalysis? =
        if (trackId == null) null else analyses[trackId]

    fun planTransition(
        outgoingId: String?,
        incomingId: String?,
        outgoingDurationMs: Long,
        userCrossfadeSec: Float
    ): TransitionPlan {
        val outAnalysis = getAnalysis(outgoingId)
        val inAnalysis = getAnalysis(incomingId)
        return TransitionPlanner.plan(
            outgoing = outAnalysis,
            incoming = inAnalysis,
            outgoingTrackId = outgoingId.orEmpty(),
            incomingTrackId = incomingId.orEmpty(),
            outgoingDurationSec = (outgoingDurationMs / 1000f).coerceAtLeast(0f),
            userCrossfadeSec = userCrossfadeSec
        )
    }

    fun applyTransitionFrame(
        plan: TransitionPlan,
        progress: Float,
        outgoingPlayer: ExoPlayer,
        incomingPlayer: ExoPlayer,
        outgoingProcessor: TransitionFilterAudioProcessor,
        incomingProcessor: TransitionFilterAudioProcessor
    ) {
        val t = progress.coerceIn(0f, 1f)
        if (plan.tier == TransitionTier.BEATMATCHED) {
            TempoMatcher.easeTowardUnity(incomingPlayer, plan.targetStretchRatio, t)
        }

        when (plan.filterSweep) {
            FilterSweepType.BASS_HANDOFF -> {
                if (t < plan.bassSwapFraction) {
                    incomingProcessor.highPassCutoffHz = 220f
                    outgoingProcessor.highPassCutoffHz = 20f
                } else {
                    val swapT = ((t - plan.bassSwapFraction) / (1f - plan.bassSwapFraction).coerceAtLeast(0.05f)).coerceIn(0f, 1f)
                    incomingProcessor.highPassCutoffHz = 220f * (1f - swapT) + 20f
                    outgoingProcessor.highPassCutoffHz = 20f + 280f * swapT
                }
            }
            FilterSweepType.LOW_PASS_SWEEP -> {
                outgoingProcessor.lowPassCutoffHz = (20_000f - 17_500f * t).coerceAtLeast(900f)
                incomingProcessor.highPassCutoffHz = (160f * (1f - t)).coerceAtLeast(20f)
            }
            FilterSweepType.HIGH_PASS_EXIT -> {
                outgoingProcessor.highPassCutoffHz = 20f + 420f * t
            }
            FilterSweepType.NONE -> Unit
        }

        incomingProcessor.setLoudnessTrimDb(plan.loudnessTrimDb * (1f - t * 0.5f))

        val phaseText = when {
            plan.tier == TransitionTier.BEATMATCHED && t < 0.35f ->
                "Beat-Locked (${plan.outgoingBpm.toInt()} -> ${plan.incomingBpm.toInt()} BPM)"
            t < plan.bassSwapFraction -> "AutoMix • Cueing"
            t < 0.72f -> "AutoMix • Bass Swap"
            else -> "AutoMix • Blending"
        }
        _telemetry.value = AutoMixTelemetry(
            isActive = true,
            tier = plan.tier,
            phaseLabel = phaseText,
            outgoingBpm = plan.outgoingBpm,
            incomingBpm = plan.incomingBpm,
            stretchRatio = plan.targetStretchRatio
        )
    }

    fun resetAfterTransition(
        outgoingPlayer: ExoPlayer,
        incomingPlayer: ExoPlayer
    ) {
        TempoMatcher.resetTempo(outgoingPlayer)
        TempoMatcher.resetTempo(incomingPlayer)
        primaryProcessor.resetFilters()
        secondaryProcessor.resetFilters()
        _telemetry.value = AutoMixTelemetry()
    }
}
