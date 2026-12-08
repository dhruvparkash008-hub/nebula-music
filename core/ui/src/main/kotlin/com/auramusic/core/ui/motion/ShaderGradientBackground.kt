package com.auramusic.core.ui.motion

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import com.auramusic.core.ui.theme.AuraTheme
import com.auramusic.core.ui.theme.LocalUiCustomization
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * High-performance dimmed Orion-Nebula AGSL shader.
 * Optimized 2-octave analytic nebula + 2 star layers for locked 60-120fps on mobile GPUs.
 * Fingertip & drag star trails are rendered separately in [FingertipStarTrailOverlay]
 * so fragment cost stays minimal.
 */
private const val SHADER_GRADIENT_AGSL = """
    uniform float2 resolution;
    uniform float time;
    uniform float4 color1;
    uniform float4 color2;
    uniform float4 color3;
    uniform float4 color4;

    float hash(float2 p) {
        return fract(sin(dot(p, float2(127.1, 311.7))) * 43758.5453123);
    }

    float noise(float2 p) {
        float2 i = floor(p);
        float2 f = fract(p);
        float2 u = f * f * (3.0 - 2.0 * f);
        return mix(
            mix(hash(i), hash(i + float2(1.0, 0.0)), u.x),
            mix(hash(i + float2(0.0, 1.0)), hash(i + float2(1.0, 1.0)), u.x),
            u.y
        );
    }

    float starLayer(float2 fragCoord, float scale, float threshold, float twinkleSpeed, float t) {
        float2 cell = floor(fragCoord * scale);
        float2 local = fract(fragCoord * scale) - 0.5;
        float rnd = hash(cell);
        if (rnd < threshold) return 0.0;
        float2 jitter = float2(hash(cell + 13.7), hash(cell + 29.3)) - 0.5;
        float2 d = local - jitter * 0.5;
        float core = smoothstep(0.24, 0.0, length(d));
        float twinkle = 0.5 + 0.5 * sin(t * twinkleSpeed + rnd * 40.0);
        return core * twinkle;
    }

    half4 main(float2 fragCoord) {
        float2 uv = fragCoord / max(resolution, float2(1.0, 1.0));
        float t = time * 0.22;

        // Fast 2-octave Orion-Nebula gas filaments (dimmed for clean UI legibility)
        float2 p = (uv - float2(0.52, 0.38)) * float2(1.5, 2.0);
        float n1 = noise(p * 1.6 + float2(t * 0.12, -t * 0.08));
        float n2 = noise(p * 3.1 + n1 * 1.1 - float2(t * 0.08, t * 0.10));
        float filament = smoothstep(0.28, 0.88, n1 * 0.62 + n2 * 0.38);
        float radial = exp(-dot(p * 0.9, p * 0.9));

        float4 col = color1;
        col = mix(col, color2, clamp(filament * radial * 0.56, 0.0, 0.38));
        col = mix(col, color3, clamp(filament * filament * radial * 0.45, 0.0, 0.30));
        col = mix(col, color4, clamp(n1 * filament * 0.24, 0.0, 0.18));

        // 2-depth shimmering starfield
        float starsFar = starLayer(fragCoord, 0.068, 0.9925, 2.0, time) * 0.52;
        float starsNear = starLayer(fragCoord + float2(47.0, 83.0), 0.026, 0.9972, 3.4, time) * 0.88;
        col.rgb += float3(0.88, 0.91, 1.0) * (starsFar + starsNear);

        return half4(col);
    }
"""

@Composable
fun ShaderGradientPaisleyBackdrop(
    modifier: Modifier = Modifier,
    useMandala: Boolean = false,
    artworkOpacity: Float = 0.22f,
    accentOverride: Color? = null,
    touchOrigin: Offset = Offset.Zero,
    touchPulse: Float = 0f,
    trailPoints: List<Pair<Offset, Float>> = emptyList(),
    paused: Boolean = false,
) {
    val auraColors = AuraTheme.colors
    val context = androidx.compose.ui.platform.LocalContext.current
    val customization = LocalUiCustomization.current
    val speed = customization.meshAnimationSpeed.coerceIn(0.2f, 2.0f)
    val durationMs = (20000f / speed).toInt().coerceIn(8000, 34000)
    val reduceMotion = remember(context) {
        android.provider.Settings.Global.getFloat(
            context.contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        ) == 0f
    }

    val phaseState = if (reduceMotion || paused) {
        remember { androidx.compose.runtime.mutableFloatStateOf(0.8f) }
    } else {
        rememberInfiniteTransition(label = "NebulaShaderGradient").animateFloat(
            initialValue = 0f,
            targetValue = 6.2831855f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = durationMs, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "NebulaPhase"
        )
    }

    val shader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(SHADER_GRADIENT_AGSL) }.getOrNull()
        } else {
            null
        }
    }
    val shaderBrush = remember(shader) { shader?.let { ShaderBrush(it) } }

    val c1 = Color(0xFF030206)
    val c2 = if (auraColors.isLight) Color(0xFFE0E7FF) else Color(0xFF4A193C)
    val c3 = if (auraColors.isLight) Color(0xFFEDE9FE) else (accentOverride?.copy(alpha = 0.35f) ?: Color(0xFF5D3A8A))
    val c4 = if (useMandala) Color(0xFF223056) else Color(0xFF6B3048)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(c1)
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shader != null && shaderBrush != null) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val phase = phaseState.value
                shader.setFloatUniform("resolution", size.width, size.height)
                shader.setFloatUniform("time", phase)
                shader.setFloatUniform("color1", c1.red, c1.green, c1.blue, 1f)
                shader.setFloatUniform("color2", c2.red, c2.green, c2.blue, 1f)
                shader.setFloatUniform("color3", c3.red, c3.green, c3.blue, 1f)
                shader.setFloatUniform("color4", c4.red, c4.green, c4.blue, 1f)
                drawRect(brush = shaderBrush)
            }
        } else {
            val fallbackColors = remember(c1, c2, c3) {
                listOf(c3.copy(alpha = 0.55f), c2.copy(alpha = 0.38f), c1)
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val radius = size.maxDimension * 0.9f
                        val brush = Brush.radialGradient(
                            colors = fallbackColors,
                            center = Offset.Zero,
                            radius = radius
                        )
                        onDrawBehind {
                            val phase = phaseState.value
                            val cx = size.width * (0.5f + 0.16f * cos(phase))
                            val cy = size.height * (0.35f + 0.12f * sin(phase))
                            translate(left = cx, top = cy) {
                                drawCircle(brush = brush, radius = radius, center = Offset.Zero)
                            }
                        }
                    }
            )
        }

        if (touchPulse > 0.001f || trailPoints.isNotEmpty()) {
            FingertipStarTrailOverlay(
                touchOrigin = touchOrigin,
                touchPulse = touchPulse,
                trailPoints = trailPoints,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/**
 * Lightweight GPU-composited vector star & stardust trail overlay.
 * Draws sparkling 4-point diffraction stars at the fingertip & recent drag points
 * without taxing the full-screen fragment shader.
 */
@Composable
fun FingertipStarTrailOverlay(
    touchOrigin: Offset,
    touchPulse: Float,
    trailPoints: List<Pair<Offset, Float>>,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.graphicsLayer { }) {
        fun drawStarCluster(center: Offset, strength: Float, seed: Int) {
            if (strength <= 0.02f) return
            val s = strength.coerceIn(0f, 1f)
            val coreR = 3.2f * s + 1.2f
            val spikeLen = 18f * s
            // Soft cosmic glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x88E9D5FF).copy(alpha = 0.38f * s), Color.Transparent),
                    center = center,
                    radius = 28f * s + 4f
                ),
                radius = 28f * s + 4f,
                center = center
            )
            // 4-point star spike
            drawLine(
                color = Color.White.copy(alpha = 0.85f * s),
                start = Offset(center.x - spikeLen, center.y),
                end = Offset(center.x + spikeLen, center.y),
                strokeWidth = 1.6f * s + 0.4f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color.White.copy(alpha = 0.85f * s),
                start = Offset(center.x, center.y - spikeLen),
                end = Offset(center.x, center.y + spikeLen),
                strokeWidth = 1.6f * s + 0.4f,
                cap = StrokeCap.Round
            )
            drawCircle(color = Color.White.copy(alpha = 0.95f * s), radius = coreR, center = center)

            // 3 micro satellite stars around the point
            for (i in 0..2) {
                val angle = (seed * 1.7 + i * 2.1)
                val dist = (10f + i * 7f) * (1.25f - s * 0.25f)
                val px = center.x + cos(angle).toFloat() * dist
                val py = center.y + sin(angle).toFloat() * dist
                drawCircle(
                    color = Color(0xFFE0E7FF).copy(alpha = 0.72f * s),
                    radius = 1.8f * s + 0.5f,
                    center = Offset(px, py)
                )
            }
        }

        if (touchPulse > 0.01f && touchOrigin != Offset.Zero) {
            drawStarCluster(touchOrigin, touchPulse, seed = 1)
        }
        trailPoints.forEachIndexed { idx, (pt, age) ->
            drawStarCluster(pt, age * 0.82f, seed = idx + 3)
        }
    }
}
