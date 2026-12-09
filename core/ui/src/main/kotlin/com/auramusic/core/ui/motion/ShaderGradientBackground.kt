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
 * Deep-space Galaxy AGSL shader.
 * Multi-octave swirled FBM galactic nebula + diagonal Milky Way dust lane +
 * multi-layer pinpoint twinkling starfield with soft radial halos.
 * Fingertip & drag star trails are rendered separately in [FingertipStarTrailOverlay].
 */
private const val SHADER_GRADIENT_AGSL = """
    uniform float2 resolution;
    uniform float time;
    uniform float4 color1;
    uniform float4 color2;
    uniform float4 color3;
    uniform float4 color4;
    uniform float4 color5;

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

    float2 rotate2d(float2 p, float a) {
        float c = cos(a);
        float s = sin(a);
        return float2(p.x * c - p.y * s, p.x * s + p.y * c);
    }

    float fbm(float2 p) {
        float value = 0.0;
        float amp = 0.52;
        for (int i = 0; i < 4; i++) {
            value += amp * noise(p);
            p = rotate2d(p * 2.04 + float2(13.1, 7.7), 0.58);
            amp *= 0.5;
        }
        return value;
    }

    float3 starLayer(float2 fragCoord, float scale, float threshold, float twinkleSpeed, float haloStrength, float t) {
        float2 cell = floor(fragCoord * scale);
        float2 local = fract(fragCoord * scale) - 0.5;
        float rnd = hash(cell);
        if (rnd < threshold) return float3(0.0);

        float2 jitter = float2(hash(cell + 13.7), hash(cell + 29.3)) - 0.5;
        float2 d = local - jitter * 0.58;
        float dist2 = dot(d, d);

        float twinkle = 0.55 + 0.45 * sin(t * twinkleSpeed + rnd * 62.83);
        float pinpoint = exp(-dist2 * 180.0);
        float halo = exp(-dist2 * 16.0) * haloStrength;
        float intensity = (pinpoint + halo) * twinkle;

        float colorRnd = hash(cell + 71.1);
        float3 starTint = colorRnd < 0.55
            ? float3(0.96, 0.97, 1.0)
            : (colorRnd < 0.84 ? float3(0.74, 0.86, 1.0) : float3(1.0, 0.89, 0.70));
        return starTint * intensity;
    }

    half4 main(float2 fragCoord) {
        float2 res = max(resolution, float2(1.0, 1.0));
        float2 uv = fragCoord / res;
        float aspect = res.x / res.y;
        float2 p = (uv - float2(0.5, 0.48)) * float2(aspect, 1.0);

        // Slow organic galactic rotation + spiral swirl
        float slowAngle = time * 0.06;
        float2 rp = rotate2d(p, slowAngle);
        float swirl = 1.35 * exp(-dot(rp, rp) * 1.15) + fbm(rp * 1.2 + float2(time * 0.02, -time * 0.015)) * 0.75;
        float2 sp = rotate2d(rp, swirl * 0.48);

        // Diagonal Milky Way dust lane
        float diag = rp.x * 0.68 + rp.y * 0.73;
        float milkyBand = exp(-diag * diag * 4.2);

        float neb1 = fbm(sp * 2.1 + float2(time * 0.025, -time * 0.02));
        float neb2 = fbm(sp * 4.2 - neb1 * 0.9 + float2(-time * 0.018, time * 0.022));
        float dustRift = smoothstep(0.35, 0.78, fbm(sp * 3.8 + float2(2.4, -1.9))) * exp(-diag * diag * 15.0);

        float3 col = color1.rgb;
        float indigoMask = clamp(neb1 * (0.45 + 0.75 * milkyBand), 0.0, 1.0);
        float violetMask = clamp(smoothstep(0.32, 0.85, neb1 * 0.55 + neb2 * 0.45) * (0.35 + 0.85 * milkyBand), 0.0, 1.0);
        float cyanMask = clamp(smoothstep(0.50, 0.88, neb2) * milkyBand * 0.65, 0.0, 1.0);
        float magentaMask = clamp(smoothstep(0.52, 0.90, neb1 * neb2 * 2.1) * (0.25 + 0.75 * milkyBand), 0.0, 1.0);

        col = mix(col, color2.rgb, indigoMask * 0.72);
        col = mix(col, color3.rgb, violetMask * 0.62);
        col = mix(col, color4.rgb, cyanMask * 0.42);
        col = mix(col, color5.rgb, magentaMask * 0.36);

        // Carve subtle dark dust lane across the galactic core
        col = mix(col, color1.rgb * 0.85, dustRift * 0.65);

        // Crisp 3-layer twinkling starfield (far micro-stars, mid stars, bright halo stars)
        float3 starsFar = starLayer(fragCoord, 0.085, 0.991, 1.6, 0.0, time) * 0.55;
        float3 starsMid = starLayer(fragCoord + float2(47.0, 83.0), 0.042, 0.9955, 2.4, 0.14, time) * 0.85;
        float3 starsBright = starLayer(fragCoord + float2(113.0, 29.0), 0.018, 0.9978, 3.1, 0.36, time) * 1.10;
        col += starsFar + starsMid + starsBright;

        return half4(clamp(col, 0.0, 1.0), 1.0);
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

    val c1 = Color(0xFF04040A)
    val c2 = if (auraColors.isLight) Color(0xFFE0E7FF) else Color(0xFF1A1046)
    val c3 = if (auraColors.isLight) Color(0xFFEDE9FE) else (accentOverride?.copy(alpha = 0.55f) ?: Color(0xFF3D166B))
    val c4 = if (useMandala) Color(0xFF124E78) else Color(0xFF124E78)
    val c5 = Color(0xFF7A1D5E)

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
                shader.setFloatUniform("color5", c5.red, c5.green, c5.blue, 1f)
                drawRect(brush = shaderBrush)
            }
        } else {
            val stars = remember {
                List(84) { idx ->
                    val h1 = ((idx * 73 + 19) % 997) / 997f
                    val h2 = ((idx * 137 + 53) % 991) / 991f
                    val h3 = ((idx * 211 + 97) % 983) / 983f
                    val tint = when {
                        h3 < 0.55f -> Color(0xFFF5F7FF)
                        h3 < 0.84f -> Color(0xFFBDDCFF)
                        else -> Color(0xFFFFE3B3)
                    }
                    val isBright = idx % 9 == 0
                    GalaxyStar(
                        nx = h1,
                        ny = h2,
                        radius = if (isBright) 2.2f else 0.9f + (idx % 3) * 0.35f,
                        haloRadius = if (isBright) 10f else 0f,
                        color = tint,
                        phaseOffset = h3 * 6.2831855f
                    )
                }
            }
            val coreColors = remember(c2, c3) {
                listOf(c3.copy(alpha = 0.62f), c2.copy(alpha = 0.45f), Color.Transparent)
            }
            val cyanColors = remember(c4) {
                listOf(c4.copy(alpha = 0.34f), Color.Transparent)
            }
            val magentaColors = remember(c5) {
                listOf(c5.copy(alpha = 0.30f), Color.Transparent)
            }
            val bandColors = remember(c1, c2, c3) {
                listOf(c1, c2.copy(alpha = 0.42f), c3.copy(alpha = 0.28f), c2.copy(alpha = 0.36f), c1)
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val maxDim = size.maxDimension
                        val coreRadius = maxDim * 0.72f
                        val filamentRadius = maxDim * 0.56f
                        val coreBrush = Brush.radialGradient(
                            colors = coreColors,
                            center = Offset.Zero,
                            radius = coreRadius
                        )
                        val cyanBrush = Brush.radialGradient(
                            colors = cyanColors,
                            center = Offset.Zero,
                            radius = filamentRadius
                        )
                        val magentaBrush = Brush.radialGradient(
                            colors = magentaColors,
                            center = Offset.Zero,
                            radius = filamentRadius
                        )
                        val bandBrush = Brush.linearGradient(
                            colors = bandColors,
                            start = Offset(0f, size.height),
                            end = Offset(size.width, 0f)
                        )
                        onDrawBehind {
                            val phase = phaseState.value
                            drawRect(brush = bandBrush)

                            val cx = size.width * (0.50f + 0.08f * cos(phase))
                            val cy = size.height * (0.46f + 0.06f * sin(phase))
                            translate(left = cx, top = cy) {
                                drawCircle(brush = coreBrush, radius = coreRadius, center = Offset.Zero)
                            }

                            val cyanX = size.width * (0.34f + 0.10f * sin(phase * 0.8f))
                            val cyanY = size.height * (0.60f + 0.08f * cos(phase * 0.8f))
                            translate(left = cyanX, top = cyanY) {
                                drawCircle(brush = cyanBrush, radius = filamentRadius, center = Offset.Zero)
                            }

                            val magX = size.width * (0.68f - 0.10f * cos(phase * 0.7f))
                            val magY = size.height * (0.32f + 0.09f * sin(phase * 0.7f))
                            translate(left = magX, top = magY) {
                                drawCircle(brush = magentaBrush, radius = filamentRadius, center = Offset.Zero)
                            }

                            for (i in stars.indices) {
                                val star = stars[i]
                                val twinkle = 0.45f + 0.55f * sin(phase * 2f + star.phaseOffset)
                                val sx = star.nx * size.width
                                val sy = star.ny * size.height
                                val center = Offset(sx, sy)
                                if (star.haloRadius > 0f) {
                                    drawCircle(
                                        color = star.color.copy(alpha = 0.18f * twinkle),
                                        radius = star.haloRadius,
                                        center = center
                                    )
                                }
                                drawCircle(
                                    color = star.color.copy(alpha = 0.88f * twinkle),
                                    radius = star.radius,
                                    center = center
                                )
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

private class GalaxyStar(
    val nx: Float,
    val ny: Float,
    val radius: Float,
    val haloRadius: Float,
    val color: Color,
    val phaseOffset: Float
)
