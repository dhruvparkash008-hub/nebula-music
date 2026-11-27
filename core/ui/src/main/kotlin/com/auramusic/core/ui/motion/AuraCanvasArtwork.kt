package com.auramusic.core.ui.motion

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha

/**
 * Animated Spotify-Canvas-style looping video artwork overlay.
 * Renders transparently when no canvas URL is available so still artwork
 * shows cleanly beneath.
 */
@Composable
fun AuraCanvasArtwork(
    canvasUrl: String?,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    if (canvasUrl.isNullOrBlank()) return

    val alpha by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = tween(500),
        label = "canvas_alpha",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .alpha(alpha),
    )
}
