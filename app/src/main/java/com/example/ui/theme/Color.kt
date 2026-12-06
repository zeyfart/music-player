package com.example.ui.theme

import androidx.annotation.StringRes
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import com.example.R

/**
 * Crisp White & Pastel Vinyl Studio design tokens inspired by the Mint Studio UI:
 * - Clean snow-white studio cards & surfaces floating over a soft pastel-tinted mist canvas
 * - High-contrast deep charcoal typography (#1E252D) and cool slate secondary ink (#6E7B88)
 * - Vivid accent underline tabs, vinyl folder pills, circular transport buttons, and glowing wave seek bar
 */
@Immutable
data class RitimExtendedColors(
    val meshTop: Color,
    val meshMid: Color,
    val meshBottom: Color,
    val meshGlow1: Color,
    val meshGlow2: Color,
    val meshGlow3: Color,
    val glassSurface: Color,
    val glassSurfaceElevated: Color,
    val glassSurfaceSubtle: Color,
    val glassBorder: Color,
    val onGlass: Color,
    val onGlassMuted: Color,
    val sheetSurface: Color,
    val sheetSurfaceElevated: Color,
    val accentPill: Color,
    val onAccentPill: Color,
    val playButtonBg: Color,
    val onPlayButton: Color,
    val playGradStart: Color,
    val playGradEnd: Color,
    val onPlayGrad: Color,
    val sliderThumb: Color,
    val sliderTrackActive: Color,
    val sliderTrackInactive: Color,
    val waveformActive: Color,
    val waveformInactive: Color,
    val heartActive: Color
) {
    val heroWashStart: Color get() = meshTop
    val heroWashEnd: Color get() = meshBottom
    val onHeroWash: Color get() = onGlass
    val onHeroWashMuted: Color get() = onGlassMuted
    val deckSurface: Color get() = sheetSurface
    val deckSurfaceElevated: Color get() = glassSurfaceElevated
    val deckBorder: Color get() = glassBorder
    val deckOnSurface: Color get() = onGlass
    val deckOnSurfaceMuted: Color get() = onGlassMuted
    val softCircle: Color get() = glassSurfaceElevated
    val onSoftCircle: Color get() = onGlass
    val inkCircle: Color get() = playButtonBg
    val onInkCircle: Color get() = onPlayButton
}

/**
 * 10 curated Light Vinyl Studio color themes ("Yeni Versiyon").
 * Default theme: MINT_STUDIO ("Mint Studio") matching the reference mockup.
 */
enum class RitimThemeOption(
    val id: String,
    @StringRes val titleRes: Int,
    @StringRes val badgeRes: Int,
    val titleTr: String,
    val badgeTr: String,
    val darkSurface: Boolean,
    val previewPrimary: Color,
    val previewSecondary: Color,
    val previewBackground: Color
) {
    MINT_STUDIO(
        id = "mint_studio",
        titleRes = R.string.theme_mint_studio_title,
        badgeRes = R.string.theme_mint_studio_badge,
        titleTr = "Mint Studio",
        badgeTr = "Beyaz & Nane Yeşili",
        darkSurface = false,
        previewPrimary = Color(0xFF0EDAA5),
        previewSecondary = Color(0xFF5AF2CB),
        previewBackground = Color(0xFFF2FCF9)
    ),
    SKY_CYAN(
        id = "sky_cyan",
        titleRes = R.string.theme_sky_cyan_title,
        badgeRes = R.string.theme_sky_cyan_badge,
        titleTr = "Sky Cyan",
        badgeTr = "Beyaz & Buzul Turkuaz",
        darkSurface = false,
        previewPrimary = Color(0xFF06B6D4),
        previewSecondary = Color(0xFF38BDF8),
        previewBackground = Color(0xFFF1FAFE)
    ),
    CORAL_PEACH(
        id = "coral_peach",
        titleRes = R.string.theme_coral_peach_title,
        badgeRes = R.string.theme_coral_peach_badge,
        titleTr = "Coral Peach",
        badgeTr = "Beyaz & Mercan",
        darkSurface = false,
        previewPrimary = Color(0xFFFF6B5B),
        previewSecondary = Color(0xFFFF9E6D),
        previewBackground = Color(0xFFFFF6F4)
    ),
    ROYAL_VIOLET(
        id = "royal_violet",
        titleRes = R.string.theme_royal_violet_title,
        badgeRes = R.string.theme_royal_violet_badge,
        titleTr = "Royal Violet",
        badgeTr = "Beyaz & Lavanta Moru",
        darkSurface = false,
        previewPrimary = Color(0xFF7C5CFF),
        previewSecondary = Color(0xFFA78BFA),
        previewBackground = Color(0xFFF6F4FF)
    ),
    ROSE_BERRY(
        id = "rose_berry",
        titleRes = R.string.theme_rose_berry_title,
        badgeRes = R.string.theme_rose_berry_badge,
        titleTr = "Rose Berry",
        badgeTr = "Beyaz & Gül Pembe",
        darkSurface = false,
        previewPrimary = Color(0xFFEC4899),
        previewSecondary = Color(0xFFF472B6),
        previewBackground = Color(0xFFFFF4FA)
    ),
    SOLAR_AMBER(
        id = "solar_amber",
        titleRes = R.string.theme_solar_amber_title,
        badgeRes = R.string.theme_solar_amber_badge,
        titleTr = "Solar Amber",
        badgeTr = "Beyaz & Kehribar",
        darkSurface = false,
        previewPrimary = Color(0xFFF59E0B),
        previewSecondary = Color(0xFFFBBF24),
        previewBackground = Color(0xFFFFFAF0)
    ),
    COBALT_BLUE(
        id = "cobalt_blue",
        titleRes = R.string.theme_cobalt_blue_title,
        badgeRes = R.string.theme_cobalt_blue_badge,
        titleTr = "Cobalt Blue",
        badgeTr = "Beyaz & Kobalt Mavi",
        darkSurface = false,
        previewPrimary = Color(0xFF2563EB),
        previewSecondary = Color(0xFF60A5FA),
        previewBackground = Color(0xFFF3F7FF)
    ),
    SPRING_LIME(
        id = "spring_lime",
        titleRes = R.string.theme_spring_lime_title,
        badgeRes = R.string.theme_spring_lime_badge,
        titleTr = "Spring Green",
        badgeTr = "Beyaz & Zümrüt Yeşili",
        darkSurface = false,
        previewPrimary = Color(0xFF16C765),
        previewSecondary = Color(0xFF4ADE80),
        previewBackground = Color(0xFFF2FDF6)
    ),
    RUBY_CORAL(
        id = "ruby_coral",
        titleRes = R.string.theme_ruby_coral_title,
        badgeRes = R.string.theme_ruby_coral_badge,
        titleTr = "Ruby Red",
        badgeTr = "Beyaz & Yakut Kırmızısı",
        darkSurface = false,
        previewPrimary = Color(0xFFEF4444),
        previewSecondary = Color(0xFFFB7185),
        previewBackground = Color(0xFFFFF4F4)
    ),
    INDIGO_INK(
        id = "indigo_ink",
        titleRes = R.string.theme_indigo_ink_title,
        badgeRes = R.string.theme_indigo_ink_badge,
        titleTr = "Indigo Studio",
        badgeTr = "Beyaz & Derin İndigo",
        darkSurface = false,
        previewPrimary = Color(0xFF4F46E5),
        previewSecondary = Color(0xFF818CF8),
        previewBackground = Color(0xFFF4F5FF)
    );

    companion object {
        fun fromId(raw: String?): RitimThemeOption = when (raw) {
            MINT_STUDIO.id, "emerald_glass", "emerald_mint", "sage_calm" -> MINT_STUDIO
            SKY_CYAN.id, "arctic_cyan", "ocean_wave", "periwinkle_aurora" -> SKY_CYAN
            CORAL_PEACH.id, "sunset_glass", "sunset_coral", "coral_cream", "coral_rhythm" -> CORAL_PEACH
            ROYAL_VIOLET.id, "lavender_glass", "deep_violet", "solar_amethyst" -> ROYAL_VIOLET
            ROSE_BERRY.id, "sakura_frost", "magenta_vinyl", "midnight_rose" -> ROSE_BERRY
            SOLAR_AMBER.id, "solar_amber", "obsidian_copper" -> SOLAR_AMBER
            COBALT_BLUE.id, "cobalt_mist", "ocean_mist" -> COBALT_BLUE
            SPRING_LIME.id, "neon_lime", "obsidian_volt" -> SPRING_LIME
            RUBY_CORAL.id, "crimson_glass", "crimson_velvet" -> RUBY_CORAL
            INDIGO_INK.id, "midnight_glass", "obsidian_smoke", "aurora_slate", "daylight_minimal" -> INDIGO_INK
            else -> MINT_STUDIO
        }
    }
}

private val StudioInk = Color(0xFF1E252D)
private val StudioMutedInk = Color(0xFF6B7785)
private val StudioPureWhite = Color(0xFFFFFFFF)

private fun studioLightColorScheme(
    primary: Color,
    secondary: Color,
    tertiary: Color,
    background: Color,
    surfaceContainer: Color,
    surfaceContainerHigh: Color,
    outline: Color
): ColorScheme = lightColorScheme(
    primary = primary,
    onPrimary = StudioPureWhite,
    primaryContainer = primary.copy(alpha = 0.14f),
    onPrimaryContainer = StudioInk,
    secondary = secondary,
    onSecondary = StudioPureWhite,
    secondaryContainer = secondary.copy(alpha = 0.16f),
    onSecondaryContainer = StudioInk,
    tertiary = tertiary,
    onTertiary = StudioPureWhite,
    background = background,
    onBackground = StudioInk,
    surface = StudioPureWhite,
    onSurface = StudioInk,
    surfaceVariant = surfaceContainer,
    onSurfaceVariant = StudioMutedInk,
    surfaceContainerLowest = StudioPureWhite,
    surfaceContainerLow = background,
    surfaceContainer = surfaceContainer,
    surfaceContainerHigh = surfaceContainerHigh,
    surfaceContainerHighest = surfaceContainerHigh,
    outline = outline,
    outlineVariant = outline.copy(alpha = 0.65f),
    error = Color(0xFFDC2626),
    onError = StudioPureWhite
)

private fun buildStudioThemePair(
    primary: Color,
    secondary: Color,
    glow: Color,
    canvasTop: Color,
    canvasBottom: Color,
    subtleSurface: Color,
    border: Color,
    trackInactive: Color,
    heart: Color = Color(0xFFFF4D79)
): Pair<ColorScheme, RitimExtendedColors> {
    val scheme = studioLightColorScheme(
        primary = primary,
        secondary = secondary,
        tertiary = glow,
        background = canvasTop,
        surfaceContainer = subtleSurface,
        surfaceContainerHigh = lerp(subtleSurface, primary, 0.08f),
        outline = border
    )
    val extended = RitimExtendedColors(
        meshTop = canvasTop,
        meshMid = StudioPureWhite,
        meshBottom = canvasBottom,
        meshGlow1 = glow,
        meshGlow2 = secondary.copy(alpha = 0.45f),
        meshGlow3 = primary.copy(alpha = 0.35f),
        glassSurface = StudioPureWhite.copy(alpha = 0.96f),
        glassSurfaceElevated = StudioPureWhite,
        glassSurfaceSubtle = subtleSurface,
        glassBorder = border,
        onGlass = StudioInk,
        onGlassMuted = StudioMutedInk,
        sheetSurface = StudioPureWhite,
        sheetSurfaceElevated = subtleSurface,
        accentPill = primary,
        onAccentPill = StudioPureWhite,
        playButtonBg = primary,
        onPlayButton = StudioPureWhite,
        playGradStart = primary,
        playGradEnd = secondary,
        onPlayGrad = StudioPureWhite,
        sliderThumb = primary,
        sliderTrackActive = primary,
        sliderTrackInactive = trackInactive,
        waveformActive = primary,
        waveformInactive = trackInactive,
        heartActive = heart
    )
    return scheme to extended
}

private val MintStudioPair = buildStudioThemePair(
    primary = Color(0xFF0EDAA5),
    secondary = Color(0xFF3BF0C2),
    glow = Color(0xFF9DF7DF),
    canvasTop = Color(0xFFF3FCF9),
    canvasBottom = Color(0xFFE7FAF3),
    subtleSurface = Color(0xFFF3F8F6),
    border = Color(0xFFE1ECE8),
    trackInactive = Color(0xFFDDF3EC)
)

private val SkyCyanPair = buildStudioThemePair(
    primary = Color(0xFF06B6D4),
    secondary = Color(0xFF38BDF8),
    glow = Color(0xFFBAE6FD),
    canvasTop = Color(0xFFF2FAFE),
    canvasBottom = Color(0xFFE5F4FD),
    subtleSurface = Color(0xFFF1F7FB),
    border = Color(0xFFDFECF4),
    trackInactive = Color(0xFFD9EFF9)
)

private val CoralPeachPair = buildStudioThemePair(
    primary = Color(0xFFFF6B5B),
    secondary = Color(0xFFFF9E6D),
    glow = Color(0xFFFFD4C7),
    canvasTop = Color(0xFFFFF6F4),
    canvasBottom = Color(0xFFFFECE7),
    subtleSurface = Color(0xFFFCF4F2),
    border = Color(0xFFF4E2DD),
    trackInactive = Color(0xFFFCE2DC)
)

private val RoyalVioletPair = buildStudioThemePair(
    primary = Color(0xFF7C5CFF),
    secondary = Color(0xFFA78BFA),
    glow = Color(0xFFDDD6FE),
    canvasTop = Color(0xFFF7F5FF),
    canvasBottom = Color(0xFFEEEAFF),
    subtleSurface = Color(0xFFF5F3FC),
    border = Color(0xFFE6E1F5),
    trackInactive = Color(0xFFE7E1FF)
)

private val RoseBerryPair = buildStudioThemePair(
    primary = Color(0xFFEC4899),
    secondary = Color(0xFFF472B6),
    glow = Color(0xFFFBCFE8),
    canvasTop = Color(0xFFFFF5FA),
    canvasBottom = Color(0xFFFDE9F3),
    subtleSurface = Color(0xFFFCF2F7),
    border = Color(0xFFF4DFEA),
    trackInactive = Color(0xFFFADAE9)
)

private val SolarAmberPair = buildStudioThemePair(
    primary = Color(0xFFF59E0B),
    secondary = Color(0xFFFBBF24),
    glow = Color(0xFFFDE68A),
    canvasTop = Color(0xFFFFFBF2),
    canvasBottom = Color(0xFFFEF3DA),
    subtleSurface = Color(0xFFFCF8EE),
    border = Color(0xFFF2E8D0),
    trackInactive = Color(0xFFFBECC8)
)

private val CobaltBluePair = buildStudioThemePair(
    primary = Color(0xFF2563EB),
    secondary = Color(0xFF60A5FA),
    glow = Color(0xFFBFDBFE),
    canvasTop = Color(0xFFF3F7FF),
    canvasBottom = Color(0xFFE7EFFD),
    subtleSurface = Color(0xFFF2F5FB),
    border = Color(0xFFE0E7F4),
    trackInactive = Color(0xFFDCE6FC)
)

private val SpringLimePair = buildStudioThemePair(
    primary = Color(0xFF16C765),
    secondary = Color(0xFF4ADE80),
    glow = Color(0xFFBBF7D0),
    canvasTop = Color(0xFFF2FDF6),
    canvasBottom = Color(0xFFE5FAEC),
    subtleSurface = Color(0xFFF1F9F4),
    border = Color(0xFFDDEEE3),
    trackInactive = Color(0xFFD7F5E2)
)

private val RubyCoralPair = buildStudioThemePair(
    primary = Color(0xFFEF4444),
    secondary = Color(0xFFFB7185),
    glow = Color(0xFFFECACA),
    canvasTop = Color(0xFFFFF5F5),
    canvasBottom = Color(0xFFFEE8E8),
    subtleSurface = Color(0xFFFCF3F3),
    border = Color(0xFFF3E0E0),
    trackInactive = Color(0xFFFCDDDD)
)

private val IndigoInkPair = buildStudioThemePair(
    primary = Color(0xFF4F46E5),
    secondary = Color(0xFF818CF8),
    glow = Color(0xFFC7D2FE),
    canvasTop = Color(0xFFF4F5FF),
    canvasBottom = Color(0xFFE9EBFE),
    subtleSurface = Color(0xFFF2F3FA),
    border = Color(0xFFE1E3F3),
    trackInactive = Color(0xFFDFE2FC)
)

fun RitimThemeOption.toColorScheme(): ColorScheme = when (this) {
    RitimThemeOption.MINT_STUDIO -> MintStudioPair.first
    RitimThemeOption.SKY_CYAN -> SkyCyanPair.first
    RitimThemeOption.CORAL_PEACH -> CoralPeachPair.first
    RitimThemeOption.ROYAL_VIOLET -> RoyalVioletPair.first
    RitimThemeOption.ROSE_BERRY -> RoseBerryPair.first
    RitimThemeOption.SOLAR_AMBER -> SolarAmberPair.first
    RitimThemeOption.COBALT_BLUE -> CobaltBluePair.first
    RitimThemeOption.SPRING_LIME -> SpringLimePair.first
    RitimThemeOption.RUBY_CORAL -> RubyCoralPair.first
    RitimThemeOption.INDIGO_INK -> IndigoInkPair.first
}

fun RitimThemeOption.toExtendedColors(): RitimExtendedColors = when (this) {
    RitimThemeOption.MINT_STUDIO -> MintStudioPair.second
    RitimThemeOption.SKY_CYAN -> SkyCyanPair.second
    RitimThemeOption.CORAL_PEACH -> CoralPeachPair.second
    RitimThemeOption.ROYAL_VIOLET -> RoyalVioletPair.second
    RitimThemeOption.ROSE_BERRY -> RoseBerryPair.second
    RitimThemeOption.SOLAR_AMBER -> SolarAmberPair.second
    RitimThemeOption.COBALT_BLUE -> CobaltBluePair.second
    RitimThemeOption.SPRING_LIME -> SpringLimePair.second
    RitimThemeOption.RUBY_CORAL -> RubyCoralPair.second
    RitimThemeOption.INDIGO_INK -> IndigoInkPair.second
}

/**
 * Applies Material You extracted album-art colors smoothly onto the crisp white studio theme,
 * keeping high-contrast dark charcoal typography and vivid accent buttons/waveforms legible.
 */
fun applyDynamicPaletteToTheme(
    baseScheme: ColorScheme,
    baseExtended: RitimExtendedColors,
    palette: DynamicCoverPalette?,
    isDark: Boolean
): Pair<ColorScheme, RitimExtendedColors> {
    if (palette == null) return baseScheme to baseExtended

    val dynPrimary = ensureCrispLightModeAccent(palette.primary)
    val dynSecondary = ensureVibrantPastelPartner(palette.secondary)
    val dynGlow = makePastelTint(dynPrimary, lightness = 0.85f)
    val dynCanvasTop = makePastelTint(dynPrimary, lightness = 0.97f)
    val dynCanvasBottom = makePastelTint(dynSecondary, lightness = 0.94f)
    val dynSubtle = makePastelTint(dynPrimary, lightness = 0.96f)
    val dynBorder = makePastelTint(dynPrimary, lightness = 0.89f)
    val dynTrackInactive = makePastelTint(dynPrimary, lightness = 0.88f)

    val blendedTop = lerp(baseExtended.meshTop, dynCanvasTop, 0.85f)
    val blendedBottom = lerp(baseExtended.meshBottom, dynCanvasBottom, 0.85f)

    val dynamicScheme = baseScheme.copy(
        primary = dynPrimary,
        onPrimary = StudioPureWhite,
        primaryContainer = dynPrimary.copy(alpha = 0.14f),
        onPrimaryContainer = StudioInk,
        secondary = dynSecondary,
        onSecondary = StudioPureWhite,
        background = blendedTop,
        surface = StudioPureWhite,
        surfaceContainer = dynSubtle,
        surfaceContainerHigh = lerp(dynSubtle, dynPrimary, 0.08f),
        outline = dynBorder
    )

    val dynamicExtended = baseExtended.copy(
        meshTop = blendedTop,
        meshMid = StudioPureWhite,
        meshBottom = blendedBottom,
        meshGlow1 = dynGlow,
        meshGlow2 = dynSecondary.copy(alpha = 0.42f),
        meshGlow3 = dynPrimary.copy(alpha = 0.30f),
        glassSurface = StudioPureWhite.copy(alpha = 0.96f),
        glassSurfaceElevated = StudioPureWhite,
        glassSurfaceSubtle = dynSubtle,
        glassBorder = dynBorder,
        sheetSurface = StudioPureWhite,
        sheetSurfaceElevated = dynSubtle,
        accentPill = dynPrimary,
        onAccentPill = StudioPureWhite,
        playButtonBg = dynPrimary,
        onPlayButton = StudioPureWhite,
        playGradStart = dynPrimary,
        playGradEnd = dynSecondary,
        onPlayGrad = StudioPureWhite,
        sliderThumb = dynPrimary,
        sliderTrackActive = dynPrimary,
        sliderTrackInactive = dynTrackInactive,
        waveformActive = dynPrimary,
        waveformInactive = dynTrackInactive
    )

    return dynamicScheme to dynamicExtended
}

private fun ensureCrispLightModeAccent(color: Color): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(color.toArgb(), hsl)
    hsl[1] = hsl[1].coerceIn(0.62f, 0.92f)
    // Keep accent saturated and dark enough so white icons/text inside accent buttons read crisply
    hsl[2] = hsl[2].coerceIn(0.38f, 0.50f)
    return Color(ColorUtils.HSLToColor(hsl))
}

private fun ensureVibrantPastelPartner(color: Color): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(color.toArgb(), hsl)
    hsl[1] = hsl[1].coerceIn(0.55f, 0.90f)
    hsl[2] = hsl[2].coerceIn(0.48f, 0.64f)
    return Color(ColorUtils.HSLToColor(hsl))
}

private fun makePastelTint(color: Color, lightness: Float): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(color.toArgb(), hsl)
    hsl[1] = hsl[1].coerceIn(0.32f, 0.72f)
    hsl[2] = lightness.coerceIn(0.84f, 0.98f)
    return Color(ColorUtils.HSLToColor(hsl))
}

val CategorySwatchHexes: List<String> = listOf(
    "#0EDAA5",
    "#06B6D4",
    "#FF6B5B",
    "#7C5CFF",
    "#EC4899",
    "#F59E0B",
    "#2563EB",
    "#16C765"
)

fun parseHexColorSafe(hex: String, fallback: Color = Color(0xFF0EDAA5)): Color {
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        fallback
    }
}
