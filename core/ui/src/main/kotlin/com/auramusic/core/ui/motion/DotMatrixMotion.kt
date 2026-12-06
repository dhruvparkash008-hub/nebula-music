package com.auramusic.core.ui.motion

import android.graphics.RenderEffect as PlatformRenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

private const val DOT_MATRIX_REVEAL_AGSL = """
    uniform shader content;
    uniform float2 resolution;
    uniform float spacing;
    uniform float animation_progress;
    uniform float dot_size;
    uniform float4 dot_color;

    half4 main(float2 fragCoord) {
        float2 safeRes = max(resolution, float2(1.0, 1.0));
        float safeSpacing = max(spacing, 4.0);
        float2 cellIndex = floor(fragCoord / safeSpacing);
        float2 cellCenter = (cellIndex + 0.5) * safeSpacing;
        float2 norm_pos = clamp(cellCenter / safeRes, 0.0, 1.0);

        float delay = (norm_pos.x + norm_pos.y) * 0.5;
        float visible_threshold = delay * 0.1 + 0.01;
        if (animation_progress < visible_threshold) {
            return half4(0.0);
        }

        float scale = smoothstep(delay - 0.3, delay + 0.3, animation_progress * 1.3);
        float dot_radius = dot_size * scale * safeSpacing * 0.8;
        float dist = length(fragCoord - cellCenter);
        float alpha = 1.0 - smoothstep(max(dot_radius - 1.5, 0.0), dot_radius + 1.5, dist);

        half4 src = content.eval(fragCoord);
        float edge = alpha * (1.0 - alpha) * 4.0;
        half3 glow = half3(dot_color.rgb) * half(edge * dot_color.a * 0.35);
        return half4(src.rgb * alpha + glow * alpha, src.a * alpha);
    }
"""

/**
 * GPU-accelerated Dot-Matrix Reveal wrapper.
 * Uses an AGSL RuntimeShader diagonal halftone reveal on API 33+ and a fast
 * alpha/scale graphicsLayer fallback on < API 33.
 * Never reads `progress.value` in composable scope so child content never recomposes.
 */
@Composable
fun DotMatrixRevealContainer(
    revealKey: Any?,
    modifier: Modifier = Modifier,
    dotColor: Color = Color(0xFFB366FF),
    content: @Composable () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val reduceMotion = remember(context) {
        android.provider.Settings.Global.getFloat(
            context.contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        ) == 0f
    }
    val progress = remember(revealKey, reduceMotion) { Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(revealKey, reduceMotion) {
        if (reduceMotion) {
            progress.snapTo(1f)
        } else {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    val density = LocalDensity.current
    val spacingPx = remember(density) { with(density) { 25.dp.toPx() } }
    val revealShader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(DOT_MATRIX_REVEAL_AGSL) }.getOrNull()
        } else {
            null
        }
    }

    Box(
        modifier = modifier.graphicsLayer {
            val p = progress.value
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && revealShader != null) {
                if (p < 0.995f && size.width > 0f && size.height > 0f) {
                    revealShader.setFloatUniform("resolution", size.width, size.height)
                    revealShader.setFloatUniform("spacing", spacingPx)
                    revealShader.setFloatUniform("animation_progress", p)
                    revealShader.setFloatUniform("dot_size", 1.0f)
                    revealShader.setFloatUniform(
                        "dot_color",
                        dotColor.red,
                        dotColor.green,
                        dotColor.blue,
                        dotColor.alpha
                    )
                    renderEffect = PlatformRenderEffect
                        .createRuntimeShaderEffect(revealShader, "content")
                        .asComposeRenderEffect()
                    val s = 0.988f + 0.012f * p
                    scaleX = s
                    scaleY = s
                } else {
                    renderEffect = null
                    scaleX = 1f
                    scaleY = 1f
                }
            } else {
                alpha = (0.35f + 0.65f * p).coerceIn(0f, 1f)
                val s = 0.975f + 0.025f * p
                scaleX = s
                scaleY = s
            }
        }
    ) {
        content()
    }
}

/**
 * Animated 4x4 Dot-Matrix LED equalizer indicator for active playback.
 */
@Composable
fun DotMatrixEqualizer(
    isPlaying: Boolean,
    color: Color = Color(0xFF7C6BFF),
    modifier: Modifier = Modifier,
    size: Dp = 18.dp
) {
    val reduceMotion = rememberReduceMotion()
    val phaseState = if (isPlaying && !reduceMotion) {
        rememberInfiniteTransition(label = "DotMatrixEq").animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "EqPhase"
        )
    } else {
        null
    }

    Canvas(modifier = modifier.size(size)) {
        val phase = phaseState?.value ?: 0f
        val cols = 4
        val rows = 4
        val cellW = this.size.width / cols
        val cellH = this.size.height / rows
        val dotR = (minOf(cellW, cellH) * 0.28f)

        for (c in 0 until cols) {
            val level = if (isPlaying) {
                (0.45f + 0.55f * sin(phase + c * 1.35f)).coerceIn(0.2f, 1f)
            } else {
                0.28f
            }
            val activeRows = (level * rows).toInt().coerceIn(1, rows)
            for (r in 0 until rows) {
                val rowFromBottom = rows - 1 - r
                val lit = rowFromBottom < activeRows
                drawCircle(
                    color = if (lit) color else color.copy(alpha = 0.22f),
                    radius = dotR,
                    center = Offset(c * cellW + cellW * 0.5f, r * cellH + cellH * 0.5f)
                )
            }
        }
    }
}
