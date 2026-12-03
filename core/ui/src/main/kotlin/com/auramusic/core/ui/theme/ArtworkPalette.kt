package com.auramusic.core.ui.theme

import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * Dynamic, artwork-driven Material palette extracted from album art,
 * ported from BitChord's `ArtworkPalette.kt`.
 */
@Immutable
data class ArtworkPalette(
    val background: Color,
    val wash: Color,
    val elevated: Color,
    val accent: Color,
    val onBackground: Color,
    val onBackgroundVariant: Color,
    val divider: Color,
)

private val paletteCache = ConcurrentHashMap<String, Color>()

@Composable
fun rememberArtworkPalette(
    imageUrl: String?,
    dark: Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f,
): ArtworkPalette {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    var seedColor by remember(imageUrl) { mutableStateOf(imageUrl?.let { paletteCache[it] }) }

    LaunchedEffect(imageUrl) {
        if (imageUrl.isNullOrBlank() || paletteCache.containsKey(imageUrl)) return@LaunchedEffect
        val extracted = withContext(Dispatchers.IO) {
            runCatching {
                val loader = SingletonImageLoader.get(context)
                val req = ImageRequest.Builder(context)
                    .data(imageUrl)
                    .size(96)
                    .allowHardware(false)
                    .build()
                val res = loader.execute(req) as? SuccessResult ?: return@runCatching null
                val bmp = res.image.toBitmap()
                extractDominantVibrantColor(bmp)
            }.getOrNull()
        }
        if (extracted != null) {
            paletteCache[imageUrl] = extracted
            seedColor = extracted
        }
    }

    val targetBg = seedColor?.let { c ->
        if (dark) Color(
            red = (c.red * 0.22f).coerceIn(0.03f, 0.24f),
            green = (c.green * 0.22f).coerceIn(0.03f, 0.24f),
            blue = (c.blue * 0.24f).coerceIn(0.04f, 0.28f),
            alpha = 1f
        ) else Color(
            red = 0.90f + c.red * 0.08f,
            green = 0.90f + c.green * 0.08f,
            blue = 0.90f + c.blue * 0.08f,
            alpha = 1f
        )
    } ?: scheme.background

    val targetAccent = seedColor?.let { c ->
        val lum = c.luminance()
        if (dark && lum < 0.35f) Color(
            red = (c.red + 0.35f).coerceAtMost(1f),
            green = (c.green + 0.35f).coerceAtMost(1f),
            blue = (c.blue + 0.35f).coerceAtMost(1f),
            alpha = 1f
        ) else c
    } ?: scheme.primary

    val animBg by animateColorAsState(targetBg, tween(450), label = "artBg")
    val animAccent by animateColorAsState(targetAccent, tween(450), label = "artAccent")

    return ArtworkPalette(
        background = animBg,
        wash = animBg.copy(alpha = 0.85f),
        elevated = if (dark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f),
        accent = animAccent,
        onBackground = if (dark) Color(0xFFFFF2DE) else Color(0xFF1A1412),
        onBackgroundVariant = if (dark) Color(0xCCFFF2DE) else Color(0xB31A1412),
        divider = if (dark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.12f),
    )
}

private fun extractDominantVibrantColor(bitmap: Bitmap): Color {
    val w = bitmap.width
    val h = bitmap.height
    var rSum = 0L
    var gSum = 0L
    var bSum = 0L
    var count = 0L
    val stepX = (w / 16).coerceAtLeast(1)
    val stepY = (h / 16).coerceAtLeast(1)

    for (y in 0 until h step stepY) {
        for (x in 0 until w step stepX) {
            val px = bitmap.getPixel(x, y)
            val r = (px shr 16) and 0xFF
            val g = (px shr 8) and 0xFF
            val b = px and 0xFF
            val maxC = maxOf(r, g, b)
            val minC = minOf(r, g, b)
            // Prefer vibrant pixels over pure black/white
            val weight = if (maxC - minC > 28) 3L else 1L
            rSum += r * weight
            gSum += g * weight
            bSum += b * weight
            count += weight
        }
    }
    if (count == 0L) return Color(0xFF7C4DFF)
    return Color(
        red = (rSum / count) / 255f,
        green = (gSum / count) / 255f,
        blue = (bSum / count) / 255f,
        alpha = 1f
    )
}
