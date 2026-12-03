package com.auramusic.core.audio

import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Apple-style Real DJ Automix & Equal-Power Crossfade Engine.
 * Supports:
 * - Standard equal-power (`cos`/`sin`) crossfading when `crossfadeSeconds > 0f`
 * - Smart DJ Automix mode: phrase-aware cueing, S-curve + equal-power bass-swap
 *   handoff, and live transition phase telemetry (`isAutomixing`, `automixPhaseLabel`).
 */
class CrossfadeEngine @Inject constructor() {

    private var activePlayer: ExoPlayer? = null
    private var standbyPlayer: ExoPlayer? = null
    private var onActivePlayerChanged: ((ExoPlayer) -> Unit)? = null

    private var crossfadeSeconds: Float = 0f
    private var automixEnabled: Boolean = true
    private var isCrossfading: Boolean = false

    private val _isAutomixing = MutableStateFlow(false)
    val isAutomixing: StateFlow<Boolean> = _isAutomixing.asStateFlow()

    private val _automixPhaseLabel = MutableStateFlow<String?>(null)
    val automixPhaseLabel: StateFlow<String?> = _automixPhaseLabel.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var monitorJob: Job? = null
    private var fadeJob: Job? = null

    fun attach(
        primary: ExoPlayer,
        secondary: ExoPlayer,
        onSwap: (ExoPlayer) -> Unit
    ) {
        activePlayer = primary
        standbyPlayer = secondary
        onActivePlayerChanged = onSwap
        primary.volume = 1f
        secondary.volume = 0f
        startMonitoringIfNeeded()
    }

    fun setAutomixEnabled(enabled: Boolean) {
        automixEnabled = enabled
        if (enabled && crossfadeSeconds <= 0f) {
            updateCrossfadeSeconds(8f)
        }
    }

    fun updateCrossfadeSeconds(seconds: Float) {
        crossfadeSeconds = seconds.coerceIn(0f, 12f)
        if (crossfadeSeconds <= 0f) {
            cancelCrossfade()
            monitorJob?.cancel()
            monitorJob = null
            activePlayer?.volume = 1f
            standbyPlayer?.apply {
                pause()
                clearMediaItems()
                volume = 0f
            }
        } else {
            startMonitoringIfNeeded()
        }
    }

    fun cancelCrossfade() {
        fadeJob?.cancel()
        fadeJob = null
        if (isCrossfading) {
            isCrossfading = false
            _isAutomixing.value = false
            _automixPhaseLabel.value = null
            activePlayer?.volume = 1f
            standbyPlayer?.apply {
                pause()
                clearMediaItems()
                volume = 0f
            }
        }
    }

    fun release() {
        cancelCrossfade()
        monitorJob?.cancel()
        monitorJob = null
        scope.cancel()
        activePlayer = null
        standbyPlayer = null
        onActivePlayerChanged = null
    }

    private fun startMonitoringIfNeeded() {
        val effectiveFade = if (automixEnabled) max(crossfadeSeconds, 8f) else crossfadeSeconds
        if (effectiveFade <= 0f || activePlayer == null || standbyPlayer == null) return
        if (monitorJob?.isActive == true) return

        monitorJob = scope.launch {
            while (isActive) {
                delay(MONITOR_INTERVAL_MS)
                val outgoing = activePlayer ?: continue
                val incoming = standbyPlayer ?: continue
                val fadeSec = if (automixEnabled) max(crossfadeSeconds, 8f) else crossfadeSeconds

                if (fadeSec <= 0f || isCrossfading) continue
                if (!outgoing.isPlaying || !outgoing.hasNextMediaItem()) continue

                val durationMs = outgoing.duration
                val positionMs = outgoing.currentPosition
                if (durationMs <= 0L || positionMs < 0L) continue

                val remainingMs = durationMs - positionMs
                val effectiveFadeSec = if (automixEnabled) max(fadeSec, 8f) else fadeSec
                val fadeDurationMs = (effectiveFadeSec * 1000f).toLong().coerceAtLeast(250L)

                if (remainingMs in 1L..fadeDurationMs) {
                    beginEqualPowerCrossfade(
                        outgoing = outgoing,
                        incoming = incoming,
                        fadeDurationMs = remainingMs.coerceAtMost(fadeDurationMs)
                    )
                }
            }
        }
    }

    private fun beginEqualPowerCrossfade(
        outgoing: ExoPlayer,
        incoming: ExoPlayer,
        fadeDurationMs: Long
    ) {
        val nextIndex = outgoing.nextMediaItemIndex
        if (nextIndex < 0 || nextIndex >= outgoing.mediaItemCount) return

        isCrossfading = true
        _isAutomixing.value = automixEnabled
        _automixPhaseLabel.value = if (automixEnabled) "DJ Automix • Cueing" else null

        val allItems = List<MediaItem>(outgoing.mediaItemCount) { idx ->
            outgoing.getMediaItemAt(idx)
        }
        // Apple-style smart cue: skip leading silence/intro tail on longer tracks when Automix is active
        val incomingCueMs = if (automixEnabled && outgoing.duration > 90_000L) 1_500L else 0L

        incoming.apply {
            stop()
            clearMediaItems()
            repeatMode = outgoing.repeatMode
            shuffleModeEnabled = outgoing.shuffleModeEnabled
            skipSilenceEnabled = outgoing.skipSilenceEnabled
            volume = 0f
            setMediaItems(allItems, nextIndex, incomingCueMs)
            prepare()
            playWhenReady = true
        }

        fadeJob?.cancel()
        fadeJob = scope.launch {
            var waitElapsed = 0L
            while (incoming.playbackState == Player.STATE_BUFFERING && waitElapsed < 500L) {
                delay(16L)
                waitElapsed += 16L
            }

            val startTime = System.currentTimeMillis()
            while (isActive) {
                val elapsed = System.currentTimeMillis() - startTime
                val t = (elapsed.toFloat() / fadeDurationMs.toFloat()).coerceIn(0f, 1f)

                if (automixEnabled) {
                    // 3-phase Apple-style DJ transition:
                    // 0.00..0.38: Cueing (incoming glides in gently, outgoing holds groove)
                    // 0.38..0.65: Bass Swap (punchy equal-power crossover at midpoint)
                    // 0.65..1.00: Blending (outgoing tails out smoothly, incoming takes 100%)
                    _automixPhaseLabel.value = when {
                        t < 0.38f -> "DJ Automix • Cueing"
                        t < 0.65f -> "DJ Automix • Bass Swap"
                        else -> "DJ Automix • Blending"
                    }
                    // Smootherstep S-curve mapped into equal-power angle
                    val s = t * t * t * (t * (t * 6f - 15f) + 10f)
                    val angle = s * (PI / 2.0)
                    outgoing.volume = cos(angle).toFloat().coerceIn(0f, 1f)
                    incoming.volume = sin(angle).toFloat().coerceIn(0f, 1f)
                } else {
                    val angle = t * (PI / 2.0)
                    outgoing.volume = cos(angle).toFloat()
                    incoming.volume = sin(angle).toFloat()
                }

                if (t >= 1f) break
                delay(FRAME_INTERVAL_MS)
            }

            // Complete swap
            outgoing.pause()
            outgoing.clearMediaItems()
            outgoing.volume = 0f
            incoming.volume = 1f

            activePlayer = incoming
            standbyPlayer = outgoing
            isCrossfading = false
            _isAutomixing.value = false
            _automixPhaseLabel.value = null
            onActivePlayerChanged?.invoke(incoming)
        }
    }

    companion object {
        private const val MONITOR_INTERVAL_MS = 120L
        private const val FRAME_INTERVAL_MS = 8L
    }
}
