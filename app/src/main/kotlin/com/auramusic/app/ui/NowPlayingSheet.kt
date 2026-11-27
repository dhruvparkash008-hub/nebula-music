package com.auramusic.app.ui

import android.content.Context
import android.media.AudioManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.auramusic.app.AuraSettingsDataStore
import com.auramusic.core.model.ArtworkStyle
import com.auramusic.core.model.LyricsResult
import com.auramusic.core.model.PlaybackAudioInfo
import com.auramusic.core.model.SleepTimerOption
import com.auramusic.core.model.Track
import com.auramusic.core.ui.components.AuraArtwork
import com.auramusic.core.ui.components.TrackRow
import com.auramusic.core.ui.lyrics.AppleLyricsView
import com.auramusic.core.ui.motion.AnimatedPlayPauseButton
import com.auramusic.core.ui.motion.AnimatedSkipButton
import com.auramusic.core.ui.motion.AudioQualityBadge
import com.auramusic.core.ui.motion.AuraCanvasArtwork
import com.auramusic.core.ui.motion.MeshGradientBackground
import com.auramusic.core.ui.motion.PlayerSheetMotion
import com.auramusic.core.ui.reactbits.ElasticScrubber
import com.auramusic.core.ui.theme.AuraTheme
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

private enum class PlayerPanelMode { ARTWORK, LYRICS, QUEUE }

@Composable
fun NowPlayingSheet(
    track: Track,
    queue: List<Track> = emptyList(),
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    audioInfo: PlaybackAudioInfo,
    lyrics: LyricsResult?,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    playbackSpeed: Float = 1.0f,
    sleepTimerOption: SleepTimerOption = SleepTimerOption.OFF,
    isUpgradingQuality: Boolean = false,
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
    onMoreClick: () -> Unit = {},
    onSpeedChange: (Float) -> Unit = {},
    onSleepTimerSelect: (SleepTimerOption) -> Unit = {},
    onTranslateLyrics: () -> Unit = {},
    onShowStatsForNerds: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var panelMode by remember { mutableStateOf(PlayerPanelMode.ARTWORK) }
    val showLyrics = panelMode == PlayerPanelMode.LYRICS
    val hideVolumeBar by AuraSettingsDataStore.hideVolumeBar(context).collectAsState(initial = false)
    val animatedCanvas by AuraSettingsDataStore.animatedCanvas(context).collectAsState(initial = true)
    val showNerdStats by AuraSettingsDataStore.nerdStats(context).collectAsState(initial = false)
    var showRemainingTime by remember { mutableStateOf(false) }
    val hazeState = remember { HazeState() }
    val artworkStyle = AuraTheme.customization.artworkStyle
    val scope = rememberCoroutineScope()
    val sheetMotion = remember(scope) { PlayerSheetMotion(scope) }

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
    LaunchedEffect(Unit) {
        sheetMotion.open()
    }

    val artworkScale by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.90f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "artworkScale"
    )

    val vinylRotation by rememberInfiniteTransition(label = "vinylSpin").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "vinylAngle"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                translationY = if (sheetMotion.holding) sheetMotion.held else 0f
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
        MeshGradientBackground(
            artworkUrl = track.artworkUrl,
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(state = hazeState)
        )
        Image(
            painter = painterResource(id = com.auramusic.core.ui.R.drawable.bg_mandala_maroon),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = 0.22f }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Collapse",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.12f))
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = audioInfo.outputDeviceName,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = {
                        panelMode = if (panelMode == PlayerPanelMode.LYRICS) PlayerPanelMode.ARTWORK else PlayerPanelMode.LYRICS
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.Lyrics,
                            contentDescription = "Lyrics",
                            tint = if (panelMode == PlayerPanelMode.LYRICS) AuraTheme.colors.accent else Color.White.copy(alpha = 0.85f)
                        )
                    }
                    IconButton(onClick = {
                        panelMode = if (panelMode == PlayerPanelMode.QUEUE) PlayerPanelMode.ARTWORK else PlayerPanelMode.QUEUE
                    }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                            contentDescription = "Queue",
                            tint = if (panelMode == PlayerPanelMode.QUEUE) AuraTheme.colors.accent else Color.White.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(targetState = panelMode, label = "playerPanelToggle") { mode ->
                    when (mode) {
                        PlayerPanelMode.LYRICS -> {
                            AppleLyricsView(
                                lyrics = lyrics,
                                currentPositionMs = positionMs,
                                onSeekTo = onSeekTo,
                                hazeState = hazeState,
                                modifier = Modifier.fillMaxSize()
                            )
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
                                        color = Color(0xFFF5C26B),
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    )
                                }
                                itemsIndexed(queue) { index, qTrack ->
                                    TrackRow(
                                        track = qTrack,
                                        isPlaying = qTrack.id == track.id,
                                        onClick = { onPlayQueueTrack(index) },
                                        onMoreClick = {}
                                    )
                                }
                            }
                        }
                        PlayerPanelMode.ARTWORK -> {
                            val corner = when (artworkStyle) {
                                ArtworkStyle.ROUNDED_CARD -> 24.dp
                                ArtworkStyle.VINYL_SPIN -> 200.dp
                                ArtworkStyle.FULL_BLEED -> 6.dp
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(if (artworkStyle == ArtworkStyle.FULL_BLEED) 1f else 0.90f)
                                    .aspectRatio(1f)
                                    .graphicsLayer {
                                        scaleX = artworkScale
                                        scaleY = artworkScale
                                        if (artworkStyle == ArtworkStyle.VINYL_SPIN && isPlaying) {
                                            rotationZ = vinylRotation
                                        }
                                    }
                            ) {
                                AuraArtwork(
                                    artworkUrl = track.artworkUrl,
                                    contentDescription = track.title,
                                    cornerRadius = corner,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (animatedCanvas) {
                                    AuraCanvasArtwork(
                                        canvasUrl = null,
                                        isPlaying = isPlaying,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onUpgradeQuality) {
                    Icon(
                        imageVector = Icons.Rounded.HighQuality,
                        contentDescription = "Upgrade Quality",
                        tint = if (audioInfo.isLossless) AuraTheme.colors.losslessGold else Color.White
                    )
                }
                IconButton(onClick = onToggleLike) {
                    Icon(
                        imageVector = if (track.isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "Like",
                        tint = if (track.isLiked) AuraTheme.colors.accent else Color.White
                    )
                }
                IconButton(onClick = onMoreClick) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "More Options",
                        tint = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (AuraTheme.customization.showQualityBadges) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.clickable { onShowStatsForNerds() }) {
                        AudioQualityBadge(
                            formatLabel = audioInfo.codec,
                            sampleRateHz = audioInfo.sampleRateHz,
                            bitDepth = audioInfo.bitDepth,
                            isLossless = audioInfo.isLossless,
                            bitrateKbps = audioInfo.bitrateKbps,
                            isUpgrading = isUpgradingQuality
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.14f))
                            .clickable {
                                val nextSpeed = when {
                                    playbackSpeed < 1.0f -> 1.0f
                                    playbackSpeed < 1.25f -> 1.25f
                                    playbackSpeed < 1.5f -> 1.5f
                                    playbackSpeed < 2.0f -> 2.0f
                                    else -> 0.75f
                                }
                                onSpeedChange(nextSpeed)
                            }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "${"%.2f".format(playbackSpeed)}x",
                            style = AuraTheme.typographyTokens.TabularTimestamp,
                            color = Color.White
                        )
                    }
                    var showSleepMenu by remember { mutableStateOf(false) }
                    Box {
                        IconButton(
                            onClick = { showSleepMenu = true },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Timer,
                                contentDescription = "Sleep Timer",
                                tint = if (sleepTimerOption != SleepTimerOption.OFF) AuraTheme.colors.accent else Color.White.copy(alpha = 0.8f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        DropdownMenu(expanded = showSleepMenu, onDismissRequest = { showSleepMenu = false }) {
                            SleepTimerOption.entries.forEach { opt ->
                                DropdownMenuItem(
                                    text = { Text(opt.label) },
                                    onClick = {
                                        onSleepTimerSelect(opt)
                                        showSleepMenu = false
                                    }
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = onDownload,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = "Download",
                            tint = if (track.isDownloaded) AuraTheme.colors.losslessGold else Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (showLyrics) {
                        IconButton(
                            onClick = onTranslateLyrics,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Translate,
                                contentDescription = "AI Translate Lyrics",
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            if (showNerdStats) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${audioInfo.codec} • ${audioInfo.sampleRateHz / 1000.0} kHz • ${audioInfo.bitDepth}-bit • ${audioInfo.bitrateKbps} kbps • ${audioInfo.outputDeviceName}",
                    style = AuraTheme.typographyTokens.TabularTimestamp,
                    color = Color(0xFFF5C26B).copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            val safeDuration = durationMs.coerceAtLeast(1L)
            val seekFraction by remember(positionMs, safeDuration) {
                androidx.compose.runtime.derivedStateOf {
                    (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
                }
            }
            ElasticScrubber(
                value = seekFraction,
                onValueChange = { fraction -> onSeekTo((fraction * safeDuration).toLong()) },
                activeColor = Color.White,
                trackColor = Color.White.copy(alpha = 0.25f)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatTime(positionMs),
                    style = AuraTheme.typographyTokens.TabularTimestamp,
                    color = Color.White.copy(alpha = 0.7f)
                )
                Text(
                    text = if (showRemainingTime) {
                        "-${formatTime((durationMs - positionMs).coerceAtLeast(0L))}"
                    } else {
                        formatTime(durationMs)
                    },
                    style = AuraTheme.typographyTokens.TabularTimestamp,
                    color = Color.White.copy(alpha = 0.7f),
                    modifier = Modifier.clickable { showRemainingTime = !showRemainingTime }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onToggleShuffle) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (shuffleEnabled) AuraTheme.colors.accent else Color.White.copy(alpha = 0.65f)
                    )
                }
                AnimatedSkipButton(isNext = false, onClick = onSkipPrevious, iconSize = 34.dp)
                AnimatedPlayPauseButton(
                    isPlaying = isPlaying,
                    onClick = onTogglePlayPause,
                    buttonSize = 68.dp,
                    iconSize = 36.dp
                )
                AnimatedSkipButton(isNext = true, onClick = onSkipNext, iconSize = 34.dp)
                IconButton(onClick = onCycleRepeat) {
                    Icon(
                        imageVector = if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = "Repeat",
                        tint = if (repeatMode != Player.REPEAT_MODE_OFF) AuraTheme.colors.accent else Color.White.copy(alpha = 0.65f)
                    )
                }
            }

            if (!hideVolumeBar) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VolumeDown,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.size(18.dp)
                    )
                    Slider(
                        value = volumeLevel,
                        onValueChange = { level ->
                            volumeLevel = level
                            val targetVol = (level * maxVolume).toInt().coerceIn(0, maxVolume)
                            audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = Color(0xFFF5C26B),
                            activeTrackColor = Color(0xFFF5C26B),
                            inactiveTrackColor = Color.White.copy(alpha = 0.2f)
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

private fun formatTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "%d:%02d".format(min, sec)
}
