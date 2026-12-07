package com.auramusic.app.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import androidx.core.content.ContextCompat
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.basicMarquee
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.auramusic.core.ui.motion.springPressScale
import kotlinx.coroutines.flow.StateFlow
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.auramusic.core.ui.glass.GlassComponent
import com.auramusic.core.ui.glass.LocalEchoGlassSettings
import com.auramusic.core.ui.motion.LocalPlayerDock
import kotlinx.coroutines.launch
import kotlin.math.abs
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HeartBroken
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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import coil3.compose.AsyncImage
import com.auramusic.app.AuraSettingsDataStore
import com.auramusic.core.model.LyricsResult
import com.auramusic.core.model.PlaybackAudioInfo
import com.auramusic.core.model.SleepTimerOption
import com.auramusic.core.model.Track
import com.auramusic.core.ui.components.AuraArtwork
import com.auramusic.core.ui.components.TrackRow
import com.auramusic.core.ui.lyrics.AppleLyricsView
import com.auramusic.core.ui.lyrics.WordSyncedLyricsPreviewLine
import com.auramusic.core.ui.motion.AudioQualityBadge
import com.auramusic.core.ui.motion.AuraCanvasArtwork
import com.auramusic.core.ui.motion.MeshGradientBackground
import com.auramusic.core.ui.motion.PlayerSheetMotion
import com.auramusic.core.ui.motion.ShaderGradientPaisleyBackdrop
import com.auramusic.core.ui.reactbits.ElasticScrubber
import com.auramusic.core.ui.theme.AuraTheme
import com.auramusic.core.ui.theme.rememberArtworkPalette
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource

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
    onMoreClick: () -> Unit = {},
    onSpeedChange: (Float) -> Unit = {},
    onSleepTimerSelect: (SleepTimerOption) -> Unit = {},
    onTranslateLyrics: () -> Unit = {},
    onShowStatsForNerds: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var panelMode by remember { mutableStateOf(PlayerPanelMode.ARTWORK) }
    var showPlayerOptionsMenu by remember { mutableStateOf(false) }
    var showAudioOutputSheet by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }

    val hideVolumeBar by AuraSettingsDataStore.hideVolumeBar(context).collectAsStateWithLifecycle(initialValue = false)
    val animatedCanvas by AuraSettingsDataStore.animatedCanvas(context).collectAsStateWithLifecycle(initialValue = true)
    val showNerdStats by AuraSettingsDataStore.nerdStats(context).collectAsStateWithLifecycle(initialValue = false)

    val artworkPalette = rememberArtworkPalette(imageUrl = track.artworkUrl, dark = true)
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

    val dockT = playerDock?.openFraction() ?: 1f
    val docking = playerDock != null && dockT < 0.999f
    // BitChord DOCK_FADE_LEAD = 0.15f: non-artwork player UI fades out slightly before sleeve lands
    val dockFade = if (docking) ((dockT - 0.15f) / 0.85f).coerceIn(0f, 1f) else 1f
    val sleeveLayer = rememberGraphicsLayer()
    var sleeveRectInWindow by remember { mutableStateOf<Rect?>(null) }

    // BitChord 420ms FastOutSlowInEasing queue/lyrics collapse progress
    val collapseProgress by animateFloatAsState(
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
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        onDispose {
            runCatching { context.unregisterReceiver(volumeReceiver) }
        }
    }

    LaunchedEffect(Unit) {
        if (externalMotion == null) sheetMotion.open()
    }

    val portraitArtScale by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.86f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow),
        label = "portraitArtworkScale"
    )
    val landscapeArtScale by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.88f,
        animationSpec = tween(durationMillis = 500, easing = CubicBezierEasing(0.215f, 0.61f, 0.355f, 1f)),
        label = "landscapeArtworkScale"
    )
    val haptics = LocalHapticFeedback.current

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
                alpha = dockFade.coerceAtLeast(if (docking) 1f / 255f else 1f)
            }
            .pointerInput(Unit) {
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
    ) {
        // 1. Dynamic artwork mesh backdrop (lightweight GPU haze source)
        MeshGradientBackground(
            artworkUrl = track.artworkUrl,
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(state = hazeState)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            artworkPalette.background.copy(alpha = 0.45f),
                            artworkPalette.wash.copy(alpha = 0.78f),
                            artworkPalette.background.copy(alpha = 0.92f)
                        )
                    )
                )
        )

        // 2. Responsive Layout (Portrait 1-column vs Landscape/Tablet 2-column)
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isExpandedLayout = maxWidth >= 600.dp

            // Full-bleed top hero artwork when in ARTWORK mode on portrait screens
            if (!isExpandedLayout && panelMode == PlayerPanelMode.ARTWORK) {
                val heroRequest = remember(track.artworkUrl, context) {
                    ImageRequest.Builder(context)
                        .data(track.artworkUrl)
                        .crossfade(280)
                        .build()
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.54f)
                        .align(Alignment.TopCenter)
                        .onGloballyPositioned { coords ->
                            val pos = coords.positionInWindow()
                            sleeveRectInWindow = Rect(
                                pos.x,
                                pos.y,
                                pos.x + coords.size.width,
                                pos.y + coords.size.height
                            )
                        }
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
                                    scope.launch { swipeSettle.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow)) }
                                },
                                onHorizontalDrag = { change, amount ->
                                    change.consume()
                                    dragX += amount
                                    scope.launch { swipeSettle.snapTo(dragX * 0.45f) }
                                }
                            )
                        }
                        .graphicsLayer {
                            val mini = playerDock?.miniArtOnScreen()
                            val open = sleeveRectInWindow
                            if (docking && mini != null && open != null && open.width > 0f && open.height > 0f) {
                                val targetRect = androidx.compose.ui.geometry.lerp(mini, open, dockT)
                                val scale = (targetRect.width / open.width).coerceAtLeast(0.05f)
                                scaleX = scale * portraitArtScale
                                scaleY = scale * portraitArtScale
                                translationX = (targetRect.center.x - open.center.x) + swipeSettle.value * dockT
                                translationY = targetRect.center.y - open.center.y
                            } else {
                                scaleX = portraitArtScale
                                scaleY = portraitArtScale
                                translationX = swipeSettle.value
                            }
                        }
                ) {
                    AsyncImage(
                        model = heroRequest,
                        contentDescription = track.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (animatedCanvas) {
                        AuraCanvasArtwork(
                            canvasUrl = canvasUrl,
                            isPlaying = isPlaying,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    // Seamless dissolve into the mesh backdrop
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(0.45f)
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Transparent,
                                        artworkPalette.wash.copy(alpha = 0.85f),
                                        artworkPalette.background.copy(alpha = 0.95f)
                                    )
                                )
                            )
                    )
                }
            }

            // 3. Main Foreground Column
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Pill Handle (48dp accessible hit area)
                Box(
                    modifier = Modifier
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 24.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(38.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.45f))
                    )
                }

                if (isExpandedLayout) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(28.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Left Column: Artwork + Playing from Queue + Best Part
                        Column(
                            modifier = Modifier
                                .weight(0.46f)
                                .fillMaxHeight(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "Playing from Queue",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.78f)
                            )
                            Spacer(Modifier.height(10.dp))
                            val heroRequest = remember(track.artworkUrl, context) {
                                ImageRequest.Builder(context)
                                    .data(track.artworkUrl)
                                    .crossfade(280)
                                    .build()
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.86f)
                                    .aspectRatio(1f)
                                    .graphicsLayer {
                                        val s = landscapeArtScale
                                        scaleX = s
                                        scaleY = s
                                    }
                                    .clip(RoundedCornerShape(10.dp))
                            ) {
                                AsyncImage(
                                    model = heroRequest,
                                    contentDescription = track.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (animatedCanvas) {
                                    AuraCanvasArtwork(
                                        canvasUrl = canvasUrl,
                                        isPlaying = isPlaying,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            NowPlayingBestPartPill(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSeekTo((durationMs * 0.35f).toLong())
                                }
                            )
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
                                positionMsFlow = positionMsFlow,
                                durationMs = durationMs,
                                audioInfo = audioInfo,
                                lyrics = lyrics,
                                isUpgradingQuality = isUpgradingQuality,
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
                                }
                            )
                        }
                    }
                } else {
                    if (panelMode == PlayerPanelMode.ARTWORK) {
                        Text(
                            text = "Playing from Queue",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                        // Push controls to the lower half below the full-bleed hero
                        Spacer(Modifier.weight(1f))

                        NowPlayingBestPartPill(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSeekTo((durationMs * 0.35f).toLong())
                            }
                        )
                        Spacer(Modifier.height(14.dp))
                    } else {
                        // Collapsed mini header for Lyrics & Queue (BitChord 54dp thumb + 0.8x title scale)
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AuraArtwork(
                                artworkUrl = track.artworkUrl,
                                contentDescription = track.title,
                                cornerRadius = 8.dp,
                                modifier = Modifier.size(54.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .graphicsLayer {
                                        val s = 1f - 0.14f * collapseProgress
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
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            CircleIconButton(
                                icon = if (track.isLiked) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                tint = if (track.isLiked) AuraTheme.colors.losslessGold else Color.White,
                                contentDescription = if (track.isLiked) "Remove favorite" else "Favorite",
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleLike()
                                }
                            )
                            CircleIconButton(
                                icon = Icons.Rounded.MoreHoriz,
                                tint = Color.White,
                                contentDescription = "More options",
                                onClick = { showPlayerOptionsMenu = true }
                            )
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
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        )
                    }

                    NowPlayingControlsColumn(
                        track = track,
                        panelMode = panelMode,
                        isPlaying = isPlaying,
                        positionMsFlow = positionMsFlow,
                        durationMs = durationMs,
                        audioInfo = audioInfo,
                        lyrics = lyrics,
                        isUpgradingQuality = isUpgradingQuality,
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
                        }
                    )
                }
            }
        }

        // 4. BitChord Frosted Glass Options Menu Overlay (Screenshot 2)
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
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .width(276.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .hazeEffect(
                            state = hazeState,
                            style = HazeStyle(
                                backgroundColor = Color(0xCC1E1428),
                                tint = HazeTint(Color(0xBB1E1428)),
                                blurRadius = 28.dp
                            )
                        )
                        .border(0.5.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(26.dp))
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
                                onClick = { showPlayerOptionsMenu = false }
                            )
                            QuickMenuAction(
                                icon = Icons.Rounded.Share,
                                label = "Share",
                                onClick = {
                                    showPlayerOptionsMenu = false
                                    onMoreClick()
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
                            onMoreClick()
                        }
                        MenuDivider()
                        MenuOptionRow(Icons.AutoMirrored.Rounded.PlaylistPlay, "Play next") {
                            showPlayerOptionsMenu = false
                            onMoreClick()
                        }
                        MenuOptionRow(Icons.AutoMirrored.Rounded.QueueMusic, "Add to queue") {
                            showPlayerOptionsMenu = false
                            onMoreClick()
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

        // 5. BitChord Audio Output Bottom Sheet (Screenshot 4)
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
                        modifier = Modifier.fillMaxWidth()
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
                Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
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
private fun NowPlayingBestPartPill(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.16f))
            .border(0.5.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(50))
            .springPressScale(pressedScale = 0.93f, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = "Best Part",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                fontWeight = FontWeight.SemiBold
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
                            modifier = Modifier.fillMaxSize()
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            CircleIconButton(
                                icon = Icons.Rounded.Language,
                                tint = Color.White,
                                contentDescription = "Lyrics info",
                                onClick = onShowStatsForNerds
                            )
                            CircleIconButton(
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
                                    onMoreClick = {},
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
    positionMsFlow: StateFlow<Long>,
    durationMs: Long,
    audioInfo: PlaybackAudioInfo,
    lyrics: LyricsResult?,
    isUpgradingQuality: Boolean,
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
    onToggleQueuePanel: () -> Unit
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
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        modifier = Modifier.basicMarquee()
                    )
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                CircleIconButton(
                    icon = if (track.isLiked) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    tint = if (track.isLiked) AuraTheme.colors.losslessGold else Color.White,
                    contentDescription = if (track.isLiked) "Remove favorite" else "Favorite",
                    onClick = onToggleLike
                )
                CircleIconButton(
                    icon = Icons.Rounded.MoreHoriz,
                    tint = Color.White,
                    contentDescription = "More options",
                    onClick = onShowOptions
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
            onSeekTo = onSeekTo
        )

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .springPressScale(pressedScale = 0.86f, onClick = onSkipPrevious),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.FastRewind,
                    contentDescription = "Previous",
                    tint = Color.White,
                    modifier = Modifier.size(38.dp)
                )
            }
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .clip(CircleShape)
                    .springPressScale(pressedScale = 0.86f, onClick = onTogglePlayPause),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = isPlaying,
                    transitionSpec = {
                        (scaleIn(initialScale = 0.76f, animationSpec = spring(stiffness = Spring.StiffnessMedium)) + fadeIn(tween(120))) togetherWith
                            (scaleOut(targetScale = 0.76f, animationSpec = tween(100)) + fadeOut(tween(100)))
                    },
                    label = "PlayPauseMorph"
                ) { playing ->
                    Icon(
                        imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playing) "Pause" else "Play",
                        tint = Color.White,
                        modifier = Modifier.size(48.dp)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .springPressScale(pressedScale = 0.86f, onClick = onSkipNext),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.FastForward,
                    contentDescription = "Next",
                    tint = Color.White,
                    modifier = Modifier.size(38.dp)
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
                    .size(48.dp)
                    .springPressScale(pressedScale = 0.88f, onClick = onToggleLyricsPanel),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(lyricsBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lyrics,
                        contentDescription = "Lyrics",
                        tint = if (lyricsActive) Color(0xFF1A0E24) else Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .springPressScale(pressedScale = 0.88f, onClick = onShowAudioOutput),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Podcasts,
                    contentDescription = "Audio Output",
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(24.dp)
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
                    .size(48.dp)
                    .springPressScale(pressedScale = 0.88f, onClick = onToggleQueuePanel),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(queueBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = "Queue",
                        tint = if (queueActive) Color(0xFF1A0E24) else Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(24.dp)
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
private fun CircleIconButton(
    icon: ImageVector,
    tint: Color,
    contentDescription: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .springPressScale(pressedScale = 0.88f, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(18.dp))
        }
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
    modifier: Modifier = Modifier
) {
    val positionMs by positionMsFlow.collectAsStateWithLifecycle()
    AppleLyricsView(
        lyrics = lyrics,
        currentPositionMs = positionMs,
        onSeekTo = onSeekTo,
        hazeState = hazeState,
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
        if (audioInfo.isLossless || isUpgradingQuality) {
            AudioQualityBadge(
                formatLabel = if (audioInfo.codec.contains("FLAC", ignoreCase = true)) "FLAC" else "Lossless",
                sampleRateHz = audioInfo.sampleRateHz,
                bitDepth = audioInfo.bitDepth,
                isLossless = true,
                bitrateKbps = audioInfo.bitrateKbps,
                isUpgrading = isUpgradingQuality,
                compact = true
            )
        }
        Text(
            text = "-${formatTime((durationMs - positionMs).coerceAtLeast(0L))}",
            style = AuraTheme.typographyTokens.TabularTimestamp,
            color = Color.White.copy(alpha = 0.72f)
        )
    }
}

private fun formatTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "%d:%02d".format(min, sec)
}
