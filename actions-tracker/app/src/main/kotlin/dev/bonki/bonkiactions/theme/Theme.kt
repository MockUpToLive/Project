package dev.bonki.bonkiactions.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp

/** The Material 3 Expressive shape scale, from BonkiGram's `BonkiGramShapes`. */
val BonkiActionsShapes =
    Shapes(
        extraSmall = RoundedCornerShape(4.dp),
        small = RoundedCornerShape(8.dp),
        medium = RoundedCornerShape(12.dp),
        large = RoundedCornerShape(16.dp),
        largeIncreased = RoundedCornerShape(20.dp),
        extraLarge = RoundedCornerShape(28.dp),
        extraLargeIncreased = RoundedCornerShape(32.dp),
        extraExtraLarge = RoundedCornerShape(48.dp),
    )

/** Spacing scale from BonkiGram (`docs/DESIGN_SYSTEM.md` §7). */
object BonkiSpacing {
    val extraSmall = 4.dp
    val small = 8.dp
    val medium = 12.dp
    val large = 16.dp
    val extraLarge = 24.dp
}

/** Sizes from BonkiGram (`docs/DESIGN_SYSTEM.md` §7). */
object BonkiSizes {
    val leadingIconContainer = 40.dp
    val avatar = 48.dp
    val icon = 24.dp
    val inlineIcon = 20.dp
}

/**
 * Root theme, the same setup as BonkiGram's `BonkiGramTheme` (`docs/DESIGN_SYSTEM.md` §1):
 * Material 3 Expressive, expressive motion scheme, BonkiGram shapes, Google Sans Flex typography
 * and BonkiGram's #2563EB color schemes.
 */
@Composable
fun BonkiActionsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    pitchBlack: Boolean = false,
    colorScheme: ColorScheme? = null,
    content: @Composable () -> Unit,
) {
    MaterialExpressiveTheme(
        colorScheme =
            colorScheme
                ?: when {
                    pitchBlack -> BonkiBlackColorScheme
                    darkTheme -> BonkiDarkColorScheme
                    else -> BonkiLightColorScheme
                },
        motionScheme = MotionScheme.expressive(),
        shapes = BonkiActionsShapes,
        typography = remember { bonkiActionsTypography() },
        content = content,
    )
}
