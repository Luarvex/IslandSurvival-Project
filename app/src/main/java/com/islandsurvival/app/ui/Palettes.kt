package com.islandsurvival.app.ui

import com.islandsurvival.app.domain.Txt
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * Colour themes to pick from when Material You dynamic colour is off.
 *
 * [AMBER] is the original hand-tuned scheme. The others are generated from a seed hue and chroma
 * the way Material 3 builds tonal palettes: every role is a fixed tone (CIELAB lightness), so
 * contrast between a role and its "on" colour is the same for every theme (≥ 4.5:1).
 */
enum class ThemePalette(private val labelText: Txt, val hue: Double, val chroma: Double) {
    AMBER(Txt("琥珀", "Amber"), 56.0, 0.0),
    SAKURA(Txt("櫻花", "Sakura"), 355.0, 46.0),
    CORAL(Txt("珊瑚", "Coral"), 35.0, 56.0),
    MATCHA(Txt("抹茶", "Matcha"), 110.0, 36.0),
    FOREST(Txt("森林", "Forest"), 145.0, 44.0),
    MINT(Txt("薄荷", "Mint"), 185.0, 34.0),
    OCEAN(Txt("海洋", "Ocean"), 260.0, 48.0),
    LAVENDER(Txt("薰衣草", "Lavender"), 305.0, 46.0),
    GRAPHITE(Txt("石墨", "Graphite"), 250.0, 6.0),
    ;

    val label: String get() = labelText.toString()


    private val light: ColorScheme by lazy { if (this == AMBER) AmberLight else generate(dark = false) }
    private val dark: ColorScheme by lazy { if (this == AMBER) AmberDark else generate(dark = true) }

    fun scheme(dark: Boolean): ColorScheme = if (dark) this.dark else light

    private fun generate(dark: Boolean): ColorScheme {
        val p = { t: Int -> Tones.color(hue, chroma, t) }
        val s = { t: Int -> Tones.color(hue, chroma / 3, t) }
        val te = { t: Int -> Tones.color((hue + 60) % 360, chroma / 2, t) }
        val n = { t: Int -> Tones.color(hue, minOf(chroma, 24.0) / 6, t) }
        val nv = { t: Int -> Tones.color(hue, minOf(chroma, 24.0) / 3, t) }
        val e = { t: Int -> Tones.color(25.0, 70.0, t) }
        return if (!dark) {
            lightColorScheme(
                primary = p(40), onPrimary = p(100), primaryContainer = p(90), onPrimaryContainer = p(10),
                inversePrimary = p(80), surfaceTint = p(40),
                secondary = s(40), onSecondary = s(100), secondaryContainer = s(90), onSecondaryContainer = s(10),
                tertiary = te(40), onTertiary = te(100), tertiaryContainer = te(90), onTertiaryContainer = te(10),
                error = e(40), onError = e(100), errorContainer = e(90), onErrorContainer = e(10),
                background = n(98), onBackground = n(10), surface = n(98), onSurface = n(10),
                surfaceVariant = nv(90), onSurfaceVariant = nv(30), outline = nv(50), outlineVariant = nv(80),
                inverseSurface = n(20), inverseOnSurface = n(95),
                surfaceDim = n(87), surfaceBright = n(98),
                surfaceContainerLowest = n(100), surfaceContainerLow = n(96), surfaceContainer = n(94),
                surfaceContainerHigh = n(92), surfaceContainerHighest = n(90),
            )
        } else {
            darkColorScheme(
                primary = p(80), onPrimary = p(20), primaryContainer = p(30), onPrimaryContainer = p(90),
                inversePrimary = p(40), surfaceTint = p(80),
                secondary = s(80), onSecondary = s(20), secondaryContainer = s(30), onSecondaryContainer = s(90),
                tertiary = te(80), onTertiary = te(20), tertiaryContainer = te(30), onTertiaryContainer = te(90),
                error = e(80), onError = e(20), errorContainer = e(30), onErrorContainer = e(90),
                background = n(6), onBackground = n(90), surface = n(6), onSurface = n(90),
                surfaceVariant = nv(30), onSurfaceVariant = nv(80), outline = nv(60), outlineVariant = nv(30),
                inverseSurface = n(90), inverseOnSurface = n(20),
                surfaceDim = n(6), surfaceBright = n(24),
                surfaceContainerLowest = n(4), surfaceContainerLow = n(10), surfaceContainer = n(12),
                surfaceContainerHigh = n(17), surfaceContainerHighest = n(22),
            )
        }
    }

    companion object {
        fun from(name: String?): ThemePalette = entries.firstOrNull { it.name == name } ?: AMBER
    }
}

/** CIELCh(ab) → sRGB, with chroma reduced until the colour fits the sRGB gamut. */
internal object Tones {
    private const val XN = 0.95047
    private const val YN = 1.0
    private const val ZN = 1.08883

    fun color(hue: Double, chroma: Double, tone: Int): Color {
        val h = Math.toRadians(hue)
        val l = tone.toDouble()
        val full = labToLinear(l, chroma * cos(h), chroma * sin(h))
        val rgb = if (inGamut(full)) {
            full
        } else {
            var lo = 0.0
            var hi = chroma
            var best = labToLinear(l, 0.0, 0.0)
            repeat(24) {
                val mid = (lo + hi) / 2
                val c = labToLinear(l, mid * cos(h), mid * sin(h))
                if (inGamut(c)) {
                    lo = mid
                    best = c
                } else {
                    hi = mid
                }
            }
            best
        }
        return Color(gamma(rgb[0]), gamma(rgb[1]), gamma(rgb[2]))
    }

    private fun labToLinear(l: Double, a: Double, b: Double): DoubleArray {
        val fy = (l + 16) / 116
        val fx = fy + a / 500
        val fz = fy - b / 200
        val x = XN * finv(fx)
        val y = YN * finv(fy)
        val z = ZN * finv(fz)
        return doubleArrayOf(
            3.2404542 * x - 1.5371385 * y - 0.4985314 * z,
            -0.9692660 * x + 1.8760108 * y + 0.0415560 * z,
            0.0556434 * x - 0.2040259 * y + 1.0572252 * z,
        )
    }

    private fun finv(t: Double): Double {
        val d = 6.0 / 29
        return if (t > d) t * t * t else 3 * d * d * (t - 4.0 / 29)
    }

    private fun inGamut(c: DoubleArray) = c.all { it in -1e-4..1.0001 }

    private fun gamma(v: Double): Float {
        val c = v.coerceIn(0.0, 1.0)
        return (if (c <= 0.0031308) 12.92 * c else 1.055 * c.pow(1 / 2.4) - 0.055).toFloat()
    }
}
