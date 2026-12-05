package com.auramusic.core.audio.automix

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sqrt

data class EnergyAndVocalResult(
    val audibleStartSec: Float,
    val audibleEndSec: Float,
    val integratedRmsDb: Float,
    val lowEnergyCurve: List<Float>,
    val midEnergyCurve: List<Float>,
    val highEnergyCurve: List<Float>,
    val vocalActivityMask: List<Float>
)

/**
 * Computes 250ms 3-band energy curves (low <=250 Hz, mid 250-3500 Hz, high >3500 Hz),
 * integrated loudness in dB, intro/outro audible bounds, and a pure-DSP vocal presence heuristic.
 */
object VocalActivityAnalyzer {
    private const val WINDOW_SEC = 0.25f
    private const val SILENCE_THRESHOLD = 0.012f

    fun analyze(samples: FloatArray, sampleRateHz: Int): EnergyAndVocalResult {
        if (samples.isEmpty() || sampleRateHz <= 0) {
            return EnergyAndVocalResult(0f, 0f, -14f, emptyList(), emptyList(), emptyList(), emptyList())
        }

        val winSamples = (WINDOW_SEC * sampleRateHz).toInt().coerceAtLeast(128)
        val numWindows = (samples.size / winSamples).coerceAtLeast(1)

        val lowAlpha = (1f - exp(-2f * PI.toFloat() * 250f / sampleRateHz)).coerceIn(0.01f, 0.99f)
        val midAlpha = (1f - exp(-2f * PI.toFloat() * 3500f / sampleRateHz)).coerceIn(0.01f, 0.99f)

        var lpLow = 0f
        var lpMid = 0f

        val lowCurve = ArrayList<Float>(numWindows)
        val midCurve = ArrayList<Float>(numWindows)
        val highCurve = ArrayList<Float>(numWindows)
        val vocalMask = ArrayList<Float>(numWindows)

        var totalSq = 0.0
        var firstAudible = -1
        var lastAudible = -1

        for (w in 0 until numWindows) {
            val start = w * winSamples
            var eLow = 0.0
            var eMid = 0.0
            var eHigh = 0.0
            var eFull = 0.0

            for (i in 0 until winSamples) {
                val x = samples[start + i]
                lpLow += lowAlpha * (x - lpLow)
                lpMid += midAlpha * (x - lpMid)
                val mid = lpMid - lpLow
                val high = x - lpMid

                eLow += lpLow * lpLow
                eMid += mid * mid
                eHigh += high * high
                eFull += x * x
                totalSq += x * x
            }

            val rLow = sqrt(eLow / winSamples).toFloat()
            val rMid = sqrt(eMid / winSamples).toFloat()
            val rHigh = sqrt(eHigh / winSamples).toFloat()
            val rFull = sqrt(eFull / winSamples).toFloat()

            if (rFull > SILENCE_THRESHOLD) {
                if (firstAudible < 0) firstAudible = w
                lastAudible = w
            }

            lowCurve.add(rLow)
            midCurve.add(rMid)
            highCurve.add(rHigh)

            val totalBand = rLow + rMid + rHigh + 1e-6f
            val midRatio = rMid / totalBand
            // Vocals dominate the 250-3500 Hz band when overall RMS is non-trivial
            val vocalLikelihood = if (rFull < SILENCE_THRESHOLD) 0f
            else ((midRatio - 0.34f) / 0.30f).coerceIn(0f, 1f)
            vocalMask.add(vocalLikelihood)
        }

        val overallRms = sqrt(totalSq / samples.size).toFloat().coerceAtLeast(1e-6f)
        val rmsDb = (20f * log10(overallRms.toDouble()).toFloat()).coerceIn(-48f, 0f)
        val totalSec = samples.size.toFloat() / sampleRateHz.toFloat()
        val audibleStart = if (firstAudible >= 0) firstAudible * WINDOW_SEC else 0f
        val audibleEnd = if (lastAudible >= 0) ((lastAudible + 1) * WINDOW_SEC).coerceAtMost(totalSec) else totalSec

        return EnergyAndVocalResult(
            audibleStartSec = audibleStart,
            audibleEndSec = audibleEnd,
            integratedRmsDb = rmsDb,
            lowEnergyCurve = lowCurve,
            midEnergyCurve = midCurve,
            highEnergyCurve = highCurve,
            vocalActivityMask = vocalMask
        )
    }
}
