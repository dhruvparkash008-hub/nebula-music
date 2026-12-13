package com.auramusic.core.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.auramusic.core.model.AuraFontPreset
import com.auramusic.core.model.AuraThemePreset
import com.auramusic.core.model.UiCustomizationConfig
import com.auramusic.core.ui.R

@Immutable
data class AuraColors(
    val obsidian: Color = Color(0xFF0A0A0C),
    val obsidianElevated: Color = Color(0xFF111114),
    val surfaceCard: Color = Color(0xFF17171B),
    val surfaceCardElevated: Color = Color(0xFF202026),
    val crimsonAccent: Color = Color(0xFF7C6BFF),
    val roseAccent: Color = Color(0xFFB366FF),
    val textPrimary: Color = Color(0xFFF4F4F6),
    val textSecondary: Color = Color(0xFF9E9EA8),
    val textTertiary: Color = Color(0xFF64646E),
    val glassFill: Color = Color(0x9E121216),
    val glassTint: Color = Color(0x14FFFFFF),
    val glassBorderTop: Color = Color(0x24FFFFFF),
    val glassBorderBottom: Color = Color(0x0DFFFFFF),
    val losslessGold: Color = Color(0xFFF5C26B),
    val dividerSubtle: Color = Color(0x16FFFFFF),
    val isLight: Boolean = false
) {
    val accent: Color get() = crimsonAccent
    val background: Color get() = obsidian
}

val LocalAuraColors = staticCompositionLocalOf { AuraColors() }
val LocalUiCustomization = staticCompositionLocalOf { UiCustomizationConfig() }

private fun resolveAuraColors(
    customization: UiCustomizationConfig,
    dynamicAccentColor: Color?
): AuraColors {
    val base = when (customization.themePreset) {
        AuraThemePreset.APPLE_DARK -> AuraColors()

        AuraThemePreset.LIQUID_GLASS_OLED -> AuraColors(
            obsidian = Color(0xFF000000),
            obsidianElevated = Color(0xFF050507),
            surfaceCard = Color(0xFF0C0C10),
            surfaceCardElevated = Color(0xFF14141B),
            crimsonAccent = Color(0xFF0A84FF),
            roseAccent = Color(0xFF64D2FF),
            glassFill = Color(0x8008080C),
            glassTint = Color(0x33FFFFFF),
            glassBorderTop = Color(0x52FFFFFF),
            glassBorderBottom = Color(0x18FFFFFF)
        )

        AuraThemePreset.OBSIDIAN_MIDNIGHT -> AuraColors(
            obsidian = Color(0xFF090D16),
            obsidianElevated = Color(0xFF101624),
            surfaceCard = Color(0xFF161E30),
            surfaceCardElevated = Color(0xFF1F2A42),
            crimsonAccent = Color(0xFF5E5CE6),
            roseAccent = Color(0xFF7D7AFF),
            glassFill = Color(0xA6111827),
            glassTint = Color(0x26B8C7FF),
            glassBorderTop = Color(0x40C7D2FE),
            glassBorderBottom = Color(0x14FFFFFF)
        )

        AuraThemePreset.DYNAMIC_ALBUM -> {
            val accent = dynamicAccentColor ?: Color(0xFFFA2D48)
            val secondaryAccent = lerp(accent, Color.White, 0.22f)
            AuraColors(
                obsidian = Color(0xFF050508),
                obsidianElevated = Color(0xFF0C0C12),
                surfaceCard = Color(0xFF14141C),
                surfaceCardElevated = Color(0xFF1E1E29),
                crimsonAccent = accent,
                roseAccent = secondaryAccent,
                glassFill = Color(0x9E121218),
                glassTint = accent.copy(alpha = 0.16f)
            )
        }

        AuraThemePreset.LIGHT_FROSTED -> AuraColors(
            obsidian = Color(0xFFF7F2E9),
            obsidianElevated = Color(0xFFFFFCF7),
            surfaceCard = Color(0xFFFFFFFF),
            surfaceCardElevated = Color(0xFFEDE6DA),
            crimsonAccent = Color(0xFFD9411E),
            roseAccent = Color(0xFFFF5733),
            textPrimary = Color(0xFF1A1614),
            textSecondary = Color(0xB32E2620),
            textTertiary = Color(0x752E2620),
            glassFill = Color(0xCCFFFDF9),
            glassTint = Color(0x4DFFF3DC),
            glassBorderTop = Color(0xEBFFFFFF),
            glassBorderBottom = Color(0x1F5A4528),
            losslessGold = Color(0xFFB8860B),
            dividerSubtle = Color(0x1A3D2F1C),
            isLight = true
        )

        AuraThemePreset.NEON_CYBER -> AuraColors(
            obsidian = Color(0xFF06040F),
            obsidianElevated = Color(0xFF0E0A1F),
            surfaceCard = Color(0xFF15102B),
            surfaceCardElevated = Color(0xFF201840),
            crimsonAccent = Color(0xFF00F0FF),
            roseAccent = Color(0xFFBF5AF2),
            glassFill = Color(0xA6120D24),
            glassTint = Color(0x2600F0FF),
            glassBorderTop = Color(0x4D00F0FF),
            glassBorderBottom = Color(0x26BF5AF2)
        )

        AuraThemePreset.WARM_VINYL -> AuraColors(
            obsidian = Color(0xFF0E0A07),
            obsidianElevated = Color(0xFF17110C),
            surfaceCard = Color(0xFF211912),
            surfaceCardElevated = Color(0xFF2C2118),
            crimsonAccent = Color(0xFFFF9F0A),
            roseAccent = Color(0xFFFFB340),
            glassFill = Color(0xA61A130E),
            glassTint = Color(0x26FFD9A0),
            glassBorderTop = Color(0x40FFD9A0),
            glassBorderBottom = Color(0x14FF9F0A)
        )
    }

    val customHex = customization.customAccentHex
    return if (customHex != null) {
        val customColor = Color(customHex)
        base.copy(
            crimsonAccent = customColor,
            roseAccent = lerp(customColor, Color.White, 0.2f)
        )
    } else {
        base
    }
}

private fun buildColorScheme(colors: AuraColors): ColorScheme {
    return if (colors.isLight) {
        lightColorScheme(
            primary = colors.crimsonAccent,
            onPrimary = Color.White,
            primaryContainer = colors.crimsonAccent.copy(alpha = 0.14f),
            onPrimaryContainer = colors.crimsonAccent,
            secondary = colors.roseAccent,
            onSecondary = Color.White,
            secondaryContainer = colors.roseAccent.copy(alpha = 0.14f),
            onSecondaryContainer = colors.textPrimary,
            tertiary = Color(0xFF0A84FF),
            onTertiary = Color.White,
            background = colors.obsidian,
            onBackground = colors.textPrimary,
            surface = colors.obsidianElevated,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.surfaceCardElevated,
            onSurfaceVariant = colors.textSecondary,
            surfaceContainerLowest = colors.obsidianElevated,
            surfaceContainerLow = colors.obsidian,
            surfaceContainer = colors.surfaceCard,
            surfaceContainerHigh = colors.surfaceCardElevated,
            surfaceContainerHighest = Color(0xFFE0E0E6),
            outline = Color(0x2E000000),
            outlineVariant = colors.dividerSubtle,
            error = Color(0xFFFF3B30),
            onError = Color.White
        )
    } else {
        darkColorScheme(
            primary = colors.crimsonAccent,
            onPrimary = Color.White,
            primaryContainer = colors.crimsonAccent.copy(alpha = 0.24f),
            onPrimaryContainer = Color.White,
            secondary = colors.roseAccent,
            onSecondary = Color.White,
            secondaryContainer = colors.roseAccent.copy(alpha = 0.20f),
            onSecondaryContainer = Color.White,
            tertiary = Color(0xFF64D2FF),
            onTertiary = Color(0xFF00202C),
            background = colors.obsidian,
            onBackground = colors.textPrimary,
            surface = colors.obsidianElevated,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.surfaceCardElevated,
            onSurfaceVariant = colors.textSecondary,
            surfaceContainerLowest = colors.obsidian,
            surfaceContainerLow = colors.obsidianElevated,
            surfaceContainer = colors.surfaceCard,
            surfaceContainerHigh = colors.surfaceCardElevated,
            surfaceContainerHighest = lerp(colors.surfaceCardElevated, Color.White, 0.06f),
            outline = Color(0x2EFFFFFF),
            outlineVariant = colors.dividerSubtle,
            error = Color(0xFFFF453A),
            onError = Color.White
        )
    }
}

object AuraTypographyTokens {
    val DisplayFont = AuraFonts.SfProDisplay
    val BodyFont = AuraFonts.SfProDisplay

    val TabularTimestamp = TextStyle(
        fontFamily = BodyFont,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
        fontFeatureSettings = "tnum"
    )

    val AudioBadge = TextStyle(
        fontFamily = BodyFont,
        fontWeight = FontWeight.Bold,
        fontSize = 10.sp,
        lineHeight = 12.sp,
        letterSpacing = 0.6.sp,
        fontFeatureSettings = "tnum"
    )
}

val AuraTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = AuraTypographyTokens.DisplayFont,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = AuraTypographyTokens.DisplayFont,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.4).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = AuraTypographyTokens.DisplayFont,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.3).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = AuraTypographyTokens.DisplayFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.2).sp
    ),
    titleLarge = TextStyle(
        fontFamily = AuraTypographyTokens.DisplayFont,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontFamily = AuraTypographyTokens.BodyFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 21.sp,
        letterSpacing = (-0.1).sp
    ),
    titleSmall = TextStyle(
        fontFamily = AuraTypographyTokens.BodyFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = AuraTypographyTokens.BodyFont,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = AuraTypographyTokens.BodyFont,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.1.sp
    ),
    bodySmall = TextStyle(
        fontFamily = AuraTypographyTokens.BodyFont,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.15.sp
    ),
    labelLarge = TextStyle(
        fontFamily = AuraTypographyTokens.BodyFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.1.sp
    ),
    labelMedium = TextStyle(
        fontFamily = AuraTypographyTokens.BodyFont,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
        fontFeatureSettings = "tnum"
    ),
    labelSmall = TextStyle(
        fontFamily = AuraTypographyTokens.BodyFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.sp,
        lineHeight = 13.sp,
        letterSpacing = 0.4.sp,
        fontFeatureSettings = "tnum"
    )
)

object AuraFonts {
    val SfProDisplay = FontFamily(
        Font(R.font.sf_pro_display_regular, FontWeight.Normal),
        Font(R.font.sf_pro_display_medium, FontWeight.Medium),
        Font(R.font.sf_pro_display_semibold, FontWeight.SemiBold),
        Font(R.font.sf_pro_display_bold, FontWeight.Bold),
        Font(R.font.sf_pro_display_heavy, FontWeight.ExtraBold)
    )
    val Outfit = FontFamily(Font(R.font.outfit_bold, FontWeight.Bold))
    val Jakarta = FontFamily(Font(R.font.plus_jakarta_sans, FontWeight.Normal))
    val InstrumentSerif = FontFamily(Font(R.font.instrument_serif, FontWeight.Normal))
    val SpaceGrotesk = FontFamily(Font(R.font.space_grotesk, FontWeight.Bold))
    val JetBrainsMono = FontFamily(Font(R.font.jetbrains_mono, FontWeight.Medium))
}

fun buildAuraTypography(fontPreset: AuraFontPreset): Typography {
    val (displayFamily, bodyFamily, extraTracking) = when (fontPreset) {
        AuraFontPreset.SYSTEM_DEFAULT -> Triple(AuraFonts.SfProDisplay, AuraFonts.SfProDisplay, -0.15f)
        AuraFontPreset.EDITORIAL_SERIF -> Triple(AuraFonts.InstrumentSerif, FontFamily.Serif, 0.1f)
        AuraFontPreset.TECH_MONO -> Triple(AuraFonts.JetBrainsMono, AuraFonts.JetBrainsMono, -0.25f)
        AuraFontPreset.ROUNDED_CLEAN -> Triple(AuraFonts.SpaceGrotesk, AuraFonts.SfProDisplay, -0.1f)
        AuraFontPreset.CLASSIC_SANS -> Triple(FontFamily.SansSerif, FontFamily.SansSerif, 0f)
    }
    return Typography(
        displaySmall = AuraTypography.displaySmall.copy(fontFamily = displayFamily, letterSpacing = (-0.5f + extraTracking).sp),
        headlineLarge = AuraTypography.headlineLarge.copy(fontFamily = displayFamily, letterSpacing = (-0.4f + extraTracking).sp),
        headlineMedium = AuraTypography.headlineMedium.copy(fontFamily = displayFamily, letterSpacing = (-0.3f + extraTracking).sp),
        headlineSmall = AuraTypography.headlineSmall.copy(fontFamily = displayFamily, letterSpacing = (-0.2f + extraTracking).sp),
        titleLarge = AuraTypography.titleLarge.copy(fontFamily = displayFamily, letterSpacing = (-0.2f + extraTracking).sp),
        titleMedium = AuraTypography.titleMedium.copy(fontFamily = bodyFamily),
        titleSmall = AuraTypography.titleSmall.copy(fontFamily = bodyFamily),
        bodyLarge = AuraTypography.bodyLarge.copy(fontFamily = bodyFamily),
        bodyMedium = AuraTypography.bodyMedium.copy(fontFamily = bodyFamily),
        bodySmall = AuraTypography.bodySmall.copy(fontFamily = bodyFamily),
        labelLarge = AuraTypography.labelLarge.copy(fontFamily = bodyFamily),
        labelMedium = AuraTypography.labelMedium.copy(fontFamily = bodyFamily),
        labelSmall = AuraTypography.labelSmall.copy(fontFamily = bodyFamily)
    )
}

@Composable
fun AuraTheme(
    customization: UiCustomizationConfig = UiCustomizationConfig(),
    dynamicAccentColor: Color? = null,
    content: @Composable () -> Unit
) {
    val auraColors = resolveAuraColors(customization, dynamicAccentColor)
    val colorScheme = buildColorScheme(auraColors)
    val typography = remember(customization.fontPreset) { buildAuraTypography(customization.fontPreset) }

    CompositionLocalProvider(
        LocalAuraColors provides auraColors,
        LocalUiCustomization provides customization
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content
        )
    }
}

@Immutable
object AuraSpacingTokens {
    val xxs = androidx.compose.ui.unit.Dp(2f)
    val xs = androidx.compose.ui.unit.Dp(4f)
    val sm = androidx.compose.ui.unit.Dp(8f)
    val md = androidx.compose.ui.unit.Dp(12f)
    val lg = androidx.compose.ui.unit.Dp(16f)
    val xl = androidx.compose.ui.unit.Dp(20f)
    val xxl = androidx.compose.ui.unit.Dp(24f)
    val section = androidx.compose.ui.unit.Dp(28f)
}

@Immutable
object AuraRadiusTokens {
    val chip = androidx.compose.ui.unit.Dp(12f)
    val artwork = androidx.compose.ui.unit.Dp(14f)
    val card = androidx.compose.ui.unit.Dp(18f)
    val sheet = androidx.compose.ui.unit.Dp(26f)
    val dock = androidx.compose.ui.unit.Dp(24f)
    val pill = androidx.compose.ui.unit.Dp(50f)
}

object AuraTheme {
    val colors: AuraColors
        @Composable
        get() = LocalAuraColors.current

    val customization: UiCustomizationConfig
        @Composable
        get() = LocalUiCustomization.current

    val typographyTokens: AuraTypographyTokens
        get() = AuraTypographyTokens

    val spacing: AuraSpacingTokens
        get() = AuraSpacingTokens

    val radius: AuraRadiusTokens
        get() = AuraRadiusTokens
}
