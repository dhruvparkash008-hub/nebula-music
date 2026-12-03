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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.graphicsLayer
import com.auramusic.core.ui.theme.AuraTheme
import com.auramusic.core.ui.theme.LocalUiCustomization
import kotlin.math.cos
import kotlin.math.sin

/**
 * Nebula /shadergradient AGSL organic 3D wave field with subtle cosmic stardust.
 * Isolated in a GPU Canvas so 120Hz scrolling never recomposes downstream trees.
 */
private const val SHADER_GRADIENT_AGSL = """
    uniform float2 resolution;
    uniform float time;
    uniform float4 color1;
    uniform float4 color2;
    uniform float4 color3;
    uniform float4 color4;
    uniform float2 touchPos;
    uniform float touchPulse;

    float hash(float2 p) {
        return fract(sin(dot(p, float2(127.1, 311.7))) * 43758.5453123);
    }

    float noise(float2 p) {
        float2 i = floor(p);
        float2 f = fract(p);
        float2 u = f * f * (3.0 - 2.0 * f);
        return mix(
            mix(hash(i + float2(0.0, 0.0)), hash(i + float2(1.0, 0.0)), u.x),
            mix(hash(i + float2(0.0, 1.0)), hash(i + float2(1.0, 1.0)), u.x),
            u.y
        );
    }

    float fbm(float2 p) {
        float v = 0.0;
        float a = 0.52;
        for (int i = 0; i < 5; i++) {
            v += a * noise(p);
            p = p * 2.07 + float2(1.7, 9.2);
            a *= 0.48;
        }
        return v;
    }

    float starLayer(float2 fragCoord, float scale, float threshold, float twinkleSpeed, float t) {
        float2 cell = floor(fragCoord * scale);
        float2 local = fract(fragCoord * scale) - 0.5;
        float rnd = hash(cell);
        if (rnd < threshold) return 0.0;
        float2 jitter = float2(hash(cell + 13.7), hash(cell + 29.3)) - 0.5;
        float2 d = local - jitter * 0.52;
        float dist = length(d);
        float core = smoothstep(0.24, 0.0, dist);
        // Subtle 4-point diffraction spike on brighter stars
        float spike = (exp(-abs(d.x) * 28.0) * exp(-abs(d.y) * 5.0) +
                       exp(-abs(d.y) * 28.0) * exp(-abs(d.x) * 5.0)) * 0.45;
        float twinkle = 0.45 + 0.55 * sin(t * twinkleSpeed + rnd * 48.0);
        return (core + spike * step(threshold + 0.002, rnd)) * twinkle;
    }

    half4 main(float2 fragCoord) {
        float2 uv = fragCoord / max(resolution, float2(1.0, 1.0));
        float t = time * 0.25;

        // Orion-nebula style wispy gas filaments (dimmed for clean UI legibility)
        float2 p = (uv - float2(0.52, 0.40)) * float2(1.6, 2.2);
        float warp = fbm(p * 1.4 + float2(t * 0.08, -t * 0.06));
        float cloud = fbm(p * 2.1 + warp * 1.35 - float2(t * 0.05, t * 0.07));
        float filament = smoothstep(0.32, 0.88, cloud);

        float radial = exp(-dot(p * 0.95, p * 0.95));
        float4 col = color1; // Deep cosmic black (#030206)
        col = mix(col, color2, clamp(filament * radial * 0.58, 0.0, 0.42)); // Dim rose-violet nebula
        col = mix(col, color3, clamp(pow(filament, 1.8) * radial * 0.48, 0.0, 0.34)); // Soft lavender core
        col = mix(col, color4, clamp(warp * filament * 0.28, 0.0, 0.22)); // Warm cosmic dust

        // Multi-depth shimmering starfield
        float starsFar = starLayer(fragCoord, 0.078, 0.991, 2.1, time) * 0.48;
        float starsMid = starLayer(fragCoord + float2(37.0, 91.0), 0.044, 0.995, 3.0, time) * 0.72;
        float starsNear = starLayer(fragCoord + float2(113.0, 17.0), 0.020, 0.9978, 3.8, time) * 0.95;
        col.rgb += float3(0.88, 0.91, 1.0) * (starsFar + starsMid + starsNear);

        // Fingertip stars (appears & sparkles right at the user's fingertip, no ripple ring)
        if (touchPulse > 0.001) {
            float2 delta = (fragCoord - touchPos) / max(resolution.x, 1.0);
            float dist = length(delta);
            float localMask = exp(-dist * 16.0) * touchPulse;

            // Central fingertip star sparkle + 4-point diffraction cross
            float centerStar = exp(-dist * 58.0) * touchPulse;
            float crossSpike = (exp(-abs(delta.x) * 140.0) * exp(-abs(delta.y) * 28.0) +
                                exp(-abs(delta.y) * 140.0) * exp(-abs(delta.x) * 28.0)) * touchPulse * 0.85;

            // Constellation of micro-stars twinkling around the fingertip
            float cluster = starLayer(fragCoord - touchPos + float2(200.0, 200.0), 0.095, 0.94, 7.5, time * 2.5) * localMask * 2.2;
            col.rgb += float3(0.95, 0.86, 1.0) * (centerStar + crossSpike + cluster);
            col.rgb += float3(0.55, 0.42, 0.90) * localMask * 0.16;
        }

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
) {
    val auraColors = AuraTheme.colors
    val speed = LocalUiCustomization.current.meshAnimationSpeed.coerceIn(0.2f, 2.0f)
    val durationMs = (18000f / speed).toInt().coerceIn(6000, 32000)

    val phase by rememberInfiniteTransition(label = "NebulaShaderGradient").animateFloat(
        initialValue = 0f,
        targetValue = 6.2831855f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "NebulaPhase"
    )

    val shader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(SHADER_GRADIENT_AGSL) }.getOrNull()
        } else {
            null
        }
    }

    val c1 = Color(0xFF030206)
    val c2 = if (auraColors.isLight) Color(0xFFE0E7FF) else Color(0xFF4A193C)
    val c3 = if (auraColors.isLight) Color(0xFFEDE9FE) else (accentOverride?.copy(alpha = 0.35f) ?: Color(0xFF5D3A8A))
    val c4 = if (useMandala) Color(0xFF223056) else Color(0xFF6B3048)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(c1)
            .graphicsLayer { }
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shader != null) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                shader.setFloatUniform("resolution", size.width, size.height)
                shader.setFloatUniform("time", phase)
                shader.setFloatUniform("color1", c1.red, c1.green, c1.blue, 1f)
                shader.setFloatUniform("color2", c2.red, c2.green, c2.blue, 1f)
                shader.setFloatUniform("color3", c3.red, c3.green, c3.blue, 1f)
                shader.setFloatUniform("color4", c4.red, c4.green, c4.blue, 1f)
                shader.setFloatUniform("touchPos", touchOrigin.x, touchOrigin.y)
                shader.setFloatUniform("touchPulse", touchPulse.coerceIn(0f, 1f))
                drawRect(brush = ShaderBrush(shader))
            }
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width * (0.5f + 0.18f * cos(phase))
                val cy = size.height * (0.35f + 0.14f * sin(phase))
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(c3.copy(alpha = 0.65f), c2.copy(alpha = 0.45f), c1),
                        center = Offset(cx, cy),
                        radius = size.maxDimension * 0.9f
                    )
                )
            }
        }
    }
}
