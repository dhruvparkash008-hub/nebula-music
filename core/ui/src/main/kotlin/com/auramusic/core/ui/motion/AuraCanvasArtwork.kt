package com.auramusic.core.ui.motion

import android.view.TextureView
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer

/**
 * Animated Spotify/Apple-style looping video artwork player, ported from
 * BitChord's `CanvasArtworkPlayer.kt`.
 * Uses a silent, focus-free ExoPlayer + TextureView and fades in smoothly
 * once the first video frame is rendered.
 */
@OptIn(UnstableApi::class)
@Composable
fun AuraCanvasArtwork(
    canvasUrl: String?,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    if (canvasUrl.isNullOrBlank()) return

    val context = LocalContext.current
    var firstFrameRendered by remember(canvasUrl) { mutableStateOf(false) }

    val player = remember(canvasUrl) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ONE
            volume = 0f
            videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING
            setMediaItem(MediaItem.fromUri(canvasUrl))
            prepare()
        }
    }

    LaunchedEffect(player, isPlaying) {
        player.playWhenReady = isPlaying
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                firstFrameRendered = true
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    val alpha by animateFloatAsState(
        targetValue = if (firstFrameRendered) 1f else 0f,
        animationSpec = tween(450),
        label = "canvas_alpha",
    )

    AndroidView(
        factory = { ctx ->
            FrameLayout(ctx).apply {
                val tv = TextureView(ctx).apply {
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
                addView(tv)
                player.setVideoTextureView(tv)
            }
        },
        modifier = modifier.alpha(alpha),
    )
}
