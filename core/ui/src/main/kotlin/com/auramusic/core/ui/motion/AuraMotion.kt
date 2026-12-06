package com.auramusic.core.ui.motion

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.auramusic.core.ui.reactbits.ShinyText
import com.auramusic.core.ui.theme.AuraTheme
import com.auramusic.core.ui.theme.AuraTypographyTokens
import kotlinx.coroutines.launch

/**
 * Centralized Nebula motion tokens (durations & Apple-calibrated spring presets).
 */
@Composable
fun rememberReduceMotion(): Boolean {
    val context = androidx.compose.ui.platform.LocalContext.current
    return remember(context) {
        android.provider.Settings.Global.getFloat(
            context.contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        ) == 0f
    }
}

object NebulaMotion {
    const val MICRO_MS = 140
    const val CONTROL_MS = 200
    const val SHEET_MS = 300
    const val PAGE_MS = 360

    fun <T> snappySpring() = spring<T>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium
    )

    fun <T> gentleSpring() = spring<T>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow
    )

    fun <T> releaseSpring() = spring<T>(
        dampingRatio = Spring.DampingRatioLowBouncy,
        stiffness = Spring.StiffnessMediumLow
    )
}

/**
 * Tactile Apple Music–style card/button press scale driven by [interactionSource].
 * Reads [scaleState.value] inside [graphicsLayer] so pressing never recomposes children.
 */
fun Modifier.springPressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.95f,
    enabled: Boolean = true
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scaleState = animateFloatAsState(
        targetValue = if (enabled && isPressed) pressedScale else 1f,
        animationSpec = NebulaMotion.snappySpring(),
        label = "SpringPressScale"
    )
    this.graphicsLayer {
        val s = scaleState.value
        scaleX = s
        scaleY = s
    }
}

/**
 * Convenience overload that wires [springPressScale] with a clickable [onClick] handler.
 */
fun Modifier.springPressScale(
    pressedScale: Float = 0.95f,
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    this
        .springPressScale(
            interactionSource = interactionSource,
            pressedScale = pressedScale,
            enabled = enabled
        )
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = onClick
        )
}

@Composable
fun AnimatedPlayPauseButton(
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    buttonSize: Dp = 44.dp,
    iconSize: Dp = 26.dp,
    containerColor: Color = Color.White.copy(alpha = 0.14f),
    contentColor: Color = Color.White
) {
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .size(buttonSize)
            .springPressScale(interactionSource = interactionSource, pressedScale = 0.88f)
            .clip(CircleShape)
            .background(containerColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = isPlaying,
            transitionSpec = {
                (scaleIn(
                    initialScale = 0.72f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                ) + fadeIn(tween(140))) togetherWith (scaleOut(
                    targetScale = 0.72f,
                    animationSpec = tween(110)
                ) + fadeOut(tween(110)))
            },
            label = "PlayPauseMorph"
        ) { playing ->
            Icon(
                imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (playing) "Pause" else "Play",
                tint = contentColor,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

@Composable
fun AnimatedSkipButton(
    isNext: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    buttonSize: Dp = 40.dp,
    iconSize: Dp = 26.dp,
    tint: Color = Color.White
) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val interactionSource = remember { MutableInteractionSource() }
    val nudgeX = remember { Animatable(0f) }

    Box(
        modifier = modifier
            .size(buttonSize)
            .springPressScale(interactionSource = interactionSource, pressedScale = 0.86f)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    scope.launch {
                        val direction = if (isNext) 1f else -1f
                        nudgeX.snapTo(0f)
                        nudgeX.animateTo(
                            targetValue = direction * 14f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessHigh
                            )
                        )
                        nudgeX.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            )
                        )
                    }
                    onClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (isNext) Icons.Rounded.SkipNext else Icons.Rounded.SkipPrevious,
            contentDescription = if (isNext) "Next" else "Previous",
            tint = tint,
            modifier = Modifier
                .size(iconSize)
                .graphicsLayer {
                    translationX = nudgeX.value
                }
        )
    }
}

@Composable
fun AudioQualityBadge(
    formatLabel: String,
    sampleRateHz: Int,
    bitDepth: Int,
    isLossless: Boolean,
    modifier: Modifier = Modifier,
    bitrateKbps: Int = 0,
    compact: Boolean = false,
    isUpgrading: Boolean = false
) {
    val gold = Color(0xFFFFD56B)
    val accent = if (isUpgrading || isLossless) gold else AuraTheme.colors.textSecondary
    val bgColor = if (isUpgrading || isLossless) {
        gold.copy(alpha = 0.16f)
    } else {
        Color.White.copy(alpha = 0.08f)
    }
    val borderColor = if (isUpgrading || isLossless) {
        gold.copy(alpha = 0.45f)
    } else {
        Color.White.copy(alpha = 0.14f)
    }

    val text = remember(formatLabel, sampleRateHz, bitDepth, isLossless, bitrateKbps, compact, isUpgrading) {
        when {
            isUpgrading -> "UPGRADING QUALITY..."
            isLossless -> {
                val khz = if (sampleRateHz % 1000 == 0) {
                    "${sampleRateHz / 1000}kHz"
                } else {
                    String.format(java.util.Locale.US, "%.1fkHz", sampleRateHz / 1000f)
                }
                if (compact) "LOSSLESS" else "LOSSLESS • ${formatLabel.uppercase()} ${bitDepth}-bit/$khz"
            }
            else -> {
                val kbps = if (bitrateKbps > 0) " ${bitrateKbps}kbps" else ""
                "${formatLabel.uppercase()}$kbps"
            }
        }
    }

    AnimatedContent(
        targetState = Triple(isUpgrading, isLossless, text),
        transitionSpec = {
            (fadeIn(tween(220)) + scaleIn(initialScale = 0.92f, animationSpec = tween(220)))
                .togetherWith(fadeOut(tween(150)) + scaleOut(targetScale = 0.92f, animationSpec = tween(150)))
        },
        label = "QualityBadgeMorph",
        modifier = modifier
    ) { (upgrading, lossless, labelText) ->
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(bgColor)
                .border(width = 0.75.dp, color = borderColor, shape = RoundedCornerShape(8.dp))
                .padding(horizontal = if (compact) 6.dp else 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (upgrading || lossless) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = gold,
                    modifier = Modifier.size(12.dp)
                )
                ShinyText(
                    text = labelText,
                    baseColor = gold,
                    shineColor = Color.White,
                    style = AuraTypographyTokens.AudioBadge,
                    durationMs = if (upgrading) 1200 else 2400
                )
            } else {
                Text(
                    text = labelText,
                    color = accent,
                    style = AuraTypographyTokens.AudioBadge,
                    maxLines = 1
                )
            }
        }
    }
}
