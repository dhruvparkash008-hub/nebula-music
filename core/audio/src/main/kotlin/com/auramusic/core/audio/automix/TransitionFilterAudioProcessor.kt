package com.auramusic.core.audio.automix

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.tan

/**
 * Real-time Media3 AudioProcessor (AudioMixer) implementing:
 * - Zero-allocation State Variable Filter (SVF) high-pass / low-pass bass-swap
 * - Smooth loudness trim in dB
 * Safe for the real-time audio thread (no allocations, no locks, no I/O).
 */
@OptIn(UnstableApi::class)
class TransitionFilterAudioProcessor : BaseAudioProcessor() {

    @Volatile var highPassCutoffHz: Float = 20f
    @Volatile var lowPassCutoffHz: Float = 20_000f
    @Volatile var gainLinear: Float = 1.0f

    private var channels = 2
    private var sampleRate = 44100

    // Per-channel SVF state (max 8 channels)
    private val ic1eqHp = FloatArray(8)
    private val ic2eqHp = FloatArray(8)
    private val ic1eqLp = FloatArray(8)
    private val ic2eqLp = FloatArray(8)

    fun resetFilters() {
        highPassCutoffHz = 20f
        lowPassCutoffHz = 20_000f
        gainLinear = 1.0f
        ic1eqHp.fill(0f)
        ic2eqHp.fill(0f)
        ic1eqLp.fill(0f)
        ic2eqLp.fill(0f)
    }

    fun setLoudnessTrimDb(trimDb: Float) {
        gainLinear = 10.0.pow((trimDb.coerceIn(-12f, 6f) / 20.0)).toFloat()
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT &&
            inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT
        ) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        channels = inputAudioFormat.channelCount.coerceIn(1, 8)
        sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8000)
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val hpHz = highPassCutoffHz
        val lpHz = lowPassCutoffHz
        val gain = gainLinear
        val bypass = hpHz <= 25f && lpHz >= 19_000f && kotlin.math.abs(gain - 1f) < 0.002f

        val out = replaceOutputBuffer(remaining)
        if (bypass) {
            out.put(inputBuffer)
            out.flip()
            return
        }

        // Compute SVF coefficients once per buffer
        val gHp = tan(PI.toFloat() * hpHz.coerceIn(20f, sampleRate * 0.42f) / sampleRate)
        val kHp = 1.4142135f
        val a1Hp = 1f / (1f + gHp * (gHp + kHp))
        val a2Hp = gHp * a1Hp
        val a3Hp = gHp * a2Hp

        val gLp = tan(PI.toFloat() * lpHz.coerceIn(40f, sampleRate * 0.45f) / sampleRate)
        val kLp = 1.4142135f
        val a1Lp = 1f / (1f + gLp * (gLp + kLp))
        val a2Lp = gLp * a1Lp
        val a3Lp = gLp * a2Lp

        if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT) {
            var ch = 0
            while (inputBuffer.remaining() >= 2) {
                val sample = inputBuffer.short / 32768f
                var y = sample
                if (hpHz > 25f) {
                    val v3 = y - ic2eqHp[ch]
                    val v1 = a1Hp * ic1eqHp[ch] + a2Hp * v3
                    val v2 = ic2eqHp[ch] + a2Hp * ic1eqHp[ch] + a3Hp * v3
                    ic1eqHp[ch] = 2f * v1 - ic1eqHp[ch]
                    ic2eqHp[ch] = 2f * v2 - ic2eqHp[ch]
                    y = y - kHp * v1 - v2
                }
                if (lpHz < 19_000f) {
                    val v3 = y - ic2eqLp[ch]
                    val v1 = a1Lp * ic1eqLp[ch] + a2Lp * v3
                    val v2 = ic2eqLp[ch] + a2Lp * ic1eqLp[ch] + a3Lp * v3
                    ic1eqLp[ch] = 2f * v1 - ic1eqLp[ch]
                    ic2eqLp[ch] = 2f * v2 - ic2eqLp[ch]
                    y = v2
                }
                val scaled = (y * gain * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                out.putShort(scaled)
                ch = (ch + 1) % channels
            }
        } else {
            var ch = 0
            while (inputBuffer.remaining() >= 4) {
                var y = inputBuffer.float
                if (hpHz > 25f) {
                    val v3 = y - ic2eqHp[ch]
                    val v1 = a1Hp * ic1eqHp[ch] + a2Hp * v3
                    val v2 = ic2eqHp[ch] + a2Hp * ic1eqHp[ch] + a3Hp * v3
                    ic1eqHp[ch] = 2f * v1 - ic1eqHp[ch]
                    ic2eqHp[ch] = 2f * v2 - ic2eqHp[ch]
                    y = y - kHp * v1 - v2
                }
                if (lpHz < 19_000f) {
                    val v3 = y - ic2eqLp[ch]
                    val v1 = a1Lp * ic1eqLp[ch] + a2Lp * v3
                    val v2 = ic2eqLp[ch] + a2Lp * ic1eqLp[ch] + a3Lp * v3
                    ic1eqLp[ch] = 2f * v1 - ic1eqLp[ch]
                    ic2eqLp[ch] = 2f * v2 - ic2eqLp[ch]
                    y = v2
                }
                out.putFloat((y * gain).coerceIn(-1f, 1f))
                ch = (ch + 1) % channels
            }
        }
        out.flip()
    }

    override fun onFlush() {
        ic1eqHp.fill(0f)
        ic2eqHp.fill(0f)
        ic1eqLp.fill(0f)
        ic2eqLp.fill(0f)
    }

    override fun onReset() {
        resetFilters()
    }
}
