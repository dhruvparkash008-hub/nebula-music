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
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.rememberCoroutineScope
import com.auramusic.core.ui.motion.DotMatrixRevealContainer
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SnackbarHost
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.auramusic.core.model.BackgroundStyle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import com.auramusic.app.ui.ArtistDetailScreen
import com.auramusic.app.ui.PlaylistDetailScreen
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import com.auramusic.core.ui.glass.BottomFadeScrim
import com.auramusic.core.ui.glass.FloatingBarsTapGuard
import com.auramusic.core.ui.glass.NebulaDockHost
import com.auramusic.core.ui.motion.LocalPlayerDock
import com.auramusic.core.ui.motion.PlayerDock
import com.auramusic.core.ui.motion.PlayerSheetMotion
import com.auramusic.core.ui.motion.PlayerSheetShape
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.widthIn
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.unit.IntOffset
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
import com.auramusic.app.ui.LibraryScreen
import com.auramusic.app.ui.NowPlayingSheet
import com.auramusic.app.ui.ProgressiveTopBlurOverlay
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
import com.auramusic.core.ui.glass.NebulaCollapsedDockRow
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
        pendingSpotifyClientId = savedInstanceState?.getString("pending_spotify_client_id")
        enableEdgeToEdge()
        requestMaxRefreshRate()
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
                            runCatching { startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                        }
                    }
                )
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        pendingSpotifyClientId?.let { outState.putString("pending_spotify_client_id", it) }
    }

    private fun requestMaxRefreshRate() {
        runCatching {
            val activeDisplay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay
            } ?: return
            val bestMode = activeDisplay.supportedModes.maxByOrNull { it.refreshRate } ?: return
            window.attributes = window.attributes.apply {
                preferredDisplayModeId = bestMode.modeId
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuraRootScreen(
    viewModel: AuraViewModel,
    onLaunchSpotifyAuth: (String) -> Unit
) {
    val context = LocalContext.current
    val currentTrack by viewModel.currentTrack.collectAsStateWithLifecycle()
    val queue by viewModel.queue.collectAsStateWithLifecycle()
    val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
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
    val categorizedSearchResults by viewModel.categorizedSearchResults.collectAsStateWithLifecycle()
    val isSearching by viewModel.isSearching.collectAsStateWithLifecycle()
    val lyrics by viewModel.currentLyrics.collectAsStateWithLifecycle()
    val shareUrlEvent by viewModel.shareUrlEvent.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val isUpgradingQuality by viewModel.isUpgradingQuality.collectAsStateWithLifecycle()
    val canvasUrl by viewModel.canvasUrl.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableStateOf(AuraNavTab.HOME) }
    var overlayScreen by remember { mutableStateOf(OverlayScreen.NONE) }
    var isBottomBarCollapsed by remember { mutableStateOf(false) }
    var showNowPlaying by remember { mutableStateOf(false) }
    var trackOptionsTarget by remember { mutableStateOf<Track?>(null) }
    var statsForNerdsTarget by remember { mutableStateOf<Track?>(null) }
    var addToPlaylistTarget by remember { mutableStateOf<Track?>(null) }
    var availableUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }

    LaunchedEffect(Unit) {
        availableUpdate = GitHubUpdateChecker.checkForUpdate(BuildConfig.VERSION_NAME)
    }
    val artistPhotos by viewModel.artistPhotos.collectAsStateWithLifecycle()
    val spotifyPlaylists by viewModel.spotifyPlaylists.collectAsStateWithLifecycle()
    val selectedPlaylist by viewModel.selectedPlaylist.collectAsStateWithLifecycle()
    val isLoadingPlaylist by viewModel.isLoadingPlaylist.collectAsStateWithLifecycle()
    val selectedArtist by viewModel.selectedArtist.collectAsStateWithLifecycle()
    val isLoadingArtist by viewModel.isLoadingArtist.collectAsStateWithLifecycle()
    val isAutomixing by viewModel.isAutomixing.collectAsStateWithLifecycle()
    val automixPhaseLabel by viewModel.automixPhaseLabel.collectAsStateWithLifecycle()
    val errorDialog by viewModel.errorDialogMessage.collectAsStateWithLifecycle()
    val smartFadeEnabled by AuraSettingsDataStore.smartFade(context).collectAsStateWithLifecycle(initialValue = false)
    val hazeState = remember { HazeState() }
    val baseBg = AuraTheme.colors.background
    val appBackdrop = rememberLayerBackdrop {
        drawRect(baseBg)
        drawContent()
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val motionScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val playerSheetMotion = remember(motionScope) {
        PlayerSheetMotion(
            scope = motionScope,
            setShown = { shown -> showNowPlaying = shown }
        )
    }.apply {
        flingVelocity = with(density) { 400.dp.toPx() }
    }
    val playerDock = remember(playerSheetMotion) {
        PlayerDock(sheetOffsetProvider = { if (playerSheetMotion.holding) playerSheetMotion.held else 0f })
    }
    val reduceMotion by AuraSettingsDataStore.reduceAnim(context).collectAsStateWithLifecycle(initialValue = false)

    // System Back navigation
    BackHandler(
        enabled = addToPlaylistTarget != null ||
            statsForNerdsTarget != null ||
            trackOptionsTarget != null ||
            showNowPlaying ||
            selectedPlaylist != null ||
            selectedArtist != null ||
            overlayScreen != OverlayScreen.NONE ||
            selectedTab != AuraNavTab.HOME
    ) {
        when {
            addToPlaylistTarget != null -> addToPlaylistTarget = null
            statsForNerdsTarget != null -> statsForNerdsTarget = null
            trackOptionsTarget != null -> trackOptionsTarget = null
            showNowPlaying -> {
                if (reduceMotion) showNowPlaying = false
                else playerSheetMotion.close { showNowPlaying = false }
            }
            selectedPlaylist != null -> viewModel.closePlaylist()
            selectedArtist != null -> viewModel.closeArtist()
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

    val avatarPhotoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.updateUiCustomization { it.copy(customAvatarUri = uri.toString()) }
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
    val glassVibrancy by AuraSettingsDataStore.glassVibrancy(context).collectAsStateWithLifecycle(initialValue = 1f)
    val glassBlur by AuraSettingsDataStore.glassBlurRadius(context).collectAsStateWithLifecycle(initialValue = 8f)
    val glassLensH by AuraSettingsDataStore.glassLensHeight(context).collectAsStateWithLifecycle(initialValue = 0.5f)
    val glassLensA by AuraSettingsDataStore.glassLensAmount(context).collectAsStateWithLifecycle(initialValue = 0.5f)
    val glassOp by AuraSettingsDataStore.glassOpacity(context).collectAsStateWithLifecycle(initialValue = 0.10f)
    val glassTintInt by AuraSettingsDataStore.glassTintColor(context).collectAsStateWithLifecycle(initialValue = 0)
    val glassTextInt by AuraSettingsDataStore.glassTextColor(context).collectAsStateWithLifecycle(initialValue = 0)
    val glassChrom by AuraSettingsDataStore.glassChromatic(context).collectAsStateWithLifecycle(initialValue = true)
    val glassDepth by AuraSettingsDataStore.glassDepth(context).collectAsStateWithLifecycle(initialValue = true)
    val glassPl by AuraSettingsDataStore.glassPlayer(context).collectAsStateWithLifecycle(initialValue = true)
    val glassMp by AuraSettingsDataStore.glassMiniPlayer(context).collectAsStateWithLifecycle(initialValue = true)
    val glassNb by AuraSettingsDataStore.glassNavBar(context).collectAsStateWithLifecycle(initialValue = true)
    val echoGlassState = remember(
        glassGlobal, glassVibrancy, glassBlur, glassLensH, glassLensA, glassOp,
        glassTintInt, glassTextInt, glassChrom, glassDepth, glassPl, glassMp, glassNb
    ) {
        EchoGlassSettingsState(
            globalEnabled = glassGlobal,
            vibrancy = glassVibrancy,
            blurRadiusDp = glassBlur,
            lensHeight = glassLensH,
            lensAmount = glassLensA,
            surfaceOpacity = glassOp,
            surfaceTintColor = if (glassTintInt != 0) Color(glassTintInt) else Color.Unspecified,
            textColor = if (glassTextInt != 0) Color(glassTextInt) else Color.Unspecified,
            chromaticAberration = glassChrom,
            depthEffect = glassDepth,
            playerEnabled = glassPl,
            miniPlayerEnabled = glassMp,
            navBarEnabled = glassNb,
        )
    }

    CompositionLocalProvider(
        LocalAppBackdrop provides appBackdrop,
        LocalEchoGlassSettings provides echoGlassState,
        LocalPlayerDock provides playerDock.takeIf { !reduceMotion }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(AuraTheme.colors.background)
                .drawWithContent {
                    if (!showNowPlaying || playerDock.openFraction() < 1f) {
                        drawContent()
                    }
                }
        ) {
            val backdropCaptureMod = Modifier
                .fillMaxSize()
                .then(
                    if (echoGlassState.globalEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Modifier.layerBackdrop(appBackdrop)
                    } else {
                        Modifier
                    }
                )
                .then(
                    if (uiConfig.progressiveTopBlur) Modifier.hazeSource(state = hazeState) else Modifier
                )
            val bgBackdrop = rememberLayerBackdrop {
                drawRect(baseBg)
                drawContent()
            }
            Box(modifier = backdropCaptureMod) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (echoGlassState.globalEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                Modifier.layerBackdrop(bgBackdrop)
                            } else {
                                Modifier
                            }
                        )
                ) {
                    when (uiConfig.backgroundStyle) {
                        BackgroundStyle.DARK_GRADIENT -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        androidx.compose.ui.graphics.Brush.verticalGradient(
                                            colors = listOf(
                                                Color(0xFF0E1526),
                                                Color(0xFF0A0E19),
                                                Color(0xFF06070B)
                                            )
                                        )
                                    )
                                    .background(
                                        androidx.compose.ui.graphics.Brush.radialGradient(
                                            colors = listOf(
                                                Color(0xFF1B2B4B).copy(alpha = 0.42f),
                                                Color.Transparent
                                            ),
                                            center = androidx.compose.ui.geometry.Offset(180f, 220f),
                                            radius = 900f
                                        )
                                    )
                            )
                        }
                        BackgroundStyle.NEBULA_GRADIENT -> {
                            ShaderGradientPaisleyBackdrop(
                                useMandala = selectedTab == AuraNavTab.EXPLORE || selectedTab == AuraNavTab.LIBRARY,
                                paused = showNowPlaying || reduceMotion
                            )
                        }
                        BackgroundStyle.STATIC_OBSIDIAN -> Unit
                    }
                }
                CompositionLocalProvider(LocalAppBackdrop provides bgBackdrop) {
                AnimatedContent(
                    targetState = overlayScreen to selectedTab,
                    modifier = Modifier.fillMaxSize(),
                    transitionSpec = {
                        if (targetState.first != OverlayScreen.NONE || initialState.first != OverlayScreen.NONE) {
                            fadeIn(tween(180)) togetherWith fadeOut(tween(180))
                        } else {
                            EnterTransition.None togetherWith ExitTransition.None
                        }
                    },
                    label = "nebulaPageMorph"
                ) { (activeOverlay, activeTab) ->
                    Box(Modifier.fillMaxSize()) {
                        when (activeOverlay) {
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
                    onTestAddon = viewModel::testAddon,
                    onMoveAddonPriority = viewModel::moveAddonPriority,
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
                    onRescanLocal = {
                        val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            Manifest.permission.READ_MEDIA_AUDIO
                        } else {
                            Manifest.permission.READ_EXTERNAL_STORAGE
                        }
                        localAudioPermissionLauncher.launch(arrayOf(perm))
                    },
                    bottomInsetPadding = bottomOverlayPadding
                )

                OverlayScreen.AI_HUB -> AiHubScreen(
                    config = aiHubConfig,
                    recommendation = aiRecommendation,
                    isGenerating = isGeneratingAi,
                    currentTrackId = currentTrack?.id,
                    onBack = { overlayScreen = OverlayScreen.NONE },
                    onUpdateConfig = viewModel::updateAiConfig,
                    onGenerateMix = viewModel::generateAiRecommendations,
                    onPlayMix = viewModel::playAiMixWithAutomix,
                    onPlayTracks = viewModel::playTracks,
                    onToggleLike = viewModel::toggleLike,
                    onTrackMoreClick = { trackOptionsTarget = it },
                    bottomInsetPadding = bottomOverlayPadding
                )

                OverlayScreen.NONE -> when (activeTab) {
                    AuraNavTab.HOME -> HomeScreen(
                        homeFeed = homeFeed,
                        quickPicks = quickPicks,
                        infiniteShelves = infiniteShelves,
                        isLoadingMore = isLoadingMoreHome,
                        recentlyPlayed = recentlyPlayed,
                        downloadedTracks = downloadedTracks,
                        artistPhotos = artistPhotos,
                        accountsState = accountsState,
                        uiConfig = uiConfig,
                        isLoading = isLoadingHome,
                        currentTrackId = currentTrack?.id,
                        onPlayTracks = viewModel::playTracks,
                        onToggleLike = viewModel::toggleLike,
                        onTrackMoreClick = { trackOptionsTarget = it },
                        onRefreshFeed = viewModel::refreshHomeFeed,
                        onLoadMore = viewModel::loadMoreHomeShelves,
                        onPlaylistClick = viewModel::openPlaylist,
                        onOpenSettings = { overlayScreen = OverlayScreen.SETTINGS },
                        onUpdateUiConfig = { newCfg -> viewModel.updateUiCustomization { newCfg } },
                        onPickAvatarPhoto = {
                            avatarPhotoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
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
                        onTrackMoreClick = { trackOptionsTarget = it },
                        bottomInsetPadding = bottomOverlayPadding,
                        categorizedResults = categorizedSearchResults,
                        onArtistClick = viewModel::openArtist,
                        onPlaylistClick = viewModel::openPlaylist,
                        onScrollDirectionChanged = { scrollingDown ->
                            if (uiConfig.collapsibleBottomBar) {
                                isBottomBarCollapsed = scrollingDown
                            }
                        }
                    )

                    AuraNavTab.EXPLORE -> ExploreScreen(
                        charts = exploreCharts,
                        echoBrainEnabled = integrationsConfig.echoBrainEnabled,
                        downloadedTracks = downloadedTracks,
                        currentTrackId = currentTrack?.id,
                        accountsState = accountsState,
                        uiConfig = uiConfig,
                        onPlayTracks = viewModel::playTracks,
                        onToggleLike = viewModel::toggleLike,
                        onTrackMoreClick = { trackOptionsTarget = it },
                        onOpenAiHub = { overlayScreen = OverlayScreen.AI_HUB },
                        onOpenSettings = { overlayScreen = OverlayScreen.SETTINGS },
                        onUpdateUiConfig = { newCfg -> viewModel.updateUiCustomization { newCfg } },
                        onPickAvatarPhoto = {
                            avatarPhotoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onEchoFindClick = {
                            val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(
                                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                )
                                putExtra(RecognizerIntent.EXTRA_PROMPT, "Sing, hum, or speak a song name")
                            }
                            runCatching { echoFindLauncher.launch(speechIntent) }.onFailure {
                                motionScope.launch {
                                    snackbarHostState.showSnackbar("Voice search unavailable on this device")
                                }
                            }
                        },
                        onMoodClick = { mood ->
                            viewModel.updateSearchQuery("$mood music")
                            viewModel.executeSearch("$mood music")
                            selectedTab = AuraNavTab.SEARCH
                        },
                        onPlaylistClick = viewModel::openPlaylist,
                        bottomInsetPadding = bottomOverlayPadding,
                        onScrollDirectionChanged = { scrollingDown ->
                            if (uiConfig.collapsibleBottomBar) {
                                isBottomBarCollapsed = scrollingDown
                            }
                        }
                    )

                    AuraNavTab.LIBRARY -> LibraryScreen(
                        localTracks = localTracks,
                        downloadedTracks = downloadedTracks,
                        likedTracks = likedTracks,
                        playlists = playlists,
                        prebuiltPlaylists = (homeFeed + exploreCharts).distinctBy { it.id },
                        spotifyPlaylists = spotifyPlaylists,
                        accountsState = accountsState,
                        uiConfig = uiConfig,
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
                        onCreatePlaylist = { title -> viewModel.createPlaylist(title) },
                        onUpdateUiConfig = { newCfg -> viewModel.updateUiCustomization { newCfg } },
                        onPickAvatarPhoto = {
                            avatarPhotoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onPlayTracks = viewModel::playTracks,
                        onPlaylistClick = viewModel::openPlaylist,
                        onArtistClick = viewModel::openArtist,
                        onToggleLike = viewModel::toggleLike,
                        onTrackMoreClick = { trackOptionsTarget = it },
                        bottomInsetPadding = bottomOverlayPadding,
                        onScrollDirectionChanged = { scrollingDown ->
                            if (uiConfig.collapsibleBottomBar) {
                                isBottomBarCollapsed = scrollingDown
                            }
                        }
                    )
                }
                        }
                    }
                }
                }
            }

        ProgressiveTopBlurOverlay(
            enabled = uiConfig.progressiveTopBlur && overlayScreen == OverlayScreen.NONE,
            hazeState = hazeState,
            modifier = Modifier.align(Alignment.TopCenter)
        )

        val showCollapsedDock = isBottomBarCollapsed &&
            uiConfig.collapsibleBottomBar &&
            overlayScreen == OverlayScreen.NONE

        if (overlayScreen == OverlayScreen.NONE) {
            BottomFadeScrim(
                hasMiniPlayer = currentTrack != null,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
            FloatingBarsTapGuard(
                height = if (currentTrack != null && !showCollapsedDock) 136.dp else 72.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 440.dp)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            if (overlayScreen == OverlayScreen.NONE) {
                NebulaDockHost(
                    isCollapsed = showCollapsedDock,
                    selectedTab = selectedTab,
                    onSelectTab = {
                        viewModel.closePlaylist()
                        viewModel.closeArtist()
                        selectedTab = it
                        isBottomBarCollapsed = false
                    },
                    onExpandDock = { isBottomBarCollapsed = false },
                    hazeState = hazeState,
                    miniPlayerContent = { mod ->
                        currentTrack?.let { track ->
                            MiniPlayerProgressSlot(
                                track = track,
                                isPlaying = isPlaying,
                                durationMs = durationMs,
                                positionMsFlow = viewModel.positionMs,
                                outputDeviceName = audioInfo.outputDeviceName,
                                hazeState = hazeState,
                                onTogglePlayPause = viewModel::togglePlayPause,
                                onSkipNext = viewModel::skipNext,
                                onSkipPrevious = viewModel::skipPrevious,
                                onExpand = {
                                    if (reduceMotion) showNowPlaying = true else playerSheetMotion.open()
                                },
                                onToggleLike = { viewModel.toggleLike(track) },
                                onSeekTo = viewModel::seekTo,
                                onPullDrag = { dy ->
                                    if (!reduceMotion) playerSheetMotion.drag(dy)
                                },
                                onPullRelease = { vy ->
                                    if (!reduceMotion) {
                                        playerSheetMotion.release(vy) { showNowPlaying = false }
                                    }
                                },
                                modifier = mod
                            )
                        }
                    },
                    track = currentTrack,
                    isPlaying = isPlaying,
                    progress = 0f,
                    onTogglePlayPause = viewModel::togglePlayPause,
                    onSkipNext = viewModel::skipNext,
                    onExpandPlayer = {
                        if (currentTrack != null) {
                            if (reduceMotion) showNowPlaying = true else playerSheetMotion.open()
                        } else {
                            isBottomBarCollapsed = false
                        }
                    }
                )
            } else {
                currentTrack?.let { track ->
                    MiniPlayerProgressSlot(
                        track = track,
                        isPlaying = isPlaying,
                        durationMs = durationMs,
                        positionMsFlow = viewModel.positionMs,
                        outputDeviceName = audioInfo.outputDeviceName,
                        hazeState = hazeState,
                        onTogglePlayPause = viewModel::togglePlayPause,
                        onSkipNext = viewModel::skipNext,
                        onSkipPrevious = viewModel::skipPrevious,
                        onExpand = {
                            if (reduceMotion) showNowPlaying = true else playerSheetMotion.open()
                        },
                        onToggleLike = { viewModel.toggleLike(track) },
                        onSeekTo = viewModel::seekTo,
                        onPullDrag = { dy ->
                            if (!reduceMotion) playerSheetMotion.drag(dy)
                        },
                        onPullRelease = { vy ->
                            if (!reduceMotion) {
                                playerSheetMotion.release(vy) { showNowPlaying = false }
                            }
                        }
                    )
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 48.dp)
        )

        if (showNowPlaying && currentTrack != null) {
            val activeTrack = currentTrack!!
            val modalSheetState = remember {
                SheetState(
                    skipPartiallyExpanded = true,
                    positionalThreshold = { with(density) { 56.dp.toPx() } },
                    velocityThreshold = { with(density) { 125.dp.toPx() } },
                    initialValue = if (playerSheetMotion.holding || !reduceMotion) SheetValue.Expanded else SheetValue.Hidden,
                    confirmValueChange = { newValue ->
                        if (newValue == SheetValue.Hidden && !reduceMotion) {
                            playerSheetMotion.close { showNowPlaying = false }
                            false
                        } else {
                            true
                        }
                    }
                )
            }
            ModalBottomSheet(
                onDismissRequest = {
                    if (reduceMotion) {
                        showNowPlaying = false
                    } else {
                        playerSheetMotion.close { showNowPlaying = false }
                    }
                },
                sheetState = modalSheetState,
                sheetMaxWidth = androidx.compose.ui.unit.Dp.Unspecified,
                shape = PlayerSheetShape,
                containerColor = Color.Transparent,
                scrimColor = if (reduceMotion) androidx.compose.material3.BottomSheetDefaults.ScrimColor else Color.Transparent,
                dragHandle = null,
                contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
                properties = ModalBottomSheetProperties(shouldDismissOnBackPress = reduceMotion)
            ) {
                val sheetView = LocalView.current
                LaunchedEffect(sheetView) {
                    val dialogWindow = (sheetView.parent as? DialogWindowProvider)?.window
                    if (!reduceMotion) {
                        playerSheetMotion.attachWindow(dialogWindow)
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .offset { IntOffset(0, playerSheetMotion.contentOffsetPx()) }
                        .drawBehind {
                            val openFrac = playerDock.openFraction()
                            if (!reduceMotion && openFrac > 0f && !(openFrac >= 1f && playerDock.attached)) {
                                drawRect(Color.Black.copy(alpha = 0.32f * openFrac))
                            }
                        }
                        .onSizeChanged { size ->
                            playerDock.sheetTravel = size.height.toFloat()
                            playerSheetMotion.fullHeightPx = size.height.toFloat().coerceAtLeast(1f)
                            playerSheetMotion.laidOut = true
                        }
                ) {
                    NowPlayingSheet(
                        track = activeTrack,
                        queue = queue,
                        canvasUrl = canvasUrl,
                        isPlaying = isPlaying,
                        positionMsFlow = viewModel.positionMs,
                        durationMs = durationMs,
                        audioInfo = audioInfo,
                        lyrics = lyrics,
                        shuffleEnabled = shuffleEnabled,
                        repeatMode = repeatMode,
                        playbackSpeed = playbackSpeed,
                        sleepTimerOption = sleepTimerOption,
                        isUpgradingQuality = isUpgradingQuality,
                        isAutomixing = isAutomixing,
                        automixPhaseLabel = automixPhaseLabel,
                        smartFadeEnabled = smartFadeEnabled,
                        externalMotion = playerSheetMotion,
                        onDismiss = {
                            if (reduceMotion) {
                                showNowPlaying = false
                            } else {
                                playerSheetMotion.close { showNowPlaying = false }
                            }
                        },
                        onTogglePlayPause = viewModel::togglePlayPause,
                        onSkipNext = viewModel::skipNext,
                        onSkipPrevious = viewModel::skipPrevious,
                        onSeekTo = viewModel::seekTo,
                        onToggleShuffle = viewModel::toggleShuffle,
                        onCycleRepeat = viewModel::cycleRepeatMode,
                        onToggleLike = { viewModel.toggleLike(activeTrack) },
                        onDownload = { viewModel.downloadTrack(activeTrack) },
                        onUpgradeQuality = { viewModel.upgradeTrackQuality(activeTrack) },
                        onPlayQueueTrack = { idx -> viewModel.playTracks(queue, idx) },
                        onMoveQueueItem = viewModel::moveQueueItem,
                        onMoreClick = { trackOptionsTarget = activeTrack },
                        onQueueTrackMoreClick = { qTrack -> trackOptionsTarget = qTrack },
                        onPlayNext = viewModel::playNext,
                        onAddToQueue = viewModel::addToQueue,
                        onShareTrack = viewModel::shareViaSongLink,
                        onAddToPlaylist = { addToPlaylistTarget = it },
                        onArtistClick = { artistName ->
                            if (reduceMotion) showNowPlaying = false
                            else playerSheetMotion.close { showNowPlaying = false }
                            viewModel.openArtist(artistName)
                        },
                        onSpeedChange = viewModel::setPlaybackSpeed,
                        onSleepTimerSelect = viewModel::setSleepTimer,
                        onTranslateLyrics = { viewModel.translateCurrentLyrics() },
                        onShowStatsForNerds = { statsForNerdsTarget = activeTrack }
                    )
                }
            }
        }

        selectedArtist?.let { activeArtist ->
            if (overlayScreen == OverlayScreen.NONE && !showNowPlaying && selectedPlaylist == null) {
                ArtistDetailScreen(
                    artist = activeArtist,
                    isLoading = isLoadingArtist,
                    currentTrackId = currentTrack?.id,
                    onBack = viewModel::closeArtist,
                    onPlayTracks = viewModel::playTracks,
                    onToggleLike = viewModel::toggleLike,
                    onTrackMoreClick = { trackOptionsTarget = it },
                    onAlbumClick = viewModel::openPlaylist,
                    bottomInsetPadding = bottomOverlayPadding,
                )
            }
        }

        selectedPlaylist?.let { activePlaylist ->
            if (overlayScreen == OverlayScreen.NONE && !showNowPlaying) {
                PlaylistDetailScreen(
                    playlist = activePlaylist,
                    isLoading = isLoadingPlaylist,
                    currentTrackId = currentTrack?.id,
                    onBack = viewModel::closePlaylist,
                    onPlayTracks = viewModel::playTracks,
                    onToggleLike = viewModel::toggleLike,
                    onTrackMoreClick = { trackOptionsTarget = it },
                    bottomInsetPadding = bottomOverlayPadding,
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
                onAddToPlaylist = { addToPlaylistTarget = it },
                onShowStatsForNerds = { statsForNerdsTarget = it }
            )
        }

        addToPlaylistTarget?.let { target ->
            var quickPlaylistName by remember { mutableStateOf("") }
            ModalBottomSheet(
                onDismissRequest = { addToPlaylistTarget = null },
                containerColor = AuraTheme.colors.surfaceCard,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "Add to Playlist",
                        style = androidx.compose.material3.MaterialTheme.typography.titleLarge,
                        color = AuraTheme.colors.textPrimary,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = quickPlaylistName,
                            onValueChange = { quickPlaylistName = it },
                            placeholder = { Text("New playlist name") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            enabled = quickPlaylistName.isNotBlank(),
                            onClick = {
                                viewModel.createPlaylist(quickPlaylistName, initialTrack = target)
                                addToPlaylistTarget = null
                            }
                        ) { Text("Create & Add") }
                    }
                    Spacer(Modifier.height(10.dp))
                    if (playlists.isNotEmpty()) {
                        LazyColumn(modifier = Modifier.heightIn(max = 260.dp)) {
                            items(playlists, key = { it.id }) { pl ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            viewModel.addTrackToPlaylist(pl.id, target)
                                            addToPlaylistTarget = null
                                        }
                                        .padding(vertical = 12.dp, horizontal = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(pl.title, color = AuraTheme.colors.textPrimary)
                                    Text("${pl.trackCount}", color = AuraTheme.colors.textSecondary)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
        }

        errorDialog?.let { (errTitle, errDetail) ->
            com.auramusic.core.ui.glass.GlassDialog(
                onDismissRequest = viewModel::clearErrorDialog,
                title = errTitle,
                description = errDetail,
                confirmLabel = "OK",
                onConfirm = viewModel::clearErrorDialog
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

        availableUpdate?.let { update ->
            com.auramusic.core.ui.glass.GlassDialog(
                onDismissRequest = { availableUpdate = null },
                title = "Update Available (v${update.versionName})",
                description = update.releaseNotes.ifBlank { "A new version of Nebula Music is ready to download." }.take(500),
                dismissLabel = "Later",
                confirmLabel = "Update Now",
                onConfirm = {
                    GitHubUpdateChecker.startInAppUpdateDownload(context, update)
                    availableUpdate = null
                }
            )
        }
        }
    }
}

@Composable
private fun MiniPlayerProgressSlot(
    track: Track,
    isPlaying: Boolean,
    durationMs: Long,
    positionMsFlow: kotlinx.coroutines.flow.StateFlow<Long>,
    outputDeviceName: String,
    hazeState: HazeState,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onExpand: () -> Unit,
    onToggleLike: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onPullDrag: (Float) -> Unit = {},
    onPullRelease: (Float) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val livePos by positionMsFlow.collectAsStateWithLifecycle()
    val progress = if (durationMs > 0L) (livePos.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
    FloatingMiniPlayer(
        track = track,
        isPlaying = isPlaying,
        progress = progress,
        hazeState = hazeState,
        onTogglePlayPause = onTogglePlayPause,
        onSkipNext = onSkipNext,
        onExpand = onExpand,
        isCollapsed = false,
        onSkipPrevious = onSkipPrevious,
        onToggleLike = onToggleLike,
        onSeekTo = onSeekTo,
        onPullDrag = onPullDrag,
        onPullRelease = onPullRelease,
        modifier = modifier.padding(bottom = 10.dp)
    )
}
