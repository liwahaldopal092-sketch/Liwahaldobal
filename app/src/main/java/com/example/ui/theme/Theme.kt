package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.domain.model.ThemeEditorConfig
import com.example.i18n.AppLanguage
import com.example.i18n.ArabicStrings
import com.example.i18n.EnglishStrings
import com.example.i18n.LocalStrings

fun parseThemeHexOrDefault(hex: String, fallback: Color): Color {
    return try {
        val clean = hex.trim().removePrefix("#")
        when (clean.length) {
            6 -> Color(("FF$clean").toLong(16))
            8 -> Color(clean.toLong(16))
            else -> fallback
        }
    } catch (_: Exception) {
        fallback
    }
}

fun buildDynamicDarkColorScheme(config: ThemeEditorConfig): ColorScheme {
    val primary = parseThemeHexOrDefault(config.primaryHex, ElectricPurple)
    val secondary = parseThemeHexOrDefault(config.secondaryHex, ElectricBlue)
    val tertiary = parseThemeHexOrDefault(config.accentCyanHex, ElectricCyan)
    val bg = parseThemeHexOrDefault(config.backgroundHex, DarkGraphite)
    val surf = parseThemeHexOrDefault(config.surfaceHex, DeepNavy)
    return darkColorScheme(
        primary = primary,
        onPrimary = PureWhite,
        primaryContainer = ElectricPurpleContainer,
        onPrimaryContainer = PureWhite,
        secondary = secondary,
        onSecondary = bg,
        secondaryContainer = ElectricBlueContainer,
        onSecondaryContainer = PureWhite,
        tertiary = tertiary,
        onTertiary = bg,
        tertiaryContainer = Color(0xFF103744),
        onTertiaryContainer = PureWhite,
        background = bg,
        onBackground = PureWhite,
        surface = surf,
        onSurface = PureWhite,
        surfaceVariant = ElevatedNavyCard,
        onSurfaceVariant = SoftSilver,
        surfaceDim = bg,
        surfaceBright = GlassNavyOverlay,
        surfaceContainerLowest = bg,
        surfaceContainerLow = DeepNavyLow,
        surfaceContainer = surf,
        surfaceContainerHigh = ElevatedNavyCard,
        surfaceContainerHighest = DeepNavyHighest,
        inverseSurface = PureWhite,
        inverseOnSurface = bg,
        inversePrimary = ElectricPurpleGlow,
        outline = GlassBorder,
        outlineVariant = SubtleDivider,
        scrim = Color(0xCC0D0E12),
        error = CrimsonAlert,
        onError = PureWhite,
        errorContainer = Color(0xFF4C1419),
        onErrorContainer = Color(0xFFFFDAD6)
    )
}

fun buildDynamicLightColorScheme(config: ThemeEditorConfig): ColorScheme {
    val primary = parseThemeHexOrDefault(config.primaryHex, ElectricPurple)
    val secondary = parseThemeHexOrDefault(config.secondaryHex, ElectricBlue)
    val tertiary = parseThemeHexOrDefault(config.accentCyanHex, Color(0xFF0891B2))
    return lightColorScheme(
        primary = primary,
        onPrimary = PureWhite,
        primaryContainer = LightPrimaryContainer,
        onPrimaryContainer = LightPrimaryText,
        secondary = secondary,
        onSecondary = PureWhite,
        secondaryContainer = LightSecondaryContainer,
        onSecondaryContainer = LightPrimaryText,
        tertiary = tertiary,
        onTertiary = PureWhite,
        tertiaryContainer = Color(0xFFCFFAFE),
        onTertiaryContainer = LightPrimaryText,
        background = LightCanvasBg,
        onBackground = LightPrimaryText,
        surface = LightSurface,
        onSurface = LightPrimaryText,
        surfaceVariant = LightElevatedCard,
        onSurfaceVariant = LightSecondaryText,
        surfaceDim = LightSubtleDivider,
        surfaceBright = LightSurface,
        surfaceContainerLowest = LightSurface,
        surfaceContainerLow = LightSurfaceLow,
        surfaceContainer = LightSurface,
        surfaceContainerHigh = LightElevatedCard,
        surfaceContainerHighest = LightSurfaceHighest,
        inverseSurface = DarkGraphite,
        inverseOnSurface = PureWhite,
        inversePrimary = ElectricPurpleGlow,
        outline = LightGlassBorder,
        outlineVariant = LightSubtleDivider,
        scrim = Color(0x660F172A),
        error = Color(0xFFDC2626),
        onError = PureWhite,
        errorContainer = Color(0xFFFEE2E2),
        onErrorContainer = Color(0xFF7F1D1D)
    )
}

val DarkColorScheme: ColorScheme = buildDynamicDarkColorScheme(ThemeEditorConfig())

val EsportsDarkColorScheme: ColorScheme = DarkColorScheme

@Immutable
data class EsportsExtendedColors(
    val isDark: Boolean = true,
    val brandGradient: Brush = Brush.horizontalGradient(listOf(ElectricPurple, ElectricBlue)),
    val surfaceGradient: Brush = Brush.verticalGradient(listOf(DarkGraphite, DeepNavy, DarkGraphite)),
    val glassBorder: Color = GlassBorder,
    val subtleDivider: Color = SubtleDivider,
    val cardBg: Color = ElevatedNavyCard,
    val canvasBg: Color = ObsidianGraphite,
    val surfaceBg: Color = DeepNavySurface,
    val win: Color = EmeraldWin,
    val gold: Color = AmberGold,
    val alert: Color = CrimsonAlert,
    val cyan: Color = ElectricCyan,
    val purple: Color = ElectricPurple,
    val blue: Color = ElectricBlue,
    val mutedText: Color = MutedSlate,
    val textPrimary: Color = PureWhite,
    val textSecondary: Color = SoftSilver
)

val LocalEsportsColors = staticCompositionLocalOf { EsportsExtendedColors() }

object OneVOneTheme {
    val colors: EsportsExtendedColors
        @Composable get() = LocalEsportsColors.current
}

val EsportsShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun OneVOneClubTheme(
    language: AppLanguage = AppLanguage.AR,
    themeConfig: ThemeEditorConfig = ThemeEditorConfig(),
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val layoutDirection = if (language == AppLanguage.AR) LayoutDirection.Rtl else LayoutDirection.Ltr
    val strings = if (language == AppLanguage.AR) ArabicStrings else EnglishStrings
    val view = LocalView.current

    val dynamicColors = if (darkTheme) buildDynamicDarkColorScheme(themeConfig) else buildDynamicLightColorScheme(themeConfig)
    val baseRadius = themeConfig.cardCornerRadiusDp.coerceIn(8, 28)
    val dynamicShapes = Shapes(
        extraSmall = RoundedCornerShape((baseRadius - 8).coerceAtLeast(4).dp),
        small = RoundedCornerShape((baseRadius - 4).coerceAtLeast(6).dp),
        medium = RoundedCornerShape(baseRadius.dp),
        large = RoundedCornerShape((baseRadius + 4).dp),
        extraLarge = RoundedCornerShape((baseRadius + 10).dp)
    )
    val ext = EsportsExtendedColors(
        isDark = darkTheme,
        brandGradient = Brush.horizontalGradient(listOf(dynamicColors.primary, dynamicColors.secondary)),
        surfaceGradient = Brush.verticalGradient(listOf(dynamicColors.background, dynamicColors.surface, dynamicColors.background)),
        glassBorder = if (darkTheme) GlassBorder else LightGlassBorder,
        subtleDivider = if (darkTheme) SubtleDivider else LightSubtleDivider,
        cardBg = if (darkTheme) ElevatedNavyCard else LightElevatedCard,
        canvasBg = if (darkTheme) ObsidianGraphite else LightCanvasBg,
        surfaceBg = if (darkTheme) DeepNavySurface else LightSurface,
        win = if (darkTheme) EmeraldWin else Color(0xFF15803D),
        gold = if (darkTheme) AmberGold else Color(0xFFB45309),
        alert = if (darkTheme) CrimsonAlert else Color(0xFFDC2626),
        cyan = if (darkTheme) ElectricCyan else Color(0xFF0E7490),
        purple = if (darkTheme) ElectricPurple else Color(0xFF5B48E2),
        blue = if (darkTheme) ElectricBlue else Color(0xFF0284C7),
        mutedText = if (darkTheme) MutedSlate else LightMutedText,
        textPrimary = if (darkTheme) PureWhite else LightPrimaryText,
        textSecondary = if (darkTheme) SoftSilver else LightSecondaryText
    )

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides layoutDirection,
        LocalStrings provides strings,
        LocalEsportsColors provides ext
    ) {
        MaterialTheme(
            colorScheme = dynamicColors,
            typography = OneVOneTypography,
            shapes = dynamicShapes,
            content = content
        )
    }
}
