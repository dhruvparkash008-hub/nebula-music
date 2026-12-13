package com.auramusic.core.ui.glass

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.auramusic.core.ui.backdrop.Backdrop
import com.auramusic.core.ui.backdrop.BackdropEffectScope
import com.auramusic.core.ui.backdrop.drawBackdrop
import com.auramusic.core.ui.backdrop.effects.blur
import com.auramusic.core.ui.backdrop.effects.colorControls
import com.auramusic.core.ui.backdrop.effects.lens
import com.auramusic.core.ui.backdrop.highlight.Highlight
import com.auramusic.core.ui.backdrop.shadow.Shadow
import com.auramusic.core.ui.theme.AuraTheme
import com.auramusic.core.ui.theme.LocalUiCustomization

enum class GlassComponent {
    PLAYER,
    MINI_PLAYER,
    NAV_BAR,
}

/**
 * Runtime Echo Music Liquid Glass configuration, synced from Settings.
 */
data class EchoGlassSettingsState(
    val globalEnabled: Boolean = true,
    val vibrancy: Float = 1.2f,
    val blurRadiusDp: Float = 8f,
    val lensHeight: Float = 0.55f,
    val lensAmount: Float = 0.6f,
    val surfaceOpacity: Float = 0.10f,
    val surfaceTintColor: Color = Color.Unspecified,
    val textColor: Color = Color.Unspecified,
    val chromaticAberration: Boolean = true,
    val depthEffect: Boolean = true,
    val playerEnabled: Boolean = true,
    val miniPlayerEnabled: Boolean = true,
    val navBarEnabled: Boolean = true,
) {
    fun isEnabledFor(component: GlassComponent): Boolean =
        globalEnabled && when (component) {
            GlassComponent.PLAYER -> playerEnabled
            GlassComponent.MINI_PLAYER -> miniPlayerEnabled
            GlassComponent.NAV_BAR -> navBarEnabled
        }
}

val LocalEchoGlassSettings = staticCompositionLocalOf { EchoGlassSettingsState() }

/**
 * Echo Music's `Backdrop` CompositionLocal so floating Liquid Glass pills
 * refract the live Paisley/Mandala + ShaderGradient app canvas underneath.
 */
val LocalAppBackdrop = staticCompositionLocalOf<Backdrop?> { null }

private const val LENS_MAX_DP = 24f
private const val MIN_GLASS_RESOLUTION_SCALE = 0.33f
private const val MAX_GLASS_RESOLUTION_SCALE = 0.5f
private const val FULL_QUALITY_BLUR_DP = 8f

fun isEchoGlassSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

fun echoGlassSaturation(vibrancy: Float): Float = 1f + 0.5f * vibrancy.coerceIn(0f, 2f)

private fun echoGlassResolutionScale(blurRadiusDp: Float): Float {
    val t = (blurRadiusDp / FULL_QUALITY_BLUR_DP).coerceIn(0f, 1f)
    return MAX_GLASS_RESOLUTION_SCALE - t * (MAX_GLASS_RESOLUTION_SCALE - MIN_GLASS_RESOLUTION_SCALE)
}

@Composable
fun EchoGlassSettingsState.resolvedTextColor(defaultColor: Color): Color {
    if (textColor != Color.Unspecified) return textColor
    return defaultColor
}

@Composable
fun Modifier.echoLiquidGlass(
    shape: CornerBasedShape = RoundedCornerShape(28.dp),
    applyEdgeEffects: Boolean = true,
    tintColor: Color? = null,
    blurRadiusDp: Float? = null,
    surfaceOpacity: Float? = null,
    component: GlassComponent? = null,
    interactiveScale: Float = 1f,
): Modifier {
    val backdrop = LocalAppBackdrop.current
    val echoGlass = LocalEchoGlassSettings.current
    val auraColors = AuraTheme.colors
    val isDefaultClearGlass = tintColor == null && echoGlass.surfaceTintColor == Color.Unspecified
    val adaptiveTint = when {
        auraColors.obsidian.luminance() > 0.5f -> Color(0xFFFAFAFA)
        isDefaultClearGlass -> Color(0xFF1E2534)
        else -> Color(0xFF1C2230)
    }
    val resolvedTint = when {
        tintColor != null && tintColor != Color.Unspecified -> tintColor
        echoGlass.surfaceTintColor != Color.Unspecified -> echoGlass.surfaceTintColor
        else -> adaptiveTint
    }
    val isComponentGlassActive = component?.let { echoGlass.isEnabledFor(it) } ?: echoGlass.globalEnabled
    if (backdrop == null || !isEchoGlassSupported() || !isComponentGlassActive) {
        return this.background(resolvedTint.copy(alpha = if (isDefaultClearGlass) 0.28f else 0.88f), shape)
    }

    val customization = LocalUiCustomization.current
    val mat = customization.liquidMaterial
    val resolvedBlur = (blurRadiusDp ?: echoGlass.blurRadiusDp.takeIf { it >= 0f } ?: mat.blurDp).coerceIn(0f, 100f)
    val resolutionScale = echoGlassResolutionScale(resolvedBlur)
    val density = LocalDensity.current
    val blurPx = with(density) { resolvedBlur.dp.toPx() } * resolutionScale
    val effectiveLensHeight = if (echoGlass.lensHeight > 0f) echoGlass.lensHeight.coerceIn(0.55f, 1f) else 0f
    val effectiveLensAmount = if (echoGlass.lensAmount > 0f) echoGlass.lensAmount.coerceIn(0.60f, 1f) else 0f
    val lensScale = interactiveScale.coerceIn(0.8f, 1.5f)
    val lensHeightPx = with(density) { (effectiveLensHeight * LENS_MAX_DP * lensScale).coerceIn(0f, LENS_MAX_DP).dp.toPx() } * resolutionScale
    val lensAmountPx = with(density) { (effectiveLensAmount * LENS_MAX_DP * lensScale).coerceIn(0f, LENS_MAX_DP).dp.toPx() } * resolutionScale

    val rawOpacity = (surfaceOpacity ?: echoGlass.surfaceOpacity).coerceIn(0f, 1f)
    val resolvedOpacity = if (isDefaultClearGlass && surfaceOpacity == null) {
        (rawOpacity * 0.65f).coerceIn(0.10f, 0.24f)
    } else {
        rawOpacity
    }
    val saturation = echoGlassSaturation(echoGlass.vibrancy)

    // Memoize all lambdas passed to drawBackdrop so DrawBackdropElement.equals() succeeds
    // and updateEffects() does not rebuild RuntimeShader / BlurEffect on unrelated recompositions.
    val shapeLambda = remember<() -> Shape>(
        shape, resolvedBlur, lensHeightPx, lensAmountPx, resolvedOpacity, resolvedTint,
        echoGlass.depthEffect, echoGlass.chromaticAberration, saturation
    ) {
        { shape }
    }

    val effectsLambda = remember<BackdropEffectScope.() -> Unit>(
        shape, resolvedBlur, lensHeightPx, lensAmountPx, resolvedOpacity, resolvedTint,
        echoGlass.depthEffect, echoGlass.chromaticAberration, saturation
    ) {
        {
            if (saturation != 1f) {
                colorControls(saturation = saturation)
            }
            if (blurPx > 0f) {
                blur(blurPx)
            }
            if (applyEdgeEffects &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                size.isSpecified &&
                size.width > 0f &&
                size.height > 0f &&
                (lensHeightPx > 0f || lensAmountPx > 0f)
            ) {
                lens(
                    refractionHeight = lensHeightPx,
                    refractionAmount = lensAmountPx,
                    depthEffect = echoGlass.depthEffect,
                    chromaticAberration = echoGlass.chromaticAberration
                )
            }
        }
    }

    val highlightLambda = remember<(() -> Highlight?)?>(
        shape, resolvedBlur, lensHeightPx, lensAmountPx, resolvedOpacity, resolvedTint,
        echoGlass.depthEffect, echoGlass.chromaticAberration, saturation
    ) {
        if (applyEdgeEffects) ({ Highlight.Default }) else null
    }

    val shadowLambda = remember<(() -> Shadow?)?>(
        shape, resolvedBlur, lensHeightPx, lensAmountPx, resolvedOpacity, resolvedTint,
        echoGlass.depthEffect, echoGlass.chromaticAberration, saturation
    ) {
        if (applyEdgeEffects) ({ Shadow.Default }) else null
    }

    val onDrawSurfaceLambda = remember<DrawScope.() -> Unit>(
        shape, resolvedBlur, lensHeightPx, lensAmountPx, resolvedOpacity, resolvedTint,
        echoGlass.depthEffect, echoGlass.chromaticAberration, saturation
    ) {
        {
            if (resolvedOpacity > 0f) {
                drawRect(
                    color = resolvedTint.copy(alpha = resolvedOpacity),
                    size = size
                )
            }
        }
    }

    return drawBackdrop(
        backdrop = backdrop,
        shape = shapeLambda,
        effects = effectsLambda,
        highlight = highlightLambda,
        shadow = shadowLambda,
        onDrawSurface = onDrawSurfaceLambda,
        backdropScale = resolutionScale
    )
}
