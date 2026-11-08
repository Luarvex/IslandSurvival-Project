package com.islandsurvival.app.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.islandsurvival.app.data.BlockedAppEntity
import com.islandsurvival.app.data.FocusSessionEntity
import com.islandsurvival.app.data.GameDatabase
import com.islandsurvival.app.data.GameRepository
import com.islandsurvival.app.domain.BuildingCategory
import com.islandsurvival.app.domain.BuildingType
import com.islandsurvival.app.domain.BlockPolicy
import com.islandsurvival.app.domain.BlockerGrants
import com.islandsurvival.app.domain.BlockerPlan
import com.islandsurvival.app.domain.BlockerPlanner
import com.islandsurvival.app.domain.BlockerStep
import com.islandsurvival.app.domain.Bundle
import com.islandsurvival.app.domain.BundleShop
import com.islandsurvival.app.domain.ClaimCheck
import com.islandsurvival.app.domain.WorldTile
import com.islandsurvival.app.domain.DailyQuests
import com.islandsurvival.app.domain.QuestProgress
import com.islandsurvival.app.domain.QuestType
import com.islandsurvival.app.domain.MonthlyPass
import com.islandsurvival.app.domain.WeeklyGoal
import com.islandsurvival.app.domain.WeeklyGoalProgress
import com.islandsurvival.app.domain.WeeklyGoals
import java.time.YearMonth
import com.islandsurvival.app.domain.Streak
import com.islandsurvival.app.domain.StreakRules
import com.islandsurvival.app.domain.FocusEngine
import com.islandsurvival.app.domain.FocusSession
import com.islandsurvival.app.domain.FocusStatus
import com.islandsurvival.app.domain.FocusTag
import com.islandsurvival.app.platform.IslandWidget
import com.islandsurvival.app.domain.SessionRecord
import com.islandsurvival.app.domain.Progression
import com.islandsurvival.app.domain.IslandRules
import com.islandsurvival.app.domain.PlaceCheck
import com.islandsurvival.app.domain.PlacedBuilding
import com.islandsurvival.app.domain.PlayerState
import com.islandsurvival.app.domain.Tile
import com.islandsurvival.app.domain.TimeReading
import com.islandsurvival.app.domain.Violation
import com.islandsurvival.app.domain.ViolationJudge
import com.islandsurvival.app.domain.DiamondPack
import com.islandsurvival.app.domain.Season
import com.islandsurvival.app.domain.isFloor
import com.islandsurvival.app.domain.DayPhase
import com.islandsurvival.app.domain.CoinPack
import com.islandsurvival.app.domain.Subscription
import com.islandsurvival.app.domain.AdReward
import com.islandsurvival.app.domain.NewbieProgress
import com.islandsurvival.app.domain.ItemCheck
import com.islandsurvival.app.domain.ItemKind
import com.islandsurvival.app.domain.ShopItem
import com.islandsurvival.app.platform.AndroidTimeSource
import com.islandsurvival.app.platform.BillingGateway
import com.islandsurvival.app.platform.MockBilling
import com.islandsurvival.app.platform.FocusGuard
import com.islandsurvival.app.platform.BlockerSetup
import com.islandsurvival.app.platform.DeviceInfo
import com.islandsurvival.app.platform.Sfx
import com.islandsurvival.app.platform.Sounds
import com.islandsurvival.app.platform.UiPrefs
import com.islandsurvival.app.platform.SleepNight
import com.islandsurvival.app.platform.SleepMode
import com.islandsurvival.app.platform.SleepStore
import com.islandsurvival.app.platform.PurchaseOutcome
import com.islandsurvival.app.platform.FocusSync
import com.islandsurvival.app.platform.DevPrefs
import com.islandsurvival.app.platform.FocusNotifications
import com.islandsurvival.app.platform.Reminders
import com.islandsurvival.app.data.Backup
import com.islandsurvival.app.platform.InstalledApp
import com.islandsurvival.app.platform.InstalledApps
import com.islandsurvival.app.platform.UsageAccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Bottom navigation tabs (≤ 5, per the ui-ux-pro-max navigation rules). */
/**
 * Top-level pages. [inBar] = shown in the bottom navigation bar; 專注 is opened from the island's
 * toolbar instead (0.22.0 swapped it with 背包).
 */
enum class Tab(val label: String, val glyph: Glyph, val inBar: Boolean = true) {
    ISLAND("島嶼", Glyph.ISLAND),
    TODAY("今日", Glyph.CALENDAR),
    BAG("背包", Glyph.BACKPACK),
    SHOP("商店", Glyph.BAG),
    SETTINGS("設定", Glyph.GEAR),
    FOCUS("專注", Glyph.HOURGLASS, inBar = false),
}

/** Full-screen pages shown above the tabs (no tab bar). */
sealed interface Route {
    data object Tabs : Route
    /** A friend's island (see GameViewModel.visitFriend). */
    data object Visit : Route
    /** Choosing a gift for a friend (see GameViewModel.openGift). */
    data object Gift : Route
    data class AppPicker(val from: Tab) : Route
    data class Result(val sessionId: Long) : Route
    /** Simulated payment page for a paid product. */
    data object Checkout : Route
    /** Focus statistics (opened from 今日). */
    data object Stats : Route
    /** Achievements and their rewards. */
    data object Achievements : Route
    /** Every building, collected or not (圖鑑). */
    data object Collection : Route
    /** The top island owners (排行榜). */
    data object Leaderboard : Route
    /** A friend's focus record. */
    data object FriendFocus : Route
}

/** The bookmark tabs on the 今日 page. */
enum class TodaySection(val label: String) {
    OVERVIEW("今日"), QUESTS("任務"), PASS("通行證"), PROGRESS("成就"), RECORDS("紀錄"),
}

enum class ShopSection(val label: String) {
    BUILDINGS("建築"), ITEMS("道具"), DIAMONDS("儲值"), MEMBERSHIP("月卡"),
}

/** The chip row above the building grid. */
sealed interface BuildingFilter {
    val label: String
    data object All : BuildingFilter { override val label = "全部" }
    data object Diamond : BuildingFilter { override val label = "鑽石限定" }
    data object Member : BuildingFilter { override val label = "會員限定" }
    data object Winter : BuildingFilter { override val label = "冬季限定" }
    data object Big : BuildingFilter { override val label = "大型（2×2）" }
    data class Category(val category: BuildingCategory) : BuildingFilter { override val label = category.label }

    fun matches(t: BuildingType): Boolean = when (this) {
        // Collectibles (daily chest, streak milestones) are earned, not sold: only in 圖鑑 (0.56.0).
        All -> t.purchasable
        Diamond -> t.premium && t.purchasable
        Member -> t.subscriberOnly && t.purchasable
        Winter -> t.season == Season.WINTER && t.purchasable
        Big -> t.size > 1 && t.purchasable
        is Category -> BuildingCategory.of(t) == category && t.purchasable
    }

    companion object {
        val ALL: List<BuildingFilter> = listOf(All, Big, Winter, Diamond, Member) +
            BuildingCategory.entries.filter { it != BuildingCategory.COLLECTIBLE }.map { Category(it) }
    }
}

/** A paid product waiting for the (simulated) payment confirmation. */
sealed interface Purchase {
    data class Pack(val pack: DiamondPack) : Purchase
    data class Coins(val pack: CoinPack) : Purchase
    data class Bundled(val bundle: Bundle) : Purchase
    data object Membership : Purchase
    data object PassPremium : Purchase
    /** A membership or pass bought for a friend. */
    data class Gift(val friend: com.islandsurvival.app.domain.Friend, val kind: com.islandsurvival.app.domain.GiftKind) : Purchase
}

/** The monthly pass as the 通行證 bookmark shows it. */
data class PassUi(
    val month: YearMonth,
    val points: Int,
    val premium: Boolean,
    val freeClaimed: Set<Int>,
    val premiumClaimed: Set<Int>,
    val daysLeft: Int,
    val goals: List<WeeklyGoalUi>,
    val daysToRefresh: Int,
    /** Points from today's focus, out of [MonthlyPass.FOCUS_DAILY_MAX]. */
    val focusToday: Int = 0,
) {
    val tier: Int get() = MonthlyPass.tier(points)
    val claimable: Int get() = (1..tier).count { it !in freeClaimed } + if (premium) (1..tier).count { it !in premiumClaimed } else 0
}

data class WeeklyGoalUi(val progress: WeeklyGoalProgress, val claimed: Boolean)

enum class BuildTool(val label: String) { PLACE("放置"), MOVE("移動"), REMOVE("移除"), REPAIR("修復"), EXPAND("開拓") }

/** Everything the "today" card shows. */
data class QuestUi(val progress: QuestProgress, val claimed: Boolean)

/** An islander and today's request. */
data class IslanderUi(val who: com.islandsurvival.app.domain.Islander, val request: QuestProgress, val claimed: Boolean)

/** Stalls' till, islanders, achievements and the collection, for 今日 and their pages. */
data class VillageUi(
    val harvest: Int = 0,
    val capacity: Int = 0,
    val stalls: Int = 0,
    val houses: Int = 0,
    val islanders: List<IslanderUi> = emptyList(),
    val next: com.islandsurvival.app.domain.Islander? = null,
    val stats: com.islandsurvival.app.domain.AchievementStats = com.islandsurvival.app.domain.AchievementStats(),
    val claimedAchievements: Set<String> = emptySet(),
    val collected: Set<BuildingType> = emptySet(),
) {
    val claimableAchievements: List<com.islandsurvival.app.domain.Achievement>
        get() = com.islandsurvival.app.domain.AchievementRules.claimable(stats, claimedAchievements)
}

data class DailyUi(
    val today: LocalDate,
    val goal: Int,
    val minutes: Int,
    val streak: Streak,
    val chestOpened: Boolean,
    val quests: List<QuestUi>,
    val bonusClaimed: Boolean,
    /** A vacation ticket was used for today: it neither counts nor breaks the streak. */
    val vacationToday: Boolean = false,
) {
    val goalReached: Boolean get() = minutes >= goal
    val allQuestsClaimed: Boolean get() = quests.all { it.claimed }
    val reachedToday: Boolean get() = StreakRules.reachedToday(streak, today)
}

/** One build-mode step, with what it takes to undo (上一步) and redo (下一步) it. */
private sealed interface BuildStep {
    /** [fromBag]: it came out of the bag (or the collection), so undo puts it back there. */
    data class Placed(val id: Long, val type: BuildingType, val x: Int, val y: Int, val cost: Int, val fromBag: Boolean) : BuildStep
    data class Moved(val id: Long, val fromX: Int, val fromY: Int, val toX: Int, val toY: Int) : BuildStep
    /** [id] is the building restored by undo, which redo removes again. */
    data class Removed(val type: BuildingType, val x: Int, val y: Int, val refund: Int, val id: Long = 0) : BuildStep
}

class GameViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = GameRepository(GameDatabase.get(app))
    private val time = AndroidTimeSource(app)
    private val usage = UsageAccess(app)
    private val dev = DevPrefs(app)
    private val uiPrefs = UiPrefs(app)
    private val sessionLock = Mutex()

    val player: StateFlow<PlayerState?> = repo.player.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val buildings: StateFlow<List<PlacedBuilding>> = repo.buildings.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val damaged: StateFlow<Set<Tile>> = repo.damagedTiles.stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())
    val blockedApps: StateFlow<List<BlockedAppEntity>> = repo.blockedApps.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val world: StateFlow<List<WorldTile>> = repo.world.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val inventory: StateFlow<Map<BuildingType, Int>> = repo.inventory.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())
    val items: StateFlow<Map<ShopItem, Int>> = repo.items.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())
    val recentSessions: StateFlow<List<FocusSessionEntity>> = repo.recentSessions().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val sessionRecords: StateFlow<List<SessionRecord>> = repo.sessionRecords.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** What the next focus session is for (remembered between sessions). */
    var focusTag by mutableStateOf(FocusTag.from(uiPrefs.focusTag)); private set
    var statsRange by mutableStateOf(com.islandsurvival.app.domain.StatsRange.WEEK)

    fun selectFocusTag(t: FocusTag?) {
        uiPrefs.focusTag = t?.name ?: ""
        focusTag = t
    }

    fun openStats() {
        route = Route.Stats
    }

    // ---- Evening reminder --------------------------------------------------------------

    var eveningReminder by mutableStateOf(uiPrefs.eveningReminder); private set
    var eveningMinute by mutableStateOf(uiPrefs.eveningMinute); private set

    fun updateEveningReminder(v: Boolean) {
        uiPrefs.eveningReminder = v
        eveningReminder = v
        Reminders.rescheduleEvening(getApplication())
    }

    /** Moves the evening reminder by [deltaMin] (30-minute steps). */
    fun adjustEvening(deltaMin: Int) {
        val day = 24 * 60
        uiPrefs.eveningMinute = ((eveningMinute + deltaMin) % day + day) % day
        eveningMinute = uiPrefs.eveningMinute
        Reminders.rescheduleEvening(getApplication())
    }

    // ---- Village: stalls, islanders, achievements, collection --------------------------

    var village by mutableStateOf(VillageUi()); private set

    private suspend fun loadVillage(today: LocalDate) {
        val p = repo.currentPlayer() ?: return
        val stalls = repo.stallCount()
        val houses = repo.houseCount()
        val digest = repo.dayDigest(today)
        val claimed = repo.islanderClaimed(today)
        village = VillageUi(
            harvest = p.harvestCoins,
            capacity = com.islandsurvival.app.domain.HarvestRules.capacity(stalls),
            stalls = stalls,
            houses = houses,
            islanders = com.islandsurvival.app.domain.Islander.livingWith(houses).map { who ->
                IslanderUi(
                    who,
                    DailyQuests.progress(com.islandsurvival.app.domain.Islander.requestFor(who, today), digest),
                    com.islandsurvival.app.domain.Islander.key(who, today) in claimed,
                )
            },
            next = com.islandsurvival.app.domain.Islander.next(houses),
            stats = repo.achievementStats(),
            claimedAchievements = repo.claimedAchievements(),
            collected = repo.collectedTypes(),
        )
    }

    fun collectHarvest() = viewModelScope.launch {
        val n = repo.collectHarvest(System.currentTimeMillis())
        if (n > 0) {
            Sounds.play(Sfx.COIN)
            message = "攤位收成：金幣 +$n"
        }
        loadDaily()
    }

    fun claimIslander(who: com.islandsurvival.app.domain.Islander) = viewModelScope.launch {
        if (repo.claimIslander(who, LocalDate.now(), System.currentTimeMillis())) {
            Sounds.play(Sfx.CHEST)
            message = "${who.label}謝謝你：金幣 +${who.coins}" + if (who.flags > 0) "、開拓旗 +${who.flags}" else ""
        }
        loadDaily()
    }

    fun claimAchievement(a: com.islandsurvival.app.domain.Achievement) = viewModelScope.launch {
        if (repo.claimAchievement(a, System.currentTimeMillis())) {
            Sounds.play(Sfx.LEVEL_UP)
            message = "成就「${a.title}」：金幣 +${a.coins}" + if (a.diamonds > 0) "、鑽石 +${a.diamonds}" else ""
        }
        loadDaily()
    }

    fun openAchievements() {
        route = Route.Achievements
    }

    fun openCollection() {
        route = Route.Collection
    }

    // ---- Appeals --------------------------------------------------------------------------

    /** The violation whose appeal dialog is open. */
    var appealEvent by mutableStateOf<Long?>(null); private set
    var appealsLeft by mutableStateOf(com.islandsurvival.app.domain.AppealRules.PER_WEEK); private set

    fun openAppeal(eventId: Long) = viewModelScope.launch {
        appealsLeft = repo.appealsLeft(System.currentTimeMillis())
        appealEvent = eventId
    }

    fun closeAppeal() {
        appealEvent = null
    }

    fun appeal(reason: com.islandsurvival.app.domain.AppealRules.Reason) = viewModelScope.launch {
        val id = appealEvent ?: return@launch
        appealEvent = null
        val (check, refund) = repo.appeal(id, reason, System.currentTimeMillis())
        Sounds.play(if (check == com.islandsurvival.app.domain.AppealCheck.OK) Sfx.ITEM else Sfx.ERROR)
        message = if (check == com.islandsurvival.app.domain.AppealCheck.OK && refund > 0) "申訴成立：HP +$refund" else check.message
    }

    /** Shares a picture of the island (from the map) with a caption. */
    fun shareIsland(map: android.graphics.Bitmap?) = viewModelScope.launch {
        val p = player.value
        if (map == null || p == null) {
            message = "現在沒辦法截圖，稍後再試"
            return@launch
        }
        val level = Progression.levelFor(p.xp)
        val streak = daily?.streak?.count ?: 0
        val caption = "$shownIslandName・Lv $level" + if (streak > 0) "・連續 $streak 天" else ""
        val text = "我在「孤島求生」用專注蓋出來的「$shownIslandName」：Lv $level" + if (streak > 0) "，已經連續 $streak 天" else ""
        if (!com.islandsurvival.app.platform.IslandShare.share(getApplication(), map, caption, text)) {
            message = "分享失敗，請再試一次"
        }
    }

    // ---- First-time tour ------------------------------------------------------------------

    var tutorialStep by mutableStateOf<TutorialStep?>(null); private set

    /** Starts the tour for a brand-new island (or on request from settings). */
    fun startTutorial(force: Boolean = false) {
        if (!force && (uiPrefs.tutorialDone || (player.value?.xp ?: 0) > 0)) {
            uiPrefs.tutorialDone = true
            return
        }
        buildMode = false
        expandMode = false
        route = Route.Tabs
        showTutorialStep(TutorialStep.ISLAND)
    }

    private fun showTutorialStep(step: TutorialStep) {
        tutorialStep = step
        tab = step.tab
    }

    fun nextTutorialStep() {
        val s = tutorialStep ?: return
        val next = TutorialStep.entries.getOrNull(s.ordinal + 1)
        if (next == null) finishTutorial() else showTutorialStep(next)
    }

    fun finishTutorial() {
        uiPrefs.tutorialDone = true
        tutorialStep = null
        tab = Tab.ISLAND
    }

    // ---- Island name -------------------------------------------------------------------

    var islandName by mutableStateOf(uiPrefs.islandName); private set

    /** The name to show: the player's, or a default before they pick one. */
    val shownIslandName: String get() = islandName.ifBlank { com.islandsurvival.app.domain.IslandName.DEFAULT }

    fun renameIsland(name: String): Boolean {
        val clean = com.islandsurvival.app.domain.IslandName.clean(name) ?: run {
            message = "名字要 1～${com.islandsurvival.app.domain.IslandName.MAX_LENGTH} 個字"
            return false
        }
        uiPrefs.islandName = clean
        islandName = clean
        IslandWidget.updateAll(getApplication())
        return true
    }

    /** Opened from the home-screen widget's 開始專注. */
    fun openFocusFromWidget() {
        if (active != null) return
        route = Route.Tabs
        selectTab(Tab.FOCUS)
    }

    var ready by mutableStateOf(false); private set
    var tab by mutableStateOf(Tab.ISLAND)
    var route by mutableStateOf<Route>(Route.Tabs)

    fun selectTab(t: Tab) {
        if (t != Tab.ISLAND) {
            buildMode = false
            expandMode = false
            movingId = null
        }
        if (t != tab) Sounds.play(Sfx.TAP)
        tab = t
    }

    fun canHandleBack(): Boolean =
        route != Route.Tabs || buildMode || expandMode || fertilizing != null || tab != Tab.ISLAND

    /** System back: full-screen page → its tab; any tab → the island; island → leave the app. */
    fun back(): Boolean = when {
        route is Route.AppPicker -> { route = Route.Tabs; true }
        route is Route.Result -> { route = Route.Tabs; true }
        route is Route.Checkout -> { finishCheckout(); true }
        route is Route.Gift -> { closeGift(); true }
        route is Route.Leaderboard -> { route = Route.Tabs; true }
        route is Route.FriendFocus -> { closeFriendFocus(); true }
        route is Route.Stats || route is Route.Achievements || route is Route.Collection -> { route = Route.Tabs; true }
        detailBuilding != null -> { detailBuilding = null; true }
        detailBundle != null -> { detailBundle = null; true }
        fertilizing != null -> { fertilizing = null; true }
        buildMode -> { exitBuildMode(); true }
        expandMode -> { exitExpandMode(); true }
        tab != Tab.ISLAND -> { tab = Tab.ISLAND; true }
        else -> false
    }
    var active by mutableStateOf<FocusSession?>(null); private set
    var hasUsageAccess by mutableStateOf(false); private set
    var canNotify by mutableStateOf(false); private set
    /** Sealing works: the overlay guard has what it needs. */
    var blockerEnabled by mutableStateOf(false); private set

    /** How sealing works on this phone (method, skin, what is still missing). */
    var blockerPlan by mutableStateOf(BlockerPlanner.plan(DeviceInfo.rom, BlockerGrants())); private set
    /** Test tools are shown (seven taps on the version line); the 1-minute session needs them on. */
    var devTools by mutableStateOf(dev.toolsVisible && com.islandsurvival.app.BuildConfig.DEV_TOOLS); private set

    /** Real-money purchases are offered (test builds: the simulated payment page). */
    val payments: Boolean get() = com.islandsurvival.app.BuildConfig.PAYMENTS

    /** The rewarded ad is offered (test builds only, simulated). */
    val ads: Boolean get() = com.islandsurvival.app.BuildConfig.ADS

    /** Shop tabs: 儲值 and 月卡 only where purchases are offered. */
    val shopSections: List<ShopSection>
        get() = ShopSection.entries.filter { payments || (it != ShopSection.DIAMONDS && it != ShopSection.MEMBERSHIP) }

    /** Building filters: 會員限定 only where the membership can be bought. */
    val buildingFilters: List<BuildingFilter>
        get() = BuildingFilter.ALL.filter { payments || it != BuildingFilter.Member }
    var shortSessions by mutableStateOf(dev.toolsVisible && dev.shortSessions); private set
    var hungerReminder by mutableStateOf(uiPrefs.hungerReminder); private set
    private var versionTaps = 0
    var dynamicColor by mutableStateOf(uiPrefs.dynamicColor); private set
    var soundOn by mutableStateOf(uiPrefs.sound); private set
    var palette by mutableStateOf(ThemePalette.from(uiPrefs.palette)); private set
    /** Bundle id → times bought (for "限購" bundles). */
    var bundlesBought by mutableStateOf<Map<String, Int>>(emptyMap()); private set
    var onboarded by mutableStateOf(uiPrefs.onboarded); private set
    var installedApps by mutableStateOf<List<InstalledApp>?>(null); private set
    var message by mutableStateOf<String?>(null)

    /** Tiles a wildfire just burned; the island map plays the fire over them once, then clears it. */
    var pendingFire by mutableStateOf<Set<Tile>?>(null)

    // Store, bag, quests
    var shopSection by mutableStateOf(ShopSection.BUILDINGS)
    var buildingFilter by mutableStateOf<BuildingFilter>(BuildingFilter.All)
    var onlyAffordable by mutableStateOf(false)
    /** Shop: only buildings the player has none of yet (bag or island). */
    var onlyNotOwned by mutableStateOf(false)
    var detailBuilding by mutableStateOf<BuildingType?>(null)

    /** The bundle whose contents sheet is open; its 確認付款 goes on to the checkout page. */
    var detailBundle by mutableStateOf<Bundle?>(null)
    var paletteFilter by mutableStateOf<BuildingFilter>(BuildingFilter.All)
    /** Summary of what the simulated payment granted (shown on the success page). */
    var checkoutResult by mutableStateOf<List<String>?>(null); private set
    var fertilizing by mutableStateOf<ShopItem?>(null); private set
    var pendingPurchase by mutableStateOf<Purchase?>(null)
    var showAd by mutableStateOf(false); private set
    var newbie by mutableStateOf<NewbieProgress?>(null); private set

    // Sleep mode (settings live in SleepStore so the blocker can read them)
    private val sleepStore = SleepStore(getApplication())
    var sleepEnabled by mutableStateOf(sleepStore.enabled); private set
    var sleepStart by mutableStateOf(sleepStore.startMin); private set
    var sleepEnd by mutableStateOf(sleepStore.endMin); private set
    var sleepNight by mutableStateOf<SleepNight?>(null); private set
    var sleepClaimed by mutableStateOf(true); private set

    fun toggleSleep(on: Boolean) {
        sleepStore.enabled = on
        sleepEnabled = on
        // The guard stays on standby while sleep mode is on, so it can seal apps at bedtime.
        FocusGuard.sync(getApplication())
        viewModelScope.launch { loadDaily() }
    }

    /** Moves the start or end of the sleep hours by [deltaMin] (30-minute steps). */
    fun adjustSleep(start: Boolean, deltaMin: Int) {
        val day = 24 * 60
        if (start) {
            sleepStore.startMin = ((sleepStart + deltaMin) % day + day) % day
            sleepStart = sleepStore.startMin
        } else {
            sleepStore.endMin = ((sleepEnd + deltaMin) % day + day) % day
            sleepEnd = sleepStore.endMin
        }
        viewModelScope.launch { loadDaily() }
    }

    fun claimSleep() = viewModelScope.launch {
        val n = SleepMode.claimableNight(sleepStore)
        if (!n.eligible) return@launch
        if (repo.claimSleepReward(n.night, n.reward, System.currentTimeMillis())) {
            sleepStore.recordReward(n.night, n.streakBefore + 1)
            Sounds.play(Sfx.COIN)
            message = "睡眠獎勵：金幣 +${n.reward}" + if (n.streakBefore > 0) "（連續 ${n.streakBefore + 1} 晚）" else ""
        }
        loadDaily()
    }

    /** The current part of the day (re-read every minute by the island). */
    fun dayPhase(): DayPhase = DayPhase.at(System.currentTimeMillis(), java.time.ZoneId.systemDefault())
    var adClaimed by mutableStateOf(true); private set
    var memberDailyClaimed by mutableStateOf(true); private set

    fun subscribed(): Boolean = player.value?.subscribed(System.currentTimeMillis()) == true

    // Build mode
    var buildMode by mutableStateOf(false); private set
    var selectedFromBag by mutableStateOf(false); private set

    /** The build menu folds down once a building is picked, leaving the map free to tap. */
    var paletteCollapsed by mutableStateOf(false)
    var buildTool by mutableStateOf(BuildTool.PLACE)
    var selectedType by mutableStateOf(BuildingType.PALM)
    var movingId by mutableStateOf<Long?>(null); private set
    /** Repair tool: the scorched tile picked and its price, waiting for confirmation. */
    var repairTarget by mutableStateOf<Tile?>(null); private set
    var repairQuote by mutableStateOf<IslandRules.RepairCost?>(null); private set
    private val undoStack = ArrayDeque<BuildStep>()
    private val redoStack = ArrayDeque<BuildStep>()
    var canUndo by mutableStateOf(false); private set
    var canRedo by mutableStateOf(false); private set

    // Territory
    var expandMode by mutableStateOf(false); private set

    // Daily
    var daily by mutableStateOf<DailyUi?>(null); private set
    var chestReward by mutableStateOf<BuildingType?>(null)

    init {
        // Keep the blocker's snapshot in sync when the blacklist changes mid-session.
        viewModelScope.launch { repo.blockedApps.collect { syncBlocker() } }
        viewModelScope.launch {
            repo.ensureInitialized(System.currentTimeMillis())
            // Nobody signed in: the app opens on the sign-in page (when the cloud is set up).
            showLogin = cloudConfigured && !cloudStore.signedIn && !dev.skipLogin
            ready = true
            if (!showLogin) afterLogin()
            refreshRoleAndNews()
            refresh()
            refreshDaily()
            uploadCrashes()
            finishUnfinishedPurchases()
            // Hunger keeps rising while the app is open; check it every minute.
            while (true) {
                applyHunger()
                delay(60_000)
            }
        }
    }

    /** Hunger up to now (paused while a focus session runs: the session's settlement handles it). */
    private suspend fun applyHunger() {
        if (active != null) return
        repo.clampHpToMax()
        val r = repo.applyHunger(System.currentTimeMillis())
        if (r.burned.isNotEmpty()) pendingFire = r.burned.toSet()
        if (r.hpLoss > 0) {
            message = "島嶼餓壞了：HP −${r.hpLoss}。完成專注就能餵飽它"
            note(com.islandsurvival.app.domain.InboxKind.REMINDER, "島嶼餓壞了", "HP −${r.hpLoss}。完成專注就能餵飽它")
        }
        Reminders.rescheduleHunger(getApplication())
    }

    /** The app went to the background: plan the island's reminders from the latest state. */
    fun onStop() {
        IslandWidget.updateAll(getApplication())
        if (!ready) return
        if (active == null) autoUpload()
        viewModelScope.launch { if (active == null) Reminders.rescheduleHunger(getApplication()) else Reminders.cancelHunger(getApplication()) }
    }

    fun updateHungerReminder(v: Boolean) {
        uiPrefs.hungerReminder = v
        hungerReminder = v
        viewModelScope.launch { Reminders.rescheduleHunger(getApplication()) }
    }

    // ---- Shop, bag and paid products -------------------------------------------------------

    /** Real Google Play Billing (store build with playBilling=true); otherwise the simulated payment. */
    val playBilling: Boolean get() = com.islandsurvival.app.BuildConfig.PLAY_BILLING

    /** The activity on screen, for Google Play's payment sheet (held weakly). */
    private var host: java.lang.ref.WeakReference<android.app.Activity>? = null

    fun attachActivity(activity: android.app.Activity?) {
        host = activity?.let { java.lang.ref.WeakReference(it) }
    }

    private val billing: BillingGateway by lazy {
        if (playBilling) {
            com.islandsurvival.app.platform.PlayBilling(getApplication(), { host?.get() }, { cloudStore.userId }) { productId, token ->
                runCatching { cloud.verifyPurchase(productId, token) }.getOrDefault(false)
            }
        } else {
            MockBilling
        }
    }

    fun openDiamondShop() = openShop(if (payments) ShopSection.DIAMONDS else ShopSection.BUILDINGS)

    fun openShop(section: ShopSection = ShopSection.BUILDINGS) {
        buildMode = false
        expandMode = false
        shopSection = section
        route = Route.Tabs
        tab = Tab.SHOP
    }

    /** After buying a building into the bag: go place it. */
    fun placeFromBag(type: BuildingType) {
        detailBuilding = null
        route = Route.Tabs
        tab = Tab.ISLAND
        enterBuildMode()
        selectBuilding(type, fromBag = true)
    }

    fun buyItem(item: ShopItem, quantity: Int = 1) = viewModelScope.launch {
        val c = repo.buyItem(item, System.currentTimeMillis(), quantity)
        Sounds.play(if (c == ItemCheck.OK) Sfx.COIN else Sfx.ERROR)
        message = if (c == ItemCheck.OK) "買好了：${item.label}" + (if (quantity > 1) " ×$quantity" else "") + "，已放進背包" else c.message
        loadDaily()
    }

    /** True while a building purchase is being written, so a second tap can't buy it twice. */
    var buyingBuilding by mutableStateOf(false); private set

    fun buyBuilding(type: BuildingType, quantity: Int = 1) {
        if (buyingBuilding) return
        buyingBuilding = true
        viewModelScope.launch {
            val c = try {
                repo.buyBuilding(type, System.currentTimeMillis(), quantity)
            } finally {
                buyingBuilding = false
            }
            Sounds.play(if (c == PlaceCheck.OK) Sfx.COIN else Sfx.ERROR)
            if (c == PlaceCheck.OK) {
                // Bought: close its page so the next one is one tap away, and say so.
                detailBuilding = null
                message = "買好了：${type.label}" + (if (quantity > 1) " ×$quantity" else "") + "，已放進背包。到島嶼的建造模式放置"
            } else {
                message = c.message
            }
            loadDaily()
        }
    }

    fun useItem(item: ShopItem) {
        if (item.kind == ItemKind.FERTILIZE) {
            startFertilize(item)
            return
        }
        viewModelScope.launch {
            val c = repo.useItem(item, System.currentTimeMillis())
            Sounds.play(if (c == ItemCheck.OK) Sfx.ITEM else Sfx.ERROR)
            message = if (c == ItemCheck.OK) {
                when (item.kind) {
                    ItemKind.HEAL -> "${item.label}：HP 回復了"
                    ItemKind.FOOD -> "${item.label}：飢餓減少了"
                    ItemKind.BOOST -> "下一場專注的金幣翻倍"
                    ItemKind.REST -> "今天休息：今天剩下的時間不會飢餓"
                    ItemKind.BUFF -> "${item.label}生效了"
                    ItemKind.FULL -> "${item.label}：一段時間內不會飢餓"
                    ItemKind.ELIXIR -> "${item.label}：HP 回復、飢餓減少了"
                    ItemKind.VACATION -> "今天休假：不算進連續天數，連續也不會中斷"
                    else -> null
                }
            } else {
                c.message
            }
            if (c == ItemCheck.OK && item.kind == ItemKind.VACATION) loadDaily()
            if (c == ItemCheck.OK) Reminders.rescheduleHunger(getApplication())
        }
    }

    fun startFertilize(item: ShopItem) {
        if ((items.value[item] ?: 0) <= 0) {
            message = ItemCheck.NONE_OWNED.message
            return
        }
        buildMode = false
        expandMode = false
        route = Route.Tabs
        tab = Tab.ISLAND
        fertilizing = item
    }

    fun cancelFertilize() {
        fertilizing = null
    }

    /** Opens the simulated payment page for [p]. */
    fun requestPurchase(p: Purchase) {
        if (!payments) {
            message = "這個版本還沒有開放購買"
            return
        }
        // Google Play purchases are checked by the server for the signed-in account.
        if (playBilling && !cloudStore.signedIn) {
            message = "先登入 Google 帳號才能購買（購買紀錄會綁在帳號上）"
            return
        }
        pendingPurchase = p
        checkoutResult = null
        route = Route.Checkout
    }

    fun finishCheckout() {
        val fromPass = pendingPurchase == Purchase.PassPremium
        val gift = pendingPurchase as? Purchase.Gift
        pendingPurchase = null
        checkoutResult = null
        // A gift for a friend goes back to that friend's gift page.
        if (gift != null && giftTo != null) {
            route = Route.Gift
            return
        }
        route = Route.Tabs
        tab = if (fromPass) Tab.TODAY else Tab.SHOP
        if (fromPass) todaySection = TodaySection.PASS
    }

    /** Paid purchases the server knows about (Google Play builds; 0 otherwise). */
    private var serverPaid = 0

    /** Paid purchases so far: decides the first-purchase discounts ([com.islandsurvival.app.domain.FirstPurchase]). */
    var paidBefore by mutableStateOf(0); private set

    /** What [base] costs this time, after the first-purchase discount. */
    fun priceOf(base: Int): Int = com.islandsurvival.app.domain.FirstPurchase.price(base, paidBefore)

    /** What a diamond or coin top-up costs: 島主月卡 members get 8 折 (or the first-purchase discount when better). */
    fun topUpPrice(base: Int): Int = com.islandsurvival.app.domain.FirstPurchase.price(base, paidBefore, subscribed())

    /** The simulated payment was confirmed: grant the product right away (no charge in the test build). */
    /** The Play product for [p] (with the discount it gets now) and the price to pay. */
    private fun productFor(p: Purchase): Pair<String, Int> {
        val (base, full, topUp) = when (p) {
            is Purchase.Pack -> Triple(p.pack.id, p.pack.priceTwd, true)
            is Purchase.Coins -> Triple(p.pack.id, p.pack.priceTwd, true)
            is Purchase.Bundled -> Triple(p.bundle.id, p.bundle.priceTwd, false)
            Purchase.Membership -> Triple(com.islandsurvival.app.domain.PlayProducts.MEMBERSHIP, Subscription.PRICE_TWD, false)
            Purchase.PassPremium -> Triple(MonthlyPass.PREMIUM_PRODUCT, MonthlyPass.PREMIUM_PRICE_TWD, false)
            is Purchase.Gift -> Triple("gift_${p.kind.wire}", giftPrice(p.kind), false)
        }
        val member = topUp && subscribed()
        val percent = com.islandsurvival.app.domain.FirstPurchase.percent(paidBefore, member)
        return com.islandsurvival.app.domain.PlayProducts.id(base, percent) to
            com.islandsurvival.app.domain.FirstPurchase.price(full, paidBefore, member)
    }

    /** Gives what [p] bought (once per purchase [token]); the lines for the receipt. */
    private suspend fun grant(p: Purchase, token: String, now: Long): List<String> = when (p) {
        is Purchase.Pack -> {
            repo.grantDiamonds(p.pack.total, token, now)
            listOf("鑽石 ×${p.pack.total}")
        }
        is Purchase.Coins -> {
            repo.grantCoins(p.pack.total, token, now)
            listOf("金幣 ×${"%,d".format(p.pack.total)}")
        }
        is Purchase.Bundled -> {
            if (repo.grantBundle(p.bundle, token, now)) p.bundle.contents else listOf("這個禮包已經買過了")
        }
        Purchase.Membership -> {
            repo.subscribe(token, now)
            listOf(
                "島主月卡 30 天",
                "休息券 ×${Subscription.WELCOME_REST_TICKETS}",
                "開拓旗 ×${Subscription.WELCOME_FLAGS}",
            ) + Subscription.WELCOME_ITEMS.map { (item, n) -> "${item.label} ×$n" } + "本月豪華通行證"
        }
        is Purchase.Gift -> {
            repo.recordGiftPurchase(p.kind, token, now)
            val sent = sendPaidGift(p.friend.userId, p.kind, token)
            listOf("已送給 ${p.friend.name}：${p.kind.label}") +
                if (sent) "對方下次打開 App 就會收到" else "網路不穩，還沒送達；連上後會自動再送"
        }
        Purchase.PassPremium -> {
            // This month, or the first month after it without 豪華版 (nothing paid goes to waste).
            val month = repo.giftedPassMonth(now)
            if (repo.grantPassPremium(month, token, now)) {
                listOf("${month.monthValue} 月豪華通行證", "已達到的階級可以馬上領豪華獎勵")
            } else {
                listOf("這筆付款已經發放過了")
            }
        }
    }

    /** The checkout page's 確認付款: pays (simulated, or Google Play) and grants. False when it didn't go through. */
    suspend fun confirmPurchaseNow(): Boolean {
        val p = pendingPurchase ?: return false
        val (id, price) = productFor(p)
        if (p is Purchase.Gift) uiPrefs.giftIntent = "${p.friend.userId}|${p.kind.name}|${p.friend.name}"
        return when (val r = billing.purchase(id, price)) {
            is PurchaseOutcome.Success -> {
                Sounds.play(Sfx.PURCHASE)
                checkoutResult = grant(p, r.token, System.currentTimeMillis())
                billing.finish(r.token)
                if (p is Purchase.Gift) uiPrefs.giftIntent = ""
                loadDaily()
                true
            }
            PurchaseOutcome.Cancelled -> false
            is PurchaseOutcome.Unavailable -> {
                message = r.reason
                false
            }
        }
    }

    fun confirmPurchase() = viewModelScope.launch { confirmPurchaseNow() }

    /** Google Play purchases paid but never granted (the app closed half way): granted now. */
    private fun finishUnfinishedPurchases() {
        if (!playBilling || !cloudStore.signedIn) return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val got = mutableListOf<String>()
            for ((productId, token) in runCatching { billing.unfinished() }.getOrDefault(emptyList())) {
                val p = purchaseFor(productId) ?: continue
                got += grant(p, token, now)
                billing.finish(token)
            }
            if (got.isNotEmpty()) {
                message = "補發之前的購買：" + got.joinToString("、")
                loadDaily()
            }
        }
    }

    /** What a Play product id was for (a gift goes to the friend it was bought for, else to you). */
    private fun purchaseFor(productId: String): Purchase? {
        val base = com.islandsurvival.app.domain.PlayProducts.parse(productId).first
        com.islandsurvival.app.domain.DiamondShop.PACKS.firstOrNull { it.id == base }?.let { return Purchase.Pack(it) }
        com.islandsurvival.app.domain.CoinShop.PACKS.firstOrNull { it.id == base }?.let { return Purchase.Coins(it) }
        com.islandsurvival.app.domain.BundleShop.BUNDLES.firstOrNull { it.id == base }?.let { return Purchase.Bundled(it) }
        return when (base) {
            com.islandsurvival.app.domain.PlayProducts.MEMBERSHIP -> Purchase.Membership
            MonthlyPass.PREMIUM_PRODUCT -> Purchase.PassPremium
            com.islandsurvival.app.domain.PlayProducts.GIFT_MEMBERSHIP, com.islandsurvival.app.domain.PlayProducts.GIFT_PASS -> {
                val kind = if (base == com.islandsurvival.app.domain.PlayProducts.GIFT_PASS) com.islandsurvival.app.domain.GiftKind.PASS else com.islandsurvival.app.domain.GiftKind.MEMBERSHIP
                val intent = uiPrefs.giftIntent.split('|')
                if (intent.size == 3 && intent[1] == kind.name) {
                    uiPrefs.giftIntent = ""
                    Purchase.Gift(com.islandsurvival.app.domain.Friend(intent[0], null, intent[2], null, 1, "accepted", false, false, false, null), kind)
                } else if (kind == com.islandsurvival.app.domain.GiftKind.PASS) {
                    Purchase.PassPremium
                } else {
                    Purchase.Membership
                }
            }
            else -> null
        }
    }

    fun claimNewbie() = viewModelScope.launch {
        if (repo.claimNewbieReward(System.currentTimeMillis())) {
            Sounds.play(Sfx.CHEST)
            message = "新手任務完成！休息券、鑽石、金幣和道具都收下了"
        }
        loadDaily()
    }

    /** Members skip the ad; everyone else watches it (a dialog stands in for it in the test build). */
    fun watchAd() {
        if (subscribed()) finishAd() else showAd = true
    }

    fun cancelAd() {
        showAd = false
    }

    fun finishAd() = viewModelScope.launch {
        showAd = false
        val mult = if (subscribed()) 2 else 1
        if (repo.claimAdReward(LocalDate.now(), System.currentTimeMillis())) {
            Sounds.play(Sfx.COIN)
            message = "廣告獎勵：金幣 +${AdReward.COINS * mult}、開拓旗 +${AdReward.FLAGS * mult}"
        }
        loadDaily()
    }

    fun claimMemberDaily() = viewModelScope.launch {
        if (repo.claimMemberDaily(LocalDate.now(), System.currentTimeMillis())) {
            Sounds.play(Sfx.CHEST)
            message = "會員禮包已放進背包"
        }
        loadDaily()
    }

    fun now(): TimeReading = time.now()
    fun usageSettingsIntent() = usage.settingsIntent()

    fun onResume() {
        Reminders.dismissHunger(getApplication())
        refreshPermissions()
        onboarded = uiPrefs.onboarded
        if (ready) {
            refresh()
            refreshDaily()
            viewModelScope.launch { applyHunger() }
        }
        autoCheckForUpdate()
        collectFromFriends()
    }

    fun refreshPermissions() {
        hasUsageAccess = usage.hasAccess()
        canNotify = FocusNotifications.canNotify(getApplication())
        blockerPlan = BlockerSetup.plan(getApplication())
        blockerEnabled = blockerPlan.ready
        // A permission granted mid-session (or with sleep mode on) switches the guard on right away.
        FocusGuard.sync(getApplication())
    }

    fun openBlockerStep(step: BlockerStep) = BlockerSetup.open(getApplication(), step)

    fun updateSound(v: Boolean) {
        uiPrefs.sound = v
        soundOn = v
        if (v) Sounds.play(Sfx.COIN)
    }

    /** First-launch permission setup finished (or skipped). */
    fun finishOnboarding() {
        uiPrefs.onboarded = true
        onboarded = true
        refreshPermissions()
        // A brand-new island opens with the story (ending in naming it), then the tour.
        val fresh = (player.value?.xp ?: 0) == 0 && com.islandsurvival.app.domain.StoryChapter.INTRO.name !in uiPrefs.storySeen
        if (fresh) {
            tutorialAfterStory = true
            story = com.islandsurvival.app.domain.StoryChapter.INTRO
        } else {
            startTutorial()
        }
    }

    // ---- Story --------------------------------------------------------------------------

    /** The chapter being shown (opening, a level chapter or the ending), or null. */
    var story by mutableStateOf<com.islandsurvival.app.domain.StoryChapter?>(null); private set
    private val storyQueue = ArrayDeque<com.islandsurvival.app.domain.StoryChapter>()
    private var tutorialAfterStory = false

    /** Level chapters reached by a settlement: shown once, after the level-up celebration. */
    private fun queueStories(chapters: List<com.islandsurvival.app.domain.StoryChapter>) {
        val seen = uiPrefs.storySeen
        // Every chapter reached plays, in order (a jump of several levels plays them one after
        // another); each can be skipped and watched again from settings.
        chapters.filter { it.name !in seen && it !in storyQueue && it != story }.forEach { storyQueue.addLast(it) }
        if (story == null) story = storyQueue.removeFirstOrNull()
    }

    /** Watch a chapter again (settings). */
    fun replayStory(chapter: com.islandsurvival.app.domain.StoryChapter) {
        story = chapter
    }

    fun finishStory() {
        story?.let { uiPrefs.storySeen = uiPrefs.storySeen + it.name }
        story = storyQueue.removeFirstOrNull()
        if (story == null && tutorialAfterStory) {
            tutorialAfterStory = false
            startTutorial()
        }
    }

    /** Chapters this island has reached (for replaying from settings). */
    fun unlockedStories(): List<com.islandsurvival.app.domain.StoryChapter> =
        com.islandsurvival.app.domain.StoryChapter.unlocked(player.value?.let { Progression.levelFor(it.xp) } ?: 1)

    /** Picking a colour theme turns dynamic colour off, so the choice shows right away. */
    fun selectPalette(p: ThemePalette) {
        uiPrefs.palette = p.name
        palette = p
        updateDynamicColor(false)
    }

    fun updateDynamicColor(v: Boolean) {
        uiPrefs.dynamicColor = v
        dynamicColor = v
    }

    /** Test tool: set the island's level directly. */
    fun setLevel(level: Int) = viewModelScope.launch {
        val target = level.coerceIn(1, Progression.MAX_LEVEL)
        val from = player.value?.let { Progression.levelFor(it.xp) }
        repo.setLevel(level)
        if (from != null && target > from) {
            // Same celebration as a real level-up, without gifts (the test tool doesn't pay them).
            levelUp = LevelUpUi.of(Progression.xpForLevel(from), Progression.xpForLevel(target), withGifts = false)
            Sounds.play(Sfx.LEVEL_UP)
            queueStories(com.islandsurvival.app.domain.StoryChapter.reached(from, target))
        } else {
            message = "等級設為 Lv$target"
        }
        loadDaily()
    }

    fun updateShortSessions(v: Boolean) {
        dev.shortSessions = v
        shortSessions = v && devTools
    }

    // ---- In-app updates (test builds; see platform/Updater.kt) -------------------------

    private val updates = com.islandsurvival.app.platform.UpdateStore(app)
    val inAppUpdate: Boolean get() = com.islandsurvival.app.BuildConfig.IN_APP_UPDATE
    var updateTokenSet by mutableStateOf(updates.token != null); private set
    var update by mutableStateOf<UpdateState>(UpdateState.Idle); private set
    private var updateJob: kotlinx.coroutines.Job? = null
    private var announcedUpdateTag: String? = null

    private fun releases(): com.islandsurvival.app.platform.GitHubReleases? = updates.token?.let {
        com.islandsurvival.app.platform.GitHubReleases(com.islandsurvival.app.BuildConfig.UPDATE_REPO, it)
    }

    fun saveUpdateToken(token: String) {
        updates.token = token
        updateTokenSet = updates.token != null
        if (updateTokenSet) checkForUpdate(manual = true)
    }

    fun clearUpdateToken() {
        updateJob?.cancel()
        updates.token = null
        updateTokenSet = false
        update = UpdateState.Idle
    }

    /** Looks for a newer pre-release. Automatic checks are quiet unless one is found. */
    fun checkForUpdate(manual: Boolean) {
        if (!inAppUpdate || updateJob?.isActive == true) return
        val gh = releases() ?: return
        val current = com.islandsurvival.app.platform.AppVersion.parse(com.islandsurvival.app.BuildConfig.VERSION_NAME) ?: return
        updateJob = viewModelScope.launch {
            if (manual) update = UpdateState.Checking
            val result = runCatching { withContext(Dispatchers.IO) { gh.releases() } }
            updates.lastCheckMs = System.currentTimeMillis()
            result.onSuccess { list ->
                val newer = com.islandsurvival.app.platform.UpdateRules.newer(list, current)
                update = if (newer != null) UpdateState.Available(newer) else UpdateState.UpToDate
                // Told once per new version per launch, not on every return to the app.
                if (newer != null && !manual && newer.tag != announcedUpdateTag) {
                    announcedUpdateTag = newer.tag
                    message = "有新版本 ${newer.version}：到「設定 → 關於」更新"
                }
            }.onFailure { e ->
                if (manual) update = UpdateState.Failed(e.message ?: "連不上 GitHub，請檢查網路")
            }
        }
    }

    private fun autoCheckForUpdate() {
        if (inAppUpdate && updateTokenSet &&
            com.islandsurvival.app.platform.UpdateRules.shouldAutoCheck(updates.lastCheckMs, System.currentTimeMillis())
        ) checkForUpdate(manual = false)
    }

    /** Downloads the release found by [checkForUpdate], then opens the installer. */
    fun downloadUpdate() {
        val release = (update as? UpdateState.Available)?.release ?: return
        val gh = releases() ?: return
        updateJob = viewModelScope.launch {
            update = UpdateState.Downloading(release, 0f)
            val dir = com.islandsurvival.app.platform.ApkInstaller.updatesDir(getApplication())
            runCatching {
                withContext(Dispatchers.IO) {
                    var shown = -1f
                    gh.download(release, dir) { p ->
                        // Every 1% is plenty for a progress bar.
                        if (p - shown >= 0.01f || p >= 1f) {
                            shown = p
                            viewModelScope.launch(Dispatchers.Main) { if (update is UpdateState.Downloading) update = UpdateState.Downloading(release, p) }
                        }
                    }
                }
            }.onSuccess { file ->
                update = UpdateState.Ready(release, file)
                installUpdate()
            }.onFailure { e ->
                if (e is kotlinx.coroutines.CancellationException) throw e
                update = UpdateState.Failed(e.message ?: "下載失敗，請再試一次")
            }
        }
    }

    /** Opens the system installer, or first the "install unknown apps" page when it's still off. */
    fun installUpdate() {
        val ready = update as? UpdateState.Ready ?: return
        val ctx: android.content.Context = getApplication()
        if (!com.islandsurvival.app.platform.ApkInstaller.canInstall(ctx)) {
            message = "請允許「孤島求生」安裝應用程式，回來後再按一次「安裝」"
            com.islandsurvival.app.platform.ApkInstaller.openInstallPermission(ctx)
            return
        }
        runCatching { com.islandsurvival.app.platform.ApkInstaller.install(ctx, ready.file) }
            .onFailure { update = UpdateState.Failed("打不開安裝程式：${it.message}") }
    }

    /** The level-up celebration on screen, if any (set when a settlement reaches a new level). */
    var levelUp by mutableStateOf<LevelUpUi?>(null)

    fun dismissLevelUp() {
        levelUp = null
    }

    /** Seven taps on the version line show the test tools. */
    fun tapVersion() {
        if (devTools || !com.islandsurvival.app.BuildConfig.DEV_TOOLS) return
        versionTaps++
        if (versionTaps >= 7) {
            versionTaps = 0
            dev.toolsVisible = true
            devTools = true
            shortSessions = dev.shortSessions
            message = "已顯示測試工具"
        }
    }

    /** Hides the test tools again and turns the 1-minute session off. */
    fun hideDevTools() {
        dev.toolsVisible = false
        dev.shortSessions = false
        devTools = false
        shortSessions = false
    }

    /** Replaces the island with a cloud save's JSON. False when it couldn't. */
    private suspend fun applySave(json: String): Boolean {
        val app = getApplication<Application>()
        var imported = false
        sessionLock.withLock {
            if (repo.activeSession() != null) {
                message = "專注進行中，結束後再換存檔"
                return@withLock
            }
            when (val result = withContext(Dispatchers.IO) { Backup.import(GameDatabase.get(app), app, json) }) {
                is Backup.ImportResult.Failed -> message = result.reason
                Backup.ImportResult.Ok -> {
                    reloadPrefs()
                    exitBuildMode()
                    route = Route.Tabs
                    tab = Tab.ISLAND
                    imported = true
                }
            }
        }
        if (imported) {
            FocusGuard.sync(app)
            refresh()
            loadDaily()
            Reminders.rescheduleHunger(app)
        }
        return imported
    }

    // ---- Account and cloud save (Supabase) -------------------------------------------

    /** The sign-in page is up (app start with nobody signed in). */
    var showLogin by mutableStateOf(false); private set

    /** 先不登入: play on this phone only (asked again next time the app starts). */
    fun skipLogin() {
        showLogin = false
        afterLogin()
    }

    /** Signed in (or skipped): a brand-new island now gets the opening story, then the permissions. */
    private fun afterLogin() = viewModelScope.launch {
        val p = repo.currentPlayer()
        val fresh = p == null || p.xp == 0
        if (!uiPrefs.onboarded && fresh && com.islandsurvival.app.domain.StoryChapter.INTRO.name !in uiPrefs.storySeen && story == null) {
            story = com.islandsurvival.app.domain.StoryChapter.INTRO
        }
    }

    /** A successful sign-in from the sign-in page moves on. */
    private fun leaveLoginPage() {
        if (!showLogin) return
        showLogin = false
        // The account has an island: let the player choose first (the story only plays for a
        // brand-new island, which taking the account's island isn't).
        if (cloudConflict != null) afterChoice = true else afterLogin()
    }

    /** The opening (story, permissions) waits for the account/phone choice. */
    private var afterChoice = false

    private fun choiceMade() {
        if (afterChoice) {
            afterChoice = false
            afterLogin()
        }
    }

    private val cloudStore = com.islandsurvival.app.platform.CloudStore(app)
    private val cloud = com.islandsurvival.app.platform.CloudClient(cloudStore)
    val cloudConfigured: Boolean get() = com.islandsurvival.app.platform.CloudConfig.configured
    val googleReady: Boolean get() = com.islandsurvival.app.platform.CloudConfig.googleReady
    var cloudSignedIn by mutableStateOf(cloudStore.signedIn); private set

    // ---- Friends (0.47.0; server side: docs/supabase/friends.sql) -----------------------

    var friends by mutableStateOf<List<com.islandsurvival.app.domain.Friend>>(emptyList()); private set
    var friendsLoading by mutableStateOf(false); private set
    var friendsError by mutableStateOf<String?>(null); private set
    /** The friend whose island is open on the visit page, and the island once loaded. */
    var visiting by mutableStateOf<com.islandsurvival.app.domain.Friend?>(null); private set
    var visitIsland by mutableStateOf<com.islandsurvival.app.domain.VisitedIsland?>(null); private set
    var visitError by mutableStateOf<String?>(null); private set
    private var friendsBusy = false

    private fun friendError(e: Throwable): String =
        com.islandsurvival.app.domain.FriendErrors.message((e as? com.islandsurvival.app.platform.CloudException)?.code ?: (e.message ?: "error"))

    /** Runs one friends call with the loading flag and a readable error. */
    private fun friendTask(block: suspend () -> Unit) {
        if (friendsBusy) return
        friendsBusy = true
        friendsLoading = true
        viewModelScope.launch {
            try {
                block()
                friendsError = null
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                friendsError = friendError(e)
                message = friendsError
            } finally {
                friendsBusy = false
                friendsLoading = false
            }
        }
    }

    fun loadFriends() {
        if (!cloudConfigured || !cloudStore.signedIn) return
        friendTask { friends = cloud.listFriends() }
    }

    fun addFriend(username: String) {
        val name = username.trim()
        if (name.isEmpty()) return
        friendTask {
            message = when (cloud.sendFriendRequest(name)) {
                "accepted" -> "你們成為好友了"
                "already" -> "已經是好友，或邀請還在等對方回覆"
                else -> "已送出好友邀請，等對方接受"
            }
            friends = cloud.listFriends()
        }
    }

    fun answerFriend(f: com.islandsurvival.app.domain.Friend, accept: Boolean) = friendTask {
        cloud.respondFriendRequest(f.userId, accept)
        message = if (accept) "你和 ${f.name} 成為好友了" else "已拒絕邀請"
        friends = cloud.listFriends()
    }

    fun removeFriend(f: com.islandsurvival.app.domain.Friend) = friendTask {
        cloud.removeFriend(f.userId)
        message = if (f.accepted) "已解除好友" else "已取消邀請"
        friends = cloud.listFriends()
    }

    // ---- Leaderboard and friends' focus records (0.53.0; server side: docs/supabase/social.sql) ----

    var leaderBy by mutableStateOf(com.islandsurvival.app.domain.LeaderBy.LEVEL); private set
    /** The board as last read (null while loading). */
    var leaderRows by mutableStateOf<List<com.islandsurvival.app.domain.LeaderRow>?>(null); private set
    var leaderError by mutableStateOf<String?>(null); private set

    fun openLeaderboard() {
        route = Route.Leaderboard
        loadLeaderboard(leaderBy)
    }

    fun loadLeaderboard(by: com.islandsurvival.app.domain.LeaderBy) {
        leaderBy = by
        leaderRows = null
        leaderError = null
        if (!cloudConfigured || !cloudStore.signedIn) {
            leaderError = "登入後就能看排行榜"
            leaderRows = emptyList()
            return
        }
        viewModelScope.launch {
            runCatching { cloud.leaderboard(by) }
                .onSuccess { if (leaderBy == by) leaderRows = it }
                .onFailure { if (leaderBy == by) { leaderError = friendError(it); leaderRows = emptyList() } }
        }
    }

    /** Tests: the board as if read from the server. */
    @androidx.annotation.VisibleForTesting
    internal fun openLeaderboardForTest(rows: List<com.islandsurvival.app.domain.LeaderRow>) {
        leaderRows = rows
        leaderError = null
        route = Route.Leaderboard
    }

    /** The friend whose focus record is open, and the record once loaded. */
    var focusFriend by mutableStateOf<com.islandsurvival.app.domain.Friend?>(null); private set
    var friendFocus by mutableStateOf<com.islandsurvival.app.domain.FocusShare?>(null); private set
    var friendFocusLoading by mutableStateOf(false); private set
    var friendFocusError by mutableStateOf<String?>(null); private set

    fun openFriendFocus(f: com.islandsurvival.app.domain.Friend) {
        focusFriend = f
        friendFocus = null
        friendFocusError = null
        friendFocusLoading = true
        route = Route.FriendFocus
        viewModelScope.launch {
            runCatching { cloud.friendFocus(f.userId) }
                .onSuccess { friendFocus = it }
                .onFailure { friendFocusError = friendError(it) }
            friendFocusLoading = false
        }
    }

    /** Tests: a friend's record as if read from the server. */
    @androidx.annotation.VisibleForTesting
    internal fun openFriendFocusForTest(f: com.islandsurvival.app.domain.Friend, share: com.islandsurvival.app.domain.FocusShare?) {
        focusFriend = f
        friendFocus = share
        friendFocusError = null
        friendFocusLoading = false
        route = Route.FriendFocus
    }

    fun closeFriendFocus() {
        focusFriend = null
        friendFocus = null
        route = Route.Tabs
    }

    /** Shares this player's focus record with friends (after each cloud save). */
    private suspend fun shareFocus() {
        val share = com.islandsurvival.app.domain.FocusShareRules.build(
            sessionRecords.value, LocalDate.now(), java.time.ZoneId.systemDefault(), daily?.goal ?: com.islandsurvival.app.domain.DailyRules.DEFAULT_GOAL,
        )
        runCatching { cloud.shareFocus(share) }
    }

    // ---- Gifts (0.52.0): free ones once a day, paid ones any number ------------------------

    /** The friend the gift page is open for. */
    var giftTo by mutableStateOf<com.islandsurvival.app.domain.Friend?>(null); private set
    /** Whether today's free gift is still unsent (null while asking the server). */
    var freeGiftLeft by mutableStateOf<Boolean?>(null); private set
    /** What the last free gift held, shown on the gift page once it went out. */
    var giftSent by mutableStateOf<List<String>?>(null); private set

    fun giftPrice(kind: com.islandsurvival.app.domain.GiftKind): Int =
        if (kind == com.islandsurvival.app.domain.GiftKind.MEMBERSHIP) Subscription.PRICE_TWD else MonthlyPass.PREMIUM_PRICE_TWD

    fun openGift(f: com.islandsurvival.app.domain.Friend) {
        giftTo = f
        giftSent = null
        route = Route.Gift
        viewModelScope.launch {
            freeGiftLeft = null
            freeGiftLeft = runCatching { cloud.freeGiftLeft() }.getOrDefault(true)
            retryPendingGifts()
        }
    }

    /** Tests: opens the gift page without asking the server. */
    @androidx.annotation.VisibleForTesting
    internal fun openGiftForTest(f: com.islandsurvival.app.domain.Friend) {
        giftTo = f
        giftSent = null
        freeGiftLeft = true
        route = Route.Gift
    }

    fun closeGift() {
        giftTo = null
        giftSent = null
        route = Route.Tabs
    }

    /**
     * Today's free gift for [f]: coins or diamonds ([amount]), or a pack of
     * [com.islandsurvival.app.domain.GiftRules.PACK_SIZE] random things from the bag.
     * Taken from you first, put back if sending fails.
     */
    fun sendFreeGift(f: com.islandsurvival.app.domain.Friend, kind: com.islandsurvival.app.domain.GiftKind, amount: Int = 0) = friendTask {
        val now = System.currentTimeMillis()
        val g = when (kind) {
            com.islandsurvival.app.domain.GiftKind.PACK -> {
                val items = com.islandsurvival.app.domain.GiftRules.drawPack(this.items.value)
                    ?: run { message = "背包裡的道具不到 ${com.islandsurvival.app.domain.GiftRules.PACK_SIZE} 樣"; return@friendTask }
                com.islandsurvival.app.domain.FriendGift(0, "", kind, items.sumOf { it.second }, items)
            }
            com.islandsurvival.app.domain.GiftKind.COINS, com.islandsurvival.app.domain.GiftKind.DIAMONDS ->
                com.islandsurvival.app.domain.FriendGift(0, "", kind, amount)
            else -> return@friendTask
        }
        if (!repo.takeForGift(g, now)) {
            message = "${kind.label}不夠"
            return@friendTask
        }
        try {
            cloud.sendGift(f.userId, g)
        } catch (e: Exception) {
            repo.refundGift(g, now)
            if (friendError(e) == com.islandsurvival.app.domain.FriendErrors.message("gift_limit")) freeGiftLeft = false
            throw e
        }
        freeGiftLeft = false
        giftSent = g.lines()
        Sounds.play(Sfx.COIN)
        message = "已送給 ${f.name}"
    }

    /** A membership or pass for [f]: paid on the checkout page, then sent. */
    fun buyGift(f: com.islandsurvival.app.domain.Friend, kind: com.islandsurvival.app.domain.GiftKind) {
        if (kind.paid) requestPurchase(Purchase.Gift(f, kind))
    }

    /** Sends a paid gift; kept to send again when the server can't be reached. */
    private suspend fun sendPaidGift(to: String, kind: com.islandsurvival.app.domain.GiftKind, token: String): Boolean {
        val entry = "$to|${kind.name}|$token"
        uiPrefs.pendingGifts = uiPrefs.pendingGifts + entry
        return trySendPending(entry)
    }

    private suspend fun trySendPending(entry: String): Boolean {
        val (to, kindName, token) = entry.split('|', limit = 3).takeIf { it.size == 3 } ?: run {
            uiPrefs.pendingGifts = uiPrefs.pendingGifts - entry
            return false
        }
        val kind = runCatching { com.islandsurvival.app.domain.GiftKind.valueOf(kindName) }.getOrNull()
        val done = kind == null || runCatching {
            cloud.sendGift(to, com.islandsurvival.app.domain.FriendGift(0, "", kind, 1), token)
        }.fold(
            onSuccess = { true },
            // Already on the server (an earlier try went through), or no longer friends: nothing to resend.
            onFailure = { e -> (e as? com.islandsurvival.app.platform.CloudException)?.code?.let { "gift_sent" in it || "not_friends" in it } == true },
        )
        if (done) uiPrefs.pendingGifts = uiPrefs.pendingGifts - entry
        return done && kind != null
    }

    private suspend fun retryPendingGifts() {
        uiPrefs.pendingGifts.forEach { trySendPending(it) }
    }

    fun visitFriend(f: com.islandsurvival.app.domain.Friend) {
        visiting = f
        visitIsland = null
        visitError = null
        route = Route.Visit
        viewModelScope.launch {
            runCatching { cloud.visitIsland(f.userId) }
                .onSuccess { visitIsland = it }
                .onFailure { visitError = friendError(it) }
        }
    }

    /** Tests: opens the visit page on an island given directly (no server). */
    @androidx.annotation.VisibleForTesting
    internal fun openVisitForTest(f: com.islandsurvival.app.domain.Friend, island: com.islandsurvival.app.domain.VisitedIsland) {
        visiting = f
        visitIsland = island
        visitError = null
        route = Route.Visit
    }

    /** Leaves the visit: back to the friends page, or ([home]) to your own island. */
    fun closeVisit(home: Boolean = false) {
        visiting = null
        visitIsland = null
        route = Route.Tabs
        if (home) selectTab(Tab.ISLAND)
    }

    /** Gifts and friends' buildings waiting on the server: taken in when the app comes up. */
    private fun collectFromFriends() {
        if (!cloudConfigured || !cloudStore.signedIn) return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            retryPendingGifts()
            val gifts = runCatching { cloud.claimGifts() }.getOrDefault(emptyList())
            val got = gifts.filter { repo.receiveGift(it, now) }
            val built = runCatching { cloud.claimContributions() }.getOrDefault(emptyList())
            var placed = 0
            var bagged = 0
            built.forEach {
                when (repo.applyContribution(it, now)) {
                    com.islandsurvival.app.data.GameRepository.ContributionResult.PLACED -> placed++
                    com.islandsurvival.app.data.GameRepository.ContributionResult.TO_BAG -> bagged++
                    else -> Unit
                }
            }
            val lines = buildList {
                if (got.isNotEmpty()) add("收到 ${got.map { it.from }.distinct().joinToString("、")} 的禮物：" + got.flatMap { it.lines() }.joinToString("、"))
                got.forEach { g -> note(com.islandsurvival.app.domain.InboxKind.GIFT, "收到 ${g.from} 的禮物", g.lines().joinToString("、")) }
                if (placed + bagged > 0) add("${built.map { it.from }.distinct().joinToString("、")} 幫你蓋了 ${placed + bagged} 棟建築" + (if (bagged > 0) "（$bagged 棟原位置被佔用，放進背包）" else ""))
            }
            if (lines.isNotEmpty()) {
                Sounds.play(Sfx.ITEM)
                message = lines.joinToString("\n")
                refresh()
            }
        }
    }

    /** The account's 身份組 (DEFAULT when not signed in). */
    var role by mutableStateOf(com.islandsurvival.app.domain.Role.from(cloudStore.role)); private set

    /** A quest's coins at the island's level (quests pay more as the island grows). */
    fun questCoins(base: Int): Int = com.islandsurvival.app.domain.LevelScale.coins(base, Progression.levelFor(player.value?.xp ?: 0))

    /** The island owner (主角) as the player dressed them. */
    var avatar by mutableStateOf(com.islandsurvival.app.domain.Avatar.decode(uiPrefs.avatar)); private set

    fun updateAvatar(a: com.islandsurvival.app.domain.Avatar) {
        avatar = a
        uiPrefs.avatar = a.encode()
    }

    /** An amount as shown: admins have everything without limit, so theirs read 「無限」. */
    fun amount(n: Int): String = if (role.unlimited) "無限" else formatAmount(n)

    /** Admins' announcements, newest first (the last ones read, so they show offline too). */
    var announcements by mutableStateOf(com.islandsurvival.app.platform.CloudClient.parseAnnouncements(cloudStore.announcements)); private set

    // ---- Crash reports (0.54.0; server side: docs/supabase/crash_reports.sql) ----------------

    var crashUpload by mutableStateOf(uiPrefs.crashUpload); private set

    fun updateCrashUpload(on: Boolean) {
        uiPrefs.crashUpload = on
        crashUpload = on
    }

    /** Sends crashes saved on this phone that haven't been sent yet (anonymous; off in 設定 → 關於). */
    private fun uploadCrashes() {
        if (!cloudConfigured || !uiPrefs.crashUpload) return
        viewModelScope.launch {
            val app = getApplication<Application>()
            val pending = withContext(Dispatchers.IO) { com.islandsurvival.app.platform.CrashLog.pending(app, uiPrefs.crashesSent) }
            for ((name, text) in pending) {
                val ok = runCatching {
                    cloud.reportCrash(com.islandsurvival.app.BuildConfigInfo.versionName(app), com.islandsurvival.app.platform.CrashLog.device, text)
                }.isSuccess
                if (!ok) break // offline or not set up yet: try again next start
                uiPrefs.crashesSent = uiPrefs.crashesSent + name
            }
        }
    }

    // ---- 信箱 (0.53.0): announcements and the game's notes, the newest 20 kept --------------

    var inbox by mutableStateOf(uiPrefs.inbox); private set
    /** The announcement popped up now (confirming it moves on to the next). */
    var popupAnnouncement by mutableStateOf<com.islandsurvival.app.domain.Announcement?>(null); private set
    private var popupQueue: List<com.islandsurvival.app.domain.Announcement> = emptyList()

    private fun saveInbox(list: List<com.islandsurvival.app.domain.InboxMessage>) {
        inbox = list
        uiPrefs.inbox = list
    }

    /** Leaves a note in the 信箱 (gifts received, reminders). */
    fun note(kind: com.islandsurvival.app.domain.InboxKind, title: String, body: String) {
        val now = System.currentTimeMillis()
        saveInbox(com.islandsurvival.app.domain.Inbox.add(inbox, com.islandsurvival.app.domain.InboxMessage("note:$now:${title.hashCode()}", kind, title, body, now)))
    }

    fun readInbox(id: String) = saveInbox(com.islandsurvival.app.domain.Inbox.markRead(inbox, id))

    fun readAllInbox() = saveInbox(com.islandsurvival.app.domain.Inbox.markAllRead(inbox))

    /** Announcements go into the 信箱; ones never confirmed pop up (the newest few). */
    private fun syncAnnouncements() {
        val now = System.currentTimeMillis()
        val seen = uiPrefs.announcementsSeen.mapNotNull { it.toLongOrNull() }.toSet()
        var list = inbox
        announcements.forEach { a ->
            list = com.islandsurvival.app.domain.Inbox.add(
                list,
                com.islandsurvival.app.domain.InboxMessage(
                    com.islandsurvival.app.domain.Inbox.announcementId(a.id), com.islandsurvival.app.domain.InboxKind.ANNOUNCEMENT,
                    a.title, a.body, com.islandsurvival.app.domain.Inbox.timeOf(a.createdAt, now), read = a.id in seen,
                ),
            )
        }
        saveInbox(list)
        if (popupAnnouncement != null) return
        popupQueue = com.islandsurvival.app.domain.Inbox.popups(announcements, seen)
        // Older ones beyond the few shown don't pop up later either; they wait in the 信箱.
        val skipped = announcements.filter { it.id !in seen && popupQueue.none { q -> q.id == it.id } }
        if (skipped.isNotEmpty()) uiPrefs.announcementsSeen = uiPrefs.announcementsSeen + skipped.map { it.id.toString() }
        popupAnnouncement = popupQueue.firstOrNull()
    }

    /** Tests: announcements as if just read from the server. */
    @androidx.annotation.VisibleForTesting
    internal fun announcementsForTest(list: List<com.islandsurvival.app.domain.Announcement>) {
        announcements = list
        syncAnnouncements()
    }

    /** 確認: this announcement won't pop up again (it stays in the 信箱). */
    fun confirmAnnouncement() {
        val a = popupAnnouncement ?: return
        uiPrefs.announcementsSeen = uiPrefs.announcementsSeen + a.id.toString()
        readInbox(com.islandsurvival.app.domain.Inbox.announcementId(a.id))
        popupQueue = popupQueue.filter { it.id != a.id }
        popupAnnouncement = popupQueue.firstOrNull()
    }

    /** Your 玩家 ID (friends search for it); null until set or read. */
    var myUsername by mutableStateOf<String?>(null); private set

    /** Just signed in to an account without a 玩家 ID: the page asking for one is up. */
    var askPlayerId by mutableStateOf(false); private set

    fun skipPlayerId() {
        askPlayerId = false
    }

    /** Tests: the page shown after signing up to an account without a 玩家 ID. */
    @androidx.annotation.VisibleForTesting
    internal fun askPlayerIdForTest() {
        askPlayerId = true
    }

    fun setUsername(raw: String, done: () -> Unit) {
        val name = com.islandsurvival.app.domain.AccountRules.cleanUsername(raw)
        if (name == null) {
            message = "玩家 ID 要是 ${com.islandsurvival.app.domain.AccountRules.USERNAME_HINT}"
            return
        }
        cloudTask {
            cloud.setUsername(name)
            myUsername = name
            askPlayerId = false
            message = "玩家 ID 已設定：$name"
            done()
        }
    }

    /** 禮包碼: checked by the server (once per account), then given here. */
    fun redeemGiftCode(raw: String, done: () -> Unit) {
        val code = com.islandsurvival.app.domain.GiftCodeRules.clean(raw)
        if (code == null) {
            message = "禮包碼是 4～32 個英文字母、數字、- 或 _"
            return
        }
        cloudTask {
            val reward = cloud.redeemGiftCode(code)
            if (repo.grantCodeReward(reward, System.currentTimeMillis())) {
                Sounds.play(Sfx.CHEST)
                val lines = reward.lines().joinToString("、").ifBlank { "（沒有內容）" }
                message = "禮包碼兌換成功：$lines"
                note(com.islandsurvival.app.domain.InboxKind.GIFT, "禮包碼 ${reward.code}", lines)
                refresh()
                loadDaily()
            } else {
                message = "這個禮包碼已經在這支手機上兌換過了"
            }
            done()
        }
    }

    /** 推薦碼: your code and how it has done (null until read, or when signed out). */
    var referral by mutableStateOf<com.islandsurvival.app.domain.ReferralStatus?>(null); private set

    /** Reads the referral status and hands out any diamonds it has earned. */
    private suspend fun refreshReferral() {
        if (!cloudStore.signedIn) {
            referral = null
            return
        }
        runCatching {
            val claimed = cloud.claimReferralRewards()
            val status = cloud.referralStatus()
            referral = status
            if (claimed > 0 && status != null && repo.grantReferralDiamonds(claimed, status.claimed, System.currentTimeMillis())) {
                Sounds.play(Sfx.COIN)
                message = "推薦獎勵：鑽石 +$claimed"
                note(com.islandsurvival.app.domain.InboxKind.GIFT, "推薦獎勵", "朋友用了你的推薦碼：鑽石 +$claimed")
            }
        }
    }

    fun setReferralCode(raw: String, done: () -> Unit) {
        val code = com.islandsurvival.app.domain.ReferralRules.cleanCode(raw)
        if (code == null) {
            message = "推薦碼要是 ${com.islandsurvival.app.domain.ReferralRules.CODE_HINT}"
            return
        }
        cloudTask {
            cloud.setReferralCode(code)
            message = "推薦碼已設定：$code"
            refreshReferral()
            done()
        }
    }

    /** Reads the role and the announcements from the server; offline keeps the saved ones. */
    fun refreshRoleAndNews() = viewModelScope.launch {
        if (!cloudConfigured) return@launch
        runCatching { cloud.fetchAnnouncements() }.onSuccess {
            cloudStore.announcements = it
            announcements = com.islandsurvival.app.platform.CloudClient.parseAnnouncements(it)
        }
        syncAnnouncements()
        refreshReferral()
        if (playBilling && cloudStore.signedIn) {
            runCatching { cloud.discountPercent() }.onSuccess { serverPaid = when (it) { 75 -> 0; 80 -> 1; else -> 2 } }
        }
        if (cloudStore.signedIn) {
            runCatching { cloud.myProfile() }.onSuccess { (name, key) ->
                myUsername = name
                cloudStore.role = key
                role = com.islandsurvival.app.domain.Role.from(key)
            }
        } else {
            myUsername = null
        }
        refreshDaily()
    }

    fun postAnnouncement(title: String, body: String, done: () -> Unit) {
        com.islandsurvival.app.domain.AnnouncementRules.problem(title, body)?.let {
            message = it
            return
        }
        cloudTask {
            cloud.postAnnouncement(title.trim(), body.trim())
            message = "公告已發布"
            done()
            refreshRoleAndNews()
        }
    }

    fun deleteAnnouncement(id: Long) = cloudTask {
        cloud.deleteAnnouncement(id)
        message = "公告已刪除"
        refreshRoleAndNews()
    }

    /** The 今日 page's bookmark tab. */
    var todaySection by mutableStateOf(TodaySection.OVERVIEW)

    /** The settings page that is open, or null for the category list. */
    var settingsSection by mutableStateOf<SettingsSection?>(null)
    var cloudLabel by mutableStateOf(cloudStore.label); private set
    var cloudProvider by mutableStateOf(cloudStore.provider); private set
    var cloudLastSync by mutableStateOf(cloudStore.lastSyncMs); private set
    var cloudBusy by mutableStateOf(false); private set
    /** The cloud save that differs from this phone's: the player picks which island to keep. */
    var cloudConflict by mutableStateOf<com.islandsurvival.app.domain.CloudSave?>(null); private set

    private fun refreshCloudState() {
        cloudSignedIn = cloudStore.signedIn
        cloudLabel = cloudStore.label
        cloudProvider = cloudStore.provider
        cloudLastSync = cloudStore.lastSyncMs
    }

    /** Runs a cloud call with the busy flag on and errors turned into a message. */
    private fun cloudTask(block: suspend () -> Unit) {
        if (cloudBusy) return
        cloudBusy = true
        viewModelScope.launch {
            try {
                block()
            } catch (e: com.islandsurvival.app.platform.CloudException) {
                message = com.islandsurvival.app.domain.AccountRules.message(e.code)
            } catch (e: Exception) {
                message = com.islandsurvival.app.domain.AccountRules.message(e.message)
            } finally {
                cloudBusy = false
                refreshCloudState()
            }
        }
    }

    /** [activity] shows Google's account picker. */
    fun signInWithGoogle(activity: android.content.Context, inviteCode: String = "") = cloudTask {
        val (idToken, nonce) = com.islandsurvival.app.platform.GoogleSignIn.idToken(activity) ?: return@cloudTask
        cloud.signInWithGoogle(idToken, nonce)
        message = "已用 Google 登入"
        // A friend's code counts only for a brand-new account; the server says if it's too late.
        if (inviteCode.isNotBlank()) {
            runCatching { cloud.redeemReferral(inviteCode.trim()) }
                .onSuccess { message = "已用 Google 登入，邀請碼已生效" }
                .onFailure { e -> message = "已用 Google 登入，但邀請碼沒有生效：" + com.islandsurvival.app.domain.AccountRules.message((e as? com.islandsurvival.app.platform.CloudException)?.code ?: e.message) }
        }
        afterSignIn()
        // A new account (or one that never picked a 玩家 ID) is asked for it right away.
        runCatching { cloud.myProfile() }.onSuccess { (name, _) ->
            myUsername = name
            askPlayerId = name == null
        }
        leaveLoginPage()
    }

    /** 重設遊戲資料: a fresh island here and in the cloud; the account, friends and codes stay. */
    fun resetAccountData(done: () -> Unit) = cloudTask {
        cloud.resetMyData()
        clearAllData().join()
        message = "遊戲資料已重設，從新的島開始；帳號、好友和推薦碼都還在"
        done()
    }

    /** 刪除帳號: the account and its cloud data go; the island stays on this phone. */
    fun deleteAccount(done: () -> Unit) = cloudTask {
        cloud.deleteAccount()
        cloudConflict = null
        role = com.islandsurvival.app.domain.Role.DEFAULT
        message = "帳號已刪除，雲端資料已清除；這支手機上的島嶼還在"
        done()
    }

    fun signOut() = cloudTask {
        cloud.signOut()
        cloudConflict = null
        role = com.islandsurvival.app.domain.Role.DEFAULT
        referral = null
        myUsername = null
        message = "已登出，島嶼還留在這支手機上"
    }

    /** Right after signing in: upload, download, or ask, depending on both islands. */
    private suspend fun afterSignIn() {
        refreshCloudState()
        refreshRoleAndNews()
        val save = cloud.fetchSave()
        when (com.islandsurvival.app.domain.SyncRules.afterSignIn(cloudStore.syncedRevision, save)) {
            com.islandsurvival.app.domain.FirstSync.UPLOAD -> upload(expected = save?.revision ?: 0)
            com.islandsurvival.app.domain.FirstSync.ASK -> cloudConflict = save
            com.islandsurvival.app.domain.FirstSync.NOTHING -> Unit
        }
    }

    /** Uploads this island; a newer cloud save from another phone opens the choice instead. */
    private suspend fun upload(expected: Long = cloudStore.syncedRevision, quiet: Boolean = false) {
        val app = getApplication<Application>()
        val json = withContext(Dispatchers.IO) {
            Backup.export(GameDatabase.get(app), app, com.islandsurvival.app.BuildConfigInfo.versionName(app), System.currentTimeMillis())
        }
        val stats = repo.achievementStats()
        val db = withContext(Dispatchers.IO) { GameDatabase.get(app).openHelper.readableDatabase.version }
        try {
            val rev = cloud.upload(json, expected, db, com.islandsurvival.app.BuildConfigInfo.versionName(app), stats.level, stats.minutes.toLong(), islandName.ifBlank { null })
            cloudStore.syncedRevision = rev
            cloudStore.lastSyncMs = System.currentTimeMillis()
            if (!quiet) message = "已上傳到雲端"
            shareFocus()
        } catch (e: com.islandsurvival.app.platform.CloudException) {
            if ("save_conflict" in e.code) cloudConflict = cloud.fetchSave() else throw e
        }
    }

    private suspend fun download(save: com.islandsurvival.app.domain.CloudSave) {
        if (applySave(save.data)) {
            cloudStore.syncedRevision = save.revision
            cloudStore.lastSyncMs = System.currentTimeMillis()
            message = "已從雲端載入島嶼"
        }
    }

    fun uploadNow() = cloudTask { upload() }

    fun downloadNow() = cloudTask {
        val save = cloud.fetchSave()
        if (save == null) message = "雲端還沒有存檔" else cloudConflict = save
    }

    /** The choice: keep this phone's island (overwrite the cloud) or the cloud's (overwrite this phone). */
    fun keepThisPhone() = cloudTask {
        val c = cloudConflict ?: return@cloudTask
        cloudConflict = null
        upload(expected = c.revision)
        choiceMade()
    }

    fun keepCloud() = cloudTask {
        val c = cloudConflict ?: return@cloudTask
        cloudConflict = null
        download(c)
        choiceMade()
    }

    fun dismissCloudChoice() {
        cloudConflict = null
        choiceMade()
    }

    /** This phone's island, for the choice dialog: its level and name. */
    fun localSummary(): String {
        val level = player.value?.let { Progression.levelFor(it.xp) } ?: 1
        return "「$shownIslandName」Lv $level"
    }

    /** Leaving the app: back the island up quietly (at most every few minutes). */
    private fun autoUpload() {
        if (!cloudConfigured || !cloudStore.signedIn || cloudBusy || cloudConflict != null) return
        if (System.currentTimeMillis() - cloudStore.lastSyncMs < 5 * 60_000L) return
        cloudBusy = true
        viewModelScope.launch {
            try {
                upload(quiet = true)
            } catch (_: Exception) {
                // Offline or signed out elsewhere: try again next time.
            } finally {
                cloudBusy = false
                refreshCloudState()
            }
        }
    }

    /** Settings that live outside the database, read again after an import. */
    private fun reloadPrefs() {
        dynamicColor = uiPrefs.dynamicColor
        soundOn = uiPrefs.sound
        palette = ThemePalette.from(uiPrefs.palette)
        hungerReminder = uiPrefs.hungerReminder
        islandName = uiPrefs.islandName
        eveningReminder = uiPrefs.eveningReminder
        eveningMinute = uiPrefs.eveningMinute
        Reminders.rescheduleEvening(getApplication())
        focusTag = FocusTag.from(uiPrefs.focusTag)
        sleepEnabled = sleepStore.enabled
        sleepStart = sleepStore.startMin
        sleepEnd = sleepStore.endMin
    }

    fun toast(msg: String) {
        message = msg
    }

    // ---- Focus flow --------------------------------------------------------------------

    /** Re-derives the timer from storage; settles finished sessions (also after a crash). */
    fun refresh() = viewModelScope.launch {
        sessionLock.withLock {
            for (s in repo.unsettledSessions()) settleLocked(s, showResult = true)
            val stored = repo.activeSession()
            if (stored == null) {
                publish(null)
                return@withLock
            }
            val n = FocusEngine.normalize(stored, time.now())
            if (n != stored) repo.saveSession(n)
            if (n.status.isTerminal) settleLocked(n, showResult = true) else publish(n)
        }
    }

    /** Called every second by the running screen. */
    fun tick() {
        val s = active ?: return
        val n = FocusEngine.normalize(s, time.now())
        if (n != s) refresh()
    }

    fun startFocus(minutes: Int) = viewModelScope.launch {
        sessionLock.withLock {
            if (repo.activeSession() != null) return@withLock
            val now = time.now()
            val s = FocusEngine.start(minutes, now)
            val id = repo.insertSession(s, focusTag)
            publish(s.copy(id = id))
            Reminders.cancelHunger(getApplication())
            Sounds.play(Sfx.FOCUS_START)
            buildMode = false
            expandMode = false
            route = Route.Tabs
        }
    }

    fun pause() = mutate { s, now -> FocusEngine.pause(s, now) }

    fun resume() = mutate { s, now -> FocusEngine.resume(s, now) }

    fun abandon() = mutate { s, now -> FocusEngine.abandon(s, now) }

    fun emergencyExit(reason: String) = mutate { s, now -> FocusEngine.emergencyExit(s, now, reason) }

    private fun mutate(op: (FocusSession, TimeReading) -> FocusSession) = viewModelScope.launch {
        sessionLock.withLock {
            // Re-read: the shield may have paused the session while we were in the background.
            val s = repo.activeSession() ?: active ?: return@withLock
            val n = op(FocusEngine.normalize(s, time.now()), time.now())
            repo.saveSession(n)
            if (n.status.isTerminal) settleLocked(n, showResult = true) else publish(n)
        }
    }

    private suspend fun settleLocked(s: FocusSession, showResult: Boolean) {
        val now = time.now()
        val blocked = repo.blockedPackages()
        var monitoring = blocked.isNotEmpty()
        var violations = emptyList<Violation>()
        if (monitoring) {
            val end = s.endWallMs ?: now.wallMs
            val samples = withContext(Dispatchers.IO) {
                usage.query(blocked, s.wallStartMs, maxOf(end, now.wallMs))
            }
            if (samples == null) {
                monitoring = false
            } else {
                violations = ViolationJudge.judge(samples, blocked, s.wallStartMs, end, s.pauses)
            }
        }
        val damagedBefore = repo.damagedTiles.first()
        val xpBefore = player.value?.xp
        val settled = repo.settle(s.id, violations, monitoring, LocalDate.now(), now.wallMs)
        val status = runCatching { FocusStatus.valueOf(settled.status) }.getOrNull()
        val levelGifts = repo.takeLevelUps()
        val levelUpUi = xpBefore?.let { LevelUpUi.of(it, it + (settled.xpGained ?: 0)) }?.with(levelGifts)
        val leveledUp = levelUpUi != null
        if (levelUpUi != null) {
            levelUp = levelUpUi
            queueStories(com.islandsurvival.app.domain.StoryChapter.reached(levelUpUi.from, levelUpUi.to))
        }
        Sounds.play(
            when {
                settled.disaster -> Sfx.FIRE
                leveledUp -> Sfx.LEVEL_UP
                status == FocusStatus.COMPLETED || status == FocusStatus.UNVERIFIED -> Sfx.FOCUS_COMPLETE
                status == FocusStatus.ABANDONED -> Sfx.ABANDON
                else -> Sfx.TAP
            },
        )
        if (settled.disaster) {
            val burned = repo.damagedTiles.first() - damagedBefore
            if (burned.isNotEmpty()) pendingFire = burned
        }
        FocusNotifications.cancelCompletion(getApplication())
        publish(null)
        Reminders.rescheduleHunger(getApplication())
        IslandWidget.updateAll(getApplication())
        loadDaily() // before showing the result, so "today's progress" is already up to date
        if (showResult) route = Route.Result(s.id)
    }

    fun observeSession(id: Long) = repo.observeSession(id)
    fun observeEvents(id: Long) = repo.observeEvents(id)

    /** Sets the running session and tells the blocker what to block until when. */
    private suspend fun publish(s: FocusSession?) {
        active = s
        syncBlocker()
    }

    private suspend fun syncBlocker() {
        FocusSync.apply(getApplication(), active, repo.blockedPackages(), time.now())
    }

    fun appInfoIntent() = BlockerSetup.appInfoIntent(getApplication())

    /** Raw UsageStats view of a session window, to debug detection on a real device. */
    suspend fun diagnose(sessionId: Long): List<String> {
        val s = repo.observeSession(sessionId).first() ?: return listOf("找不到這場紀錄")
        val end = (s.endWallMs ?: System.currentTimeMillis()) + 5 * 60_000L
        val blocked = repo.blockedPackages()
        return withContext(Dispatchers.IO) { usage.diagnose(blocked, s.wallStartMs, end) }
    }

    // ---- Blocked apps ------------------------------------------------------------------

    fun loadInstalledApps() {
        if (installedApps != null) return
        viewModelScope.launch {
            installedApps = withContext(Dispatchers.IO) { InstalledApps.load(getApplication()) }
        }
    }

    fun setBlocked(app: InstalledApp, blocked: Boolean) = viewModelScope.launch {
        repo.setBlocked(app.packageName, app.label, blocked)
        loadDaily()
    }

    private val labelCache = mutableMapOf<String, String>()

    /** The app's name for display (never its package name). */
    fun labelFor(pkg: String): String =
        blockedApps.value.firstOrNull { it.packageName == pkg }?.label?.takeIf { it.isNotBlank() && it != pkg }
            ?: installedApps?.firstOrNull { it.packageName == pkg }?.label
            ?: labelCache.getOrPut(pkg) { InstalledApps.labelOf(getApplication(), pkg) }

    // ---- Build mode --------------------------------------------------------------------

    /** 開拓 lives in the build menu (0.22.0): this opens build mode on that tool. */
    fun enterExpandMode() {
        enterBuildMode()
        selectTool(BuildTool.EXPAND)
    }

    fun exitExpandMode() {
        expandMode = false
        expandUndo.clear()
        expandRedo.clear()
        syncExpandHistory()
    }

    // Undo / redo while expanding: claims made in this expand session, newest last.
    private val expandUndo = ArrayDeque<Tile>()
    private val expandRedo = ArrayDeque<Tile>()
    var canUndoExpand by mutableStateOf(false); private set
    var canRedoExpand by mutableStateOf(false); private set

    private fun syncExpandHistory() {
        canUndoExpand = expandUndo.isNotEmpty()
        canRedoExpand = expandRedo.isNotEmpty()
    }

    /** 上一步: gives back the last claimed tile and its flag. */
    fun undoExpand() = viewModelScope.launch {
        val t = expandUndo.removeLastOrNull() ?: return@launch
        if (repo.unclaimTile(t.x, t.y, System.currentTimeMillis())) {
            expandRedo.addLast(t)
            Sounds.play(Sfx.TAP)
            message = "上一步：收回這塊地，退回 1 面開拓旗"
            loadDaily()
        } else {
            Sounds.play(Sfx.ERROR)
            message = "這塊地已經不能收回了"
        }
        syncExpandHistory()
    }

    /** 下一步: claims the tile that was just undone again. */
    fun redoExpand() = viewModelScope.launch {
        val t = expandRedo.removeLastOrNull() ?: return@launch
        val r = repo.claimTile(t.x, t.y, System.currentTimeMillis())
        if (r.check == ClaimCheck.OK) {
            expandUndo.addLast(t)
            Sounds.play(Sfx.EXPAND)
            message = "下一步：重新開拓這塊地"
            loadDaily()
        } else {
            Sounds.play(Sfx.ERROR)
            message = r.check.message
            expandRedo.clear()
        }
        syncExpandHistory()
    }

    private fun claim(x: Int, y: Int) = viewModelScope.launch {
        val r = repo.claimTile(x, y, System.currentTimeMillis())
        Sounds.play(if (r.check == ClaimCheck.OK) Sfx.EXPAND else Sfx.ERROR)
        if (r.check == ClaimCheck.OK) {
            expandUndo.addLast(Tile(x, y))
            if (expandUndo.size > 50) expandUndo.removeFirst()
            expandRedo.clear() // a new claim starts a new branch
            syncExpandHistory()
        }
        message = if (r.check == ClaimCheck.OK) "開拓了一塊${r.terrain?.label ?: "土地"}！" else r.check.message
        if (r.check == ClaimCheck.OK) loadDaily()
    }

    fun enterBuildMode() {
        expandMode = false
        buildMode = true
        buildTool = BuildTool.PLACE
        movingId = null
        selectedFromBag = false
        paletteCollapsed = false
    }

    fun exitBuildMode() {
        exitExpandMode()
        buildMode = false
        movingId = null
        cancelRepair()
        undoStack.clear()
        redoStack.clear()
        syncBuildHistory()
    }

    /** Picks a building from the bag to place; the menu folds away so the map can be tapped. */
    fun selectBuilding(type: BuildingType, @Suppress("UNUSED_PARAMETER") fromBag: Boolean = true) {
        selectedType = type
        selectedFromBag = true
        paletteCollapsed = true
        message = null
    }

    fun expandPalette() {
        paletteCollapsed = false
    }

    fun selectTool(tool: BuildTool) {
        if (buildTool == BuildTool.EXPAND && tool != BuildTool.EXPAND) exitExpandMode()
        buildTool = tool
        expandMode = tool == BuildTool.EXPAND
        movingId = null
        cancelRepair()
        paletteCollapsed = false
    }

    private fun syncBuildHistory() {
        canUndo = undoStack.isNotEmpty()
        canRedo = redoStack.isNotEmpty()
    }

    /** A new step: remembered for 上一步, and it ends whatever 下一步 had. */
    private fun push(a: BuildStep) {
        undoStack.addLast(a)
        if (undoStack.size > 30) undoStack.removeFirst()
        redoStack.clear()
        syncBuildHistory()
    }

    private fun report(check: PlaceCheck, ok: String? = null) {
        Sounds.play(if (check == PlaceCheck.OK) Sfx.PLACE else Sfx.ERROR)
        message = if (check == PlaceCheck.OK) ok else check.message
    }

    fun onTileTap(x: Int, y: Int) {
        fertilizing?.let { item ->
            viewModelScope.launch {
                val r = repo.useFertilizer(item, x, y)
                Sounds.play(if (r.check == ItemCheck.OK) Sfx.ITEM else Sfx.ERROR)
                message = if (r.check == ItemCheck.OK) "${item.label}恢復了 ${r.restored.size} 塊土地！" else r.check.message
                if (r.check == ItemCheck.OK) fertilizing = null
            }
            return
        }
        if (expandMode) {
            claim(x, y)
            return
        }
        if (!buildMode) return
        // What stands on the tile comes before the floor under it.
        val at = buildings.value.filter { it.covers(x, y) }.minByOrNull { if (it.type.isFloor) 1 else 0 }
        val nowMs = System.currentTimeMillis()
        viewModelScope.launch {
            when (buildTool) {
                BuildTool.PLACE -> {
                    // Only what is in the bag can be built; buying happens in the shop.
                    val type = selectedType
                    val owned = inventory.value[type] ?: 0
                    if (!selectedFromBag) {
                        Sounds.play(Sfx.ERROR)
                        message = "先從選單選一個背包裡的建築"
                        paletteCollapsed = false
                        return@launch
                    }
                    if (owned <= 0) {
                        Sounds.play(Sfx.ERROR)
                        message = "背包裡沒有${type.label}了，到商店購買後再放置"
                        selectedFromBag = false
                        paletteCollapsed = false
                        return@launch
                    }
                    val r = repo.placeCollected(type, x, y, nowMs)
                    if (r.check == PlaceCheck.OK && r.buildingId != null) push(BuildStep.Placed(r.buildingId, type, x, y, type.cost, fromBag = true))
                    if (r.check == PlaceCheck.OK && owned - 1 <= 0) {
                        Sounds.play(Sfx.PLACE)
                        message = "${type.label}放好了，背包裡已經沒有了"
                        selectedFromBag = false
                        paletteCollapsed = false
                    } else {
                        report(r.check)
                    }
                    if (r.check == PlaceCheck.OK) refreshDaily()
                }
                BuildTool.MOVE -> {
                    val moving = movingId
                    if (moving == null) {
                        if (at == null) {
                            message = "先點一個要移動的建築"
                        } else {
                            movingId = at.id
                            message = "選好了，再點目的地（移動免費）"
                        }
                    } else if (at?.id == moving) {
                        movingId = null
                        message = null
                    } else {
                        val from = buildings.value.firstOrNull { it.id == moving }
                        val check = repo.move(moving, x, y)
                        if (check == PlaceCheck.OK && from != null) push(BuildStep.Moved(moving, from.x, from.y, x, y))
                        if (check == PlaceCheck.OK) movingId = null
                        report(check)
                    }
                }
                BuildTool.REMOVE -> {
                    if (at == null) {
                        message = "這格是空的"
                    } else {
                        val check = repo.remove(at.id, nowMs)
                        if (check == PlaceCheck.OK) push(BuildStep.Removed(at.type, x, y, refund = 0))
                        report(check, "${at.type.label}已收回背包")
                    }
                }
                BuildTool.EXPAND -> Unit // taps go to claim() above while expanding
                BuildTool.REPAIR -> {
                    // Step 1: pick the tile and show its price; repairing waits for confirmRepair().
                    if (Tile(x, y) !in damaged.value) {
                        cancelRepair()
                        message = PlaceCheck.NOT_DAMAGED.message
                    } else {
                        repairTarget = Tile(x, y)
                        repairQuote = repo.repairCost(x, y, nowMs)
                    }
                }
            }
        }
    }

    /** Island view (not building): tapping something says what it is. */
    fun inspectTile(x: Int, y: Int) {
        val here = buildings.value.filter { it.covers(x, y) }.minByOrNull { if (it.type.isFloor) 1 else 0 } ?: return
        message = "「${here.type.label}」・${com.islandsurvival.app.domain.BuildingCategory.of(here.type).label}"
    }

    /** The bag building a long-press drag places (build mode, 放置, something picked from the bag). */
    fun dragPlaceType(): BuildingType? =
        if (buildMode && buildTool == BuildTool.PLACE && selectedFromBag && (inventory.value[selectedType] ?: 0) > 0) selectedType else null

    /** A long-press drag dropped [b] on (x, y): moved there (free), with 上一步 like any move. */
    fun dragMove(b: com.islandsurvival.app.domain.PlacedBuilding, x: Int, y: Int) {
        if (!buildMode) return
        viewModelScope.launch {
            val check = repo.move(b.id, x, y)
            if (check == PlaceCheck.OK) push(BuildStep.Moved(b.id, b.x, b.y, x, y))
            movingId = null
            report(check, "${b.type.label}移好了")
        }
    }

    fun cancelRepair() {
        repairTarget = null
        repairQuote = null
    }

    /** Step 2: the player confirmed the price shown for [repairTarget]. */
    fun confirmRepair() = viewModelScope.launch {
        val t = repairTarget ?: return@launch
        val now = System.currentTimeMillis()
        val cost = repo.repairCost(t.x, t.y, now)
        val check = repo.repair(t.x, t.y, now)
        Sounds.play(if (check == PlaceCheck.OK) Sfx.ITEM else Sfx.ERROR)
        message = when (check) {
            PlaceCheck.OK -> "土地修復完成！花了 $cost"
            PlaceCheck.NOT_ENOUGH_COINS, PlaceCheck.NOT_ENOUGH_DIAMONDS -> "${check.message}：修這塊要 $cost"
            else -> check.message
        }
        if (check == PlaceCheck.OK || check == PlaceCheck.NOT_DAMAGED) cancelRepair()
    }

    /** 上一步: reverses the last build step; it can then be redone with [redo]. */
    fun undo() {
        val a = undoStack.removeLastOrNull() ?: return
        val nowMs = System.currentTimeMillis()
        viewModelScope.launch {
            var redoAs: BuildStep? = null
            val check = when (a) {
                is BuildStep.Placed -> {
                    val c = when {
                        a.type.returnsToCollection -> repo.remove(a.id, nowMs)
                        a.fromBag -> repo.returnToBag(a.id)
                        else -> repo.remove(a.id, nowMs)
                    }
                    if (c == PlaceCheck.OK) redoAs = a
                    c
                }
                is BuildStep.Moved -> repo.move(a.id, a.fromX, a.fromY).also { if (it == PlaceCheck.OK) redoAs = a }
                is BuildStep.Removed -> {
                    val r = repo.restore(a.type, a.x, a.y, nowMs)
                    if (r.check == PlaceCheck.OK && r.buildingId != null) redoAs = a.copy(id = r.buildingId)
                    r.check
                }
            }
            redoAs?.let { redoStack.addLast(it) }
            syncBuildHistory()
            report(check, "上一步：已復原")
            if (check == PlaceCheck.OK) refreshDaily()
        }
    }

    /** 下一步: does again the step that [undo] just reversed. */
    fun redo() {
        val a = redoStack.removeLastOrNull() ?: return
        val nowMs = System.currentTimeMillis()
        viewModelScope.launch {
            var again: BuildStep? = null
            val check = when (a) {
                is BuildStep.Placed -> {
                    // Undo put it in the bag or the collection, so it comes back out of there.
                    val fromBag = a.fromBag || a.type.returnsToCollection
                    val r = if (fromBag) repo.placeCollected(a.type, a.x, a.y, nowMs) else repo.place(a.type, a.x, a.y, nowMs)
                    if (r.check == PlaceCheck.OK && r.buildingId != null) again = a.copy(id = r.buildingId, fromBag = fromBag)
                    r.check
                }
                is BuildStep.Moved -> repo.move(a.id, a.toX, a.toY).also { if (it == PlaceCheck.OK) again = a }
                is BuildStep.Removed -> repo.remove(a.id, nowMs).also { if (it == PlaceCheck.OK) again = a.copy(id = 0) }
            }
            if (again != null) {
                undoStack.addLast(again!!)
            } else {
                redoStack.clear() // the island changed under it; the rest can't be replayed either
            }
            syncBuildHistory()
            report(check, "下一步：已重做")
            if (check == PlaceCheck.OK) refreshDaily()
        }
    }

    // ---- Daily -------------------------------------------------------------------------

    /** Rolls the day over (resets today, settles the streak) and rebuilds the "today" card. */
    fun refreshDaily() = viewModelScope.launch { loadDaily() }

    private suspend fun loadDaily() {
        if (role.unlimited) repo.adminTopUp()
        bundlesBought = BundleShop.BUNDLES.associate { it.id to repo.bundlesBought(it) }
        // With Google Play, the server's count wins (reinstalling doesn't bring the first-purchase price back).
        paidBefore = maxOf(repo.paidPurchases(), serverPaid)
        val today = LocalDate.now()
        val before = repo.currentPlayer() ?: return
        val roll = StreakRules.rollover(before.streak, today)
        val p = repo.rolloverDaily(today)
        if (roll.broken) {
            message = "連續天數中斷了（最佳紀錄 ${p.streak.best} 天），今天重新開始！"
        }
        // The streak grows on the first day's quest done (not on a vacation day).
        repo.updateStreak(today, System.currentTimeMillis())?.let { count ->
            message = "完成每日任務，連續 $count 天！" +
                (StreakRules.MILESTONES[count]?.let { "獲得連續里程碑：${it.label}" } ?: "")
        }
        val vacation = repo.onVacation(today)
        newbie = repo.newbieProgress()
        sleepNight = SleepMode.claimableNight(sleepStore)
        sleepClaimed = sleepNight?.let { repo.sleepClaimed(it.night) } ?: true
        adClaimed = repo.adClaimed(today)
        memberDailyClaimed = repo.memberDailyClaimed(today)
        val digest = repo.dayDigest(today)
        val claimed = repo.claimedToday(today)
        daily = DailyUi(
            today = today,
            goal = p.dailyGoalMinutes,
            minutes = p.focusMinutesToday,
            streak = repo.currentPlayer()?.streak ?: p.streak, // after updateStreak
            chestOpened = "chest:$today" in claimed,
            quests = DailyQuests.forDate(today).map {
                QuestUi(DailyQuests.progress(it, digest), "quest:$today:${it.name}" in claimed)
            },
            bonusClaimed = "quest:$today:all" in claimed,
            vacationToday = vacation,
        )
        loadVillage(today)
        loadPass(today)
        IslandWidget.updateAll(getApplication())
    }

    var pass by mutableStateOf<PassUi?>(null); private set

    /** What the last pass claim gave, for the reward dialog. */
    var passReward by mutableStateOf<List<String>?>(null)

    private suspend fun loadPass(today: LocalDate) {
        val month = MonthlyPass.season(today)
        if (subscribed()) repo.markMemberPass(month, System.currentTimeMillis())
        if (role.freePremiumPass) repo.markRolePass(month, System.currentTimeMillis())
        // Admin and Glory get 豪華版 (above); the rewards are still earned tier by tier.
        if (repo.undoAdminFill()) message = "通行證已恢復為實際進度：豪華版照常開通，獎勵要累積點數再領取"
        val week = repo.weekDigest(today)
        val weekClaimed = repo.weeklyClaimed(today)
        pass = PassUi(
            month = month,
            points = repo.passPoints(month),
            premium = repo.passPremium(month),
            freeClaimed = repo.passClaimed(month, false),
            premiumClaimed = repo.passClaimed(month, true),
            daysLeft = MonthlyPass.daysLeft(today),
            goals = WeeklyGoals.forWeek(WeeklyGoals.weekStart(today)).map {
                WeeklyGoalUi(WeeklyGoals.progress(it, week), it.name in weekClaimed)
            },
            daysToRefresh = WeeklyGoals.daysToRefresh(today),
            focusToday = repo.focusPassToday(today),
        )
    }

    fun claimWeeklyGoal(goal: WeeklyGoal) = viewModelScope.launch {
        val today = LocalDate.now()
        if (repo.claimWeeklyGoal(goal, today, System.currentTimeMillis())) {
            Sounds.play(Sfx.COIN)
            message = "週目標完成！通行證點數 +${WeeklyGoals.POINTS}"
        }
        loadPass(today)
    }

    fun claimPassTier(tier: Int, premium: Boolean) = viewModelScope.launch {
        val p = pass ?: return@launch
        val xpBefore = player.value?.xp
        val gift = repo.claimPassTier(p.month, tier, premium, System.currentTimeMillis())
        if (gift != null) showPassGift(gift, xpBefore)
        loadPass(LocalDate.now())
    }

    fun claimAllPass() = viewModelScope.launch {
        val p = pass ?: return@launch
        val xpBefore = player.value?.xp
        val gifts = repo.claimAllPass(p.month, System.currentTimeMillis())
        if (gifts.isNotEmpty()) showPassGift(gifts.reduce { a, b -> a + b }, xpBefore)
        loadPass(LocalDate.now())
    }

    /** The reward dialog, then the level-up celebration if the XP was enough. */
    private fun showPassGift(gift: com.islandsurvival.app.domain.PassGift, xpBefore: Int?) {
        Sounds.play(Sfx.CHEST)
        passReward = gift.lines()
        val levelGifts = repo.takeLevelUps()
        val up = xpBefore?.takeIf { gift.xp > 0 }?.let { LevelUpUi.of(it, it + gift.xp) }?.with(levelGifts)
        if (up != null) {
            levelUp = up
            queueStories(com.islandsurvival.app.domain.StoryChapter.reached(up.from, up.to))
        }
    }

    fun buyPassPremium() = requestPurchase(Purchase.PassPremium)

    fun claimQuest(type: QuestType) = viewModelScope.launch {
        val d = daily ?: return@launch
        if (repo.claimQuest(type, d.today, System.currentTimeMillis())) {
            Sounds.play(Sfx.COIN)
            message = "任務完成！+${type.reward} 金幣"
        }
        refreshDaily()
    }

    fun claimQuestBonus() = viewModelScope.launch {
        val d = daily ?: return@launch
        if (repo.claimQuestBonus(d.today, System.currentTimeMillis())) {
            Sounds.play(Sfx.CHEST)
            message = "今日任務全清！+${questCoins(DailyQuests.ALL_DONE_BONUS)} 金幣"
        }
        refreshDaily()
    }

    fun openChest() = viewModelScope.launch {
        val d = daily ?: return@launch
        chestReward = repo.openChest(d.today, System.currentTimeMillis())
        if (chestReward != null) Sounds.play(Sfx.CHEST)
        refreshDaily()
    }

    fun setDailyGoal(minutes: Int) = viewModelScope.launch {
        repo.setDailyGoal(minutes, LocalDate.now())
        refreshDaily()
    }

    // ---- Settings ----------------------------------------------------------------------

    fun clearAllData() = viewModelScope.launch {
        sessionLock.withLock {
            FocusNotifications.cancelCompletion(getApplication())
            withContext(Dispatchers.IO) { repo.clearAll(System.currentTimeMillis()) }
            dev.clear()
            shortSessions = false
            devTools = false
            publish(null)
            exitBuildMode()
            route = Route.Tabs
            tab = Tab.ISLAND
            message = "所有資料已清除"
        }
        refreshDaily()
        Reminders.rescheduleHunger(getApplication())
    }
}

/** Where the in-app update stands (Settings → App 更新). */
sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val release: com.islandsurvival.app.platform.ReleaseInfo) : UpdateState
    data class Downloading(val release: com.islandsurvival.app.platform.ReleaseInfo, val progress: Float) : UpdateState
    data class Ready(val release: com.islandsurvival.app.platform.ReleaseInfo, val file: java.io.File) : UpdateState
    data class Failed(val reason: String) : UpdateState
}
