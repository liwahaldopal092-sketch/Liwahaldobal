package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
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
import com.example.i18n.AppLanguage
import com.example.i18n.ArabicStrings
import com.example.i18n.EnglishStrings
import com.example.i18n.LocalStrings

val DarkColorScheme: ColorScheme = darkColorScheme(
    primary = ElectricPurple, // #7665F5
    onPrimary = PureWhite,
    primaryContainer = ElectricPurpleContainer,
    onPrimaryContainer = PureWhite,
    secondary = ElectricBlue, // #35A9FF
    onSecondary = DarkGraphite,
    secondaryContainer = ElectricBlueContainer,
    onSecondaryContainer = PureWhite,
    tertiary = ElectricCyan,
    onTertiary = DarkGraphite,
    tertiaryContainer = Color(0xFF103744),
    onTertiaryContainer = PureWhite,
    background = DarkGraphite, // #1A1A1A
    onBackground = PureWhite,
    surface = DeepNavy, // #22252C
    onSurface = PureWhite,
    surfaceVariant = ElevatedNavyCard,
    onSurfaceVariant = SoftSilver,
    surfaceDim = DarkGraphite,
    surfaceBright = GlassNavyOverlay,
    surfaceContainerLowest = DarkGraphite,
    surfaceContainerLow = DeepNavyLow,
    surfaceContainer = DeepNavy,
    surfaceContainerHigh = ElevatedNavyCard,
    surfaceContainerHighest = DeepNavyHighest,
    inverseSurface = PureWhite,
    inverseOnSurface = DarkGraphite,
    inversePrimary = ElectricPurpleGlow,
    outline = GlassBorder,
    outlineVariant = SubtleDivider,
    scrim = Color(0xCC0D0E12),
    error = CrimsonAlert,
    onError = PureWhite,
    errorContainer = Color(0xFF4C1419),
    onErrorContainer = Color(0xFFFFDAD6)
)

val EsportsDarkColorScheme: ColorScheme = DarkColorScheme

@Immutable
data class EsportsExtendedColors(
    val brandGradient: Brush = Brush.horizontalGradient(listOf(ElectricPurple, ElectricBlue)),
    val surfaceGradient: Brush = Brush.verticalGradient(listOf(DarkGraphite, DeepNavy, DarkGraphite)),
    val glassBorder: Color = GlassBorder,
    val win: Color = EmeraldWin,
    val gold: Color = AmberGold,
    val alert: Color = CrimsonAlert,
    val mutedText: Color = MutedSlate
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
    content: @Composable () -> Unit
) {
    val layoutDirection = if (language == AppLanguage.AR) LayoutDirection.Rtl else LayoutDirection.Ltr
    val strings = if (language == AppLanguage.AR) ArabicStrings else EnglishStrings
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = false
                controller.isAppearanceLightNavigationBars = false
            }
        }
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides layoutDirection,
        LocalStrings provides strings,
        LocalEsportsColors provides EsportsExtendedColors()
    ) {
        MaterialTheme(
            colorScheme = DarkColorScheme,
            typography = OneVOneTypography,
            shapes = EsportsShapes,
            content = content
        )
    }
}
