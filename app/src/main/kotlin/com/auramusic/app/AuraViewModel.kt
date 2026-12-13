package com.auramusic.app

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.qualifiers.ApplicationContext
import com.auramusic.core.audio.PlaybackController
import com.auramusic.core.audio.SoundConfigRepository
import com.auramusic.core.database.dao.PlaylistDao
import com.auramusic.core.database.dao.TrackDao
import com.auramusic.core.database.entity.PlaylistEntity
import com.auramusic.core.database.entity.PlaylistTrackCrossRef
import com.auramusic.core.database.entity.TrackEntity
import com.auramusic.core.model.AiHubConfig
import com.auramusic.core.model.AiRecommendationSet
import com.auramusic.core.model.AudioQuality
import com.auramusic.core.model.AudioSourceType
import com.auramusic.core.model.ConnectedAccountsState
import com.auramusic.core.model.DownloadProgress
import com.auramusic.core.model.IntegrationsConfig
import com.auramusic.core.model.ListeningStats
import com.auramusic.core.model.LyricsResult
import com.auramusic.core.model.MusicAddon
import com.auramusic.core.model.OutputMode
import com.auramusic.core.model.PlaybackAudioInfo
import com.auramusic.core.model.Playlist
import com.auramusic.core.model.SleepTimerOption
import com.auramusic.core.model.SoundConfig
import com.auramusic.core.model.Track
import com.auramusic.core.model.UiCustomizationConfig
import com.auramusic.core.network.AccountPreferences
import com.auramusic.core.network.AddonManager
import com.auramusic.core.network.AiHubRepository
import com.auramusic.core.network.ArtistPageData
import com.auramusic.core.network.CanvasRepository
import com.auramusic.core.network.CategorizedSearchResult
import com.auramusic.core.network.CloudMusicRepository
import com.auramusic.core.network.IntegrationsRepository
import com.auramusic.core.network.LocalMusicScanner
import com.auramusic.core.network.LyricsRepository
import com.auramusic.core.network.OfflineDownloadManager
import com.auramusic.core.network.ScrobbleAndOdesliManager
import com.auramusic.core.network.SpotifySyncManager
import com.auramusic.core.network.StreamResolver
import com.auramusic.core.network.YouTubeMusicClient
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AuraViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val playbackController: PlaybackController,
    private val soundConfigRepository: SoundConfigRepository,
    private val uiCustomizationRepository: UiCustomizationRepository,
    private val integrationsRepository: IntegrationsRepository,
    private val youTubeMusicClient: YouTubeMusicClient,
    private val cloudMusicRepository: CloudMusicRepository,
    private val scrobbleAndOdesliManager: ScrobbleAndOdesliManager,
    private val lyricsRepository: LyricsRepository,
    private val canvasRepository: CanvasRepository,
    private val spotifySyncManager: SpotifySyncManager,
    private val localMusicScanner: LocalMusicScanner,
    private val offlineDownloadManager: OfflineDownloadManager,
    private val accountPreferences: AccountPreferences,
    private val addonManager: AddonManager,
    private val aiHubRepository: AiHubRepository,
    private val streamResolver: StreamResolver,
    private val trackDao: TrackDao,
    private val playlistDao: PlaylistDao
) : ViewModel() {

    val currentTrack: StateFlow<Track?> = playbackController.currentTrack
    val queue: StateFlow<List<Track>> = playbackController.queue
    val isPlaying: StateFlow<Boolean> = playbackController.isPlaying
    val positionMs: StateFlow<Long> = playbackController.positionMs
    val durationMs: StateFlow<Long> = playbackController.durationMs
    val audioInfo: StateFlow<PlaybackAudioInfo> = playbackController.audioInfo
    val shuffleEnabled: StateFlow<Boolean> = playbackController.shuffleEnabled
    val repeatMode: StateFlow<Int> = playbackController.repeatMode
    val playbackSpeed: StateFlow<Float> = playbackController.playbackSpeed
    val sleepTimerOption: StateFlow<SleepTimerOption> = playbackController.sleepTimerOption
    val sleepTimerRemainingMs: StateFlow<Long?> = playbackController.sleepTimerRemainingMs
    val isAutomixing: StateFlow<Boolean> = playbackController.isAutomixing
    val automixPhaseLabel: StateFlow<String?> = playbackController.automixPhaseLabel

    val soundConfig: StateFlow<SoundConfig> = soundConfigRepository.soundConfig
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SoundConfig())

    val uiCustomization: StateFlow<UiCustomizationConfig> = uiCustomizationRepository.config
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiCustomizationConfig())

    val integrationsConfig: StateFlow<IntegrationsConfig> = integrationsRepository.config
    val accountsState: StateFlow<ConnectedAccountsState> = accountPreferences.accountsState
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ConnectedAccountsState())

    val addons: StateFlow<List<MusicAddon>> = addonManager.addons
    val addonRecords: StateFlow<List<com.auramusic.core.network.addons.AddonRecord>> = addonManager.records
    val addonUpgradeProgress: StateFlow<com.auramusic.core.network.addons.AddonUpgradeProgress> = addonManager.upgradeProgress
    val aiHubConfig: StateFlow<AiHubConfig> = aiHubRepository.config
    val downloadProgress: StateFlow<Map<String, DownloadProgress>> = offlineDownloadManager.downloads

    val localTracks: StateFlow<List<Track>> = trackDao.observeLocalTracks()
        .map { list -> list.map { it.toModel() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val likedTracks: StateFlow<List<Track>> = trackDao.observeLikedTracks()
        .map { list -> list.map { it.toModel() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val downloadedTracks: StateFlow<List<Track>> = trackDao.observeDownloadedTracks()
        .map { list -> list.map { it.toModel() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentlyPlayed: StateFlow<List<Track>> = trackDao.observeRecentlyPlayed(25)
        .map { list -> list.map { it.toModel() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val listeningStats: StateFlow<ListeningStats> = combine(
        trackDao.observePlayedCount(),
        trackDao.observePlayedMinutes(),
        recentlyPlayed
    ) { count, minutes, recent ->
        val topArtist = recent.groupingBy { it.artist }.eachCount().maxByOrNull { it.value }?.key ?: "—"
        val topTrack = recent.firstOrNull()?.title ?: "—"
        ListeningStats(
            totalTracksPlayed = count,
            totalMinutesListened = minutes,
            topArtist = topArtist,
            topTrackTitle = topTrack
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ListeningStats())

    val savedPlaylists: StateFlow<List<Playlist>> = playlistDao.observePlaylists()
        .map { list ->
            list.map {
                Playlist(
                    id = it.id,
                    title = it.title,
                    description = it.description,
                    artworkUrl = it.artworkUrl,
                    trackCount = it.trackCount
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _homeFeed = MutableStateFlow<List<Playlist>>(emptyList())
    val homeFeed: StateFlow<List<Playlist>> = _homeFeed.asStateFlow()

    private val _exploreCharts = MutableStateFlow<List<Playlist>>(emptyList())
    val exploreCharts: StateFlow<List<Playlist>> = _exploreCharts.asStateFlow()

    private val _spotifyPlaylists = MutableStateFlow<List<Playlist>>(emptyList())
    val spotifyPlaylists: StateFlow<List<Playlist>> = _spotifyPlaylists.asStateFlow()

    private val _quickPicks = MutableStateFlow<List<Track>>(emptyList())
    val quickPicks: StateFlow<List<Track>> = _quickPicks.asStateFlow()

    private val _artistPhotos = MutableStateFlow<Map<String, String>>(emptyMap())
    val artistPhotos: StateFlow<Map<String, String>> = _artistPhotos.asStateFlow()

    private val _infiniteShelves = MutableStateFlow<List<Pair<String, List<Track>>>>(emptyList())
    val infiniteShelves: StateFlow<List<Pair<String, List<Track>>>> = _infiniteShelves.asStateFlow()

    private val _isLoadingMoreHome = MutableStateFlow(false)
    val isLoadingMoreHome: StateFlow<Boolean> = _isLoadingMoreHome.asStateFlow()

    private val _isLoadingHome = MutableStateFlow(false)
    val isLoadingHome: StateFlow<Boolean> = _isLoadingHome.asStateFlow()

    private val _selectedPlaylist = MutableStateFlow<Playlist?>(null)
    val selectedPlaylist: StateFlow<Playlist?> = _selectedPlaylist.asStateFlow()

    private val _isLoadingPlaylist = MutableStateFlow(false)
    val isLoadingPlaylist: StateFlow<Boolean> = _isLoadingPlaylist.asStateFlow()

    private val _selectedArtist = MutableStateFlow<ArtistPageData?>(null)
    val selectedArtist: StateFlow<ArtistPageData?> = _selectedArtist.asStateFlow()

    private val _isLoadingArtist = MutableStateFlow(false)
    val isLoadingArtist: StateFlow<Boolean> = _isLoadingArtist.asStateFlow()

    private var autoSearchJob: Job? = null

    private var infiniteShelfCursor = 0
    private val infiniteShelfQueries = listOf(
        "Romantic Indie Hits" to "romantic indie hindi english songs",
        "Sufi & Soulful Evenings" to "sufi soulful acoustic songs",
        "Golden Classics" to "arijit singh rahman best hits",
        "Late Night Chill" to "late night lofi chill beats",
        "Punjabi Anthems" to "diljit dosanjh ap dhillon hits",
        "Global Top 50" to "global top hits 2025 2026",
        "Acoustic Unplugged" to "unplugged acoustic covers",
        "High-Energy Workout" to "high energy workout electronic bass"
    )

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchResults = MutableStateFlow<List<Track>>(emptyList())
    val searchResults: StateFlow<List<Track>> = _searchResults.asStateFlow()

    private val _categorizedSearchResults = MutableStateFlow(CategorizedSearchResult())
    val categorizedSearchResults: StateFlow<CategorizedSearchResult> = _categorizedSearchResults.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _currentLyrics = MutableStateFlow<LyricsResult?>(null)
    val currentLyrics: StateFlow<LyricsResult?> = _currentLyrics.asStateFlow()

    private val _canvasUrl = MutableStateFlow<String?>(null)
    val canvasUrl: StateFlow<String?> = _canvasUrl.asStateFlow()

    private val _aiRecommendation = MutableStateFlow<AiRecommendationSet?>(null)
    val aiRecommendation: StateFlow<AiRecommendationSet?> = _aiRecommendation.asStateFlow()

    private val _isGeneratingAi = MutableStateFlow(false)
    val isGeneratingAi: StateFlow<Boolean> = _isGeneratingAi.asStateFlow()

    private val _shareUrlEvent = MutableStateFlow<Pair<String, String>?>(null)
    val shareUrlEvent: StateFlow<Pair<String, String>?> = _shareUrlEvent.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _errorDialogMessage = MutableStateFlow<Pair<String, String>?>(null)
    val errorDialogMessage: StateFlow<Pair<String, String>?> = _errorDialogMessage.asStateFlow()

    fun clearErrorDialog() {
        _errorDialogMessage.value = null
    }

    private val _isUpgradingQuality = MutableStateFlow(false)
    val isUpgradingQuality: StateFlow<Boolean> = _isUpgradingQuality.asStateFlow()

    private var backgroundLosslessJob: Job? = null
    private var activeUpgradeJob: Job? = null
    private var activeUpgradeTrackId: String? = null

    init {
        refreshHomeFeed()
        refreshExploreCharts()
        observeLyricsAndTrackEvents()
        observeIntegrationsFlags()
        observeSmartFade()
        observeDownloadFailures()
    }

    private fun observeDownloadFailures() {
        val reportedFailedIds = mutableSetOf<String>()
        viewModelScope.launch {
            downloadProgress.collectLatest { map ->
                map.values.forEach { progress ->
                    if (progress.status == com.auramusic.core.model.DownloadStatus.FAILED) {
                        if (reportedFailedIds.add(progress.trackId)) {
                            _errorDialogMessage.value = "Download Failed" to
                                "Could not download \"${progress.title}\". Please check your internet connection or try again."
                        }
                    } else if (progress.status == com.auramusic.core.model.DownloadStatus.DOWNLOADING ||
                        progress.status == com.auramusic.core.model.DownloadStatus.COMPLETED
                    ) {
                        reportedFailedIds.remove(progress.trackId)
                    }
                }
            }
        }
    }

    private fun observeSmartFade() {
        viewModelScope.launch {
            AuraSettingsDataStore.smartFade(context).collectLatest { enabled ->
                playbackController.automixEnabled = enabled
            }
        }
    }

    private fun observeIntegrationsFlags() {
        viewModelScope.launch {
            integrationsConfig.collectLatest { cfg ->
                playbackController.pauseOnMuteEnabled = cfg.pauseOnMute
                playbackController.resumeOnBluetoothEnabled = cfg.resumeOnBluetooth
            }
        }
    }

    private fun observeLyricsAndTrackEvents() {
        viewModelScope.launch {
            currentTrack
                .distinctUntilChangedBy { it?.id }
                .collectLatest { track ->
                    backgroundLosslessJob?.cancel()
                    if (activeUpgradeTrackId != track?.id) {
                        activeUpgradeJob?.cancel()
                        activeUpgradeTrackId = null
                        _isUpgradingQuality.value = false
                        addonManager.resetUpgradeProgress()
                    }
                    if (track == null) {
                        _currentLyrics.value = null
                        _canvasUrl.value = null
                        return@collectLatest
                    }

                    // 1. Lyrics + Animated Album Canvas
                    _currentLyrics.value = null
                    _canvasUrl.value = null
                    launch {
                        _currentLyrics.value = runCatching { lyricsRepository.getLyrics(track) }.getOrNull()
                    }
                    launch {
                        _canvasUrl.value = runCatching { canvasRepository.canvasFor(track) }.getOrNull()
                    }

                    // 2. Background lossless addon hot-swap
                    val cfg = soundConfig.value
                    val wantsLossless = cfg.wifiQuality == AudioQuality.LOSSLESS ||
                        cfg.wifiQuality == AudioQuality.HI_RES_LOSSLESS ||
                        cfg.mobileDataQuality == AudioQuality.LOSSLESS ||
                        cfg.mobileDataQuality == AudioQuality.HI_RES_LOSSLESS
                    if (track.localUri == null && addonManager.addons.value.any { it.enabled } && wantsLossless) {
                        backgroundLosslessJob = launch {
                            _isUpgradingQuality.value = true
                            val lossless = runCatching { streamResolver.resolveLosslessOnly(track) }.getOrNull()
                            if (lossless != null && currentTrack.value?.id == track.id && !audioInfo.value.isLossless) {
                                playbackController.hotSwapToDirectStream(track, lossless)
                                _statusMessage.value = "Upgraded to ${lossless.codec} Lossless"
                            }
                            _isUpgradingQuality.value = false
                        }
                    } else {
                        _isUpgradingQuality.value = false
                    }

                    // 3. Scrobble (ListenBrainz / Last.fm)
                    val intCfg = integrationsConfig.value
                    if (intCfg.listenBrainzEnabled && intCfg.listenBrainzToken.isNotBlank()) {
                        launch { scrobbleAndOdesliManager.scrobbleListenBrainz(track, intCfg.listenBrainzToken) }
                    }
                    if (intCfg.lastFmEnabled && intCfg.lastFmSessionKey.isNotBlank()) {
                        launch { scrobbleAndOdesliManager.scrobbleLastFm(track, intCfg.lastFmSessionKey) }
                    }

                    // 4. Echo Brain auto-inject if on last track
                    val q = queue.value
                    if (intCfg.echoBrainEnabled && q.isNotEmpty() && q.lastOrNull()?.id == track.id) {
                        launch {
                            val injected = runCatching {
                                aiHubRepository.generateEchoBrainQueue(track, recentlyPlayed.value)
                            }.getOrDefault(emptyList())
                            injected.forEach { playbackController.addToQueue(it) }
                        }
                    }
                }
        }
    }

    fun refreshHomeFeed(moodQuery: String? = null) {
        viewModelScope.launch {
            _isLoadingHome.value = true
            val feed = runCatching { youTubeMusicClient.getHomeFeed() }.getOrDefault(emptyList())
            _homeFeed.value = feed
            val picksQuery = moodQuery ?: "top hits trending music"
            val picks = runCatching { youTubeMusicClient.searchTracks(picksQuery) }
                .getOrDefault(emptyList())
                .ifEmpty { feed.flatMap { it.tracks } }
                .take(12)
            _quickPicks.value = picks
            _isLoadingHome.value = false
            resolveArtistPhotosFor(recentlyPlayed.value + picks)
            if (_infiniteShelves.value.isEmpty()) {
                loadMoreHomeShelves()
                loadMoreHomeShelves()
            }
        }
    }

    private fun resolveArtistPhotosFor(tracks: List<Track>) {
        val currentMap = _artistPhotos.value
        val distinctArtists = tracks
            .mapNotNull { t -> t.artist.split(",", "&", "feat.", "ft.", "•").firstOrNull()?.trim() }
            .filter { it.isNotBlank() && !currentMap.containsKey(it) }
            .distinct()
            .take(10)
        if (distinctArtists.isEmpty()) return

        viewModelScope.launch {
            val fetched = mutableMapOf<String, String>()
            for (artist in distinctArtists) {
                val url = runCatching { youTubeMusicClient.getArtistPhotoUrl(artist) }.getOrNull()
                if (!url.isNullOrBlank()) {
                    fetched[artist] = url
                }
            }
            if (fetched.isNotEmpty()) {
                _artistPhotos.value = _artistPhotos.value + fetched
            }
        }
    }

    fun loadMoreHomeShelves() {
        if (_isLoadingMoreHome.value) return
        viewModelScope.launch {
            _isLoadingMoreHome.value = true
            val (shelfTitle, query) = infiniteShelfQueries[infiniteShelfCursor % infiniteShelfQueries.size]
            infiniteShelfCursor++
            val tracks = runCatching { youTubeMusicClient.searchTracks(query) }
                .getOrDefault(emptyList())
                .let { youTubeMusicClient.deduplicateTracks(it) }
                .take(10)
            if (tracks.isNotEmpty()) {
                _infiniteShelves.value = _infiniteShelves.value + (shelfTitle to tracks)
            }
            _isLoadingMoreHome.value = false
        }
    }

    fun refreshExploreCharts() {
        viewModelScope.launch {
            _exploreCharts.value = runCatching { youTubeMusicClient.getExploreCharts() }.getOrDefault(emptyList())
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        autoSearchJob?.cancel()
        if (query.isBlank()) {
            _searchResults.value = emptyList()
            _categorizedSearchResults.value = CategorizedSearchResult()
            _isSearching.value = false
        } else if (query.trim().length >= 2) {
            autoSearchJob = viewModelScope.launch {
                delay(250L)
                executeSearch(query)
            }
        }
    }

    fun executeSearch(query: String = _searchQuery.value) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            _isSearching.value = true
            val intCfg = integrationsConfig.value
            val categorized = runCatching { youTubeMusicClient.searchCategorized(trimmed) }
                .getOrDefault(CategorizedSearchResult())
            val ytResults = categorized.tracks
            val navidrome = if (intCfg.navidromeUrl.isNotBlank()) {
                runCatching { cloudMusicRepository.searchNavidrome(trimmed, intCfg) }.getOrDefault(emptyList())
            } else emptyList()
            val jellyfin = if (intCfg.jellyfinUrl.isNotBlank()) {
                runCatching { cloudMusicRepository.searchJellyfin(trimmed, intCfg) }.getOrDefault(emptyList())
            } else emptyList()
            val localMatches = localTracks.value.filter {
                it.title.contains(trimmed, ignoreCase = true) ||
                    it.artist.contains(trimmed, ignoreCase = true)
            }
            val combined = (navidrome + jellyfin + ytResults + localMatches)
            val filtered = if (intCfg.hideShorts) {
                combined.filterNot { it.durationMs in 1L..59_999L }
            } else combined
            val dedupedTracks = youTubeMusicClient.deduplicateTracks(filtered)
            _searchResults.value = dedupedTracks
            _categorizedSearchResults.value = categorized.copy(tracks = dedupedTracks)
            _isSearching.value = false
        }
    }

    fun playTracks(tracks: List<Track>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        val selected = tracks.getOrNull(startIndex) ?: tracks.first()
        viewModelScope.launch {
            trackDao.upsert(TrackEntity.fromModel(selected, lastPlayedAt = System.currentTimeMillis()))
        }
        playbackController.playTracks(tracks, startIndex)
    }

    fun togglePlayPause() = playbackController.togglePlayPause()
    fun skipNext() = playbackController.skipNext()
    fun skipPrevious() = playbackController.skipPrevious()
    fun seekTo(ms: Long) = playbackController.seekTo(ms)
    fun toggleShuffle() = playbackController.toggleShuffle()
    fun cycleRepeatMode() = playbackController.cycleRepeatMode()
    fun setPlaybackSpeed(speed: Float) = playbackController.setPlaybackSpeed(speed)
    fun setSleepTimer(option: SleepTimerOption) {
        playbackController.setSleepTimer(option)
        _statusMessage.value = if (option == SleepTimerOption.OFF) "Sleep timer off" else "Sleep timer: ${option.label}"
    }

    fun playNext(track: Track) {
        playbackController.playNext(track)
        _statusMessage.value = "Playing next: ${track.title}"
    }

    fun addToQueue(track: Track) {
        playbackController.addToQueue(track)
        _statusMessage.value = "Added to queue: ${track.title}"
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        playbackController.moveQueueItem(fromIndex, toIndex)
    }

    fun upgradeTrackQuality(track: Track) {
        if (activeUpgradeJob?.isActive == true && activeUpgradeTrackId == track.id) {
            return
        }
        activeUpgradeJob?.cancel()
        activeUpgradeTrackId = track.id
        activeUpgradeJob = viewModelScope.launch {
            _isUpgradingQuality.value = true
            _statusMessage.value = "Searching lossless sources..."
            try {
                val diagnostic = addonManager.resolveLosslessWithDiagnostics(track)
                if (diagnostic is com.auramusic.core.network.AddonResolutionOutcome.Success) {
                    val lossless = diagnostic.stream
                    val swapped = runCatching {
                        if (currentTrack.value?.id == track.id) {
                            playbackController.hotSwapToDirectStream(track, lossless)
                        } else {
                            playTracks(listOf(track), 0)
                            playbackController.hotSwapToDirectStream(track, lossless)
                        }
                    }
                    if (swapped.isSuccess) {
                        addonManager.reportUpgraded(lossless.codec, lossless.sampleRateHz, lossless.bitDepth)
                        val srLabel = if (lossless.sampleRateHz > 0) "${lossless.sampleRateHz / 1000}kHz" else "Lossless"
                        _statusMessage.value = "Upgraded to ${lossless.codec} ($srLabel)"
                    } else {
                        val reason = swapped.exceptionOrNull()?.message ?: "Could not switch playback to the resolved lossless stream."
                        addonManager.reportUpgradeFailed(track.title, reason)
                        _errorDialogMessage.value = "Playback Failed" to reason
                    }
                } else {
                    when (diagnostic) {
                        is com.auramusic.core.network.AddonResolutionOutcome.NoAddonConfigured -> {
                            _errorDialogMessage.value = "No Addon Configured" to
                                "No lossless streaming source is configured. Add a FLAC/Hi-Res addon endpoint in Settings -> Sources."
                        }
                        is com.auramusic.core.network.AddonResolutionOutcome.AllAddonsDisabled -> {
                            _errorDialogMessage.value = "Addon Disabled" to
                                "All configured lossless addons are currently disabled. Enable an addon in Settings -> Sources."
                        }
                        is com.auramusic.core.network.AddonResolutionOutcome.InvalidEndpoint -> {
                            _errorDialogMessage.value = "Incorrect Endpoint" to
                                "${diagnostic.addonName}: ${diagnostic.reason}"
                        }
                        is com.auramusic.core.network.AddonResolutionOutcome.EndpointUnavailable -> {
                            _errorDialogMessage.value = "Endpoint Unavailable" to
                                "${diagnostic.addonName}: ${diagnostic.reason}"
                        }
                        is com.auramusic.core.network.AddonResolutionOutcome.UnsupportedApi -> {
                            _errorDialogMessage.value = "Unsupported Addon API" to
                                "${diagnostic.addonName} returned HTTP ${diagnostic.httpStatus}. Check that the base URL matches a supported lossless API."
                        }
                        is com.auramusic.core.network.AddonResolutionOutcome.TrackNotFound -> {
                            _errorDialogMessage.value = "Track Not Found" to
                                "${diagnostic.addonName} found no matching recording for \"${diagnostic.query}\"."
                        }
                        is com.auramusic.core.network.AddonResolutionOutcome.LosslessUnavailable -> {
                            _errorDialogMessage.value = "Lossless Stream Unavailable" to
                                "${diagnostic.addonName}: ${diagnostic.reason}"
                        }
                        is com.auramusic.core.network.AddonResolutionOutcome.InvalidStreamUrl -> {
                            _errorDialogMessage.value = "Stream URL Invalid" to
                                "${diagnostic.addonName} returned an unplayable or invalid stream URL."
                        }
                        is com.auramusic.core.network.AddonResolutionOutcome.Success -> Unit
                    }
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (err: Throwable) {
                _errorDialogMessage.value = "Quality Upgrade Failed" to (err.message ?: "Unknown stream resolution error")
            } finally {
                _isUpgradingQuality.value = false
                if (activeUpgradeTrackId == track.id) {
                    activeUpgradeTrackId = null
                }
            }
        }
    }

    fun shareViaSongLink(track: Track) {
        viewModelScope.launch {
            val url = scrobbleAndOdesliManager.resolveSongLink(track)
            if (url != null) {
                _shareUrlEvent.value = track.title to url
            } else {
                _statusMessage.value = "Could not generate Song.link URL"
            }
        }
    }

    fun clearShareEvent() {
        _shareUrlEvent.value = null
    }

    fun translateCurrentLyrics(targetLanguage: String = "English") {
        val current = _currentLyrics.value ?: return
        viewModelScope.launch {
            _statusMessage.value = "Translating lyrics to $targetLanguage..."
            aiHubRepository.translateLyrics(current.lines, targetLanguage)
                .onSuccess { translated ->
                    _currentLyrics.value = current.copy(lines = translated, provider = "${current.provider} • AI Translated")
                }
                .onFailure {
                    _statusMessage.value = it.message ?: "Lyrics translation failed"
                }
        }
    }

    fun toggleLike(track: Track) {
        viewModelScope.launch {
            val updated = !track.isLiked
            val existing = trackDao.getById(track.id)
            if (existing == null) {
                trackDao.upsert(TrackEntity.fromModel(track.copy(isLiked = updated)))
            } else {
                trackDao.setLiked(track.id, updated)
            }
        }
    }

    fun createPlaylist(title: String, initialTrack: Track? = null) {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val id = "user_pl_${System.currentTimeMillis()}"
            val entity = PlaylistEntity(
                id = id,
                title = trimmed,
                description = "Created in Nebula",
                artworkUrl = initialTrack?.artworkUrl,
                source = "USER",
                trackCount = if (initialTrack != null) 1 else 0
            )
            playlistDao.upsertPlaylist(entity)
            if (initialTrack != null) {
                trackDao.upsert(TrackEntity.fromModel(initialTrack))
                playlistDao.upsertPlaylistTracks(listOf(PlaylistTrackCrossRef(id, initialTrack.id, 0)))
            }
            _statusMessage.value = "Created playlist \"$trimmed\""
        }
    }

    fun openPlaylist(playlist: Playlist) {
        _selectedPlaylist.value = playlist
        if (playlist.tracks.isNotEmpty()) {
            _isLoadingPlaylist.value = false
            return
        }
        viewModelScope.launch {
            _isLoadingPlaylist.value = true
            try {
                val isLocalOrSaved = playlist.source == AudioSourceType.LOCAL_FLAC ||
                    savedPlaylists.value.any { it.id == playlist.id }
                val loaded = if (isLocalOrSaved) {
                    playlistDao.observePlaylistTracks(playlist.id)
                        .firstOrNull()
                        .orEmpty()
                        .map { it.toModel() }
                } else {
                    youTubeMusicClient.getPlaylistTracks(
                        browseId = playlist.id,
                        fallbackTitle = playlist.title,
                        fallbackArtworkUrl = playlist.artworkUrl
                    )
                }
                if (_selectedPlaylist.value?.id == playlist.id) {
                    _selectedPlaylist.value = playlist.copy(
                        tracks = loaded,
                        trackCount = loaded.size
                    )
                }
            } finally {
                _isLoadingPlaylist.value = false
            }
        }
    }

    fun closePlaylist() {
        _selectedPlaylist.value = null
        _isLoadingPlaylist.value = false
    }

    fun openArtist(artistName: String) {
        val primary = artistName.split(",", "&", "feat.", "ft.", "•")
            .firstOrNull()
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: artistName.trim()
        if (primary.isBlank()) return

        val cachedTracks = youTubeMusicClient.deduplicateTracks(
            (localTracks.value + _quickPicks.value + _searchResults.value + _infiniteShelves.value.flatMap { it.second })
                .filter { it.artist.contains(primary, ignoreCase = true) }
        )
        val cachedPhoto = _artistPhotos.value[primary] ?: _artistPhotos.value[artistName]

        _selectedArtist.value = ArtistPageData(
            name = primary,
            imageUrl = cachedPhoto,
            topTracks = cachedTracks
        )
        viewModelScope.launch {
            _isLoadingArtist.value = true
            try {
                val details = runCatching { youTubeMusicClient.getArtistDetails(primary) }.getOrNull()
                if (details != null && _selectedArtist.value != null) {
                    _selectedArtist.value = details.copy(
                        imageUrl = details.imageUrl ?: cachedPhoto,
                        topTracks = if (details.topTracks.isNotEmpty()) details.topTracks else cachedTracks
                    )
                }
            } finally {
                _isLoadingArtist.value = false
            }
        }
    }

    fun closeArtist() {
        _selectedArtist.value = null
        _isLoadingArtist.value = false
    }

    fun addTrackToPlaylist(playlistId: String, track: Track) {
        viewModelScope.launch {
            runCatching {
                trackDao.upsert(TrackEntity.fromModel(track))
                val existing = playlistDao.observePlaylistTracks(playlistId).firstOrNull().orEmpty()
                if (existing.none { it.id == track.id }) {
                    playlistDao.upsertPlaylistTracks(
                        listOf(PlaylistTrackCrossRef(playlistId, track.id, existing.size))
                    )
                }
                _selectedPlaylist.value?.let { current ->
                    if (current.id == playlistId && current.tracks.none { it.id == track.id }) {
                        val updated = current.tracks + track
                        _selectedPlaylist.value = current.copy(tracks = updated, trackCount = updated.size)
                    }
                }
                _statusMessage.value = "Added \"${track.title}\" to playlist"
            }.onFailure { err ->
                _errorDialogMessage.value = "Could Not Add to Playlist" to (err.message ?: "Database error while saving track.")
            }
        }
    }

    fun downloadTrack(track: Track) {
        runCatching {
            offlineDownloadManager.enqueueDownload(track)
            _statusMessage.value = "Downloading: ${track.title}"
        }.onFailure { err ->
            _errorDialogMessage.value = "Download Failed" to (err.message ?: "Could not queue offline download.")
        }
    }

    fun scanLocalMusic() {
        viewModelScope.launch {
            val scanned = runCatching { localMusicScanner.scanLocalMusic() }.getOrDefault(emptyList())
            if (scanned.isNotEmpty()) {
                trackDao.upsertAll(scanned.map { TrackEntity.fromModel(it) })
            }
            _statusMessage.value = "Found ${scanned.size} local audio tracks"
        }
    }

    fun addAddon(name: String, description: String, endpointUrl: String, supportsLossless: Boolean) {
        viewModelScope.launch {
            when (val res = addonManager.addAddonWithValidation(endpointUrl, name.ifBlank { null }, supportsLossless)) {
                is com.auramusic.core.network.addons.AddonValidationResult.Valid -> {
                    _statusMessage.value = "Added ${res.manifest.name} (v${res.manifest.version})"
                }
                is com.auramusic.core.network.addons.AddonValidationResult.Invalid -> {
                    _statusMessage.value = "Added addon (${res.reason})"
                }
            }
        }
    }

    fun testAddon(id: String) {
        viewModelScope.launch {
            _statusMessage.value = "Testing addon connection..."
            when (val res = addonManager.testAddon(id)) {
                is com.auramusic.core.network.addons.AddonValidationResult.Valid -> {
                    _statusMessage.value = "${res.manifest.name}: Healthy (v${res.manifest.version})"
                }
                is com.auramusic.core.network.addons.AddonValidationResult.Invalid -> {
                    _errorDialogMessage.value = "Addon Check Failed" to res.reason
                }
            }
        }
    }

    fun moveAddonPriority(fromIndex: Int, toIndex: Int) {
        viewModelScope.launch { addonManager.moveAddonPriority(fromIndex, toIndex) }
    }

    fun toggleAddon(id: String, enabled: Boolean) {
        viewModelScope.launch { addonManager.toggleAddon(id, enabled) }
    }

    fun removeAddon(id: String) {
        viewModelScope.launch { addonManager.removeAddon(id) }
    }

    fun updateAiConfig(transform: (AiHubConfig) -> AiHubConfig) {
        viewModelScope.launch { aiHubRepository.updateConfig(transform) }
    }

    fun updateIntegrations(transform: (IntegrationsConfig) -> IntegrationsConfig) {
        viewModelScope.launch { integrationsRepository.update(transform) }
    }

    fun generateAiRecommendations(prompt: String) {
        viewModelScope.launch {
            _isGeneratingAi.value = true
            val result = aiHubRepository.generateRecommendations(prompt, recentlyPlayed.value)
            result.onSuccess { set ->
                _aiRecommendation.value = set
                if (aiHubConfig.value.smartAutomixEnabled) {
                    soundConfigRepository.setCrossfadeSeconds(set.suggestedCrossfadeSeconds)
                }
                _statusMessage.value = "AI Hub generated ${set.tracks.size} tracks"
            }.onFailure { err ->
                _statusMessage.value = err.message ?: "AI Hub generation failed"
            }
            _isGeneratingAi.value = false
        }
    }

    fun playAiMixWithAutomix(set: AiRecommendationSet) {
        if (set.tracks.isEmpty()) return
        viewModelScope.launch {
            soundConfigRepository.setCrossfadeSeconds(set.suggestedCrossfadeSeconds)
        }
        playTracks(set.tracks, 0)
    }

    fun updateUiCustomization(transform: (UiCustomizationConfig) -> UiCustomizationConfig) {
        viewModelScope.launch { uiCustomizationRepository.update(transform) }
    }

    suspend fun buildSpotifyAuthUri(clientId: String): Uri =
        Uri.parse(spotifySyncManager.buildAuthorizationUrl(clientId))

    fun handleSpotifyCallback(uri: Uri, clientId: String) {
        val code = uri.getQueryParameter("code") ?: return
        viewModelScope.launch {
            val tokenResult = spotifySyncManager.exchangeCodeForToken(clientId, code)
            if (tokenResult.isSuccess) {
                _statusMessage.value = "Spotify connected! Syncing library..."
                syncSpotifyLibrary()
            } else {
                _statusMessage.value = "Spotify login failed"
            }
        }
    }

    fun syncSpotifyLibrary() {
        viewModelScope.launch {
            val result = spotifySyncManager.syncSpotifyLibrary()
            result.onSuccess { synced ->
                _spotifyPlaylists.value = synced.playlists
                _statusMessage.value = "Synced ${synced.savedTracks.size} Spotify tracks & ${synced.playlists.size} playlists"
            }.onFailure {
                _statusMessage.value = "Spotify sync failed: ${it.message}"
            }
        }
    }

    fun saveYoutubeMusicCookie(accountName: String, cookie: String) {
        viewModelScope.launch {
            accountPreferences.setYtmAccount(cookie, accountName.ifBlank { "Google Account" })
            refreshHomeFeed()
            _statusMessage.value = "Google / YouTube Music connected"
        }
    }

    fun disconnectYoutubeMusic() {
        viewModelScope.launch {
            accountPreferences.clearYtmAccount()
            _statusMessage.value = "YouTube Music disconnected"
        }
    }

    fun disconnectSpotify() {
        viewModelScope.launch {
            accountPreferences.clearSpotifyAccount()
            _statusMessage.value = "Spotify disconnected"
        }
    }

    fun setOutputMode(mode: OutputMode) = viewModelScope.launch { soundConfigRepository.setOutputMode(mode) }
    fun setWifiQuality(quality: AudioQuality) = viewModelScope.launch { soundConfigRepository.setWifiQuality(quality) }
    fun setMobileDataQuality(quality: AudioQuality) = viewModelScope.launch { soundConfigRepository.setMobileDataQuality(quality) }
    fun setCrossfadeSeconds(seconds: Float) = viewModelScope.launch { soundConfigRepository.setCrossfadeSeconds(seconds) }
    fun setGaplessPlayback(enabled: Boolean) = viewModelScope.launch { soundConfigRepository.setGaplessPlayback(enabled) }
    fun setSkipSilence(enabled: Boolean) = viewModelScope.launch { soundConfigRepository.setSkipSilence(enabled) }
    fun setLoudnessNormalization(enabled: Boolean) = viewModelScope.launch { soundConfigRepository.setLoudnessNormalization(enabled) }
    fun setEqEnabled(enabled: Boolean) = viewModelScope.launch { soundConfigRepository.setEqEnabled(enabled) }
    fun applyEqPreset(name: String) = viewModelScope.launch { soundConfigRepository.applyEqPreset(name) }
    fun setEqBand(index: Int, mb: Int) = viewModelScope.launch { soundConfigRepository.setEqBand(index, mb) }
    fun setBassBoost(strength: Int) = viewModelScope.launch { soundConfigRepository.setBassBoostStrength(strength) }
    fun setVirtualizer(strength: Int) = viewModelScope.launch { soundConfigRepository.setVirtualizerStrength(strength) }
    fun setPreCacheCount(count: Int) = viewModelScope.launch { soundConfigRepository.setPreCacheUpcomingCount(count) }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }
}
