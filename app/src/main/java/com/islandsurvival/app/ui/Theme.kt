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
    coin = Color(0xFFD97706), flame = Color(0xFFEA580C), hpGood = Color(0xFF16A34A),
    hpWarn = Color(0xFFD97706), hpBad = Color(0xFFDC2626), success = Color(0xFF047857),
    xp = Color(0xFFB45309), mapScrim = Color(0xCC20170E),
)
private val DarkGame = GameTokens(
    coin = Color(0xFFFBBF24), flame = Color(0xFFFB923C), hpGood = Color(0xFF4ADE80),
    hpWarn = Color(0xFFFBBF24), hpBad = Color(0xFFF87171), success = Color(0xFF34D399),
    xp = Color(0xFFFBBF24), mapScrim = Color(0xCC140F0A),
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
 * The amber scheme ([ThemePalette.AMBER]), amber all through (0.60.20): its secondary was green
 * and tertiary blue, and the dark scheme sat on navy. Now every role is amber, orange or a warm
 * brown; only error stays red.
 */
internal val AmberLight: ColorScheme = lightColorScheme(
    primary = Color(0xFFB45309), onPrimary = Color.White,
    primaryContainer = Color(0xFFFDE7C2), onPrimaryContainer = Color(0xFF451A03),
    inversePrimary = Color(0xFFFBBF24), surfaceTint = Color(0xFFB45309),
    secondary = Color(0xFF92400E), onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDDB5), onSecondaryContainer = Color(0xFF431407),
    tertiary = Color(0xFFC2410C), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFEDD5), onTertiaryContainer = Color(0xFF431407),
    error = Color(0xFFB91C1C), onError = Color.White,
    errorContainer = Color(0xFFFEE2E2), onErrorContainer = Color(0xFF450A0A),
    background = Color(0xFFFFF8EC), onBackground = Color(0xFF1C1917),
    surface = Color(0xFFFFF8EC), onSurface = Color(0xFF1C1917),
    surfaceVariant = Color(0xFFFBEFD9), onSurfaceVariant = Color(0xFF57534E),
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFFFFCF5),
    surfaceContainer = Color(0xFFFFFFFF), surfaceContainerHigh = Color(0xFFFDF3E1),
    surfaceContainerHighest = Color(0xFFF8EAD0),
    outline = Color(0xFFB8A27C), outlineVariant = Color(0xFFEADFC8),
    inverseSurface = Color(0xFF2A1F14), inverseOnSurface = Color(0xFFFFF8EC),
)

internal val AmberDark: ColorScheme = darkColorScheme(
    primary = Color(0xFFFBBF24), onPrimary = Color(0xFF1C1917),
    primaryContainer = Color(0xFF5C3A0A), onPrimaryContainer = Color(0xFFFDE7C2),
    inversePrimary = Color(0xFFB45309), surfaceTint = Color(0xFFFBBF24),
    secondary = Color(0xFFFCD34D), onSecondary = Color(0xFF2A1F14),
    secondaryContainer = Color(0xFF6A3B0E), onSecondaryContainer = Color(0xFFFFDDB5),
    tertiary = Color(0xFFFDBA74), onTertiary = Color(0xFF2A1405),
    tertiaryContainer = Color(0xFF7C2D12), onTertiaryContainer = Color(0xFFFFEDD5),
    error = Color(0xFFFCA5A5), onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D), onErrorContainer = Color(0xFFFEE2E2),
    background = Color(0xFF1A140E), onBackground = Color(0xFFF7EBDC),
    surface = Color(0xFF1A140E), onSurface = Color(0xFFF7EBDC),
    surfaceVariant = Color(0xFF3B2E21), onSurfaceVariant = Color(0xFFD8C6AF),
    surfaceContainerLowest = Color(0xFF140F0A), surfaceContainerLow = Color(0xFF221A12),
    surfaceContainer = Color(0xFF281F16), surfaceContainerHigh = Color(0xFF31261B),
    surfaceContainerHighest = Color(0xFF3B2E21),
    outline = Color(0xFF9C8569), outlineVariant = Color(0xFF4A3B2C),
    inverseSurface = Color(0xFFF7EBDC), inverseOnSurface = Color(0xFF1A140E),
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
    MaterialExpressiveTheme(colorScheme = scheme, motionScheme = MotionScheme.expressive()) {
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
