package com.auramusic.core.audio.automix

import androidx.media3.common.PlaybackParameters
import androidx.media3.exoplayer.ExoPlayer
import kotlin.math.abs

/**
 * Pitch-preserving TempoMatcher using Media3's built-in Sonic time-stretcher
 * (`PlaybackParameters(speed = ratio, pitch = 1.0f)`).
 */
object TempoMatcher {
    fun applyTempoMatch(player: ExoPlayer, stretchRatio: Float) {
        val clamped = stretchRatio.coerceIn(0.85f, 1.25f)
        if (abs(clamped - 1f) < 0.005f) {
            resetTempo(player)
        } else {
            player.playbackParameters = PlaybackParameters(clamped, 1.0f)
        }
    }

    fun easeTowardUnity(player: ExoPlayer, currentRatio: Float, fraction: Float) {
        val target = currentRatio + (1.0f - currentRatio) * fraction.coerceIn(0f, 1f)
        applyTempoMatch(player, target)
    }

    fun resetTempo(player: ExoPlayer) {
        if (player.playbackParameters.speed != 1.0f || player.playbackParameters.pitch != 1.0f) {
            player.playbackParameters = PlaybackParameters.DEFAULT
        }
    }
}
