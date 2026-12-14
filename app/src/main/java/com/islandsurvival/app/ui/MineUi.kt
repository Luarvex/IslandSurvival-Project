package com.islandsurvival.app.ui

import com.islandsurvival.app.domain.tr
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * 1.0.0: getting ready for the 星期一礦坑 — what the run is for (the same categories as a focus
 * session, so it counts in the statistics) and which apps are sealed — before the clock starts.
 * How many minutes make a diamond is not shown: it gets better with the island's level.
 */
@Composable
fun MineSetupScreen(vm: GameViewModel) {
    val blocked by vm.blockedApps.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(tr("進入礦坑", "Enter the mine"), tr("星期一礦坑", "Monday mine"), onBack = { vm.route = Route.Tabs })
        LazyColumn(
            Modifier.weight(1f).testTag("mine-setup"),
            contentPadding = PaddingValues(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            item(key = "intro") {
                AppCard {
                    SectionTitle(tr("一星期一次的挑戰", "Once a week")) { BadgeIcon(Badge.DIAMOND, contentDescription = null, size = IconSize.md) }
                    HelpText(tr(
                        "碼表從 0 開始算，能連續專注多久就挖多久，挖得越深鑽石越多；島的等級越高，挖得越快。按「結束挖礦」就照目前挖到的鑽石結算，打開封印的 App 用下去就算失敗。",
                        "The stopwatch starts at 0: the longer you focus, the deeper you dig and the more diamonds you find; a higher island level digs faster. “Stop digging” pays what you’ve dug; using a sealed app anyway ends it with nothing.",
                    ))
                }
            }
            item(key = "tag") { FocusLabelPicker(vm) }
            item(key = "apps") {
                AppCard(Modifier.testTag("mine-apps")) {
                    SectionTitle(tr("封印的 App（${blocked.size}）", "Sealed apps (${blocked.size})"))
                    HelpText(
                        if (blocked.isEmpty()) tr("還沒有選擇：挖礦時打開任何 App 都不會被擋", "None picked: nothing is blocked while you dig")
                        else blocked.joinToString(tr("、", ", ")) { it.label },
                        color = if (blocked.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    )
                    OutlinedButton(
                        onClick = { vm.route = Route.AppPicker(Tab.TODAY, back = Route.MineSetup) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("mine-pick-apps"),
                    ) { Text(tr("選擇要封印的 App", "Pick apps to seal")) }
                    if (!vm.blockerEnabled) {
                        HelpText(
                            tr("封印守護還沒開啟：封印的 App 仍打得開（到專注頁開啟）", "The seal guard is off: sealed apps still open (turn it on in Focus)"),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
        Surface(color = MaterialTheme.colorScheme.surface) {
            Button(
                onClick = vm::startMine,
                enabled = vm.active == null,
                modifier = Modifier.fillMaxWidth().padding(Spacing.lg).heightIn(min = 56.dp).testTag("mine-start"),
            ) { Text(tr("開始挖礦（開始計時）", "Start digging (start the clock)"), style = MaterialTheme.typography.titleMedium) }
        }
    }
}
