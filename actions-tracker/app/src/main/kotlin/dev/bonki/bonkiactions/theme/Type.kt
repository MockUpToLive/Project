package dev.bonki.bonkiactions.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import dev.bonki.bonkiactions.R

// Google Sans Flex type scale from BonkiGram (core/ui theme Type.kt, docs/DESIGN_SYSTEM.md §3):
// the Material 3 token sizes and line heights, `opsz` = size, ROND 100 on the emphasized styles,
// GRAD 0, and Google Sans Flex's tracking (0, and 0.1 sp in the smallest styles).

private const val TABULAR_FIGURES = "tnum"
private val NoTracking = 0.sp
private val SmallTracking = 0.1.sp

private fun gsfFont(
    weight: Int,
    size: Float,
    round: Float,
    italic: Boolean,
): Font =
    Font(
        resId = R.font.google_sans_flex,
        weight = FontWeight(weight),
        style = if (italic) FontStyle.Italic else FontStyle.Normal,
        variationSettings =
            FontVariation.Settings(
                FontVariation.weight(weight),
                FontVariation.Setting("opsz", size),
                FontVariation.Setting("ROND", round),
                FontVariation.grade(0),
                FontVariation.width(100f),
                FontVariation.slant(if (italic) -10f else 0f),
            ),
    )

private fun emphasizedWeight(
    baseWeight: Int,
    fontSize: Float,
): Int = if (baseWeight == 500 && fontSize >= 14f) 700 else baseWeight + 100

private fun TextStyle.withGoogleSansFlex(
    tracking: TextUnit,
    features: String?,
    emphasized: Boolean,
): TextStyle {
    val baseWeight = checkNotNull(fontWeight) { "Material 3 tokens set every weight" }.weight
    val emphasizedWeight = emphasizedWeight(baseWeight, fontSize.value)
    val weight = if (emphasized) emphasizedWeight else baseWeight
    val round = if (emphasized) 100f else 0f
    val weights = if (emphasized) listOf(weight) else listOf(weight, emphasizedWeight)
    val fonts =
        weights.flatMap { wght ->
            listOf(
                gsfFont(wght, fontSize.value, round, italic = false),
                gsfFont(wght, fontSize.value, round, italic = true),
            )
        }
    return copy(
        fontFamily = FontFamily(fonts),
        fontWeight = FontWeight(weight),
        fontSynthesis = FontSynthesis.None,
        letterSpacing = tracking,
        fontFeatureSettings = features,
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
        platformStyle = PlatformTextStyle(includeFontPadding = false),
    )
}

/** The full Material 3 Expressive type scale, 15 styles and their 15 Emphasized variants, in Google Sans Flex. */
fun bonkiActionsTypography(): Typography {
    val t = Typography()

    fun TextStyle.base(tracking: TextUnit = NoTracking, features: String? = null) =
        withGoogleSansFlex(tracking, features, emphasized = false)

    fun TextStyle.emphasized(tracking: TextUnit = NoTracking, features: String? = null) =
        withGoogleSansFlex(tracking, features, emphasized = true)

    return Typography(
        displayLarge = t.displayLarge.base(),
        displayMedium = t.displayMedium.base(),
        displaySmall = t.displaySmall.base(),
        headlineLarge = t.headlineLarge.base(),
        headlineMedium = t.headlineMedium.base(),
        headlineSmall = t.headlineSmall.base(),
        titleLarge = t.titleLarge.base(),
        titleMedium = t.titleMedium.base(),
        titleSmall = t.titleSmall.base(),
        bodyLarge = t.bodyLarge.base(),
        bodyMedium = t.bodyMedium.base(),
        bodySmall = t.bodySmall.base(SmallTracking),
        labelLarge = t.labelLarge.base(),
        labelMedium = t.labelMedium.base(SmallTracking),
        labelSmall = t.labelSmall.base(SmallTracking, TABULAR_FIGURES),
        displayLargeEmphasized = t.displayLarge.emphasized(),
        displayMediumEmphasized = t.displayMedium.emphasized(),
        displaySmallEmphasized = t.displaySmall.emphasized(),
        headlineLargeEmphasized = t.headlineLarge.emphasized(),
        headlineMediumEmphasized = t.headlineMedium.emphasized(),
        headlineSmallEmphasized = t.headlineSmall.emphasized(),
        titleLargeEmphasized = t.titleLarge.emphasized(),
        titleMediumEmphasized = t.titleMedium.emphasized(),
        titleSmallEmphasized = t.titleSmall.emphasized(),
        bodyLargeEmphasized = t.bodyLarge.emphasized(),
        bodyMediumEmphasized = t.bodyMedium.emphasized(),
        bodySmallEmphasized = t.bodySmall.emphasized(SmallTracking),
        labelLargeEmphasized = t.labelLarge.emphasized(),
        labelMediumEmphasized = t.labelMedium.emphasized(SmallTracking),
        labelSmallEmphasized = t.labelSmall.emphasized(SmallTracking, TABULAR_FIGURES),
    )
}
