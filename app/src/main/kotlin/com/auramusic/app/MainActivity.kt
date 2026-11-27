package com.auramusic.app

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.auramusic.app.ui.AiHubScreen
import com.auramusic.app.ui.ExploreScreen
import com.auramusic.app.ui.HomeScreen
import com.auramusic.app.ui.NowPlayingSheet
import com.auramusic.app.ui.ProfileScreen
import com.auramusic.app.ui.SearchScreen
import com.auramusic.app.ui.SettingsScreen
import com.auramusic.app.ui.StatsForNerdsSheet
import com.auramusic.app.ui.TrackOptionsSheet
import com.auramusic.core.model.Track
import com.auramusic.core.ui.backdrop.backdrops.layerBackdrop
import com.auramusic.core.ui.backdrop.backdrops.rememberLayerBackdrop
import com.auramusic.core.ui.components.FloatingMiniPlayer
import com.auramusic.core.ui.glass.AuraNavTab
import com.auramusic.core.ui.glass.EchoGlassSettingsState
import com.auramusic.core.ui.glass.FloatingGlassBottomBar
import com.auramusic.core.ui.glass.LocalAppBackdrop
import com.auramusic.core.ui.glass.LocalEchoGlassSettings
import com.auramusic.core.ui.motion.ShaderGradientPaisleyBackdrop
import com.auramusic.core.ui.theme.AuraTheme
import dagger.hilt.android.AndroidEntryPoint
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.launch

private enum class OverlayScreen {
    NONE,
    SETTINGS,
    AI_HUB
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val viewModel: AuraViewModel by viewModels()
    private var pendingSpotifyClientId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntent(intent)

        setContent {
            val uiConfig by viewModel.uiCustomization.collectAsStateWithLifecycle()
            AuraTheme(customization = uiConfig) {
                AuraRootScreen(
                    viewModel = viewModel,
                    onLaunchSpotifyAuth = { clientId ->
                        pendingSpotifyClientId = clientId
                        lifecycleScope.launch {
                            val uri = viewModel.buildSpotifyAuthUri(clientId)
                            startActivity(Intent(Intent.ACTION_VIEW, uri))
                        }
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "auramusic" && data.host == "callback") {
            val clientId = pendingSpotifyClientId ?: return
            viewModel.handleSpotifyCallback(data, clientId)
        }
    }
}

@Composable
private fun AuraRootScreen(
    viewModel: AuraViewModel,
    onLaunchSpotifyAuth: (String) -> Unit
) {
    val context = LocalContext.current
    val currentTrack by viewModel.currentTrack.collectAsStateWithLifecycle()
    val queue by viewModel.queue.collectAsStateWithLifecycle()
    val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
    val positionMs by viewModel.positionMs.collectAsStateWithLifecycle()
    val durationMs by viewModel.durationMs.collectAsStateWithLifecycle()
    val audioInfo by viewModel.audioInfo.collectAsStateWithLifecycle()
    val shuffleEnabled by viewModel.shuffleEnabled.collectAsStateWithLifecycle()
    val repeatMode by viewModel.repeatMode.collectAsStateWithLifecycle()
    val playbackSpeed by viewModel.playbackSpeed.collectAsStateWithLifecycle()
    val sleepTimerOption by viewModel.sleepTimerOption.collectAsStateWithLifecycle()
    val soundConfig by viewModel.soundConfig.collectAsStateWithLifecycle()
    val uiConfig by viewModel.uiCustomization.collectAsStateWithLifecycle()
    val integrationsConfig by viewModel.integrationsConfig.collectAsStateWithLifecycle()
    val addons by viewModel.addons.collectAsStateWithLifecycle()
    val aiHubConfig by viewModel.aiHubConfig.collectAsStateWithLifecycle()
    val aiRecommendation by viewModel.aiRecommendation.collectAsStateWithLifecycle()
    val isGeneratingAi by viewModel.isGeneratingAi.collectAsStateWithLifecycle()
    val accountsState by viewModel.accountsState.collectAsStateWithLifecycle()
    val homeFeed by viewModel.homeFeed.collectAsStateWithLifecycle()
    val exploreCharts by viewModel.exploreCharts.collectAsStateWithLifecycle()
    val quickPicks by viewModel.quickPicks.collectAsStateWithLifecycle()
    val infiniteShelves by viewModel.infiniteShelves.collectAsStateWithLifecycle()
    val isLoadingMoreHome by viewModel.isLoadingMoreHome.collectAsStateWithLifecycle()
    val isLoadingHome by viewModel.isLoadingHome.collectAsStateWithLifecycle()
    val recentlyPlayed by viewModel.recentlyPlayed.collectAsStateWithLifecycle()
    val listeningStats by viewModel.listeningStats.collectAsStateWithLifecycle()
    val localTracks by viewModel.localTracks.collectAsStateWithLifecycle()
    val likedTracks by viewModel.likedTracks.collectAsStateWithLifecycle()
    val downloadedTracks by viewModel.downloadedTracks.collectAsStateWithLifecycle()
    val playlists by viewModel.savedPlaylists.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val isSearching by viewModel.isSearching.collectAsStateWithLifecycle()
    val lyrics by viewModel.currentLyrics.collectAsStateWithLifecycle()
    val shareUrlEvent by viewModel.shareUrlEvent.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val isUpgradingQuality by viewModel.isUpgradingQuality.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableStateOf(AuraNavTab.HOME) }
    var overlayScreen by remember { mutableStateOf(OverlayScreen.NONE) }
    var isBottomBarCollapsed by remember { mutableStateOf(false) }
    var showNowPlaying by remember { mutableStateOf(false) }
    var trackOptionsTarget by remember { mutableStateOf<Track?>(null) }
    var statsForNerdsTarget by remember { mutableStateOf<Track?>(null) }
    val hazeState = remember { HazeState() }
    val appBackdrop = rememberLayerBackdrop()
    val snackbarHostState = remember { SnackbarHostState() }

    // System Back navigation
    BackHandler(
        enabled = statsForNerdsTarget != null ||
            trackOptionsTarget != null ||
            showNowPlaying ||
            overlayScreen != OverlayScreen.NONE ||
            selectedTab != AuraNavTab.HOME
    ) {
        when {
            statsForNerdsTarget != null -> statsForNerdsTarget = null
            trackOptionsTarget != null -> trackOptionsTarget = null
            showNowPlaying -> showNowPlaying = false
            overlayScreen != OverlayScreen.NONE -> overlayScreen = OverlayScreen.NONE
            selectedTab != AuraNavTab.HOME -> {
                selectedTab = AuraNavTab.HOME
                isBottomBarCollapsed = false
            }
        }
    }

    val localAudioPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val audioGranted = results[Manifest.permission.READ_MEDIA_AUDIO] == true ||
            results[Manifest.permission.READ_EXTERNAL_STORAGE] == true
        if (audioGranted) {
            viewModel.scanLocalMusic()
        }
    }

    val echoFindLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val spoken = result.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
        if (!spoken.isNullOrBlank()) {
            viewModel.updateSearchQuery(spoken)
            viewModel.executeSearch(spoken)
            selectedTab = AuraNavTab.SEARCH
        }
    }

    LaunchedEffect(shareUrlEvent) {
        shareUrlEvent?.let { (title, url) ->
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(Intent.EXTRA_TEXT, "$title\n$url")
            }
            context.startActivity(Intent.createChooser(sendIntent, "Share via Song.link"))
            viewModel.clearShareEvent()
        }
    }

    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusMessage()
        }
    }

    LaunchedEffect(selectedTab, overlayScreen) {
        isBottomBarCollapsed = false
    }

    val bottomOverlayPadding = PaddingValues(bottom = if (currentTrack != null) 156.dp else 88.dp)

    val glassGlobal by AuraSettingsDataStore.liquidGlass(context).collectAsStateWithLifecycle(initialValue = true)
    val glassBlur by AuraSettingsDataStore.glassBlurRadius(context).collectAsStateWithLifecycle(initialValue = 12f)
    val glassLensH by AuraSettingsDataStore.glassLensHeight(context).collectAsStateWithLifecycle(initialValue = 0.5f)
    val glassLensA by AuraSettingsDataStore.glassLensAmount(context).collectAsStateWithLifecycle(initialValue = 0.5f)
    val glassOp by AuraSettingsDataStore.glassOpacity(context).collectAsStateWithLifecycle(initialValue = 0.34f)
    val glassChrom by AuraSettingsDataStore.glassChromatic(context).collectAsStateWithLifecycle(initialValue = true)
    val glassDep by AuraSettingsDataStore.glassDepth(context).collectAsStateWithLifecycle(initialValue = true)
    val glassPl by AuraSettingsDataStore.glassPlayer(context).collectAsStateWithLifecycle(initialValue = true)
    val glassMp by AuraSettingsDataStore.glassMiniPlayer(context).collectAsStateWithLifecycle(initialValue = true)
    val glassNb by AuraSettingsDataStore.glassNavBar(context).collectAsStateWithLifecycle(initialValue = true)
    val echoGlassState = remember(glassGlobal, glassBlur, glassLensH, glassLensA, glassOp, glassChrom, glassDep, glassPl, glassMp, glassNb) {
        EchoGlassSettingsState(
            globalEnabled = glassGlobal,
            blurRadiusDp = glassBlur,
            lensHeight = glassLensH,
            lensAmount = glassLensA,
            surfaceOpacity = glassOp,
            chromaticAberration = glassChrom,
            depthEffect = glassDep,
            playerEnabled = glassPl,
            miniPlayerEnabled = glassMp,
            navBarEnabled = glassNb,
        )
    }

    CompositionLocalProvider(
        LocalAppBackdrop provides appBackdrop,
        LocalEchoGlassSettings provides echoGlassState
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(AuraTheme.colors.background)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(appBackdrop)
                    .hazeSource(state = hazeState)
            ) {
                ShaderGradientPaisleyBackdrop(
                    useMandala = selectedTab == AuraNavTab.EXPLORE || selectedTab == AuraNavTab.PROFILE
                )
                when (overlayScreen) {
                OverlayScreen.SETTINGS -> SettingsScreen(
                    soundConfig = soundConfig,
                    uiConfig = uiConfig,
                    integrationsConfig = integrationsConfig,
                    addons = addons,
                    accountsState = accountsState,
                    onBack = { overlayScreen = OverlayScreen.NONE },
                    onUpdateUiConfig = viewModel::updateUiCustomization,
                    onUpdateIntegrations = viewModel::updateIntegrations,
                    onAddAddon = viewModel::addAddon,
                    onToggleAddon = viewModel::toggleAddon,
                    onRemoveAddon = viewModel::removeAddon,
                    onOutputModeChange = viewModel::setOutputMode,
                    onWifiQualityChange = viewModel::setWifiQuality,
                    onMobileDataQualityChange = viewModel::setMobileDataQuality,
                    onCrossfadeChange = viewModel::setCrossfadeSeconds,
                    onGaplessChange = viewModel::setGaplessPlayback,
                    onSkipSilenceChange = viewModel::setSkipSilence,
                    onLoudnessChange = viewModel::setLoudnessNormalization,
                    onEqEnabledChange = viewModel::setEqEnabled,
                    onEqPresetSelect = viewModel::applyEqPreset,
                    onEqBandChange = viewModel::setEqBand,
                    onBassBoostChange = viewModel::setBassBoost,
                    onVirtualizerChange = viewModel::setVirtualizer,
                    onPreCacheCountChange = viewModel::setPreCacheCount,
                    onConnectYoutubeMusic = viewModel::saveYoutubeMusicCookie,
                    onDisconnectYoutubeMusic = viewModel::disconnectYoutubeMusic,
                    onConnectSpotify = onLaunchSpotifyAuth,
                    onSyncSpotify = viewModel::syncSpotifyLibrary,
                    onDisconnectSpotify = viewModel::disconnectSpotify,
                    bottomInsetPadding = bottomOverlayPadding
                )

                OverlayScreen.AI_HUB -> AiHubScreen(
                    config = aiHubConfig,
                    recommendation = aiRecommendation,
                    isGenerating = isGeneratingAi,
                    currentTrackId = currentTrack?.id,
                    hazeState = hazeState,
                    onBack = { overlayScreen = OverlayScreen.NONE },
                    onUpdateConfig = viewModel::updateAiConfig,
                    onGenerateMix = viewModel::generateAiRecommendations,
                    onPlayMix = viewModel::playAiMixWithAutomix,
                    onPlayTracks = viewModel::playTracks,
                    onToggleLike = viewModel::toggleLike,
                    onTrackMoreClick = { trackOptionsTarget = it },
                    bottomInsetPadding = bottomOverlayPadding
                )

                OverlayScreen.NONE -> when (selectedTab) {
                    AuraNavTab.HOME -> HomeScreen(
                        homeFeed = homeFeed,
                        quickPicks = quickPicks,
                        infiniteShelves = infiniteShelves,
                        isLoadingMore = isLoadingMoreHome,
                        recentlyPlayed = recentlyPlayed,
                        aiRecommendation = aiRecommendation,
                        isLoading = isLoadingHome,
                        currentTrackId = currentTrack?.id,
                        onPlayTracks = viewModel::playTracks,
                        onToggleLike = viewModel::toggleLike,
                        onTrackMoreClick = { trackOptionsTarget = it },
                        onRefreshFeed = viewModel::refreshHomeFeed,
                        onLoadMore = viewModel::loadMoreHomeShelves,
                        onPlaylistClick = { playlist ->
                            if (playlist.tracks.isNotEmpty()) {
                                viewModel.playTracks(playlist.tracks, 0)
                            }
                        },
                        onOpenAiHub = { overlayScreen = OverlayScreen.AI_HUB },
                        onOpenSettings = { overlayScreen = OverlayScreen.SETTINGS },
                        onScrollDirectionChanged = { scrollingDown ->
                            if (uiConfig.collapsibleBottomBar) {
                                isBottomBarCollapsed = scrollingDown
                            }
                        },
                        bottomInsetPadding = bottomOverlayPadding
                    )

                    AuraNavTab.SEARCH -> SearchScreen(
                        query = searchQuery,
                        results = searchResults,
                        isSearching = isSearching,
                        currentTrackId = currentTrack?.id,
                        onQueryChange = viewModel::updateSearchQuery,
                        onSearch = { viewModel.executeSearch() },
                        onPlayTracks = viewModel::playTracks,
                        onToggleLike = viewModel::toggleLike,
                        onDownloadTrack = viewModel::downloadTrack,
                        onTrackMoreClick = { trackOptionsTarget = it },
                        bottomInsetPadding = bottomOverlayPadding
                    )

                    AuraNavTab.EXPLORE -> ExploreScreen(
                        charts = exploreCharts,
                        echoBrainEnabled = integrationsConfig.echoBrainEnabled,
                        onOpenAiHub = { overlayScreen = OverlayScreen.AI_HUB },
                        onEchoFindClick = {
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(
                                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                )
                                putExtra(RecognizerIntent.EXTRA_PROMPT, "Sing, hum, or speak a song name")
                            }
                            runCatching { echoFindLauncher.launch(intent) }
                        },
                        onMoodClick = { mood ->
                            viewModel.updateSearchQuery("$mood music")
                            viewModel.executeSearch("$mood music")
                            selectedTab = AuraNavTab.SEARCH
                        },
                        onPlaylistClick = { playlist ->
                            if (playlist.tracks.isNotEmpty()) {
                                viewModel.playTracks(playlist.tracks, 0)
                            }
                        },
                        bottomInsetPadding = bottomOverlayPadding
                    )

                    AuraNavTab.PROFILE -> ProfileScreen(
                        accountsState = accountsState,
                        stats = listeningStats,
                        playlists = playlists,
                        downloadedTracks = downloadedTracks,
                        likedTracks = likedTracks,
                        localTracks = localTracks,
                        recentlyPlayed = recentlyPlayed,
                        currentTrackId = currentTrack?.id,
                        onScanLocal = {
                            val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                Manifest.permission.READ_MEDIA_AUDIO
                            } else {
                                Manifest.permission.READ_EXTERNAL_STORAGE
                            }
                            localAudioPermissionLauncher.launch(arrayOf(perm))
                        },
                        onOpenSettings = { overlayScreen = OverlayScreen.SETTINGS },
                        onPlayTracks = viewModel::playTracks,
                        onToggleLike = viewModel::toggleLike,
                        onTrackMoreClick = { trackOptionsTarget = it },
                        bottomInsetPadding = bottomOverlayPadding
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            currentTrack?.let { track ->
                val progress = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
                FloatingMiniPlayer(
                    track = track,
                    isPlaying = isPlaying,
                    progress = progress,
                    hazeState = hazeState,
                    onTogglePlayPause = viewModel::togglePlayPause,
                    onSkipNext = viewModel::skipNext,
                    onExpand = { showNowPlaying = true },
                    isCollapsed = isBottomBarCollapsed && uiConfig.collapsibleBottomBar,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    outputDeviceName = audioInfo.outputDeviceName,
                    onSkipPrevious = viewModel::skipPrevious,
                    onToggleLike = { viewModel.toggleLike(track) },
                    onSeekTo = viewModel::seekTo,
                    modifier = Modifier.padding(bottom = 10.dp)
                )
            }

            if (overlayScreen == OverlayScreen.NONE) {
                FloatingGlassBottomBar(
                    selectedTab = selectedTab,
                    onSelectTab = {
                        selectedTab = it
                        isBottomBarCollapsed = false
                    },
                    hazeState = hazeState,
                    isCollapsed = isBottomBarCollapsed && uiConfig.collapsibleBottomBar,
                    onExpandClick = { isBottomBarCollapsed = false }
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 48.dp)
        )

        AnimatedVisibility(
            visible = showNowPlaying && currentTrack != null,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it })
        ) {
            currentTrack?.let { track ->
                NowPlayingSheet(
                    track = track,
                    queue = queue,
                    isPlaying = isPlaying,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    audioInfo = audioInfo,
                    lyrics = lyrics,
                    shuffleEnabled = shuffleEnabled,
                    repeatMode = repeatMode,
                    playbackSpeed = playbackSpeed,
                    sleepTimerOption = sleepTimerOption,
                    isUpgradingQuality = isUpgradingQuality,
                    onDismiss = { showNowPlaying = false },
                    onTogglePlayPause = viewModel::togglePlayPause,
                    onSkipNext = viewModel::skipNext,
                    onSkipPrevious = viewModel::skipPrevious,
                    onSeekTo = viewModel::seekTo,
                    onToggleShuffle = viewModel::toggleShuffle,
                    onCycleRepeat = viewModel::cycleRepeatMode,
                    onToggleLike = { viewModel.toggleLike(track) },
                    onDownload = { viewModel.downloadTrack(track) },
                    onUpgradeQuality = { viewModel.upgradeTrackQuality(track) },
                    onPlayQueueTrack = { idx -> viewModel.playTracks(queue, idx) },
                    onMoreClick = { trackOptionsTarget = track },
                    onSpeedChange = viewModel::setPlaybackSpeed,
                    onSleepTimerSelect = viewModel::setSleepTimer,
                    onTranslateLyrics = { viewModel.translateCurrentLyrics() },
                    onShowStatsForNerds = { statsForNerdsTarget = track }
                )
            }
        }

        trackOptionsTarget?.let { track ->
            TrackOptionsSheet(
                track = track,
                onDismiss = { trackOptionsTarget = null },
                onPlayNext = viewModel::playNext,
                onAddToQueue = viewModel::addToQueue,
                onUpgradeQuality = viewModel::upgradeTrackQuality,
                onDownload = viewModel::downloadTrack,
                onToggleLike = viewModel::toggleLike,
                onShareSongLink = viewModel::shareViaSongLink,
                onShowStatsForNerds = { statsForNerdsTarget = it }
            )
        }

        statsForNerdsTarget?.let { track ->
            StatsForNerdsSheet(
                track = track,
                audioInfo = audioInfo,
                playbackSpeed = playbackSpeed,
                onDismiss = { statsForNerdsTarget = null }
            )
        }
        }
    }
}
