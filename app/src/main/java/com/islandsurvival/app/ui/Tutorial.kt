package com.islandsurvival.app.ui

import com.islandsurvival.app.domain.tr
import com.islandsurvival.app.domain.Txt
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import com.islandsurvival.app.domain.BuildingType
import com.islandsurvival.app.domain.Guide

/** What the player has to do for a step to move on by itself. */
enum class TutorialGoal { BOUGHT, PLACED, FOCUSED, VISITED }

object TutorialRules {
    /**
     * The practice focus "lasts" this long, but is skipped and settled at once (the card says
     * so): it shows the whole loop without asking a new player to wait.
     */
    const val PRACTICE_MINUTES = 5
}

/**
 * One stop of the tour (競賽版 0.80.0: the player does each thing once). [goal] steps move on
 * when it is done; the others with 下一步. [tab] is where the step happens.
 */
enum class TutorialStep(val tab: Tab, val goal: TutorialGoal?, private val titleText: Txt, private val textText: Txt) {
    WELCOME(
        Tab.ISLAND, null,
        Txt("我是露米，燈塔守護者", "I’m Lumi, the lighthouse keeper"),
        Txt(
            "這座島靠你的專注長大。我們一起把玩法走一遍：買東西、蓋上去、專注一次、去鄰居家看看，大約一分鐘。",
            "This island grows on your focus. Let’s go through it once: buy something, build it, focus once and visit a neighbour. About a minute.",
        ),
    ),
    BUY(
        Tab.SHOP, TutorialGoal.BOUGHT,
        Txt("買第一個建築", "Buy your first building"),
        Txt("到商店買一棵「椰子樹」（20 金幣）。買到的建築會先放進背包。", "Buy a Coconut Palm (20 coins) in the shop. What you buy goes into your bag first."),
    ),
    PLACE(
        Tab.ISLAND, TutorialGoal.PLACED,
        Txt("蓋到島上", "Put it on the island"),
        Txt("在建造模式裡選背包的椰子樹，再點島上的一塊空地。", "In build mode, pick the palm from your bag, then tap an empty tile."),
    ),
    FOCUS(
        Tab.FOCUS, TutorialGoal.FOCUSED,
        Txt("練習一次專注", "Practise a focus session"),
        Txt(
            "平常的玩法是：選時間和要封印的 App，放下手機，時間到再回來領獎。這次先用 5 分鐘練習。",
            "Normally you pick a length and the apps to seal, put the phone down and come back for the reward. Let’s practise with 5 minutes.",
        ),
    ),
    RESULT(
        Tab.ISLAND, null,
        Txt("島吃飽了", "The island is fed"),
        Txt(
            "專注拿到經驗和金幣，島也吃飽了（看頂欄的飽足度）。太久沒專注，島會餓、扣 HP；HP 歸零會起大火。",
            "Focus gave you XP and coins, and fed the island (see fullness at the top). Go too long without focus and it gets hungry and loses HP; at 0 a fire breaks out.",
        ),
    ),
    TODAY(
        Tab.TODAY, null,
        Txt("每天回來看看", "Come back every day"),
        Txt(
            "這裡有今日目標、寶箱和 3 個任務，做完能拿開拓旗擴大島嶼。新手任務全部完成還有大禮包。",
            "Here are today’s goal, a chest and 3 quests; quests give flags to grow the island. Finish the starter quests for a big gift.",
        ),
    ),
    NEIGHBOR(
        Tab.ISLAND, TutorialGoal.VISITED,
        Txt("去鄰居家", "Visit the neighbours"),
        Txt(
            "點島嶼頁左邊的「鄰居」，就到隔壁的島。和好友互設「摯友」，對方就會住到隔壁（有好幾位時可以選要去誰家）；還沒有摯友時，隔壁住著汐川。",
            "Tap “Next door” on the left of the island page to go next door. Make a friend your best friend and they move in next door (with several, pick whose island to visit); until then, Shio lives next door.",
        ),
    ),
    DONE(
        Tab.ISLAND, null,
        Txt("接下來交給你了", "Over to you"),
        Txt(
            "在鄰居島上可以幫忙蓋建築、在留言板寫字。累了就去釣魚。有問題隨時點地圖右上的我，我就在燈塔。",
            "On a neighbour’s island you can help build and write on the board. Tired? Go fishing. Need me? Tap me at the top right of the map; I’m at the lighthouse.",
        ),
    ),
    ;

    val title: String get() = titleText.toString()
    val text: String get() = textText.toString()

    /** This step's place in the tour, from 1. */
    val number: Int get() = ordinal + 1
}

/** The tour card while [GameViewModel.tutorialStep] is set: 小燈 says what to do, with 帶我去 and 跳過教學. */
@Composable
fun TutorialOverlay(vm: GameViewModel) {
    val step = vm.tutorialStep
    val coach = if (step != null) vm.coach() else null
    val target = coach?.let { CoachMarks.bounds[it.key] }
    val pointing = coach != null && (coach.inSheet || target != null)
    androidx.compose.runtime.SideEffect {
        CoachMarks.enabled = step != null
        CoachMarks.active = if (pointing) coach!!.key else null
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose {
            CoachMarks.active = null
            CoachMarks.enabled = false
        }
    }
    if (step == null) return
    // 0.80.9: point at the one thing to tap; the card stays for talking steps and as the fallback.
    if (coach != null && coach.inSheet) return // the sheet shows the ring and the hint
    if (coach != null && target != null) {
        CoachOverlay(
            coach, target, onSkip = vm::finishTutorial,
            title = tr("新手教學 ${step.number}/${TutorialStep.entries.size}・${step.title}", "Tutorial ${step.number}/${TutorialStep.entries.size} · ${step.title}"),
        )
        return
    }
    val last = step.ordinal == TutorialStep.entries.lastIndex
    // On the island the card sits at the top (the build panel and toolbar are at the bottom);
    // elsewhere above the bottom bar on a phone (a tablet's rail leaves the bottom free).
    val top = vm.tab == Tab.ISLAND || vm.buildMode
    val bottom = if (isWideWindow()) Spacing.xl else 96.dp
    val onCard = MaterialTheme.colorScheme.onPrimaryContainer
    Box(
        Modifier.fillMaxSize().safeDrawingPadding()
            .padding(start = Spacing.lg, end = Spacing.lg, top = if (top) Spacing.sm else 0.dp, bottom = if (top) 0.dp else bottom),
        contentAlignment = if (top) Alignment.TopCenter else Alignment.BottomCenter,
    ) {
        if (vm.tutorialCollapsed) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(50),
                shadowElevation = 4.dp,
                modifier = Modifier.clickable { vm.tutorialCollapsed = false }.testTag("tutorial-collapsed"),
            ) {
                Row(Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                    PixelArt(Guide.art, Modifier.size(28.dp))
                    Spacer(Modifier.width(Spacing.sm))
                    Text(tr("${Guide.name}：${step.title}", "${Guide.name}: ${step.title}"), style = MaterialTheme.typography.labelLarge, color = onCard)
                    Spacer(Modifier.width(Spacing.sm))
                    Text(tr("展開", "Open"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
            }
            return@Box
        }
        AppCard(Modifier.widthIn(max = Adaptive.ReadableMax).fillMaxWidth().testTag("tutorial"), color = MaterialTheme.colorScheme.primaryContainer) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PixelArt(Guide.art, Modifier.size(40.dp))
                Spacer(Modifier.width(Spacing.sm))
                Column(Modifier.weight(1f)) {
                    Text(
                        tr("新手教學 ${step.number} / ${TutorialStep.entries.size}", "Tutorial ${step.number} / ${TutorialStep.entries.size}"),
                        style = MaterialTheme.typography.labelMedium,
                        color = onCard,
                    )
                    Text(
                        step.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = onCard,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                if (step.goal != null) {
                    TextButton(onClick = { vm.tutorialCollapsed = true }, modifier = Modifier.heightIn(min = TouchTarget).testTag("tutorial-collapse")) {
                        Text(tr("收起", "Hide"), color = onCard)
                    }
                }
            }
            Text(step.text, style = MaterialTheme.typography.bodyMedium, color = onCard)
            if (step == TutorialStep.FOCUS) PracticeFocus(vm)
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                if (!last) {
                    TextButton(onClick = vm::finishTutorial, modifier = Modifier.heightIn(min = TouchTarget).testTag("tutorial-skip")) {
                        Text(tr("跳過教學", "Skip tutorial"), color = onCard)
                    }
                }
                Box(Modifier.weight(1f))
                when {
                    step.goal == null -> Button(
                        onClick = vm::nextTutorialStep,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.heightIn(min = TouchTarget).testTag("tutorial-next"),
                    ) { Text(if (last) tr("開始玩", "Let’s play") else tr("下一步", "Next")) }
                    step != TutorialStep.FOCUS || vm.tab != Tab.FOCUS -> FilledTonalButton(
                        onClick = vm::tutorialGo,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.heightIn(min = TouchTarget).testTag("tutorial-go"),
                    ) { Text(tr("帶我去", "Show me")) }
                }
            }
            if (step.goal != null && step != TutorialStep.FOCUS) {
                HelpText(tr("做完會自動進到下一步", "It moves on by itself once you’ve done it"), color = onCard)
            }
        }
    }
}

/** Step 3's button: a 5-minute session settled at once, said plainly so nobody waits. */
@Composable
private fun PracticeFocus(vm: GameViewModel) {
    val onCard = MaterialTheme.colorScheme.onPrimaryContainer
    if (vm.tutorialPracticeUsed) {
        HelpText(tr("這次教學已經練習過了，按「下一步」繼續。", "You’ve already practised in this tutorial. Tap “Next” to go on."), color = onCard)
        Button(
            onClick = vm::nextTutorialStep,
            modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("tutorial-next"),
        ) { Text(tr("下一步", "Next")) }
        return
    }
    Surface(color = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f), shape = MaterialTheme.shapes.small) {
        Text(
            tr(
                "⚠ 這是教學示範：不會真的要你等 ${TutorialRules.PRACTICE_MINUTES} 分鐘。按下去就直接跳過這 ${TutorialRules.PRACTICE_MINUTES} 分鐘、馬上結算，獎勵照正常給。之後的專注就要真的放下手機囉。",
                "⚠ This is a demo: you won’t really wait ${TutorialRules.PRACTICE_MINUTES} minutes. Tapping it skips the ${TutorialRules.PRACTICE_MINUTES} minutes and settles right away, with the normal rewards. Real sessions after this mean really putting the phone down.",
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(Spacing.sm).testTag("tutorial-practice-note"),
        )
    }
    Button(
        onClick = { vm.tutorialPracticeFocus() },
        shapes = ButtonDefaults.shapes(),
        modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("tutorial-practice"),
    ) { Text(tr("練習專注 ${TutorialRules.PRACTICE_MINUTES} 分鐘（立刻完成）", "Practise ${TutorialRules.PRACTICE_MINUTES} minutes (done instantly)")) }
    HelpText(tr("也可以直接在專注頁開始一場真的專注，完成後一樣會進到下一步。", "Or start a real session on the focus page; finishing it moves on too."), color = onCard)
}

/**
 * What the tour points at now (0.80.9), worked out from where the player is, so a wrong turn
 * just changes the arrow: one tap at a time towards the step's goal. Null on talking steps and
 * where the step's own card does the job (the practice focus).
 */
fun GameViewModel.coach(): Coach? {
    val step = tutorialStep ?: return null
    val onIsland = tab == Tab.ISLAND
    fun home(): Coach? = when {
        !onIsland -> Coach("tab-ISLAND", tr("先回到「島嶼」", "Go back to “Island”"))
        neighborIndex != null -> Coach("neighbor-home", tr("先回到自己的島", "Go back to your own island"))
        else -> null
    }
    return when (step) {
        TutorialStep.BUY -> when {
            detailBuilding == BuildingType.PALM -> Coach("buy-building", tr("按「購買」，買到的會放進背包", "Tap “Buy”; it goes into your bag"), inSheet = true)
            detailBuilding != null -> null
            tab != Tab.SHOP -> Coach("tab-SHOP", tr("點下面的「商店」", "Tap “Shop” below"))
            shopSection != ShopSection.BUILDINGS -> Coach("shop-tab-BUILDINGS", tr("切到「建築」", "Switch to “Buildings”"))
            else -> Coach("shop-PALM", tr("點「椰子樹」（20 金幣）", "Tap the Coconut Palm (20 coins)"))
        }
        TutorialStep.PLACE -> home() ?: when {
            expandMode -> Coach("build-done", tr("先按「完成」", "Tap “Done” first"))
            !buildMode -> Coach("btn-build", tr("點「建造」", "Tap “Build”"))
            buildTool != BuildTool.PLACE -> Coach("tool-PLACE", tr("選「放置」", "Pick “Place”"))
            !(selectedFromBag && selectedType == BuildingType.PALM) -> Coach("palette-PALM", tr("選背包裡的椰子樹", "Pick the palm from your bag"))
            else -> Coach("tile", tr("點這塊空地，把椰子樹種下去", "Tap this free tile to plant the palm"))
        }
        TutorialStep.FOCUS -> if (tab == Tab.FOCUS) null else home() ?: when {
            buildMode || expandMode -> Coach("build-done", tr("先按「完成」", "Tap “Done” first"))
            else -> Coach("btn-focus", tr("點「專注」", "Tap “Focus”"))
        }
        TutorialStep.NEIGHBOR -> when {
            !onIsland -> Coach("tab-ISLAND", tr("先回到「島嶼」", "Go back to “Island”"))
            neighborIndex != null -> null
            buildMode || expandMode -> Coach("build-done", tr("先按「完成」", "Tap “Done” first"))
            else -> Coach("neighbor-handle", tr("點左邊的「鄰居」，到隔壁看看", "Tap “Next door” on the left"))
        }
        else -> null
    }
}

/** A free tile for [type] near the middle of [owned] land, for the tour to point at. */
internal fun freeTileFor(
    type: BuildingType,
    owned: Set<com.islandsurvival.app.domain.Tile>,
    buildings: List<com.islandsurvival.app.domain.PlacedBuilding>,
    damaged: Set<com.islandsurvival.app.domain.Tile>,
): com.islandsurvival.app.domain.Tile? {
    if (owned.isEmpty()) return null
    val cx = owned.map { it.x }.average()
    val cy = owned.map { it.y }.average()
    return owned
        .sortedWith(compareBy({ (it.x - cx) * (it.x - cx) + (it.y - cy) * (it.y - cy) }, { it.x }, { it.y }))
        .firstOrNull {
            com.islandsurvival.app.domain.IslandRules.checkPlaceCollected(type, it.x, it.y, buildings, damaged, owned = 1, land = owned) ==
                com.islandsurvival.app.domain.PlaceCheck.OK
        }
}
