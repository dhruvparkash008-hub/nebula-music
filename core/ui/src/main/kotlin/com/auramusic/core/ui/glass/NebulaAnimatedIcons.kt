package com.auramusic.core.ui.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Custom animated vector icons crafted from scratch in Compose Canvas,
 * ported from animateicons (Lucide) keyframe & spring choreography.
 */
@Composable
fun NebulaAnimatedHomeIcon(
    active: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp
) {
    val anim = remember { Animatable(if (active) 1f else 0f) }
    LaunchedEffect(active) {
        if (active) {
            anim.snapTo(0f)
            anim.animateTo(
                1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        } else {
            anim.animateTo(0f, animationSpec = tween(180))
        }
    }

    val housePath = remember { Path() }
    val doorPath = remember { Path() }
    Canvas(modifier = modifier.size(size)) {
        val p = anim.value
        val u = this.size.minDimension / 24f
        val stroke = Stroke(width = 2.0f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val bounceScale = if (active) 1f + 0.08f * sin(p * PI).toFloat() else 1f
        scale(bounceScale, bounceScale, pivot = Offset(12f * u, 16f * u)) {
            housePath.reset()
            housePath.apply {
                moveTo(3f * u, 10.5f * u)
                lineTo(12f * u, 3.2f * u)
                lineTo(21f * u, 10.5f * u)
                lineTo(21f * u, 19.5f * u)
                cubicTo(21f * u, 20.5f * u, 20.2f * u, 21f * u, 19.2f * u, 21f * u)
                lineTo(4.8f * u, 21f * u)
                cubicTo(3.8f * u, 21f * u, 3f * u, 20.5f * u, 3f * u, 19.5f * u)
                close()
            }
            drawPath(housePath, color = tint, style = stroke)

            // Animated door reveal (from lu-house doorVariants)
            val doorRise = (0.35f + 0.65f * p).coerceIn(0.2f, 1f)
            val doorTop = 21f - 8f * doorRise
            doorPath.reset()
            doorPath.apply {
                moveTo(9.2f * u, 21f * u)
                lineTo(9.2f * u, doorTop * u)
                lineTo(14.8f * u, doorTop * u)
                lineTo(14.8f * u, 21f * u)
            }
            drawPath(doorPath, color = tint, style = stroke)
        }
    }
}

@Composable
fun NebulaAnimatedExploreIcon(
    active: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp
) {
    val needleAngle = remember { Animatable(0f) }
    LaunchedEffect(active) {
        if (active) {
            needleAngle.snapTo(0f)
            needleAngle.animateTo(
                180f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessLow
                )
            )
        } else {
            needleAngle.animateTo(0f, animationSpec = tween(220))
        }
    }

    Canvas(modifier = modifier.size(size)) {
        val u = this.size.minDimension / 24f
        val c = Offset(12f * u, 12f * u)
        val stroke = Stroke(width = 2.0f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawCircle(color = tint, radius = 9.5f * u, center = c, style = stroke)

        rotate(needleAngle.value, pivot = c) {
            val needle = Path().apply {
                moveTo(16.2f * u, 7.8f * u)
                lineTo(14.1f * u, 14.1f * u)
                lineTo(7.8f * u, 16.2f * u)
                lineTo(9.9f * u, 9.9f * u)
                close()
            }
            drawPath(needle, color = tint, style = stroke)
        }
    }
}

@Composable
fun NebulaAnimatedLibraryIcon(
    active: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp
) {
    val shift by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "LibraryBooks"
    )

    Canvas(modifier = modifier.size(size)) {
        val u = this.size.minDimension / 24f
        val stroke = Stroke(width = 2.0f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        // Left & center upright books
        drawRoundRect(
            color = tint,
            topLeft = Offset(4f * u, (4.5f - 1.2f * shift) * u),
            size = Size(3.6f * u, 15.5f * u),
            cornerRadius = CornerRadius(1.2f * u, 1.2f * u),
            style = stroke
        )
        drawRoundRect(
            color = tint,
            topLeft = Offset(10.2f * u, (4f + 0.8f * shift) * u),
            size = Size(3.6f * u, 16f * u),
            cornerRadius = CornerRadius(1.2f * u, 1.2f * u),
            style = stroke
        )
        // Tilted right book (springs open on active)
        rotate(degrees = 10f * shift, pivot = Offset(18f * u, 20f * u)) {
            drawRoundRect(
                color = tint,
                topLeft = Offset(16.2f * u, 5f * u),
                size = Size(3.6f * u, 15f * u),
                cornerRadius = CornerRadius(1.2f * u, 1.2f * u),
                style = stroke
            )
        }
    }
}

@Composable
fun NebulaAnimatedSearchIcon(
    active: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp
) {
    val sway = remember { Animatable(0f) }
    LaunchedEffect(active) {
        if (active) {
            sway.snapTo(0f)
            sway.animateTo(
                1f,
                animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing)
            )
        } else {
            sway.animateTo(0f, animationSpec = tween(180))
        }
    }

    val p = sway.value
    val dx = sin(p * 2f * PI).toFloat() * 1.4f
    val dy = -sin(p * PI).toFloat() * 1.2f

    Canvas(modifier = modifier.size(size)) {
        val u = this.size.minDimension / 24f
        val stroke = Stroke(width = 2.0f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        translate(dx * u, dy * u) {
            drawCircle(color = tint, radius = 7.2f * u, center = Offset(10.8f * u, 10.8f * u), style = stroke)
            drawLine(
                color = tint,
                start = Offset(16.0f * u, 16.0f * u),
                end = Offset(20.8f * u, 20.8f * u),
                strokeWidth = 2.1f * u,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun NebulaAnimatedSettingsIcon(
    trigger: Int,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp
) {
    val rot = remember { Animatable(0f) }
    LaunchedEffect(trigger) {
        rot.animateTo(
            rot.value + 90f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }

    Canvas(modifier = modifier.size(size)) {
        val u = this.size.minDimension / 24f
        val c = Offset(12f * u, 12f * u)
        val stroke = Stroke(width = 2.0f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        rotate(rot.value, pivot = c) {
            drawCircle(color = tint, radius = 3.2f * u, center = c, style = stroke)
            drawCircle(color = tint, radius = 7.4f * u, center = c, style = stroke)
            for (i in 0 until 8) {
                val a = (i * 45.0) * PI / 180.0
                val inner = 7.4f * u
                val outer = 10.2f * u
                drawLine(
                    color = tint,
                    start = Offset(c.x + (cos(a) * inner).toFloat(), c.y + (sin(a) * inner).toFloat()),
                    end = Offset(c.x + (cos(a) * outer).toFloat(), c.y + (sin(a) * outer).toFloat()),
                    strokeWidth = 2.2f * u,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

@Composable
fun NebulaAnimatedDownloadIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 19.dp,
    pulseTrigger: Int = 0
) {
    val dip = remember { Animatable(0f) }
    LaunchedEffect(pulseTrigger) {
        if (pulseTrigger > 0) {
            dip.snapTo(0f)
            dip.animateTo(1f, animationSpec = tween(220, easing = FastOutSlowInEasing))
            dip.animateTo(0f, animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy))
        }
    }

    Canvas(modifier = modifier.size(size)) {
        val u = this.size.minDimension / 24f
        val stroke = Stroke(width = 2.0f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val yShift = dip.value * 2.5f * u
        // Arrow shaft + chevron
        drawLine(tint, Offset(12f * u, 4f * u + yShift), Offset(12f * u, 15.5f * u + yShift), 2.1f * u, StrokeCap.Round)
        val arrow = Path().apply {
            moveTo(7.5f * u, 11.5f * u + yShift)
            lineTo(12f * u, 16f * u + yShift)
            lineTo(16.5f * u, 11.5f * u + yShift)
        }
        drawPath(arrow, color = tint, style = stroke)
        // Base tray
        val tray = Path().apply {
            moveTo(5f * u, 18f * u)
            lineTo(5f * u, 20f * u)
            lineTo(19f * u, 20f * u)
            lineTo(19f * u, 18f * u)
        }
        drawPath(tray, color = tint, style = stroke)
    }
}
