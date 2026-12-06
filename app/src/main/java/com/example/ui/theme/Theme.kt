package com.example.ui.theme

import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

val LocalRitimThemeOption = staticCompositionLocalOf { RitimThemeOption.MINT_STUDIO }
val LocalRitimColors = staticCompositionLocalOf { RitimThemeOption.MINT_STUDIO.toExtendedColors() }
val LocalAppFontOption = staticCompositionLocalOf { AppFontOption.MANROPE }
val LocalDynamicCoverPalette = staticCompositionLocalOf<DynamicCoverPalette?> { null }

private val RitimShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp)
)

@Composable
private fun animColor(target: Color, label: String): Color {
    val state by animateColorAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = 420),
        label = label
    )
    return state
}

@Composable
fun RitimTheme(
    themeOption: RitimThemeOption = RitimThemeOption.MINT_STUDIO,
    fontOption: AppFontOption = AppFontOption.MANROPE,
    dynamicCoverPalette: DynamicCoverPalette? = null,
    dynamicCoverEnabled: Boolean = false,
    content: @Composable () -> Unit
) {
    val activePalette = if (dynamicCoverEnabled) dynamicCoverPalette else null
    val (targetScheme, targetExtended) = applyDynamicPaletteToTheme(
        baseScheme = themeOption.toColorScheme(),
        baseExtended = themeOption.toExtendedColors(),
        palette = activePalette,
        isDark = themeOption.darkSurface
    )

    val animatedScheme: ColorScheme = targetScheme.copy(
        primary = animColor(targetScheme.primary, "primary"),
        onPrimary = animColor(targetScheme.onPrimary, "onPrimary"),
        primaryContainer = animColor(targetScheme.primaryContainer, "primaryContainer"),
        onPrimaryContainer = animColor(targetScheme.onPrimaryContainer, "onPrimaryContainer"),
        secondary = animColor(targetScheme.secondary, "secondary"),
        onSecondary = animColor(targetScheme.onSecondary, "onSecondary"),
        background = animColor(targetScheme.background, "background"),
        surface = animColor(targetScheme.surface, "surface"),
        surfaceContainer = animColor(targetScheme.surfaceContainer, "surfaceContainer"),
        surfaceContainerHigh = animColor(targetScheme.surfaceContainerHigh, "surfaceContainerHigh")
    )

    val animatedExtended = targetExtended.copy(
        meshTop = animColor(targetExtended.meshTop, "meshTop"),
        meshMid = animColor(targetExtended.meshMid, "meshMid"),
        meshBottom = animColor(targetExtended.meshBottom, "meshBottom"),
        meshGlow1 = animColor(targetExtended.meshGlow1, "meshGlow1"),
        meshGlow2 = animColor(targetExtended.meshGlow2, "meshGlow2"),
        meshGlow3 = animColor(targetExtended.meshGlow3, "meshGlow3"),
        sheetSurface = animColor(targetExtended.sheetSurface, "sheetSurface"),
        sheetSurfaceElevated = animColor(targetExtended.sheetSurfaceElevated, "sheetSurfaceElevated"),
        accentPill = animColor(targetExtended.accentPill, "accentPill"),
        onAccentPill = animColor(targetExtended.onAccentPill, "onAccentPill"),
        playButtonBg = animColor(targetExtended.playButtonBg, "playButtonBg"),
        onPlayButton = animColor(targetExtended.onPlayButton, "onPlayButton"),
        playGradStart = animColor(targetExtended.playGradStart, "playGradStart"),
        playGradEnd = animColor(targetExtended.playGradEnd, "playGradEnd"),
        sliderThumb = animColor(targetExtended.sliderThumb, "sliderThumb"),
        waveformActive = animColor(targetExtended.waveformActive, "waveformActive")
    )

    val typography = buildRitimTypography(fontOption)
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            // Crisp dark status/navigation bar icons over the light Mint Studio backdrop
            insetsController.isAppearanceLightStatusBars = !themeOption.darkSurface
            insetsController.isAppearanceLightNavigationBars = !themeOption.darkSurface
        }
    }

    CompositionLocalProvider(
        LocalRitimThemeOption provides themeOption,
        LocalRitimColors provides animatedExtended,
        LocalAppFontOption provides fontOption,
        LocalDynamicCoverPalette provides activePalette
    ) {
        MaterialTheme(
            colorScheme = animatedScheme,
            typography = typography,
            shapes = RitimShapes,
            content = content
        )
    }
}
