package com.islandsurvival.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PalettesTest {
    private fun contrast(a: Color, b: Color): Double {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05) / (lo + 0.05)
    }

    @Test
    fun `there are between five and ten colour themes and amber is the original scheme`() {
        assertTrue(ThemePalette.entries.size in 5..10)
        assertEquals(AmberLight, ThemePalette.AMBER.scheme(dark = false))
        assertEquals(AmberDark, ThemePalette.AMBER.scheme(dark = true))
        assertEquals(ThemePalette.AMBER, ThemePalette.from(null))
        assertEquals(ThemePalette.OCEAN, ThemePalette.from("OCEAN"))
    }

    @Test
    fun `every theme keeps text readable in light and dark`() {
        for (p in ThemePalette.entries) for (dark in listOf(false, true)) {
            val s = p.scheme(dark)
            val pairs = listOf(
                s.primary to s.onPrimary, s.primaryContainer to s.onPrimaryContainer,
                s.secondaryContainer to s.onSecondaryContainer, s.tertiaryContainer to s.onTertiaryContainer,
                s.surface to s.onSurface, s.surface to s.onSurfaceVariant,
                s.surfaceContainerHighest to s.onSurface, s.errorContainer to s.onErrorContainer,
            )
            pairs.forEach { (bg, fg) ->
                val c = contrast(bg, fg)
                assertTrue("$p dark=$dark contrast $c", c >= 4.5)
            }
        }
    }

    @Test
    fun `generated themes are actually different colours`() {
        val primaries = ThemePalette.entries.map { it.scheme(dark = false).primary }
        assertEquals(primaries.size, primaries.toSet().size)
    }

    @Test
    fun `amber is amber all through, no green or blue roles`() {
        for (dark in listOf(false, true)) {
            val s = ThemePalette.AMBER.scheme(dark)
            val roles = mapOf(
                "primary" to s.primary, "primaryContainer" to s.primaryContainer,
                "secondary" to s.secondary, "secondaryContainer" to s.secondaryContainer,
                "tertiary" to s.tertiary, "tertiaryContainer" to s.tertiaryContainer,
                "background" to s.background, "surface" to s.surface, "surfaceVariant" to s.surfaceVariant,
                "surfaceContainer" to s.surfaceContainer, "surfaceContainerHigh" to s.surfaceContainerHigh,
                "surfaceContainerHighest" to s.surfaceContainerHighest, "outline" to s.outline, "outlineVariant" to s.outlineVariant,
            )
            for ((name, c) in roles) {
                val hsv = FloatArray(3)
                android.graphics.Color.RGBToHSV((c.red * 255).toInt(), (c.green * 255).toInt(), (c.blue * 255).toInt(), hsv)
                // Warm hues only (reds, oranges, ambers, browns: 0–60°), or practically grey/white.
                assertTrue("amber dark=$dark $name hue ${hsv[0]}", hsv[1] < 0.06f || hsv[0] <= 60f || hsv[0] >= 345f)
            }
        }
    }
}
