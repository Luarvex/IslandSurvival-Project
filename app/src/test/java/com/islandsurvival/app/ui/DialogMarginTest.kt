package com.islandsurvival.app.ui

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Every AlertDialog keeps [DialogMargin] off the screen edges (0.80.14). That only holds when the
 * code calls this package's AlertDialog (Dialogs.kt), not Material's directly, which sizes itself
 * to the whole screen on these phones. 0.82.3 slipped two edge-to-edge dialogs past this.
 */
class DialogMarginTest {
    @Test
    fun `no dialog bypasses the margin wrapper`() {
        val root = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val bypass = root.walkTopDown()
            .filter { it.isFile && it.extension == "kt" && it.name != "Dialogs.kt" }
            .flatMap { f -> f.readLines().mapIndexedNotNull { i, line -> if ("androidx.compose.material3.AlertDialog" in line) "${f.name}:${i + 1}" else null } }
            .toList()
        assertTrue("Use ui/Dialogs.kt's AlertDialog (it keeps the side margins): $bypass", bypass.isEmpty())
    }
}
