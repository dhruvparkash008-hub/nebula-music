package com.auramusic.core.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.ui.draw.blur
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
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.auramusic.core.model.Album
import com.auramusic.core.model.AudioSourceType
import com.auramusic.core.model.Playlist
import com.auramusic.core.model.Track
import com.auramusic.core.ui.glass.LiquidGlassSurface
import com.auramusic.core.ui.motion.AnimatedPlayPauseButton
import com.auramusic.core.ui.motion.AnimatedSkipButton
import com.auramusic.core.ui.motion.AudioQualityBadge
import com.auramusic.core.ui.motion.springPressScale
import com.auramusic.core.ui.theme.AuraTheme
import com.auramusic.core.ui.theme.AuraTypographyTokens
import com.auramusic.core.ui.theme.LocalUiCustomization
import dev.chrisbanes.haze.HazeState

private fun resolveHighResArtworkUrl(url: String?): String? {
    val clean = url?.trim()?.takeIf { it.isNotBlank() } ?: return null
    return when {
        clean.contains("googleusercontent.com") || clean.contains("ggpht.com") -> {
            "${clean.substringBefore("=")}=w1080-h1080-l90-rj"
        }
        clean.contains("i.ytimg.com") || clean.contains("img.youtube.com") -> {
            clean.substringBefore("?")
                .replace("/default.jpg", "/hq720.jpg")
                .replace("/mqdefault.jpg", "/hq720.jpg")
                .replace("/hqdefault.jpg", "/hq720.jpg")
                .replace("/sddefault.jpg", "/hq720.jpg")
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
    showSpecularBorder: Boolean = true
) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(cornerRadius)
    val highResUrl = remember(artworkUrl) { resolveHighResArtworkUrl(artworkUrl) }
    val request = remember(highResUrl, context) {
        ImageRequest.Builder(context)
            .data(highResUrl)
            .crossfade(250)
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
                cornerRadius = 12.dp,
                modifier = Modifier.fillMaxSize()
            )
            if (isPlaying) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x99240404)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = "Playing",
                        tint = AuraTheme.colors.losslessGold,
                        modifier = Modifier.size(24.dp)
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

        // Warm burgundy-maroon bottom scrim for crisp copper-ivory typography
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.42f to Color.Transparent,
                        1.0f to Color(0xEB240404)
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FloatingMiniPlayer(
    track: Track,
    isPlaying: Boolean,
    progress: Float,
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
    onSeekTo: (Long) -> Unit = {}
) {
    val interactionSource = remember { MutableInteractionSource() }
    val customization = LocalUiCustomization.current
    val auraColors = AuraTheme.colors
    val clampedProgress = progress.coerceIn(0f, 1f)

    val animatedHeight by animateDpAsState(
        targetValue = if (isCollapsed) 56.dp else 132.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "MiniPlayerHeight"
    )

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.CenterStart
    ) {
        val animatedWidth by animateDpAsState(
            targetValue = if (isCollapsed) 56.dp else maxWidth,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "MiniPlayerWidth"
        )

        LiquidGlassSurface(
            hazeState = hazeState,
            shape = RoundedCornerShape(28.dp),
            cornerRadius = 28.dp,
            tintColor = auraColors.glassFill,
            blurRadius = customization.glassBlurDp.dp,
            refractionStrength = customization.refractionStrength,
            modifier = Modifier
                .width(animatedWidth)
                .height(animatedHeight)
                .springPressScale(interactionSource = interactionSource, pressedScale = 0.98f)
                .pointerInput(onExpand) {
                    var totalDragY = 0f
                    detectVerticalDragGestures(
                        onDragStart = { totalDragY = 0f },
                        onVerticalDrag = { _, dragAmount -> totalDragY += dragAmount },
                        onDragEnd = { if (totalDragY < -32f) onExpand() }
                    )
                }
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onExpand
                )
        ) {
            AnimatedContent(
                targetState = isCollapsed,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "MiniPlayerCollapseContent"
            ) { collapsed ->
                if (collapsed) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        AuraArtwork(
                            artworkUrl = track.artworkUrl,
                            contentDescription = track.title,
                            cornerRadius = 24.dp,
                            modifier = Modifier.size(44.dp)
                        )
                        Canvas(modifier = Modifier.fillMaxSize().padding(3.dp)) {
                            drawArc(
                                color = auraColors.losslessGold,
                                startAngle = -90f,
                                sweepAngle = 360f * clampedProgress,
                                useCenter = false,
                                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                    }
                } else {
                    // Obsidian Music Pill Dock
                    Box(modifier = Modifier.fillMaxSize()) {
                        AsyncImage(
                            model = track.artworkUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .blur(22.dp)
                                .alpha(0.55f)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color(0x991A0808),
                                            Color(0xCC120404)
                                        )
                                    )
                                )
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            // Top row: output device + Media output pill
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Headphones,
                                        contentDescription = null,
                                        tint = Color(0xFFFFF2DE).copy(alpha = 0.85f),
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = outputDeviceName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFFFF2DE).copy(alpha = 0.85f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(Color.White.copy(alpha = 0.14f))
                                        .padding(horizontal = 10.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "Media output",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFFFF2DE)
                                    )
                                }
                            }

                            // Title + Artist
                            Column {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color(0xFFFFF2DE),
                                    maxLines = 1,
                                    modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE)
                                )
                                Text(
                                    text = track.artist,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFFFF2DE).copy(alpha = 0.72f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            // Progress bar + timestamps + transport controls
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(Color.White.copy(alpha = 0.22f))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(clampedProgress)
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(auraColors.losslessGold)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = formatDurationMs(positionMs),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFFFF2DE).copy(alpha = 0.65f)
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (track.isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                            contentDescription = "Like",
                                            tint = if (track.isLiked) auraColors.losslessGold else Color(0xFFFFF2DE),
                                            modifier = Modifier
                                                .size(20.dp)
                                                .clickable { onToggleLike() }
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.SkipPrevious,
                                            contentDescription = "Previous",
                                            tint = Color(0xFFFFF2DE),
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clickable { onSkipPrevious() }
                                        )
                                        Icon(
                                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                            contentDescription = "Play/Pause",
                                            tint = Color(0xFFFFF2DE),
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clickable { onTogglePlayPause() }
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.SkipNext,
                                            contentDescription = "Next",
                                            tint = Color(0xFFFFF2DE),
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clickable { onSkipNext() }
                                        )
                                    }
                                    Text(
                                        text = formatDurationMs(durationMs),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFFFF2DE).copy(alpha = 0.65f)
                                    )
                                }
                            }
                        }
                    }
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
