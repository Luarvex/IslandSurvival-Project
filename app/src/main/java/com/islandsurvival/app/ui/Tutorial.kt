package com.islandsurvival.app.ui

import com.islandsurvival.app.domain.tr
import com.islandsurvival.app.domain.Txt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** One stop of the first-time tour: the page it shows and what to say there. */
enum class TutorialStep(val tab: Tab, private val titleText: Txt, private val textText: Txt) {
    ISLAND(Tab.ISLAND, Txt("這是你的島", "This is your island"), Txt("專注越多，島就越熱鬧；放棄專注或島嶼挨餓，HP 會減少，歸零就會起大火。", "The more you focus, the livelier it gets. Giving up a session or letting the island go hungry costs HP; at 0 a fire breaks out.")),
    FOCUS(Tab.FOCUS, Txt("專注", "Focus"), Txt("選好時間和要封印的 App，按「開始專注」。完成後拿到經驗和金幣，也會餵飽島嶼。", "Pick a length and the apps to seal, then tap “Start focus”. Finishing gives XP and coins and feeds the island.")),
    SHOP(Tab.SHOP, Txt("商店", "Shop"), Txt("用金幣買建築，買好的會放進背包。", "Buy buildings with coins; they go into your bag.")),
    BUILD(Tab.ISLAND, Txt("建造", "Build"), Txt("回到島嶼按「建造」，從背包選建築放上去；用「開拓」可以擴大島嶼。", "Back on the island, tap “Build” and place things from your bag; “Expand” grows the island.")),
    TODAY(Tab.TODAY, Txt("每天回來", "Come back daily"), Txt("每天有目標、寶箱和每日任務；做完任一個任務，連續天數就會增加。", "Every day has a goal, a chest and daily quests. Finish any quest to keep your streak going.")),
    ;

    val title: String get() = titleText.toString()
    val text: String get() = textText.toString()

}

/** The tour card, floating above the tab bar while [GameViewModel.tutorialStep] is set. */
@Composable
fun TutorialOverlay(vm: GameViewModel) {
    val step = vm.tutorialStep ?: return
    val last = step.ordinal == TutorialStep.entries.lastIndex
    // Above the bottom bar on a phone; a tablet's rail leaves the bottom free.
    val bottom = if (isWideWindow()) Spacing.xl else 96.dp
    Box(Modifier.fillMaxSize().safeDrawingPadding().padding(start = Spacing.lg, end = Spacing.lg, bottom = bottom), contentAlignment = Alignment.BottomCenter) {
        AppCard(Modifier.widthIn(max = Adaptive.ReadableMax).fillMaxWidth().testTag("tutorial"), color = MaterialTheme.colorScheme.primaryContainer) {
            Text(
                "${step.ordinal + 1} / ${TutorialStep.entries.size}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
                step.title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            Text(step.text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                if (!last) {
                    TextButton(onClick = vm::finishTutorial, modifier = Modifier.heightIn(min = TouchTarget).testTag("tutorial-skip")) {
                        Text(tr("略過", "Skip"), color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
                Box(Modifier.weight(1f))
                Button(
                    onClick = vm::nextTutorialStep,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.heightIn(min = TouchTarget).testTag("tutorial-next"),
                ) { Text(if (last) tr("開始玩", "Let’s play") else tr("下一步", "Next")) }
            }
        }
    }
}
