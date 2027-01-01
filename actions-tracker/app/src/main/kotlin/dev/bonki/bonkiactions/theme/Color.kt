package dev.bonki.bonkiactions.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// BonkiGram's palette: seed #2563EB, SchemeVibrant, standard contrast (index 0 light, index 3 dark),
// copied from core/ui/src/main/kotlin/dev/bonki/bonkigram/core/ui/theme/Color.kt.

val BonkiLightColorScheme: ColorScheme = lightColorScheme(
    primary = Color(0xFF0053DB),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDBE1FF),
    onPrimaryContainer = Color(0xFF003EA8),
    inversePrimary = Color(0xFFB4C5FF),
    secondary = Color(0xFF5C5B7D),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE2DFFF),
    onSecondaryContainer = Color(0xFF444364),
    tertiary = Color(0xFF675687),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFEBDDFF),
    onTertiaryContainer = Color(0xFF4E3E6E),
    background = Color(0xFFFAF8FF),
    onBackground = Color(0xFF191B25),
    surface = Color(0xFFFAF8FF),
    onSurface = Color(0xFF191B25),
    surfaceVariant = Color(0xFFDFE1F2),
    onSurfaceVariant = Color(0xFF434654),
    surfaceTint = Color(0xFF0053DB),
    inverseSurface = Color(0xFF2D303A),
    inverseOnSurface = Color(0xFFEFF0FE),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF93000A),
    outline = Color(0xFF737685),
    outlineVariant = Color(0xFFC3C6D6),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFFAF8FF),
    surfaceContainer = Color(0xFFECEDFB),
    surfaceContainerHigh = Color(0xFFE6E7F5),
    surfaceContainerHighest = Color(0xFFE1E2EF),
    surfaceContainerLow = Color(0xFFF2F3FF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFD8D9E7),
    primaryFixed = Color(0xFFDBE1FF),
    primaryFixedDim = Color(0xFFB4C5FF),
    onPrimaryFixed = Color(0xFF00174B),
    onPrimaryFixedVariant = Color(0xFF003EA8),
    secondaryFixed = Color(0xFFE2DFFF),
    secondaryFixedDim = Color(0xFFC5C3EA),
    onSecondaryFixed = Color(0xFF191836),
    onSecondaryFixedVariant = Color(0xFF444364),
    tertiaryFixed = Color(0xFFEBDDFF),
    tertiaryFixedDim = Color(0xFFD1BDF6),
    onTertiaryFixed = Color(0xFF221240),
    onTertiaryFixedVariant = Color(0xFF4E3E6E),
)

val BonkiDarkColorScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFFB4C5FF),
    onPrimary = Color(0xFF002A78),
    primaryContainer = Color(0xFF003EA8),
    onPrimaryContainer = Color(0xFFDBE1FF),
    inversePrimary = Color(0xFF0053DB),
    secondary = Color(0xFFC5C3EA),
    onSecondary = Color(0xFF2E2D4D),
    secondaryContainer = Color(0xFF444364),
    onSecondaryContainer = Color(0xFFE2DFFF),
    tertiary = Color(0xFFD1BDF6),
    onTertiary = Color(0xFF372856),
    tertiaryContainer = Color(0xFF4E3E6E),
    onTertiaryContainer = Color(0xFFEBDDFF),
    background = Color(0xFF10131C),
    onBackground = Color(0xFFE1E2EF),
    surface = Color(0xFF10131C),
    onSurface = Color(0xFFE1E2EF),
    surfaceVariant = Color(0xFF434654),
    onSurfaceVariant = Color(0xFFC3C6D6),
    surfaceTint = Color(0xFFB4C5FF),
    inverseSurface = Color(0xFFE1E2EF),
    inverseOnSurface = Color(0xFF2D303A),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF8D909F),
    outlineVariant = Color(0xFF434654),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF363943),
    surfaceContainer = Color(0xFF1D1F29),
    surfaceContainerHigh = Color(0xFF272A34),
    surfaceContainerHighest = Color(0xFF32343F),
    surfaceContainerLow = Color(0xFF191B25),
    surfaceContainerLowest = Color(0xFF0B0E17),
    surfaceDim = Color(0xFF10131C),
    primaryFixed = Color(0xFFDBE1FF),
    primaryFixedDim = Color(0xFFB4C5FF),
    onPrimaryFixed = Color(0xFF00174B),
    onPrimaryFixedVariant = Color(0xFF003EA8),
    secondaryFixed = Color(0xFFE2DFFF),
    secondaryFixedDim = Color(0xFFC5C3EA),
    onSecondaryFixed = Color(0xFF191836),
    onSecondaryFixedVariant = Color(0xFF444364),
    tertiaryFixed = Color(0xFFEBDDFF),
    tertiaryFixedDim = Color(0xFFD1BDF6),
    onTertiaryFixed = Color(0xFF221240),
    onTertiaryFixedVariant = Color(0xFF4E3E6E),
)

/** Pitch black scheme: the dark palette on pure black backgrounds, for AMOLED screens. */
val BonkiBlackColorScheme: ColorScheme =
    BonkiDarkColorScheme.copy(
        background = Color(0xFF000000),
        onBackground = Color(0xFFE6E6EA),
        surface = Color(0xFF000000),
        onSurface = Color(0xFFE6E6EA),
        surfaceVariant = Color(0xFF26262C),
        onSurfaceVariant = Color(0xFFBFC1CC),
        surfaceTint = Color(0xFFB4C5FF),
        surfaceBright = Color(0xFF26262C),
        surfaceContainer = Color(0xFF0D0D10),
        surfaceContainerHigh = Color(0xFF17171B),
        surfaceContainerHighest = Color(0xFF212126),
        surfaceContainerLow = Color(0xFF08080A),
        surfaceContainerLowest = Color(0xFF000000),
        surfaceDim = Color(0xFF000000),
        outline = Color(0xFF8D909F),
        outlineVariant = Color(0xFF2E2E34),
    )

/** A container/content pair for a status badge, as BonkiGram's CategoryColors pair. */
@Immutable
data class StatusColors(val container: Color, val content: Color)

/** Fixed green pairs for successful runs, harmonized toward BonkiGram's blue by hand. */
object SuccessTokens {
    val LightContainer = Color(0xFFC3F0CE)
    val LightContent = Color(0xFF0B5C27)
    val DarkContainer = Color(0xFF155C2D)
    val DarkContent = Color(0xFF8FDC9F)
}
