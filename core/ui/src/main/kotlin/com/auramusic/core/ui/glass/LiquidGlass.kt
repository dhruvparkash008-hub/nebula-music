package com.auramusic.core.ui.glass

import android.graphics.RenderEffect as PlatformRenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.auramusic.core.model.QuickLiquidMaterial
import com.auramusic.core.ui.theme.AuraTheme
import com.auramusic.core.ui.theme.LocalUiCustomization
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/**
 * QuickLiquid v0.2.0 Optical Shader translated to Android AGSL:
 * - Rounded-rectangle SDF (`d`)
 * - Vector-Snell curved bezel profile (`ior = 1.5`, `bezelWidth`)
 * - Chromatic RGB dispersion (`chromaticAberration`)
 * - Directional `-35 deg` Fresnel rim lighting (`fresnelPower = 2.2`)
 */
private const val QUICK_LIQUID_AGSL = """
    uniform shader content;
    uniform float2 resolution;
    uniform float cornerRadius;
    uniform float refractionStrength;
    uniform float bezelWidth;
    uniform float chromaticAberration;

    float sdRoundedBox(float2 p, float2 b, float r) {
        float2 q = abs(p) - b + float2(r);
        return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
    }

    half4 main(float2 fragCoord) {
        float2 safeRes = max(resolution, float2(1.0, 1.0));
        float2 center = safeRes * 0.5;
        float r = min(cornerRadius, min(center.x, center.y));
        float2 p = fragCoord - center;
        float dist = sdRoundedBox(p, center, r);

        float bezel = clamp(1.0 + dist / max(bezelWidth, 1.0), 0.0, 1.0);
        // Snell-inspired curved bezel factor
        float snell = bezel * bezel * (3.0 - 2.0 * bezel);
        float2 normalDir = normalize(p + float2(0.0001));
        float shift = snell * refractionStrength;

        float ca = chromaticAberration;
        half4 cr = content.eval(clamp(fragCoord - normalDir * shift * (1.0 + ca), float2(0.0), safeRes));
        half4 cg = content.eval(clamp(fragCoord - normalDir * shift, float2(0.0), safeRes));
        half4 cb = content.eval(clamp(fragCoord - normalDir * shift * (1.0 - ca), float2(0.0), safeRes));

        // -35 degree directional Fresnel rim highlight
        float2 lightDir = float2(-0.5736, -0.8191);
        float directional = max(0.0, dot(normalDir, lightDir));
        float fresnel = pow(bezel, 2.2) * (0.14 + 0.22 * directional);

        half3 rgb = half3(cr.r, cg.g, cb.b) + half3(fresnel * 1.05, fresnel * 0.96, fresnel * 0.82);
        return half4(clamp(rgb, 0.0, 1.0), cg.a);
    }
"""

fun Modifier.liquidGlass(
    hazeState: HazeState?,
    shape: Shape = RoundedCornerShape(24.dp),
    material: QuickLiquidMaterial? = null,
    tintColor: Color? = null,
    blurRadius: Dp? = null,
    borderTopColor: Color? = null,
    borderBottomColor: Color? = null
): Modifier = composed {
    val auraColors = AuraTheme.colors
    val customization = LocalUiCustomization.current
    val mat = material ?: customization.liquidMaterial
    val resolvedTint = tintColor ?: auraColors.glassFill.copy(alpha = mat.tintAlpha.coerceAtLeast(0.18f))
    val resolvedBlur = (blurRadius ?: mat.blurDp.dp).coerceIn(4.dp, 26.dp)
    val resolvedTop = borderTopColor ?: auraColors.glassBorderTop
    val resolvedBottom = borderBottomColor ?: auraColors.glassBorderBottom

    val base = this.clip(shape)

    val glassLayer = if (hazeState != null) {
        base.hazeEffect(
            state = hazeState,
            style = HazeStyle(
                backgroundColor = resolvedTint,
                tint = HazeTint(resolvedTint),
                blurRadius = resolvedBlur,
                noiseFactor = 0.015f
            )
        ) {
            inputScale = HazeInputScale.Fixed(0.25f)
        }
    } else {
        base.background(resolvedTint.copy(alpha = 0.88f))
    }

    val borderBrush = remember(resolvedTop, resolvedBottom) {
        Brush.linearGradient(
            colors = listOf(resolvedTop, resolvedBottom),
            start = Offset.Zero,
            end = Offset(400f, 400f)
        )
    }

    glassLayer
        .border(width = 1.dp, brush = borderBrush, shape = shape)
        .drawWithContent {
            drawContent()
            drawLine(
                color = resolvedTop.copy(alpha = 0.40f),
                start = Offset(0f, 1.dp.toPx()),
                end = Offset(size.width, 1.dp.toPx()),
                strokeWidth = 1.dp.toPx()
            )
        }
}

@Composable
fun LiquidGlassSurface(
    hazeState: HazeState?,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(28.dp),
    cornerRadius: Dp = 28.dp,
    material: QuickLiquidMaterial? = null,
    tintColor: Color? = null,
    blurRadius: Dp? = null,
    refractionStrength: Float? = null,
    glassComponent: GlassComponent? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val appBackdrop = LocalAppBackdrop.current
    if (appBackdrop != null && isEchoGlassSupported() && shape is CornerBasedShape) {
        Box(
            modifier = modifier.echoLiquidGlass(
                shape = shape,
                applyEdgeEffects = true,
                tintColor = tintColor,
                blurRadiusDp = blurRadius?.value,
                component = glassComponent,
            ),
            content = content
        )
        return
    }

    val density = LocalDensity.current
    val auraColors = AuraTheme.colors
    val customization = LocalUiCustomization.current
    val mat = material ?: customization.liquidMaterial
    val resolvedTint = tintColor ?: auraColors.glassFill.copy(alpha = (mat.tintAlpha + 0.16f).coerceIn(0.12f, 0.86f))
    val resolvedBlur = (blurRadius ?: mat.blurDp.dp).coerceIn(4.dp, 26.dp)
    val resolvedRefraction = refractionStrength ?: customization.refractionStrength.coerceAtLeast(mat.refractionPx)
    val radiusPx = with(density) { cornerRadius.toPx() }
    val borderBrush = remember(auraColors.glassBorderTop, auraColors.glassBorderBottom) {
        Brush.linearGradient(
            colors = listOf(auraColors.glassBorderTop, auraColors.glassBorderBottom),
            start = Offset.Zero,
            end = Offset(500f, 500f)
        )
    }

    val backdropShader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(QUICK_LIQUID_AGSL) }.getOrNull()
        } else {
            null
        }
    }

    Box(
        modifier = modifier
            .clip(shape)
            .border(width = 1.dp, brush = borderBrush, shape = shape)
    ) {
        val backdropModifier = if (hazeState != null) {
            Modifier
                .matchParentSize()
                .hazeEffect(
                    state = hazeState,
                    style = HazeStyle(
                        backgroundColor = resolvedTint,
                        tint = HazeTint(resolvedTint),
                        blurRadius = resolvedBlur,
                        noiseFactor = 0.015f
                    )
                ) {
                    inputScale = HazeInputScale.Fixed(0.25f)
                }
        } else {
            Modifier
                .matchParentSize()
                .background(resolvedTint.copy(alpha = 0.90f))
        }

        Box(
            modifier = backdropModifier.graphicsLayer {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    backdropShader != null &&
                    resolvedRefraction > 0.2f &&
                    size.width > 0f &&
                    size.height > 0f
                ) {
                    backdropShader.setFloatUniform("resolution", size.width, size.height)
                    backdropShader.setFloatUniform("cornerRadius", radiusPx)
                    backdropShader.setFloatUniform("refractionStrength", resolvedRefraction)
                    backdropShader.setFloatUniform("bezelWidth", mat.bezelPx)
                    backdropShader.setFloatUniform("chromaticAberration", mat.chromaticAberration)
                    renderEffect = PlatformRenderEffect
                        .createRuntimeShaderEffect(backdropShader, "content")
                        .asComposeRenderEffect()
                }
            }
        )

        Box(content = content)
    }
}

/**
 * Clean, airy surface for scrolling cards without heavy glass borders or Haze blur overhead.
 */
@Composable
fun GlassCardSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(18.dp),
    tintColor: Color? = null,
    showBorder: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val auraColors = AuraTheme.colors
    val resolvedTint = tintColor ?: auraColors.surfaceCard.copy(alpha = if (auraColors.isLight) 0.92f else 0.78f)
    val borderColor = auraColors.dividerSubtle

    Box(
        modifier = modifier
            .clip(shape)
            .background(resolvedTint)
            .then(
                if (showBorder) Modifier.border(width = 0.75.dp, color = borderColor, shape = shape)
                else Modifier
            ),
        content = content
    )
}
