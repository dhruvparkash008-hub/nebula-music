package com.auramusic.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auramusic.app.AuraSettingsDataStore
import com.auramusic.core.model.UiCustomizationConfig
import com.auramusic.core.ui.components.IosSwitch
import com.auramusic.core.ui.components.SettingsRow
import com.auramusic.core.ui.glass.NebulaGlassDialog
import com.auramusic.core.ui.glass.NebulaGlassSlider
import com.auramusic.core.ui.theme.AuraTheme
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Echo Music's exact 5-group Liquid Glass Settings screen (`GlassEffectSettings.kt`).
 */
@Composable
fun EchoLiquidGlassSettingsScreen(
    liquidGlassEnabled: Boolean,
    vibrancy: Float,
    blurRadius: Float,
    lensHeight: Float,
    lensAmount: Float,
    chromaticAberration: Boolean,
    depthEffect: Boolean,
    surfaceTintColorInt: Int,
    surfaceOpacity: Float,
    textColorInt: Int,
    playerEnabled: Boolean,
    miniPlayerEnabled: Boolean,
    navBarEnabled: Boolean,
    uiConfig: UiCustomizationConfig,
    onUpdateUiConfig: ((UiCustomizationConfig) -> UiCustomizationConfig) -> Unit,
    onBack: () -> Unit,
    bottomInsetPadding: PaddingValues = PaddingValues(bottom = 110.dp),
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = AuraTheme.colors

    var activeSlider by remember { mutableStateOf<EchoSliderSpec?>(null) }
    var activeColorTarget by remember { mutableStateOf<EchoColorTarget?>(null) }
    var showGlassLab by remember { mutableStateOf(false) }

    if (showGlassLab) {
        NebulaGlassTestScreen(
            onBack = { showGlassLab = false },
            bottomInsetPadding = bottomInsetPadding,
            modifier = modifier
        )
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(bottomInsetPadding)
            .padding(bottom = 24.dp),
    ) {
        // BitChord-style transparent top bar with back + centered title
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.align(Alignment.CenterStart),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = colors.textPrimary,
                )
            }
            Text(
                text = "Liquid Glass (Beta)",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = colors.textPrimary,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        // 1. Liquid Glass (Beta)
        EchoGlassGroup(header = "Liquid Glass (Beta)") {
            SettingsRow(
                icon = Icons.Rounded.WaterDrop,
                title = "Enable Liquid Glass",
                subtitle = "Rendering liquid glass is performance heavy and may reduce smoothness and battery life on some devices",
                trailing = {
                    IosSwitch(
                        checked = liquidGlassEnabled,
                        onCheckedChange = { v -> scope.launch { AuraSettingsDataStore.setLiquidGlass(context, v) } },
                    )
                },
                onClick = { scope.launch { AuraSettingsDataStore.setLiquidGlass(context, !liquidGlassEnabled) } },
            )
            EchoInsetDivider()
            SettingsRow(
                icon = Icons.Rounded.Palette,
                title = "Open Liquid Glass Showcase Demo",
                subtitle = "Preview all 21 refractive glass controls over your photo",
                onClick = {
                    context.startActivity(android.content.Intent(context, LiquidGlassDemoActivity::class.java))
                },
            )
        }

        // 2. Navigation Bar Style
        EchoGlassGroup(header = "Navigation Bar Style") {
            SettingsRow(
                icon = Icons.Rounded.Apps,
                title = "Apple style navigation bar",
                subtitle = "iOS style floating tab bar that shrinks while scrolling",
                trailing = {
                    IosSwitch(
                        checked = uiConfig.collapsibleBottomBar,
                        onCheckedChange = { v -> onUpdateUiConfig { it.copy(collapsibleBottomBar = v) } },
                    )
                },
                onClick = { onUpdateUiConfig { it.copy(collapsibleBottomBar = !it.collapsibleBottomBar) } },
            )
            EchoInsetDivider()
            SettingsRow(
                icon = Icons.Rounded.BlurOn,
                title = "Progressive Top Blur",
                subtitle = "Feathered blur behind status bar & headers",
                trailing = {
                    IosSwitch(
                        checked = uiConfig.progressiveTopBlur,
                        onCheckedChange = { v -> onUpdateUiConfig { it.copy(progressiveTopBlur = v) } },
                    )
                },
                onClick = { onUpdateUiConfig { it.copy(progressiveTopBlur = !it.progressiveTopBlur) } },
            )
        }

        // 3. Effects
        EchoGlassGroup(header = "Effects") {
            SettingsRow(
                icon = Icons.Rounded.Contrast,
                title = "Vibrancy",
                subtitle = "Boost saturation of the glass backdrop",
                value = String.format(Locale.US, "%.2f", vibrancy),
                enabled = liquidGlassEnabled,
                onClick = {
                    activeSlider = EchoSliderSpec(
                        title = "Vibrancy",
                        initial = vibrancy,
                        default = 1f,
                        range = 0f..2f,
                        format = "%.2f",
                        onApply = { v -> scope.launch { AuraSettingsDataStore.setGlassVibrancy(context, v) } }
                    )
                },
            )
            EchoInsetDivider()
            SettingsRow(
                icon = Icons.Rounded.BlurOn,
                title = "Blur Radius",
                subtitle = "Amount of blur on the glass surface",
                value = String.format(Locale.US, "%.0f", blurRadius),
                enabled = liquidGlassEnabled,
                onClick = {
                    activeSlider = EchoSliderSpec(
                        title = "Blur Radius",
                        initial = blurRadius,
                        default = 8f,
                        range = 0f..100f,
                        format = "%.0f",
                        onApply = { v ->
                            scope.launch { AuraSettingsDataStore.setGlassBlurRadius(context, v) }
                            onUpdateUiConfig { it.copy(glassBlurDp = v) }
                        }
                    )
                },
            )
            EchoInsetDivider()
            SettingsRow(
                icon = Icons.Rounded.Tune,
                title = "Lens Refraction Height",
                subtitle = "Edge bezel band height (0–48 dp)",
                value = String.format(Locale.US, "%.2f", lensHeight),
                enabled = liquidGlassEnabled,
                onClick = {
                    activeSlider = EchoSliderSpec(
                        title = "Lens Refraction Height",
                        initial = lensHeight,
                        default = 0.5f,
                        range = 0f..1f,
                        format = "%.2f",
                        onApply = { v -> scope.launch { AuraSettingsDataStore.setGlassLensHeight(context, v) } }
                    )
                },
            )
            EchoInsetDivider()
            SettingsRow(
                icon = Icons.Rounded.Tune,
                title = "Lens Refraction Amount",
                subtitle = "Optical bending strength at edges",
                value = String.format(Locale.US, "%.2f", lensAmount),
                enabled = liquidGlassEnabled,
                onClick = {
                    activeSlider = EchoSliderSpec(
                        title = "Lens Refraction Amount",
                        initial = lensAmount,
                        default = 0.5f,
                        range = 0f..1f,
                        format = "%.2f",
                        onApply = { v ->
                            scope.launch { AuraSettingsDataStore.setGlassLensAmount(context, v) }
                            onUpdateUiConfig { it.copy(refractionStrength = v * 20f) }
                        }
                    )
                },
            )
            EchoInsetDivider()
            SettingsRow(
                icon = Icons.Rounded.Palette,
                title = "Chromatic Aberration",
                subtitle = "7-band prismatic edge dispersion",
                enabled = liquidGlassEnabled,
                trailing = {
                    IosSwitch(
                        checked = chromaticAberration,
                        onCheckedChange = { v -> scope.launch { AuraSettingsDataStore.setGlassChromatic(context, v) } },
                        enabled = liquidGlassEnabled,
                    )
                },
                onClick = { scope.launch { AuraSettingsDataStore.setGlassChromatic(context, !chromaticAberration) } },
            )
            EchoInsetDivider()
            SettingsRow(
                icon = Icons.Rounded.Layers,
                title = "Depth Effect",
                subtitle = "Elevated specular highlights & rim lighting",
                enabled = liquidGlassEnabled,
                trailing = {
                    IosSwitch(
                        checked = depthEffect,
                        onCheckedChange = { v -> scope.launch { AuraSettingsDataStore.setGlassDepth(context, v) } },
                        enabled = liquidGlassEnabled,
                    )
                },
                onClick = { scope.launch { AuraSettingsDataStore.setGlassDepth(context, !depthEffect) } },
            )
        }

        // 4. Appearance
        EchoGlassGroup(header = "Appearance") {
            SettingsRow(
                icon = Icons.Rounded.ColorLens,
                title = "Surface Tint",
                subtitle = "Tint color applied to the glass surface",
                value = if (surfaceTintColorInt == 0) "Adaptive" else "Custom",
                enabled = liquidGlassEnabled,
                onClick = {
                    activeColorTarget = EchoColorTarget(
                        title = "Surface Tint",
                        currentArgb = surfaceTintColorInt,
                        onSelect = { argb -> scope.launch { AuraSettingsDataStore.setGlassTintColor(context, argb) } }
                    )
                },
            )
            EchoInsetDivider()
            SettingsRow(
                icon = Icons.Rounded.Opacity,
                title = "Surface Opacity",
                subtitle = "Opacity of the glass tint overlay for readability",
                value = String.format(Locale.US, "%.2f", surfaceOpacity),
                enabled = liquidGlassEnabled,
                onClick = {
                    activeSlider = EchoSliderSpec(
                        title = "Surface Opacity",
                        initial = surfaceOpacity,
                        default = 0.4f,
                        range = 0f..1f,
                        format = "%.2f",
                        onApply = { v -> scope.launch { AuraSettingsDataStore.setGlassOpacity(context, v) } }
                    )
                },
            )
            EchoInsetDivider()
            SettingsRow(
                icon = Icons.Rounded.ColorLens,
                title = "Glass Text Color",
                subtitle = "Text color used on glass surfaces",
                value = if (textColorInt == 0) "Adaptive" else "Custom",
                enabled = liquidGlassEnabled,
                onClick = {
                    activeColorTarget = EchoColorTarget(
                        title = "Glass Text Color",
                        currentArgb = textColorInt,
                        onSelect = { argb -> scope.launch { AuraSettingsDataStore.setGlassTextColor(context, argb) } }
                    )
                },
            )
        }

        // 5. Per Component
        EchoGlassGroup(header = "Per Component") {
            SettingsRow(
                icon = Icons.Rounded.PlayCircle,
                title = "Glass Player",
                subtitle = "Apply liquid glass to full player accents",
                enabled = liquidGlassEnabled,
                trailing = {
                    IosSwitch(
                        checked = playerEnabled,
                        onCheckedChange = { v -> scope.launch { AuraSettingsDataStore.setGlassPlayer(context, v) } },
                        enabled = liquidGlassEnabled,
                    )
                },
                onClick = { scope.launch { AuraSettingsDataStore.setGlassPlayer(context, !playerEnabled) } },
            )
            EchoInsetDivider()
            SettingsRow(
                icon = Icons.Rounded.PhoneAndroid,
                title = "Glass Mini Player",
                subtitle = "Apply liquid glass to the mini-player pill",
                enabled = liquidGlassEnabled,
                trailing = {
                    IosSwitch(
                        checked = miniPlayerEnabled,
                        onCheckedChange = { v -> scope.launch { AuraSettingsDataStore.setGlassMiniPlayer(context, v) } },
                        enabled = liquidGlassEnabled,
                    )
                },
                onClick = { scope.launch { AuraSettingsDataStore.setGlassMiniPlayer(context, !miniPlayerEnabled) } },
            )
            EchoInsetDivider()
            SettingsRow(
                icon = Icons.Rounded.Apps,
                title = "Glass Navigation Bar",
                subtitle = "Apply liquid glass to the floating dock",
                enabled = liquidGlassEnabled,
                trailing = {
                    IosSwitch(
                        checked = navBarEnabled,
                        onCheckedChange = { v -> scope.launch { AuraSettingsDataStore.setGlassNavBar(context, v) } },
                        enabled = liquidGlassEnabled,
                    )
                },
                onClick = { scope.launch { AuraSettingsDataStore.setGlassNavBar(context, !navBarEnabled) } },
            )
            EchoInsetDivider()
            SettingsRow(
                icon = Icons.Rounded.Tune,
                title = "Liquid Glass Interactive Lab",
                subtitle = "Test buttons, long-press dock, toggle, slider, menus & dialogs",
                onClick = { showGlassLab = true },
            )
        }
    }

    activeSlider?.let { spec ->
        var sliderVal by remember(spec) { mutableFloatStateOf(spec.initial) }
        NebulaGlassDialog(
            onDismissRequest = { activeSlider = null },
            title = spec.title,
            dismissLabel = "Cancel",
            confirmLabel = "Apply",
            onConfirm = {
                spec.onApply(sliderVal)
                activeSlider = null
            }
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = String.format(Locale.US, spec.format, sliderVal),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(12.dp))
                NebulaGlassSlider(
                    value = sliderVal,
                    onValueChange = { sliderVal = it },
                    valueRange = spec.range,
                    activeColor = colors.accent
                )
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = { sliderVal = spec.default }) {
                    Text("Reset to Default")
                }
            }
        }
    }

    activeColorTarget?.let { target ->
        val swatches = listOf(
            0 to "Adaptive",
            Color(0xFF121212).toArgb() to "Obsidian",
            Color(0xFF1C1C22).toArgb() to "Graphite",
            Color(0xFFFAFAFA).toArgb() to "Frosted White",
            Color(0xFF0A84FF).toArgb() to "Cobalt",
            Color(0xFFBF5AF2).toArgb() to "Violet",
            Color(0xFFFF375F).toArgb() to "Crimson",
            Color(0xFF30D158).toArgb() to "Emerald",
        )
        AlertDialog(
            onDismissRequest = { activeColorTarget = null },
            title = { Text(target.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    swatches.chunked(4).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            rowItems.forEach { (argb, label) ->
                                val selected = target.currentArgb == argb
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            target.onSelect(argb)
                                            activeColorTarget = null
                                        }
                                        .padding(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .then(
                                                if (argb == 0) {
                                                    Modifier.drawBehind {
                                                        val halfW = size.width / 2f
                                                        drawRect(
                                                            color = Color(0xFF121212),
                                                            topLeft = Offset.Zero,
                                                            size = Size(halfW, size.height),
                                                        )
                                                        drawRect(
                                                            color = Color(0xFFFAFAFA),
                                                            topLeft = Offset(halfW, 0f),
                                                            size = Size(halfW, size.height),
                                                        )
                                                    }
                                                } else {
                                                    Modifier.background(Color(argb))
                                                }
                                            )
                                            .border(
                                                width = if (selected) 2.dp else 1.dp,
                                                color = if (selected) colors.accent else colors.dividerSubtle,
                                                shape = CircleShape,
                                            )
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = colors.textSecondary,
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        target.onSelect(0)
                        activeColorTarget = null
                    }
                ) { Text("Reset Adaptive") }
            },
            dismissButton = {
                TextButton(onClick = { activeColorTarget = null }) { Text("Cancel") }
            },
        )
    }
}

private data class EchoSliderSpec(
    val title: String,
    val initial: Float,
    val default: Float,
    val range: ClosedFloatingPointRange<Float>,
    val format: String,
    val onApply: (Float) -> Unit,
)

private data class EchoColorTarget(
    val title: String,
    val currentArgb: Int,
    val onSelect: (Int) -> Unit,
)

@Composable
private fun EchoGlassGroup(
    header: String,
    content: @Composable () -> Unit,
) {
    val colors = AuraTheme.colors
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
        Text(
            text = header.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                color = colors.textSecondary,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.0.sp,
            ),
            modifier = Modifier.padding(start = 6.dp, top = 12.dp, bottom = 8.dp),
        )
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = colors.surfaceCard,
            tonalElevation = 0.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column { content() }
        }
    }
}

@Composable
private fun EchoInsetDivider() {
    androidx.compose.material3.HorizontalDivider(
        modifier = Modifier.padding(start = 52.dp),
        thickness = 0.5.dp,
        color = AuraTheme.colors.dividerSubtle,
    )
}
