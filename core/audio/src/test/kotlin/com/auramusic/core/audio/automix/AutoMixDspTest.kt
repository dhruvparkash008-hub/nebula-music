package com.auramusic.core.audio.automix

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class AutoMixDspTest {

    @Test
    fun beatDetector_detects120BpmClickTrack() {
        val sr = 11025
        val durationSec = 16
        val samples = FloatArray(sr * durationSec)
        val beatPeriodSamples = (sr * 0.5f).toInt() // 120 BPM = 0.5s per beat

        for (b in 0 until durationSec * 2) {
            val start = b * beatPeriodSamples
            for (k in 0 until 600) {
                if (start + k < samples.size) {
                    val env = exp(-k / 90f)
                    samples[start + k] = sin(2.0 * PI * 90.0 * k / sr).toFloat() * env * 0.9f
                }
            }
        }

        val result = BeatDetector.detect(samples, sr)
        assertTrue("Expected BPM near 120, got ${result.bpm}", result.bpm in 115f..125f)
        assertTrue("Expected non-trivial beat grid", result.beatsSec.size >= 20)
    }

    @Test
    fun transitionPlanner_foldsOctaveBpmAndSelectsBeatmatched() {
        val out = TrackAnalysis(
            trackId = "t1",
            durationMs = 180_000L,
            bpm = 128f,
            beatIntervalSec = 60f / 128f,
            beatConfidence = 0.82f,
            integratedRmsDb = -10f
        )
        val inc = TrackAnalysis(
            trackId = "t2",
            durationMs = 180_000L,
            bpm = 64f, // half-time -> folds to 128 BPM
            beatIntervalSec = 60f / 64f,
            beatConfidence = 0.78f,
            integratedRmsDb = -12f
        )

        val plan = TransitionPlanner.plan(out, inc, "t1", "t2", 180f, 8f)
        assertEquals(TransitionTier.BEATMATCHED, plan.tier)
        assertTrue("Folded BPM should match ~128, was ${plan.incomingBpm}", plan.incomingBpm in 126f..130f)
        assertTrue("Stretch ratio should be ~1.0, was ${plan.targetStretchRatio}", plan.targetStretchRatio in 0.98f..1.02f)
        assertEquals(FilterSweepType.BASS_HANDOFF, plan.filterSweep)
    }

    @Test
    fun vocalAnalyzer_computesRmsAndBands() {
        val sr = 11025
        val samples = FloatArray(sr * 4) { i ->
            (sin(2.0 * PI * 1000.0 * i / sr) * 0.4).toFloat()
        }
        val res = VocalActivityAnalyzer.analyze(samples, sr)
        assertTrue(res.integratedRmsDb > -20f)
        assertTrue(res.midEnergyCurve.isNotEmpty())
        assertTrue(res.vocalActivityMask.any { it > 0.5f })
    }
}
