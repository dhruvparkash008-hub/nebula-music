package com.auramusic.core.audio.automix

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max

/**
 * Offline DSP TrackAnalyzer: decodes PCM via [PcmRegionDecoder], extracts beat/downbeat grids,
 * 3-band energy curves, vocal activity mask, and optimal mix-in / mix-out cue points.
 */
@Singleton
class TrackAnalyzer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val cache: TrackAnalysisCache
) {
    suspend fun analyze(
        trackId: String,
        uriString: String,
        fallbackDurationMs: Long
    ): TrackAnalysis? = withContext(Dispatchers.Default) {
        cache.get(trackId)?.let { return@withContext it }

        val decoded = PcmRegionDecoder.decodeMonoForAnalysis(context, uriString, maxSeconds = 90f)
            ?: return@withContext null

        val beatResult = BeatDetector.detect(decoded.samples, decoded.sampleRateHz)
        val (downbeats, phrases) = DownbeatDetector.detectDownbeats(
            beatsSec = beatResult.beatsSec,
            onsetEnvelope = beatResult.onsetEnvelope,
            hopSec = beatResult.hopSec
        )
        val energyResult = VocalActivityAnalyzer.analyze(decoded.samples, decoded.sampleRateHz)

        val realDurationSec = max(fallbackDurationMs / 1000f, decoded.samples.size.toFloat() / decoded.sampleRateHz)
        val mixInCue = energyResult.audibleStartSec.coerceIn(0f, 12f)
        val mixOutCue = (realDurationSec - 10f).coerceAtLeast(realDurationSec * 0.72f)

        val analysis = TrackAnalysis(
            trackId = trackId,
            durationMs = fallbackDurationMs.coerceAtLeast(decoded.durationMs),
            sampleRateHz = decoded.sampleRateHz,
            bpm = beatResult.bpm,
            beatIntervalSec = beatResult.beatIntervalSec,
            beatConfidence = beatResult.beatConfidence,
            beatsSec = beatResult.beatsSec,
            downbeatsSec = downbeats,
            phraseBoundariesSec = phrases,
            audibleStartSec = energyResult.audibleStartSec,
            audibleEndSec = energyResult.audibleEndSec,
            integratedRmsDb = energyResult.integratedRmsDb,
            lowEnergyCurve = energyResult.lowEnergyCurve,
            midEnergyCurve = energyResult.midEnergyCurve,
            highEnergyCurve = energyResult.highEnergyCurve,
            vocalActivityMask = energyResult.vocalActivityMask,
            mixOutCueSec = mixOutCue,
            mixInCueSec = mixInCue
        )
        cache.put(analysis)
        analysis
    }
}
