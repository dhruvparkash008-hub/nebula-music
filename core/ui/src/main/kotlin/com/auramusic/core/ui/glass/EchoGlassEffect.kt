package com.auramusic.core.ui.glass

import android.os.Build
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.auramusic.core.ui.backdrop.Backdrop
import com.auramusic.core.ui.backdrop.drawBackdrop
import com.auramusic.core.ui.backdrop.effects.blur
import com.auramusic.core.ui.backdrop.effects.colorControls
import com.auramusic.core.ui.backdrop.effects.lens
import com.auramusic.core.ui.backdrop.highlight.Highlight
import com.auramusic.core.ui.backdrop.shadow.Shadow
import com.auramusic.core.ui.theme.AuraTheme
import com.auramusic.core.ui.theme.LocalUiCustomization

/**
 * Runtime Echo Music Liquid Glass configuration, synced from Settings.
 */
data class EchoGlassSettingsState(
    val globalEnabled: Boolean = true,
    val blurRadiusDp: Float = 12f,
    val lensHeight: Float = 0.5f,
    val lensAmount: Float = 0.5f,
    val surfaceOpacity: Float = 0.34f,
    val chromaticAberration: Boolean = true,
    val depthEffect: Boolean = true,
    val playerEnabled: Boolean = true,
    val miniPlayerEnabled: Boolean = true,
    val navBarEnabled: Boolean = true,
)

val LocalEchoGlassSettings = staticCompositionLocalOf { EchoGlassSettingsState() }

/**
 * Echo Music's `Backdrop` CompositionLocal so floating Liquid Glass pills
 * refract the live Paisley/Mandala + ShaderGradient app canvas underneath.
 */
val LocalAppBackdrop = staticCompositionLocalOf<Backdrop?> { null }

private const val LENS_MAX_DP = 44f
private const val MIN_GLASS_RESOLUTION_SCALE = 0.33f
private const val FULL_QUALITY_BLUR_DP = 8f

private fun echoGlassResolutionScale(blurRadiusDp: Float): Float {
    val t = (blurRadiusDp / FULL_QUALITY_BLUR_DP).coerceIn(0f, 1f)
    return 1f - t * (1f - MIN_GLASS_RESOLUTION_SCALE)
}

@Composable
fun Modifier.echoLiquidGlass(
    shape: CornerBasedShape = RoundedCornerShape(28.dp),
    applyEdgeEffects: Boolean = true,
    tintColor: Color? = null,
    blurRadiusDp: Float? = null,
    surfaceOpacity: Float? = null
): Modifier {
    val backdrop = LocalAppBackdrop.current
    val echoGlass = LocalEchoGlassSettings.current
    if (backdrop == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return this

    val customization = LocalUiCustomization.current
    val mat = customization.liquidMaterial
    val resolvedBlur = (blurRadiusDp ?: echoGlass.blurRadiusDp.takeIf { it > 0f } ?: mat.blurDp).coerceIn(2f, 28f)
    val resolutionScale = echoGlassResolutionScale(resolvedBlur)
    val density = LocalDensity.current
    val blurPx = with(density) { resolvedBlur.dp.toPx() } * resolutionScale
    val lensHeightPx = with(density) { (echoGlass.lensHeight * LENS_MAX_DP).coerceIn(0f, LENS_MAX_DP).dp.toPx() } * resolutionScale
    val lensAmountPx = with(density) { (echoGlass.lensAmount * LENS_MAX_DP).coerceIn(0f, LENS_MAX_DP).dp.toPx() } * resolutionScale

    val auraColors = AuraTheme.colors
    val resolvedTint = tintColor ?: auraColors.glassFill
    val resolvedOpacity = surfaceOpacity ?: echoGlass.surfaceOpacity.coerceIn(0.05f, 0.75f)

    // When Liquid Glass is turned OFF, switch cleanly to normal frosted blur (no lens refraction shader)
    if (!echoGlass.globalEnabled) {
        return drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = {
                if (blurPx > 0f) blur(blurPx)
            },
            highlight = null,
            shadow = null,
            onDrawSurface = {
                if (resolvedOpacity > 0f) {
                    drawRect(color = resolvedTint.copy(alpha = resolvedOpacity.coerceAtLeast(0.45f)), size = size)
                }
            },
            backdropScale = resolutionScale
        )
    }

    return drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            colorControls(saturation = 1.45f)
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
                    chromaticAberration = echoGlass.chromaticAberration && mat.chromaticAberration > 0.01f
                )
            }
        },
        highlight = if (applyEdgeEffects) ({ Highlight.Default }) else null,
        shadow = if (applyEdgeEffects) ({ Shadow.Default }) else null,
        onDrawSurface = {
            if (resolvedOpacity > 0f) {
                drawRect(
                    color = resolvedTint.copy(alpha = resolvedOpacity),
                    size = size
                )
            }
        },
        backdropScale = resolutionScale
    )
}
