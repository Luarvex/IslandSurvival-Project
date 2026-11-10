package com.islandsurvival.app.ui

import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.islandsurvival.app.platform.UiPrefs
import androidx.compose.ui.unit.dp

/**
 * Design system: a plain "classic messenger" shell on top of Material 3 — small, flat corners,
 * the standard (not expressive) motion scheme, no ripples, instant tab switches. Material You
 * dynamic colour is still available. The brand scheme (streak amber + progress green) is the fallback below Android 12
 * or when dynamic colour is off; the map and game values keep their pixel-art layer.
 *
 * Rules: UI reads colours from [MaterialTheme.colorScheme] and [LocalGameTokens] only;
 * text never relies on accent colours for contrast (≥ 4.5:1 in both themes).
 */

/** Fixed game-world colours (the map and the shield are always "night ocean"). */
object IslandColors {
    val Ocean = Color(0xFF0E3A5B)
    val OceanDeep = Color(0xFF092A43)
    val Sand = Color(0xFFE9C46A)
    val Leaf = Color(0xFF7CB342)
    val Coin = Color(0xFFFFC83D)
    val Hp = Color(0xFFEF5350)
    val HpOk = Color(0xFF66BB6A)
    val Warn = Color(0xFFFFA726)
    val TextDim = Color(0xFFB0C4D4)
}

/** Semantic game colours for icons, meters and accents (never for body text). */
@Immutable
data class GameTokens(
    val coin: Color,
    val flame: Color,
    val hpGood: Color,
    val hpWarn: Color,
    val hpBad: Color,
    val success: Color,
    val xp: Color,
    val mapScrim: Color,
)

private val LightGame = GameTokens(
    coin = Color(0xFFD97706), flame = Color(0xFFEA580C), hpGood = Color(0xFF16A34A),
    hpWarn = Color(0xFFD97706), hpBad = Color(0xFFDC2626), success = Color(0xFF047857),
    xp = Color(0xFFB45309), mapScrim = Color(0xCC0B2438),
)
private val DarkGame = GameTokens(
    coin = Color(0xFFFBBF24), flame = Color(0xFFFB923C), hpGood = Color(0xFF4ADE80),
    hpWarn = Color(0xFFFBBF24), hpBad = Color(0xFFF87171), success = Color(0xFF34D399),
    xp = Color(0xFFFBBF24), mapScrim = Color(0xCC061827),
)

val LocalGameTokens = staticCompositionLocalOf { DarkGame }

/** True when the system "remove animations" setting is on. */
val LocalReducedMotion = staticCompositionLocalOf { false }

object Spacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
}

object IconSize {
    val sm = 16.dp
    val md = 20.dp
    val lg = 24.dp
    val xl = 32.dp
}

/** Minimum touch target (Android: 48dp). */
val TouchTarget = 48.dp

/** The original amber scheme ([ThemePalette.AMBER]). */
internal val AmberLight: ColorScheme = lightColorScheme(
    primary = Color(0xFFB45309), onPrimary = Color.White,
    primaryContainer = Color(0xFFFDE7C2), onPrimaryContainer = Color(0xFF451A03),
    secondary = Color(0xFF047857), onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDDB5), onSecondaryContainer = Color(0xFF431407),
    tertiary = Color(0xFF0369A1), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE0F2FE), onTertiaryContainer = Color(0xFF082F49),
    error = Color(0xFFB91C1C), onError = Color.White,
    errorContainer = Color(0xFFFEE2E2), onErrorContainer = Color(0xFF450A0A),
    background = Color(0xFFFFF8EC), onBackground = Color(0xFF1C1917),
    surface = Color(0xFFFFF8EC), onSurface = Color(0xFF1C1917),
    surfaceVariant = Color(0xFFFBEFD9), onSurfaceVariant = Color(0xFF57534E),
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFFFFCF5),
    surfaceContainer = Color(0xFFFFFFFF), surfaceContainerHigh = Color(0xFFFDF3E1),
    surfaceContainerHighest = Color(0xFFF8EAD0),
    outline = Color(0xFFB8A27C), outlineVariant = Color(0xFFEADFC8),
    inverseSurface = Color(0xFF1C1917), inverseOnSurface = Color(0xFFFFF8EC),
)

internal val AmberDark: ColorScheme = darkColorScheme(
    primary = Color(0xFFFBBF24), onPrimary = Color(0xFF1C1917),
    primaryContainer = Color(0xFF5C3A0A), onPrimaryContainer = Color(0xFFFDE7C2),
    secondary = Color(0xFF34D399), onSecondary = Color(0xFF052E2B),
    secondaryContainer = Color(0xFF6A3B0E), onSecondaryContainer = Color(0xFFFFDDB5),
    tertiary = Color(0xFF7DD3FC), onTertiary = Color(0xFF082F49),
    tertiaryContainer = Color(0xFF0C4A6E), onTertiaryContainer = Color(0xFFE0F2FE),
    error = Color(0xFFFCA5A5), onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D), onErrorContainer = Color(0xFFFEE2E2),
    background = Color(0xFF071C2E), onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF071C2E), onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF163A5A), onSurfaceVariant = Color(0xFFB8C7D6),
    surfaceContainerLowest = Color(0xFF061827), surfaceContainerLow = Color(0xFF0B2438),
    surfaceContainer = Color(0xFF0F2C46), surfaceContainerHigh = Color(0xFF143654),
    surfaceContainerHighest = Color(0xFF1A4062),
    outline = Color(0xFF5B83A6), outlineVariant = Color(0xFF24496B),
    inverseSurface = Color(0xFFF1F5F9), inverseOnSurface = Color(0xFF071C2E),
)

/** Material You (wallpaper colours) needs Android 12+. */
val dynamicColorAvailable: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/**
 * Material 3 Expressive theme. With [dynamicColor] on Android 12+ the colour scheme comes from the wallpaper
 * (Material You); otherwise the chosen [palette] ([ThemePalette.AMBER], the original amber
 * scheme, unless the player picked another one in Settings). Type scale and shapes are
 * the Material 3 defaults.
 */
@Composable
fun IslandTheme(
    dark: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = rememberDynamicColorPref(),
    palette: ThemePalette = rememberPalettePref(),
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val scheme = when {
        dynamicColor && dynamicColorAvailable -> if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        else -> palette.scheme(dark)
    }
    val reducedMotion = remember {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }
    MaterialTheme(colorScheme = scheme, shapes = ClassicShapes, motionScheme = MotionScheme.standard()) {
        CompositionLocalProvider(
            // Classic shell: presses don't ripple.
            LocalRippleConfiguration provides null,
            LocalGameTokens provides if (dark) DarkGame else LightGame,
            LocalReducedMotion provides reducedMotion,
            content = content,
        )
    }
}

/** Small, flat corners everywhere (old-style messenger look instead of M3E's big rounded shapes). */
private val ClassicShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(6.dp),
    large = RoundedCornerShape(8.dp),
    extraLarge = RoundedCornerShape(10.dp),
)

@Composable
private fun rememberDynamicColorPref(): Boolean {
    val context = LocalContext.current
    return remember { UiPrefs(context).dynamicColor }
}

@Composable
private fun rememberPalettePref(): ThemePalette {
    val context = LocalContext.current
    return remember { ThemePalette.from(UiPrefs(context).palette) }
}
