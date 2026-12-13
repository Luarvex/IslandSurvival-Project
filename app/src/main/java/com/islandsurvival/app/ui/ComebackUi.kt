package com.islandsurvival.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.islandsurvival.app.domain.BuildingType
import com.islandsurvival.app.domain.ComebackGift
import com.islandsurvival.app.domain.tr

/** 回歸獎勵 (1.0.0): the full screen that greets a player back after a long time away. */
@Composable
fun WelcomeBackOverlay(g: ComebackGift, onDismiss: () -> Unit) {
    BackHandler(onBack = onDismiss)
    Box(
        Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.primaryContainer)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            .safeDrawingPadding()
            .testTag("welcome-back"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.widthIn(max = 420.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(Spacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            SpriteIcon(BuildingType.HUT, Modifier.size(96.dp))
            Text(
                tr("歡迎回來！", "Welcome back!"),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                tr("你離開了 ${g.awayDays} 天，島民把島整理好等你回來", "You were away ${g.awayDays} days — the islanders tidied up for you"),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            AppCard(Modifier.fillMaxWidth()) {
                g.lines().forEach { Text("・$it", style = MaterialTheme.typography.bodyLarge) }
            }
            Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("welcome-back-ok")) {
                Text(tr("回到島上", "Back to the island"))
            }
        }
    }
}
