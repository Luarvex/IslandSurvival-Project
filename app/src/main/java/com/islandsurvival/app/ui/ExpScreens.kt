package com.islandsurvival.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.islandsurvival.app.domain.Exp
import com.islandsurvival.app.domain.ExpDebrief
import com.islandsurvival.app.domain.ExpPhase
import com.islandsurvival.app.domain.ExpSurveyKind
import com.islandsurvival.app.domain.ExpText
import com.islandsurvival.app.domain.ExpUi
import com.islandsurvival.app.domain.FocusStatus
import com.islandsurvival.app.domain.Territory
import com.islandsurvival.app.domain.tr

/**
 * The research build's whole app ([com.islandsurvival.app.domain.Exp]): the code, the
 * permissions, then the timer. Groups B and C also get the island, its shop and the quests; nothing else of the
 * game (friends, teams, events, passes, purchases, ads) is reachable from here.
 */
@Composable
fun ExpRoot(vm: GameViewModel, toast: @Composable () -> Unit) {
    val exp = vm.exp
    val active = vm.active
    val route = vm.route
    Box(Modifier.fillMaxSize()) {
        when {
            active != null -> Page { RunningScreen(vm, active) }
            route is Route.Result -> Page { ExpResult(vm, route.sessionId) }
            vm.expPicking -> Page { ExpPick(vm) }
            exp.phase == ExpPhase.NOT_JOINED || vm.expChangingCode -> Page { ExpJoin(vm) }
            exp.state.debrief != null -> Page { ExpTold(vm, exp.state.debrief!!, preview = false) }
            exp.phase == ExpPhase.WITHDRAWN -> Page { ExpNotice("exp-withdrawn", tr("你已經退出實驗", "You’ve left the study"), tr("之後不會再記錄你的專注。可以移除這個版本，改回正式版。", "Nothing more is recorded. You can remove this version and go back to the normal app."), vm) }
            vm.expPreview != null -> Page { ExpSurveyScreen(vm, vm.expPreview!!, preview = true) }
            exp.survey != null -> Page { ExpSurveyScreen(vm, exp.survey!!, preview = false) }
            vm.expPreviewTold != null -> Page {
                val gems = exp.vault?.minutes?.values?.sumOf { it.coerceAtMost(Exp.VAULT_MINUTES) * Exp.VAULT_RATE } ?: 0
                ExpTold(vm, ExpDebrief(exp.ui, gems = gems, tickets = ExpDebrief.tickets(gems), drawn = true, won = vm.expPreviewTold == true), preview = true)
            }
            vm.expPreviewEnd -> Page { ExpEnded(vm, preview = true) }
            exp.phase == ExpPhase.ENDED -> Page { ExpEnded(vm, preview = false) }
            !vm.onboarded -> Page { OnboardingScreen(vm) }
            route is Route.AppPicker -> Page { AppPickerScreen(vm) }
            else -> ExpTabs(vm)
        }
        if (exp.ui.game && active == null) vm.levelUp?.let { LevelUpOverlay(it, onDismiss = vm::dismissLevelUp) }
        toast()
    }
}

@Composable
private fun Page(content: @Composable () -> Unit) {
    Box(Modifier.safeDrawingPadding()) { ReadableWidth { content() } }
}

/** The bottom bar: the plain timer has 專注 and 紀錄 only. */
internal fun expTabs(ui: ExpUi): List<Tab> =
    if (ui.game) listOf(Tab.ISLAND, Tab.TODAY, Tab.FOCUS, Tab.SHOP, Tab.SETTINGS) else listOf(Tab.FOCUS, Tab.SETTINGS)

@Composable
private fun ExpTabs(vm: GameViewModel) {
    val ui = vm.exp.ui
    val tabs = expTabs(ui)
    if (vm.exp.introDue) vm.exp.vault?.let { ExpVaultIntro(it, vm.exp::introSeen) }
    // With the app open at midnight, the day (and maybe the group) changes there and then.
    LaunchedEffect(Unit) {
        while (true) {
            val now = System.currentTimeMillis()
            kotlinx.coroutines.delay(Exp.dayStart(Exp.day(now) + 1) - now + 1_000)
            vm.exp.touch()
        }
    }
    val tab = vm.tab.takeIf { it in tabs } ?: Tab.FOCUS
    BackHandler(enabled = tab != tabs.first() || vm.buildMode || vm.detailBuilding != null) {
        when {
            vm.detailBuilding != null -> vm.detailBuilding = null
            vm.buildMode -> vm.exitBuildMode()
            else -> vm.selectTab(tabs.first())
        }
    }
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            ShortNavigationBar(Modifier.testTag("tab-bar")) {
                tabs.forEach { t ->
                    ShortNavigationBarItem(
                        selected = tab == t,
                        onClick = { vm.selectTab(t) },
                        icon = { GlyphIcon(t.glyph, contentDescription = null, size = IconSize.lg) },
                        label = { Text(if (t == Tab.SETTINGS) tr("紀錄", "Records") else t.label) },
                        modifier = Modifier.testTag("tab-${t.name.lowercase()}"),
                    )
                }
            }
        },
    ) { padding ->
        if (tab == Tab.ISLAND) {
            val dir = androidx.compose.ui.platform.LocalLayoutDirection.current
            IslandTab(
                vm,
                Modifier.padding(start = padding.calculateLeftPadding(dir), end = padding.calculateRightPadding(dir), bottom = padding.calculateBottomPadding()),
                statusBar = padding.calculateTopPadding(),
            )
        } else {
            Box(Modifier.padding(padding)) {
                when (tab) {
                    Tab.TODAY -> ReadableWidth { ExpQuests(vm) }
                    Tab.SHOP -> ShopTab(vm)
                    Tab.SETTINGS -> ReadableWidth { ExpRecords(vm) }
                    else -> ReadableWidth { FocusTab(vm) }
                }
            }
        }
    }
}

@Composable
private fun Centered(tag: String, title: String, body: String, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.xl).testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.lg, Alignment.CenterVertically),
    ) {
        GlyphIcon(Glyph.HOURGLASS, contentDescription = null, size = 56.dp, tint = MaterialTheme.colorScheme.primary)
        Text(title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
        Text(body, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        content()
    }
}

@Composable
private fun ExpJoin(vm: GameViewModel) {
    var code by rememberSaveable { mutableStateOf("") }
    Centered(
        "exp-join", tr("輸入參加代碼", "Enter your code"),
        tr("請先繳回同意書，再輸入你收到的 6 位數代碼。一組代碼只能用在一支手機，加入後請不要移除 App。", "Hand in the consent form first, then enter the 6-digit code you were given. Each code works on one phone; please don’t uninstall the app after joining."),
    ) {
        OutlinedTextField(
            value = code, onValueChange = { v -> code = v.filter { it in '0'..'9' }.take(6) }, singleLine = true,
            label = { Text(tr("6 位數代碼", "6-digit code")) },
            textStyle = MaterialTheme.typography.headlineSmall.copy(textAlign = TextAlign.Center, fontFamily = FontFamily.Monospace),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            isError = vm.expError != null,
            supportingText = vm.expError?.let { e -> { Text(e) } },
            modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth().testTag("exp-code"),
        )
        Button(
            onClick = { vm.expJoin(code) }, enabled = code.length == 6 && !vm.expBusy,
            modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth().heightIn(min = 56.dp).testTag("exp-join-go"),
        ) { Text(tr("加入實驗", "Join the study"), style = MaterialTheme.typography.titleMedium) }
        if (vm.expChangingCode) TextButton(onClick = { vm.expChangingCode = false }) { Text(tr("取消", "Cancel")) }
    }
}

/** After [com.islandsurvival.app.domain.Exp.FREE_CODE]: which group to look at. */
@Composable
private fun ExpPick(vm: GameViewModel) {
    BackHandler { vm.expPickCancel() }
    Centered(
        "exp-pick", tr("選擇要體驗的組別", "Choose a group to try"),
        tr("只在這支手機上體驗，紀錄不會上傳，也不算進實驗。", "Only on this phone: nothing is uploaded or counted in the study."),
    ) {
        listOf(
            ExpUi.A to tr("A 組・純計時", "A · Timer only"),
            ExpUi.B to tr("B 組・每天加鑽石", "B · Diamonds added daily"),
            ExpUi.C to tr("C 組・每天扣鑽石", "C · Diamonds taken daily"),
        ).forEach { (g, name) ->
            FilledTonalButton(
                onClick = { vm.expTry(g) },
                modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth().heightIn(min = 56.dp).testTag("exp-pick-${g.name}"),
            ) { Text(name, style = MaterialTheme.typography.titleMedium) }
        }
        TextButton(onClick = vm::expPickCancel, modifier = Modifier.heightIn(min = TouchTarget).testTag("exp-pick-cancel")) { Text(tr("回到輸入代碼", "Back to the code")) }
    }
}

/** After the last questionnaire: the thank-you code, once everything has been uploaded. */
@Composable
private fun ExpEnded(vm: GameViewModel, preview: Boolean) {
    val exp = vm.exp
    val context = LocalContext.current
    if (preview) BackHandler { vm.expPreviewEnd = false }
    Centered("exp-ended", tr("實驗結束了，謝謝你！", "The study is over. Thank you!"), tr("你的問卷和專注紀錄幫了我們很大的忙。", "Your answers and sessions help us a lot.")) {
        val done = preview || (exp.waiting == 0 && !exp.surveyWaiting)
        if (done) AppCard {
            Text(tr("全部完成", "All done"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("exp-all-done"))
            Text(tr("問卷和專注紀錄都收到了，不用再做其他事。", "We have your answers and sessions. There’s nothing else to do."), style = MaterialTheme.typography.bodyMedium)
        }
        val gift = exp.state.gift // none unless the admin site sets a code
        if (gift != null && exp.waiting == 0) AppCard {
            Text(tr("送你一組禮包碼", "A gift code for you"), style = MaterialTheme.typography.titleMedium)
            Text(gift, style = MaterialTheme.typography.headlineSmall, fontFamily = FontFamily.Monospace, modifier = Modifier.testTag("exp-gift"))
            Text(tr("回到正式版後，到「商店」右上角的「禮包碼」輸入，就能領取獎勵。每個帳號可以領一次。", "Back in the normal app, enter it in Shop → Gift code (top right) for your reward. Once per account."), style = MaterialTheme.typography.bodyMedium)
            FilledTonalButton(
                onClick = {
                    context.getSystemService(android.content.ClipboardManager::class.java).setPrimaryClip(android.content.ClipData.newPlainText("code", gift))
                    vm.message = tr("已複製禮包碼", "Gift code copied")
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("exp-gift-copy"),
            ) { Text(tr("複製禮包碼", "Copy the code")) }
            HelpText(tr("改回正式版後就看不到這一頁，請先截圖。", "This page is gone once you change back, so take a screenshot first."))
        }
        exp.vault?.let { v ->
            Text(tr("你的寶庫最後有 ${"%,d".format(java.util.Locale.ROOT, v.diamonds)} 鑽石", "Your vault ended with ${"%,d".format(java.util.Locale.ROOT, v.diamonds)} diamonds"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("exp-vault-end"))
            HelpText(tr("鑽石的用處，等所有人都結束後會告訴你。", "You’ll hear what the diamonds are for once everyone has finished."))
        }
        if (preview) TextButton(onClick = { vm.expPreviewEnd = false }, modifier = Modifier.heightIn(min = TouchTarget).testTag("exp-ended-close")) { Text(tr("關閉預覽", "Close the preview")) }
        else {
            Text(tr("參加者編號 ${exp.state.no}", "Participant no. ${exp.state.no}"), style = MaterialTheme.typography.titleMedium)
            HelpText(tr("還有人正在進行實驗，請先不要跟他們討論 App 的內容。等所有人都結束後，我們會說明完整的實驗目的。", "Others are still taking part, so please don’t talk about the app with them yet. We’ll explain the whole study once everyone has finished."))
            exp.state.revealMs?.takeIf { it > System.currentTimeMillis() }?.let { at ->
                HelpText(tr("最晚 ${formatDate(at)} 會在這裡公布，到時候打開 App 就能看到，請先不要移除 App。", "It will be here by ${formatDate(at)}. Please keep the app until then."), Modifier.testTag("exp-told-when"))
            }
            if (!done) ExpUploadLine(vm)
        }
    }
}

/** The whole study explained, once everyone has finished; whoever won a prize reads that first. */
@Composable
private fun ExpTold(vm: GameViewModel, d: ExpDebrief, preview: Boolean) {
    val three = 'C' in d.groups
    if (preview) BackHandler { vm.expPreviewTold = null }
    LaunchedEffect(Unit) { if (!preview) vm.expSync() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.lg).testTag("exp-told"), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Text(tr("實驗結束了，謝謝你！", "The study is over. Thank you!"), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = Spacing.md).semantics { heading() })
        Text(tr("這是完整的實驗說明。", "Here is what it was all about."), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (preview) HelpText(tr("這是預覽，中獎結果是假的。", "This is a preview; the draw isn’t real."))
        else Text(tr("參加者編號 ${vm.exp.state.no}", "Participant no. ${vm.exp.state.no}"), style = MaterialTheme.typography.titleMedium)
        if (d.won) AppCard(Modifier.testTag("exp-won"), color = MaterialTheme.colorScheme.tertiaryContainer) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                BadgeIcon(Badge.GIFT, contentDescription = null, size = 48.dp)
                Text(tr("恭喜，你抽中小禮物了！", "Congratulations, you won a small gift!"), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onTertiaryContainer)
            }
            Text(d.note ?: tr("這幾天我們會去找你發小禮物。", "We’ll come and give it to you in the next few days."), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onTertiaryContainer)
            HelpText(tr("領獎時請打開這個畫面，在那之前先不要移除 App。", "Please keep the app and show this page when you get it."), color = MaterialTheme.colorScheme.onTertiaryContainer)
        }
        AppCard {
            SectionTitle(tr("我們想知道什麼", "What we wanted to know"))
            Text(tr("有鑽石、島嶼和任務的 App，會不會比單純的計時器更讓人想專注？", "Does an app with diamonds, an island and quests make people focus more than a plain timer?"), style = MaterialTheme.typography.bodyLarge)
            if (three) Text(tr("同樣的規則，說成「得到」或「失去」，專注的時間會不會不一樣？", "Does the same rule work differently when it is told as gaining or as losing?"), style = MaterialTheme.typography.bodyLarge)
        }
        AppCard {
            SectionTitle(if (three) tr("大家分成三組", "There were three groups") else tr("大家分成兩組", "There were two groups"))
            HelpText(tr("系統隨機分組，跟你的問卷答案沒有關係。第 1 週大家的畫面都一樣，第 8 天才開始不同。", "The system chose at random, whatever you answered. The first week looked the same for everyone; the groups began on day 8."))
            listOf(
                Triple(ExpUi.A, tr("純計時", "Timer only"), tr("只有計時器和紀錄。", "Only the timer and the records.")),
                Triple(ExpUi.B, tr("每天加鑽石", "Diamonds added daily"), tr("寶庫從 0 開始，每專注 1 分鐘多加 ${Exp.VAULT_RATE} 鑽石。", "The vault began at 0; each minute added ${Exp.VAULT_RATE} diamonds.")),
                Triple(ExpUi.C, tr("每天扣鑽石", "Diamonds taken daily"), tr("寶庫一開始就有 10,080 鑽石，每天扣 ${Exp.VAULT_DAY}，每專注 1 分鐘少扣 ${Exp.VAULT_RATE}。", "The vault began with 10,080 diamonds and lost ${Exp.VAULT_DAY} a day; each minute saved ${Exp.VAULT_RATE}.")),
            ).filter { it.first.name in d.groups }.forEach { (g, name, how) ->
                val mine = g == d.group
                Surface(
                    color = if (mine) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth().testTag("exp-told-${g.name}"),
                ) {
                    Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        Text(tr("${g.name} 組・$name", "${g.name} · $name") + if (mine) tr("（你在這一組）", " (your group)") else "", style = MaterialTheme.typography.titleMedium)
                        Text(how, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            if (three) Text(tr("B 組和 C 組只要專注一樣久，最後的鑽石就一樣多，差別只有說法。", "With the same minutes, B and C ended with the same diamonds. Only the wording differed."), style = MaterialTheme.typography.bodyMedium)
        }
        AppCard {
            SectionTitle(tr("為什麼沒有先說", "Why we didn’t say so before"))
            Text(
                if (d.drawn) tr("如果一開始就知道我們在比較什麼，或知道會抽獎，大家的做法可能會改變，結果就不準了。所以等到全部結束才說明。", "Knowing what we compared, or that there would be a draw, could have changed what people did. So we waited until everyone had finished.")
                else tr("如果一開始就知道我們在比較什麼，大家的做法可能會改變，結果就不準了。所以等到全部結束才說明。", "Knowing what we compared could have changed what people did. So we waited until everyone had finished."),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (d.drawn) AppCard(Modifier.testTag("exp-told-draw")) {
            SectionTitle(tr("鑽石的用處：抽獎券", "What the diamonds were for: tickets"))
            Text(tr("填完最後的問卷有 1 張，每 1,000 鑽石再加 1 張。A 組沒有鑽石，用一樣的公式從專注時間換算。各組抽出的人數一樣多或只差 1 個。", "The last questionnaire gave 1 ticket and every 1,000 diamonds 1 more. Group A had no diamonds, so its focus time was converted by the same rule. Each group got the same number of prizes, give or take one."), style = MaterialTheme.typography.bodyMedium)
            if (d.tickets > 0) {
                val gems = "%,d".format(java.util.Locale.ROOT, d.gems)
                Text(
                    if (d.group.game) tr("你有 $gems 鑽石，換成 ${d.tickets} 張抽獎券。", "You had $gems diamonds: ${d.tickets} tickets.")
                    else tr("你的專注時間等於 $gems 鑽石，換成 ${d.tickets} 張抽獎券。", "Your focus time equals $gems diamonds: ${d.tickets} tickets."),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            if (d.tickets > 0 && !d.won) Text(tr("這次沒有抽中，還是很謝謝你！", "You didn’t win this time, but thank you very much!"), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.testTag("exp-not-won"))
            if (d.tickets == 0) Text(tr("這次只從有填最後問卷的人裡面抽，所以你沒有抽獎券。", "Only people who sent the last questionnaire were in the draw, so you had no tickets."), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.testTag("exp-no-tickets"))
        } else if (d.group.game) AppCard(Modifier.testTag("exp-told-later")) {
            SectionTitle(tr("鑽石的用處", "What the diamonds are for"))
            Text(tr("我們還在準備，過幾天再打開 App 看看。", "We’re still getting it ready. Please look again in a few days."), style = MaterialTheme.typography.bodyMedium)
        }
        AppCard {
            SectionTitle(tr("你的資料", "Your data"))
            Text(tr("報告只會寫整組的結果，不會出現你的名字。如果看完說明後，不想讓我們使用你的資料，可以請實驗人員刪除，聯絡方式在同意書上。", "The report only gives results for whole groups, never your name. If you’d rather we didn’t use your data after reading this, ask the researchers to delete it; the contact is on the consent form."), style = MaterialTheme.typography.bodyMedium)
        }
        if (preview) TextButton(onClick = { vm.expPreviewTold = null }, modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("exp-told-close")) { Text(tr("關閉預覽", "Close the preview")) }
        else {
            if (!d.won) HelpText(if (d.drawn) tr("看完就可以移除這個版本，改回正式版。", "You can now remove this version and go back to the normal app.") else tr("請先不要移除 App，過幾天再打開看看，可能還有新消息。", "Please keep the app and look again in a few days; there may be more news."))
            if (vm.exp.waiting > 0 || vm.exp.surveyWaiting) ExpUploadLine(vm)
        }
    }
}

@Composable
private fun ExpNotice(tag: String, title: String, body: String, vm: GameViewModel) {
    Centered(tag, title, body) {
        Text(tr("參加者編號 ${vm.exp.state.no}", "Participant no. ${vm.exp.state.no}"), style = MaterialTheme.typography.titleMedium)
        ExpUploadLine(vm)
    }
}

/** Whether every session has reached the server, with a button to send the rest. */
@Composable
private fun ExpUploadLine(vm: GameViewModel) {
    val n = vm.exp.waiting
    if (n == 0 && vm.exp.surveyWaiting) {
        HelpText(tr("問卷還沒上傳，請連上網路", "The questionnaire isn’t uploaded yet; please connect to the internet"), Modifier.testTag("exp-not-uploaded"), color = MaterialTheme.colorScheme.error)
        OutlinedButton(onClick = vm::expSync, enabled = !vm.expBusy, modifier = Modifier.heightIn(min = TouchTarget)) { Text(tr("現在上傳", "Upload now")) }
    } else if (n == 0) {
        HelpText(tr("紀錄都已上傳", "All sessions uploaded"), Modifier.testTag("exp-uploaded"))
    } else {
        HelpText(tr("還有 $n 場紀錄沒上傳，請連上網路", "$n sessions not uploaded yet; please connect to the internet"), Modifier.testTag("exp-not-uploaded"), color = MaterialTheme.colorScheme.error)
        OutlinedButton(onClick = vm::expSync, enabled = !vm.expBusy, modifier = Modifier.heightIn(min = TouchTarget)) { Text(tr("現在上傳", "Upload now")) }
    }
}

/** What the session does to the vault, in the group's own words; nothing for the plain timer. */
@Composable
internal fun ExpFrame(text: String?, tag: String, badge: Badge = Badge.DIAMOND) {
    if (text == null) return
    Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth().testTag(tag)) {
        Row(Modifier.padding(Spacing.md), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            BadgeIcon(badge, contentDescription = null, size = IconSize.lg)
            Text(text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onTertiaryContainer)
        }
    }
}

@Composable
private fun ExpResult(vm: GameViewModel, sessionId: Long) {
    val session by vm.observeSession(sessionId).collectAsStateWithLifecycle(initialValue = null)
    val s = session ?: return
    val status = FocusStatus.valueOf(s.status)
    val finished = status == FocusStatus.COMPLETED || status == FocusStatus.UNVERIFIED
    val ui = remember(sessionId) { vm.exp.uiOf(sessionId) }
    var rating by remember(sessionId) { mutableStateOf(vm.exp.ratingOf(s.wallStartMs)) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.xl).testTag("exp-result"), verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
        Text(
            when {
                finished -> tr("專注完成", "Focus complete")
                status == FocusStatus.EMERGENCY -> tr("緊急退出", "Emergency exit")
                else -> tr("這場沒有完成", "Session not finished")
            },
            style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() },
        )
        Text(tr("專注 ${s.effectiveMinutes ?: 0} 分鐘，目標 ${s.targetMinutes} 分鐘", "${s.effectiveMinutes ?: 0} minutes focused; goal ${s.targetMinutes}"), style = MaterialTheme.typography.bodyLarge)
        val gain = vm.exp.gained(s.wallStartMs)
        if (!finished || gain != null) ExpFrame(ExpText.result(ui, gain.takeIf { finished }), "exp-frame-result")
        if (finished && ui.game) ExpFrame(tr("拿到 ${Exp.coins(s.targetMinutes)} 金幣，可以蓋島嶼", "You got ${Exp.coins(s.targetMinutes)} coins to build with"), "exp-frame-coins", Badge.COIN)
        AppCard {
            SectionTitle(tr("這一場你有多專心？", "How focused were you?"))
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                (1..5).forEach { n ->
                    ToggleButton(
                        checked = rating == n, onCheckedChange = { rating = n; vm.expRate(s.wallStartMs, n) },
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 52.dp).testTag("exp-rate-$n"),
                    ) { Text("$n") }
                }
            }
            Row { HelpText(tr("1 很不專心", "1 not at all"), Modifier.weight(1f)); HelpText(tr("5 非常專心", "5 very")) }
        }
        Button(
            onClick = { vm.route = Route.Tabs; vm.selectTab(if (vm.exp.ui.game) Tab.ISLAND else Tab.FOCUS) },
            enabled = rating != null,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("exp-result-done"),
        ) { Text(if (rating == null) tr("請先選 1～5", "Pick 1–5 first") else tr("完成", "Done"), style = MaterialTheme.typography.titleMedium) }
    }
}

/** 任務 for B and C: the vault, then the three daily quests, paid in expansion flags only (coins come only from focusing). */
@Composable
private fun ExpQuests(vm: GameViewModel) {
    val d = vm.daily ?: return
    LazyColumn(Modifier.fillMaxSize().testTag("exp-quests"), contentPadding = PaddingValues(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        vm.exp.vault?.let { v -> item(key = "vault") { ExpVaultCard(v) } }
        item { ScreenHeader(tr("今日任務", "Today’s quests"), tr("完成可以拿開拓旗，用來擴大島嶼", "Each gives a flag to expand your island")) }
        items(d.quests, key = { it.progress.type.name }) { q ->
            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    Column(Modifier.weight(1f)) {
                        Text(q.progress.type.title, style = MaterialTheme.typography.bodyLarge)
                        HelpText(tr("${q.progress.shown}/${q.progress.type.target}・開拓旗 ×${Territory.FLAGS_PER_QUEST}", "${q.progress.shown}/${q.progress.type.target} · flag ×${Territory.FLAGS_PER_QUEST}"))
                    }
                    if (q.claimed) GlyphIcon(Glyph.CHECK, contentDescription = tr("已領取", "Claimed"), tint = LocalGameTokens.current.success)
                    else if (q.progress.done) FilledTonalButton(onClick = { vm.claimQuest(q.progress.type) }, modifier = Modifier.heightIn(min = TouchTarget)) { Text(tr("領取", "Claim")) }
                }
            }
        }
    }
}

/** 紀錄: the participant's own sessions, the seal guard, and leaving the study. */
@Composable
private fun ExpRecords(vm: GameViewModel) {
    val sessions by vm.expSessions.collectAsStateWithLifecycle(initialValue = emptyList())
    var askLeave by remember { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize().testTag("exp-records"), contentPadding = PaddingValues(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        item { ScreenHeader(tr("紀錄", "Records"), if (vm.exp.state.free) tr("體驗中・${vm.exp.ui.name} 組", "Trying group ${vm.exp.ui.name}") else tr("參加者編號 ${vm.exp.state.no}", "Participant no. ${vm.exp.state.no}") + if (vm.exp.state.test) tr("（測試・${vm.exp.ui.name} 組）", " (test, group ${vm.exp.ui.name})") else "") }
        item { AppCard { if (vm.exp.state.free) HelpText(tr("體驗模式的紀錄不會上傳", "Sessions aren’t uploaded while trying the app")) else ExpUploadLine(vm) } }
        vm.exp.endMs?.let { end -> item { HelpText(tr("你的實驗到 ${formatDate(end)} 結束，那天會跳出最後一份問卷。", "Your study ends on ${formatDate(end)}; the last questionnaire opens that day."), Modifier.testTag("exp-ends")) } }
        val done = sessions.filter { it.settled }
        if (done.isEmpty()) item { HelpText(tr("還沒有專注紀錄", "No sessions yet")) }
        items(done, key = { it.id }) { s ->
            val ok = s.status == FocusStatus.COMPLETED.name || s.status == FocusStatus.UNVERIFIED.name
            ListRow(
                title = tr("${s.effectiveMinutes ?: 0} / ${s.targetMinutes} 分鐘", "${s.effectiveMinutes ?: 0} / ${s.targetMinutes} minutes"),
                supporting = "${formatTime(s.wallStartMs)}・" + if (ok) tr("完成", "finished") else tr("沒有完成", "not finished"),
                glyph = Glyph.HOURGLASS,
                glyphTint = if (ok) LocalGameTokens.current.success else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                if (vm.exp.state.test) Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    OutlinedButton(onClick = { vm.expPreview = ExpSurveyKind.PRE }, modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("exp-preview-pre")) { Text(tr("看前測問卷", "Before form")) }
                    OutlinedButton(onClick = { vm.expPreview = ExpSurveyKind.POST }, modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("exp-preview-post")) { Text(tr("看後測問卷", "After form")) }
                }
                if (vm.exp.state.test) Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    OutlinedButton(onClick = { vm.expPreviewTold = false }, modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("exp-preview-told")) { Text(tr("看最後說明", "Explanation")) }
                    OutlinedButton(onClick = { vm.expPreviewTold = true }, modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("exp-preview-won")) { Text(tr("看中獎畫面", "With a prize")) }
                }
                if (vm.exp.state.test && vm.exp.vault?.over == false) OutlinedButton(onClick = vm.exp::skipDay, modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("exp-skip-day")) { Text(tr("測試：寶庫跳到隔天", "Test: skip the vault to the next day")) }
                if (vm.exp.state.free) {
                    Button(onClick = vm::expEndTry, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("exp-try-end")) { Text(tr("退出，選其他組", "Leave and pick another group")) }
                    return@Column
                }
                HelpText(tr("上傳的只有每場專注的時間、是否完成、封印和擋下的次數、權限有沒有開，你的 1～5 分，以及問卷答案，不會上傳 App 名稱。", "Only each session’s times, whether it was finished, the counts of sealed and blocked apps, whether the permissions were on, your 1–5 rating and the questionnaires are uploaded; never app names."))
                if (vm.exp.state.test) OutlinedButton(onClick = { vm.expChangingCode = true }, modifier = Modifier.fillMaxWidth().testTag("exp-change-code")) { Text(tr("換一組測試代碼", "Use another test code")) }
                TextButton(onClick = { askLeave = true }, modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("exp-leave")) { Text(tr("退出實驗", "Leave the study"), color = MaterialTheme.colorScheme.error) }
            }
        }
    }
    if (askLeave) AlertDialog(
        onDismissRequest = { askLeave = false },
        title = { Text(tr("確定要退出實驗嗎？", "Leave the study?")) },
        text = { Text(tr("退出後不會再記錄你的專注，也不能再加入。要刪除已經上傳的資料，請聯絡實驗人員。", "Nothing more is recorded and you can’t join again. To have uploaded data deleted, contact the researchers.")) },
        confirmButton = { TextButton(onClick = { askLeave = false; vm.expLeave() }, modifier = Modifier.testTag("exp-leave-ok")) { Text(tr("退出", "Leave"), color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { askLeave = false }) { Text(tr("取消", "Cancel")) } },
    )
    LaunchedEffect(Unit) { vm.expSync() }
}
