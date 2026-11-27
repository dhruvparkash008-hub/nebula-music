package com.auramusic.core.ui.motion

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.auramusic.core.ui.R
import com.auramusic.core.ui.theme.AuraTheme
import com.auramusic.core.ui.theme.LocalUiCustomization
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween

/**
 * Flowing 3D-inspired AGSL ShaderGradient (modeled after `shadergradient` organic wave fields)
 * layered with the user's Burgundy Paisley & Mandala artwork.
 */
private const val SHADER_GRADIENT_AGSL = """
    uniform float2 resolution;
    uniform float time;
    uniform float4 color1;
    uniform float4 color2;
    uniform float4 color3;
    uniform float4 color4;

    half4 main(float2 fragCoord) {
        float2 uv = fragCoord / max(resolution, float2(1.0, 1.0));
        float t = time * 0.45;

        float w1 = sin(uv.x * 3.1 + t + cos(uv.y * 2.4 - t * 0.7) * 1.4);
        float w2 = cos(uv.y * 2.8 - t * 0.8 + sin(uv.x * 2.2 + t * 0.6) * 1.3);
        float mixA = clamp(0.5 + 0.5 * w1, 0.0, 1.0);
        float mixB = clamp(0.5 + 0.5 * w2, 0.0, 1.0);

        float4 row1 = mix(color1, color2, mixA);
        float4 row2 = mix(color3, color4, mixA);
        return half4(mix(row1, row2, mixB));
    }
"""

@Composable
fun ShaderGradientPaisleyBackdrop(
    modifier: Modifier = Modifier,
    useMandala: Boolean = false,
    artworkOpacity: Float = 0.22f
) {
    val auraColors = AuraTheme.colors
    val speed = LocalUiCustomization.current.meshAnimationSpeed.coerceIn(0.2f, 2.5f)
    val durationMs = (14000f / speed).toInt().coerceIn(4000, 30000)

    val phase by rememberInfiniteTransition(label = "ShaderGradient").animateFloat(
        initialValue = 0f,
        targetValue = 6.2831855f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ShaderPhase"
    )

    val shader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(SHADER_GRADIENT_AGSL) }.getOrNull()
        } else {
            null
        }
    }

    val c1 = auraColors.obsidian
    val c2 = if (auraColors.isLight) Color(0xFFEDE0CE) else Color(0xFF470811)
    val c3 = if (auraColors.isLight) Color(0xFFE7CEB3) else Color(0xFF6B0E17)
    val c4 = auraColors.losslessGold.copy(alpha = if (auraColors.isLight) 0.25f else 0.34f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(auraColors.obsidian)
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shader != null) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                shader.setFloatUniform("resolution", size.width, size.height)
                shader.setFloatUniform("time", phase)
                shader.setFloatUniform("color1", c1.red, c1.green, c1.blue, 1f)
                shader.setFloatUniform("color2", c2.red, c2.green, c2.blue, 1f)
                shader.setFloatUniform("color3", c3.red, c3.green, c3.blue, 1f)
                shader.setFloatUniform("color4", c4.red, c4.green, c4.blue, 1f)
                drawRect(brush = ShaderBrush(shader))
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(listOf(c2, c1, c3.copy(alpha = 0.65f)))
                    )
            )
        }

        Image(
            painter = painterResource(
                id = if (useMandala) R.drawable.bg_mandala_maroon else R.drawable.bg_paisley_maroon
            ),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = if (auraColors.isLight) artworkOpacity * 0.45f else artworkOpacity
                }
        )

        // Subtle vignette so text contrast stays razor-sharp
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            auraColors.obsidian.copy(alpha = 0.42f),
                            auraColors.obsidian.copy(alpha = 0.22f),
                            auraColors.obsidian.copy(alpha = 0.72f)
                        )
                    )
                )
        )
    }
}
