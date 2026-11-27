package com.auramusic.core.model

import kotlinx.serialization.Serializable

enum class OutputMode(val title: String, val subtitle: String) {
    STANDARD("Standard", "System mixer with full DSP & EQ"),
    HI_RES("Hi-Res Audio", "Up to 24-bit/192kHz high-precision float path"),
    BIT_PERFECT_DAC("Bit-Perfect USB DAC", "Bypass resampling & mixer when USB DAC is attached")
}

@Serializable
data class SoundConfig(
    val outputMode: OutputMode = OutputMode.HI_RES,
    val wifiQuality: AudioQuality = AudioQuality.HI_RES_LOSSLESS,
    val mobileDataQuality: AudioQuality = AudioQuality.LOSSLESS,
    val gaplessPlayback: Boolean = true,
    val crossfadeSeconds: Float = 4.0f,
    val skipSilence: Boolean = false,
    val loudnessNormalization: Boolean = true,
    val eqEnabled: Boolean = false,
    val eqPresetName: String = "Flat",
    /** 10-band EQ gains in millibels (-1200 to +1200) */
    val eqBandsMb: List<Int> = List(10) { 0 },
    val bassBoostStrength: Int = 0, // 0..1000
    val virtualizerStrength: Int = 0, // 0..1000
    val preCacheUpcomingCount: Int = 3
)

@Serializable
data class PlaybackAudioInfo(
    val codec: String = "OPUS",
    val sampleRateHz: Int = 48000,
    val bitDepth: Int = 16,
    val bitrateKbps: Int = 160,
    val isLossless: Boolean = false,
    val isBitPerfectActive: Boolean = false,
    val outputDeviceName: String = "Phone Speaker"
)
