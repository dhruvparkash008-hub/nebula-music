package com.auramusic.core.ui.reactbits

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.auramusic.core.ui.theme.AuraTheme
import com.auramusic.core.ui.theme.LocalUiCustomization
import kotlinx.coroutines.launch
import kotlin.math.exp

/**
 * Translated from `react-bits/ElasticSlider` + `apple-design` 1:1 tracking & rubber-banding.
 * - Expands track thickness smoothly on touch (`6.dp -> 12.dp`)
 * - Rubber-bands gently if dragged past 0% or 100% (`2 * (1/(1+e^(-d/L)) - 0.5) * L`)
 * - Interruptible spring recovery on release
 */
@Composable
fun ElasticScrubber(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    onValueChangeFinished: ((Float) -> Unit)? = null,
    activeColor: Color = Color.White,
    trackColor: Color = Color.White.copy(alpha = 0.24f),
    restThickness: Dp = 7.dp,
    activeThickness: Dp = 12.dp
) {
    val haptics = LocalHapticFeedback.current
    val customization = LocalUiCustomization.current
    val scope = rememberCoroutineScope()

    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(value.coerceIn(0f, 1f)) }
    val overshoot = remember { Animatable(0f) }

    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnValueChangeFinished by rememberUpdatedState(onValueChangeFinished)
    val currentHapticsEnabled by rememberUpdatedState(customization.hapticFeedbackEnabled)

    val animatedThickness by animateDpAsState(
        targetValue = if (isDragging) activeThickness else restThickness,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "ElasticThicknessDp"
    )

    val displayFraction = if (isDragging) dragFraction else value.coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val width = size.width.toFloat().coerceAtLeast(1f)
                    isDragging = true
                    dragFraction = (down.position.x / width).coerceIn(0f, 1f)
                    currentOnValueChange(dragFraction)
                    if (currentHapticsEnabled) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }

                    var rawNext = dragFraction
                    var canceled = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                        if (change == null || !change.pressed) {
                            break
                        }
                        if (change.isConsumed) {
                            canceled = true
                            break
                        }
                        val dx = change.positionChange().x
                        if (dx != 0f) {
                            change.consume()
                            rawNext += dx / width
                            dragFraction = rawNext.coerceIn(0f, 1f)
                            currentOnValueChange(dragFraction)

                            // React-bits rubber() curve when pulling past 0 or 1
                            val over = when {
                                rawNext < 0f -> rawNext * 42f
                                rawNext > 1f -> (rawNext - 1f) * 42f
                                else -> 0f
                            }
                            if (over != 0f) {
                                val limit = 14f
                                val damped = 2f * (1f / (1f + exp(-over / limit)) - 0.5f) * limit
                                scope.launch { overshoot.snapTo(damped) }
                            } else if (overshoot.value != 0f) {
                                scope.launch { overshoot.snapTo(0f) }
                            }
                        }
                    }

                    isDragging = false
                    if (!canceled) {
                        currentOnValueChangeFinished?.invoke(dragFraction)
                    }
                    scope.launch {
                        overshoot.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(
                                dampingRatio = 0.72f,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(animatedThickness)
                .graphicsLayer {
                    translationX = overshoot.value
                }
        ) {
            val radius = size.height / 2f
            drawRoundRect(
                color = trackColor,
                topLeft = Offset.Zero,
                size = size,
                cornerRadius = CornerRadius(radius, radius)
            )
            val fillWidth = (size.width * displayFraction).coerceIn(0f, size.width)
            if (fillWidth > 0f) {
                drawRoundRect(
                    color = activeColor,
                    topLeft = Offset.Zero,
                    size = Size(fillWidth, size.height),
                    cornerRadius = CornerRadius(radius, radius)
                )
            }
        }
    }
}

/**
 * Translated from `react-bits/ShinyText` — subtle specular light sweep across high-emphasis labels.
 */
@Composable
fun ShinyText(
    text: String,
    modifier: Modifier = Modifier,
    baseColor: Color = AuraTheme.colors.losslessGold,
    shineColor: Color = Color.White,
    style: TextStyle = LocalTextStyle.current,
    fontWeight: FontWeight? = null,
    maxLines: Int = 1,
    durationMs: Int = 2600
) {
    val reduceMotion = com.auramusic.core.ui.motion.rememberReduceMotion()
    val progressState = if (reduceMotion) {
        null
    } else {
        val transition = rememberInfiniteTransition(label = "ShinyText")
        transition.animateFloat(
            initialValue = -0.4f,
            targetValue = 1.4f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = durationMs, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "ShinySweep"
        )
    }

    Text(
        text = text,
        modifier = modifier
            .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                val p = progressState?.value ?: return@drawWithContent
                val sweepBrush = Brush.linearGradient(
                    colorStops = arrayOf(
                        (p - 0.25f).coerceIn(0f, 1f) to baseColor,
                        p.coerceIn(0f, 1f) to shineColor,
                        (p + 0.25f).coerceIn(0f, 1f) to baseColor
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(size.width, 0f)
                )
                drawRect(brush = sweepBrush, blendMode = androidx.compose.ui.graphics.BlendMode.SrcAtop)
            },
        style = style.copy(color = baseColor),
        fontWeight = fontWeight,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis
    )
}

/**
 * Translated from `react-bits/SpotlightCard` — touch-reactive radial spotlight glow & specular rim.
 */
fun Modifier.spotlightCard(
    spotlightColor: Color = Color.White,
    cornerRadius: Dp = 16.dp,
    intensity: Float = 0.16f
): Modifier = composed {
    var pointerPos by remember { mutableStateOf<Offset?>(null) }
    val glowAlpha by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (pointerPos != null) intensity else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "SpotlightAlpha"
    )

    this
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull()
                    if (change != null && change.pressed) {
                        pointerPos = change.position
                    } else {
                        pointerPos = null
                    }
                }
            }
        }
        .drawBehind {
            val pos = pointerPos
            if (pos != null && glowAlpha > 0.005f) {
                val r = size.maxDimension * 0.65f
                drawRoundRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            spotlightColor.copy(alpha = glowAlpha),
                            Color.Transparent
                        ),
                        center = pos,
                        radius = r
                    ),
                    cornerRadius = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx())
                )
                drawRoundRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            spotlightColor.copy(alpha = glowAlpha * 1.8f),
                            Color.Transparent
                        ),
                        center = pos,
                        radius = r * 0.75f
                    ),
                    cornerRadius = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx()),
                    style = Stroke(width = 1.2.dp.toPx())
                )
            }
        }
}

/**
 * Translated from `react-bits/GradualBlur` — soft vertical edge fade so scrolling content
 * dissolves cleanly under the status bar and floating Liquid Glass controls.
 */
@Composable
fun GradualEdgeFade(
    color: Color = AuraTheme.colors.background,
    topHeight: Dp = 28.dp,
    bottomHeight: Dp = 96.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithContent {
                drawContent()
                val topPx = topHeight.toPx()
                val bottomPx = bottomHeight.toPx()
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(color.copy(alpha = 0.85f), Color.Transparent),
                        startY = 0f,
                        endY = topPx
                    ),
                    size = Size(size.width, topPx)
                )
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, color.copy(alpha = 0.92f)),
                        startY = size.height - bottomPx,
                        endY = size.height
                    ),
                    topLeft = Offset(0f, size.height - bottomPx),
                    size = Size(size.width, bottomPx)
                )
            }
    )
}
