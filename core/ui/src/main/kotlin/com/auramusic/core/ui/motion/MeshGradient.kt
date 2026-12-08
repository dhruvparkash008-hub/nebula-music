package com.auramusic.core.ui.motion

import android.util.LruCache
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.auramusic.core.ui.theme.AuraTheme
import com.auramusic.core.ui.theme.LocalUiCustomization
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.sin

@Immutable
data class MeshPalette(
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val quaternary: Color
) {
    companion object {
        val Default = MeshPalette(
            primary = Color(0xFF4A0E1C),
            secondary = Color(0xFF1A102B),
            tertiary = Color(0xFF0D1D2C),
            quaternary = Color(0xFF2B0B14)
        )
    }
}

private object MeshPaletteCache {
    private val cache = LruCache<String, MeshPalette>(64)

    fun get(url: String): MeshPalette? = cache.get(url)

    fun put(url: String, palette: MeshPalette) {
        cache.put(url, palette)
    }
}

/**
 * Extracts 4 atmospheric, luminance-balanced colors from [artworkUrl] via [Palette],
 * cached by URL to prevent flicker, crossfades over 1200ms, and gently drifts radial blobs
 * at 120Hz inside [Canvas] without triggering recomposition.
 */
@Composable
fun MeshGradientBackground(
    artworkUrl: String?,
    modifier: Modifier = Modifier,
    baseColor: Color = AuraTheme.colors.obsidian,
    fallbackPalette: MeshPalette = MeshPalette.Default,
    paused: Boolean = false
) {
    val context = LocalContext.current
    val customization = LocalUiCustomization.current
    val isLight = AuraTheme.colors.isLight
    val speed = customization.meshAnimationSpeed.coerceIn(0.1f, 3.0f)
    val duration1 = (18000f / speed).toInt().coerceIn(4000, 180000)
    val duration2 = (24000f / speed).toInt().coerceIn(5000, 240000)
    val alphaScale = if (isLight) 0.36f else 1.0f
    var targetPalette by remember(artworkUrl) {
        mutableStateOf(
            if (artworkUrl != null) MeshPaletteCache.get(artworkUrl) ?: fallbackPalette
            else fallbackPalette
        )
    }

    LaunchedEffect(artworkUrl) {
        if (artworkUrl.isNullOrBlank()) {
            targetPalette = fallbackPalette
            return@LaunchedEffect
        }
        MeshPaletteCache.get(artworkUrl)?.let { cached ->
            targetPalette = cached
            return@LaunchedEffect
        }

        val extracted = withContext(Dispatchers.IO) {
            runCatching {
                val loader = SingletonImageLoader.get(context)
                val request = ImageRequest.Builder(context)
                    .data(artworkUrl)
                    .size(128)
                    .allowHardware(false)
                    .build()
                val result = loader.execute(request)
                if (result is SuccessResult) {
                    val bitmap = result.image.toBitmap()
                    val palette = Palette.from(bitmap).maximumColorCount(16).generate()
                    val defaultArgb = fallbackPalette.primary.toArgb()

                    val c1 = palette.getVibrantColor(
                        palette.getDominantColor(defaultArgb)
                    ).clampForMesh(maxLightness = 0.42f, minSaturation = 0.25f)

                    val c2 = palette.getDarkVibrantColor(
                        palette.getMutedColor(fallbackPalette.secondary.toArgb())
                    ).clampForMesh(maxLightness = 0.34f, minSaturation = 0.20f)

                    val c3 = palette.getDarkMutedColor(
                        palette.getDominantColor(fallbackPalette.tertiary.toArgb())
                    ).clampForMesh(maxLightness = 0.30f, minSaturation = 0.18f)

                    val c4 = palette.getLightVibrantColor(
                        palette.getVibrantColor(fallbackPalette.quaternary.toArgb())
                    ).clampForMesh(maxLightness = 0.38f, minSaturation = 0.22f)

                    MeshPalette(
                        primary = Color(c1),
                        secondary = Color(c2),
                        tertiary = Color(c3),
                        quaternary = Color(c4)
                    )
                } else {
                    fallbackPalette
                }
            }.getOrDefault(fallbackPalette)
        }

        MeshPaletteCache.put(artworkUrl, extracted)
        targetPalette = extracted
    }

    val colorAnimSpec = tween<Color>(durationMillis = 1200, easing = FastOutSlowInEasing)
    val c1State = animateColorAsState(targetPalette.primary, colorAnimSpec, label = "MeshC1")
    val c2State = animateColorAsState(targetPalette.secondary, colorAnimSpec, label = "MeshC2")
    val c3State = animateColorAsState(targetPalette.tertiary, colorAnimSpec, label = "MeshC3")
    val c4State = animateColorAsState(targetPalette.quaternary, colorAnimSpec, label = "MeshC4")

    val reduceMotion = rememberReduceMotion()
    val phase1State: androidx.compose.runtime.State<Float>?
    val phase2State: androidx.compose.runtime.State<Float>?
    if (reduceMotion || paused) {
        phase1State = null
        phase2State = null
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "MeshDrift")
        phase1State = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (Math.PI * 2.0).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = duration1, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "Phase1"
        )
        phase2State = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (Math.PI * 2.0).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = duration2, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "Phase2"
        )
    }

    Box(
        modifier = modifier
            .background(baseColor)
            .drawWithCache {
                val w = size.width
                val h = size.height
                if (w <= 0f || h <= 0f) {
                    return@drawWithCache onDrawBehind {}
                }

                val maxDim = maxOf(w, h)
                val r1 = maxDim * 0.72f
                val r2 = maxDim * 0.68f
                val r3 = maxDim * 0.70f
                val r4 = maxDim * 0.64f

                val b1 = Brush.radialGradient(
                    colors = listOf(c1State.value.copy(alpha = 0.78f * alphaScale), Color.Transparent),
                    center = Offset.Zero,
                    radius = r1
                )
                val b2 = Brush.radialGradient(
                    colors = listOf(c2State.value.copy(alpha = 0.70f * alphaScale), Color.Transparent),
                    center = Offset.Zero,
                    radius = r2
                )
                val b3 = Brush.radialGradient(
                    colors = listOf(c3State.value.copy(alpha = 0.65f * alphaScale), Color.Transparent),
                    center = Offset.Zero,
                    radius = r3
                )
                val b4 = Brush.radialGradient(
                    colors = listOf(c4State.value.copy(alpha = 0.58f * alphaScale), Color.Transparent),
                    center = Offset.Zero,
                    radius = r4
                )

                onDrawBehind {
                    val phase1 = phase1State?.value ?: 0.6f
                    val phase2 = phase2State?.value ?: 1.4f

                    val x1 = w * (0.28f + 0.14f * cos(phase1))
                    val y1 = h * (0.24f + 0.12f * sin(phase1))
                    translate(left = x1, top = y1) {
                        drawCircle(brush = b1, radius = r1, center = Offset.Zero)
                    }

                    val x2 = w * (0.76f + 0.12f * sin(phase2))
                    val y2 = h * (0.34f + 0.14f * cos(phase1 * 0.8f))
                    translate(left = x2, top = y2) {
                        drawCircle(brush = b2, radius = r2, center = Offset.Zero)
                    }

                    val x3 = w * (0.35f + 0.16f * sin(phase1 + 1.2f))
                    val y3 = h * (0.74f + 0.12f * cos(phase2))
                    translate(left = x3, top = y3) {
                        drawCircle(brush = b3, radius = r3, center = Offset.Zero)
                    }

                    val x4 = w * (0.74f + 0.14f * cos(phase2 + 0.7f))
                    val y4 = h * (0.78f + 0.10f * sin(phase2))
                    translate(left = x4, top = y4) {
                        drawCircle(brush = b4, radius = r4, center = Offset.Zero)
                    }
                }
            }
    )
}

private fun Int.clampForMesh(maxLightness: Float, minSaturation: Float): Int {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(this, hsl)
    hsl[1] = hsl[1].coerceIn(minSaturation, 0.88f)
    hsl[2] = hsl[2].coerceIn(0.14f, maxLightness)
    return ColorUtils.HSLToColor(hsl)
}
