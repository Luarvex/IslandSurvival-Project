package com.islandsurvival.app.ui

import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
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
 * Design system: Material 3 Expressive (MaterialExpressiveTheme with the expressive motion
 * scheme, Material You dynamic colour, M3 type scale, shapes and expressive components). The brand scheme (streak amber + progress green) is the fallback below Android 12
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
    coin = Color(0xFFC77D0A), flame = Color(0xFFE2541B), hpGood = Color(0xFF2E9E5B),
    hpWarn = Color(0xFFC77D0A), hpBad = Color(0xFFD33A3A), success = Color(0xFF0B6B66),
    xp = Color(0xFF9C4A0E), mapScrim = Color(0xB8082230),
)
private val DarkGame = GameTokens(
    coin = Color(0xFFF4B95A), flame = Color(0xFFFF8A4C), hpGood = Color(0xFF5FD68F),
    hpWarn = Color(0xFFF4B95A), hpBad = Color(0xFFFF8A80), success = Color(0xFF6FD3C7),
    xp = Color(0xFFF4B95A), mapScrim = Color(0xB8061219),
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

/**
 * The default scheme ([ThemePalette.AMBER]): "island dusk". Light is warm sand paper with ink-teal
 * text, copper as the accent and lagoon teal as the second voice; dark is the sea after sunset,
 * with the accent turning into lamplight gold. Surfaces step by lightness only (cards are flat,
 * separated by a hairline), so every container pairs with its "on" colour at ≥ 4.5:1.
 */
internal val AmberLight: ColorScheme = lightColorScheme(
    primary = Color(0xFF9A4A0F), onPrimary = Color.White,
    primaryContainer = Color(0xFFFBE2BF), onPrimaryContainer = Color(0xFF3B1A00),
    secondary = Color(0xFF0B6B66), onSecondary = Color.White,
    secondaryContainer = Color(0xFFCDEBE5), onSecondaryContainer = Color(0xFF00302C),
    tertiary = Color(0xFF3F5BA0), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDDE5F9), onTertiaryContainer = Color(0xFF0B1F52),
    error = Color(0xFFB3261E), onError = Color.White,
    errorContainer = Color(0xFFFADAD5), onErrorContainer = Color(0xFF410002),
    background = Color(0xFFFBF7EE), onBackground = Color(0xFF1B2A2E),
    surface = Color(0xFFFBF7EE), onSurface = Color(0xFF1B2A2E),
    surfaceVariant = Color(0xFFEFE7D6), onSurfaceVariant = Color(0xFF4F5F63),
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFFFFCF6),
    surfaceContainer = Color(0xFFF7F1E4), surfaceContainerHigh = Color(0xFFF1E9D8),
    surfaceContainerHighest = Color(0xFFEADFCA),
    outline = Color(0xFF8A9A9C), outlineVariant = Color(0xFFE4DAC4),
    inverseSurface = Color(0xFF1B2A2E), inverseOnSurface = Color(0xFFFBF7EE),
    inversePrimary = Color(0xFFF4B95A), surfaceTint = Color(0xFF9A4A0F),
)

internal val AmberDark: ColorScheme = darkColorScheme(
    primary = Color(0xFFF4B95A), onPrimary = Color(0xFF2B1700),
    primaryContainer = Color(0xFF5A3510), onPrimaryContainer = Color(0xFFFFDDB0),
    secondary = Color(0xFF6FD3C7), onSecondary = Color(0xFF00302C),
    secondaryContainer = Color(0xFF0F4A46), onSecondaryContainer = Color(0xFFBDF2EB),
    tertiary = Color(0xFFABBDF2), onTertiary = Color(0xFF14285E),
    tertiaryContainer = Color(0xFF2B417C), onTertiaryContainer = Color(0xFFDDE5F9),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
    errorContainer = Color(0xFF8C1D18), onErrorContainer = Color(0xFFFFDAD5),
    background = Color(0xFF0A1820), onBackground = Color(0xFFE8F0F1),
    surface = Color(0xFF0A1820), onSurface = Color(0xFFE8F0F1),
    surfaceVariant = Color(0xFF1B3541), onSurfaceVariant = Color(0xFFA9BCC2),
    surfaceContainerLowest = Color(0xFF071118), surfaceContainerLow = Color(0xFF0F212B),
    surfaceContainer = Color(0xFF132A35), surfaceContainerHigh = Color(0xFF1A3441),
    surfaceContainerHighest = Color(0xFF223F4D),
    outline = Color(0xFF5D7A86), outlineVariant = Color(0xFF28495A),
    inverseSurface = Color(0xFFE8F0F1), inverseOnSurface = Color(0xFF0A1820),
    inversePrimary = Color(0xFF9A4A0F), surfaceTint = Color(0xFFF4B95A),
)

/** Material You (wallpaper colours) needs Android 12+. */
val dynamicColorAvailable: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/**
 * Material 3 Expressive theme. With [dynamicColor] on Android 12+ the colour scheme comes from the wallpaper
 * (Material You); otherwise the chosen [palette] ([ThemePalette.AMBER], the original amber
 * scheme, unless the player picked another one in Settings). Type scale and shapes are
 * the island set in Type.kt.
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
    MaterialExpressiveTheme(
        colorScheme = scheme,
        motionScheme = MotionScheme.expressive(),
        shapes = IslandShapes,
        typography = IslandTypography,
    ) {
        CompositionLocalProvider(
            LocalGameTokens provides if (dark) DarkGame else LightGame,
            LocalReducedMotion provides reducedMotion,
            content = content,
        )
    }
}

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
