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
import com.auramusic.core.audio.automix.AutoMixManager
import com.auramusic.core.audio.automix.TempoMatcher
import com.auramusic.core.audio.automix.TransitionPlan
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Apple-style Real DJ AutoMix & Equal-Power Crossfade Engine.
 * Coordinates [AutoMixManager] offline DSP analysis, [TempoMatcher] pitch-preserving tempo lock,
 * real-time SVF bass-swap filtering, and equal-power (`cos`/`sin`) dual-deck crossfading.
 */
@Singleton
class CrossfadeEngine @Inject constructor(
    private val autoMixManager: AutoMixManager
) {

    private var primaryPlayer: ExoPlayer? = null
    private var activePlayer: ExoPlayer? = null
    private var standbyPlayer: ExoPlayer? = null
    private var onActivePlayerChanged: ((ExoPlayer) -> Unit)? = null

    private var crossfadeSeconds: Float = 0f
    private var automixEnabled: Boolean = false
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
        primaryPlayer = primary
        activePlayer = primary
        standbyPlayer = secondary
        onActivePlayerChanged = onSwap
        primary.volume = 1f
        secondary.volume = 0f
        startMonitoringIfNeeded()
    }

    fun isCrossfadingActive(): Boolean = isCrossfading

    fun setAutomixEnabled(enabled: Boolean) {
        automixEnabled = enabled
        if (enabled && crossfadeSeconds <= 0f) {
            updateCrossfadeSeconds(8f)
        } else {
            updateCrossfadeSeconds(crossfadeSeconds)
        }
    }

    fun updateCrossfadeSeconds(seconds: Float) {
        crossfadeSeconds = seconds.coerceIn(0f, 12f)
        val effectiveFade = if (automixEnabled) max(crossfadeSeconds, 8f) else crossfadeSeconds
        if (effectiveFade <= 0f) {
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
            val active = activePlayer
            val standby = standbyPlayer
            active?.volume = 1f
            standby?.apply {
                pause()
                clearMediaItems()
                volume = 0f
            }
            if (active != null && standby != null) {
                autoMixManager.resetAfterTransition(standby, active)
            }
        }
    }

    fun release() {
        cancelCrossfade()
        monitorJob?.cancel()
        monitorJob = null
        scope.cancel()
        primaryPlayer = null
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
                        configuredFadeMs = fadeDurationMs
                    )
                }
            }
        }
    }

    private fun beginEqualPowerCrossfade(
        outgoing: ExoPlayer,
        incoming: ExoPlayer,
        configuredFadeMs: Long
    ) {
        val nextIndex = outgoing.nextMediaItemIndex
        if (nextIndex < 0 || nextIndex >= outgoing.mediaItemCount) return

        isCrossfading = true
        _isAutomixing.value = automixEnabled
        _automixPhaseLabel.value = if (automixEnabled) "DJ Automix • Cueing" else null

        val allItems = List<MediaItem>(outgoing.mediaItemCount) { idx ->
            outgoing.getMediaItemAt(idx)
        }
        val outgoingId = outgoing.currentMediaItem?.mediaId
        val incomingId = allItems.getOrNull(nextIndex)?.mediaId
        val plan: TransitionPlan = if (automixEnabled) {
            autoMixManager.planTransition(outgoingId, incomingId, outgoing.duration, crossfadeSeconds)
        } else {
            autoMixManager.planTransition(null, null, outgoing.duration, crossfadeSeconds)
        }
        val incomingCueMs = if (automixEnabled && outgoing.duration > 90_000L) {
            (plan.incomingStartSec * 1000f).toLong().coerceAtLeast(1_500L)
        } else 0L

        val isOutgoingPrimary = outgoing === primaryPlayer
        val outProc = autoMixManager.processorFor(isOutgoingPrimary)
        val inProc = autoMixManager.processorFor(!isOutgoingPrimary)

        incoming.apply {
            stop()
            clearMediaItems()
            repeatMode = outgoing.repeatMode
            shuffleModeEnabled = outgoing.shuffleModeEnabled
            skipSilenceEnabled = outgoing.skipSilenceEnabled
            volume = 0f
            setMediaItems(allItems, nextIndex, incomingCueMs)
            if (automixEnabled) {
                TempoMatcher.applyTempoMatch(this, plan.targetStretchRatio)
            }
            prepare()
            playWhenReady = true
        }

        fadeJob?.cancel()
        fadeJob = scope.launch {
            val outRemainingBeforeWait = if (outgoing.duration > 0L && outgoing.currentPosition >= 0L) {
                outgoing.duration - outgoing.currentPosition
            } else {
                configuredFadeMs
            }
            val maxWaitMs = (outRemainingBeforeWait - 300L).coerceIn(0L, MAX_BUFFER_WAIT_MS)
            var waitElapsed = 0L
            while (isActive &&
                incoming.playbackState == Player.STATE_BUFFERING &&
                incoming.playerError == null &&
                outgoing.playbackState != Player.STATE_ENDED &&
                waitElapsed < maxWaitMs
            ) {
                delay(16L)
                waitElapsed += 16L
            }

            if (!isActive) return@launch

            if (incoming.playerError != null ||
                incoming.playbackState == Player.STATE_IDLE ||
                (incoming.playbackState == Player.STATE_BUFFERING && outgoing.playbackState != Player.STATE_ENDED)
            ) {
                cancelCrossfade()
                return@launch
            }

            val outDuration = outgoing.duration
            val outPosition = outgoing.currentPosition
            val actualRemainingMs = if (outDuration > 0L && outPosition >= 0L) {
                (outDuration - outPosition - 80L).coerceAtLeast(250L)
            } else {
                configuredFadeMs
            }
            val fadeDurationMs = configuredFadeMs.coerceAtMost(actualRemainingMs)
            val startTime = System.currentTimeMillis()

            while (isActive) {
                if (outgoing.playbackState == Player.STATE_ENDED) {
                    break
                }
                if (incoming.playerError != null || incoming.playbackState == Player.STATE_IDLE) {
                    cancelCrossfade()
                    return@launch
                }

                val elapsed = System.currentTimeMillis() - startTime
                val t = (elapsed.toFloat() / fadeDurationMs.toFloat()).coerceIn(0f, 1f)

                if (automixEnabled) {
                    autoMixManager.applyTransitionFrame(
                        plan = plan,
                        progress = t,
                        outgoingPlayer = outgoing,
                        incomingPlayer = incoming,
                        outgoingProcessor = outProc,
                        incomingProcessor = inProc
                    )
                    _automixPhaseLabel.value = autoMixManager.telemetry.value.phaseLabel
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

            // Complete swap: update active references and notify service BEFORE pausing/clearing outgoing
            // so onIsPlayingChanged(false) on outgoing never triggers cancelCrossfade() on incoming.
            incoming.volume = 1f
            outgoing.volume = 0f
            autoMixManager.resetAfterTransition(outgoing, incoming)

            activePlayer = incoming
            standbyPlayer = outgoing
            isCrossfading = false
            _isAutomixing.value = false
            _automixPhaseLabel.value = null
            onActivePlayerChanged?.invoke(incoming)

            outgoing.pause()
            outgoing.clearMediaItems()
        }
    }

    companion object {
        private const val MONITOR_INTERVAL_MS = 120L
        private const val FRAME_INTERVAL_MS = 8L
        private const val MAX_BUFFER_WAIT_MS = 2_500L
    }
}
