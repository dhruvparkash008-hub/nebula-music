package com.auramusic.app.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HeartBroken
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.auramusic.app.AuraSettingsDataStore
import com.auramusic.core.model.LyricsResult
import com.auramusic.core.model.PlaybackAudioInfo
import com.auramusic.core.model.SleepTimerOption
import com.auramusic.core.model.Track
import com.auramusic.core.ui.backdrop.backdrops.layerBackdrop
import com.auramusic.core.ui.components.AuraArtwork
import com.auramusic.core.ui.components.TrackRow
import com.auramusic.core.ui.glass.GlassComponent
import com.auramusic.core.ui.glass.LocalEchoGlassSettings
import com.auramusic.core.ui.glass.echoLiquidGlass
import com.auramusic.core.ui.lyrics.AppleLyricsView
import com.auramusic.core.ui.lyrics.WordSyncedLyricsPreviewLine
import com.auramusic.core.ui.motion.AudioQualityBadge
import com.auramusic.core.ui.motion.AuraCanvasArtwork
import com.auramusic.core.ui.motion.LocalPlayerDock
import com.auramusic.core.ui.motion.MeshGradientBackground
import com.auramusic.core.ui.motion.PlayerSheetMotion
import com.auramusic.core.ui.motion.springPressScale
import com.auramusic.core.ui.reactbits.ElasticScrubber
import com.auramusic.core.ui.theme.AuraTheme
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

private enum class PlayerPanelMode { ARTWORK, LYRICS, QUEUE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingSheet(
    track: Track,
    queue: List<Track> = emptyList(),
    canvasUrl: String? = null,
    isPlaying: Boolean,
    positionMsFlow: StateFlow<Long>,
    durationMs: Long,
    audioInfo: PlaybackAudioInfo,
    lyrics: LyricsResult?,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    playbackSpeed: Float = 1.0f,
    sleepTimerOption: SleepTimerOption = SleepTimerOption.OFF,
    isUpgradingQuality: Boolean = false,
    isAutomixing: Boolean = false,
    automixPhaseLabel: String? = null,
    smartFadeEnabled: Boolean = false,
    externalMotion: PlayerSheetMotion? = null,
    onDismiss: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleLike: () -> Unit,
    onDownload: () -> Unit,
    onUpgradeQuality: () -> Unit = {},
    onPlayQueueTrack: (Int) -> Unit = {},
    onMoveQueueItem: (Int, Int) -> Unit = { _, _ -> },
    onQueueTrackMoreClick: (Track) -> Unit = {},
    onPlayNext: (Track) -> Unit = {},
    onAddToQueue: (Track) -> Unit = {},
    onShareTrack: (Track) -> Unit = {},
    onAddToPlaylist: (Track) -> Unit = {},
    onMoreClick: () -> Unit = {},
    onSpeedChange: (Float) -> Unit = {},
    onSleepTimerSelect: (SleepTimerOption) -> Unit = {},
    onTranslateLyrics: () -> Unit = {},
    onShowStatsForNerds: () -> Unit = {},
    onArtistClick: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    BackHandler { onDismiss() }
    var panelMode by remember { mutableStateOf(PlayerPanelMode.ARTWORK) }
    var lyricsFullscreen by remember(panelMode) { mutableStateOf(false) }
    var lyricsTouchTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(panelMode, lyricsTouchTick) {
        if (panelMode == PlayerPanelMode.LYRICS && !lyricsFullscreen) {
            delay(6000L)
            if (panelMode == PlayerPanelMode.LYRICS) {
                lyricsFullscreen = true
            }
        }
    }
    var showPlayerOptionsMenu by remember { mutableStateOf(false) }
    var showAudioOutputSheet by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }

    val hideVolumeBar by AuraSettingsDataStore.hideVolumeBar(context).collectAsStateWithLifecycle(initialValue = false)
    val animatedCanvas by AuraSettingsDataStore.animatedCanvas(context).collectAsStateWithLifecycle(initialValue = true)
    val showNerdStats by AuraSettingsDataStore.nerdStats(context).collectAsStateWithLifecycle(initialValue = false)
    val fullBleed by AuraSettingsDataStore.fullBleed(context).collectAsStateWithLifecycle(initialValue = true)
    val reduceMotion by AuraSettingsDataStore.reduceAnim(context).collectAsStateWithLifecycle(initialValue = false)
    val kenBurnsModifier = rememberKenBurnsArtworkModifier(
        active = animatedCanvas && canvasUrl.isNullOrBlank() && isPlaying && !reduceMotion
    )

    val hazeState = remember { HazeState() }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val sheetMotion = externalMotion ?: remember(scope) { PlayerSheetMotion(scope) }
    val playerDock = LocalPlayerDock.current
    val echoGlass = LocalEchoGlassSettings.current
    val usePlayerGlass = echoGlass.isEnabledFor(GlassComponent.PLAYER)

    DisposableEffect(playerDock) {
        playerDock?.attached = true
        onDispose { playerDock?.attached = false }
    }

    var sleeveRectInWindow by remember { mutableStateOf<Rect?>(null) }

    // BitChord 420ms FastOutSlowInEasing queue/lyrics collapse progress (read in graphicsLayer only)
    val collapseProgressState = animateFloatAsState(
        targetValue = if (panelMode == PlayerPanelMode.ARTWORK) 0f else 1f,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "PlayerPanelCollapse"
    )
    // BitChord horizontal swipe skip settle
    val swipeSettle = remember { Animatable(0f) }
    val swipeThresholdPx = with(density) { 72.dp.toPx() }

    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }
    val maxVolume = remember(audioManager) {
        audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 15
    }
    var volumeLevel by remember {
        mutableFloatStateOf(
            (audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 8).toFloat() / maxVolume
        )
    }

    DisposableEffect(context, audioManager, maxVolume) {
        val currentVol = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC)
        if (currentVol != null) {
            volumeLevel = (currentVol.toFloat() / maxVolume).coerceIn(0f, 1f)
        }
        val volumeReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action == "android.media.VOLUME_CHANGED_ACTION") {
                    val streamVol = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: return
                    volumeLevel = (streamVol.toFloat() / maxVolume).coerceIn(0f, 1f)
                }
            }
        }
        ContextCompat.registerReceiver(
            context,
            volumeReceiver,
            IntentFilter("android.media.VOLUME_CHANGED_ACTION"),
            ContextCompat.RECEIVER_EXPORTED
        )
        onDispose {
            runCatching { context.unregisterReceiver(volumeReceiver) }
        }
    }

    LaunchedEffect(Unit) {
        if (externalMotion == null) sheetMotion.open()
    }

    // Only shrink to 0.86f on pause when in rounded-card mode (!fullBleed); full-bleed stays 1f
    val portraitArtScaleState = animateFloatAsState(
        targetValue = if (isPlaying || fullBleed) 1f else 0.86f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow),
        label = "portraitArtworkScale"
    )
    val landscapeArtScaleState = animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.88f,
        animationSpec = tween(durationMillis = 500, easing = CubicBezierEasing(0.215f, 0.61f, 0.355f, 1f)),
        label = "landscapeArtworkScale"
    )
    val haptics = LocalHapticFeedback.current

    // 16-stop smootherStep (6t^5 - 15t^4 + 10t^3) alpha feathering over bottom 42% of hero artwork
    val heroFeatherStops = remember {
        Array(16) { i ->
            val t = i / 15f
            val smootherStep = t * t * t * (t * (t * 6f - 15f) + 10f)
            (0.58f + 0.42f * t) to Color.Black.copy(alpha = 1f - smootherStep)
        }
    }

    // 8-stop top status-bar scrim so status icons & "Playing from Queue" remain crisp over bright covers
    val topScrimStops = remember {
        Array(8) { i ->
            val t = i / 7f
            val alpha = 0.42f * (1f - t) * (1f - t)
            t to Color.Black.copy(alpha = alpha)
        }
    }

    val sheetDismissDragModifier = Modifier.pointerInput(sheetMotion, onDismiss) {
        val velocityTracker = VelocityTracker()
        detectVerticalDragGestures(
            onDragEnd = {
                val velocityY = velocityTracker.calculateVelocity().y
                velocityTracker.resetTracking()
                sheetMotion.release(velocityY, onClosed = onDismiss)
            },
            onDragCancel = {
                velocityTracker.resetTracking()
                sheetMotion.open()
            },
            onVerticalDrag = { change, dragAmount ->
                change.consume()
                velocityTracker.addPosition(change.uptimeMillis, change.position)
                sheetMotion.drag(dragAmount)
            }
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (externalMotion == null) {
                    Modifier
                        .onSizeChanged { sheetMotion.fullHeightPx = it.height.toFloat().coerceAtLeast(800f) }
                        .graphicsLayer { translationY = if (sheetMotion.holding) sheetMotion.held else 0f }
                } else {
                    Modifier
                }
            )
            .graphicsLayer {
                val dockT = playerDock?.openFraction() ?: 1f
                val docking = playerDock != null && dockT < 0.999f
                // BitChord DOCK_FADE_LEAD = 0.15f: non-artwork player UI fades out slightly before sleeve lands
                val dockFade = if (docking) ((dockT - 0.15f) / 0.85f).coerceIn(0f, 1f) else 1f
                alpha = dockFade.coerceAtLeast(if (docking) 1f / 255f else 1f)
            }
    ) {
        val playerBackdrop = com.auramusic.core.ui.backdrop.backdrops.rememberLayerBackdrop {
            drawRect(Color(0xFF0A0D16))
            drawContent()
        }
        // 1. Dynamic artwork mesh backdrop (pauses cleanly when overlays are open)
        MeshGradientBackground(
            artworkUrl = track.artworkUrl,
            paused = showPlayerOptionsMenu || showAudioOutputSheet || showSleepDialog,
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (echoGlass.globalEnabled && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                        Modifier.layerBackdrop(playerBackdrop)
                    } else {
                        Modifier
                    }
                )
                .hazeSource(state = hazeState)
        )

        // 2. Responsive Layout (Portrait 1-column vs Landscape/Tablet 2-column)
        androidx.compose.runtime.CompositionLocalProvider(
            com.auramusic.core.ui.glass.LocalAppBackdrop provides playerBackdrop
        ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isExpandedLayout = maxWidth >= 600.dp

            // Full-bleed (or rounded-card) portrait hero artwork in ARTWORK mode
            AnimatedVisibility(
                visible = !isExpandedLayout && panelMode == PlayerPanelMode.ARTWORK,
                enter = fadeIn(tween(420, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(420, easing = FastOutSlowInEasing)),
                modifier = Modifier.fillMaxSize()
            ) {
                val heroRequest = remember(track.artworkUrl, context) {
                    ImageRequest.Builder(context)
                        .data(track.artworkUrl)
                        .size(1080)
                        .crossfade(280)
                        .build()
                }
                Box(modifier = Modifier.fillMaxSize()) {
                    // Un-transformed outer slot holds onGloballyPositioned so open rect never chases translationY
                    val outerSlotModifier = if (fullBleed) {
                        Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(0.54f)
                            .align(Alignment.TopCenter)
                    } else {
                        Modifier
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .padding(top = 64.dp, start = 30.dp, end = 30.dp)
                            .widthIn(max = 500.dp)
                            .fillMaxWidth()
                            .aspectRatio(1f)
                    }
                    Box(
                        modifier = outerSlotModifier
                            .onGloballyPositioned { coords ->
                                val pos = coords.positionInWindow()
                                sleeveRectInWindow = Rect(
                                    pos.x,
                                    pos.y,
                                    pos.x + coords.size.width,
                                    pos.y + coords.size.height
                                )
                            }
                            .then(sheetDismissDragModifier)
                    ) {
                        val innerModifier = Modifier
                            .fillMaxSize()
                            .pointerInput(onSkipNext, onSkipPrevious) {
                                var dragX = 0f
                                detectHorizontalDragGestures(
                                    onDragEnd = {
                                        if (dragX <= -swipeThresholdPx) {
                                            onSkipNext()
                                        } else if (dragX >= swipeThresholdPx) {
                                            onSkipPrevious()
                                        }
                                        dragX = 0f
                                        scope.launch {
                                            swipeSettle.animateTo(
                                                0f,
                                                spring(stiffness = Spring.StiffnessMediumLow)
                                            )
                                        }
                                    },
                                    onDragCancel = {
                                        dragX = 0f
                                        scope.launch {
                                            swipeSettle.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                                        }
                                    },
                                    onHorizontalDrag = { change, amount ->
                                        change.consume()
                                        dragX += amount
                                        scope.launch { swipeSettle.snapTo(dragX * 0.45f) }
                                    }
                                )
                            }
                            .graphicsLayer {
                                val dockT = playerDock?.openFraction() ?: 1f
                                val docking = playerDock != null && dockT < 0.999f
                                val mini = playerDock?.miniArtOnScreen()
                                val open = sleeveRectInWindow
                                val artScale = portraitArtScaleState.value
                                if (docking && mini != null && open != null && open.width > 0f && open.height > 0f) {
                                    val targetRect = androidx.compose.ui.geometry.lerp(mini, open, dockT)
                                    val scale = (targetRect.width / open.width).coerceAtLeast(0.05f)
                                    scaleX = scale * artScale
                                    scaleY = scale * artScale
                                    translationX = (targetRect.center.x - open.center.x) + swipeSettle.value * dockT
                                    translationY = targetRect.center.y - open.center.y
                                } else {
                                    scaleX = artScale
                                    scaleY = artScale
                                    translationX = swipeSettle.value
                                }
                            }
                            .let { base ->
                                if (fullBleed) {
                                    base
                                        .clipToBounds()
                                        .graphicsLayer {
                                            compositingStrategy = CompositingStrategy.Offscreen
                                        }
                                        .drawWithContent {
                                            drawContent()
                                            drawRect(
                                                brush = Brush.verticalGradient(
                                                    colorStops = heroFeatherStops,
                                                    startY = 0f,
                                                    endY = size.height
                                                ),
                                                blendMode = BlendMode.DstIn
                                            )
                                        }
                                } else {
                                    base.clip(RoundedCornerShape(12.dp))
                                }
                            }

                        Box(modifier = innerModifier) {
                            AsyncImage(
                                model = heroRequest,
                                contentDescription = track.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(kenBurnsModifier)
                            )
                            if (animatedCanvas) {
                                AuraCanvasArtwork(
                                    canvasUrl = canvasUrl,
                                    isPlaying = isPlaying,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }

                    // 8-stop top status-bar scrim for crisp status icons & "Playing from Queue"
                    if (fullBleed) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(128.dp)
                                .align(Alignment.TopCenter)
                                .background(Brush.verticalGradient(colorStops = topScrimStops))
                        )
                    }
                }
            }

            // 3. Main Foreground Column (30.dp horizontal gutter, 560.dp max width)
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .widthIn(max = 560.dp)
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 30.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Pill Handle + dismiss drag zone
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(sheetDismissDragModifier),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .clickable(onClick = onDismiss)
                            .padding(horizontal = 24.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(38.dp)
                                .height(5.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.45f))
                        )
                    }

                    if (isExpandedLayout || panelMode == PlayerPanelMode.ARTWORK) {
                        Text(
                            text = "Playing from Queue",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                    }
                }

                if (isExpandedLayout) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(28.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Left Column: Artwork
                        Column(
                            modifier = Modifier
                                .weight(0.46f)
                                .fillMaxHeight(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            val heroRequest = remember(track.artworkUrl, context) {
                                ImageRequest.Builder(context)
                                    .data(track.artworkUrl)
                                    .size(1080)
                                    .crossfade(280)
                                    .build()
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.86f)
                                    .aspectRatio(1f)
                                    .graphicsLayer {
                                        val s = landscapeArtScaleState.value
                                        scaleX = s
                                        scaleY = s
                                    }
                                    .clip(RoundedCornerShape(10.dp))
                            ) {
                                AsyncImage(
                                    model = heroRequest,
                                    contentDescription = track.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .then(kenBurnsModifier)
                                )
                                if (animatedCanvas) {
                                    AuraCanvasArtwork(
                                        canvasUrl = canvasUrl,
                                        isPlaying = isPlaying,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }

                        // Right Column: Lyrics/Queue (when active) + Controls
                        Column(
                            modifier = Modifier
                                .weight(0.54f)
                                .fillMaxHeight(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            if (panelMode != PlayerPanelMode.ARTWORK) {
                                NowPlayingPanelHost(
                                    panelMode = panelMode,
                                    track = track,
                                    queue = queue,
                                    lyrics = lyrics,
                                    positionMsFlow = positionMsFlow,
                                    hazeState = hazeState,
                                    onSeekTo = onSeekTo,
                                    onShowStatsForNerds = onShowStatsForNerds,
                                    onTranslateLyrics = onTranslateLyrics,
                                    onPlayQueueTrack = onPlayQueueTrack,
                                    onMoveQueueItem = { from, to ->
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onMoveQueueItem(from, to)
                                    },
                                    onQueueTrackMoreClick = onQueueTrackMoreClick,
                                    onLyricsInteraction = {
                                        lyricsFullscreen = false
                                        lyricsTouchTick++
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                )
                                Spacer(Modifier.height(10.dp))
                            }
                            NowPlayingControlsColumn(
                                track = track,
                                panelMode = panelMode,
                                isPlaying = isPlaying,
                                usePlayerGlass = usePlayerGlass,
                                positionMsFlow = positionMsFlow,
                                durationMs = durationMs,
                                audioInfo = audioInfo,
                                lyrics = lyrics,
                                isUpgradingQuality = isUpgradingQuality,
                                isAutomixing = isAutomixing,
                                automixPhaseLabel = automixPhaseLabel,
                                smartFadeEnabled = smartFadeEnabled,
                                showNerdStats = showNerdStats,
                                hideVolumeBar = hideVolumeBar,
                                volumeLevel = volumeLevel,
                                maxVolume = maxVolume,
                                audioManager = audioManager,
                                onVolumeChange = { level -> volumeLevel = level },
                                onToggleLike = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleLike()
                                },
                                onShowOptions = { showPlayerOptionsMenu = true },
                                onOpenLyrics = { panelMode = PlayerPanelMode.LYRICS },
                                onShowStatsForNerds = onShowStatsForNerds,
                                onSeekTo = onSeekTo,
                                onSkipPrevious = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSkipPrevious()
                                },
                                onTogglePlayPause = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onTogglePlayPause()
                                },
                                onSkipNext = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSkipNext()
                                },
                                onToggleLyricsPanel = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    panelMode = if (panelMode == PlayerPanelMode.LYRICS) PlayerPanelMode.ARTWORK else PlayerPanelMode.LYRICS
                                },
                                onShowAudioOutput = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    showAudioOutputSheet = true
                                },
                                onToggleQueuePanel = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    panelMode = if (panelMode == PlayerPanelMode.QUEUE) PlayerPanelMode.ARTWORK else PlayerPanelMode.QUEUE
                                },
                                onArtistClick = onArtistClick
                            )
                        }
                    }
                } else {
                    // Smooth 420ms FastOutSlowInEasing transition between Artwork spacer and Lyrics/Queue
                    AnimatedContent(
                        targetState = panelMode == PlayerPanelMode.ARTWORK,
                        transitionSpec = {
                            fadeIn(tween(420, easing = FastOutSlowInEasing)) togetherWith
                                fadeOut(tween(420, easing = FastOutSlowInEasing))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        label = "PortraitPanelTransition"
                    ) { isArtwork ->
                        if (isArtwork) {
                            Spacer(Modifier.fillMaxSize())
                        } else {
                            Column(modifier = Modifier.fillMaxSize()) {
                                // Collapsed mini header for Lyrics & Queue (48dp thumb + header dismiss drag)
                                Spacer(Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(sheetDismissDragModifier),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AuraArtwork(
                                        artworkUrl = track.artworkUrl,
                                        contentDescription = track.title,
                                        cornerRadius = 8.dp,
                                        modifier = Modifier.size(48.dp)
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .graphicsLayer {
                                                val s = 1f - 0.14f * collapseProgressState.value
                                                scaleX = s
                                                scaleY = s
                                                transformOrigin = TransformOrigin(0f, 0.5f)
                                            }
                                    ) {
                                        Text(
                                            text = track.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = track.artist,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.72f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.clickable { onArtistClick(track.artist) }
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    if (panelMode == PlayerPanelMode.LYRICS) {
                                        GlassDiscButton(
                                            icon = Icons.Rounded.Share,
                                            tint = Color.White,
                                            contentDescription = "Share",
                                            usePlayerGlass = usePlayerGlass,
                                            onClick = { onShareTrack(track) }
                                        )
                                    } else {
                                        GlassDiscPair(
                                            isLiked = track.isLiked,
                                            usePlayerGlass = usePlayerGlass,
                                            onToggleLike = {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onToggleLike()
                                            },
                                            onShowOptions = { showPlayerOptionsMenu = true }
                                        )
                                    }
                                }

                                Spacer(Modifier.height(12.dp))

                                NowPlayingPanelHost(
                                    panelMode = panelMode,
                                    track = track,
                                    queue = queue,
                                    lyrics = lyrics,
                                    positionMsFlow = positionMsFlow,
                                    hazeState = hazeState,
                                    onSeekTo = onSeekTo,
                                    onShowStatsForNerds = onShowStatsForNerds,
                                    onTranslateLyrics = onTranslateLyrics,
                                    onPlayQueueTrack = onPlayQueueTrack,
                                    onMoveQueueItem = { from, to ->
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onMoveQueueItem(from, to)
                                    },
                                    onQueueTrackMoreClick = onQueueTrackMoreClick,
                                    onLyricsInteraction = {
                                        lyricsFullscreen = false
                                        lyricsTouchTick++
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = panelMode != PlayerPanelMode.LYRICS || !lyricsFullscreen,
                        enter = fadeIn(tween(260)) + expandVertically(tween(260)),
                        exit = fadeOut(tween(220)) + shrinkVertically(tween(220))
                    ) {
                        NowPlayingControlsColumn(
                            track = track,
                            panelMode = panelMode,
                            isPlaying = isPlaying,
                            usePlayerGlass = usePlayerGlass,
                            positionMsFlow = positionMsFlow,
                            durationMs = durationMs,
                            audioInfo = audioInfo,
                            lyrics = lyrics,
                            isUpgradingQuality = isUpgradingQuality,
                            isAutomixing = isAutomixing,
                            automixPhaseLabel = automixPhaseLabel,
                            smartFadeEnabled = smartFadeEnabled,
                            showNerdStats = showNerdStats,
                            hideVolumeBar = hideVolumeBar,
                            volumeLevel = volumeLevel,
                            maxVolume = maxVolume,
                            audioManager = audioManager,
                            onVolumeChange = { level -> volumeLevel = level },
                            onToggleLike = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleLike()
                            },
                            onShowOptions = { showPlayerOptionsMenu = true },
                            onOpenLyrics = { panelMode = PlayerPanelMode.LYRICS },
                            onShowStatsForNerds = onShowStatsForNerds,
                            onSeekTo = onSeekTo,
                            onSkipPrevious = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSkipPrevious()
                            },
                            onTogglePlayPause = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onTogglePlayPause()
                            },
                            onSkipNext = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSkipNext()
                            },
                            onToggleLyricsPanel = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                panelMode = if (panelMode == PlayerPanelMode.LYRICS) PlayerPanelMode.ARTWORK else PlayerPanelMode.LYRICS
                            },
                            onShowAudioOutput = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showAudioOutputSheet = true
                            },
                            onToggleQueuePanel = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                panelMode = if (panelMode == PlayerPanelMode.QUEUE) PlayerPanelMode.ARTWORK else PlayerPanelMode.QUEUE
                            },
                            onArtistClick = onArtistClick
                        )
                    }
                    AnimatedVisibility(
                        visible = panelMode == PlayerPanelMode.LYRICS && lyricsFullscreen,
                        enter = fadeIn(tween(260)) + expandVertically(tween(260)),
                        exit = fadeOut(tween(220)) + shrinkVertically(tween(220))
                    ) {
                        NowPlayingLyricsBottomBar(
                            isPlaying = isPlaying,
                            usePlayerGlass = usePlayerGlass,
                            onTogglePlayPause = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onTogglePlayPause()
                            },
                            onToggleLyricsPanel = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                panelMode = PlayerPanelMode.ARTWORK
                            },
                            onToggleQueuePanel = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                panelMode = PlayerPanelMode.QUEUE
                            }
                        )
                    }
                }
            }
        }
        }

        // 4. BitChord Frosted Glass Options Menu Overlay
        AnimatedVisibility(
            visible = showPlayerOptionsMenu,
            enter = fadeIn() + scaleIn(initialScale = 0.92f),
            exit = fadeOut() + scaleOut(targetScale = 0.92f),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.35f))
                    .clickable { showPlayerOptionsMenu = false }
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(top = 12.dp, end = 16.dp, bottom = 18.dp),
                contentAlignment = Alignment.TopEnd
            ) {
                val menuShape = RoundedCornerShape(26.dp)
                val menuBgModifier = if (usePlayerGlass) {
                    Modifier
                        .clip(menuShape)
                        .hazeEffect(
                            state = hazeState,
                            style = HazeStyle(
                                backgroundColor = Color(0xCC1E1428),
                                tint = HazeTint(Color(0xBB1E1428)),
                                blurRadius = 28.dp
                            )
                        ) {
                            inputScale = HazeInputScale.Fixed(0.15f)
                        }
                        .border(0.5.dp, Color.White.copy(alpha = 0.2f), menuShape)
                } else {
                    Modifier
                        .clip(menuShape)
                        .background(AuraTheme.colors.surfaceCard)
                        .border(0.5.dp, Color.White.copy(alpha = 0.14f), menuShape)
                }
                Surface(
                    shape = menuShape,
                    color = Color.Transparent,
                    modifier = Modifier
                        .width(276.dp)
                        .then(menuBgModifier)
                        .clickable(enabled = false) {}
                ) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 8.dp)
                    ) {
                        // Top 3-button quick bar: Like · Dislike · Share
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            QuickMenuAction(
                                icon = if (track.isLiked) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                label = "Like",
                                onClick = {
                                    onToggleLike()
                                    showPlayerOptionsMenu = false
                                }
                            )
                            QuickMenuAction(
                                icon = Icons.Rounded.HeartBroken,
                                label = "Dislike",
                                onClick = {
                                    showPlayerOptionsMenu = false
                                    onSkipNext()
                                }
                            )
                            QuickMenuAction(
                                icon = Icons.Rounded.Share,
                                label = "Share",
                                onClick = {
                                    showPlayerOptionsMenu = false
                                    onShareTrack(track)
                                }
                            )
                        }
                        MenuDivider()
                        MenuOptionRow(Icons.Rounded.HighQuality, "Upgrade quality") {
                            showPlayerOptionsMenu = false
                            onUpgradeQuality()
                        }
                        MenuOptionRow(Icons.AutoMirrored.Rounded.PlaylistAdd, "Add to playlist") {
                            showPlayerOptionsMenu = false
                            onAddToPlaylist(track)
                        }
                        MenuDivider()
                        MenuOptionRow(Icons.AutoMirrored.Rounded.PlaylistPlay, "Play next") {
                            showPlayerOptionsMenu = false
                            onPlayNext(track)
                        }
                        MenuOptionRow(Icons.AutoMirrored.Rounded.QueueMusic, "Add to queue") {
                            showPlayerOptionsMenu = false
                            onAddToQueue(track)
                        }
                        MenuOptionRow(Icons.Rounded.Download, if (track.isDownloaded) "Downloaded" else "Download") {
                            showPlayerOptionsMenu = false
                            onDownload()
                        }
                        MenuDivider()
                        MenuOptionRow(Icons.Rounded.Info, "Song Info") {
                            showPlayerOptionsMenu = false
                            onShowStatsForNerds()
                        }
                        MenuOptionRow(Icons.Rounded.Bedtime, "Sleep timer (${sleepTimerOption.label})") {
                            showPlayerOptionsMenu = false
                            showSleepDialog = true
                        }
                        MenuOptionRow(
                            if (shuffleEnabled) Icons.Rounded.Shuffle else Icons.Rounded.Repeat,
                            if (shuffleEnabled) "Shuffle: On" else "Shuffle: Off"
                        ) {
                            onToggleShuffle()
                        }
                        MenuOptionRow(
                            if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                            when (repeatMode) {
                                Player.REPEAT_MODE_ONE -> "Repeat: One"
                                Player.REPEAT_MODE_ALL -> "Repeat: All"
                                else -> "Repeat: Off"
                            }
                        ) {
                            onCycleRepeat()
                        }
                    }
                }
            }
        }

        // 5. BitChord Audio Output Bottom Sheet
        if (showAudioOutputSheet) {
            ModalBottomSheet(
                onDismissRequest = { showAudioOutputSheet = false },
                containerColor = AuraTheme.colors.surfaceCardElevated,
                contentColor = AuraTheme.colors.textPrimary,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Audio output",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = AuraTheme.colors.textPrimary.copy(alpha = 0.1f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Smartphone, contentDescription = null, tint = AuraTheme.colors.textPrimary)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(audioInfo.outputDeviceName, fontWeight = FontWeight.SemiBold)
                                Text("Playing here", style = MaterialTheme.typography.bodySmall, color = AuraTheme.colors.textSecondary)
                            }
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = AuraTheme.colors.accent)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = AuraTheme.colors.textPrimary.copy(alpha = 0.08f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showAudioOutputSheet = false
                                runCatching {
                                    context.startActivity(Intent(android.provider.Settings.ACTION_CAST_SETTINGS))
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Cast, contentDescription = null, tint = AuraTheme.colors.textPrimary)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Cast", fontWeight = FontWeight.SemiBold)
                                Text("Chromecast and Google Cast speakers", style = MaterialTheme.typography.bodySmall, color = AuraTheme.colors.textSecondary)
                            }
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = AuraTheme.colors.textSecondary)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = AuraTheme.colors.textPrimary.copy(alpha = 0.08f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showAudioOutputSheet = false
                                onShowStatsForNerds()
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = AuraTheme.colors.textPrimary)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Audio Pipeline", fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${audioInfo.bitDepth}-bit ${audioInfo.codec} • ${audioInfo.sampleRateHz / 1000.0} kHz",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AuraTheme.colors.textSecondary
                                )
                            }
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = AuraTheme.colors.textSecondary)
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }

        if (showSleepDialog) {
            ModalBottomSheet(
                onDismissRequest = { showSleepDialog = false },
                containerColor = AuraTheme.colors.surfaceCardElevated,
                contentColor = AuraTheme.colors.textPrimary,
            ) {
                Column(
                    Modifier
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                ) {
                    Text("Sleep timer", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    SleepTimerOption.entries.forEach { opt ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSleepTimerSelect(opt)
                                    showSleepDialog = false
                                }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(opt.label, modifier = Modifier.weight(1f))
                            if (opt == sleepTimerOption) Icon(Icons.Rounded.Check, contentDescription = null, tint = AuraTheme.colors.accent)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NowPlayingLyricsBottomBar(
    isPlaying: Boolean,
    usePlayerGlass: Boolean,
    onTogglePlayPause: () -> Unit,
    onToggleLyricsPanel: () -> Unit,
    onToggleQueuePanel: () -> Unit
) {
    Row(
        modifier = Modifier
            .padding(vertical = 10.dp)
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = if (usePlayerGlass) 0.16f else 0.12f))
            .border(0.5.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(50))
            .padding(horizontal = 18.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.White)
                .springPressScale(pressedScale = 0.88f, onClick = onToggleLyricsPanel),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Lyrics,
                contentDescription = "Lyrics",
                tint = Color(0xFF1A0E24),
                modifier = Modifier.size(22.dp)
            )
        }
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .springPressScale(pressedScale = 0.86f, onClick = onTogglePlayPause),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = Color.White,
                modifier = Modifier.size(34.dp)
            )
        }
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .springPressScale(pressedScale = 0.88f, onClick = onToggleQueuePanel),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                contentDescription = "Queue",
                tint = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun NowPlayingPanelHost(
    panelMode: PlayerPanelMode,
    track: Track,
    queue: List<Track>,
    lyrics: LyricsResult?,
    positionMsFlow: StateFlow<Long>,
    hazeState: HazeState,
    onSeekTo: (Long) -> Unit,
    onShowStatsForNerds: () -> Unit,
    onTranslateLyrics: () -> Unit,
    onPlayQueueTrack: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onQueueTrackMoreClick: (Track) -> Unit = {},
    onLyricsInteraction: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        AnimatedContent(
            targetState = panelMode,
            transitionSpec = {
                (fadeIn(tween(240)) +
                    scaleIn(
                        initialScale = 0.94f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )) togetherWith fadeOut(tween(180))
            },
            label = "panelContent"
        ) { mode ->
            when (mode) {
                PlayerPanelMode.LYRICS -> {
                    Box(Modifier.fillMaxSize()) {
                        NowPlayingLyricsHost(
                            lyrics = lyrics,
                            positionMsFlow = positionMsFlow,
                            onSeekTo = onSeekTo,
                            hazeState = hazeState,
                            onInteraction = onLyricsInteraction,
                            modifier = Modifier.fillMaxSize()
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            GlassDiscButton(
                                icon = Icons.Rounded.Language,
                                tint = Color.White,
                                contentDescription = "Lyrics info",
                                onClick = onShowStatsForNerds
                            )
                            GlassDiscButton(
                                icon = Icons.Rounded.Translate,
                                tint = Color.White,
                                contentDescription = "Translate lyrics",
                                onClick = onTranslateLyrics
                            )
                        }
                    }
                }
                PlayerPanelMode.QUEUE -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            Text(
                                text = "Up Next (${queue.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(vertical = 6.dp)
                            )
                        }
                        itemsIndexed(
                            items = queue,
                            key = { index, qTrack -> "${qTrack.id}_$index" }
                        ) { index, qTrack ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                TrackRow(
                                    track = qTrack,
                                    isPlaying = qTrack.id == track.id,
                                    onClick = { onPlayQueueTrack(index) },
                                    onMoreClick = { onQueueTrackMoreClick(qTrack) },
                                    modifier = Modifier.weight(1f)
                                )
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    IconButton(
                                        onClick = { onMoveQueueItem(index, index - 1) },
                                        enabled = index > 0,
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.KeyboardArrowUp,
                                            contentDescription = "Move up",
                                            tint = if (index > 0) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.25f),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onMoveQueueItem(index, index + 1) },
                                        enabled = index < queue.lastIndex,
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.KeyboardArrowDown,
                                            contentDescription = "Move down",
                                            tint = if (index < queue.lastIndex) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.25f),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                PlayerPanelMode.ARTWORK -> Unit
            }
        }
    }
}

@Composable
private fun NowPlayingControlsColumn(
    track: Track,
    panelMode: PlayerPanelMode,
    isPlaying: Boolean,
    usePlayerGlass: Boolean,
    positionMsFlow: StateFlow<Long>,
    durationMs: Long,
    audioInfo: PlaybackAudioInfo,
    lyrics: LyricsResult?,
    isUpgradingQuality: Boolean,
    isAutomixing: Boolean = false,
    automixPhaseLabel: String? = null,
    smartFadeEnabled: Boolean = false,
    showNerdStats: Boolean,
    hideVolumeBar: Boolean,
    volumeLevel: Float,
    maxVolume: Int,
    audioManager: AudioManager?,
    onVolumeChange: (Float) -> Unit,
    onToggleLike: () -> Unit,
    onShowOptions: () -> Unit,
    onOpenLyrics: () -> Unit,
    onShowStatsForNerds: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSkipPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onToggleLyricsPanel: () -> Unit,
    onShowAudioOutput: () -> Unit,
    onToggleQueuePanel: () -> Unit,
    onArtistClick: (String) -> Unit = {}
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (panelMode == PlayerPanelMode.ARTWORK) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color.White,
                        maxLines = 1,
                        modifier = Modifier.basicMarquee()
                    )
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = Color.White.copy(alpha = 0.60f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable { onArtistClick(track.artist) }
                    )
                }
                Spacer(Modifier.width(12.dp))
                GlassDiscPair(
                    isLiked = track.isLiked,
                    usePlayerGlass = usePlayerGlass,
                    onToggleLike = onToggleLike,
                    onShowOptions = onShowOptions
                )
            }
            Spacer(Modifier.height(10.dp))
        }

        if (panelMode == PlayerPanelMode.LYRICS && lyrics != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onShowStatsForNerds),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Lyrics by ${lyrics.provider}" + if (lyrics.isWordSynced) " • Word-Synced" else "",
                    style = MaterialTheme.typography.bodySmall.copy(textDecoration = TextDecoration.Underline),
                    color = Color.White.copy(alpha = 0.75f)
                )
            }
        } else {
            NowPlayingLyricsPreviewHost(
                lyrics = lyrics,
                positionMsFlow = positionMsFlow,
                onClick = onOpenLyrics,
                textColor = Color.White
            )
        }

        if (showNerdStats) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${audioInfo.codec} • ${audioInfo.sampleRateHz / 1000.0} kHz • ${audioInfo.bitDepth}-bit • ${audioInfo.bitrateKbps} kbps",
                style = AuraTheme.typographyTokens.TabularTimestamp,
                color = AuraTheme.colors.losslessGold.copy(alpha = 0.85f),
                modifier = Modifier.fillMaxWidth(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        NowPlayingScrubberSection(
            positionMsFlow = positionMsFlow,
            durationMs = durationMs,
            audioInfo = audioInfo,
            isUpgradingQuality = isUpgradingQuality,
            isAutomixing = isAutomixing,
            automixPhaseLabel = automixPhaseLabel,
            smartFadeEnabled = smartFadeEnabled,
            onSeekTo = onSeekTo
        )

        Spacer(Modifier.height(14.dp))

        // BitChord Transport Row: Arrangement.SpaceAround, 48dp SkipPrevious/SkipNext (scaleY=0.85f), 72dp Play/Pause in 88dp target
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .springPressScale(pressedScale = 0.86f, onClick = onSkipPrevious),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous",
                    tint = Color.White,
                    modifier = Modifier
                        .size(48.dp)
                        .graphicsLayer { scaleY = 0.85f }
                )
            }
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .springPressScale(pressedScale = 0.86f, onClick = onTogglePlayPause),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = isPlaying,
                    transitionSpec = {
                        (scaleIn(
                            initialScale = 0.76f,
                            animationSpec = spring(dampingRatio = 0.68f, stiffness = 170f)
                        ) + fadeIn(tween(150))) togetherWith
                            (scaleOut(
                                targetScale = 0.76f,
                                animationSpec = spring(dampingRatio = 0.68f, stiffness = 170f)
                            ) + fadeOut(tween(110)))
                    },
                    label = "PlayPauseMorph"
                ) { playing ->
                    Icon(
                        imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playing) "Pause" else "Play",
                        tint = Color.White,
                        modifier = Modifier.size(72.dp)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .springPressScale(pressedScale = 0.86f, onClick = onSkipNext),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Next",
                    tint = Color.White,
                    modifier = Modifier
                        .size(48.dp)
                        .graphicsLayer { scaleY = 0.85f }
                )
            }
        }

        if (!hideVolumeBar) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.VolumeDown,
                    contentDescription = "Decrease volume",
                    tint = Color.White.copy(alpha = 0.7f),
                    modifier = Modifier.size(18.dp)
                )
                ElasticScrubber(
                    value = volumeLevel.coerceIn(0f, 1f),
                    onValueChange = { level ->
                        onVolumeChange(level)
                        val targetVol = (level * maxVolume).toInt().coerceIn(0, maxVolume)
                        audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                    },
                    activeColor = Color.White.copy(alpha = 0.92f),
                    trackColor = Color.White.copy(alpha = 0.24f),
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = "Increase volume",
                    tint = Color.White.copy(alpha = 0.7f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        // BitChord Bottom Row: 44dp touch / 26dp icons, 36dp RoundedCornerShape(8.dp) active tile
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val lyricsActive = panelMode == PlayerPanelMode.LYRICS
            val lyricsBg by animateColorAsState(
                targetValue = if (lyricsActive) Color.White else Color.Transparent,
                animationSpec = tween(180),
                label = "LyricsTabBg"
            )
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .springPressScale(pressedScale = 0.88f, onClick = onToggleLyricsPanel),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(lyricsBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lyrics,
                        contentDescription = "Lyrics",
                        tint = if (lyricsActive) Color(0xFF1A0E24) else Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .springPressScale(pressedScale = 0.88f, onClick = onShowAudioOutput),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Podcasts,
                    contentDescription = "Audio Output",
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(26.dp)
                )
            }

            val queueActive = panelMode == PlayerPanelMode.QUEUE
            val queueBg by animateColorAsState(
                targetValue = if (queueActive) Color.White else Color.Transparent,
                animationSpec = tween(180),
                label = "QueueTabBg"
            )
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .springPressScale(pressedScale = 0.88f, onClick = onToggleQueuePanel),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(queueBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = "Queue",
                        tint = if (queueActive) Color(0xFF1A0E24) else Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }

        Text(
            text = audioInfo.outputDeviceName,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.6f),
            modifier = Modifier.padding(bottom = 10.dp)
        )
    }
}

@Composable
private fun GlassDiscPair(
    isLiked: Boolean,
    usePlayerGlass: Boolean,
    onToggleLike: () -> Unit,
    onShowOptions: () -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GlassDiscButton(
            icon = if (isLiked) Icons.Rounded.Star else Icons.Rounded.StarBorder,
            tint = if (isLiked) AuraTheme.colors.losslessGold else Color.White,
            contentDescription = if (isLiked) "Remove favorite" else "Favorite",
            usePlayerGlass = usePlayerGlass,
            onClick = onToggleLike
        )
        GlassDiscButton(
            icon = Icons.Rounded.MoreHoriz,
            tint = Color.White,
            contentDescription = "More options",
            usePlayerGlass = usePlayerGlass,
            onClick = onShowOptions
        )
    }
}

@Composable
private fun GlassDiscButton(
    icon: ImageVector,
    tint: Color,
    contentDescription: String,
    usePlayerGlass: Boolean = true,
    onClick: () -> Unit
) {
    val specularRim = remember {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.36f),
                Color.White.copy(alpha = 0.08f)
            )
        )
    }
    Box(
        modifier = Modifier
            .size(36.dp)
            .then(
                if (usePlayerGlass) {
                    Modifier.echoLiquidGlass(
                        shape = CircleShape,
                        applyEdgeEffects = true,
                        component = GlassComponent.PLAYER
                    )
                } else {
                    Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                        .border(width = 1.dp, brush = specularRim, shape = CircleShape)
                }
            )
            .clip(CircleShape)
            .springPressScale(pressedScale = 1.05f, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun QuickMenuAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(4.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = Color.White)
    }
}

@Composable
private fun MenuOptionRow(icon: ImageVector, title: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Text(text = title, style = MaterialTheme.typography.bodyMedium, color = Color.White, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun MenuDivider() {
    HorizontalDivider(color = Color.White.copy(alpha = 0.12f), thickness = 0.5.dp)
}

@Composable
private fun NowPlayingLyricsHost(
    lyrics: LyricsResult?,
    positionMsFlow: StateFlow<Long>,
    onSeekTo: (Long) -> Unit,
    hazeState: HazeState,
    onInteraction: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val positionMs by positionMsFlow.collectAsStateWithLifecycle()
    AppleLyricsView(
        lyrics = lyrics,
        currentPositionMs = positionMs,
        onSeekTo = onSeekTo,
        hazeState = hazeState,
        onInteraction = onInteraction,
        modifier = modifier
    )
}

@Composable
private fun NowPlayingLyricsPreviewHost(
    lyrics: LyricsResult?,
    positionMsFlow: StateFlow<Long>,
    onClick: () -> Unit,
    textColor: Color
) {
    val positionMs by positionMsFlow.collectAsStateWithLifecycle()
    WordSyncedLyricsPreviewLine(
        lyrics = lyrics,
        currentPositionMs = positionMs,
        onClick = onClick,
        textColor = textColor
    )
}

@Composable
private fun NowPlayingScrubberSection(
    positionMsFlow: StateFlow<Long>,
    durationMs: Long,
    audioInfo: PlaybackAudioInfo,
    isUpgradingQuality: Boolean,
    isAutomixing: Boolean = false,
    automixPhaseLabel: String? = null,
    smartFadeEnabled: Boolean = false,
    onSeekTo: (Long) -> Unit
) {
    val positionMs by positionMsFlow.collectAsStateWithLifecycle()
    val safeDuration = durationMs.coerceAtLeast(1L)
    val seekFraction = (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    ElasticScrubber(
        value = seekFraction,
        onValueChange = { fraction -> onSeekTo((fraction * safeDuration).toLong()) },
        activeColor = Color.White,
        trackColor = Color.White.copy(alpha = 0.28f)
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = formatTime(positionMs),
            style = AuraTheme.typographyTokens.TabularTimestamp,
            color = Color.White.copy(alpha = 0.72f)
        )
        AudioQualityBadge(
            formatLabel = if (audioInfo.isLossless) {
                if (audioInfo.codec.contains("FLAC", ignoreCase = true)) "FLAC" else "Lossless"
            } else {
                audioInfo.codec.ifBlank { "OPUS" }
            },
            sampleRateHz = audioInfo.sampleRateHz,
            bitDepth = audioInfo.bitDepth,
            isLossless = audioInfo.isLossless,
            bitrateKbps = audioInfo.bitrateKbps,
            isUpgrading = isUpgradingQuality,
            compact = true
        )
        Text(
            text = "-${formatTime((durationMs - positionMs).coerceAtLeast(0L))}",
            style = AuraTheme.typographyTokens.TabularTimestamp,
            color = Color.White.copy(alpha = 0.72f)
        )
    }
    AnimatedVisibility(
        visible = isAutomixing,
        enter = fadeIn(tween(220)),
        exit = fadeOut(tween(180))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(AuraTheme.colors.accent)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "Mixing • ${automixPhaseLabel ?: "Beat-matched"}",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.85f),
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun rememberKenBurnsArtworkModifier(active: Boolean): Modifier {
    val targetScale: Float
    val targetTx: Float
    val targetTy: Float
    if (active) {
        val transition = rememberInfiniteTransition(label = "kenBurns")
        targetScale = transition.animateFloat(
            initialValue = 1.0f,
            targetValue = 1.07f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 9000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "kenBurnsScale"
        ).value
        targetTx = transition.animateFloat(
            initialValue = -10f,
            targetValue = 10f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 11000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "kenBurnsTx"
        ).value
        targetTy = transition.animateFloat(
            initialValue = -8f,
            targetValue = 8f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 13000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "kenBurnsTy"
        ).value
    } else {
        targetScale = 1f
        targetTx = 0f
        targetTy = 0f
    }
    val scale = animateFloatAsState(
        targetValue = targetScale,
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "kenBurnsSmoothScale"
    )
    val tx = animateFloatAsState(
        targetValue = targetTx,
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "kenBurnsSmoothTx"
    )
    val ty = animateFloatAsState(
        targetValue = targetTy,
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "kenBurnsSmoothTy"
    )
    return Modifier.graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
        translationX = tx.value
        translationY = ty.value
    }
}

private fun formatTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "%d:%02d".format(min, sec)
}
