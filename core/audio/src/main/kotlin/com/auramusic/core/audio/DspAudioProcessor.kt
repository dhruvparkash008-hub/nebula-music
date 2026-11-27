package com.auramusic.core.audio

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import com.auramusic.core.model.OutputMode
import com.auramusic.core.model.SoundConfig
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

/**
 * Manages live Android audio DSP effects ([Equalizer], [BassBoost], [Virtualizer],
 * [LoudnessEnhancer]) attached to ExoPlayer's audio session without restarting playback.
 *
 * When [OutputMode.BIT_PERFECT_DAC] is active, all DSP effects are bypassed cleanly.
 */
@Singleton
class DspAudioProcessor @Inject constructor() {

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null

    private var currentSessionId: Int = 0
    private var lastConfig: SoundConfig = SoundConfig()

    @Synchronized
    fun attachToSession(audioSessionId: Int) {
        if (audioSessionId <= 0) return
        if (audioSessionId == currentSessionId && equalizer != null) {
            applyConfigInternal(lastConfig)
            return
        }

        releaseEffects()
        currentSessionId = audioSessionId

        equalizer = runCatching { Equalizer(0, audioSessionId) }.getOrNull()
        bassBoost = runCatching { BassBoost(0, audioSessionId) }.getOrNull()
        virtualizer = runCatching { Virtualizer(0, audioSessionId) }.getOrNull()
        loudnessEnhancer = runCatching { LoudnessEnhancer(audioSessionId) }.getOrNull()

        applyConfigInternal(lastConfig)
    }

    @Synchronized
    fun applyConfig(config: SoundConfig) {
        lastConfig = config
        if (currentSessionId <= 0) return
        applyConfigInternal(config)
    }

    @Synchronized
    fun release() {
        releaseEffects()
        currentSessionId = 0
    }

    private fun applyConfigInternal(config: SoundConfig) {
        val bypassDsp = config.outputMode == OutputMode.BIT_PERFECT_DAC

        // Equalizer
        equalizer?.let { eq ->
            runCatching {
                val shouldEnable = !bypassDsp && config.eqEnabled
                eq.enabled = shouldEnable
                if (shouldEnable) {
                    applyEqualizerBands(eq, config.eqBandsMb)
                }
            }
        }

        // Bass Boost
        bassBoost?.let { bb ->
            runCatching {
                val shouldEnable = !bypassDsp && config.bassBoostStrength > 0
                bb.enabled = shouldEnable
                if (shouldEnable && bb.strengthSupported) {
                    bb.setStrength(config.bassBoostStrength.coerceIn(0, 1000).toShort())
                }
            }
        }

        // Virtualizer
        virtualizer?.let { virt ->
            runCatching {
                val shouldEnable = !bypassDsp && config.virtualizerStrength > 0
                virt.enabled = shouldEnable
                if (shouldEnable && virt.strengthSupported) {
                    virt.setStrength(config.virtualizerStrength.coerceIn(0, 1000).toShort())
                }
            }
        }

        // Loudness Normalization
        loudnessEnhancer?.let { le ->
            runCatching {
                val shouldEnable = !bypassDsp && config.loudnessNormalization
                le.enabled = shouldEnable
                le.setTargetGain(if (shouldEnable) NORMALIZATION_TARGET_GAIN_MB else 0)
            }
        }
    }

    private fun applyEqualizerBands(eq: Equalizer, tenBandGainsMb: List<Int>) {
        val bandCount = eq.numberOfBands.toInt()
        if (bandCount <= 0 || tenBandGainsMb.isEmpty()) return

        val range = eq.bandLevelRange
        val minLevel = range.getOrElse(0) { -1200 }
        val maxLevel = range.getOrElse(1) { 1200 }

        if (bandCount == tenBandGainsMb.size) {
            for (i in 0 until bandCount) {
                val level = tenBandGainsMb[i].coerceIn(minLevel.toInt(), maxLevel.toInt()).toShort()
                eq.setBandLevel(i.toShort(), level)
            }
            return
        }

        // Map device bands (typically 5) to the closest/interpolated 10-band ISO frequencies
        val isoFreqs = SoundConfigRepository.BAND_FREQUENCIES_HZ
        for (band in 0 until bandCount) {
            val centerFreqHz = (eq.getCenterFreq(band.toShort()) / 1000).coerceAtLeast(1)
            val mappedGain = interpolateGainForFrequency(centerFreqHz, isoFreqs, tenBandGainsMb)
            val clamped = mappedGain.coerceIn(minLevel.toInt(), maxLevel.toInt()).toShort()
            eq.setBandLevel(band.toShort(), clamped)
        }
    }

    private fun interpolateGainForFrequency(
        freqHz: Int,
        isoFreqs: List<Int>,
        gainsMb: List<Int>
    ): Int {
        if (freqHz <= isoFreqs.first()) return gainsMb.first()
        if (freqHz >= isoFreqs.last()) return gainsMb.last()

        for (i in 0 until isoFreqs.size - 1) {
            val f0 = isoFreqs[i]
            val f1 = isoFreqs[i + 1]
            if (freqHz in f0..f1) {
                val g0 = gainsMb.getOrElse(i) { 0 }
                val g1 = gainsMb.getOrElse(i + 1) { 0 }
                val ratio = (freqHz - f0).toFloat() / (f1 - f0).coerceAtLeast(1)
                return (g0 + (g1 - g0) * ratio).toInt()
            }
        }

        val nearestIdx = isoFreqs.indices.minByOrNull { abs(isoFreqs[it] - freqHz) } ?: 0
        return gainsMb.getOrElse(nearestIdx) { 0 }
    }

    private fun releaseEffects() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        runCatching { loudnessEnhancer?.release() }
        equalizer = null
        bassBoost = null
        virtualizer = null
        loudnessEnhancer = null
    }

    companion object {
        private const val NORMALIZATION_TARGET_GAIN_MB = 300 // +3.0 dB gentle target
    }
}
