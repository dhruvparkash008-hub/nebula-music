package com.auramusic.core.audio.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.net.Uri
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import com.auramusic.core.audio.automix.AutoMixManager
import com.auramusic.core.audio.automix.TransitionFilterAudioProcessor
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.auramusic.core.audio.AudioCacheManager
import com.auramusic.core.audio.AudioFormatInspector
import com.auramusic.core.audio.AudioOkHttpClient
import com.auramusic.core.audio.AudioOutputMonitor
import com.auramusic.core.audio.ChunkedDataSourceFactory
import com.auramusic.core.audio.CrossfadeEngine
import com.auramusic.core.audio.DspAudioProcessor
import com.auramusic.core.audio.NetworkQualityResolver
import com.auramusic.core.audio.SoundConfigRepository
import com.auramusic.core.audio.TrackQueueRegistry
import com.auramusic.core.model.SoundConfig
import com.auramusic.core.network.StreamResolver
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import java.io.IOException
import javax.inject.Inject

@OptIn(UnstableApi::class)
@AndroidEntryPoint
class AuraPlaybackService : MediaSessionService() {

    @Inject
    @AudioOkHttpClient
    lateinit var okHttpClient: OkHttpClient

    @Inject
    lateinit var soundConfigRepository: SoundConfigRepository

    @Inject
    lateinit var dspAudioProcessor: DspAudioProcessor

    @Inject
    lateinit var audioOutputMonitor: AudioOutputMonitor

    @Inject
    lateinit var networkQualityResolver: NetworkQualityResolver

    @Inject
    lateinit var audioCacheManager: AudioCacheManager

    @Inject
    lateinit var streamResolver: StreamResolver

    @Inject
    lateinit var trackQueueRegistry: TrackQueueRegistry

    @Inject
    lateinit var crossfadeEngine: CrossfadeEngine

    @Inject
    lateinit var autoMixManager: AutoMixManager

    @Inject
    lateinit var audioManager: AudioManager

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    var pauseOnMuteEnabled: Boolean
        get() = audioOutputMonitor.pauseOnMuteEnabled
        set(value) {
            audioOutputMonitor.pauseOnMuteEnabled = value
        }

    var resumeOnBluetoothEnabled: Boolean
        get() = audioOutputMonitor.resumeOnBluetoothEnabled
        set(value) {
            audioOutputMonitor.resumeOnBluetoothEnabled = value
        }

    private var mediaSession: MediaSession? = null
    private lateinit var primaryPlayer: ExoPlayer
    private lateinit var secondaryPlayer: ExoPlayer
    private lateinit var activePlayer: ExoPlayer

    @Volatile
    private var latestConfig: SoundConfig = SoundConfig()

    private val volumeChangeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != VOLUME_CHANGED_ACTION) return
            val streamType = intent.getIntExtra(EXTRA_VOLUME_STREAM_TYPE, -1)
            if (streamType == AudioManager.STREAM_MUSIC && pauseOnMuteEnabled) {
                val volume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                if (volume == 0 && ::activePlayer.isInitialized && activePlayer.isPlaying) {
                    activePlayer.pause()
                }
            }
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            dspAudioProcessor.attachToSession(audioSessionId)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val track = mediaItem?.mediaId?.let { trackQueueRegistry.getTrack(it) }
            audioOutputMonitor.clearFormatOverrides()
            audioOutputMonitor.updatePlaybackFormat(track, latestConfig)
            preCacheNextTracks()
        }

        override fun onTracksChanged(tracks: Tracks) {
            publishVerifiedAudioFormat(tracks, activePlayer.currentMediaItem?.mediaId)
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int
        ) {
            if (reason == Player.DISCONTINUITY_REASON_SEEK ||
                reason == Player.DISCONTINUITY_REASON_SEEK_ADJUSTMENT
            ) {
                crossfadeEngine.cancelCrossfade()
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (!isPlaying) {
                crossfadeEngine.cancelCrossfade()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val okHttpFactory = OkHttpDataSource.Factory(okHttpClient)
        val chunkedHttpFactory = ChunkedDataSourceFactory(okHttpFactory)
        val upstreamFactory = DefaultDataSource.Factory(this, chunkedHttpFactory)

        val resolvingFactory = ResolvingDataSource.Factory(
            upstreamFactory,
            ResolvingDataSource.Resolver { dataSpec -> resolveTrackDataSpec(dataSpec) }
        )

        val cacheDataSourceFactory = audioCacheManager.createCacheDataSourceFactory(resolvingFactory)

        primaryPlayer = createExoPlayer(cacheDataSourceFactory, audioAttributes, autoMixManager.primaryProcessor)
        secondaryPlayer = createExoPlayer(cacheDataSourceFactory, audioAttributes, autoMixManager.secondaryProcessor)
        activePlayer = primaryPlayer
        activePlayer.addListener(playerListener)

        mediaSession = MediaSession.Builder(this, primaryPlayer).build()

        crossfadeEngine.attach(
            primary = primaryPlayer,
            secondary = secondaryPlayer,
            onSwap = { newActivePlayer ->
                activePlayer.removeListener(playerListener)
                activePlayer = newActivePlayer
                activePlayer.addListener(playerListener)
                mediaSession?.player = newActivePlayer
                dspAudioProcessor.attachToSession(newActivePlayer.audioSessionId)
                publishVerifiedAudioFormat(
                    newActivePlayer.currentTracks,
                    newActivePlayer.currentMediaItem?.mediaId
                )
                preCacheNextTracks()
            }
        )

        observeSoundConfig()
        observeBluetoothReconnect()
        ContextCompat.registerReceiver(
            this,
            volumeChangeReceiver,
            IntentFilter(VOLUME_CHANGED_ACTION),
            ContextCompat.RECEIVER_EXPORTED
        )
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(volumeChangeReceiver) }
        serviceScope.cancel()
        crossfadeEngine.release()
        dspAudioProcessor.release()
        primaryPlayer.removeListener(playerListener)
        secondaryPlayer.removeListener(playerListener)
        mediaSession?.release()
        mediaSession = null
        primaryPlayer.release()
        secondaryPlayer.release()
        super.onDestroy()
    }

    private fun createExoPlayer(
        cacheDataSourceFactory: androidx.media3.datasource.DataSource.Factory,
        audioAttributes: AudioAttributes,
        transitionProcessor: TransitionFilterAudioProcessor
    ): ExoPlayer {
        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setAudioProcessors(arrayOf(transitionProcessor))
                    .build()
            }
        }
        return ExoPlayer.Builder(this, renderersFactory)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setMediaSourceFactory(DefaultMediaSourceFactory(cacheDataSourceFactory))
            .build()
            .apply {
                pauseAtEndOfMediaItems = false
            }
    }

    private fun resolveTrackDataSpec(dataSpec: DataSpec): DataSpec {
        if (dataSpec.uri.scheme != AURA_SCHEME) {
            return dataSpec
        }

        val trackId = dataSpec.key ?: dataSpec.uri.lastPathSegment
            ?: throw IOException("Missing trackId in URI: ${dataSpec.uri}")

        val track = trackQueueRegistry.getTrack(trackId)
            ?: throw IOException("Track not found in registry for id=$trackId")

        val localUri = track.localUri?.takeIf { it.isNotBlank() }
        if (localUri != null) {
            audioOutputMonitor.updatePlaybackFormat(track, latestConfig)
            autoMixManager.scheduleAnalysis(track.id, localUri, track.durationMs)
            return dataSpec.buildUpon()
                .setUri(Uri.parse(localUri))
                .setKey(track.id)
                .build()
        }

        val resolved = runBlocking(Dispatchers.IO) {
            val quality = networkQualityResolver.currentQuality()
            kotlinx.coroutines.withTimeoutOrNull(12_000L) {
                streamResolver.resolveStream(track, quality)
            }
        } ?: throw IOException("Stream resolution timed out for id=${track.id}")
        trackQueueRegistry.setResolvedStream(track.id, resolved)
        autoMixManager.scheduleAnalysis(track.id, resolved.uri, track.durationMs)

        audioOutputMonitor.updatePlaybackFormat(
            track = track,
            config = latestConfig,
            codecOverride = resolved.codec,
            sampleRateOverride = resolved.sampleRateHz,
            bitDepthOverride = resolved.bitDepth,
            bitrateOverride = resolved.bitrateKbps,
            isLosslessOverride = resolved.isLossless
        )

        return dataSpec.buildUpon()
            .setUri(Uri.parse(resolved.uri))
            .setKey(track.id)
            .build()
    }

    private fun publishVerifiedAudioFormat(tracks: Tracks, mediaId: String?) {
        val track = mediaId?.let { trackQueueRegistry.getTrack(it) }
        val resolved = mediaId?.let { trackQueueRegistry.getResolvedStream(it) }
        val verified = AudioFormatInspector.inspect(tracks, track, resolved) ?: return
        audioOutputMonitor.updateVerifiedFormat(track, verified)
    }

    private fun observeSoundConfig() {
        serviceScope.launch {
            soundConfigRepository.soundConfig.collectLatest { config ->
                latestConfig = config
                primaryPlayer.skipSilenceEnabled = config.skipSilence
                secondaryPlayer.skipSilenceEnabled = config.skipSilence
                dspAudioProcessor.applyConfig(config)
                audioOutputMonitor.updateConfig(config)
                crossfadeEngine.updateCrossfadeSeconds(config.crossfadeSeconds)
            }
        }
    }

    private fun observeBluetoothReconnect() {
        serviceScope.launch {
            audioOutputMonitor.bluetoothConnectedEvents.collect {
                if (resumeOnBluetoothEnabled && activePlayer.mediaItemCount > 0 && !activePlayer.isPlaying) {
                    if (activePlayer.playbackState == Player.STATE_IDLE) {
                        activePlayer.prepare()
                    }
                    activePlayer.play()
                }
            }
        }
    }

    private fun preCacheNextTracks() {
        val count = latestConfig.preCacheUpcomingCount
        if (count <= 0) return
        val currentIndex = activePlayer.currentMediaItemIndex
        val upcoming = trackQueueRegistry.getUpcomingTracks(currentIndex, count)
        if (upcoming.isNotEmpty()) {
            val quality = networkQualityResolver.resolveQuality(latestConfig)
            audioCacheManager.preCacheUpcoming(upcoming, quality, count)
        }
    }

    companion object {
        const val AURA_SCHEME = "auramusic"
        private const val VOLUME_CHANGED_ACTION = "android.media.VOLUME_CHANGED_ACTION"
        private const val EXTRA_VOLUME_STREAM_TYPE = "android.media.EXTRA_VOLUME_STREAM_TYPE"
    }
}
