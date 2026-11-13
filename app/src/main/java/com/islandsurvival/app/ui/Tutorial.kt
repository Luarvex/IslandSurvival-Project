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
import com.islandsurvival.app.domain.EventReward
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.height
import androidx.compose.ui.draw.clip

/** What the player has to do for a step to move on by itself. */
enum class TutorialGoal { BOUGHT, PLACED, FOCUSED, SPUN, EVENT_PLAYED, FISHED, VISITED }

object TutorialRules {
    /**
     * The practice focus "lasts" this long, but is skipped and settled at once (the card says
     * so): it shows the whole loop without asking a new player to wait.
     */
    const val PRACTICE_MINUTES = 5
}

/**
 * 0.81.5: the tour is told by 露米 in four short chapters, each done hands-on and closed with a
 * gift ([reward], once per save: replaying the tour shows it as already received).
 */
enum class TutorialChapter(private val titleText: Txt, val reward: EventReward) {
    ISLAND(Txt("島醒了", "The island wakes"), EventReward(coins = 80)),
    DAILY(Txt("每天的小驚喜", "Little daily surprises"), EventReward(diamonds = 3)),
    SEA(Txt("海邊時光", "By the sea"), EventReward(coins = 50)),
    FRIENDS(Txt("鄰居和朋友", "Neighbours and friends"), EventReward(diamonds = 5, flags = 1)),
    ;

    val title: String get() = titleText.toString()

    /** 1..4. */
    val number: Int get() = ordinal + 1

    val steps: List<TutorialStep> get() = TutorialStep.entries.filter { it.chapter == this }
}

/**
 * One stop of the tour. [goal] steps move on when it is done; the others with 下一步. [tab] is
 * where the step happens.
 */
enum class TutorialStep(val chapter: TutorialChapter, val tab: Tab, val goal: TutorialGoal?, private val titleText: Txt, private val textText: Txt) {
    // ---- 第 1 章　島醒了
    WELCOME(
        TutorialChapter.ISLAND, Tab.ISLAND, null,
        Txt("我是露米，燈塔守護者", "I’m Lumi, the lighthouse keeper"),
        Txt(
            "嗨，島主！這座島原本只是一片小沙洲，要靠你的專注才會長大。我會陪你走四個小章節：蓋出第一樣東西、每天的小驚喜、海邊釣魚、認識鄰居和朋友。每完成一章都有禮物喔！",
            "Hi there! This island was just a sandbar; it grows on your focus. I’ll walk you through four short chapters: your first building, little daily surprises, fishing, and the neighbours and friends. There’s a gift at the end of each!",
        ),
    ),
    BUY(
        TutorialChapter.ISLAND, Tab.SHOP, TutorialGoal.BOUGHT,
        Txt("買第一個建築", "Buy your first building"),
        Txt("島上什麼都還沒有。先到商店買一棵「椰子樹」（20 金幣），買到的建築會先放進背包。", "Nothing grows here yet. Buy a Coconut Palm (20 coins) in the shop; what you buy goes into your bag first."),
    ),
    PLACE(
        TutorialChapter.ISLAND, Tab.ISLAND, TutorialGoal.PLACED,
        Txt("種到島上", "Plant it on the island"),
        Txt("在建造模式選背包裡的椰子樹，再點一塊空地。", "In build mode, pick the palm from your bag, then tap an empty tile."),
    ),
    FOCUS(
        TutorialChapter.ISLAND, Tab.FOCUS, TutorialGoal.FOCUSED,
        Txt("練習一次專注", "Practise a focus session"),
        Txt(
            "這座島吃的是你的專注：選好時間和要封印的 App，放下手機，時間到再回來領獎。這次先用 5 分鐘練習。",
            "This island feeds on your focus: pick a length and the apps to seal, put the phone down and come back for the reward. Let’s practise with 5 minutes.",
        ),
    ),
    FED(
        TutorialChapter.ISLAND, Tab.ISLAND, null,
        Txt("島吃飽了", "The island is fed"),
        Txt(
            "專注讓你拿到經驗和金幣，島也吃飽了（看頂欄的飽足度）。太久沒專注，島會餓、扣 HP；HP 歸零會起大火，所以每天都來餵餵它吧。",
            "Focus gave you XP and coins, and fed the island (see fullness at the top). Go too long without focus and it gets hungry and loses HP; at 0 a fire breaks out, so come and feed it every day.",
        ),
    ),

    // ---- 第 2 章　每天的小驚喜
    WHEEL(
        TutorialChapter.DAILY, Tab.ISLAND, TutorialGoal.SPUN,
        Txt("每日幸運轉盤", "The daily lucky wheel"),
        Txt("每天第一次打開孤島求生，都能免費轉一次轉盤：金幣、鑽石、開拓旗和你等級開放的道具。來轉轉看！", "The first time you open the island each day, you get a free spin: coins, diamonds, flags and items your level has opened. Give it a spin!"),
    ),
    QUESTS(
        TutorialChapter.DAILY, Tab.TODAY, null,
        Txt("每天的任務", "Daily quests"),
        Txt(
            "「任務」頁有今日目標、寶箱和每天 3 個任務，做完能拿開拓旗擴大島嶼；新手任務全部完成還有大禮包。",
            "The Quests page has today’s goal, a chest and 3 quests a day; quests give flags to grow the island. Finish the starter quests for a big gift.",
        ),
    ),
    EVENT(
        TutorialChapter.DAILY, Tab.ISLAND, TutorialGoal.EVENT_PLAYED,
        Txt("今日事件", "Island events"),
        Txt(
            "島上每天會隨機發生 3～5 件小事件，出現時左上角會有「今日事件」。點開玩一場小遊戲，表現越好獎勵越多；下一件出現時上一件就沒了，別錯過！",
            "3–5 little events turn up on the island each day; “Today on the island” appears at the top left. Open it and play a quick game: the better you do, the more you get. When the next one turns up, the last one is gone!",
        ),
    ),

    // ---- 第 3 章　海邊時光
    FISH(
        TutorialChapter.SEA, Tab.ISLAND, TutorialGoal.FISHED,
        Txt("去海邊釣魚", "Go fishing"),
        Txt(
            "專注累了就來釣魚！這次是練習，不會用掉今天的次數。拋竿後等浮標沉下去就收竿，再連點收線；魚甩頭（按鈕變橘色）時準備停手，掙扎（變紅色）時別點。",
            "Tired of focusing? Go fishing! This one is practice and doesn’t use today’s casts. Cast, strike when the float goes under, then tap to reel in; when it shakes its head (orange) get ready, while it fights (red) stop.",
        ),
    ),

    // ---- 第 4 章　鄰居和朋友
    NEIGHBOR(
        TutorialChapter.FRIENDS, Tab.ISLAND, TutorialGoal.VISITED,
        Txt("去鄰居家", "Visit the neighbours"),
        Txt(
            "點島嶼頁左邊的「鄰居」到隔壁的島，看完再回家。還沒有摯友時，隔壁住著汐川；在鄰居島上可以幫忙蓋建築、在留言板寫字。",
            "Tap “Next door” on the left of the island page, look round, then come home. Until you have a best friend, Shio lives next door; on a neighbour’s island you can help build and write on the board.",
        ),
    ),
    FRIENDS_PAGE(
        TutorialChapter.FRIENDS, Tab.SETTINGS, null,
        Txt("好友與摯友", "Friends and best friends"),
        Txt(
            "在「我的 → 好友」加好友、互相送禮。互設「摯友」後對方會住到你隔壁（有好幾位時可以選要去誰家）；友誼等級越高，你們兩個都會拿到永久加成：專注金幣、經驗和釣魚次數。",
            "Add friends and send each other gifts in Me → Friends. Make each other best friends and they move in next door (with several, pick whose island to visit). The higher your friendship level, the bigger the lasting boost for both of you: focus coins, XP and fishing casts.",
        ),
    ),
    DONE(
        TutorialChapter.FRIENDS, Tab.ISLAND, null,
        Txt("接下來交給你了", "Over to you"),
        Txt(
            "四章都走完了！專注讓島長大；每天回來轉轉盤、做任務、玩事件，累了去釣魚，有空找朋友。想再聽我說一次，到「我的 → 我的島」重看教學就好。",
            "That’s all four chapters! Focus grows the island; come back each day for the wheel, quests and events, fish when you’re tired and visit friends. To hear it again, replay the tutorial from Me → My island.",
        ),
    ),
    ;

    val title: String get() = titleText.toString()
    val text: String get() = textText.toString()

    /** This step's place in the tour, from 1. */
    val number: Int get() = ordinal + 1

    /** This step's place in its chapter, from 1. */
    val numberInChapter: Int get() = chapter.steps.indexOf(this) + 1
}

/** A chapter just finished: its gift ([paid] false when it was received in an earlier run). */
data class TutorialChapterDone(val chapter: TutorialChapter, val paid: Boolean)

/** The tour card while [GameViewModel.tutorialStep] is set: 露米 says what to do, with 帶我去 and 跳過教學. */
@Composable
fun TutorialOverlay(vm: GameViewModel) {
    val step = vm.tutorialStep
    val celebrating = vm.tutorialChapterDone != null
    val coach = if (step != null && !celebrating) vm.coach() else null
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
    vm.tutorialChapterDone?.let { ChapterDoneDialog(vm, it); return }
    // Point at the one thing to tap; the card stays for talking steps and as the fallback.
    if (coach != null && coach.inSheet) return // the sheet shows the ring and the hint
    if (coach != null && target != null) {
        CoachOverlay(
            coach, target, onSkip = vm::finishTutorial,
            title = tr("第 ${step.chapter.number} 章・${step.chapter.title}｜${step.title}", "Chapter ${step.chapter.number} · ${step.chapter.title} | ${step.title}"),
        )
        return
    }
    val blocked = vm.tutorialBlockedNote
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
            // The chapter and how far along it is.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    tr("第 ${step.chapter.number} 章・${step.chapter.title}", "Chapter ${step.chapter.number} · ${step.chapter.title}"),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f).testTag("tutorial-chapter-label"),
                )
                if (step.goal != null) {
                    TextButton(onClick = { vm.tutorialCollapsed = true }, modifier = Modifier.heightIn(min = TouchTarget).testTag("tutorial-collapse")) {
                        Text(tr("收起", "Hide"), color = onCard)
                    }
                }
            }
            ChapterProgress(step)
            // 露米, and what she says.
            Row(verticalAlignment = Alignment.Top) {
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)) {
                    PixelArt(Guide.art, Modifier.padding(Spacing.xs).size(44.dp))
                }
                Spacer(Modifier.width(Spacing.sm))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(
                        step.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = onCard,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    Text(step.text, style = MaterialTheme.typography.bodyMedium, color = onCard)
                }
            }
            if (blocked != null) {
                Surface(color = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f), shape = MaterialTheme.shapes.small) {
                    Text(blocked, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(Spacing.sm).testTag("tutorial-blocked"))
                }
            }
            if (step == TutorialStep.FOCUS && blocked == null) PracticeFocus(vm)
            val last = step == TutorialStep.entries.last()
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                if (!last) {
                    TextButton(onClick = vm::finishTutorial, modifier = Modifier.heightIn(min = TouchTarget).testTag("tutorial-skip")) {
                        Text(tr("跳過教學", "Skip tutorial"), color = onCard)
                    }
                }
                Box(Modifier.weight(1f))
                when {
                    step.goal == null || blocked != null -> Button(
                        onClick = vm::nextTutorialStep,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.heightIn(min = TouchTarget).testTag("tutorial-next"),
                    ) { Text(if (last) tr("完成教學", "Finish") else tr("下一步", "Next")) }
                    step != TutorialStep.FOCUS || vm.tab != Tab.FOCUS -> FilledTonalButton(
                        onClick = vm::tutorialGo,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.heightIn(min = TouchTarget).testTag("tutorial-go"),
                    ) { Text(if (step == TutorialStep.WHEEL) tr("轉轉看", "Spin it") else tr("帶我去", "Show me")) }
                }
            }
            if (step.goal != null && step != TutorialStep.FOCUS && blocked == null) {
                HelpText(tr("做完會自動進到下一步", "It moves on by itself once you’ve done it"), color = onCard)
            }
        }
    }
}

/** Four segments, one a chapter (done, this one, to come), and this chapter's steps as dots. */
@Composable
private fun ChapterProgress(step: TutorialStep) {
    val on = MaterialTheme.colorScheme.primary
    val off = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.18f)
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        TutorialChapter.entries.forEach { c ->
            Box(
                Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(
                    when {
                        c.ordinal < step.chapter.ordinal -> on
                        c == step.chapter -> on.copy(alpha = 0.45f)
                        else -> off
                    },
                ),
            )
        }
        Spacer(Modifier.width(Spacing.sm))
        Text(
            "${step.numberInChapter}/${step.chapter.steps.size}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.testTag("tutorial-step-count"),
        )
    }
}

/** A chapter is done: 露米 hands over its gift and says what's next. */
@Composable
private fun ChapterDoneDialog(vm: GameViewModel, done: TutorialChapterDone) {
    val c = done.chapter
    val next = TutorialChapter.entries.getOrNull(c.ordinal + 1)
    androidx.compose.ui.window.Dialog(
        onDismissRequest = vm::closeChapterDone,
        properties = androidx.compose.ui.window.DialogProperties(dismissOnClickOutside = false),
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.widthIn(max = 420.dp).testTag("tutorial-chapter").buttonSounds(),
        ) {
            Column(
                Modifier.padding(Spacing.lg),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                PixelArt(Guide.art, Modifier.size(64.dp))
                Text(
                    tr("第 ${c.number} 章完成！", "Chapter ${c.number} done!"),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(c.title, style = MaterialTheme.typography.headlineSmall, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                // The four chapters, this one and the ones before ticked.
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    TutorialChapter.entries.forEach { e ->
                        val ticked = e.ordinal <= c.ordinal
                        Surface(
                            shape = androidx.compose.foundation.shape.CircleShape,
                            color = if (ticked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                            modifier = Modifier.size(32.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    if (ticked) "✓" else "${e.number}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (ticked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                Text(
                    if (done.paid) tr("${Guide.name}送你：${c.reward.label()}", "${Guide.name} gives you: ${c.reward.label()}")
                    else tr("這一章的禮物之前已經領過了", "You already got this chapter’s gift before"),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (done.paid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.testTag("tutorial-chapter-reward"),
                )
                if (next != null) {
                    HelpText(tr("下一章：${next.title}", "Next: ${next.title}"))
                }
                Button(
                    onClick = vm::closeChapterDone,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("tutorial-chapter-next"),
                ) { Text(if (next != null) tr("繼續", "Continue") else tr("開始玩", "Let’s play")) }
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
        // 0.81.5: the wheel opens from the card (轉轉看); the event and the fishing are pointed at.
        TutorialStep.WHEEL -> if (wheel != null) null else home()
        TutorialStep.EVENT -> when {
            islandEventOpen -> null
            else -> home() ?: when {
                buildMode || expandMode -> Coach("build-done", tr("先按「完成」", "Tap “Done” first"))
                eventSlot != null -> Coach("island-event-chip", tr("點「今日事件」，玩一場小遊戲", "Tap “Today on the island” and play"))
                else -> null
            }
        }
        TutorialStep.FISH -> when {
            fishing != null -> null
            else -> home() ?: when {
                buildMode || expandMode -> Coach("build-done", tr("先按「完成」", "Tap “Done” first"))
                else -> Coach("btn-fish", tr("點「釣魚」，來練習一竿", "Tap “Fish” for a practice cast"))
            }
        }
        TutorialStep.NEIGHBOR -> when {
            !onIsland -> Coach("tab-ISLAND", tr("先回到「島嶼」", "Go back to “Island”"))
            neighborIndex != null -> Coach("neighbor-home", tr("這是鄰居的島！看完了點這裡回家", "This is next door! Tap here to go home when you’re done"))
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
