package com.auramusic.core.ui.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/**
 * Telegram / BitChord-style frosted-glass translucent top & bottom bars
 * powered by Haze, with graceful fallback when HazeState is null.
 */
@Composable
fun FrostedHazeBar(
    hazeState: HazeState?,
    modifier: Modifier = Modifier,
    tintColor: Color = Color(0x99120518),
    isTopBar: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val hazeModifier = if (hazeState != null) {
        Modifier.hazeEffect(
            state = hazeState,
            style = HazeStyle(
                backgroundColor = tintColor,
                tint = HazeTint(tintColor),
                blurRadius = 24.dp,
            )
        ) {
            inputScale = HazeInputScale.Fixed(0.33f)
        }
    } else {
        val colors = if (isTopBar) {
            listOf(tintColor, tintColor.copy(alpha = 0f))
        } else {
            listOf(tintColor.copy(alpha = 0f), tintColor)
        }
        Modifier.background(Brush.verticalGradient(colors))
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(hazeModifier),
        content = content
    )
}
