package com.islandsurvival.app.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Type and shape of the "island dusk" look.
 *
 * Two voices: big numbers and page titles use the system serif (Noto Serif CJK on Android) so they
 * read like a printed journal; everything you actually read or tap stays in the sans-serif for
 * clarity. Weights step up one notch from the Material defaults and the small sizes get a little
 * tracking, which is what keeps dense Chinese text calm. Sizes never go below 12sp.
 */
private val Display = FontFamily.Serif

internal val IslandTypography: Typography = Typography().let { m ->
    fun TextStyle.serif(weight: FontWeight, tracking: Double = 0.0) =
        copy(fontFamily = Display, fontWeight = weight, letterSpacing = tracking.sp)

    fun TextStyle.sans(weight: FontWeight, tracking: Double = this.letterSpacing.value.toDouble()) =
        copy(fontWeight = weight, letterSpacing = tracking.sp)

    m.copy(
        displayLarge = m.displayLarge.serif(FontWeight.SemiBold, -0.5),
        displayMedium = m.displayMedium.serif(FontWeight.SemiBold, -0.25),
        displaySmall = m.displaySmall.serif(FontWeight.SemiBold),
        headlineLarge = m.headlineLarge.serif(FontWeight.SemiBold),
        headlineMedium = m.headlineMedium.serif(FontWeight.SemiBold),
        headlineSmall = m.headlineSmall.serif(FontWeight.SemiBold),
        titleLarge = m.titleLarge.serif(FontWeight.SemiBold),
        titleMedium = m.titleMedium.sans(FontWeight.SemiBold, 0.1),
        titleSmall = m.titleSmall.sans(FontWeight.SemiBold, 0.1),
        bodyLarge = m.bodyLarge.sans(FontWeight.Normal, 0.2),
        bodyMedium = m.bodyMedium.sans(FontWeight.Normal, 0.2),
        bodySmall = m.bodySmall.sans(FontWeight.Normal, 0.3),
        labelLarge = m.labelLarge.sans(FontWeight.SemiBold, 0.2),
        labelMedium = m.labelMedium.sans(FontWeight.SemiBold, 0.4),
        labelSmall = m.labelSmall.sans(FontWeight.SemiBold, 0.4),
        displayLargeEmphasized = m.displayLargeEmphasized.serif(FontWeight.Bold, -0.5),
        displayMediumEmphasized = m.displayMediumEmphasized.serif(FontWeight.Bold, -0.25),
        displaySmallEmphasized = m.displaySmallEmphasized.serif(FontWeight.Bold),
        headlineLargeEmphasized = m.headlineLargeEmphasized.serif(FontWeight.Bold),
        headlineMediumEmphasized = m.headlineMediumEmphasized.serif(FontWeight.Bold),
        headlineSmallEmphasized = m.headlineSmallEmphasized.serif(FontWeight.Bold),
        titleLargeEmphasized = m.titleLargeEmphasized.serif(FontWeight.Bold),
    )
}

/** Softer, a touch tighter than Material's defaults; cards use [extraLarge] (24dp). */
internal val IslandShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp),
)
