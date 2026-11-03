package com.islandrebirth.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object IslandColors {
    val Ocean = Color(0xFF0E3A5B)
    val OceanDeep = Color(0xFF092A43)
    val Card = Color(0xFF14496F)
    val Sand = Color(0xFFE9C46A)
    val Leaf = Color(0xFF7CB342)
    val Coin = Color(0xFFFFD54F)
    val Hp = Color(0xFFEF5350)
    val HpOk = Color(0xFF66BB6A)
    val Warn = Color(0xFFFFA726)
    val TextDim = Color(0xFFB0C4D4)
}

private val scheme = darkColorScheme(
    primary = IslandColors.Sand,
    onPrimary = Color(0xFF3E2723),
    secondary = IslandColors.Leaf,
    onSecondary = Color(0xFF1B300B),
    background = IslandColors.Ocean,
    onBackground = Color.White,
    surface = IslandColors.Card,
    onSurface = Color.White,
    surfaceVariant = Color(0xFF1C5A85),
    onSurfaceVariant = IslandColors.TextDim,
    error = IslandColors.Hp,
)

@Composable
fun IslandTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, content = content)
}
