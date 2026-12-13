package com.auramusic.core.audio

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.auramusic.core.audio.service.AuraPlaybackService
import com.auramusic.core.model.PlaybackAudioInfo
import com.auramusic.core.model.SleepTimerOption
import com.auramusic.core.model.Track
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@OptIn(UnstableApi::class)
@Singleton
class PlaybackController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val trackQueueRegistry: TrackQueueRegistry,
    private val audioOutputMonitor: AudioOutputMonitor,
    crossfadeEngine: CrossfadeEngine
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _currentTrack = MutableStateFlow<Track?>(null)
    val currentTrack: StateFlow<Track?> = _currentTrack.asStateFlow()

    val queue: StateFlow<List<Track>> = trackQueueRegistry.queue

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    val audioInfo: StateFlow<PlaybackAudioInfo> = audioOutputMonitor.audioInfo

    private val _shuffleEnabled = MutableStateFlow(false)
    val shuffleEnabled: StateFlow<Boolean> = _shuffleEnabled.asStateFlow()

    private val _repeatMode = MutableStateFlow(Player.REPEAT_MODE_OFF)
    val repeatMode: StateFlow<Int> = _repeatMode.asStateFlow()

    private val _playbackSpeed = MutableStateFlow(1.0f)
    val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    private val _sleepTimerOption = MutableStateFlow(SleepTimerOption.OFF)
    val sleepTimerOption: StateFlow<SleepTimerOption> = _sleepTimerOption.asStateFlow()

    private val _sleepTimerRemainingMs = MutableStateFlow<Long?>(null)
    val sleepTimerRemainingMs: StateFlow<Long?> = _sleepTimerRemainingMs.asStateFlow()

    val pauseOnMuteEnabledState: StateFlow<Boolean> = audioOutputMonitor.pauseOnMuteEnabledState
    var pauseOnMuteEnabled: Boolean
        get() = audioOutputMonitor.pauseOnMuteEnabled
        set(value) {
            audioOutputMonitor.pauseOnMuteEnabled = value
        }

    val resumeOnBluetoothEnabledState: StateFlow<Boolean> = audioOutputMonitor.resumeOnBluetoothEnabledState
    var resumeOnBluetoothEnabled: Boolean
        get() = audioOutputMonitor.resumeOnBluetoothEnabled
        set(value) {
            audioOutputMonitor.resumeOnBluetoothEnabled = value
        }

    val automixEnabledState: StateFlow<Boolean> = audioOutputMonitor.automixEnabledState
    val isAutomixing: StateFlow<Boolean> = crossfadeEngine.isAutomixing
    val automixPhaseLabel: StateFlow<String?> = crossfadeEngine.automixPhaseLabel
    var automixEnabled: Boolean
        get() = audioOutputMonitor.automixEnabled
        set(value) {
            audioOutputMonitor.automixEnabled = value
        }

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private val controllerReady = CompletableDeferred<MediaController>()
    private var positionPollJob: Job? = null
    private var sleepTimerJob: Job? = null

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _isPlaying.value = isPlaying
            if (isPlaying) {
                startPositionPolling()
            } else {
                stopPositionPolling()
                syncPositionAndDuration()
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val track = mediaItem?.mediaId?.let { trackQueueRegistry.getTrack(it) }
            _currentTrack.value = track
            syncPositionAndDuration()
            if (_sleepTimerOption.value == SleepTimerOption.END_OF_TRACK) {
                _sleepTimerOption.value = SleepTimerOption.OFF
                _sleepTimerRemainingMs.value = null
                mediaController?.pause()
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            publishVerifiedAudioFormat(tracks, mediaController?.currentMediaItem?.mediaId)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            syncPositionAndDuration()
            if (playbackState == Player.STATE_ENDED && _sleepTimerOption.value == SleepTimerOption.END_OF_TRACK) {
                _sleepTimerOption.value = SleepTimerOption.OFF
                _sleepTimerRemainingMs.value = null
                mediaController?.pause()
            }
        }

        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
            _playbackSpeed.value = playbackParameters.speed
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _shuffleEnabled.value = shuffleModeEnabled
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            _repeatMode.value = repeatMode
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int
        ) {
            syncPositionAndDuration()
        }

        override fun onPlayerError(error: PlaybackException) {
            Log.e(TAG, "PlaybackController player error: ${error.errorCodeName}", error)
            _isPlaying.value = mediaController?.isPlaying == true
            syncPositionAndDuration()
        }
    }

    init {
        connectToService()
    }

    private fun connectToService() {
        val sessionToken = SessionToken(
            context,
            ComponentName(context, AuraPlaybackService::class.java)
        )
        val future = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture = future

        scope.launch {
            runCatching { future.await() }
                .onSuccess { controller ->
                    mediaController = controller
                    controller.addListener(playerListener)
                    syncAllFromController(controller)
                    if (!controllerReady.isCompleted) {
                        controllerReady.complete(controller)
                    }
                }
        }
    }

    fun playTracks(tracks: List<Track>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        trackQueueRegistry.setQueue(tracks)
        _currentTrack.value = tracks[safeIndex]

        val mediaItems = tracks.map { it.toMediaItem() }
        withController { controller ->
            controller.setMediaItems(mediaItems, safeIndex, 0L)
            controller.prepare()
            controller.play()
        }
    }

    fun togglePlayPause() {
        withController { controller ->
            if (controller.isPlaying) {
                controller.pause()
                return@withController
            }

            when (controller.playbackState) {
                Player.STATE_ENDED -> {
                    val lastIndex = (controller.mediaItemCount - 1).coerceAtLeast(0)
                    if (controller.mediaItemCount > 0 && controller.currentMediaItemIndex >= lastIndex) {
                        controller.seekToDefaultPosition(0)
                    } else {
                        controller.seekTo(0L)
                    }
                    controller.play()
                }
                Player.STATE_IDLE -> {
                    if (controller.mediaItemCount > 0) {
                        controller.prepare()
                        controller.play()
                    } else {
                        val savedQueue = trackQueueRegistry.queue.value
                        if (savedQueue.isNotEmpty()) {
                            val currentId = _currentTrack.value?.id
                            val currentIndex = savedQueue.indexOfFirst { it.id == currentId }.coerceAtLeast(0)
                            playTracks(savedQueue, currentIndex)
                        }
                    }
                }
                else -> {
                    controller.play()
                }
            }
        }
    }

    fun skipNext() {
        withController { controller ->
            if (controller.hasNextMediaItem()) {
                controller.seekToNextMediaItem()
            } else if (controller.mediaItemCount > 0 && controller.repeatMode == Player.REPEAT_MODE_ALL) {
                controller.seekTo(0, 0L)
            }
        }
    }

    fun skipPrevious() {
        withController { controller ->
            if (controller.currentPosition > RESTART_THRESHOLD_MS) {
                controller.seekTo(0L)
            } else if (controller.hasPreviousMediaItem()) {
                controller.seekToPreviousMediaItem()
            } else {
                controller.seekTo(0L)
            }
        }
    }

    fun seekTo(ms: Long) {
        val target = ms.coerceAtLeast(0L)
        _positionMs.value = target
        withController { controller ->
            controller.seekTo(target)
        }
    }

    fun addToQueue(track: Track) {
        trackQueueRegistry.appendToQueue(track)
        withController { controller ->
            controller.addMediaItem(track.toMediaItem())
        }
    }

    fun playNext(track: Track) {
        withController { controller ->
            val nextIdx = if (controller.mediaItemCount == 0) {
                0
            } else {
                (controller.currentMediaItemIndex + 1).coerceIn(0, controller.mediaItemCount)
            }
            trackQueueRegistry.insertInQueue(nextIdx, track)
            controller.addMediaItem(nextIdx, track.toMediaItem())
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val currentQueue = trackQueueRegistry.queue.value
        if (fromIndex !in currentQueue.indices || toIndex !in currentQueue.indices || fromIndex == toIndex) {
            return
        }
        val mutable = currentQueue.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        trackQueueRegistry.setQueue(mutable)

        withController { controller ->
            if (fromIndex in 0 until controller.mediaItemCount && toIndex in 0 until controller.mediaItemCount) {
                controller.moveMediaItem(fromIndex, toIndex)
            }
        }
    }

    /**
     * Seamlessly hot-swaps the currently playing track to a newly resolved Lossless stream
     * at the exact current playback position.
     */
    fun hotSwapToDirectStream(track: Track, resolvedStream: com.auramusic.core.network.ResolvedStream) {
        trackQueueRegistry.setResolvedStream(track.id, resolvedStream)
        withController { controller ->
            val activeId = controller.currentMediaItem?.mediaId
            if (activeId == track.id) {
                val idx = controller.currentMediaItemIndex
                val pos = controller.currentPosition.coerceAtLeast(0L)
                val wasPlaying = controller.isPlaying
                val currentSpeed = controller.playbackParameters
                val directItem = MediaItem.Builder()
                    .setMediaId(track.id)
                    .setUri(Uri.parse(resolvedStream.uri))
                    .setMimeType(resolvedStream.mimeType)
                    .setMediaMetadata(
                        MediaMetadata.Builder()
                            .setTitle(track.title)
                            .setArtist(track.artist)
                            .setAlbumTitle(track.album)
                            .setArtworkUri(track.artworkUrl?.let(Uri::parse))
                            .build()
                    )
                    .build()
                controller.replaceMediaItem(idx, directItem)
                controller.seekTo(idx, pos)
                controller.setPlaybackParameters(currentSpeed)
                if (wasPlaying) controller.play()
                syncPositionAndDuration()
                audioOutputMonitor.updateVerifiedFormat(
                    track,
                    VerifiedAudioFormat(
                        codec = resolvedStream.codec,
                        bitrateKbps = resolvedStream.bitrateKbps,
                        sampleRateHz = resolvedStream.sampleRateHz,
                        bitDepth = resolvedStream.bitDepth,
                        isLossless = resolvedStream.isLossless
                    )
                )
            }
        }
    }

    fun toggleShuffle() {
        withController { controller ->
            val next = !controller.shuffleModeEnabled
            controller.shuffleModeEnabled = next
            _shuffleEnabled.value = next
        }
    }

    fun cycleRepeatMode() {
        withController { controller ->
            val next = when (controller.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
            controller.repeatMode = next
            _repeatMode.value = next
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(MIN_PLAYBACK_SPEED, MAX_PLAYBACK_SPEED)
        _playbackSpeed.value = clamped
        withController { controller ->
            controller.setPlaybackSpeed(clamped)
        }
    }

    fun setSleepTimer(option: SleepTimerOption) {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        _sleepTimerOption.value = option

        when (option) {
            SleepTimerOption.OFF, SleepTimerOption.END_OF_TRACK -> {
                _sleepTimerRemainingMs.value = null
            }
            SleepTimerOption.MIN_15,
            SleepTimerOption.MIN_30,
            SleepTimerOption.MIN_45,
            SleepTimerOption.MIN_60 -> {
                var remainingMs = option.minutes * 60_000L
                _sleepTimerRemainingMs.value = remainingMs
                sleepTimerJob = scope.launch {
                    while (isActive && remainingMs > 0L) {
                        delay(SLEEP_TIMER_TICK_MS)
                        remainingMs = (remainingMs - SLEEP_TIMER_TICK_MS).coerceAtLeast(0L)
                        _sleepTimerRemainingMs.value = remainingMs
                    }
                    if (isActive && remainingMs <= 0L) {
                        withController { it.pause() }
                        _sleepTimerOption.value = SleepTimerOption.OFF
                        _sleepTimerRemainingMs.value = null
                    }
                }
            }
        }
    }

    fun release() {
        stopPositionPolling()
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        mediaController?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        mediaController = null
        controllerFuture = null
    }

    private inline fun withController(crossinline block: (MediaController) -> Unit) {
        val active = mediaController
        if (active != null) {
            block(active)
        } else {
            scope.launch {
                val controller = controllerReady.await()
                block(controller)
            }
        }
    }

    private fun syncAllFromController(controller: MediaController) {
        _isPlaying.value = controller.isPlaying
        _shuffleEnabled.value = controller.shuffleModeEnabled
        _repeatMode.value = controller.repeatMode
        _playbackSpeed.value = controller.playbackParameters.speed
        val currentMediaId = controller.currentMediaItem?.mediaId
        _currentTrack.value = currentMediaId?.let {
            trackQueueRegistry.getTrack(it)
        }
        publishVerifiedAudioFormat(controller.currentTracks, currentMediaId)
        syncPositionAndDuration()
        if (controller.isPlaying) {
            startPositionPolling()
        }
    }

    private fun publishVerifiedAudioFormat(tracks: Tracks, mediaId: String?) {
        val track = mediaId?.let { trackQueueRegistry.getTrack(it) }
        val resolved = mediaId?.let { trackQueueRegistry.getResolvedStream(it) }
        val verified = AudioFormatInspector.inspect(tracks, track, resolved) ?: return
        audioOutputMonitor.updateVerifiedFormat(track, verified)
    }

    private fun syncPositionAndDuration() {
        val controller = mediaController ?: return
        _positionMs.value = controller.currentPosition.coerceAtLeast(0L)
        val rawDuration = controller.duration
        _durationMs.value = if (rawDuration != C.TIME_UNSET && rawDuration > 0L) {
            rawDuration
        } else {
            _currentTrack.value?.durationMs ?: 0L
        }
    }

    private fun startPositionPolling() {
        if (positionPollJob?.isActive == true) return
        positionPollJob = scope.launch {
            while (isActive) {
                syncPositionAndDuration()
                delay(POSITION_POLL_INTERVAL_MS)
            }
        }
    }

    private fun stopPositionPolling() {
        positionPollJob?.cancel()
        positionPollJob = null
    }

    private fun Track.toMediaItem(): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .apply {
                artworkUrl?.takeIf { it.isNotBlank() }?.let {
                    setArtworkUri(Uri.parse(it))
                }
            }
            .build()

        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(Uri.parse("${AuraPlaybackService.AURA_SCHEME}://track/$id"))
            .setCustomCacheKey(id)
            .setMediaMetadata(metadata)
            .build()
    }

    companion object {
        private const val TAG = "PlaybackController"
        private const val POSITION_POLL_INTERVAL_MS = 50L
        private const val RESTART_THRESHOLD_MS = 3_000L
        private const val SLEEP_TIMER_TICK_MS = 1_000L
        private const val MIN_PLAYBACK_SPEED = 0.5f
        private const val MAX_PLAYBACK_SPEED = 2.0f
    }
}
