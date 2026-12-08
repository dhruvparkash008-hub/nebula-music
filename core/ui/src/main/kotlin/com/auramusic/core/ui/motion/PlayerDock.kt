package com.auramusic.core.ui.motion

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Shared screen-coordinate handoff between the MiniPlayer artwork and the
 * full NowPlayingSheet sleeve, matching BitChord's `PlayerDock` contract.
 */
@Stable
class PlayerDock(
    private val sheetOffsetProvider: () -> Float = { 0f },
) {
    var miniArt: LayoutCoordinates? by mutableStateOf(null)
        private set

    var miniArtCorner: Dp by mutableStateOf(8.dp)
        private set

    var sheetTravel: Float by mutableFloatStateOf(0f)

    var attached: Boolean by mutableStateOf(false)

    val coversMiniArt: Boolean by derivedStateOf {
        attached && openFraction() > 0f
    }

    fun reportMiniArt(coordinates: LayoutCoordinates, corner: Dp) {
        if (coordinates.isAttached) {
            miniArt = coordinates
            miniArtCorner = corner
        }
    }

    fun clearMiniArt(coordinates: LayoutCoordinates) {
        if (miniArt === coordinates) {
            miniArt = null
        }
    }

    fun miniArtOnScreen(): Rect? {
        val coords = miniArt?.takeIf { it.isAttached } ?: return null
        val size = coords.size
        if (size.width <= 0 || size.height <= 0) return null
        val topLeft = coords.localToScreen(Offset.Zero)
        val bottomRight = coords.localToScreen(Offset(size.width.toFloat(), size.height.toFloat()))
        return Rect(topLeft, bottomRight)
    }

    fun sheetOffset(): Float = sheetOffsetProvider()

    fun openFraction(): Float {
        if (sheetTravel <= 0f) return if (attached) 1f else 0f
        return (1f - sheetOffsetProvider() / sheetTravel).coerceIn(0f, 1f)
    }
}

val LocalPlayerDock = staticCompositionLocalOf<PlayerDock?> { null }

@Composable
fun Modifier.playerDockArt(
    dock: PlayerDock? = LocalPlayerDock.current,
    corner: Dp = 8.dp,
): Modifier {
    if (dock == null) return this
    var lastCoords by remember(dock) { mutableStateOf<LayoutCoordinates?>(null) }
    DisposableEffect(dock) {
        onDispose {
            lastCoords?.let { dock.clearMiniArt(it) }
            lastCoords = null
        }
    }
    return this
        .onGloballyPositioned { coords ->
            lastCoords = coords
            dock.reportMiniArt(coords, corner)
        }
        .graphicsLayer {
            alpha = if (dock.coversMiniArt) 0f else 1f
        }
}
