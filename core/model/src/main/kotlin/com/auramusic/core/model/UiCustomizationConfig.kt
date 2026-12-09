package com.auramusic.core.model

import kotlinx.serialization.Serializable

enum class AuraThemePreset(val displayName: String, val subtitle: String, val isLight: Boolean = false) {
    APPLE_DARK("Swara Kajal", "Kajal ink, sindoor & kansa gold"),
    LIQUID_GLASS_OLED("Liquid Glass OLED", "True black with high-refraction glass"),
    OBSIDIAN_MIDNIGHT("Obsidian Indigo", "Midnight slate & brass"),
    DYNAMIC_ALBUM("Dynamic Album Art", "Adapts accent to current track"),
    LIGHT_FROSTED("Sandalwood Light", "Warm chalk & terracotta", isLight = true),
    NEON_CYBER("Neon Cyber", "Electric cyan & violet glow"),
    WARM_VINYL("Warm Vinyl", "Amber & analog espresso")
}

enum class QuickLiquidMaterial(
    val displayName: String,
    val blurDp: Float,
    val tintAlpha: Float,
    val refractionPx: Float,
    val bezelPx: Float,
    val chromaticAberration: Float
) {
    CLEAR("Clear", 4f, 0.06f, 18f, 32f, 0.20f),
    THIN("Thin", 10f, 0.14f, 14f, 26f, 0.16f),
    REGULAR("Regular", 16f, 0.34f, 11f, 28f, 0.14f),
    THICK("Thick", 22f, 0.56f, 8f, 26f, 0.10f),
    ULTRA("Ultra", 26f, 0.72f, 6f, 24f, 0.08f),
    ADAPTIVE("Adaptive", 14f, 0.24f, 14f, 28f, 0.16f)
}

enum class ArtworkStyle(val displayName: String) {
    ROUNDED_CARD("Rounded Card"),
    VINYL_SPIN("Vinyl Disc"),
    FULL_BLEED("Full Bleed")
}

enum class AuraFontPreset(val displayName: String) {
    SYSTEM_DEFAULT("Outfit + Jakarta"),
    MODERN_SANS("Plus Jakarta Sans"),
    EDITORIAL_SERIF("Instrument Serif"),
    TECH_MONO("JetBrains Mono"),
    ROUNDED_CLEAN("Space Grotesk")
}

enum class BackgroundStyle(val displayName: String) {
    GALAXY_WALLPAPER("Galaxy Wallpaper"),
    NEBULA_GRADIENT("Nebula Gradient"),
    STATIC_OBSIDIAN("Static Obsidian")
}

@Serializable
data class UiCustomizationConfig(
    val themePreset: AuraThemePreset = AuraThemePreset.APPLE_DARK,
    val fontPreset: AuraFontPreset = AuraFontPreset.SYSTEM_DEFAULT,
    val liquidMaterial: QuickLiquidMaterial = QuickLiquidMaterial.REGULAR,
    val customAccentHex: Long? = null,
    val glassBlurDp: Float = 16f,
    val refractionStrength: Float = 11f,
    val cardCornerRadiusDp: Float = 18f,
    val meshAnimationSpeed: Float = 1.0f,
    val artworkStyle: ArtworkStyle = ArtworkStyle.ROUNDED_CARD,
    val backgroundStyle: BackgroundStyle = BackgroundStyle.GALAXY_WALLPAPER,
    val lyricsFontSizeSp: Float = 26f,
    val lyricsBlurEnabled: Boolean = true,
    val lyricsWordSyncEnabled: Boolean = true,
    val showQualityBadges: Boolean = true,
    val collapsibleBottomBar: Boolean = true,
    val hapticFeedbackEnabled: Boolean = true,
    val progressiveTopBlur: Boolean = true,
    val cosmicAvatarPreset: String = "SATURN",
    val customAvatarUri: String? = null,
    val dotMatrixRevealEnabled: Boolean = false,
    val animationSpeedMultiplier: Float = 1.0f
)
