package com.islandsurvival.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val JournalLight = AmberLight.copy(
    surfaceContainerLow = Color(0xFFFFFCF5),
    surfaceContainer = Color(0xFFF9EFD9),
    outlineVariant = Color(0xFFE1CDA8),
)

private val JournalShapes = Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(10.dp),
    extraLarge = RoundedCornerShape(12.dp),
)

internal val LocalIslandJournal = staticCompositionLocalOf { false }

/** The focus flow uses the island's palette while the outer app keeps its selected theme. */
@Composable
internal fun IslandJournal(content: @Composable () -> Unit) {
    val colors = if (isSystemInDarkTheme()) AmberDark else JournalLight
    MaterialExpressiveTheme(
        colorScheme = colors,
        shapes = JournalShapes,
        motionScheme = MotionScheme.standard(),
    ) {
        CompositionLocalProvider(LocalIslandJournal provides true, content = content)
    }
}
