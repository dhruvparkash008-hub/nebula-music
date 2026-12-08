package com.auramusic.core.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import com.auramusic.core.ui.glass.GlassComponent
import com.auramusic.core.ui.glass.LocalEchoGlassSettings
import com.auramusic.core.ui.glass.resolvedTextColor
import com.auramusic.core.ui.motion.LocalPlayerDock
import com.auramusic.core.ui.motion.playerDockArt
import kotlinx.coroutines.launch
import kotlin.math.sqrt
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import kotlin.math.abs
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import com.auramusic.core.model.Album
import com.auramusic.core.model.AudioSourceType
import com.auramusic.core.model.Playlist
import com.auramusic.core.model.Track
import com.auramusic.core.ui.glass.LiquidGlassSurface
import com.auramusic.core.ui.motion.AnimatedPlayPauseButton
import com.auramusic.core.ui.motion.AnimatedSkipButton
import com.auramusic.core.ui.motion.AudioQualityBadge
import com.auramusic.core.ui.motion.DotMatrixEqualizer
import com.auramusic.core.ui.motion.springPressScale
import com.auramusic.core.ui.theme.AuraTheme
import com.auramusic.core.ui.theme.AuraTypographyTokens
import com.auramusic.core.ui.theme.LocalUiCustomization
import dev.chrisbanes.haze.HazeState

private fun resolveHighResArtworkUrl(url: String?, decodeSizePx: Int): String? {
    val clean = url?.trim()?.takeIf { it.isNotBlank() } ?: return null
    return when {
        clean.contains("googleusercontent.com") || clean.contains("ggpht.com") -> {
            val targetDim = when {
                decodeSizePx <= 320 -> 300
                decodeSizePx > 512 -> 1080
                else -> 544
            }
            "${clean.substringBefore("=")}=w$targetDim-h$targetDim-l90-rj"
        }
        clean.contains("i.ytimg.com") || clean.contains("img.youtube.com") -> {
            if (decodeSizePx <= 320) {
                clean
            } else {
                clean.substringBefore("?")
                    .replace("/default.jpg", "/hq720.jpg")
                    .replace("/mqdefault.jpg", "/hq720.jpg")
                    .replace("/hqdefault.jpg", "/hq720.jpg")
                    .replace("/sddefault.jpg", "/hq720.jpg")
            }
        }
        else -> clean
    }
}

@Composable
fun AuraArtwork(
    artworkUrl: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp,
    showSpecularBorder: Boolean = true,
    decodeSizePx: Int = 512
) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(cornerRadius)
    val highResUrl = remember(artworkUrl, decodeSizePx) { resolveHighResArtworkUrl(artworkUrl, decodeSizePx) }
    val request = remember(highResUrl, context, decodeSizePx) {
        ImageRequest.Builder(context)
            .data(highResUrl)
            .size(decodeSizePx)
            .allowHardware(true)
            .crossfade(200)
            .build()
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(AuraTheme.colors.surfaceCardElevated)
            .then(
                if (showSpecularBorder) {
                    Modifier.border(
                        width = 0.75.dp,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.24f),
                                Color.White.copy(alpha = 0.04f)
                            )
                        ),
                        shape = shape
                    )
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = AuraTheme.colors.textTertiary,
            modifier = Modifier.size(22.dp)
        )
        if (!artworkUrl.isNullOrBlank()) {
            AsyncImage(
                model = request,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun TrackRow(
    track: Track,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isPlaying: Boolean = false,
    onToggleLike: (() -> Unit)? = null,
    onMoreClick: (() -> Unit)? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val showQualityBadges = LocalUiCustomization.current.showQualityBadges
    val isLossless = track.sourceType == AudioSourceType.LOCAL_FLAC ||
        track.sourceType == AudioSourceType.LOSSLESS_PROVIDER ||
        track.formatLabel.equals("FLAC", ignoreCase = true) ||
        track.bitDepth > 16

    Row(
        modifier = modifier
            .fillMaxWidth()
            .springPressScale(interactionSource = interactionSource, pressedScale = 0.97f)
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (isPlaying) AuraTheme.colors.crimsonAccent.copy(alpha = 0.16f)
                else AuraTheme.colors.surfaceCard.copy(alpha = 0.52f)
            )
            .border(
                width = if (isPlaying) 0.9.dp else 0.5.dp,
                color = if (isPlaying) AuraTheme.colors.losslessGold.copy(alpha = 0.55f) else AuraTheme.colors.dividerSubtle,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(54.dp), contentAlignment = Alignment.Center) {
            AuraArtwork(
                artworkUrl = track.artworkUrl,
                contentDescription = track.title,
                cornerRadius = 14.dp,
                decodeSizePx = 256,
                modifier = Modifier.fillMaxSize()
            )
            if (isPlaying) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x99060510)),
                    contentAlignment = Alignment.Center
                ) {
                    DotMatrixEqualizer(
                        isPlaying = true,
                        color = Color(0xFFA78BFA),
                        size = 20.dp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = if (isPlaying) FontWeight.Bold else FontWeight.SemiBold
                ),
                color = if (isPlaying) AuraTheme.colors.crimsonAccent else AuraTheme.colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (track.isDownloaded) {
                    Icon(
                        imageVector = Icons.Rounded.DownloadDone,
                        contentDescription = "Downloaded",
                        tint = AuraTheme.colors.crimsonAccent,
                        modifier = Modifier.size(13.dp)
                    )
                }
                Text(
                    text = track.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = AuraTheme.colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }
        }

        if (track.durationMs > 0L) {
            Text(
                text = formatDurationMs(track.durationMs),
                style = AuraTypographyTokens.TabularTimestamp,
                color = AuraTheme.colors.textTertiary,
                modifier = Modifier.padding(horizontal = 6.dp)
            )
        }

        if (onToggleLike != null) {
            IconButton(
                onClick = onToggleLike,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = if (track.isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (track.isLiked) "Unlike" else "Like",
                    tint = if (track.isLiked) AuraTheme.colors.crimsonAccent else AuraTheme.colors.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        if (onMoreClick != null) {
            IconButton(
                onClick = onMoreClick,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "More options",
                    tint = AuraTheme.colors.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun AlbumCard(
    album: Album,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cardWidth: Dp = 156.dp
) {
    val interactionSource = remember { MutableInteractionSource() }
    val cardCornerRadius = LocalUiCustomization.current.cardCornerRadiusDp.dp

    Column(
        modifier = modifier
            .width(cardWidth)
            .springPressScale(interactionSource = interactionSource, pressedScale = 0.95f)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        AuraArtwork(
            artworkUrl = album.artworkUrl,
            contentDescription = album.title,
            cornerRadius = cardCornerRadius,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = album.title,
            style = MaterialTheme.typography.titleSmall,
            color = AuraTheme.colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Text(
            text = if (album.year.isNotBlank()) "${album.artist} • ${album.year}" else album.artist,
            style = MaterialTheme.typography.bodySmall,
            color = AuraTheme.colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun PlaylistHeroCard(
    playlist: Playlist,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cardWidth: Dp = 240.dp
) {
    val interactionSource = remember { MutableInteractionSource() }
    val cardCornerRadius = LocalUiCustomization.current.cardCornerRadiusDp.dp
    val shape = RoundedCornerShape(cardCornerRadius)

    Box(
        modifier = modifier
            .width(cardWidth)
            .aspectRatio(0.86f)
            .springPressScale(interactionSource = interactionSource, pressedScale = 0.96f)
            .clip(shape)
            .border(
                width = 0.9.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        AuraTheme.colors.losslessGold.copy(alpha = 0.45f),
                        AuraTheme.colors.crimsonAccent.copy(alpha = 0.14f)
                    )
                ),
                shape = shape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        AuraArtwork(
            artworkUrl = playlist.artworkUrl,
            contentDescription = playlist.title,
            cornerRadius = cardCornerRadius,
            showSpecularBorder = false,
            modifier = Modifier.fillMaxSize()
        )

        // Obsidian bottom scrim for crisp typography
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.42f to Color.Transparent,
                        1.0f to AuraTheme.colors.obsidian.copy(alpha = 0.88f)
                    )
                )
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = playlist.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (playlist.description.isNotBlank()) {
                Text(
                    text = playlist.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = AuraTheme.colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private const val MINI_PULL_BIAS = 1.5f
private val MINI_SWIPE_THRESHOLD = 72.dp
private val MINI_PULL_LIFT_EASE = 72.dp
private const val MINI_PULL_LIFT_RATE = 0.5f
private const val MINI_SWIPE_RESISTANCE = 0.45f
private val TRANSPORT_GAP = 8.dp

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FloatingMiniPlayer(
    track: Track,
    isPlaying: Boolean,
    progress: Float = 0f,
    hazeState: HazeState?,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
    isCollapsed: Boolean = false,
    positionMs: Long = 0L,
    durationMs: Long = track.durationMs,
    outputDeviceName: String = "Phone Speaker",
    onSkipPrevious: () -> Unit = {},
    onToggleLike: () -> Unit = {},
    onSeekTo: (Long) -> Unit = {},
    onPullDrag: (Float) -> Unit = {},
    onPullRelease: (Float) -> Unit = {},
) {
    val interactionSource = remember { MutableInteractionSource() }
    val customization = LocalUiCustomization.current
    val echoGlass = LocalEchoGlassSettings.current
    val auraColors = AuraTheme.colors
    val playerDock = LocalPlayerDock.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val pillShape = RoundedCornerShape(percent = 50)
    val defaultPrimary = if (auraColors.isLight) auraColors.textPrimary else Color.White
    val primaryTextColor = echoGlass.resolvedTextColor(defaultPrimary)
    val secondaryTextColor = primaryTextColor.copy(alpha = 0.70f)

    var pullLiftPx by remember { mutableFloatStateOf(0f) }
    var swipeOffsetPx by remember { mutableFloatStateOf(0f) }
    val swipeThresholdPx = with(density) { MINI_SWIPE_THRESHOLD.toPx() }
    val pullEasePx = with(density) { MINI_PULL_LIFT_EASE.toPx() }

    val currentOnExpand by rememberUpdatedState(onExpand)
    val currentOnSkipNext by rememberUpdatedState(onSkipNext)
    val currentOnSkipPrevious by rememberUpdatedState(onSkipPrevious)
    val currentOnPullDrag by rememberUpdatedState(onPullDrag)
    val currentOnPullRelease by rememberUpdatedState(onPullRelease)
    val currentHapticsEnabled by rememberUpdatedState(customization.hapticFeedbackEnabled)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationY = -pullLiftPx
                translationX = swipeOffsetPx
            },
        contentAlignment = Alignment.CenterStart
    ) {
        LiquidGlassSurface(
            hazeState = hazeState,
            shape = pillShape,
            cornerRadius = 28.dp,
            refractionStrength = customization.refractionStrength,
            glassComponent = GlassComponent.MINI_PLAYER,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .springPressScale(interactionSource = interactionSource, pressedScale = 0.985f)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val velocityTracker = VelocityTracker()
                        velocityTracker.addPosition(down.uptimeMillis, down.position)
                        var totalDx = 0f
                        var totalDy = 0f
                        var lockedVertical = false
                        var lockedHorizontal = false
                        var pulledTotal = 0f
                        var crossedSwipeThreshold = false
                        drag(down.id) { change ->
                            val delta = change.positionChange()
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            totalDx += delta.x
                            totalDy += delta.y
                            if (!lockedVertical && !lockedHorizontal) {
                                if (abs(totalDx) > viewConfiguration.touchSlop || abs(totalDy) > viewConfiguration.touchSlop) {
                                    if (totalDy < 0f && abs(totalDx) < -totalDy * MINI_PULL_BIAS) {
                                        lockedVertical = true
                                    } else if (abs(totalDx) > abs(totalDy)) {
                                        lockedHorizontal = true
                                    }
                                }
                            }
                            if (lockedVertical) {
                                change.consume()
                                currentOnPullDrag(delta.y)
                                pulledTotal = (pulledTotal - delta.y).coerceAtLeast(0f)
                                pullLiftPx = if (pullEasePx > 0f) {
                                    MINI_PULL_LIFT_RATE * 2f * pullEasePx * (sqrt(1f + pulledTotal / pullEasePx) - 1f)
                                } else {
                                    0f
                                }
                            } else if (lockedHorizontal) {
                                change.consume()
                                swipeOffsetPx = totalDx * MINI_SWIPE_RESISTANCE
                                val nowCrossed = abs(totalDx) >= swipeThresholdPx
                                if (nowCrossed && !crossedSwipeThreshold) {
                                    crossedSwipeThreshold = true
                                    if (currentHapticsEnabled) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                } else if (!nowCrossed) {
                                    crossedSwipeThreshold = false
                                }
                            }
                        }
                        if (lockedVertical) {
                            val vy = velocityTracker.calculateVelocity().y
                            currentOnPullRelease(vy)
                            val startLift = pullLiftPx
                            scope.launch {
                                animate(
                                    initialValue = startLift,
                                    targetValue = 0f,
                                    animationSpec = spring(
                                        dampingRatio = 0.65f,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                ) { value, _ ->
                                    pullLiftPx = value
                                }
                            }
                        } else if (lockedHorizontal) {
                            if (totalDx <= -swipeThresholdPx) {
                                currentOnSkipNext()
                            } else if (totalDx >= swipeThresholdPx) {
                                currentOnSkipPrevious()
                            }
                            val startSwipe = swipeOffsetPx
                            scope.launch {
                                animate(
                                    initialValue = startSwipe,
                                    targetValue = 0f,
                                    animationSpec = spring(
                                        dampingRatio = 0.72f,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                ) { value, _ ->
                                    swipeOffsetPx = value
                                }
                            }
                        }
                    }
                }
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = { currentOnExpand() }
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .playerDockArt(dock = playerDock, corner = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AuraArtwork(
                        artworkUrl = track.artworkUrl,
                        contentDescription = track.title,
                        cornerRadius = 8.dp,
                        decodeSizePx = 256,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (isPlaying) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0x55060510)),
                            contentAlignment = Alignment.Center
                        ) {
                            DotMatrixEqualizer(
                                isPlaying = true,
                                color = Color.White,
                                size = 14.dp
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = primaryTextColor,
                        maxLines = 1,
                        modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE)
                    )
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                        color = secondaryTextColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Play / Pause with 32dp glyph & spring press
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .springPressScale(pressedScale = 0.86f, onClick = onTogglePlayPause),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = primaryTextColor,
                        modifier = Modifier.size(32.dp)
                    )
                }

                Spacer(modifier = Modifier.width(TRANSPORT_GAP))

                // Skip Next with 25dp glyph (scaleY = 0.85f) & spring press
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .springPressScale(pressedScale = 0.86f, onClick = onSkipNext),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next",
                        tint = primaryTextColor.copy(alpha = 0.88f),
                        modifier = Modifier
                            .size(25.dp)
                            .graphicsLayer { scaleY = 0.85f }
                    )
                }
            }
        }
    }
}

private fun formatDurationMs(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "%d:%02d".format(minutes, seconds)
}
