package com.islandsurvival.app.ui

import com.islandsurvival.app.domain.tr
import com.islandsurvival.app.domain.Txt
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
import com.islandsurvival.app.domain.isAnimal
import com.islandsurvival.app.domain.BlockerStep
import com.islandsurvival.app.domain.Bundle
import com.islandsurvival.app.domain.BundleShop
import com.islandsurvival.app.domain.ClaimCheck
import com.islandsurvival.app.domain.WorldTile
import com.islandsurvival.app.domain.DailyQuests
import com.islandsurvival.app.domain.QuestProgress
import com.islandsurvival.app.domain.QuestType
import com.islandsurvival.app.domain.MonthlyPass
import com.islandsurvival.app.domain.PassSeasons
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
import com.islandsurvival.app.domain.AdChestRules
import com.islandsurvival.app.domain.AdPrize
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
import kotlinx.coroutines.flow.collectLatest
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
enum class Tab(private val labelText: Txt, val glyph: Glyph, val inBar: Boolean = true) {
    ISLAND(Txt("島嶼", "Island"), Glyph.ISLAND),
    TODAY(Txt("任務", "Quests"), Glyph.TARGET),
    BAG(Txt("背包", "Bag"), Glyph.BACKPACK),
    SHOP(Txt("商店", "Shop"), Glyph.BAG),
    /** 我的 (競賽版): the player, achievements and records; 設定 is a button on it. */
    SETTINGS(Txt("我的", "Me"), Glyph.PERSON),
    FOCUS(Txt("專注", "Focus"), Glyph.HOURGLASS, inBar = false),
    ;

    val label: String get() = labelText.toString()

}

/** Full-screen pages shown above the tabs (no tab bar). */
sealed interface Route {
    data object Tabs : Route
    /** A friend's island (see GameViewModel.visitFriend). */
    data object Visit : Route
    /** Choosing a gift for a friend (see GameViewModel.openGift). */
    data object Gift : Route
    /** [back]: where its back arrow goes (1.0.0: the mine's setup page, or the tabs). */
    data class AppPicker(val from: Tab, val back: Route = Tabs) : Route
    /** 1.0.0: getting ready for the 星期一礦坑 (category, sealed apps) before the clock starts. */
    data object MineSetup : Route
    data class Result(val sessionId: Long) : Route
    /** Simulated payment page for a paid product. */
    data object Checkout : Route
    /** Focus statistics (opened from 今日). */
    data object Stats : Route
    /** Achievements and their rewards. */
    data object Achievements : Route
    /** 1.0.0: 讀書室. */
    data object StudyRoom : Route
    /** 1.0.0: 團隊 and its 副本. */
    data object Team : Route
    /** Every building, collected or not (圖鑑). */
    data object Collection : Route
    /** The top island owners (排行榜). */
    data object Leaderboard : Route
    /** A friend's focus record. */
    data object FriendFocus : Route
    /** Admins: 問題回報, 建議回饋 and crash reports (設定 → 管理員). */
    data object AdminFeedback : Route
    /** Writing a 問題回報 or 建議回饋 (設定 → 關於). */
    data class Feedback(val kind: com.islandsurvival.app.domain.FeedbackKind) : Route
}

/** The bookmark tabs on the 我的 page (成就 and 紀錄 moved here from 今日). */
enum class MeSection(private val labelText: Txt) {
    PROGRESS(Txt("成就", "Achievements")), RECORDS(Txt("紀錄", "Records")),
    ;

    val label: String get() = labelText.toString()

}

/** The bookmark tabs on the 今日 page. */
enum class TodaySection(private val labelText: Txt) {
    OVERVIEW(Txt("總覽", "Overview")), QUESTS(Txt("每日任務", "Daily quests")), PASS(Txt("通行證", "Pass")),
    ;

    val label: String get() = labelText.toString()

}

/** 廣告禮包 on screen: the [n]th of the day, its three chests, and (once picked) what was won. */
data class AdChestUi(val n: Int, val chests: List<AdPrize>, val picked: Int? = null, val won: AdPrize? = null)

enum class ShopSection(private val labelText: Txt) {
    BUILDINGS(Txt("建築", "Buildings")), ITEMS(Txt("道具", "Items")), RAIDS(Txt("副本", "Raids")), DIAMONDS(Txt("儲值", "Top up")), MEMBERSHIP(Txt("月卡", "Pass")),
    ;

    val label: String get() = labelText.toString()

}

/** The chip row above the building grid. */
sealed interface BuildingFilter {
    val label: String
    data object All : BuildingFilter { override val label get() = tr("全部", "All") }
    data object Diamond : BuildingFilter { override val label get() = tr("鑽石限定", "Diamond only") }
    data object Member : BuildingFilter { override val label get() = tr("會員限定", "Members only") }
    data object Winter : BuildingFilter { override val label get() = tr("冬季限定", "Winter only") }
    data object Big : BuildingFilter { override val label get() = tr("大型（2×2）", "Large (2×2)") }
    data class Category(val category: BuildingCategory) : BuildingFilter { override val label get() = category.label }

    fun matches(t: BuildingType): Boolean = when (this) {
        // Collectibles (daily chest, streak milestones) are earned, not sold: only in 圖鑑 (0.56.0).
        All -> t.purchasable
        Diamond -> t.premium && t.purchasable
        Member -> t.subscriberOnly && t.purchasable
        Winter -> t.season == Season.WINTER && t.purchasable
        Big -> t.size > 1 && t.purchasable
        is Category -> BuildingCategory.of(t) == category && t.purchasable
    }

    /**
     * The build menu lists what is in the bag, bought or earned. [matches] is the shop's rule
     * (only what is sold), which left chest, streak and friendship pieces out of the build menu
     * while the 背包 page had them (0.83.5).
     */
    fun matchesOwned(t: BuildingType): Boolean = when (this) {
        All -> true
        Diamond -> t.premium
        Member -> t.subscriberOnly
        Winter -> t.season == Season.WINTER
        Big -> t.size > 1
        is Category -> BuildingCategory.of(t) == category
    }

    companion object {
        val ALL: List<BuildingFilter> = listOf(All, Big, Winter, Diamond, Member) +
            BuildingCategory.entries.filter { it != BuildingCategory.COLLECTIBLE }.map { Category(it) }

        /** The build menu's chips: the shop's, plus 收藏品 for the earned pieces. */
        val PALETTE: List<BuildingFilter> = ALL + Category(BuildingCategory.COLLECTIBLE)
    }
}

/** A paid product waiting for the (simulated) payment confirmation. */
sealed interface Purchase {
    data class Pack(val pack: DiamondPack) : Purchase
    data class Coins(val pack: CoinPack) : Purchase
    data class Bundled(val bundle: Bundle) : Purchase
    data object Membership : Purchase
    data object PassPremium : Purchase
    /** 1.0.0: a 副本券 (one limited raid, domain/Teams.kt). */
    data object RaidTicket : Purchase
    /** 1.0.0: a 群島月卡 (30 days for the buyer's team, domain/Teams.kt). */
    data object TeamCard : Purchase
    /** 1.0.0: 豪華版 of a special pass (一週年慶…), one product for every special pass. */
    data class SpecialPass(val key: String, val title: String) : Purchase
    /** A membership or pass bought for a friend. */
    data class Gift(val friend: com.islandsurvival.app.domain.Friend, val kind: com.islandsurvival.app.domain.GiftKind) : Purchase
    /** 1.0.0: a diamond or coin top-up bought for a friend (same product as buying it for yourself). */
    data class GiftPack(val friend: com.islandsurvival.app.domain.Friend, val packId: String) : Purchase {
        val listTwd: Int
            get() = com.islandsurvival.app.domain.TopUpGift.diamonds(packId)?.priceTwd
                ?: com.islandsurvival.app.domain.TopUpGift.coins(packId)?.priceTwd ?: 0
    }
}

/** A pass as the 通行證 bookmark shows it: this month's, or a special one (1.0.0). */
data class PassUi(
    /** This month (the monthly pass's month; for a special pass, the month it's shown in). */
    val month: YearMonth,
    val season: com.islandsurvival.app.domain.PassSeason,
    val points: Int,
    val premium: Boolean,
    val freeClaimed: Set<Int>,
    val premiumClaimed: Set<Int>,
    val daysLeft: Int,
    val goals: List<WeeklyGoalUi>,
    val daysToRefresh: Int,
    /** Points from today's focus, out of [focusCap] (0: no daily cap). */
    val focusToday: Int = 0,
    val focusCap: Int = MonthlyPass.FOCUS_DAILY_MAX,
    /** The pass has ended: reached tiers can still be claimed for [graceDays] more days. */
    val ended: Boolean = false,
    val graceDays: Int = 0,
) {
    val key: String get() = season.key
    val tier: Int get() = season.tier(points)
    val owned: Boolean get() = premium && season.hasPremium
    val claimable: Int get() = (1..tier).count { it !in freeClaimed } + if (owned) (1..tier).count { it !in premiumClaimed } else 0
}

data class WeeklyGoalUi(val progress: WeeklyGoalProgress, val claimed: Boolean)

enum class BuildTool(private val labelText: Txt) { PLACE(Txt("放置", "Place")), MOVE(Txt("移動", "Move")), REMOVE(Txt("移除", "Remove")), REPAIR(Txt("修復", "Repair")), EXPAND(Txt("開拓", "Expand"))
    ;

    val label: String get() = labelText.toString()
 }

/** Everything the "today" card shows. */
data class QuestUi(val progress: QuestProgress, val claimed: Boolean)

/** An islander and today's request. */
data class IslanderUi(
    val who: com.islandsurvival.app.domain.Islander,
    val request: QuestProgress,
    val claimed: Boolean,
    /** Requests done for them, ever (their hearts, [com.islandsurvival.app.domain.Affection]). */
    val requestsDone: Int = 0,
    /** Hearts whose reward has been collected. */
    val heartsClaimed: Set<Int> = emptySet(),
) {
    val hearts: Int get() = com.islandsurvival.app.domain.Affection.hearts(requestsDone)
    /** The lowest heart reached whose reward is still waiting. */
    val heartToClaim: Int? get() = (1..hearts).firstOrNull { it !in heartsClaimed }
}

/** Stalls and their bars, islanders, achievements and the collection, for 今日 and their pages. */
data class VillageUi(
    /** Every stall on the island, the earliest placed first ([com.islandsurvival.app.data.GameRepository.stalls]). */
    val stalls: List<com.islandsurvival.app.data.GameRepository.StallState> = emptyList(),
    /** Stalls in business at once for this much land. */
    val stallSlots: Int = 1,
    /** Tiles still to claim before one more stall can do business (null at the most). */
    val landForNextStall: Int? = null,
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
    /** 1.0.0: 副本 in the bag. */
    val raidTickets: StateFlow<Int> = repo.raidTickets.stateIn(viewModelScope, SharingStarted.Eagerly, 0)
    val raidStock: StateFlow<Map<com.islandsurvival.app.domain.RaidKind, Int>> = repo.raidStock.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())
    val recentSessions: StateFlow<List<FocusSessionEntity>> = repo.recentSessions().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val sessionRecords: StateFlow<List<SessionRecord>> = repo.sessionRecords.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** What the next focus session is for (remembered between sessions): a category or one of its subcategories. */
    var focusLabel by mutableStateOf(com.islandsurvival.app.domain.FocusLabel.parse(uiPrefs.focusTag)); private set
    var statsRange by mutableStateOf(com.islandsurvival.app.domain.StatsRange.WEEK)

    fun selectFocusTag(t: FocusTag?) = selectFocusLabel(t?.let { com.islandsurvival.app.domain.FocusLabel(it) })

    fun selectFocusLabel(l: com.islandsurvival.app.domain.FocusLabel?) {
        uiPrefs.focusTag = l?.key ?: ""
        focusLabel = l
    }

    /** The player's own subcategories under each category (0.80.3). */
    var focusSubs by mutableStateOf(com.islandsurvival.app.domain.FocusSubs.decode(uiPrefs.focusSubs)); private set

    private fun saveFocusSubs(subs: Map<FocusTag, List<String>>) {
        uiPrefs.focusSubs = com.islandsurvival.app.domain.FocusSubs.encode(subs)
        focusSubs = subs
    }

    /** Adds [name] under [tag] and picks it. False (with a message) when it can't. */
    fun addFocusSub(tag: FocusTag, name: String): Boolean {
        val list = focusSubs[tag].orEmpty()
        com.islandsurvival.app.domain.FocusSubs.problem(name, list)?.let {
            message = it
            return false
        }
        val n = name.trim()
        saveFocusSubs(focusSubs + (tag to list + n))
        selectFocusLabel(com.islandsurvival.app.domain.FocusLabel(tag, n))
        return true
    }

    /** Takes [name] off [tag]'s list (past sessions keep it in the statistics). */
    fun removeFocusSub(tag: FocusTag, name: String) {
        saveFocusSubs(focusSubs + (tag to focusSubs[tag].orEmpty().filterNot { it == name }))
        if (focusLabel == com.islandsurvival.app.domain.FocusLabel(tag, name)) selectFocusLabel(com.islandsurvival.app.domain.FocusLabel(tag))
    }

    fun openStats() {
        route = Route.Stats
    }

    // ---- Evening reminder --------------------------------------------------------------

    var eveningReminder by mutableStateOf(uiPrefs.eveningReminder); private set
    var eveningMinute by androidx.compose.runtime.mutableIntStateOf(uiPrefs.eveningMinute); private set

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
        repo.currentPlayer() ?: return
        // The old till (before progress bars) is paid out once.
        repo.cashOldTill(System.currentTimeMillis()).takeIf { it > 0 }?.let {
            message = tr("攤位改用進度條了：舊收銀台的 $it 金幣已經存進來", "Stalls use a progress bar now: the $it coins in the old till have been added to yours")
        }
        val land = world.value.count { it.owned }.takeIf { it > 0 } ?: repo.achievementStats().land
        val houses = repo.houseCount()
        val digest = repo.dayDigest(today)
        val claimed = repo.islanderClaimed(today)
        val done = repo.islanderRequestsDone()
        val hearts = repo.affectionClaimed()
        village = VillageUi(
            stalls = repo.stalls(),
            stallSlots = com.islandsurvival.app.domain.StallRules.slots(land),
            landForNextStall = com.islandsurvival.app.domain.StallRules.landForNextSlot(land),
            houses = houses,
            islanders = com.islandsurvival.app.domain.Islander.livingWith(houses).map { who ->
                IslanderUi(
                    who,
                    DailyQuests.progress(com.islandsurvival.app.domain.Islander.requestFor(who, today), digest),
                    com.islandsurvival.app.domain.Islander.key(who, today) in claimed,
                    requestsDone = done[who] ?: 0,
                    heartsClaimed = (1..com.islandsurvival.app.domain.Affection.MAX_HEARTS).filter { com.islandsurvival.app.domain.Affection.key(who, it) in hearts }.toSet(),
                )
            },
            next = com.islandsurvival.app.domain.Islander.next(houses),
            stats = repo.achievementStats(),
            claimedAchievements = repo.claimedAchievements(),
            collected = repo.collectedTypes(),
        )
    }

    // ---- Stalls (競賽版): a progress bar each; a full bar is one round of the 出餐 mini-game ----

    /** One round of business: [StallGame.ROUNDS][com.islandsurvival.app.domain.StallGame.ROUNDS] customers, one dish each. */
    data class StallGameUi(
        val stall: com.islandsurvival.app.data.GameRepository.StallState,
        /** Who orders what, one per round. */
        val orders: List<Pair<String, String>>,
        /** Where each round's "just right" zone sits on the bar (0..1). */
        val zones: List<Float>,
        val grades: List<com.islandsurvival.app.domain.ServeGrade> = emptyList(),
        /** What the last customer said. */
        val reaction: String? = null,
        /** The coins paid, once every dish is out. */
        val paid: Int? = null,
    ) {
        val round: Int get() = grades.size
        val finished: Boolean get() = round >= com.islandsurvival.app.domain.StallGame.ROUNDS
        val zoneHalf: Float get() = com.islandsurvival.app.domain.StallGame.zoneHalf(stall.type, round)
        val speed: Float get() = com.islandsurvival.app.domain.StallGame.speed(stall.type, round)
    }

    var stallGame by mutableStateOf<StallGameUi?>(null); private set

    /** Opens stall [id] for business when its bar is full; otherwise says how far along it is. */
    fun openStall(id: Long) = viewModelScope.launch {
        val st = repo.stalls().firstOrNull { it.id == id } ?: return@launch
        when {
            !st.open -> message = tr("${st.type.label}休息中：領土越大能同時營業越多攤位", "${st.type.label} is closed: the more land you have, the more stalls can open at once")
            !st.ready -> message = tr("${st.type.label}：再專注 ${st.fill - st.minutes} 分鐘就能營業", "${st.type.label}: focus ${st.fill - st.minutes} more minutes to open")
            else -> {
                val random = kotlin.random.Random.Default
                val names = village.islanders.map { it.who.label } + listOf(tr("旅人", "Traveller"), tr("觀光客", "Tourist"), tr("小朋友", "Kid"), tr("老奶奶", "Grandma"), tr("釣客", "Angler"))
                val menu = com.islandsurvival.app.domain.StallGame.menu(st.type)
                val rounds = com.islandsurvival.app.domain.StallGame.ROUNDS
                stallGame = StallGameUi(
                    stall = st,
                    orders = List(rounds) { names.random(random) to menu.random(random) },
                    zones = List(rounds) { 0.25f + random.nextFloat() * 0.5f },
                )
            }
        }
    }

    /** True while a finished round is being paid (taps wait, so it is paid once). */
    var serving by mutableStateOf(false); private set

    /** 出餐 with the marker at [marker] (0..1) for the current customer. */
    fun serveDish(marker: Float) {
        val g = stallGame ?: return
        if (g.finished || serving) return
        val grade = com.islandsurvival.app.domain.StallGame.grade(marker, g.zones[g.round], g.zoneHalf)
        val (who, _) = g.orders[g.round]
        val next = g.copy(grades = g.grades + grade, reaction = who + tr("：", ": ") + com.islandsurvival.app.domain.StallGame.reaction(grade))
        Sounds.play(if (grade == com.islandsurvival.app.domain.ServeGrade.OK) Sfx.TAP else Sfx.COIN)
        stallGame = next
        if (!next.finished) return
        serving = true
        viewModelScope.launch {
            try {
                val bonus = com.islandsurvival.app.domain.StallGame.bonusPercent(next.grades)
                val paid = repo.runStall(next.stall.id, bonus, System.currentTimeMillis())
                if (paid > 0) Sounds.play(Sfx.CHEST)
                stallGame = next.copy(paid = paid)
            } finally {
                serving = false
            }
            loadDaily()
        }
    }

    /** Closes the round; a round left half way keeps its full bar for next time. */
    fun closeStall() {
        stallGame = null
    }

    fun claimIslander(who: com.islandsurvival.app.domain.Islander) = viewModelScope.launch {
        if (repo.claimIslander(who, LocalDate.now(), System.currentTimeMillis())) {
            Sounds.play(Sfx.CHEST)
            message = tr("${who.label}謝謝你：金幣 +${who.coins}", "${who.label} thanks you: coins +${who.coins}") + if (who.flags > 0) tr("、開拓旗 +${who.flags}", ", flags +${who.flags}") else ""
        }
        loadDaily()
    }

    fun claimAchievement(a: com.islandsurvival.app.domain.Achievement) = viewModelScope.launch {
        if (repo.claimAchievement(a, System.currentTimeMillis())) {
            Sounds.play(Sfx.LEVEL_UP)
            message = tr("成就「${a.title}」：金幣 +${a.coins}", "Achievement “${a.title}”: coins +${a.coins}") + if (a.diamonds > 0) tr("、鑽石 +${a.diamonds}", ", diamonds +${a.diamonds}") else ""
        }
        loadDaily()
    }

    /** 1.0.0: every achievement reached and not yet claimed, at once. */
    fun claimAllAchievements() = viewModelScope.launch {
        val now = System.currentTimeMillis()
        val got = village.claimableAchievements.filter { repo.claimAchievement(it, now) }
        if (got.isNotEmpty()) {
            Sounds.play(Sfx.LEVEL_UP)
            val coins = got.sumOf { it.coins }
            val diamonds = got.sumOf { it.diamonds }
            message = tr("領取 ${got.size} 個成就：金幣 +$coins", "${got.size} achievements: coins +$coins") + if (diamonds > 0) tr("、鑽石 +$diamonds", ", diamonds +$diamonds") else ""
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
    var appealsLeft by androidx.compose.runtime.mutableIntStateOf(com.islandsurvival.app.domain.AppealRules.PER_WEEK); private set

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
        message = if (check == com.islandsurvival.app.domain.AppealCheck.OK && refund > 0) tr("申訴成立：HP +$refund", "Appeal upheld: HP +$refund") else check.message
    }

    /** Shares a picture of the island (from the map) with a caption. */
    fun shareIsland(map: android.graphics.Bitmap?) = viewModelScope.launch {
        val p = player.value
        if (map == null || p == null) {
            message = tr("現在沒辦法截圖，稍後再試", "Can’t take a screenshot right now, try again later")
            return@launch
        }
        val level = Progression.levelFor(p.xp)
        // 連續天數 from the save (today's count is already in: the day was settled before this).
        val streak = repo.currentPlayer()?.streak?.let { StreakRules.rollover(it, LocalDate.now()).streak.count } ?: 1
        val caption = "$shownIslandName・Lv $level" + if (streak > 0) tr("・連續 $streak 天", " · $streak-day streak") else ""
        val text = tr("我在「孤島求生」用專注蓋出來的「$shownIslandName」：Lv $level", "“$shownIslandName”, the island I built by focusing in Island Survival: Lv $level") + if (streak > 0) tr("，已經連續 $streak 天", ", on a $streak-day streak") else ""
        if (!com.islandsurvival.app.platform.IslandShare.share(getApplication(), map, caption, text)) {
            message = tr("分享失敗，請再試一次", "Sharing failed, please try again")
        }
    }

    // ---- First-time tour ------------------------------------------------------------------

    var tutorialStep by mutableStateOf<TutorialStep?>(null); private set
    /** 0.81.5: a chapter just finished: its gift card is up (the next step waits in [tutorialAfterChapter]). */
    var tutorialChapterDone by mutableStateOf<TutorialChapterDone?>(null); private set
    private var tutorialAfterChapter: TutorialStep? = null
    /** The wheel was already spun today when the wheel step came up (the card then says so). */
    private var tutorialWheelSpun by mutableStateOf(false)

    /**
     * Why a hands-on step can't be done right now (and the card offers 下一步 instead), or null:
     * the wheel already spun today, or no event out at the moment.
     */
    val tutorialBlockedNote: String?
        get() = when (tutorialStep) {
            TutorialStep.WHEEL -> if (tutorialWheelSpun && wheel == null) tr("今天的轉盤已經轉過了，明天第一次打開 App 時會再出現。", "Today’s spin is used; it comes back the first time you open the app tomorrow.") else null
            TutorialStep.EVENT -> if (eventSlot == null && !islandEventOpen) tr("現在沒有事件可以玩（這個時段的已經玩過了）。之後看到左上角的「今日事件」再玩吧，錯過時間就沒了喔。", "No event to play right now (this one’s been played). Play the next when “Today on the island” shows up at the top left; it’s gone once its time is over.") else null
            else -> null
        }
    /** The tour card folded down to one line (so it doesn't cover what the step asks for). */
    var tutorialCollapsed by mutableStateOf(false)

    /**
     * Starts the tour for a brand-new island (or on request from settings, or when the server
     * re-issues it). The player does each thing once — buy, place, a practice focus — and can
     * skip at any point.
     */
    fun startTutorial(force: Boolean = false) {
        // An island already played skips it, unless the server re-issued it.
        if (!force && (uiPrefs.tutorialDone || ((player.value?.xp ?: 0) > 0 && uiPrefs.tutorialGeneration == 0))) {
            uiPrefs.tutorialDone = true
            return
        }
        buildMode = false
        expandMode = false
        closeNeighbor()
        route = Route.Tabs
        tutorialChapterDone = null
        tutorialAfterChapter = null
        showTutorialStep(TutorialStep.WELCOME)
    }

    private fun showTutorialStep(step: TutorialStep) {
        tutorialStep = step
        if (step.ordinal > uiPrefs.tutorialReached) uiPrefs.tutorialReached = step.ordinal
        tutorialCollapsed = false
        if (step == TutorialStep.BUY) {
            // The palm has to be in the list the arrow points into.
            buildingFilter = BuildingFilter.All
            onlyAffordable = false
            onlyNotOwned = false
        }
        // Steps the player does themselves open on their page once they press 帶我去.
        if (step.goal == null) {
            if (step.tab != Tab.ISLAND) closeNeighbor()
            if (step == TutorialStep.FRIENDS_PAGE) openFriends() else selectTab(step.tab)
        }
        // The daily things all start from the island: go there straight away.
        if (step == TutorialStep.WHEEL || step == TutorialStep.EVENT) {
            closeNeighbor()
            selectTab(Tab.ISLAND)
        }
        when (step) {
            TutorialStep.WHEEL -> viewModelScope.launch { tutorialWheelSpun = repo.wheelSpun(LocalDate.now()) }
            TutorialStep.EVENT -> refreshEvents()
            else -> Unit
        }
    }

    /**
     * On to the next step; at the end of a chapter (or of the tour) its gift card comes first
     * ([closeChapterDone] goes on from there).
     */
    fun nextTutorialStep() {
        val s = tutorialStep ?: return
        if (tutorialChapterDone != null) return
        val next = TutorialStep.entries.getOrNull(s.ordinal + 1)
        if (next != null && next.chapter == s.chapter) {
            showTutorialStep(next)
            return
        }
        tutorialAfterChapter = next
        val chapter = s.chapter
        viewModelScope.launch {
            val paid = repo.grantTutorialChapter(chapter.number, chapter.reward, System.currentTimeMillis())
            if (paid) Sounds.play(Sfx.CHEST)
            tutorialChapterDone = TutorialChapterDone(chapter, paid)
            refresh()
        }
    }

    /** 繼續 on a chapter's gift card: the next chapter, or the end of the tour. */
    fun closeChapterDone() {
        if (tutorialChapterDone == null) return
        tutorialChapterDone = null
        val next = tutorialAfterChapter
        tutorialAfterChapter = null
        if (next == null) finishTutorial() else showTutorialStep(next)
    }

    /** Something the tour waits for just happened: on its step, move on. */
    private fun tutorialDid(goal: TutorialGoal) {
        if (tutorialStep?.goal == goal) {
            Sounds.play(Sfx.CHEST)
            nextTutorialStep()
        }
    }

    /** 帶我去: opens where the current step's task is done. */
    fun tutorialGo() {
        tutorialCollapsed = false
        when (tutorialStep) {
            TutorialStep.BUY -> {
                closeNeighbor()
                openShop()
                detailBuilding = BuildingType.PALM
            }
            TutorialStep.PLACE -> {
                closeNeighbor()
                val bag = inventory.value.filter { (t, n) -> n > 0 && !t.isAnimal }.keys
                val type = if (BuildingType.PALM in bag) BuildingType.PALM else bag.firstOrNull()
                if (type != null) placeFromBag(type) else {
                    selectTab(Tab.ISLAND)
                    enterBuildMode()
                }
            }
            TutorialStep.FOCUS -> {
                closeNeighbor()
                selectTab(Tab.FOCUS)
            }
            TutorialStep.FRIENDS_BUTTON -> openFriends()
            TutorialStep.WHEEL -> {
                closeNeighbor()
                selectTab(Tab.ISLAND)
                viewModelScope.launch {
                    if (repo.wheelSpun(LocalDate.now())) tutorialWheelSpun = true
                    else if (wheel == null) wheel = WheelUi(level = player.value?.let { Progression.levelFor(it.xp) } ?: 1)
                }
            }
            TutorialStep.EVENT -> {
                closeNeighbor()
                selectTab(Tab.ISLAND)
                if (eventSlot != null) openIslandEvent()
            }
            else -> Unit
        }
    }

    /** The practice focus has been paid for this tutorial (each re-issue gives one more). */
    val tutorialPracticeUsed: Boolean get() = uiPrefs.tutorialFocusGeneration >= uiPrefs.tutorialGeneration

    /**
     * The tour's practice focus: a [TutorialRules.PRACTICE_MINUTES]-minute session that is
     * skipped and settled at once, with the normal rewards. Once per tutorial.
     */
    fun tutorialPracticeFocus() = viewModelScope.launch {
        if (tutorialStep != TutorialStep.FOCUS) return@launch
        if (tutorialPracticeUsed) {
            nextTutorialStep()
            return@launch
        }
        sessionLock.withLock {
            if (repo.activeSession() != null) {
                message = tr("專注進行中，先結束才能練習", "A focus session is running; end it before practising")
                return@withLock
            }
            uiPrefs.tutorialFocusGeneration = uiPrefs.tutorialGeneration
            val minutes = TutorialRules.PRACTICE_MINUTES
            val now = time.now()
            val span = minutes * 60_000L
            val started = FocusEngine.start(minutes, TimeReading(now.wallMs - span, now.elapsedMs - span, now.bootCount))
            val id = repo.insertSession(started, focusLabel)
            val done = FocusEngine.normalize(started.copy(id = id), now)
            repo.saveSession(done)
            settleLocked(done, showResult = true, checkUsage = false)
        }
    }

    fun finishTutorial() {
        uiPrefs.tutorialDone = true
        uiPrefs.tutorialReached = TutorialStep.DONE.ordinal
        tutorialStep = null
        tutorialChapterDone = null
        tutorialAfterChapter = null
        tutorialCollapsed = false
        selectTab(Tab.ISLAND)
        checkWeatherAsk()
    }

    /** The server re-issued the tutorial to this player (docs/supabase/tutorial.sql): play it again. */
    private suspend fun checkTutorialReissue() {
        if (!cloudConfigured || !cloudStore.signedIn) return
        val gen = runCatching { cloud.tutorialGeneration() }.getOrNull() ?: return
        if (gen <= uiPrefs.tutorialGeneration) return
        uiPrefs.tutorialGeneration = gen
        uiPrefs.tutorialDone = false
        if (!onboarded) return // the first-launch setup starts it
        if (story != null) tutorialAfterStory = true else startTutorial(force = true)
    }

    // ---- 天氣 (競賽版 0.82.4): the real weather of a city the player picks, on screen only ----

    /** The city whose weather the island shows, or null (off). */
    var weatherCity by mutableStateOf(com.islandsurvival.app.domain.TwCity.from(uiPrefs.weatherCity)); private set

    /** The weather there now, or null (off, not read yet, or the last reading too old). */
    var weather by mutableStateOf(cachedWeather(System.currentTimeMillis())); private set

    /** The one-time question to players who haven't picked a city yet (new to 0.82.4 or new players after the tour). */
    var weatherAsk by mutableStateOf(false); private set

    private var weatherLoading = false

    private fun cachedWeather(nowMs: Long): com.islandsurvival.app.domain.Weather? {
        val city = com.islandsurvival.app.domain.TwCity.from(uiPrefs.weatherCity) ?: return null
        if (uiPrefs.weatherCodeCity != city.name || !com.islandsurvival.app.domain.WeatherRules.fresh(uiPrefs.weatherAtMs, nowMs)) return null
        return com.islandsurvival.app.domain.Weather.entries.firstOrNull { it.name == uiPrefs.weatherKind }
    }

    /** Asks once (not in unit tests, where it would cover every screen), after the first-launch setup and the tour. */
    private fun checkWeatherAsk() {
        if (!AUTO_WEATHER_ASK || uiPrefs.weatherAsked || !uiPrefs.onboarded || !uiPrefs.tutorialDone) return
        weatherAsk = true
    }

    /** The answer to the question, or a pick in 設定 → 外觀與音效: [city], or null for no weather. */
    fun chooseWeatherCity(city: com.islandsurvival.app.domain.TwCity?) {
        uiPrefs.weatherAsked = true
        weatherAsk = false
        uiPrefs.weatherCity = city?.name ?: ""
        weatherCity = city
        weather = cachedWeather(System.currentTimeMillis())
        if (city != null) refreshWeather(force = true)
    }

    /** The weather icon on the map, tapped: where and what, and where to change it. */
    fun showWeather() {
        val city = weatherCity ?: return
        val now = weather ?: return
        message = tr("${city.label}・${now.label}（中央氣象署資料，每 15 分鐘更新；可在 設定 → 外觀與音效 更換城市）", "${city.label} · ${now.label} (Central Weather Administration data, updated every 15 min; change the city in Settings → Look & sound)")
    }

    /** 之後再說: the question doesn't come back; the city can still be picked in 設定. */
    fun dismissWeatherAsk() {
        uiPrefs.weatherAsked = true
        weatherAsk = false
    }

    /** Reads the weather again when the last reading is [WeatherRules.REFRESH_MS] old (or [force]). */
    fun refreshWeather(force: Boolean = false) {
        val city = weatherCity ?: run { weather = null; return }
        val now = System.currentTimeMillis()
        if (!force && uiPrefs.weatherCodeCity == city.name && now - uiPrefs.weatherAtMs in 0 until com.islandsurvival.app.domain.WeatherRules.REFRESH_MS) return
        if (weatherLoading) return
        weatherLoading = true
        viewModelScope.launch {
            try {
                val now = com.islandsurvival.app.platform.WeatherClient.current(city)
                if (now != null && weatherCity == city) storeWeather(city, now)
                // Offline: the last reading stays until it is too old.
                weather = cachedWeather(System.currentTimeMillis())
            } finally {
                weatherLoading = false
            }
        }
    }

    private fun storeWeather(city: com.islandsurvival.app.domain.TwCity, w: com.islandsurvival.app.domain.Weather) {
        uiPrefs.weatherKind = w.name
        uiPrefs.weatherAtMs = System.currentTimeMillis()
        uiPrefs.weatherCodeCity = city.name
    }

    /** Tests: as if [city]'s weather had just been read as [w]. */
    @androidx.annotation.VisibleForTesting
    internal fun weatherForTest(city: com.islandsurvival.app.domain.TwCity, w: com.islandsurvival.app.domain.Weather) {
        uiPrefs.weatherCity = city.name
        weatherCity = city
        storeWeather(city, w)
        weather = w
    }

    /** Tests: the one-time question, as a player updating to 0.82.4 sees it. */
    @androidx.annotation.VisibleForTesting
    internal fun openWeatherAskForTest() {
        weatherAsk = true
    }

    // ---- Island name -------------------------------------------------------------------

    var islandName by mutableStateOf(uiPrefs.islandName); private set

    /** The name to show: the player's, or a default before they pick one. */
    val shownIslandName: String get() = islandName.ifBlank { com.islandsurvival.app.domain.IslandName.DEFAULT }

    fun renameIsland(name: String): Boolean {
        val clean = com.islandsurvival.app.domain.IslandName.clean(name) ?: run {
            message = tr("名字要 1～${com.islandsurvival.app.domain.IslandName.MAX_LENGTH} 個字", "Names must be 1–${com.islandsurvival.app.domain.IslandName.MAX_LENGTH} characters")
            return false
        }
        if (!com.islandsurvival.app.domain.NameFilter.isClean(clean)) {
            message = tr("這個名字不能用，換一個吧", "That name can’t be used, try another")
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
        // Changing pages by hand starts over: 返回 on a 我的 page goes to the 我的 list.
        sectionBack.clear()
    }

    /**
     * Where 返回 goes from the open 我的 page (信箱, 好友…): the page or tab it was opened from,
     * newest last. Empty: back to the 我的 list.
     */
    private val sectionBack = ArrayDeque<Pair<Tab, SettingsSection?>>()

    /** Opens a 我的 page, remembering where 返回 should go (the island, or the page it came from). */
    fun openSection(s: SettingsSection) {
        val from = tab to settingsSection.takeIf { tab == Tab.SETTINGS }
        if (tab != Tab.SETTINGS) selectTab(Tab.SETTINGS)
        if (from != (Tab.SETTINGS to s)) sectionBack.addLast(from)
        if (sectionBack.size > 10) sectionBack.removeFirst()
        settingsOpen = false
        settingsSection = s
    }

    /** 返回 on a 我的 page: where it was opened from (信箱 from the island goes back to the island). */
    fun closeSection() {
        val (t, s) = sectionBack.removeLastOrNull() ?: (Tab.SETTINGS to null)
        val rest = sectionBack.toList()
        settingsSection = s
        if (t != tab) {
            selectTab(t)
            sectionBack.addAll(rest)
        }
    }

    fun canHandleBack(): Boolean =
        route != Route.Tabs || buildMode || expandMode || fertilizing != null || tab != Tab.ISLAND || neighborIndex != null

    /** System back: full-screen page → its tab; any tab → the island; island → leave the app. */
    fun back(): Boolean = when {
        route is Route.AppPicker -> { route = (route as Route.AppPicker).back; true }
        route is Route.MineSetup -> { route = Route.Tabs; true }
        route is Route.Result -> { route = Route.Tabs; true }
        route is Route.Checkout -> { finishCheckout(); true }
        route is Route.Gift -> { closeGift(); true }
        route is Route.Leaderboard -> { route = Route.Tabs; true }
        route is Route.FriendFocus -> { closeFriendFocus(); true }
        route is Route.AdminFeedback || route is Route.Feedback -> { route = Route.Tabs; true }
        route is Route.Stats || route is Route.Achievements || route is Route.Collection || route is Route.StudyRoom || route is Route.Team -> { route = Route.Tabs; true }
        detailBuilding != null -> { detailBuilding = null; true }
        detailBundle != null -> { detailBundle = null; true }
        fertilizing != null -> { fertilizing = null; true }
        buildMode -> { exitBuildMode(); true }
        expandMode -> { exitExpandMode(); true }
        helpBuilding -> { stopHelpBuild(); true }
        neighborIndex != null && tab == Tab.ISLAND -> { leaveNeighbor(); true }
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
    /**
     * Test hooks (1-minute sessions and the like): 0.85.2 took the test tools out of the app, so
     * only UI tests turn them on, through the dev prefs (like skipLogin).
     */
    val devTools: Boolean
        get() = com.islandsurvival.app.BuildConfig.DEV_TOOLS && devToolsForTests
    private val devToolsForTests = dev.toolsVisible

    /** Real-money purchases are offered (test builds: the simulated payment page). */
    val payments: Boolean get() = com.islandsurvival.app.BuildConfig.PAYMENTS && !com.islandsurvival.app.domain.Exp.on

    /** The rewarded ad is offered (test builds only, simulated). */
    val ads: Boolean get() = com.islandsurvival.app.BuildConfig.ADS && !com.islandsurvival.app.domain.Exp.on

    /** Shop tabs: 儲值 and 月卡 only where purchases are offered. */
    val shopSections: List<ShopSection>
        get() = if (com.islandsurvival.app.domain.Exp.on) listOf(ShopSection.BUILDINGS) else ShopSection.entries.filter { payments || (it != ShopSection.DIAMONDS && it != ShopSection.MEMBERSHIP) }

    /** Building filters: 會員限定 only where the membership can be bought. */
    val buildingFilters: List<BuildingFilter>
        get() = BuildingFilter.ALL.filter { payments || it != BuildingFilter.Member }
            .filter { !com.islandsurvival.app.domain.Exp.on || (it != BuildingFilter.Diamond && it != BuildingFilter.Category(BuildingCategory.STALL)) }
    private var shortSessionsOn by mutableStateOf(dev.shortSessions)
    /** The 1-minute session (a test tool). */
    val shortSessions: Boolean get() = devTools && shortSessionsOn
    var hungerReminder by mutableStateOf(uiPrefs.hungerReminder); private set
    var dynamicColor by mutableStateOf(uiPrefs.dynamicColor); private set
    var soundOn by mutableStateOf(uiPrefs.sound); private set
    var musicOn by mutableStateOf(uiPrefs.music); private set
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
    /** 新手 14 天通行證 (1.0.0). */
    var starter by mutableStateOf<com.islandsurvival.app.domain.StarterPassState?>(null); private set

    fun claimStarter(day: Int) {
        viewModelScope.launch {
            val cell = repo.claimStarterCell(day, System.currentTimeMillis()) ?: return@launch
            starter = repo.starterPass()
            passReward = cell.lines()
            Sounds.play(Sfx.CHEST)
            refresh()
        }
    }

    // Sleep mode (settings live in SleepStore so the blocker can read them)
    private val sleepStore = SleepStore(getApplication())
    var sleepEnabled by mutableStateOf(sleepStore.enabled); private set
    var sleepStart by androidx.compose.runtime.mutableIntStateOf(sleepStore.startMin); private set
    var sleepEnd by androidx.compose.runtime.mutableIntStateOf(sleepStore.endMin); private set
    var sleepNight by mutableStateOf<SleepNight?>(null); private set
    var sleepClaimed by mutableStateOf(true); private set

    /** Android 15+ without 「鬧鐘與提醒」: sleep mode's guard has to wait all day (with a notification). */
    var sleepNeedsAlarms by mutableStateOf(com.islandsurvival.app.platform.BedtimeAlarm.needsExactPermission(getApplication())); private set

    /** The 「鬧鐘與提醒」 question is open (once after updating, and when sleep mode is turned on). */
    var sleepAlarmAsk by mutableStateOf(false); private set
    /** The player went to the system page from that question; a grant is thanked on return. */
    private var sleepAlarmSent = false

    /** 去允許: the system's 「鬧鐘與提醒」 page for this app. */
    fun allowSleepAlarms(context: android.content.Context) {
        uiPrefs.sleepAlarmAsked = true
        sleepAlarmAsk = false
        sleepAlarmSent = true
        runCatching { context.startActivity(com.islandsurvival.app.platform.BedtimeAlarm.permissionIntent(context)) }
    }

    /** 以後再說: not asked again; the button stays in 設定 → 睡眠模式 and on the notification. */
    fun laterSleepAlarms() {
        uiPrefs.sleepAlarmAsked = true
        sleepAlarmAsk = false
    }

    fun toggleSleep(on: Boolean) {
        sleepStore.enabled = on
        sleepEnabled = on
        // Turning it on where only 「鬧鐘與提醒」 keeps the day free of its notification: ask now.
        if (on && blockerEnabled && sleepNeedsAlarms) sleepAlarmAsk = true
        // The guard runs in the sleep hours; an alarm brings it up at bedtime (BedtimeAlarm).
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
        // New hours: the guard may be due (or done) now, and the bedtime alarm moves.
        FocusGuard.sync(getApplication())
        viewModelScope.launch { loadDaily() }
    }

    fun claimSleep() = viewModelScope.launch {
        val n = SleepMode.claimableNight(sleepStore)
        if (!n.eligible) return@launch
        if (repo.claimSleepReward(n.night, n.reward, System.currentTimeMillis())) {
            sleepStore.recordReward(n.night, n.streakBefore + 1)
            Sounds.play(Sfx.COIN)
            message = tr("睡眠獎勵：金幣 +${n.reward}", "Sleep reward: coins +${n.reward}") + if (n.streakBefore > 0) tr("（連續 ${n.streakBefore + 1} 晚）", " (${n.streakBefore + 1} nights in a row)") else ""
        }
        loadDaily()
    }

    /** The current part of the day (re-read every minute by the island). */
    fun dayPhase(): DayPhase = DayPhase.at(System.currentTimeMillis(), java.time.ZoneId.systemDefault())
    /** 廣告禮包 still to open today (1.0.0: three a day). */
    var adChestsLeft by androidx.compose.runtime.mutableIntStateOf(0); private set

    /** 廣告禮包 a day today: the usual 3, plus any 限時活動「廣告寶箱加碼」 on now (1.0.0). */
    val adChestsPerDay: Int
        get() = AdChestRules.PER_DAY + com.islandsurvival.app.domain.LiveOps.extraAdChests(liveEvents, System.currentTimeMillis())
    /** The three chests on screen, after the ad. */
    var adChest by mutableStateOf<AdChestUi?>(null); private set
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

    /**
     * Rewards done but not collected on one bookmark of the 任務 page; the bookmark and the 任務
     * tab show a red dot while any wait, so a finished quest isn't forgotten (0.83.5).
     */
    fun claimableIn(sec: TodaySection): Int {
        val d = daily ?: return 0
        return when (sec) {
            TodaySection.OVERVIEW ->
                (if (d.goalReached && !d.chestOpened) 1 else 0) +
                    (if (sleepEnabled && !sleepClaimed && sleepNight?.let { it.eligible && !it.broken } == true) 1 else 0) +
                    village.islanders.count { it.request.done && !it.claimed } +
                    village.stalls.count { it.ready }
            TodaySection.QUESTS ->
                d.quests.count { it.progress.done && !it.claimed } +
                    (if (d.allQuestsClaimed && !d.bonusClaimed) 1 else 0) +
                    (if (newbie?.let { !it.claimed && it.allDone } == true) 1 else 0) +
                    (starter?.claimable?.size ?: 0)
            TodaySection.PASS -> passes.sumOf { it.claimable } + (passes.firstOrNull()?.goals?.count { it.progress.done && !it.claimed } ?: 0)
        }
    }

    /** The 「下一步」 card (1.0.0): the most useful thing to do now. */
    fun nextStep(p: PlayerState): com.islandsurvival.app.domain.NextStep {
        val level = com.islandsurvival.app.domain.Progression.levelFor(p.xp)
        val cheapest = BuildingType.entries
            .filter { it.purchasable && it.diamondCost == 0 && !it.subscriberOnly && it.season == null && it.unlockLevel <= level && it.cost > 0 }
            .minOfOrNull { it.cost }
        return com.islandsurvival.app.domain.NextSteps.pick(
            com.islandsurvival.app.domain.NextStepInput(
                hp = p.hp, maxHp = p.maxHp(level),
                starving = !com.islandsurvival.app.domain.VacationRules.on(p.restUntilMs) &&
                    com.islandsurvival.app.domain.HungerRules.starving(p.hunger, level, p.hungerCapBonus),
                damagedTiles = damaged.value.size,
                focusMinutesToday = p.rolledTo(LocalDate.now()).focusMinutesToday, goalMinutes = p.dailyGoalMinutes,
                claimQuests = claimableIn(TodaySection.QUESTS), claimPass = claimableIn(TodaySection.PASS),
                claimOverview = claimableIn(TodaySection.OVERVIEW),
                flags = p.flags, coins = p.coins, cheapestBuilding = cheapest,
            ),
        )
    }

    fun doNextStep(kind: com.islandsurvival.app.domain.NextStepKind) {
        when (kind) {
            com.islandsurvival.app.domain.NextStepKind.FOCUS_SAVE, com.islandsurvival.app.domain.NextStepKind.REPAIR,
            com.islandsurvival.app.domain.NextStepKind.GOAL, com.islandsurvival.app.domain.NextStepKind.DONE -> selectTab(Tab.FOCUS)
            com.islandsurvival.app.domain.NextStepKind.CLAIM_QUESTS -> todaySection = TodaySection.QUESTS
            com.islandsurvival.app.domain.NextStepKind.CLAIM_PASS -> todaySection = TodaySection.PASS
            com.islandsurvival.app.domain.NextStepKind.CLAIM_OVERVIEW -> Unit
            com.islandsurvival.app.domain.NextStepKind.CLAIM_LAND -> { selectTab(Tab.ISLAND); expandMode = true }
            com.islandsurvival.app.domain.NextStepKind.BUILD -> { shopSection = ShopSection.BUILDINGS; selectTab(Tab.SHOP) }
        }
    }

    /** Everything waiting on the 任務 page (its tab's red dot). */
    val claimableToday: Int get() = TodaySection.entries.sumOf { claimableIn(it) }
    var chestReward by mutableStateOf<BuildingType?>(null)

    init {
        // Keep the blocker's snapshot in sync when the blacklist changes mid-session.
        viewModelScope.launch { repo.blockedApps.collect { syncBlocker() } }
        viewModelScope.launch {
            repo.ensureInitialized(System.currentTimeMillis())
            if (com.islandsurvival.app.domain.Exp.on) {
                startStudy()
                return@launch
            }
            runCatching { Reminders.scheduleDay2(getApplication()) }
            // 回歸獎勵: this phone's last open, before hunger catches up on the time away.
            lastOpenBefore = uiPrefs.lastOpenDay?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            noteOpenDay()
            checkComeback(lastOpenBefore)
            // Before 0.60.23 the phone didn't note whose island it was: the account signed in now owns it.
            if (cloudStore.signedIn && cloudStore.islandOwner == null) cloudStore.islandOwner = cloudStore.userId
            // Nobody signed in: the app opens on the sign-in page (when the cloud is set up),
            // unless the player already chose 先不登入.
            showLogin = cloudConfigured && !cloudStore.signedIn && !cloudStore.playsOffline && !dev.skipLogin
            ready = true
            if (!showLogin) afterLogin()
            refreshRoleAndNews()
            refresh()
            refreshDaily()
            refreshNeighborIslands()
            checkWheel()
            uploadCrashes()
            finishUnfinishedPurchases()
            syncSubscriptions()
            refreshPrices()
            // Autosave every 5 minutes while the app is open.
            launch {
                while (true) {
                    delay(com.islandsurvival.app.platform.AutoSaveRules.INTERVAL_MS)
                    autoSaveTick()
                }
            }
            checkWeatherAsk()
            // Hunger keeps rising while the app is open; check it every minute (and the weather,
            // which only asks again every half hour).
            while (true) {
                applyHunger()
                refreshWeather()
                delay(60_000)
            }
        }
    }

    /** 回歸獎勵 (1.0.0) to show on its full screen. */
    var comeback by mutableStateOf<com.islandsurvival.app.domain.ComebackGift?>(null); private set
    private var lastOpenBefore: LocalDate? = null

    fun dismissComeback() { comeback = null }

    private fun noteOpenDay() {
        val today = LocalDate.now().toString()
        if (uiPrefs.lastOpenDay != today) uiPrefs.lastOpenDay = today
    }

    /** Gives the 回歸獎勵 when [lastActive] was long enough ago (the repository checks the rules). */
    private suspend fun checkComeback(lastActive: LocalDate?) {
        val last = lastActive ?: return
        val g = repo.claimComeback(last, LocalDate.now(), System.currentTimeMillis()) ?: return
        comeback = g
        Sounds.play(Sfx.CHEST)
        note(com.islandsurvival.app.domain.InboxKind.REMINDER, tr("歡迎回來", "Welcome back"), g.lines().joinToString("\n"))
        refresh()
    }

    /** Hunger up to now (paused while a focus session runs: the session's settlement handles it). */
    private suspend fun applyHunger() {
        noteOpenDay()
        if (active != null) return
        repo.clampHpToMax()
        val r = repo.applyHunger(System.currentTimeMillis())
        if (r.burned.isNotEmpty()) pendingFire = r.burned.toSet()
        defense = repo.defense()
        r.gameOver?.let {
            gameOver = it
            Sounds.play(Sfx.GAME_OVER)
            note(com.islandsurvival.app.domain.InboxKind.REMINDER, "Game Over", com.islandsurvival.app.domain.GameOverRules.note(it))
        }
        if (r.hpLoss > 0) {
            message = tr("土地貧瘠了：HP −${r.hpLoss}。完成專注就能補充土地養分", "Your land is barren: HP −${r.hpLoss}. Finish a focus session to feed the soil")
            note(com.islandsurvival.app.domain.InboxKind.REMINDER, tr("土地貧瘠了", "Your land is barren"), tr("HP −${r.hpLoss}。完成專注就能補充土地養分", "HP −${r.hpLoss}. Finish a focus session to feed it"))
        }
        Reminders.rescheduleHunger(getApplication())
    }


    /** The app went to the background: plan the island's reminders from the latest state. */
    fun onStop() {
        appForeground = false
        stopRoomLoop()
        IslandWidget.updateAll(getApplication())
        if (!ready) return
        if (com.islandsurvival.app.domain.Exp.on) {
            expSync()
            return
        }
        saveAndUpload()
        viewModelScope.launch { if (active == null) Reminders.rescheduleHunger(getApplication()) else Reminders.cancelHunger(getApplication()) }
    }

    fun updateHungerReminder(v: Boolean) {
        uiPrefs.hungerReminder = v
        hungerReminder = v
        viewModelScope.launch { Reminders.rescheduleHunger(getApplication()) }
    }

    // ---- Shop, bag and paid products -------------------------------------------------------

    /** Real Google Play Billing (store build with playBilling=true); otherwise the simulated payment. */
    val playBilling: Boolean get() = com.islandsurvival.app.BuildConfig.PLAY_BILLING && !com.islandsurvival.app.domain.Exp.on

    /** The activity on screen, for Google Play's payment sheet (held weakly). */
    private var host: java.lang.ref.WeakReference<android.app.Activity>? = null

    // ---- 1.0.0: weekly recap on 今日 (Monday to Wednesday) ------------------------------------

    /** Last week's recap while it is shown (null: not this week, nothing focused, or put away). */
    var weeklyRecap by mutableStateOf<com.islandsurvival.app.domain.WeeklyRecap?>(null); private set

    /** Tests: a recap given by [setRecapForTest] stays (a load on Monday to Wednesday would replace it). */
    private var recapPinnedForTest = false

    private suspend fun loadRecap(today: LocalDate) {
        if (recapPinnedForTest) return
        val week = com.islandsurvival.app.domain.WeeklyRecaps.lastWeek(today)
        weeklyRecap = if (!com.islandsurvival.app.domain.WeeklyRecaps.showing(today) || uiPrefs.recapDismissedWeek == week.toString()) null
        else com.islandsurvival.app.domain.WeeklyRecaps.build(week, repo.weekDigest(week), repo.weekDigest(week.minusDays(7)))
    }

    internal fun setRecapForTest(r: com.islandsurvival.app.domain.WeeklyRecap?) {
        recapPinnedForTest = true
        weeklyRecap = r
    }

    fun dismissRecap() {
        weeklyRecap?.let { uiPrefs.recapDismissedWeek = it.weekStart.toString() }
        weeklyRecap = null
    }

    /** Opens the share sheet with the recap as a picture. */
    fun shareRecap() = viewModelScope.launch {
        val r = weeklyRecap ?: return@launch
        val image = com.islandsurvival.app.platform.RecapImage.render(r, shownIslandName)
        val text = tr(
            "我上週在「孤島求生」專注了 ${r.hoursText}（${r.sessions} 次）。${r.headline}",
            "Last week I focused for ${r.hoursText} (${r.sessions} sessions) in Island Survival. ${r.headline}",
        )
        if (!com.islandsurvival.app.platform.IslandShare.shareImage(getApplication(), image, "recap.png", text, tr("分享專注週報", "Share weekly recap"))) {
            message = tr("分享失敗，請再試一次", "Sharing failed, please try again")
        }
    }

    // ---- 1.0.0: 讀書室 (StudyRoom; docs/supabase/study_rooms.sql) ------------------------------

    /** The room this player is in, as last read (null: none). */
    var studyRoom by mutableStateOf<com.islandsurvival.app.domain.StudyRoom?>(null); private set
    var studyRoomBusy by mutableStateOf(false); private set

    /** The room's page is on screen: check in more often. */
    var studyRoomOpen = false
        set(v) {
            field = v
            if (v) startRoomLoop(now = true)
        }

    val inStudyRoom: Boolean get() = (roomTestSignedIn && studyRoom != null) || (cloudConfigured && cloudSignedIn && uiPrefs.inStudyRoom)

    /** Signed in, as far as 讀書室 is concerned (tests stand in for the server). */
    val roomSignedIn: Boolean get() = roomTestSignedIn || cloudSignedIn
    private var roomTestSignedIn by mutableStateOf(false)
    private var roomJob: kotlinx.coroutines.Job? = null
    private var appForeground = false

    /** Others' sessions seen in the room (member:started → until), for 讀書室加成. */
    private val roomSessions = HashMap<String, Long>()

    private fun roomTask(block: suspend () -> Unit) {
        if (studyRoomBusy) return
        studyRoomBusy = true
        viewModelScope.launch {
            try {
                block()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                message = friendError(e)
            } finally {
                studyRoomBusy = false
            }
        }
    }

    private fun enterRoom(room: com.islandsurvival.app.domain.StudyRoom?) {
        studyRoom = room
        uiPrefs.inStudyRoom = room != null
        if (room != null) {
            noteRoom(room)
            startRoomLoop()
        }
    }

    fun createStudyRoom(name: String) {
        // The server checks the same words (name_ok); checked here first to answer at once.
        if (!com.islandsurvival.app.domain.NameFilter.isClean(name.trim())) {
            message = tr("這個名稱不能用，換一個吧", "That name can’t be used, try another")
            return
        }
        createRoomNow(name)
    }

    private fun createRoomNow(name: String) = roomTask {
        enterRoom(cloud.createStudyRoom(name.trim()))
        beatRoom()
    }

    fun joinStudyRoom(code: String) {
        val c = com.islandsurvival.app.domain.StudyRooms.normalize(code)
        if (!com.islandsurvival.app.domain.StudyRooms.isCode(c)) {
            message = tr("讀書室代碼是 6 個英文字母和數字", "A study room code is 6 letters and digits")
            return
        }
        roomTask {
            val room = cloud.joinStudyRoom(c)
            enterRoom(room)
            beatRoom()
            if (room != null) message = tr("加入了「${room.name}」", "Joined “${room.name}”")
        }
    }

    fun leaveStudyRoom() = roomTask {
        cloud.leaveStudyRoom()
        enterRoom(null)
        roomSessions.clear()
    }

    fun kickStudyMember(m: com.islandsurvival.app.domain.RoomMember) = roomTask {
        studyRoom = cloud.kickStudyMember(m.id)
        message = tr("已請 ${m.name} 離開讀書室", "${m.name} was removed from the room")
    }

    private fun noteRoom(room: com.islandsurvival.app.domain.StudyRoom) {
        val nowMs = System.currentTimeMillis()
        // A session that is no longer the member's current one ended by now at the latest.
        room.members.filter { !it.me }.forEach { m ->
            val current = if (m.state == com.islandsurvival.app.domain.RoomState.FOCUS) "${m.id}:${m.startedMs}" else null
            roomSessions.entries.filter { it.key.startsWith("${m.id}:") && it.key != current && it.value > nowMs }.forEach { it.setValue(nowMs) }
        }
        room.members.filter { !it.me && it.state == com.islandsurvival.app.domain.RoomState.FOCUS }.forEach { m ->
            val start = m.startedMs ?: return@forEach
            val until = m.untilMs ?: return@forEach
            roomSessions["${m.id}:$start"] = until
        }
        // A day is plenty to look back on.
        val old = System.currentTimeMillis() - 86_400_000L
        roomSessions.entries.removeAll { it.value < old }
    }

    /** Tells the room what this player is doing now, and reads the room back. */
    private suspend fun beatRoom() {
        if (!inStudyRoom) return
        val now = time.now()
        val s = active?.let { FocusEngine.normalize(it, now) }?.takeIf { it.status.isActive && it.id != mineSessionId }
        val state = when {
            s == null -> com.islandsurvival.app.domain.RoomState.IDLE
            s.status == FocusStatus.PAUSED -> com.islandsurvival.app.domain.RoomState.PAUSED
            else -> com.islandsurvival.app.domain.RoomState.FOCUS
        }
        val until = s?.let { now.wallMs + FocusEngine.pauseLeftNowMs(it, now) + FocusEngine.remainingMs(it, now) }
        val room = runCatching {
            cloud.studyRoomBeat(state, s?.wallStartMs, until, player.value?.rolledTo(LocalDate.now())?.focusMinutesToday ?: 0)
        }.getOrElse { return } // offline: keep what was last read
        studyRoom = room
        if (room == null) uiPrefs.inStudyRoom = false else noteRoom(room)
    }

    private fun startRoomLoop(now: Boolean = false) {
        if (!appForeground || !inStudyRoom) return
        if (roomJob?.isActive == true) {
            if (now) viewModelScope.launch { beatRoom() }
            return
        }
        roomJob = viewModelScope.launch {
            while (appForeground && inStudyRoom) {
                beatRoom()
                kotlinx.coroutines.delay(if (studyRoomOpen) com.islandsurvival.app.domain.StudyRooms.FAST_BEAT_MS else com.islandsurvival.app.domain.StudyRooms.BEAT_MS)
            }
        }
    }

    private fun stopRoomLoop() {
        roomJob?.cancel()
        roomJob = null
    }

    /** 讀書室加成 for session [s]: others in the room focused for at least half of it. */
    private fun roomBonus(s: FocusSession): Boolean {
        if (roomSessions.isEmpty() || s.id == mineSessionId) return false
        val end = s.endWallMs ?: return false
        val others = roomSessions.map { (k, until) -> k.substringAfterLast(':').toLong() to until }
        return com.islandsurvival.app.domain.StudyRooms.earned(others, s.wallStartMs, end)
    }

    fun openFocusFromRoom() {
        route = Route.Tabs
        selectTab(Tab.FOCUS)
    }

    @androidx.annotation.VisibleForTesting
    internal fun setStudyRoomForTest(room: com.islandsurvival.app.domain.StudyRoom?) {
        roomTestSignedIn = true
        studyRoom = room
        room?.let { noteRoom(it) }
    }

    // ---- 1.0.0: 團隊與副本 (domain/Teams.kt; docs/supabase/teams.sql) --------------------------

    /** The player's team, as last read (null: none, or not read yet: see [teamLoaded]). */
    var team by mutableStateOf<com.islandsurvival.app.domain.Team?>(null); private set
    var teamBusy by mutableStateOf(false); private set
    /** The team was read at least once since the app started. */
    var teamLoaded by mutableStateOf(false); private set
    private var teamReadMs = 0L

    /** A raid the player asked to provide, waiting on the confirm dialog. */
    var raidToStart by mutableStateOf<com.islandsurvival.app.domain.RaidKind?>(null)

    /** The raid whose details are open (from the shop, the team page or the focus tab). */
    var raidDetail by mutableStateOf<com.islandsurvival.app.domain.RaidKind?>(null); private set

    /** A raid story playing: its opening (when it begins) or its ending (once the reward is taken). */
    data class RaidStoryPlay(val kind: com.islandsurvival.app.domain.RaidKind, val pages: List<String>, val ending: Boolean = false, val won: Boolean = false)

    var raidStory by mutableStateOf<RaidStoryPlay?>(null); private set

    /** Whether the open details offer 提供 (not from the shop: it only sells). */
    var raidDetailProvide by mutableStateOf(true); private set

    fun openRaidDetail(kind: com.islandsurvival.app.domain.RaidKind, provide: Boolean = true) {
        raidDetail = kind
        raidDetailProvide = provide
        viewModelScope.launch { defense = repo.defense() }
    }

    fun closeRaidDetail() {
        raidDetail = null
    }

    /** Plays [kind]'s opening (when the team's raid begins, or again from its details while it runs). */
    fun showRaidStory(kind: com.islandsurvival.app.domain.RaidKind) {
        raidStory = RaidStoryPlay(kind, kind.storyPages(team?.members?.size ?: 2))
    }

    fun dismissRaidStory() {
        raidStory = null
    }

    /** The boss strikes handled since the app started (each is also kept once in the ledger). */
    private val struckEvents = mutableSetOf<Long>()

    private fun teamTask(block: suspend () -> Unit) {
        if (teamBusy) return
        teamBusy = true
        viewModelScope.launch {
            try {
                block()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                message = friendError(e)
            } finally {
                teamBusy = false
            }
        }
    }

    /** Reads the team again (at most every minute unless [force]); sends raid hits still waiting first. */
    fun refreshTeam(force: Boolean = false) {
        if (!cloudConfigured || !cloudStore.signedIn) return
        val now = System.currentTimeMillis()
        if (!force && now - teamReadMs < com.islandsurvival.app.domain.Teams.REFRESH_MS) return
        teamReadMs = now
        viewModelScope.launch {
            sendRaidHits()
            retryTeamCards()
            val t = runCatching { cloud.myTeam() }.getOrElse { return@launch } // offline: keep what was last read
            setTeam(t)
        }
    }

    private suspend fun setTeam(t: com.islandsurvival.app.domain.Team?) {
        team = t
        teamLoaded = true
        uiPrefs.inTeam = t != null
        if (t != null) takeTeamPass(t)
        // 1.0.1: my other teams' raids too: a raid I provided leaves the bag, and their bosses strike.
        t?.teams?.filter { !it.current }?.mapNotNull { it.raid }?.forEach { o ->
            if (o.byMe && repo.payRaid(o.id, o.kind, System.currentTimeMillis())) uploadSoon()
            if (o.state != com.islandsurvival.app.domain.RaidState.READY) applyRaidStrikes(o)
        }
        // A raid this player provided comes out of the bag here (once per raid), also if the app closed right after.
        val r = t?.raid ?: return
        if (r.byMe && repo.payRaid(r.id, r.kind, System.currentTimeMillis())) uploadSoon()
        if (r.state != com.islandsurvival.app.domain.RaidState.READY) {
            // The story is told once per raid, when it is first seen begun.
            val seen = uiPrefs.raidStorySeen.split(';').filter { it.isNotBlank() }
            if ("${r.id}" !in seen) {
                uiPrefs.raidStorySeen = (seen + "${r.id}").takeLast(30).joinToString(";")
                if (r.state == com.islandsurvival.app.domain.RaidState.RUNNING) raidStory = RaidStoryPlay(r.kind, r.kind.storyPages(t.members.size))
            }
            applyRaidStrikes(r)
        }
    }

    /** 防禦值 as last worked out (the owned land that isn't burnt). */
    var defense by androidx.compose.runtime.mutableIntStateOf(0); private set

    /** The boss's strikes today, waiting for tomorrow's settlement (the team page shows them). */
    var raidPending by mutableStateOf<com.islandsurvival.app.domain.RaidPending?>(null); private set

    /**
     * 1.0.0: the boss's strikes are settled once a day. Each strike (since I joined) is
     * [com.islandsurvival.app.domain.RaidKind.attackPercent] of max HP (half if I finished a session
     * in the hours before it), a 大招 [com.islandsurvival.app.domain.RaidKind.ultPercent]; the ones
     * from the days before today are taken now, all at once, and today's wait. HP can reach 0.
     */
    private suspend fun applyRaidStrikes(r: com.islandsurvival.app.domain.Raid) {
        val p = player.value ?: return
        val maxHp = p.maxHp()
        val now = System.currentTimeMillis()
        val today = LocalDate.now()
        val dayStart = today.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        defense = repo.defense()
        val off = com.islandsurvival.app.domain.Defense.percent(defense)
        val hits = r.events.map { e ->
            val guarded = !e.ult && repo.focusedBetween(e.atMs - r.kind.attackHours * 3_600_000L, e.atMs)
            val raw = com.islandsurvival.app.domain.RaidDamage.damage(maxHp, if (e.ult) r.kind.ultPercent else r.kind.attackPercent, guarded)
            Triple(e, com.islandsurvival.app.domain.Defense.reduce(raw, off), guarded)
        }
        val (due, later) = hits.partition { it.first.atMs < dayStart }
        raidPending = later.takeIf { it.isNotEmpty() }?.let { l ->
            com.islandsurvival.app.domain.RaidPending(r.kind, l.size, l.count { it.first.ult }, l.sumOf { it.second })
        }
        val fresh = due.filter { it.first.id !in struckEvents }
        if (fresh.isEmpty()) return
        fresh.forEach { struckEvents += it.first.id }
        val lost = repo.raidSettle(today, fresh.map { it.first.id to it.second }, now) ?: return
        val ults = fresh.count { it.first.ult }
        message = tr(
            "副本每日結算：「${r.kind.label}」反擊了 ${fresh.size} 次${if (ults > 0) "（含大招 $ults 次）" else ""}，HP −$lost",
            "Raid daily settlement: ${r.kind.label} struck ${fresh.size} time(s)${if (ults > 0) " ($ults big move(s))" else ""}, HP −$lost",
        )
        repo.takeGameOver()?.let { gameOver = it; Sounds.play(Sfx.GAME_OVER) }
        loadDaily()
        uploadSoon()
    }

    fun createTeam(name: String) {
        val n = name.trim()
        if (n.isEmpty() || !com.islandsurvival.app.domain.NameFilter.isClean(n)) {
            message = if (n.isEmpty()) tr("幫團隊取個名字", "Give your team a name") else tr("這個名稱不能用，換一個吧", "That name can’t be used, try another")
            return
        }
        teamTask {
            setTeam(cloud.createTeam(n))
            teamAdding = false
            message = tr("團隊「$n」建好了，把代碼給隊友吧", "Team “$n” is ready. Share the code with teammates")
        }
    }

    fun joinTeam(code: String) {
        val c = com.islandsurvival.app.domain.StudyRooms.normalize(code)
        if (!com.islandsurvival.app.domain.StudyRooms.isCode(c)) {
            message = tr("團隊代碼是 6 個英文字母和數字", "A team code is 6 letters and digits")
            return
        }
        teamTask {
            val t = cloud.joinTeam(c)
            setTeam(t)
            teamAdding = false
            if (t != null) message = tr("加入了團隊「${t.name}」", "Joined team “${t.name}”")
        }
    }

    /** Leaves the team on screen; another of my teams (if any) shows next. */
    fun leaveTeam() = teamTask {
        val left = team?.name
        cloud.leaveTeam()
        val next = runCatching { cloud.myTeam() }.getOrNull()
        setTeam(next)
        teamAdding = false
        if (left != null) message = if (next != null) tr("已離開「$left」，現在顯示「${next.name}」", "Left “$left”; now showing “${next.name}”")
            else tr("已離開「$left」", "Left “$left”")
    }

    /** 1.0.1: shows another of my teams. */
    fun switchTeam(code: String) {
        if (code == team?.code) { teamAdding = false; return }
        teamTask {
            setTeam(cloud.switchTeam(code))
            teamAdding = false
        }
    }

    /** 1.0.1: the team page shows join / make (for one more team) instead of the team. */
    var teamAdding by mutableStateOf(false)

    fun kickTeamMember(m: com.islandsurvival.app.domain.TeamMember) = teamTask {
        setTeam(cloud.kickTeamMember(m.id))
        message = tr("已請 ${m.name} 離開團隊", "${m.name} was removed from the team")
    }

    /** The leader's settings (null: unchanged); the server checks who may change what. */
    fun updateTeam(
        name: String? = null, notice: String? = null, showFocus: Boolean? = null, open: Boolean? = null,
        raidRule: com.islandsurvival.app.domain.RaidRule? = null, emblem: Int? = null,
    ) {
        val n = name?.trim()
        if (n != null && (n.isEmpty() || !com.islandsurvival.app.domain.NameFilter.isClean(n))) {
            message = if (n.isEmpty()) tr("幫團隊取個名字", "Give your team a name") else tr("這個名稱不能用，換一個吧", "That name can’t be used, try another")
            return
        }
        val nt = notice?.trim()?.take(com.islandsurvival.app.domain.Teams.NOTICE_MAX)
        if (nt != null && nt.isNotEmpty() && !com.islandsurvival.app.domain.NameFilter.isClean(nt)) {
            message = tr("公告裡有不能用的字，改一下吧", "The notice has words that can't be used")
            return
        }
        teamTask {
            setTeam(cloud.updateTeam(n, nt, showFocus, open, raidRule, emblem))
            message = tr("團隊設定已更新", "Team settings saved")
        }
    }

    fun transferTeamLeader(m: com.islandsurvival.app.domain.TeamMember) = teamTask {
        setTeam(cloud.transferTeamLeader(m.id))
        message = tr("${m.name} 現在是隊長了", "${m.name} leads the team now")
    }

    fun setTeamVice(m: com.islandsurvival.app.domain.TeamMember, on: Boolean) = teamTask {
        setTeam(cloud.setTeamVice(m.id, on))
        message = if (on) tr("${m.name} 成為副隊長", "${m.name} is a vice leader") else tr("${m.name} 不再是副隊長", "${m.name} is no longer a vice leader")
    }

    fun newTeamCode() = teamTask {
        setTeam(cloud.newTeamCode())
        message = tr("換好新代碼了，舊代碼不能再用", "New code ready; the old code no longer works")
    }

    /** Buys a 群島月卡 for my team (Google Play). */
    fun buyTeamCard() {
        val t = team
        when {
            t == null -> message = tr("先建立或加入一個團隊", "Make or join a team first")
            t.suspended != null -> message = tr("這個團隊被停權了，暫時不能買群島月卡", "This team is suspended")
            t.card?.auto == true -> message = if (t.card.payer) tr("你已經在訂閱群島月卡了，每月會自動續訂", "You already subscribe; it renews every month")
                else tr("${t.card.by} 已經在訂閱群島月卡，全隊都享有，不用再買", "${t.card.by} already subscribes for the whole team")
            else -> requestPurchase(Purchase.TeamCard)
        }
    }

    /** Starts a bought card on the server, or keeps its token to try again ([retryTeamCards]). */
    private suspend fun activateTeamCard(token: String): com.islandsurvival.app.domain.Team? {
        val t = try {
            cloud.activateTeamCard(token)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
        if (t == null) {
            uiPrefs.teamCardQueue = (uiPrefs.teamCardQueue.split(';').filter { it.isNotBlank() && it != token } + token).takeLast(5).joinToString(";")
        } else {
            uiPrefs.teamCardQueue = uiPrefs.teamCardQueue.split(';').filter { it.isNotBlank() && it != token }.joinToString(";")
            setTeam(t)
        }
        return t
    }

    /** Cards paid for but not started yet (no network then). */
    private suspend fun retryTeamCards() {
        for (token in uiPrefs.teamCardQueue.split(';').filter { it.isNotBlank() }) {
            val t = try {
                cloud.activateTeamCard(token)
            } catch (e: com.islandsurvival.app.platform.CloudException) {
                // Not a card the server knows (yet), or not in a team: try again next time, unless it's refused for good.
                if ("no_team_card" in e.code || "team_card_left" in e.code) uiPrefs.teamCardQueue = uiPrefs.teamCardQueue.split(';').filter { it != token }.joinToString(";")
                null
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                return
            } ?: continue
            uiPrefs.teamCardQueue = uiPrefs.teamCardQueue.split(';').filter { it.isNotBlank() && it != token }.joinToString(";")
            team = t
            message = tr("群島月卡啟用了！", "The archipelago card is on!")
        }
    }

    /** With a 群島月卡 on, this month's 豪華通行證 (once a month; the server counts the seats). */
    private suspend fun takeTeamPass(t: com.islandsurvival.app.domain.Team) {
        if (t.card == null || t.suspended != null) return
        val month = java.time.YearMonth.from(com.islandsurvival.app.domain.PassThemes.today()).toString()
        if (repo.passPremium(month) && t.passMonth == month) return
        val got = t.passMonth ?: try {
            cloud.claimTeamPass()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: com.islandsurvival.app.platform.CloudException) {
            if ("team_card_full" in e.code && !repo.passPremium(month)) message = com.islandsurvival.app.domain.Teams.error(e.code)
            return
        } catch (e: Exception) {
            return
        }
        if (got.matches(Regex("\\d{4}-\\d{2}")) && repo.markTeamPass(got, System.currentTimeMillis())) {
            message = tr("群島月卡：你拿到 ${got.substringAfter('-').toInt()} 月豪華通行證了！", "Archipelago card: you've got the deluxe pass for $got!")
            uploadSoon()
            loadDaily()
        }
    }

    /** 1.0.5: opens one more team 讀書室 and goes in (one room at a time: I leave the one I'm in). */
    fun newTeamRoom(name: String) = teamTask {
        val room = cloud.newTeamStudyRoom(name.trim())
        enterRoom(room)
        beatRoom()
        if (room != null) route = Route.StudyRoom
        teamReadMs = 0L
    }

    /** 1.0.5: goes into the team room [code] (or back to it, if I'm already there). */
    fun joinTeamRoom(code: String) {
        if (inStudyRoom && studyRoom?.code == code) {
            route = Route.StudyRoom
            return
        }
        teamTask {
            val room = cloud.joinStudyRoom(code)
            enterRoom(room)
            beatRoom()
            if (room != null) route = Route.StudyRoom
            teamReadMs = 0L
        }
    }

    /** The team's 讀書室: joins the open one, or opens one; then shows it. */
    fun openTeamRoom() = teamTask {
        val room = cloud.openTeamStudyRoom()
        enterRoom(room)
        beatRoom()
        if (room != null) route = Route.StudyRoom
        teamReadMs = 0L
    }

    /** Asks to provide [kind] from the bag to the team (the confirm dialog), or explains why it can't now. */
    fun askStartRaid(kind: com.islandsurvival.app.domain.RaidKind) {
        val t = team
        when {
            !cloudStore.signedIn && !roomTestSignedIn -> message = tr("先登入 Google 帳號，再加入團隊", "Sign in with Google, then join a team")
            t == null -> {
                message = tr("副本要和團隊一起打：先建立或加入一個團隊", "Raids are fought as a team: make or join a team first")
                route = Route.Team
            }
            t.raid?.let { it.ready || it.running(System.currentTimeMillis()) } == true -> message = tr("團隊已經有一個副本了，打完再開下一個", "Your team already has a raid; finish it first")
            kind.member && !subscribed() -> {
                message = tr("「${kind.label}」是會員限定副本：要島主月卡才能提供，不過隊友提供了你就能一起打", "“${kind.label}” is members-only: an island pass lets you provide it, but you can fight one a teammate provides")
                requestPurchase(Purchase.Membership)
            }
            (raidStock.value[kind] ?: 0) < 1 -> {
                message = tr("背包裡沒有「${kind.label}」，先買一個", "No “${kind.label}” in your bag; get one first")
                raidDetail = kind
            }
            else -> raidToStart = kind
        }
    }

    /**
     * Gets one [kind] into the bag: coins or diamonds here, a 副本券 on Google Play, a past 豪華通行證
     * raid with diamonds in the 會員專區.
     */
    fun buyRaid(kind: com.islandsurvival.app.domain.RaidKind) {
        if (buyingBuilding) return
        if (kind.member && !subscribed()) {
            message = tr("「${kind.label}」是會員限定副本：要島主月卡才能買和提供（隊友提供的你都能一起打）", "“${kind.label}” is members-only: an island pass lets you buy and provide it (you can fight a teammate's)")
            return
        }
        when (kind.pay) {
            com.islandsurvival.app.domain.RaidPay.TICKET -> {
                if (kind.member && !subscribed()) {
                    message = tr("會員限定的限定副本要島主月卡才能買", "This members-only limited raid needs an island pass")
                    return
                }
                // Limited raids: swap a 副本券 for it (the confirm offers to buy one when there's none).
                raidToBuy = kind
                return
            }
            else -> Unit
        }
        // Coins or diamonds: first the confirm with how many and the total (like items).
        raidToBuy = kind
    }

    /** Buys one 副本券 on Google Play (it goes to the bag, then redeems for any limited raid). */
    fun buyRaidTicket() {
        requestPurchase(Purchase.RaidTicket)
    }

    /** A raid waiting for the buy confirm (how many, and the total). */
    var raidToBuy by mutableStateOf<com.islandsurvival.app.domain.RaidKind?>(null)

    /** Buys [quantity] of [kind] into the bag, once confirmed. */
    fun confirmBuyRaid(kind: com.islandsurvival.app.domain.RaidKind, quantity: Int) {
        raidToBuy = null
        if (buyingBuilding || quantity < 1) return
        buyingBuilding = true
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val c = try {
                if (kind.limited) repo.redeemRaidTickets(kind, quantity, now)
                else if (kind.pass) repo.buyPastRaid(kind, now, quantity = quantity) else repo.buyRaid(kind, now, quantity)
            } finally {
                buyingBuilding = false
            }
            Sounds.play(if (c == PlaceCheck.OK) Sfx.COIN else Sfx.ERROR)
            message = if (c == PlaceCheck.OK) {
                uploadSoon()
                if (kind.limited) tr("兌換好了：用 $quantity 張副本券換到「${kind.label}」×$quantity，已放進背包。到團隊頁按「提供副本」就能開打", "Redeemed $quantity ticket(s) for “${kind.label}” ×$quantity, now in your bag. Provide it from the team page")
                else tr("買好了：副本「${kind.label}」×$quantity，已放進背包。到團隊頁按「提供副本」就能開打", "Bought: raid “${kind.label}” ×$quantity, now in your bag. Provide it from the team page")
            } else {
                c.message
            }
            loadDaily()
        }
    }

    /** The confirm dialog's 提供: the server keeps it ready for me to start, then it is paid ([setTeam]). */
    fun startRaid(kind: com.islandsurvival.app.domain.RaidKind) {
        raidToStart = null
        raidDetail = null
        teamTask {
            setTeam(cloud.prepareTeamRaid(kind, subscribed()))
            Sounds.play(Sfx.PURCHASE)
            message = tr("「${kind.label}」準備好了！等隊友都到齊，再到團隊頁按「開始」", "“${kind.label}” is ready! Press Start on the team page when your team is set")
            teamSection = TeamSection.RAID
            route = Route.Team
        }
    }

    /** Starts the raid I provided; its story plays ([setTeam]). */
    fun beginRaid() = teamTask {
        setTeam(cloud.beginTeamRaid())
        Sounds.play(Sfx.CHEST)
    }

    /** 1.0.11: 加入 or 不參加 the current team's raid. Only those who joined hit it and share its reward. */
    fun joinRaid(join: Boolean) {
        val raid = team?.raid ?: return
        teamTask {
            setTeam(cloud.joinTeamRaid(raid.id, join))
            message = if (join) tr("加入「${raid.kind.label}」了！之後完成的專注都會打牠", "You joined “${raid.kind.label}”! Sessions you finish from now on hit it")
            else tr("這次不參加「${raid.kind.label}」，之後還可以在團隊頁加入", "You're sitting out “${raid.kind.label}”; you can still join on the team page")
        }
    }

    /** Takes back the raid I provided before it starts; it goes back into the bag. */
    fun cancelRaid() = teamTask {
        val (t, c) = cloud.cancelTeamRaid()
        if (c != null && repo.refundRaid(c.id, c.kind, System.currentTimeMillis())) uploadSoon()
        setTeam(t)
        message = if (c == null) tr("副本取消了", "Raid cancelled") else tr("「${c.kind.label}」取消了，放回背包", "“${c.kind.label}” cancelled and back in your bag")
    }

    /** Takes a finished raid's reward (the server hands each out once). */
    fun claimRaid(c: com.islandsurvival.app.domain.RaidClaim) = teamTask {
        val got = try {
            cloud.claimRaidReward(c.id) ?: c
        } catch (e: com.islandsurvival.app.platform.CloudException) {
            // Taken on the server but not here (the app closed half way): given here now.
            if ("already_claimed" in e.code) c else throw e
        }
        if (repo.grantRaidReward(got, System.currentTimeMillis())) {
            Sounds.play(Sfx.CHEST)
            message = raidRewardText(got)
            // Then its ending plays by itself.
            raidStory = RaidStoryPlay(got.kind, got.kind.endingPages(got.teamWon), ending = true, won = got.teamWon)
            loadDaily()
            saveAndUpload()
        } else {
            message = tr("這個副本的獎勵已經領過了", "You've already claimed this raid's reward")
        }
        teamReadMs = 0L
        setTeam(runCatching { cloud.myTeam() }.getOrDefault(team?.let { t -> t.copy(unclaimed = t.unclaimed.filter { it.id != c.id }) }))
    }

    fun raidRewardText(c: com.islandsurvival.app.domain.RaidClaim): String = if (c.won) {
        val r = c.kind.reward
        val coins = com.islandsurvival.app.domain.Teams.raidCoins(r.coins, c.bonus)
        tr("打倒了「${c.kind.label}」！金幣 +$coins${if (c.bonus) "（群島月卡加成）" else ""}、鑽石 +${r.diamonds}、${r.building.label}（在圖鑑和背包裡）",
            "Beat “${c.kind.label}”! Coins +$coins${if (c.bonus) " (archipelago card bonus)" else ""}, diamonds +${r.diamonds}, ${r.building.label} (in your bag)")
    } else {
        val coins = com.islandsurvival.app.domain.Teams.raidCoins(com.islandsurvival.app.domain.Teams.consolation(c.kind, c.minutes), c.bonus)
        if (c.underNeed) tr("打倒了「${c.kind.label}」！你造成 ${c.minutes} 傷害，沒到完整獎勵的 ${c.need}：安慰獎金幣 +$coins",
            "Beat “${c.kind.label}”! You dealt ${c.minutes}, under the ${c.need} for the full reward: coins +$coins")
        else tr("「${c.kind.label}」沒打完，你專注了 ${c.minutes} 分：金幣 +$coins", "“${c.kind.label}” got away. Your ${c.minutes} min: coins +$coins")
    }

    /**
     * A finished session hits the team's raid, wherever it was started (the focus tab, a mine run…):
     * 1 minute = 1 HP. Queued (it survives no network), then sent.
     */
    private suspend fun queueRaidHit(s: FocusSession) {
        if (!uiPrefs.inTeam) return
        // A mine run has no set length: the minutes actually dug count.
        val minutes = if (s.id == mineSessionId) ((s.activeMsAtEnd ?: 0L) / 60_000L).toInt() else s.targetMinutes
        if (minutes <= 0) return
        // 連續天數 from the save (today's count is already in: the day was settled before this).
        val streak = repo.currentPlayer()?.streak?.let { StreakRules.rollover(it, LocalDate.now()).streak.count } ?: 1
        uiPrefs.raidQueue = (uiPrefs.raidQueue.split(';').filter { it.isNotBlank() } + "${s.wallStartMs}:$minutes:$streak").takeLast(20).joinToString(";")
        viewModelScope.launch {
            sendRaidHits()
            teamReadMs = 0L
            refreshTeam()
        }
    }

    private var sendingHits = false

    /** "（連續天數 +10%）" after a hit's damage; nothing at ±0. */
    private fun bonusText(pct: Int): String = when {
        pct > 100 -> tr("（連續天數加成）", " (streak bonus)")
        pct < 100 -> tr("（連續天數斷了，傷害降低）", " (streak broken: less damage)")
        else -> ""
    }

    private suspend fun sendRaidHits() {
        if (sendingHits || !cloudConfigured || !cloudStore.signedIn) return
        sendingHits = true
        try {
            val now = System.currentTimeMillis()
            for (item in uiPrefs.raidQueue.split(';').filter { it.isNotBlank() }) {
                val parts = item.split(':')
                val start = parts.getOrNull(0)?.toLongOrNull()
                val minutes = parts.getOrNull(1)?.toIntOrNull()
                val streak = parts.getOrNull(2)?.toIntOrNull() ?: 1
                val drop = start == null || minutes == null || now - start > 86_400_000L
                if (!drop) {
                    val hit = try {
                        cloud.reportRaidFocus("s$start", start!!, minutes!!, streak)
                    } catch (e: com.islandsurvival.app.platform.CloudException) {
                        null // the server said no (not in a team…): don't send it again
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        return // no network: try again later
                    }
                    if (hit != null && !hit.joined) {
                        message = tr("你還沒加入團隊的副本，這次專注沒有打到牠：到團隊頁按「加入」", "You haven't joined your team's raid, so this session didn't hit it: press Join on the team page")
                    } else if (hit != null && hit.credited > 0 && hit.rageMax > 0 && !hit.won && hit.rage * 10 >= hit.rageMax * 8) {
                        message = tr("對魔王造成 ${hit.credited} 傷害${bonusText(hit.pct)}！Boss 怒氣快滿了", "${hit.credited} damage to the boss${bonusText(hit.pct)}! It's nearly enraged")
                    } else if (hit != null && hit.credited > 0) {
                        message = if (hit.won) tr("副本打倒了！到團隊頁領獎勵", "Raid beaten! Claim the reward on the team page")
                        else tr("對魔王造成 ${hit.credited} 傷害${bonusText(hit.pct)}（HP ${(hit.hp - hit.done).coerceAtLeast(0)}/${hit.hp}）", "${hit.credited} damage to the boss${bonusText(hit.pct)} (HP ${(hit.hp - hit.done).coerceAtLeast(0)}/${hit.hp})")
                    }
                }
                uiPrefs.raidQueue = uiPrefs.raidQueue.split(';').filter { it.isNotBlank() && it != item }.joinToString(";")
            }
        } finally {
            sendingHits = false
        }
    }

    @androidx.annotation.VisibleForTesting
    internal fun setTeamForTest(t: com.islandsurvival.app.domain.Team?) {
        roomTestSignedIn = true
        team = t
        teamLoaded = true
    }

    /** Runs [setTeam] as a refresh would (story, strikes, payment). */
    @androidx.annotation.VisibleForTesting
    internal suspend fun applyTeamForTest(t: com.islandsurvival.app.domain.Team?) {
        roomTestSignedIn = true
        setTeam(t)
    }

    // ---- 1.0.0: 封印加成 (SealBonus) ------------------------------------------------------------

    /** The player's most-used apps over the last week (package to label), most used first. */
    var heavyApps by mutableStateOf<List<Pair<String, String>>>(emptyList()); private set

    /** The apps really used this week (only those count for 封印加成). */
    private var usedApps by mutableStateOf<Set<String>>(emptySet())
    private var heavyAppsAtMs = 0L

    /** Reads the week's screen time again at most once an hour (needs usage access). */
    private suspend fun loadHeavyApps(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - heavyAppsAtMs < 3_600_000L) return
        heavyAppsAtMs = now
        val app = getApplication<Application>()
        val (heavy, used) = withContext(Dispatchers.IO) {
            val totals = usage.foregroundTotals(now - com.islandsurvival.app.domain.SealBonus.WINDOW_DAYS * 86_400_000L, now)
                ?: return@withContext emptyList<Pair<String, String>>() to emptySet<String>()
            val homes = runCatching {
                app.packageManager.queryIntentActivities(android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_HOME), 0)
                    .map { it.activityInfo.packageName }.toSet()
            }.getOrDefault(emptySet())
            val candidates = totals.filterKeys {
                it != app.packageName && it !in homes && !com.islandsurvival.app.platform.SystemApps.isSystem(app, it)
            }
            com.islandsurvival.app.domain.SealBonus.heavyApps(candidates).map { it to com.islandsurvival.app.platform.InstalledApps.labelOf(app, it) } to
                com.islandsurvival.app.domain.SealBonus.usedApps(candidates)
        }
        heavyApps = heavy
        usedApps = used
    }

    @androidx.annotation.VisibleForTesting
    internal fun setHeavyAppsForTest(apps: List<Pair<String, String>>, used: Set<String> = apps.map { it.first }.toSet()) {
        heavyApps = apps
        usedApps = used
        heavyAppsAtMs = System.currentTimeMillis()
    }

    /** 封印加成 for the apps sealed now. */
    fun sealBoost(sealed: Set<String>): com.islandsurvival.app.domain.SealBoost =
        com.islandsurvival.app.domain.SealBonus.boost(sealed, heavyApps.map { it.first }, usedApps)

    /** The most-used apps not sealed yet (labels), for the +25% hint. */
    fun sealMissing(sealed: Set<String>): List<String> {
        val missing = com.islandsurvival.app.domain.SealBonus.missing(sealed, heavyApps.map { it.first }).toSet()
        return heavyApps.filter { it.first in missing }.map { it.second }
    }

    /** The boost a session started with, no more than the apps sealed at its end give. */
    private fun sealBoostAtEnd(sessionId: Long, sealed: Set<String>): com.islandsurvival.app.domain.SealBoost {
        val (id, enc) = uiPrefs.sealBoost.split(':', limit = 2).takeIf { it.size == 2 } ?: return com.islandsurvival.app.domain.SealBoost()
        if (id.toLongOrNull() != sessionId) return com.islandsurvival.app.domain.SealBoost()
        val start = com.islandsurvival.app.domain.SealBoost.decode(enc) ?: return com.islandsurvival.app.domain.SealBoost()
        val end = sealBoost(sealed)
        return if (end.percent < start.percent) end else start
    }

    // ---- 1.0.0: holiday greeting on 今日 (Holidays) ----------------------------------------------

    /** Today's holiday while its greeting is shown (null: none, or put away). */
    var holiday by mutableStateOf<com.islandsurvival.app.domain.Holiday?>(null); private set

    /** Set by tests: a later refresh (with the real date) mustn't take their holiday away. */
    private var holidayPinnedForTest = false

    private fun loadHoliday(today: LocalDate) {
        if (holidayPinnedForTest) return
        holiday = com.islandsurvival.app.domain.Holidays.on(today)?.takeIf { it.key != uiPrefs.holidayDismissed }
    }

    internal fun setHolidayForTest(h: com.islandsurvival.app.domain.Holiday?) {
        holidayPinnedForTest = true
        holiday = h
    }

    fun dismissHoliday() {
        holiday?.let { uiPrefs.holidayDismissed = it.key }
        holiday = null
    }

    // ---- 1.0.15: the 2027 new-year animation (NewYear2027) ---------------------------------------

    /** The 2027 animation is up (or waiting for the focus, level-up or story in front of it). */
    var newYearOpen by mutableStateOf(false); private set

    /** Fireworks over the island: all of 2027-01-01 (they stop within a minute of midnight). */
    var newYearFireworks by mutableStateOf(false); private set

    /** Set by tests: the day [checkNewYear] goes by, whatever the clock says. */
    internal var newYearDayForTest: LocalDate? = null

    /** On resume and every minute (so it also plays at midnight with the game open). */
    fun checkNewYear(today: LocalDate = LocalDate.now()) {
        val day = newYearDayForTest ?: today
        newYearFireworks = com.islandsurvival.app.domain.NewYear2027.fireworks(day)
        if (!newYearOpen && com.islandsurvival.app.domain.NewYear2027.show(day, uiPrefs.newYear2027Seen)) newYearOpen = true
    }

    /** It's on screen: from now on it never comes back, even if the app is closed halfway. */
    fun newYearSeen() {
        uiPrefs.newYear2027Seen = true
    }

    fun dismissNewYear() {
        uiPrefs.newYear2027Seen = true
        newYearOpen = false
    }

    // ---- 1.0.0: sign-in reminder for guests -----------------------------------------------------

    /** 1.0.0: 今日's sign-in reminder for players without an account (GuestBackupRules). */
    var guestBackupSnoozedMs by mutableStateOf(uiPrefs.guestBackupSnoozedMs); private set

    fun showGuestBackup(level: Int): Boolean = com.islandsurvival.app.domain.GuestBackupRules.show(
        cloudSignedIn, cloudConfigured, level, guestBackupSnoozedMs, System.currentTimeMillis(),
    )

    fun snoozeGuestBackup() {
        guestBackupSnoozedMs = System.currentTimeMillis()
        uiPrefs.guestBackupSnoozedMs = guestBackupSnoozedMs
    }

    // ---- 1.0.0: Google Play rating card, at most once a week (ReviewRules) ----------------------

    /** A focus session just finished well: ask for a rating once the player is back on the tabs. */
    private var reviewPending = false

    /** Shows Google's rating card; tests swap it to count the calls. */
    internal var reviewLauncher: (android.app.Activity) -> Unit = { com.islandsurvival.app.platform.ReviewPrompt.launch(it) }

    /** The card only works for Play installs; tests turn this on. */
    internal var reviewAllowed: () -> Boolean = { com.islandsurvival.app.platform.InstallSource.fromPlay(getApplication()) }

    /** Called when the tabs are on screen with nothing over them (MainActivity). */
    fun maybeAskReview() {
        if (!reviewPending) return
        reviewPending = false
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            if (!reviewAllowed()) return@launch
            if (!com.islandsurvival.app.domain.ReviewRules.due(now, uiPrefs.reviewAskedMs, repo.completedSessions())) return@launch
            val a = host?.get() ?: return@launch
            uiPrefs.reviewAskedMs = now
            reviewLauncher(a)
        }
    }

    fun attachActivity(activity: android.app.Activity?) {
        host = activity?.let { java.lang.ref.WeakReference(it) }
    }

    private val billing: BillingGateway by lazy {
        if (playBilling) {
            com.islandsurvival.app.platform.PlayBilling(getApplication(), { host?.get() }, { cloudStore.userId }) { productId, token ->
                runCatching { cloud.verifyPurchase(productId, token) }.getOrDefault(com.islandsurvival.app.platform.Verified.NO)
            }
        } else {
            MockBilling
        }
    }

    fun openDiamondShop() = openShop(if (payments) ShopSection.DIAMONDS else ShopSection.BUILDINGS)

    /** The team page's open tab (kept while visiting other pages). */
    var teamSection by mutableStateOf(TeamSection.RAID)

    /** The bag opened on its 副本 (from the team page's 提供副本); the bag takes it once. */
    var bagRaidsRequest by mutableStateOf(false)

    fun openBagRaids() {
        buildMode = false
        expandMode = false
        bagRaidsRequest = true
        route = Route.Tabs
        tab = Tab.BAG
    }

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
        message = if (c == ItemCheck.OK) tr("買好了：${item.label}", "Bought: ${item.label}") + (if (quantity > 1) " ×$quantity" else "") + tr("，已放進背包", ", now in your bag") else c.message
        if (c == ItemCheck.OK) uploadSoon()
        loadDaily()
    }

    /** True while a building purchase is being written, so a second tap can't buy it twice. */
    var buyingBuilding by mutableStateOf(false); private set

    fun buyBuilding(type: BuildingType, quantity: Int = 1) {
        if (buyingBuilding) return
        buyingBuilding = true
        viewModelScope.launch {
            // Animals go straight onto the island (競賽版); the bag only keeps the ones called back.
            if (type.isAnimal) {
                val r = try {
                    repo.buyAnimal(type, System.currentTimeMillis(), quantity)
                } finally {
                    buyingBuilding = false
                }
                Sounds.play(if (r.check == PlaceCheck.OK) Sfx.PLACE else Sfx.ERROR)
                if (r.check == PlaceCheck.OK) {
                    uploadSoon()
                    detailBuilding = null
                    tutorialDid(TutorialGoal.BOUGHT)
                    message = "${type.label}" + (if (quantity > 1) " ×$quantity" else "") + tr(" 已經在島上走來走去了", " is now wandering the island") +
                        if (r.toBag > 0) tr("（島上沒有空地，${r.toBag} 隻先放在背包）", " (no free space on the island, so ${r.toBag} went to your bag)") else ""
                } else {
                    message = r.check.message
                }
                loadDaily()
                return@launch
            }
            val c = try {
                repo.buyBuilding(type, System.currentTimeMillis(), quantity)
            } finally {
                buyingBuilding = false
            }
            Sounds.play(if (c == PlaceCheck.OK) Sfx.COIN else Sfx.ERROR)
            if (c == PlaceCheck.OK) {
                uploadSoon()
                // Bought: close its page so the next one is one tap away, and say so.
                detailBuilding = null
                tutorialDid(TutorialGoal.BOUGHT)
                message = tr("買好了：${type.label}", "Bought: ${type.label}") + (if (quantity > 1) " ×$quantity" else "") + tr("，已放進背包。到島嶼的建造模式放置", ", now in your bag. Place it in the island’s build mode")
            } else {
                message = c.message
            }
            loadDaily()
        }
    }

    /** 過季限定 (1.0.0): members buy a past month's pass building with diamonds. */
    fun buyLimited(type: BuildingType) {
        if (buyingBuilding) return
        buyingBuilding = true
        viewModelScope.launch {
            val c = try {
                repo.buyLimited(type, System.currentTimeMillis())
            } finally {
                buyingBuilding = false
            }
            Sounds.play(if (c == PlaceCheck.OK) Sfx.COIN else Sfx.ERROR)
            message = if (c == PlaceCheck.OK) {
                uploadSoon()
                tr("買好了：${type.label}，已放進背包。到島嶼的建造模式放置", "Bought: ${type.label}, now in your bag. Place it in the island’s build mode")
            } else {
                c.message
            }
            loadDaily()
        }
    }

    /** Bag: let one more [type] out onto the island. */
    fun releaseAnimal(type: BuildingType) = viewModelScope.launch {
        val c = repo.releaseAnimal(type, System.currentTimeMillis())
        Sounds.play(if (c == PlaceCheck.OK) Sfx.PLACE else Sfx.ERROR)
        if (c != PlaceCheck.OK) message = c.message
    }

    /** Bag: call one [type] back from the island. */
    fun recallAnimal(type: BuildingType) = viewModelScope.launch {
        val c = repo.recallAnimal(type)
        Sounds.play(if (c == PlaceCheck.OK) Sfx.TAP else Sfx.ERROR)
        if (c != PlaceCheck.OK) message = c.message
    }

    fun useItem(item: ShopItem) {
        if (item.kind == ItemKind.FERTILIZE) {
            startFertilize(item)
            return
        }
        viewModelScope.launch {
            val c = repo.useItem(item, System.currentTimeMillis())
            repo.takeGameOver()?.let { gameOver = it; Sounds.play(Sfx.GAME_OVER) }
            Sounds.play(if (c == ItemCheck.OK) Sfx.ITEM else Sfx.ERROR)
            message = if (c == ItemCheck.OK) {
                when (item.kind) {
                    ItemKind.HEAL -> tr("${item.label}：HP 回復了", "${item.label}: HP restored")
                    ItemKind.FOOD -> tr("${item.label}：土地養分增加了", "${item.label}: soil nutrients up")
                    ItemKind.BOOST -> tr("下一場專注的金幣翻倍", "Coins doubled for your next focus session")
                    ItemKind.REST -> tr("今天休息：今天剩下的時間土地不會貧瘠", "Rest day: the land won’t go barren for the rest of today")
                    ItemKind.BUFF -> tr("${item.label}生效了", "${item.label} is active")
                    ItemKind.FULL -> tr("${item.label}：一段時間內土地不會貧瘠", "${item.label}: the land won’t go barren for a while")
                    ItemKind.ELIXIR -> tr("${item.label}：HP 回復、土地養分增加了", "${item.label}: HP restored and soil nutrients up")
                    ItemKind.VACATION -> tr("今天休假：不算進連續天數，連續也不會中斷", "Day off: it doesn’t count toward your streak, and your streak won’t break")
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
            message = tr("這個版本還沒有開放購買", "Purchases aren't open in this version")
            return
        }
        // Google Play purchases are checked by the server for the signed-in account.
        if (playBilling && !cloudStore.signedIn) {
            message = tr("先登入 Google 帳號才能購買（購買紀錄會綁在帳號上）", "Sign in with Google to buy (purchases are tied to your account)")
            return
        }
        if (pendingPurchase != null) return // one purchase at a time
        pendingPurchase = p
        checkoutResult = null
        if (playBilling) {
            // 1.0.1: straight to Google Play's own payment sheet (it shows the item and the price,
            // and the player confirms there); no checkout page of ours in between.
            viewModelScope.launch {
                try {
                    if (confirmPurchaseNow()) {
                        checkoutResult?.takeIf { it.isNotEmpty() }?.let { message = tr("購買完成：", "Bought: ") + it.joinToString(tr("、", ", ")) }
                    }
                } finally {
                    pendingPurchase = null
                    checkoutResult = null
                }
            }
            return
        }
        // Builds without Google Play (tests, the simulated store): the checkout page.
        route = Route.Checkout
    }

    fun finishCheckout() {
        val fromPass = pendingPurchase.let { it == Purchase.PassPremium || it is Purchase.SpecialPass }
        val gift = pendingPurchase.let { it is Purchase.Gift || it is Purchase.GiftPack }
        val raid = pendingPurchase == Purchase.RaidTicket || pendingPurchase == Purchase.TeamCard
        pendingPurchase = null
        checkoutResult = null
        // A gift for a friend goes back to that friend's gift page.
        if (gift && giftTo != null) {
            route = Route.Gift
            return
        }
        if (raid && team != null) {
            route = Route.Team
            return
        }
        route = Route.Tabs
        tab = if (fromPass) Tab.TODAY else Tab.SHOP
        if (fromPass) todaySection = TodaySection.PASS
    }

    /** Paid purchases the server knows about (Google Play builds; 0 otherwise). */
    private var serverPaid = 0

    /** Paid purchases so far: decides the first-purchase discounts ([com.islandsurvival.app.domain.FirstPurchase]). */
    var paidBefore by androidx.compose.runtime.mutableIntStateOf(0); private set

    /** What [base] costs this time, after the first-purchase discount. */
    fun priceOf(base: Int): Int = com.islandsurvival.app.domain.FirstPurchase.price(base, paidBefore)

    /** What a diamond or coin top-up costs: 島主月卡 members get 8 折 (or the first-purchase discount when better). */
    fun topUpPrice(base: Int): Int = com.islandsurvival.app.domain.FirstPurchase.price(base, paidBefore, subscribed())

    /** The simulated payment was confirmed: grant the product right away (no charge in the test build). */
    /**
     * 1.0.0: what Google Play charges now, in NT$, by product id. A price lowered in Play Console
     * (a sale, any time) shows in the shop as the list price struck through and this one.
     */
    var playPrices by mutableStateOf<Map<String, Int>>(emptyMap()); private set

    /** Reads today's prices from Google Play (release build); quietly keeps the old ones offline. */
    fun refreshPrices() {
        if (!playBilling) return
        viewModelScope.launch {
            val ids = com.islandsurvival.app.domain.PlayProducts.all().map { it.first }
            runCatching { billing.prices(ids) }.getOrNull()?.takeIf { it.isNotEmpty() }?.let { playPrices = it }
            runCatching { billing.subscriptionSteps(ids) }.getOrNull()?.let { playSteps = it }
        }
    }

    /** 1.0.7: subscriptions' prices month by month from Google Play (an introductory offer). */
    var playSteps by mutableStateOf<Map<String, List<Int>>>(emptyMap()); private set

    /** "第 1 個月 NT$…，之後每月 NT$…" for a subscription with an introductory offer; null without one. */
    fun subscriptionStepsText(productId: String): String? =
        playSteps[productId]?.let(com.islandsurvival.app.domain.SubscriptionSteps::text)

    @androidx.annotation.VisibleForTesting
    internal fun setPlayStepsForTest(steps: Map<String, List<Int>>) {
        playSteps = steps
    }

    /** Tests: the prices Google Play would report. */
    @androidx.annotation.VisibleForTesting
    internal fun setPlayPricesForTest(prices: Map<String, Int>) {
        playPrices = prices
    }

    /**
     * What product [base] (list price [list]) costs this time: the first-purchase discount (and,
     * for a [topUp], the members' 8 折), at Google Play's current price when it reports one.
     */
    fun charge(base: String, list: Int, topUp: Boolean = false): Int = chargeFor(base, list, topUp).second

    private fun chargeFor(base: String, list: Int, topUp: Boolean): Pair<String, Int> {
        val member = topUp && subscribed()
        val percent = com.islandsurvival.app.domain.FirstPurchase.percent(paidBefore, member)
        val id = com.islandsurvival.app.domain.PlayProducts.id(base, percent)
        return id to (playPrices[id] ?: com.islandsurvival.app.domain.FirstPurchase.price(list, paidBefore, member))
    }

    /**
     * 1.0.0: the subscription's first payment: Google Play's welcome month for anyone who never
     * subscribed (Play decides; the test build guesses from never having been a member), else
     * the monthly price.
     */
    fun membershipPrice(): Int {
        val id = com.islandsurvival.app.domain.PlayProducts.MEMBERSHIP
        playPrices[id]?.let { return it }
        // Offline or not from Play: the monthly price (Play reports the new-subscriber offer when there is one).
        return Subscription.PRICE_TWD
    }

    /** 1.0.0: the 島主月卡 renews by itself every month (until cancelled in Google Play). */
    var memberAutoRenew by mutableStateOf(uiPrefs.memberAutoRenew); private set

    private fun noteAutoRenew(on: Boolean) {
        memberAutoRenew = on
        uiPrefs.memberAutoRenew = on
    }

    /** Google Play's page to manage or cancel the subscription. */
    fun manageSubscription(context: android.content.Context, productId: String = com.islandsurvival.app.domain.PlayProducts.MEMBERSHIP) {
        val url = com.islandsurvival.app.domain.PlayProducts.manageUrl(productId, context.packageName)
        runCatching {
            context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure { message = tr("打不開 Google Play，請到 Play 商店 → 付款和訂閱 → 訂閱", "Couldn't open Google Play; go to Play Store → Payments & subscriptions → Subscriptions") }
    }

    /**
     * 1.0.0: picks up 島主月卡 renewals (and a first month whose delivery was interrupted): each new
     * Google Play order is granted once. Asks the server at most every 6 hours unless the paid time
     * is about to run out.
     */
    private fun syncSubscriptions(force: Boolean = false) {
        if (!playBilling || !cloudStore.signedIn) return
        val now = System.currentTimeMillis()
        val until = player.value?.subscriptionUntilMs ?: 0L
        val soon = until - now < 2 * 86_400_000L
        if (!force && !soon && now - uiPrefs.subscriptionSyncMs < 6 * 3_600_000L) return
        viewModelScope.launch {
            val subs = runCatching { billing.subscriptions() }.getOrNull() ?: return@launch
            uiPrefs.subscriptionSyncMs = System.currentTimeMillis()
            val member = subs.filter { it.productId == com.islandsurvival.app.domain.PlayProducts.MEMBERSHIP }
            if (member.isNotEmpty()) noteAutoRenew(member.any { it.autoRenewing })
            val got = mutableListOf<String>()
            for (s in member) {
                val fresh = repo.subscribe("${s.token}#${s.orderId}", System.currentTimeMillis(), s.expiresAtMs)
                if (!s.acknowledged || fresh) billing.finish(s.token)
                if (fresh) got += tr("島主月卡續訂：會員到 ${java.text.SimpleDateFormat("M/d", java.util.Locale.TAIWAN).format(java.util.Date(s.expiresAtMs))}", "Membership renewed until ${java.text.SimpleDateFormat("MMM d", java.util.Locale.ENGLISH).format(java.util.Date(s.expiresAtMs))}")
            }
            // 群島月卡: the server picks up renewals by itself (team-cards); here a month whose
            // delivery was interrupted is started, then acknowledged so Google doesn't refund it.
            for (s in subs.filter { it.productId == com.islandsurvival.app.domain.Teams.CARD_PRODUCT }) {
                val t = runCatching { cloud.activateTeamCard("${s.token}#${s.orderId}") }.getOrNull()
                if (t != null) setTeam(t)
                if (!s.acknowledged && t != null) billing.finish(s.token)
            }
            if (got.isNotEmpty()) {
                message = got.joinToString(tr("、", ", ")) + tr("（已送續訂道具）", " (renewal items added)")
                refresh()
                loadDaily()
            }
        }
    }

    /** The checkout's price for [p]. */
    fun priceNow(p: Purchase): Int = productFor(p).second

    /** The list price of [p], before any sale or discount (struck through when [priceNow] is lower). */
    fun priceList(p: Purchase): Int = when (p) {
        is Purchase.Pack -> p.pack.priceTwd
        is Purchase.Coins -> p.pack.priceTwd
        is Purchase.Bundled -> p.bundle.priceTwd
        Purchase.Membership -> com.islandsurvival.app.domain.Subscription.PRICE_TWD
        Purchase.PassPremium -> MonthlyPass.PREMIUM_PRICE_TWD
        is Purchase.SpecialPass -> PassSeasons.SPECIAL_PRICE_TWD
        Purchase.RaidTicket -> com.islandsurvival.app.domain.Teams.TICKET_PRICE_TWD
        Purchase.TeamCard -> com.islandsurvival.app.domain.Teams.CARD_PRICE_TWD
        is Purchase.Gift -> giftPrice(p.kind)
        is Purchase.GiftPack -> p.listTwd
    }

    /** The Play product for [p] (with the discount it gets now) and the price to pay. */
    private fun productFor(p: Purchase): Pair<String, Int> = when (p) {
        is Purchase.Pack -> chargeFor(p.pack.id, p.pack.priceTwd, true)
        is Purchase.Coins -> chargeFor(p.pack.id, p.pack.priceTwd, true)
        is Purchase.Bundled -> chargeFor(p.bundle.productId, p.bundle.priceTwd, false)
        Purchase.Membership -> com.islandsurvival.app.domain.PlayProducts.MEMBERSHIP to membershipPrice()
        Purchase.PassPremium -> chargeFor(MonthlyPass.PREMIUM_PRODUCT, MonthlyPass.PREMIUM_PRICE_TWD, false)
        is Purchase.SpecialPass -> chargeFor(PassSeasons.SPECIAL_PRODUCT, PassSeasons.SPECIAL_PRICE_TWD, false)
        Purchase.RaidTicket -> chargeFor(com.islandsurvival.app.domain.Teams.TICKET_PRODUCT, com.islandsurvival.app.domain.Teams.TICKET_PRICE_TWD, false)
        // A subscription: no first-purchase discount copies, Play's price as it is.
        Purchase.TeamCard -> com.islandsurvival.app.domain.Teams.CARD_PRODUCT.let { it to (playPrices[it] ?: com.islandsurvival.app.domain.Teams.CARD_PRICE_TWD) }
        is Purchase.Gift -> chargeFor("gift_${p.kind.wire}", giftPrice(p.kind), false)
        is Purchase.GiftPack -> chargeFor(p.packId, p.listTwd, true)
    }

    /** Gives what [p] bought (once per purchase [token]); the lines for the receipt. */
    private suspend fun grant(p: Purchase, token: String, now: Long, orderId: String? = null, paidUntilMs: Long? = null): List<String> = when (p) {
        is Purchase.Pack -> {
            val got = repo.grantDiamonds(p.pack.total, token, now)
            // 限時活動「儲值鑽石加贈」(1.0.0)
            val bonus = com.islandsurvival.app.domain.LiveOps.diamondBonus(p.pack.total,
                com.islandsurvival.app.domain.LiveOps.diamondBonusPercent(liveEvents, now))
            if (got && bonus > 0 && repo.grantDiamondBonus(bonus, token, now)) {
                listOf(tr("鑽石 ×${p.pack.total}", "Diamonds ×${p.pack.total}"), tr("活動加贈：鑽石 ×$bonus", "Event bonus: diamonds ×$bonus"))
            } else {
                listOf(tr("鑽石 ×${p.pack.total}", "Diamonds ×${p.pack.total}"))
            }
        }
        is Purchase.Coins -> {
            repo.grantCoins(p.pack.total, token, now)
            listOf(tr("金幣 ×${"%,d".format(p.pack.total)}", "Coins ×${"%,d".format(p.pack.total)}"))
        }
        is Purchase.Bundled -> {
            if (repo.grantBundle(p.bundle, token, now)) p.bundle.contents else listOf(tr("這個禮包已經買過了", "You've already bought this bundle"))
        }
        Purchase.Membership -> {
            // A Google Play subscription: one grant per order (renewals reuse the token).
            repo.subscribe(if (orderId != null) "$token#$orderId" else token, now, paidUntilMs)
            listOf(
                if (paidUntilMs != null) tr("島主月卡（每月自動續訂）", "Island membership (renews monthly)") else tr("島主月卡 30 天", "Island membership, 30 days"),
                tr("休息券 ×${Subscription.WELCOME_REST_TICKETS}", "Rest tickets ×${Subscription.WELCOME_REST_TICKETS}"),
                tr("開拓旗 ×${Subscription.WELCOME_FLAGS}", "Flags ×${Subscription.WELCOME_FLAGS}"),
            ) + Subscription.WELCOME_ITEMS.map { (item, n) -> "${item.label} ×$n" } + tr("本月豪華通行證", "This month's deluxe pass")
        }
        is Purchase.Gift -> {
            repo.recordGiftPurchase(p.kind, token, now)
            val sent = sendPaidGift(p.friend.userId, p.kind, token)
            listOf(tr("已送給 ${p.friend.name}：${p.kind.label}", "Sent to ${p.friend.name}: ${p.kind.label}")) +
                if (sent) tr("對方下次打開 App 就會收到", "They get it next time they open the app") else tr("網路不穩，還沒送達；連上後會自動再送", "Not delivered yet (no connection); it will be sent again once online")
        }
        is Purchase.GiftPack -> {
            val kind = com.islandsurvival.app.domain.GiftKind.PAID_PACK
            repo.recordGiftPurchase(kind, token, now)
            val sent = sendPaidGift(p.friend.userId, kind, token, p.packId)
            val what = com.islandsurvival.app.domain.TopUpGift.label(p.packId).orEmpty()
            listOf(tr("已送給 ${p.friend.name}：$what", "Sent to ${p.friend.name}: $what")) +
                if (sent) tr("對方下次打開 App 就會收到", "They get it next time they open the app") else tr("網路不穩，還沒送達；連上後會自動再送", "Not delivered yet (no connection); it will be sent again once online")
        }
        is Purchase.SpecialPass -> {
            if (repo.grantPassPremium(p.key, token, now)) {
                listOf(tr("${p.title}豪華版", "${p.title}: deluxe"), tr("已達到的階級可以馬上領豪華獎勵", "Tiers already reached can be claimed now"))
            } else {
                // Already deluxe (bought twice): nothing is lost, the payment goes to diamonds.
                repo.grantDiamonds(PassSeasons.SPECIAL_REFUND_DIAMONDS, token, now)
                listOf(tr("這個通行證已經是豪華版了，改送鑽石 ×${PassSeasons.SPECIAL_REFUND_DIAMONDS}", "This pass was already deluxe: diamonds ×${PassSeasons.SPECIAL_REFUND_DIAMONDS} instead"))
            }
        }
        Purchase.RaidTicket -> {
            repo.recordRaidTicket(token, now)
            listOf(tr("副本券 ×1", "Raid ticket ×1"), tr("已放進背包：在任何一個限定副本按「用副本券兌換」", "In your bag: redeem it on any limited raid"))
        }
        Purchase.TeamCard -> {
            // Started on the server (it checks the purchase); kept to try again if that fails now.
            val t = activateTeamCard(if (orderId != null) "$token#$orderId" else token)
            listOf(tr("群島月卡（每月自動續訂）", "Archipelago card (renews monthly)")) +
                if (t != null) tr("「${t.name}」的月卡到 ${java.time.Instant.ofEpochMilli(t.card?.untilMs ?: now).atZone(java.time.ZoneId.systemDefault()).toLocalDate()}，全隊都有本月豪華通行證", "“${t.name}” has it until ${java.time.Instant.ofEpochMilli(t.card?.untilMs ?: now).atZone(java.time.ZoneId.systemDefault()).toLocalDate()}; everyone gets this month's deluxe pass")
                else tr("還沒啟用（網路不穩或還不在團隊裡）；連上後會自動再試", "Not on yet (no connection, or not in a team); it will try again")
        }
        Purchase.PassPremium -> {
            // This month, or the first month after it without 豪華版 (nothing paid goes to waste).
            val month = repo.giftedPassMonth(now)
            if (repo.grantPassPremium(month, token, now)) {
                listOf(tr("${month.monthValue} 月豪華通行證", "Deluxe pass for ${month.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH)}"), tr("已達到的階級可以馬上領豪華獎勵", "Tiers already reached can be claimed now"))
            } else {
                listOf(tr("這筆付款已經發放過了", "This payment was already delivered"))
            }
        }
    }

    /** The checkout page's 確認付款: pays (simulated, or Google Play) and grants. False when it didn't go through. */
    suspend fun confirmPurchaseNow(): Boolean {
        val p = pendingPurchase ?: return false
        val (id, price) = productFor(p)
        if (p is Purchase.Gift) uiPrefs.giftIntent = "${p.friend.userId}|${p.kind.name}|${p.friend.name}"
        if (p is Purchase.GiftPack) uiPrefs.giftIntent = "${p.friend.userId}|${giftPackKey(p.packId)}|${p.friend.name}"
        if (unlimited) return freePurchase(p, id)
        return when (val r = billing.purchase(id, price)) {
            is PurchaseOutcome.Success -> {
                Sounds.play(Sfx.PURCHASE)
                checkoutResult = grant(p, r.token, System.currentTimeMillis(), r.orderId, r.expiresAtMs)
                billing.finish(r.token)
                if (p == Purchase.Membership) noteAutoRenew(true)
                if (p is Purchase.Gift || p is Purchase.GiftPack) uiPrefs.giftIntent = ""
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

    /**
     * 1.0.10 免費取得 (an admin with the switch on): no Google Play; granted as if paid. What the
     * server checks (gifts to friends, raid tickets) gets a 0-NT$ purchase there first.
     */
    private suspend fun freePurchase(p: Purchase, productId: String): Boolean {
        val token = "admin-" + java.util.UUID.randomUUID()
        val base = com.islandsurvival.app.domain.PlayProducts.parse(productId).first
        val server = p is Purchase.Gift || p is Purchase.GiftPack || p == Purchase.RaidTicket
        if (server && cloudConfigured) {
            val ok = runCatching { cloud.adminFreePurchase(base, token) }
            if (ok.isFailure) {
                message = tr("免費取得失敗：伺服器還沒有 1.0.10 的 SQL，或開關已關閉", "Free grant failed: the server lacks the 1.0.10 SQL, or the switch is off")
                uiPrefs.giftIntent = ""
                return false
            }
        }
        Sounds.play(Sfx.PURCHASE)
        val now = System.currentTimeMillis()
        checkoutResult = if (p == Purchase.TeamCard) {
            // Admins' teams already have the card while the switch is on (admin_unlimited_card.sql).
            listOf(tr("管理員免費取得：你所在的團隊都有群島月卡", "Free for admins: every team you're in has the archipelago card"))
        } else {
            listOf(tr("免費取得（管理員）", "Free (admin)")) + grant(p, token, now)
        }
        if (p is Purchase.Gift || p is Purchase.GiftPack) uiPrefs.giftIntent = ""
        loadDaily()
        return true
    }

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
                message = tr("補發之前的購買：", "Delivered earlier purchases: ") + got.joinToString(tr("、", ", "))
                loadDaily()
            }
        }
    }

    /** What a Play product id was for (a gift goes to the friend it was bought for, else to you). */
    private fun purchaseFor(productId: String): Purchase? {
        val base = com.islandsurvival.app.domain.PlayProducts.parse(productId).first
        // A top-up bought for a friend uses the same product: the gift intent says so.
        if (com.islandsurvival.app.domain.TopUpGift.known(base)) {
            val intent = uiPrefs.giftIntent.split('|')
            if (intent.size == 3 && intent[1] == giftPackKey(base)) {
                uiPrefs.giftIntent = ""
                return Purchase.GiftPack(com.islandsurvival.app.domain.Friend(intent[0], null, intent[2], null, 1, "accepted", false, false, false, null), base)
            }
        }
        com.islandsurvival.app.domain.DiamondShop.PACKS.firstOrNull { it.id == base }?.let { return Purchase.Pack(it) }
        com.islandsurvival.app.domain.CoinShop.PACKS.firstOrNull { it.id == base }?.let { return Purchase.Coins(it) }
        // The seasonal bundle paid for but not granted: this season's contents (same price for all four).
        if (base == com.islandsurvival.app.domain.BundleShop.SEASONAL_PRODUCT) {
            return Purchase.Bundled(com.islandsurvival.app.domain.BundleShop.seasonal(com.islandsurvival.app.domain.PassThemes.today()))
        }
        com.islandsurvival.app.domain.BundleShop.BUNDLES.firstOrNull { it.season == null && it.id == base }?.let { return Purchase.Bundled(it) }
        return when (base) {
            com.islandsurvival.app.domain.PlayProducts.MEMBERSHIP -> Purchase.Membership
            MonthlyPass.PREMIUM_PRODUCT -> Purchase.PassPremium
            com.islandsurvival.app.domain.Teams.TICKET_PRODUCT -> Purchase.RaidTicket
            com.islandsurvival.app.domain.Teams.CARD_PRODUCT -> Purchase.TeamCard
            // Picked up again after the app closed mid-purchase: the special pass it was for.
            PassSeasons.SPECIAL_PRODUCT -> specialPassFor(uiPrefs.specialPassIntent)?.let { Purchase.SpecialPass(it.key, it.title) }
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
            message = tr("新手任務完成！休息券、鑽石、金幣和道具都收下了", "Newbie tasks complete! Rest ticket, diamonds, coins and items collected")
        }
        loadDaily()
    }

    /**
     * 廣告禮包: members skip the ad; everyone else watches it (Google's rewarded ad in the release
     * build, a dialog standing in for it in debug builds). Then three chests to pick from.
     */
    fun watchAd() {
        if (adChestsLeft <= 0 || adChest != null) return
        when {
            subscribed() -> openAdChests()
            com.islandsurvival.app.platform.RewardedAds.real -> {
                val a = host?.get() ?: return
                com.islandsurvival.app.platform.RewardedAds.show(a, onReward = { openAdChests() }) { error ->
                    if (error != null) message = tr("廣告暫時載入不了，晚點再試", "The ad couldn’t load. Try again later")
                }
            }
            else -> showAd = true
        }
    }

    /** 設定 → 廣告隱私設定: only where Google's consent rules apply (EEA/UK). */
    val adPrivacyOptions: Boolean
        get() = host?.get()?.let { com.islandsurvival.app.platform.RewardedAds.privacyOptionsRequired(it) } ?: false

    fun openAdPrivacyOptions() {
        val a = host?.get() ?: return
        com.islandsurvival.app.platform.RewardedAds.showPrivacyOptions(a) { error ->
            if (error != null) message = tr("廣告隱私設定暫時打不開，晚點再試", "Ad privacy settings couldn’t open. Try again later")
        }
    }

    fun cancelAd() {
        showAd = false
    }

    fun finishAd() {
        showAd = false
        openAdChests()
    }

    private fun openAdChests() = viewModelScope.launch {
        val next = repo.nextAdChests(LocalDate.now(), adChestsPerDay) ?: return@launch loadDaily()
        adChest = AdChestUi(next.first, next.second)
    }

    /** Opens chest [i]; the others are shown afterwards. */
    fun pickAdChest(i: Int) = viewModelScope.launch {
        val ui = adChest ?: return@launch
        if (ui.picked != null) return@launch
        val won = repo.claimAdChest(LocalDate.now(), ui.n, i, System.currentTimeMillis(), adChestsPerDay)
        if (won == null) {
            adChest = null
        } else {
            Sounds.play(if (won.rare) Sfx.CHEST else Sfx.COIN)
            adChest = ui.copy(picked = i, won = won)
        }
        loadDaily()
    }

    fun closeAdChest() {
        if (adChest?.picked != null) adChest = null
    }

    fun claimMemberDaily() = viewModelScope.launch {
        if (repo.claimMemberDaily(LocalDate.now(), System.currentTimeMillis())) {
            Sounds.play(Sfx.CHEST)
            message = tr("會員禮包已放進背包", "Member gift added to your bag")
        }
        loadDaily()
    }

    fun now(): TimeReading = time.now()
    fun usageSettingsIntent() = usage.settingsIntent()

    fun onResume() {
        appForeground = true
        if (com.islandsurvival.app.domain.Exp.on) {
            refreshPermissions()
            onboarded = uiPrefs.onboarded
            if (ready) {
                refresh()
                refreshDaily()
                expSync()
            }
            return
        }
        startRoomLoop()
        if (ready) syncSubscriptions()
        if (ready && uiPrefs.inTeam) refreshTeam()
        Reminders.dismissHunger(getApplication())
        refreshPermissions()
        onboarded = uiPrefs.onboarded
        if (ready) {
            refresh()
            refreshDaily()
            viewModelScope.launch { applyHunger() }
            checkWheel()
            refreshWeather()
            checkWeatherAsk()
        }
        checkAppUpdate()
        collectFromFriends()
        checkSocialNews()
        checkUploadConflict()
        checkAdminSave(force = true)
        checkForeignIsland()
    }

    fun refreshPermissions() {
        hasUsageAccess = usage.hasAccess()
        canNotify = FocusNotifications.canNotify(getApplication())
        blockerPlan = BlockerSetup.plan(getApplication())
        blockerEnabled = blockerPlan.ready
        val neededAlarms = sleepNeedsAlarms
        sleepNeedsAlarms = com.islandsurvival.app.platform.BedtimeAlarm.needsExactPermission(getApplication())
        if (!sleepNeedsAlarms) {
            sleepAlarmAsk = false
            // Back from the system page with it allowed.
            if (neededAlarms && sleepAlarmSent) message = tr("已允許：白天不會再顯示睡眠模式的待命通知", "Allowed: the sleep-mode standby notification won’t show during the day")
            sleepAlarmSent = false
        } else if (sleepStore.enabled && blockerEnabled && !uiPrefs.sleepAlarmAsked) {
            // Updated from before 0.80.11 with sleep mode on: ask once.
            sleepAlarmAsk = true
        }
        // A permission granted mid-session (or with sleep mode on) switches the guard on right away.
        FocusGuard.sync(getApplication())
    }

    fun openBlockerStep(step: BlockerStep) = BlockerSetup.open(getApplication(), step)

    fun updateMusic(v: Boolean) {
        uiPrefs.music = v
        musicOn = v
        com.islandsurvival.app.platform.Music.refresh()
    }

    fun updateSound(v: Boolean) {
        uiPrefs.sound = v
        soundOn = v
        if (v) Sounds.play(Sfx.COIN)
    }

    /** First-launch permission setup finished (or skipped). */
    fun finishOnboarding() {
        uiPrefs.crashUpload = crashUpload // the answer just given (written even when it is "no")
        uiPrefs.onboarded = true
        onboarded = true
        refreshPermissions()
        if (com.islandsurvival.app.domain.Exp.on) return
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

    /** 語言: follow the phone, or always 繁體中文 / English. Takes effect at once. */
    var language by mutableStateOf(com.islandsurvival.app.domain.LanguageChoice.from(uiPrefs.language)); private set

    fun updateLanguage(choice: com.islandsurvival.app.domain.LanguageChoice) {
        uiPrefs.language = choice.wire
        language = choice
        val app = getApplication<Application>()
        com.islandsurvival.app.IslandApp.applyLanguage(app)
        // Text drawn outside the app follows too: notification channel names, the widgets.
        FocusNotifications.createChannel(app)
        Reminders.createChannel(app)
        IslandWidget.updateAll(app)
    }

    /** Tests: set the island's level directly (0.85.2: no longer a tool in the app). */
    @androidx.annotation.VisibleForTesting
    internal fun setLevelForTest(level: Int) = viewModelScope.launch {
        val target = level.coerceIn(1, Progression.MAX_LEVEL)
        val from = player.value?.let { Progression.levelFor(it.xp) }
        repo.setLevel(level)
        if (from != null && target > from) {
            // Same celebration as a real level-up, without gifts (the test tool doesn't pay them).
            levelUp = LevelUpUi.of(Progression.xpForLevel(from), Progression.xpForLevel(target), withGifts = false)
            Sounds.play(Sfx.LEVEL_UP)
            queueStories(com.islandsurvival.app.domain.StoryChapter.reached(from, target))
        } else {
            message = tr("等級設為 Lv$target", "Level set to Lv$target")
        }
        loadDaily()
    }

    /**
     * Tests: a focus session of [minutes] that finished just now, settled like a real one
     * (XP, coins, HP, quests, the pass, stall bars) without looking for sealed-app use.
     */
    @androidx.annotation.VisibleForTesting
    internal fun skipFocusForTest(minutes: Int) = viewModelScope.launch {
        if (!devTools) return@launch
        sessionLock.withLock {
            if (repo.activeSession() != null) {
                message = tr("專注進行中，先結束才能跳過", "Focus in progress; end it before skipping")
                return@withLock
            }
            val now = time.now()
            val span = minutes.coerceIn(1, com.islandsurvival.app.domain.FocusRules.MAX_MINUTES) * 60_000L
            val started = FocusEngine.start(minutes.coerceIn(1, com.islandsurvival.app.domain.FocusRules.MAX_MINUTES), TimeReading(now.wallMs - span, now.elapsedMs - span, now.bootCount))
            val id = repo.insertSession(started, focusLabel)
            val done = FocusEngine.normalize(started.copy(id = id), now)
            repo.saveSession(done)
            settleLocked(done, showResult = true, checkUsage = false)
        }
    }

    // ---- Google Play in-app updates and the forced-update policy ----------------------

    /** Installed from Google Play (updates come only from Play; there is no other updater). */
    var fromPlay: Boolean = com.islandsurvival.app.platform.InstallSource.fromPlay(app); private set
    private val policyStore = com.islandsurvival.app.platform.UpdatePolicyStore(app)
    private var play: com.islandsurvival.app.platform.PlayUpdates? = null
    private var playListener: com.google.android.play.core.install.InstallStateUpdatedListener? = null
    /** The Play update last seen, to open its flow. */
    private var pendingPlay: com.islandsurvival.app.platform.PlayUpdate? = null

    /** This build must update first (the server's minimum, or a high-priority Play release). */
    val requiredUpdate: com.islandsurvival.app.domain.UpdatePolicy? get() = playRequired
    /** Required by the server's minimum or by Google Play (A.B changed, or a high priority). */
    private var playRequired by mutableStateOf<com.islandsurvival.app.domain.UpdatePolicy?>(null)
    /** A Play update flow to open: true = immediate (full screen), false = flexible. Cleared when opened. */
    var playFlow by mutableStateOf<Boolean?>(null); private set
    /** A flexible update was downloaded and waits for a restart. */
    var playUpdateDownloaded by mutableStateOf(false); private set
    /** The newer version Google Play offers (0 = none known), for 設定 → 關於. */
    var playAvailable by androidx.compose.runtime.mutableIntStateOf(0); private set
    var playChecking by mutableStateOf(false); private set

    private fun startPlayUpdates() {
        if (!fromPlay || play != null) return
        usePlayUpdates(com.islandsurvival.app.platform.PlayUpdates(getApplication<Application>()))
    }

    private fun usePlayUpdates(p: com.islandsurvival.app.platform.PlayUpdates) {
        play = p
        playListener = p.onDownloaded { playUpdateDownloaded = true }
    }

    /** Tests: where the update policy comes from instead of Supabase (e.g. a phone that is offline). */
    @androidx.annotation.VisibleForTesting
    internal var policySourceForTest: (suspend () -> com.islandsurvival.app.domain.UpdatePolicy)? = null

    /** Tests: use a fake Google Play ([com.google.android.play.core.appupdate.testing.FakeAppUpdateManager]). */
    @androidx.annotation.VisibleForTesting
    internal fun usePlayUpdatesForTest(p: com.islandsurvival.app.platform.PlayUpdates) {
        fromPlay = true
        usePlayUpdates(p)
    }

    /**
     * Reads the server's policy (the last one when offline) and what Google Play offers, then
     * blocks for a required update, or starts a background download of an optional one.
     */
    fun checkAppUpdate(manual: Boolean = false) = viewModelScope.launch {
        startPlayUpdates()
        if (manual) playChecking = true
        try {
            val policy = if (cloudConfigured) {
                runCatching { (policySourceForTest ?: { cloud.updatePolicy() })() }.getOrNull()?.also { policyStore.policy = it } ?: policyStore.policy
            } else {
                policyStore.policy
            }
            val info = play?.check()
            pendingPlay = info
            if (info?.downloaded == true) playUpdateDownloaded = true
            val offered = info?.takeIf { it.available || it.immediateInProgress }
            playAvailable = offered?.versionCode ?: 0
            val current = com.islandsurvival.app.BuildConfig.VERSION_CODE
            when (com.islandsurvival.app.domain.AppUpdateRules.need(current, policy, offered?.versionCode)) {
                com.islandsurvival.app.domain.UpdateNeed.REQUIRED -> {
                    // Only the admins' minimum (管理後台 → App 設定) makes it required (0.85.3).
                    playRequired = policy
                    if (offered != null && offered.immediateAllowed) playFlow = true
                }
                com.islandsurvival.app.domain.UpdateNeed.OPTIONAL -> {
                    playRequired = null
                    // A newer version above the minimum: no prompt; 檢查更新 still offers it.
                    if (manual && offered != null && offered.flexibleAllowed && !playUpdateDownloaded) playFlow = false
                }
                com.islandsurvival.app.domain.UpdateNeed.NONE -> {
                    playRequired = null
                    // An immediate update left half way (the app was closed) carries on.
                    if (info?.immediateInProgress == true) playFlow = true
                    if (manual) message = if (fromPlay) tr("已經是最新版本", "You’re on the latest version") else tr("不是從 Google Play 安裝的版本，請到 Google Play 下載正式版", "This copy wasn’t installed from Google Play. Get the official version from Google Play.")
                }
            }
        } finally {
            playChecking = false
        }
    }

    /** Opens the Play flow [playFlow] asks for. */
    fun launchPlayFlow(launcher: androidx.activity.result.ActivityResultLauncher<androidx.activity.result.IntentSenderRequest>) {
        val immediate = playFlow ?: return
        playFlow = null
        val info = pendingPlay ?: return
        play?.start(info, immediate, launcher)
    }

    /** Google Play's flow closed; cancelling a required update leaves the app blocked (the screen offers to try again). */
    fun onPlayFlowResult(@Suppress("UNUSED_PARAMETER") ok: Boolean) {
        if (requiredUpdate != null) message = tr("要更新後才能繼續使用", "Update to keep playing")
    }

    /** The required-update screen's button: Play's update again, or the store page. */
    fun updateNow() {
        val info = pendingPlay
        if (play != null && info != null && (info.available || info.immediateInProgress) && info.immediateAllowed) {
            playFlow = true
        } else {
            com.islandsurvival.app.platform.InstallSource.openStorePage(getApplication())
        }
    }

    /** Installs the downloaded update (the app restarts). */
    fun restartForUpdate() {
        play?.complete()
    }

    override fun onCleared() {
        playListener?.let { play?.unregister(it) }
        super.onCleared()
    }

    /** HP just fell to 0: the Game Over screen ([com.islandsurvival.app.domain.GameOverRules]). */
    var gameOver by mutableStateOf<com.islandsurvival.app.domain.GameOver?>(null); private set

    // ---- 度假模式 (domain/Vacation.kt) -------------------------------------------------------

    /** The 開始度假 confirmation is showing. */
    var vacationAsk by mutableStateOf(false)

    /** Turns 度假模式 on: hunger stops and the app shows only the vacation page. */
    fun startVacation() = viewModelScope.launch {
        vacationAsk = false
        if (active != null) {
            message = tr("專注進行中，結束後才能開始度假", "Finish the focus session before going on vacation")
            return@launch
        }
        val now = System.currentTimeMillis()
        if (!repo.startVacation(now)) {
            message = tr("專注進行中，結束後才能開始度假", "Finish the focus session before going on vacation")
            return@launch
        }
        uiPrefs.vacationSinceMs = now
        repo.takeGameOver()?.let { gameOver = it; Sounds.play(Sfx.GAME_OVER) }
        exitBuildMode()
        route = Route.Tabs
        tab = Tab.ISLAND
        Reminders.rescheduleHunger(getApplication())
        saveAndUpload()
    }

    /** Back from vacation: hunger carries on from now. */
    fun endVacation() = viewModelScope.launch {
        repo.endVacation(System.currentTimeMillis())
        uiPrefs.vacationSinceMs = 0L
        message = tr("歡迎回來！島嶼又開始需要你的專注了", "Welcome back! Your island needs your focus again")
        Sounds.play(Sfx.EXPAND)
        refresh()
        Reminders.rescheduleHunger(getApplication())
        saveAndUpload()
    }

    /** When this vacation started on this phone (0 = unknown, e.g. it came from another phone). */
    val vacationSinceMs: Long get() = uiPrefs.vacationSinceMs

    fun dismissGameOver() {
        gameOver = null
    }

    /** Tests: show the Game Over screen without starving the island. */
    @androidx.annotation.VisibleForTesting
    internal fun showGameOverForTest(g: com.islandsurvival.app.domain.GameOver) {
        gameOver = g
    }

    /** The level-up celebration on screen, if any (set when a settlement reaches a new level). */
    var levelUp by mutableStateOf<LevelUpUi?>(null)

    fun dismissLevelUp() {
        levelUp = null
    }

    /** Replaces the island with a cloud save's JSON. False when it couldn't. */
    private suspend fun applySave(json: String): Boolean {
        val app = getApplication<Application>()
        var imported = false
        sessionLock.withLock {
            if (repo.activeSession() != null) {
                message = tr("專注進行中，結束後再換存檔", "Focus in progress; switch saves after it ends")
                return@withLock
            }
            when (val result = withContext(Dispatchers.IO) { Backup.import(GameDatabase.get(app), app, json) }) {
                is Backup.ImportResult.Failed -> message = result.reason
                Backup.ImportResult.Ok -> {
                    reloadPrefs()
                    exitBuildMode()
                    cameraHome()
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

    /** 先不登入: play on this phone only, and don't ask again (sign in from 設定 any time). */
    fun skipLogin() {
        cloudStore.playsOffline = true
        showLogin = false
        afterLogin()
    }

    /** Signed in (or skipped): a brand-new island now gets the opening story, then the permissions. */
    private fun afterLogin() = viewModelScope.launch {
        val p = repo.currentPlayer()
        val fresh = p == null || p.xp == 0
        // First launch, or the new island signing out just made (先不登入, or an account with no island yet).
        val newIsland = !uiPrefs.onboarded || islandFromSignOut
        islandFromSignOut = false
        if (newIsland && fresh && com.islandsurvival.app.domain.StoryChapter.INTRO.name !in uiPrefs.storySeen && story == null) {
            story = com.islandsurvival.app.domain.StoryChapter.INTRO
        }
    }

    /** Signing out just cleared the phone: the next island here is new and opens with the story. */
    private var islandFromSignOut = false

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

    private fun friendError(e: Throwable): String {
        val code = (e as? com.islandsurvival.app.platform.CloudException)?.code ?: (e.message ?: "error")
        return com.islandsurvival.app.domain.BoardRules.error(code) ?: com.islandsurvival.app.domain.FriendErrors.message(code)
    }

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
                // 0.85.4: a sign-in the server ended is signed out here now: show it.
                if (cloudSignedIn != cloudStore.signedIn) refreshCloudState()
            }
        }
    }

    fun loadFriends() {
        if (!cloudConfigured || !cloudStore.signedIn) return
        friendTask { friends = cloud.listFriends() }
        loadBonds()
        loadBuildPermissions()
        syncCofocus(upload = false)
    }

    // ---- 一起專注 (競賽版 0.81.7; server side: docs/supabase/cofocus.sql) ---------------------

    /** Minutes focused together today, by friend id (only the ones that counted). */
    var cofocusToday by mutableStateOf<Map<String, Int>>(emptyMap()); private set
    /** Co-focus rewards just paid, shown one card at a time. */
    var cofocusNews by mutableStateOf<List<com.islandsurvival.app.domain.CoFocusNews>>(emptyList()); private set
    private var cofocusBusy = false

    /**
     * Uploads the recent completed sessions ([upload]), then asks which overlapped with a
     * friend's and takes the rewards not taken yet. Quiet when the server has no cofocus.sql.
     */
    fun syncCofocus(upload: Boolean = true) {
        if (!cloudConfigured || !cloudStore.signedIn || cofocusBusy) return
        cofocusBusy = true
        viewModelScope.launch {
            try {
                if (upload) {
                    val list = com.islandsurvival.app.domain.CoFocusRules.uploads(repo.sessionRecords.first(), System.currentTimeMillis())
                    if (list.isNotEmpty()) runCatching { cloud.shareFocusSessions(list) }
                    if (role == com.islandsurvival.app.domain.Role.ADMIN) {
                        val tags = com.islandsurvival.app.domain.CoFocusRules.tagUploads(repo.sessionRecords.first(), System.currentTimeMillis())
                        if (tags.isNotEmpty()) runCatching { cloud.tagFocusSessions(tags) }
                    }
                }
                val found = runCatching { cloud.myCofocus() }.getOrNull() ?: return@launch
                applyCofocus(found) { c -> runCatching { cloud.claimCofocus(c.friendId, c.day) }.getOrDefault(0) }
            } finally {
                cofocusBusy = false
            }
        }
    }

    /** What the server found: today's minutes per friend, and the rewards still to take ([claim] asks the server). */
    private suspend fun applyCofocus(found: List<com.islandsurvival.app.domain.CoFocus>, claim: suspend (com.islandsurvival.app.domain.CoFocus) -> Int) {
        val today = LocalDate.now(java.time.ZoneId.of("Asia/Taipei"))
        cofocusToday = found.filter { it.day == today }.groupBy { it.friendId }.mapValues { (_, v) -> v.maxOf { it.minutes } }
        val news = mutableListOf<com.islandsurvival.app.domain.CoFocusNews>()
        for (c in found.filter { !it.claimed }) {
            val minutes = claim(c)
            if (minutes <= 0) continue
            val r = repo.grantCofocus(c.friendId, c.day, System.currentTimeMillis()) ?: continue
            val name = friends.firstOrNull { it.userId == c.friendId }?.name ?: tr("好友", "A friend")
            news += com.islandsurvival.app.domain.CoFocusNews(name, c.friendId, minutes, r, com.islandsurvival.app.domain.CoFocusRules.BOND)
        }
        news.forEach { n ->
            note(com.islandsurvival.app.domain.InboxKind.FRIENDS, tr("和 ${n.friendName} 一起專注了 ${n.minutes} 分鐘", "Focused with ${n.friendName} for ${n.minutes} min"),
                tr("獲得 ${n.reward.label()}，友誼 +${n.bond}", "Got ${n.reward.label()}, friendship +${n.bond}"))
        }
        if (news.isNotEmpty()) {
            cofocusNews = cofocusNews + news
            Sounds.play(Sfx.CHEST)
            refresh()
            loadBonds()
        }
    }

    /** Tests: as if the server found [found] and let every reward be taken. */
    @androidx.annotation.VisibleForTesting
    internal fun cofocusForTest(found: List<com.islandsurvival.app.domain.CoFocus>) = viewModelScope.launch {
        applyCofocus(found) { it.minutes }
    }

    fun dismissCofocusNews() {
        cofocusNews = cofocusNews.drop(1)
    }

    // ---- 友誼等級 (競賽版 0.80.10; server side: docs/supabase/bonds.sql) ------------------

    /** Each friend's 友誼值, by user id. Empty until loaded, or when the server hasn't bonds.sql. */
    var bonds by mutableStateOf<Map<String, com.islandsurvival.app.domain.Bond>>(emptyMap()); private set

    /**
     * The player's closest friendship level (0 with no friends): 友誼加成 comes from it. Kept on
     * the phone, so it still counts offline; gone with the friendship.
     */
    val bestBondLevel: Int
        get() = if (bondsReady) {
            (bonds.filterKeys { id -> friends.any { it.userId == id && it.accepted } }.values.maxOfOrNull { it.level } ?: 0).also {
                if (it != uiPrefs.bestBondLevel) uiPrefs.bestBondLevel = it
            }
        } else {
            uiPrefs.bestBondLevel
        }

    val bondBuff: com.islandsurvival.app.domain.BondBuff get() = com.islandsurvival.app.domain.BondRules.buff(bestBondLevel)
    /**
     * 0.85.14: the friend whose friendship gives the 友誼加成 in effect (bonuses don't stack, so
     * it is the highest level; on a tie, the first in the list). Null when no friendship gives one.
     */
    val bondBuffFriend: com.islandsurvival.app.domain.Friend?
        get() = if (!bondsReady) null else friends
            .filter { it.accepted && com.islandsurvival.app.domain.BondRules.buff(bonds[it.userId]?.level ?: 0).none.not() }
            .maxByOrNull { bonds[it.userId]?.level ?: 0 }
    /** The server has 友誼等級 (bonds.sql ran); the friends page shows it only then. */
    var bondsReady by mutableStateOf(false); private set
    var bondInfoOpen by mutableStateOf(false)
    private var claimingBond = false

    fun loadBonds() {
        if (!cloudConfigured || !cloudStore.signedIn) return
        viewModelScope.launch {
            runCatching { cloud.myBonds() }
                .onSuccess { list ->
                    bonds = list.associateBy { it.friendId }
                    bondsReady = true
                    // Friendship gifts reached are paid at once, not left waiting on the Friends page.
                    claimWaitingBonds()
                }
            // A server without bonds.sql: nothing shows, the rest of the friends page works.
        }
    }

    /** Looked at a friend's island: the server gives 友誼值 the first time a day. */
    private fun noteBondVisit(friendId: String) {
        if (!cloudConfigured || !cloudStore.signedIn) return
        viewModelScope.launch {
            val got = runCatching { cloud.bondVisit(friendId) }.getOrDefault(0)
            if (got > 0) loadBonds()
        }
    }

    /**
     * Takes every friendship-level gift waiting (0.82.3: on opening the app, not on the Friends
     * page): each is paid once by the server and once by this island, and noted in the 信箱.
     */
    private suspend fun claimWaitingBonds() {
        if (claimingBond || bonds.values.none { it.unclaimed.isNotEmpty() }) return
        claimingBond = true
        try {
            val now = System.currentTimeMillis()
            val got = mutableListOf<String>()
            bonds.values.filter { it.unclaimed.isNotEmpty() }.forEach { bond ->
                val name = friends.firstOrNull { it.userId == bond.friendId }?.name ?: tr("朋友", "a friend")
                var taken = bond.claimed
                bond.unclaimed.forEach { level ->
                    // Offline or refused: left for next time.
                    val fresh = runCatching { cloud.claimBondReward(bond.friendId, level) }.getOrNull() ?: return@forEach
                    taken = taken + level
                    if (fresh && repo.grantBondReward(bond.friendId, level, now)) {
                        val line = tr("和 $name 的友誼到 Lv$level：", "Friendship with $name at Lv$level: ") +
                            com.islandsurvival.app.domain.BondRules.reward(level).lines().joinToString(tr("、", ", "))
                        got += line
                        note(com.islandsurvival.app.domain.InboxKind.FRIENDS, tr("友誼禮 Lv$level", "Friendship gift Lv$level"), line)
                    }
                }
                bonds = bonds + (bond.friendId to bond.copy(claimed = taken))
            }
            if (got.isNotEmpty()) {
                Sounds.play(Sfx.CHEST)
                message = got.joinToString("\n")
                loadDaily()
            }
        } finally {
            claimingBond = false
        }
    }

    /** Takes the lowest waiting level gift from the friendship with [f]. */
    fun claimBond(f: com.islandsurvival.app.domain.Friend) {
        val bond = bonds[f.userId] ?: return
        val level = bond.unclaimed.firstOrNull() ?: return
        if (claimingBond) return
        claimingBond = true
        viewModelScope.launch {
            try {
                val now = System.currentTimeMillis()
                val fresh = runCatching { cloud.claimBondReward(f.userId, level) }
                fresh.exceptionOrNull()?.let {
                    message = friendError(it)
                    return@launch
                }
                // The server pays each level once per friend; this island also pays it once.
                val paid = fresh.getOrDefault(false) && repo.grantBondReward(f.userId, level, now)
                Sounds.play(if (paid) Sfx.CHEST else Sfx.TAP)
                val r = com.islandsurvival.app.domain.BondRules.reward(level)
                message = if (paid) {
                    tr("和 ${f.name} 的友誼到 Lv$level：", "Friendship with ${f.name} at Lv$level: ") + r.lines().joinToString(tr("、", ", "))
                } else {
                    tr("這份友誼禮已經領過了", "You’ve already taken this friendship gift")
                }
                bonds = bonds + (f.userId to bond.copy(claimed = bond.claimed + level))
                loadDaily()
            } finally {
                claimingBond = false
            }
        }
    }

    /** Buildings a day the player can place on neighbour [n]'s island (more as the friendship grows). */
    fun helpLimit(n: com.islandsurvival.app.domain.Neighbor?): Int = when (n) {
        is com.islandsurvival.app.domain.Neighbor.BestFriend ->
            com.islandsurvival.app.domain.BondRules.helpPerDay(bonds[n.friend.userId]?.level ?: 1)
        else -> com.islandsurvival.app.domain.BestFriendRules.HELP_PER_DAY
    }.let { if (unlimited) com.islandsurvival.app.domain.AdminRules.NO_LIMIT else it }

    /** Tests: friendship levels given directly (no server). */
    @androidx.annotation.VisibleForTesting
    internal fun bondsForTest(list: List<com.islandsurvival.app.domain.Bond>, friendList: List<com.islandsurvival.app.domain.Friend>) {
        cloudSignedIn = true
        friends = friendList
        bonds = list.associateBy { it.friendId }
        bondsReady = true
    }

    fun addFriend(username: String) {
        val name = username.trim()
        if (name.isEmpty()) return
        friendTask {
            message = when (cloud.sendFriendRequest(name)) {
                "accepted" -> tr("你們成為好友了", "You’re now friends")
                "already" -> tr("已經是好友，或邀請還在等對方回覆", "Already friends, or your request is still waiting for a reply")
                else -> tr("已送出好友邀請，等對方接受", "Friend request sent; waiting for them to accept")
            }
            friends = cloud.listFriends()
        }
    }

    fun answerFriend(f: com.islandsurvival.app.domain.Friend, accept: Boolean) = friendTask {
        cloud.respondFriendRequest(f.userId, accept)
        message = if (accept) tr("你和 ${f.name} 成為好友了", "You and ${f.name} are now friends") else tr("已拒絕邀請", "Request declined")
        friends = cloud.listFriends()
    }

    fun removeFriend(f: com.islandsurvival.app.domain.Friend) = friendTask {
        cloud.removeFriend(f.userId)
        message = if (f.accepted) tr("已解除好友", "Friend removed") else tr("已取消邀請", "Request cancelled")
        friends = cloud.listFriends()
    }

    // ---- Reports and blocks (Play's user-generated content policy; docs/supabase/moderation.sql) ----

    /** Players this account blocked: no friend requests either way, hidden from the leaderboard. */
    var blocked by mutableStateOf<List<com.islandsurvival.app.domain.BlockedPlayer>>(emptyList()); private set
    val blockedNames: Set<String> get() = blocked.mapTo(HashSet()) { it.username }

    fun loadBlocked() {
        if (!cloudConfigured || !cloudStore.signedIn) return
        viewModelScope.launch {
            // An older server without moderation.sql simply has no blocks.
            runCatching { cloud.blockedPlayers() }.onSuccess { blocked = it }
        }
    }

    fun reportPlayer(username: String, reason: com.islandsurvival.app.domain.ReportReason) = friendTask {
        cloud.reportPlayer(username, reason)
        message = tr("已送出檢舉，管理員會盡快處理", "Report sent; an admin will look at it soon")
    }

    fun blockPlayer(username: String, name: String) = friendTask {
        cloud.blockPlayer(username)
        message = tr("已封鎖 $name", "Blocked $name")
        blocked = cloud.blockedPlayers()
        friends = cloud.listFriends()
    }

    fun unblockPlayer(p: com.islandsurvival.app.domain.BlockedPlayer) = friendTask {
        cloud.unblockPlayer(p.username)
        message = tr("已解除封鎖 ${p.name}", "Unblocked ${p.name}")
        blocked = cloud.blockedPlayers()
    }

    /** Tests: the blocked list as if read from the server. */
    @androidx.annotation.VisibleForTesting
    internal fun setBlockedForTest(list: List<com.islandsurvival.app.domain.BlockedPlayer>) { blocked = list }

    // ---- Leaderboard and friends' focus records (0.53.0; server side: docs/supabase/social.sql) ----

    var leaderBy by mutableStateOf(com.islandsurvival.app.domain.LeaderBy.LEVEL); private set
    /** The board as last read (null while loading). */
    var leaderRows by mutableStateOf<List<com.islandsurvival.app.domain.LeaderRow>?>(null); private set
    var leaderError by mutableStateOf<String?>(null); private set

    fun openLeaderboard() {
        route = Route.Leaderboard
        loadLeaderboard(leaderBy)
        loadBlocked()
    }

    fun loadLeaderboard(by: com.islandsurvival.app.domain.LeaderBy) {
        leaderBy = by
        leaderRows = null
        leaderError = null
        if (!cloudConfigured || !cloudStore.signedIn) {
            leaderError = tr("登入後就能看排行榜", "Sign in to see the leaderboard")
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
    internal fun openLeaderboardForTest(rows: List<com.islandsurvival.app.domain.LeaderRow>, by: com.islandsurvival.app.domain.LeaderBy = leaderBy) {
        leaderBy = by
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
        syncCofocus()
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
            freeGiftLeft = unlimited || runCatching { cloud.freeGiftLeft() }.getOrDefault(true)
            retryPendingGifts()
        }
        refreshPrices()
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
                    ?: run { message = tr("背包裡的道具不到 ${com.islandsurvival.app.domain.GiftRules.PACK_SIZE} 樣", "Fewer than ${com.islandsurvival.app.domain.GiftRules.PACK_SIZE} items in your bag"); return@friendTask }
                com.islandsurvival.app.domain.FriendGift(0, "", kind, items.sumOf { it.second }, items)
            }
            com.islandsurvival.app.domain.GiftKind.COINS, com.islandsurvival.app.domain.GiftKind.DIAMONDS ->
                com.islandsurvival.app.domain.FriendGift(0, "", kind, amount)
            else -> return@friendTask
        }
        if (!repo.takeForGift(g, now)) {
            message = tr("${kind.label}不夠", "Not enough ${kind.label}")
            return@friendTask
        }
        try {
            cloud.sendGift(f.userId, g)
        } catch (e: Exception) {
            repo.refundGift(g, now)
            if (friendError(e) == com.islandsurvival.app.domain.FriendErrors.message("gift_limit")) freeGiftLeft = false
            throw e
        }
        freeGiftLeft = unlimited // 1.0.10 免費取得: no daily limit
        giftSent = g.lines()
        Sounds.play(Sfx.COIN)
        message = tr("已送給 ${f.name}", "Sent to ${f.name}")
    }

    /** A membership or pass for [f]: paid on the checkout page, then sent. */
    fun buyGift(f: com.islandsurvival.app.domain.Friend, kind: com.islandsurvival.app.domain.GiftKind) {
        if (kind.paid && kind != com.islandsurvival.app.domain.GiftKind.PAID_PACK) requestPurchase(Purchase.Gift(f, kind))
    }

    /** 儲值禮物 (1.0.0): diamond or coin top-up [packId] for [f], paid on the checkout page, then sent. */
    fun buyGiftPack(f: com.islandsurvival.app.domain.Friend, packId: String) {
        if (com.islandsurvival.app.domain.TopUpGift.known(packId)) requestPurchase(Purchase.GiftPack(f, packId))
    }

    /** The kind field of a pending 儲值禮物 ("PAID_PACK:diamonds_80"). */
    private fun giftPackKey(packId: String) = "${com.islandsurvival.app.domain.GiftKind.PAID_PACK.name}:$packId"

    /** Sends a paid gift; kept to send again when the server can't be reached. */
    private suspend fun sendPaidGift(to: String, kind: com.islandsurvival.app.domain.GiftKind, token: String, packId: String? = null): Boolean {
        val entry = "$to|${if (packId != null) giftPackKey(packId) else kind.name}|$token"
        uiPrefs.pendingGifts = uiPrefs.pendingGifts + entry
        return trySendPending(entry)
    }

    private suspend fun trySendPending(entry: String): Boolean {
        val (to, kindName, token) = entry.split('|', limit = 3).takeIf { it.size == 3 } ?: run {
            uiPrefs.pendingGifts = uiPrefs.pendingGifts - entry
            return false
        }
        val kind = runCatching { com.islandsurvival.app.domain.GiftKind.valueOf(kindName.substringBefore(':')) }.getOrNull()
        val packId = kindName.substringAfter(':', "").ifEmpty { null }
        val done = kind == null || runCatching {
            cloud.sendGift(to, com.islandsurvival.app.domain.FriendGift(0, "", kind, 1, packId = packId), token)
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
                .onSuccess {
                    visitIsland = it
                    noteBondVisit(f.userId)
                }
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

    // ---- 摯友 and neighbours (競賽版 0.80.0) ---------------------------------------------

    /** 摯友 ties and requests, both ways (empty when signed out or the server lacks neighbors.sql). */
    var bestLinks by mutableStateOf<List<com.islandsurvival.app.domain.BestFriendLink>>(emptyList()); private set

    /** The islands one swipe from the player's: their 摯友, or the NPC 阿潮 when they have none. */
    val neighbors: List<com.islandsurvival.app.domain.Neighbor>
        get() = com.islandsurvival.app.domain.BestFriendRules.neighbors(friends, bestLinks)

    fun bestLink(f: com.islandsurvival.app.domain.Friend): com.islandsurvival.app.domain.BestFriendLink? = bestLinks.firstOrNull { it.userId == f.userId }

    /** Friends, quietly (no error toast): whose islands can be visited (0.81.8: every friend's). */
    fun loadNeighbors() {
        if (!cloudConfigured || !cloudStore.signedIn) return
        viewModelScope.launch {
            runCatching { cloud.listFriends() }.onSuccess { friends = it }
        }
        loadBonds()
        loadBuildPermissions()
    }

    // ---- 0.81.9: helping build needs the owner's yes (docs/supabase/build_requests.sql) -------

    /** Asks and permissions to help build, both ways. */
    var buildPermissions by mutableStateOf<List<com.islandsurvival.app.domain.BuildPermission>>(emptyList()); private set

    fun loadBuildPermissions() {
        if (!cloudConfigured || !cloudStore.signedIn) return
        viewModelScope.launch {
            runCatching { cloud.myBuildPermissions() }.onSuccess { buildPermissions = it }
        }
    }

    private fun perm(friendId: String, mine: Boolean) = buildPermissions.firstOrNull { it.friendId == friendId && it.mine == mine }

    /** The player may help build on [friendId]'s island. */
    fun canHelpBuild(friendId: String): Boolean = perm(friendId, mine = false)?.accepted == true

    /** The player asked [friendId] and is waiting for a yes. */
    fun askedToBuild(friendId: String): Boolean = perm(friendId, mine = false)?.accepted == false

    /** [friendId] asks to help build on the player's island. */
    fun friendAsksToBuild(friendId: String): Boolean = perm(friendId, mine = true)?.accepted == false

    /** [friendId] may help build on the player's island. */
    fun friendMayBuild(friendId: String): Boolean = perm(friendId, mine = true)?.accepted == true

    /** 申請幫忙蓋 on a friend's island. */
    fun askToBuild(f: com.islandsurvival.app.domain.Friend) = friendTask {
        val st = cloud.requestBuild(f.userId)
        buildPermissions = buildPermissions.filterNot { it.friendId == f.userId && !it.mine } +
            com.islandsurvival.app.domain.BuildPermission(f.userId, mine = false, accepted = st == "accepted")
        message = if (st == "accepted") tr("${f.name} 已經同意了，可以幫忙蓋", "${f.name} already agreed: go ahead")
        else tr("已經向 ${f.name} 申請，對方同意後就能幫忙蓋", "Asked ${f.name}; you can build once they agree")
    }

    /** The owner says yes (or lets [f] in without being asked). */
    fun allowBuild(f: com.islandsurvival.app.domain.Friend) = friendTask {
        cloud.allowBuild(f.userId)
        buildPermissions = buildPermissions.filterNot { it.friendId == f.userId && it.mine } +
            com.islandsurvival.app.domain.BuildPermission(f.userId, mine = true, accepted = true)
        message = tr("${f.name} 現在可以幫你蓋建築了", "${f.name} can now help build on your island")
    }

    /** Declines, takes back, withdraws or gives up — whatever is between the player and [f]. */
    fun revokeBuild(f: com.islandsurvival.app.domain.Friend) = friendTask {
        cloud.revokeBuild(f.userId)
        buildPermissions = buildPermissions.filterNot { it.friendId == f.userId }
    }

    /** Tests: asks and permissions as if read from the server. */
    @androidx.annotation.VisibleForTesting
    internal fun buildPermissionsForTest(list: List<com.islandsurvival.app.domain.BuildPermission>) { buildPermissions = list }

    private fun neighborError(e: Throwable): String = friendError(e)

    /** Asks [f] to be 摯友, or accepts their request. */
    fun requestBestFriend(f: com.islandsurvival.app.domain.Friend) = friendTask {
        val r = cloud.requestBestFriend(f.userId)
        bestLinks = cloud.listBestFriends()
        Sounds.play(Sfx.COIN)
        message = when (r) {
            "accepted" -> tr("你和 ${f.name} 成為摯友了！在島嶼頁往左滑就能到對方的島", "You and ${f.name} are best friends! Swipe left on your island to visit theirs")
            "requested" -> tr("已邀請 ${f.name} 當摯友，等對方答應", "Asked ${f.name} to be best friends. Waiting for them")
            else -> tr("你們已經是摯友了", "You’re already best friends")
        }
    }

    fun answerBestFriend(f: com.islandsurvival.app.domain.Friend, accept: Boolean) = friendTask {
        cloud.respondBestFriend(f.userId, accept)
        bestLinks = cloud.listBestFriends()
        if (accept) message = tr("你和 ${f.name} 成為摯友了！", "You and ${f.name} are best friends!")
    }

    fun removeBestFriend(f: com.islandsurvival.app.domain.Friend) = friendTask {
        cloud.removeBestFriend(f.userId)
        bestLinks = cloud.listBestFriends()
        message = tr("已取消和 ${f.name} 的摯友關係", "No longer best friends with ${f.name}")
    }

    /**
     * The neighbours' islands, by [com.islandsurvival.app.domain.Neighbor.key]: they sit on the
     * player's own map (0.80.0), so all of them are loaded, not only the one in focus.
     */
    var neighborIslands by mutableStateOf<Map<String, com.islandsurvival.app.domain.VisitedIsland>>(emptyMap()); private set
    /** The neighbour the camera is on, with its bar of actions (null: the player's own island). */
    var neighborIndex by mutableStateOf<Int?>(null); private set
    val neighborIsland: com.islandsurvival.app.domain.VisitedIsland? get() = currentNeighbor?.let { neighborIslands[it.key] }
    var neighborError by mutableStateOf<String?>(null); private set
    /** Buildings the player can still place there today (null: not known yet). */
    var neighborHelpLeft by mutableStateOf<Int?>(null); private set
    /** Help-build mode on the neighbour's island, and what from the bag is picked. */
    var helpBuilding by mutableStateOf(false); private set
    var helpType by mutableStateOf<BuildingType?>(null)
    private var helpBusy = false

    /** One building put on a neighbour's island this visit, for 上一步 before leaving. */
    private data class HelpStep(
        val neighborKey: String,
        /** The server's id (摯友); null on 汐川's island or an older server that gave none. */
        val contribution: Long?,
        val type: BuildingType,
        val x: Int,
        val y: Int,
        /** The id it has on the map until the island is reloaded. */
        val mapId: Long,
        val day: LocalDate,
        val coins: Int,
    )

    private val helpUndo = ArrayDeque<HelpStep>()
    /** 上一步 on a neighbour's island: something placed there this visit can be taken back. */
    var canUndoHelp by mutableStateOf(false); private set

    private fun clearHelpUndo() {
        helpUndo.clear()
        canUndoHelp = false
    }

    val currentNeighbor: com.islandsurvival.app.domain.Neighbor? get() = neighborIndex?.let { neighbors.getOrNull(it) }

    /**
     * (Re)loads [n]'s island for the map (0.81.8: only the one being visited — with every friend
     * visitable, loading them all would be slow).
     */
    private fun loadNeighborIsland(n: com.islandsurvival.app.domain.Neighbor) = viewModelScope.launch {
        when (n) {
            com.islandsurvival.app.domain.Neighbor.Npc -> neighborIslands = neighborIslands + (n.key to npcIsland())
            is com.islandsurvival.app.domain.Neighbor.BestFriend -> runCatching { cloud.visitIsland(n.friend.userId) }
                .onSuccess { neighborIslands = neighborIslands + (n.key to it) }
                // Already on the map from before: keep showing it rather than an error.
                .onFailure { if (currentNeighbor?.key == n.key && n.key !in neighborIslands) neighborError = neighborError(it) }
        }
    }

    /** Tests: [f] is a friend whose island is [island] (no server). */
    @androidx.annotation.VisibleForTesting
    internal fun friendIslandForTest(f: com.islandsurvival.app.domain.Friend, island: com.islandsurvival.app.domain.VisitedIsland) {
        cloudSignedIn = true
        friends = friends.filterNot { it.userId == f.userId } + f
        neighborIslands = neighborIslands + ("friend:${f.userId}" to island)
    }

    /** Reloads the island being visited. */
    fun refreshNeighborIslands() {
        currentNeighbor?.let { loadNeighborIsland(it) }
    }

    /** The island map is showing a friend's island (set by the map; read by tests). */
    @androidx.annotation.VisibleForTesting
    internal var mapOnFriendIsland = false

    /** The visit was started from the Friends page: leaving goes back there. */
    private var visitFromFriends = false

    /** 拜訪島嶼 on the Friends page (0.81.8): the camera sails to [f]'s island, with its bar of actions. */
    fun visitFriendIsland(f: com.islandsurvival.app.domain.Friend) {
        val i = neighbors.indexOfFirst { it is com.islandsurvival.app.domain.Neighbor.BestFriend && it.friend.userId == f.userId }
        if (i < 0) return
        visitFromFriends = true
        visitReturn = sectionBack.toList()
        selectTab(Tab.ISLAND)
        openNeighbor(i)
    }

    /** Where 返回 went from the Friends page before the visit (restored when the visit ends). */
    private var visitReturn: List<Pair<Tab, SettingsSection?>> = emptyList()

    /** ‹ 返回 on a friend's island: home, and back to the Friends page if that's where it started. */
    fun leaveNeighbor() {
        val back = visitFromFriends
        visitFromFriends = false
        closeNeighbor()
        if (back) {
            val history = visitReturn
            visitReturn = emptyList()
            selectTab(Tab.SETTINGS)
            sectionBack.addAll(history)
            settingsOpen = false
            settingsSection = SettingsSection.FRIENDS
        }
    }

    /** 阿潮's island again (it keeps pace with the player's level, land and buildings). */
    fun refreshNpcIsland() = viewModelScope.launch {
        if (neighbors.any { it == com.islandsurvival.app.domain.Neighbor.Npc }) {
            neighborIslands = neighborIslands + (com.islandsurvival.app.domain.Neighbor.Npc.key to npcIsland())
        }
    }

    /** Friends' island-owner looks, by user id (0.80.17); missing = not read (yet). */
    var friendAvatars by mutableStateOf<Map<String, com.islandsurvival.app.domain.Avatar>>(emptyMap()); private set
    private var friendAvatarsLoadedFor: Set<String> = emptySet()

    /** Reads the looks of friends not read yet (no-op on a server without friend_avatars.sql). */
    fun loadFriendAvatars() {
        if (!cloudConfigured || !cloudStore.signedIn) return
        val ids = friends.filter { it.accepted }.map { it.userId }.toSet()
        if (ids.isEmpty() || ids == friendAvatarsLoadedFor) return
        friendAvatarsLoadedFor = ids
        viewModelScope.launch {
            runCatching { cloud.friendAvatars() }.onSuccess { m ->
                friendAvatars = m.mapValues { (_, v) -> com.islandsurvival.app.domain.Avatar.decode(v) }
            }
        }
    }

    /** Tests: friends and 摯友 ties given directly (no server). */
    @androidx.annotation.VisibleForTesting
    internal fun bestFriendsForTest(friendList: List<com.islandsurvival.app.domain.Friend>, links: List<com.islandsurvival.app.domain.BestFriendLink>) {
        cloudSignedIn = true
        friends = friendList
        bestLinks = links
    }

    /** Tests: looks as if read. */
    @androidx.annotation.VisibleForTesting
    internal fun friendAvatarsForTest(m: Map<String, com.islandsurvival.app.domain.Avatar>) { friendAvatars = m }

    /** The 鄰居 picker (several best friends) is open. */
    var neighborPickerOpen by mutableStateOf(false)

    /** 鄰居: straight there with one neighbour; with several, a list to pick from. */
    fun openNeighbors() {
        when (neighbors.size) {
            0 -> Unit
            1 -> openNeighbor(0)
            else -> neighborPickerOpen = true
        }
    }

    /** Moves the camera to neighbour [i] (wrapping) and opens its bar. */
    fun openNeighbor(i: Int) {
        val list = neighbors
        if (list.isEmpty()) return
        val index = Math.floorMod(i, list.size)
        buildMode = false
        expandMode = false
        neighborIndex = index
        neighborError = null
        neighborHelpLeft = null
        helpBuilding = false
        helpType = null
        clearHelpUndo()
        // (The tour's neighbour step moves on once the player comes back home: closeNeighbor.)
        val n = list[index]
        loadNeighborIsland(n)
        loadBuildPermissions()
        viewModelScope.launch {
            neighborHelpLeft = when (n) {
                com.islandsurvival.app.domain.Neighbor.Npc -> com.islandsurvival.app.domain.BestFriendRules.HELP_PER_DAY - repo.npcHelpsToday(LocalDate.now())
                is com.islandsurvival.app.domain.Neighbor.BestFriend -> runCatching { cloud.helpBuildLeft(n.friend.userId) }.getOrNull()
            }.let { if (unlimited) com.islandsurvival.app.domain.AdminRules.NO_LIMIT else it }
            if (n is com.islandsurvival.app.domain.Neighbor.BestFriend) noteBondVisit(n.friend.userId)
            repo.noteNeighborVisit(System.currentTimeMillis())
            newbie = repo.newbieProgress()
            starter = repo.starterPass()
        }
    }

    /** Bumped when the island is replaced (reset, import, sign-out): the map puts the camera back home. */
    var homeCameraTick by androidx.compose.runtime.mutableIntStateOf(0); private set

    private fun cameraHome() {
        closeNeighbor()
        homeCameraTick++
    }

    /** Back to the player's own island (the camera goes home). */
    fun closeNeighbor() {
        neighborIndex = null
        helpBuilding = false
        helpType = null
        clearHelpUndo()
    }

    /** 阿潮's island, at the player's level and about their size, with what they built there. */
    private suspend fun npcIsland(): com.islandsurvival.app.domain.VisitedIsland {
        val p = repo.currentPlayer()
        val stats = repo.achievementStats()
        return com.islandsurvival.app.domain.NpcNeighbor.island(
            level = Progression.levelFor(p?.xp ?: 0),
            land = world.value.count { it.owned }.takeIf { it > 0 } ?: stats.land,
            buildings = stats.buildings,
            helped = com.islandsurvival.app.domain.NpcBoard.decodeHelped(uiPrefs.npcHelped),
        )
    }

    fun startHelpBuild() {
        val n = currentNeighbor
        if (n is com.islandsurvival.app.domain.Neighbor.BestFriend && !canHelpBuild(n.friend.userId)) {
            askToBuild(n.friend)
            return
        }
        if ((neighborHelpLeft ?: 1) <= 0) {
            val limit = helpLimit(currentNeighbor)
            message = tr("今天在這座島已經幫忙蓋 $limit 次了，明天再來", "You’ve built $limit times here today. Come back tomorrow")
            return
        }
        helpBuilding = true
    }

    fun stopHelpBuild() {
        helpBuilding = false
        helpType = null
    }

    /** A tap on the neighbour's island: in help-build mode, places [helpType] there. */
    fun neighborTap(x: Int, y: Int) {
        val island = neighborIsland ?: return
        if (!helpBuilding) {
            island.buildings.filter { it.covers(x, y) }.minByOrNull { if (it.type.isFloor) 1 else 0 }?.let {
                message = tr("「${it.type.label}」", "${it.type.label}")
            }
            return
        }
        val type = helpType ?: run {
            message = tr("先從下面選一個背包裡的建築", "Pick a building from your bag below first")
            return
        }
        val land = island.tiles.filter { it.owned }.map { it.tile }.toSet()
        if (!IslandRules.fits(type, x, y, land) || IslandRules.occupied(x, y, island.buildings, null, type)) {
            Sounds.play(Sfx.ERROR)
            message = tr("這格不能蓋，換一塊空地", "Can’t build there. Pick an empty tile")
            return
        }
        val n = currentNeighbor ?: return
        if (helpBusy) return
        helpBusy = true
        viewModelScope.launch {
            try {
                val today = LocalDate.now()
                val now = System.currentTimeMillis()
                if (n is com.islandsurvival.app.domain.Neighbor.Npc && !repo.useNpcHelp(today, now)) {
                    neighborHelpLeft = 0
                    message = tr("${com.islandsurvival.app.domain.NpcNeighbor.name}說今天夠了，明天再來幫忙吧", "${com.islandsurvival.app.domain.NpcNeighbor.name} says that’s plenty for today. Come back tomorrow")
                    return@launch
                }
                if (!repo.takeFromBag(type, now)) {
                    message = tr("背包裡沒有${type.label}了", "No ${type.label} left in your bag")
                    helpType = null
                    return@launch
                }
                var contribution: Long? = null
                if (n is com.islandsurvival.app.domain.Neighbor.BestFriend) {
                    val sent = runCatching { cloud.helpBuild(n.friend.userId, type, x, y) }
                    if (sent.isFailure) {
                        repo.returnToBag(type)
                        Sounds.play(Sfx.ERROR)
                        message = neighborError(sent.exceptionOrNull()!!)
                        return@launch
                    }
                    contribution = sent.getOrNull()
                } else {
                    val helped = com.islandsurvival.app.domain.NpcBoard.decodeHelped(uiPrefs.npcHelped) + PlacedBuilding(0, type, x, y)
                    uiPrefs.npcHelped = com.islandsurvival.app.domain.NpcBoard.encodeHelped(helped.takeLast(200))
                }
                val mapId = -5000L - island.buildings.size
                neighborIslands = neighborIslands + (n.key to island.copy(buildings = island.buildings + PlacedBuilding(mapId, type, x, y)))
                neighborHelpLeft = if (unlimited) com.islandsurvival.app.domain.AdminRules.NO_LIMIT else (neighborHelpLeft ?: helpLimit(n)) - 1
                val coins = repo.helpReward(today, type, now)
                helpUndo.addLast(HelpStep(n.key, contribution, type, x, y, mapId, today, coins))
                canUndoHelp = true
                Sounds.play(Sfx.PLACE)
                message = tr("幫 ${n.name} 蓋好了${type.label}！", "Built a ${type.label} for ${n.name}!") +
                    (if (coins > 0) tr("謝禮：金幣 +$coins", " Thanks: coins +$coins") else "") +
                    if (n is com.islandsurvival.app.domain.Neighbor.BestFriend) tr("（對方下次打開 App 就會看到）", " (they’ll see it next time they open the app)") else ""
                if ((inventory.value[type] ?: 0) <= 1) helpType = null
                if ((neighborHelpLeft ?: 0) <= 0) helpBuilding = false
            } finally {
                helpBusy = false
            }
        }
    }

    /**
     * 上一步 on a neighbour's island (before leaving it): the last building placed there comes
     * back to the bag, its coin thank-you is paid back, and the day's count goes back up. On a
     * 摯友's island only while they haven't received it yet.
     */
    fun undoHelp() {
        val step = helpUndo.lastOrNull() ?: return
        val n = currentNeighbor ?: return
        if (n.key != step.neighborKey || helpBusy) return
        helpBusy = true
        viewModelScope.launch {
            try {
                if (step.coins > 0 && (repo.currentPlayer()?.coins ?: 0) < step.coins) {
                    Sounds.play(Sfx.ERROR)
                    message = tr("金幣不夠退回 ${step.coins} 的謝禮，不能收回", "Not enough coins to pay back the ${step.coins}-coin thank-you, so it can’t be taken back")
                    return@launch
                }
                when (n) {
                    is com.islandsurvival.app.domain.Neighbor.BestFriend -> {
                        val id = step.contribution
                        val undone = if (id == null) Result.failure(com.islandsurvival.app.platform.CloudException("help_not_found")) else runCatching { cloud.undoHelpBuild(id) }
                        undone.exceptionOrNull()?.let { e ->
                            Sounds.play(Sfx.ERROR)
                            message = neighborError(e)
                            // Already received, or gone: this step can't come back, the ones before it still might.
                            val code = (e as? com.islandsurvival.app.platform.CloudException)?.code ?: e.message.orEmpty()
                            if (code.contains("help_already_taken") || code.contains("help_not_found")) {
                                helpUndo.removeLastOrNull()
                                canUndoHelp = helpUndo.isNotEmpty()
                            }
                            return@launch
                        }
                    }
                    com.islandsurvival.app.domain.Neighbor.Npc -> {
                        val helped = com.islandsurvival.app.domain.NpcBoard.decodeHelped(uiPrefs.npcHelped)
                        val i = helped.indexOfLast { it.type == step.type && it.x == step.x && it.y == step.y }
                        if (i >= 0) uiPrefs.npcHelped = com.islandsurvival.app.domain.NpcBoard.encodeHelped(helped.filterIndexed { j, _ -> j != i })
                        repo.undoNpcHelp(step.day)
                    }
                }
                repo.undoHelp(step.type, step.day, step.coins, System.currentTimeMillis())
                helpUndo.removeLastOrNull()
                canUndoHelp = helpUndo.isNotEmpty()
                neighborIslands[step.neighborKey]?.let { isl ->
                    neighborIslands = neighborIslands + (step.neighborKey to isl.copy(buildings = isl.buildings.filterNot { it.id == step.mapId }))
                }
                neighborHelpLeft = (neighborHelpLeft ?: 0) + 1
                Sounds.play(Sfx.TAP)
                message = tr("上一步：收回了${step.type.label}，放回背包", "Undo: took back the ${step.type.label}; it’s in your bag again") +
                    if (step.coins > 0) tr("（謝禮 −${step.coins} 金幣）", " (thank-you −${step.coins} coins)") else ""
            } finally {
                helpBusy = false
            }
        }
    }

    /** 我的 → 好友 (from the island's 朋友 button, 返回 goes back to the island). */
    fun openFriends() {
        visitFromFriends = false
        closeNeighbor()
        openSection(SettingsSection.FRIENDS)
        tutorialDid(TutorialGoal.FRIENDS_OPENED)
    }

    // ---- Island message boards (競賽版 0.80.0) -----------------------------------------

    /** Whose board is open. */
    sealed interface BoardOwner {
        data object Mine : BoardOwner
        data class OfFriend(val friend: com.islandsurvival.app.domain.Friend) : BoardOwner
        data object Npc : BoardOwner
    }

    data class BoardUi(
        val owner: BoardOwner,
        val title: String,
        val messages: List<com.islandsurvival.app.domain.BoardMessage> = emptyList(),
        val loading: Boolean = true,
        val error: String? = null,
        val sending: Boolean = false,
    )

    var board by mutableStateOf<BoardUi?>(null); private set

    fun openBoard(owner: BoardOwner) {
        val title = when (owner) {
            BoardOwner.Mine -> tr("「$shownIslandName」的留言板", "“$shownIslandName” message board")
            is BoardOwner.OfFriend -> tr("${owner.friend.name} 的留言板", "${owner.friend.name}’s message board")
            BoardOwner.Npc -> tr("${com.islandsurvival.app.domain.NpcNeighbor.name} 的留言板", "${com.islandsurvival.app.domain.NpcNeighbor.name}’s message board")
        }
        board = BoardUi(owner, title)
        loadBoard()
    }

    /** The board of the neighbour island showing now. */
    fun openNeighborBoard() {
        when (val n = currentNeighbor) {
            is com.islandsurvival.app.domain.Neighbor.BestFriend -> openBoard(BoardOwner.OfFriend(n.friend))
            com.islandsurvival.app.domain.Neighbor.Npc -> openBoard(BoardOwner.Npc)
            null -> Unit
        }
    }

    fun closeBoard() {
        board = null
    }

    private fun loadBoard() {
        val b = board ?: return
        if (b.owner == BoardOwner.Npc) {
            board = b.copy(loading = false, messages = npcMessages())
            return
        }
        if (!cloudConfigured || !cloudStore.signedIn) {
            board = b.copy(loading = false, error = tr("登入後才能和好友互相留言", "Sign in to leave messages for friends"))
            return
        }
        val ownerId = boardOwnerId(b.owner) ?: return
        viewModelScope.launch {
            runCatching { cloud.islandMessages(ownerId) }
                .onSuccess { list -> board = board?.takeIf { it.owner == b.owner }?.copy(messages = list, loading = false, error = null) }
                .onFailure { e -> board = board?.takeIf { it.owner == b.owner }?.copy(loading = false, error = neighborError(e)) }
        }
    }

    private fun boardOwnerId(o: BoardOwner): String? = when (o) {
        BoardOwner.Mine -> cloudStore.userId
        is BoardOwner.OfFriend -> o.friend.userId
        BoardOwner.Npc -> null
    }

    private fun npcMessages(): List<com.islandsurvival.app.domain.BoardMessage> =
        (com.islandsurvival.app.domain.NpcBoard.decode(uiPrefs.npcBoard) + com.islandsurvival.app.domain.NpcNeighbor.greetings(System.currentTimeMillis()))
            .sortedByDescending { it.atMs }

    /** Posts [text] on the open board; [done] clears the field once it is up. */
    fun postBoard(text: String, done: () -> Unit) {
        val b = board ?: return
        if (b.sending) return
        val check = com.islandsurvival.app.domain.BoardRules.check(text)
        if (check != com.islandsurvival.app.domain.BoardCheck.OK) {
            Sounds.play(Sfx.ERROR)
            message = check.message
            return
        }
        val body = com.islandsurvival.app.domain.BoardRules.clean(text)
        if (b.owner == BoardOwner.Npc) {
            val now = System.currentTimeMillis()
            val mine = com.islandsurvival.app.domain.BoardMessage(now, myName(), null, body, now, mine = true)
            val reply = com.islandsurvival.app.domain.BoardMessage(now + 1, com.islandsurvival.app.domain.NpcNeighbor.name, null, com.islandsurvival.app.domain.NpcNeighbor.reply(body), now + 1, mine = false)
            val list = (com.islandsurvival.app.domain.NpcBoard.decode(uiPrefs.npcBoard) + mine + reply).takeLast(com.islandsurvival.app.domain.NpcBoard.KEEP)
            uiPrefs.npcBoard = com.islandsurvival.app.domain.NpcBoard.encode(list)
            board = b.copy(messages = npcMessages())
            Sounds.play(Sfx.TAP)
            done()
            return
        }
        val ownerId = boardOwnerId(b.owner) ?: return
        board = b.copy(sending = true)
        viewModelScope.launch {
            val r = runCatching { cloud.postIslandMessage(ownerId, body) }
            board = board?.copy(sending = false)
            r.onSuccess {
                Sounds.play(Sfx.TAP)
                done()
                loadBoard()
            }.onFailure {
                Sounds.play(Sfx.ERROR)
                message = neighborError(it)
            }
        }
    }

    /** Removes a message: the player's own, or anyone's on their own board. */
    fun deleteBoardMessage(m: com.islandsurvival.app.domain.BoardMessage) {
        val b = board ?: return
        if (b.owner == BoardOwner.Npc) {
            uiPrefs.npcBoard = com.islandsurvival.app.domain.NpcBoard.encode(com.islandsurvival.app.domain.NpcBoard.decode(uiPrefs.npcBoard).filter { it.id != m.id })
            board = b.copy(messages = npcMessages())
            return
        }
        viewModelScope.launch {
            runCatching { cloud.deleteIslandMessage(m.id) }
                .onSuccess { loadBoard() }
                .onFailure { message = neighborError(it) }
        }
    }

    private fun myName(): String = myUsername ?: tr("我", "Me")

    // ---- The daily login wheel (競賽版 0.80.2) ----------------------------------------------

    /** The wheel up now: before the spin [prize] is null; after it, what it landed on. */
    data class WheelUi(
        val level: Int,
        val prize: com.islandsurvival.app.domain.WheelPrize? = null,
        val coins: Int = 0,
        /** Where it stops landing within the slice (0..1), so it doesn't always stop dead centre. */
        val within: Float = 0.5f,
        /** The spin has stopped and the prize is shown. */
        val landed: Boolean = false,
    )

    var wheel by mutableStateOf<WheelUi?>(null); private set

    /**
     * Pops the wheel up once a day, the first time the island is opened (not in tests). A
     * signed-in player's spin is the account's (daily_wheel.sql): spun on another phone or before
     * a reset, it doesn't come up again; offline, it waits until the server can be asked.
     */
    private fun checkWheel() {
        if (!AUTO_WHEEL || wheel != null) return
        viewModelScope.launch {
            val today = LocalDate.now()
            if (repo.wheelSpun(today)) return@launch
            if (cloudConfigured && cloudStore.signedIn) {
                val asked = runCatching { cloud.wheelSpun(today) }
                val spun = asked.getOrNull()
                if (spun == true) {
                    repo.markWheelSpun(today, System.currentTimeMillis())
                    return@launch
                }
                if (spun == null && !wheelSqlMissing(asked.exceptionOrNull())) return@launch
            }
            wheel = WheelUi(level = player.value?.let { Progression.levelFor(it.xp) } ?: 1)
        }
    }

    /** The server has no daily_wheel.sql yet: the wheel works per phone, as before. */
    private fun wheelSqlMissing(e: Throwable?): Boolean =
        (e as? com.islandsurvival.app.platform.CloudException)?.code?.let { c ->
            "PGRST202" in c || "Could not find the function" in c || "daily_wheel" in c
        } == true

    /** Tests: the wheel as if the day just started. */
    @androidx.annotation.VisibleForTesting
    internal fun openWheelForTest() = viewModelScope.launch {
        if (!repo.wheelSpun(LocalDate.now())) wheel = WheelUi(level = player.value?.let { Progression.levelFor(it.xp) } ?: 1)
    }

    /** 轉！ The prize is drawn and given now; the wheel then turns to it. */
    private var wheelSpinning = false

    fun spinWheel() {
        val w = wheel ?: return
        if (w.prize != null || wheelSpinning) return
        wheelSpinning = true
        viewModelScope.launch {
            val today = LocalDate.now()
            val prize = com.islandsurvival.app.domain.DailyWheel.spin()
            // Signed in: the account's one spin today is registered first.
            if (cloudConfigured && cloudStore.signedIn) {
                val claim = runCatching { cloud.claimWheel(today, prize.name) }
                val first = claim.getOrNull()
                when {
                    first == false -> {
                        repo.markWheelSpun(today, System.currentTimeMillis())
                        wheelSpinning = false
                        wheel = null
                        message = tr("這個帳號今天已經轉過了，明天再來", "This account already spun today. Come back tomorrow")
                        return@launch
                    }
                    first == null && !wheelSqlMissing(claim.exceptionOrNull()) -> {
                        wheelSpinning = false
                        message = tr("連不上伺服器，等一下再轉", "Can’t reach the server. Try again in a moment")
                        return@launch
                    }
                }
            }
            val r = try {
                repo.spinWheel(today, System.currentTimeMillis(), drawn = prize)
            } finally {
                wheelSpinning = false
            }
            if (r == null) {
                wheel = null
                message = tr("今天已經轉過了，明天再來", "Already spun today. Come back tomorrow")
                return@launch
            }
            wheel = w.copy(prize = r.first, coins = r.second, within = 0.25f + kotlin.random.Random.nextFloat() * 0.5f)
            refresh()
        }
    }

    /** The wheel stopped: show what it landed on. */
    fun wheelLanded() {
        val w = wheel ?: return
        if (w.prize == null || w.landed) return
        wheel = w.copy(landed = true)
        Sounds.play(if (w.prize.jackpot) Sfx.LEVEL_UP else Sfx.CHEST)
    }

    /** 收下 (or 明天再轉 before spinning: it comes back the next time the app opens today). */
    fun closeWheel() {
        val w = wheel ?: return
        if (w.prize != null && !w.landed) return // still turning
        wheel = null
        if (w.prize != null) tutorialDid(TutorialGoal.SPUN)
    }

    // ---- The island's event of the day (競賽版 0.80.0) ---------------------------------

    /** The event waiting on the map (the first one out and not played), or null. */
    var eventSlot by mutableStateOf<com.islandsurvival.app.domain.EventSlot?>(null); private set
    /** How many are waiting (several came out while the player was away). */
    var eventsWaiting by androidx.compose.runtime.mutableIntStateOf(0); private set
    /** When the next one comes out today (minutes after midnight), or null. */
    var nextEventMinute by mutableStateOf<Int?>(null); private set
    private var eventsPlayed: Set<Int> = emptySet()
    private var eventsDay: LocalDate? = null
    /** No event waiting right now. */
    val islandEventClaimed: Boolean get() = eventSlot == null
    var islandEventOpen by mutableStateOf(false)
    /** The event on the open card. */
    var playingEvent by mutableStateOf<com.islandsurvival.app.domain.EventSlot?>(null); private set

    /** What the event on the card gave once played; null until then. */
    var islandEventReward by mutableStateOf<com.islandsurvival.app.domain.EventReward?>(null); private set
    /** PICK: the card the player turned over. */
    var islandEventPick by mutableStateOf<Int?>(null); private set
    private var claimingEvent = false
    /** A game under way on the card: its score so far (closing the card counts it as it stands). */
    private var eventScoreSoFar: Int? = null

    /** The card's game has started and stands at [score]. */
    fun eventProgress(score: Int) {
        eventScoreSoFar = score
    }

    /** Tests: show this event's card instead of today's (nothing is paid). */
    @androidx.annotation.VisibleForTesting
    internal var eventPreview by mutableStateOf<com.islandsurvival.app.domain.IslandEvent?>(null)

    /** The event on the card (or the one waiting). */
    fun todayEvent(): com.islandsurvival.app.domain.IslandEvent =
        playingEvent?.event ?: eventPreview ?: eventSlot?.event ?: com.islandsurvival.app.domain.EventSchedule.slots(LocalDate.now()).first().event

    private fun minuteNow(): Int = java.time.LocalTime.now().let { it.hour * 60 + it.minute }

    /** Re-reads which of today's events are out and played (on start, each minute on the map). */
    fun refreshEvents() = viewModelScope.launch {
        val today = LocalDate.now()
        if (eventsDay != today) {
            eventsPlayed = repo.eventsPlayed(today)
            eventsDay = today
        }
        recomputeEvents()
    }

    private fun recomputeEvents() {
        val today = eventsDay ?: return
        val minute = minuteNow()
        val waiting = com.islandsurvival.app.domain.EventSchedule.waiting(today, minute, eventsPlayed)
        eventSlot = waiting.firstOrNull()
        eventsWaiting = waiting.size
        nextEventMinute = com.islandsurvival.app.domain.EventSchedule.next(today, minute)?.atMinute
    }

    fun openIslandEvent() {
        eventScoreSoFar = null
        playingEvent = eventPreview?.let { com.islandsurvival.app.domain.EventSlot(-1, 0, it) } ?: eventSlot ?: return
        islandEventReward = null
        islandEventPick = null
        islandEventOpen = true
    }

    /** Played the event on the card with [score] (taps, the card picked, catches or rounds): pays once. */
    fun claimIslandEvent(score: Int = 0) {
        val slot = playingEvent ?: return
        if (islandEventReward != null || claimingEvent) return
        eventScoreSoFar = null
        val today = eventsDay ?: LocalDate.now()
        if (slot.event.play == com.islandsurvival.app.domain.EventPlay.PICK) islandEventPick = score
        if (slot.n < 0) { // a test's preview: show what it would give
            islandEventReward = slot.event.reward(today, score)
            return
        }
        claimingEvent = true
        viewModelScope.launch {
            val r = try {
                repo.claimIslandEvent(today, System.currentTimeMillis(), slot.n, score)
            } finally {
                claimingEvent = false
            }
            eventsPlayed = eventsPlayed + slot.n
            recomputeEvents()
            if (r != null) {
                islandEventReward = r.second
                Sounds.play(Sfx.CHEST)
                refresh()
            }
        }
    }

    fun closeIslandEvent() {
        val played = islandEventReward != null || eventScoreSoFar != null
        // Closed mid-game: it counts as it stands (no starting over for a better score).
        eventScoreSoFar?.let { if (islandEventReward == null) claimIslandEvent(it) }
        if (played && playingEvent != null) tutorialDid(TutorialGoal.EVENT_PLAYED)
        eventScoreSoFar = null
        islandEventOpen = false
        playingEvent = null
        islandEventReward = null
        islandEventPick = null
        recomputeEvents()
    }

    // ---- Islanders up close, and 小燈 (競賽版 0.80.0) -----------------------------------

    /** The islander whose card is open (tap their house, or their row on 今日). */
    var islanderOpen by mutableStateOf<com.islandsurvival.app.domain.Islander?>(null)
    /** The guide's card. */
    var guideOpen by mutableStateOf(false)

    fun claimAffection(who: com.islandsurvival.app.domain.Islander, heart: Int) = viewModelScope.launch {
        val coins = repo.claimAffection(who, heart, System.currentTimeMillis()) ?: return@launch
        Sounds.play(Sfx.CHEST)
        val d = com.islandsurvival.app.domain.Affection.diamonds(heart)
        message = tr("${who.label}送你一份心意：金幣 +$coins", "${who.label} gave you a token of thanks: coins +$coins") + if (d > 0) tr("、鑽石 +$d", ", diamonds +$d") else ""
        loadDaily()
    }

    /** What 小燈 suggests doing next, most useful first. */
    fun guideTips(): List<Pair<String, () -> Unit>> = buildList {
        val d = daily
        if (d != null && d.minutes == 0) add(tr("今天還沒專注：先來一場 25 分鐘吧", "No focus yet today: start with 25 minutes") to { guideOpen = false; closeNeighbor(); selectTab(Tab.FOCUS) })
        eventSlot?.let { e -> add(tr("島上有新鮮事：${e.event.title}", "Something’s up on the island: ${e.event.title}") to { guideOpen = false; openIslandEvent() }) }
        if (village.stalls.any { it.ready && it.open }) add(tr("有攤位可以營業了", "A stall is ready to open") to { guideOpen = false; closeNeighbor(); selectTab(Tab.TODAY) })
        village.islanders.firstOrNull { it.request.done && !it.claimed }?.let { i ->
            add(tr("${i.who.label}的請求完成了，去收謝禮", "${i.who.label}’s request is done: collect the thanks") to { guideOpen = false; islanderOpen = i.who })
        }
        add(tr("到「朋友」頁拜訪朋友的島", "Visit a friend’s island from the Friends page") to { guideOpen = false; openFriends() })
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
                if (got.isNotEmpty()) add(tr("收到 ${got.map { it.from }.distinct().joinToString("、")} 的禮物：", "Gifts from ${got.map { it.from }.distinct().joinToString(", ")}: ") + got.flatMap { it.lines() }.joinToString(tr("、", ", ")))
                got.forEach { g -> note(com.islandsurvival.app.domain.InboxKind.GIFT, tr("收到 ${g.from} 的禮物", "Gift from ${g.from}"), g.lines().joinToString(tr("、", ", "))) }
                if (placed + bagged > 0) note(
                    com.islandsurvival.app.domain.InboxKind.FRIENDS,
                    tr("${built.map { it.from }.distinct().joinToString("、")} 幫你蓋了建築", "${built.map { it.from }.distinct().joinToString(", ")} built for you"),
                    tr("一共 ${placed + bagged} 棟", "${placed + bagged} buildings") + (if (bagged > 0) tr("（$bagged 棟原位置被佔用，放進背包）", " ($bagged went to your bag)") else ""),
                )
                if (placed + bagged > 0) add(tr("${built.map { it.from }.distinct().joinToString("、")} 幫你蓋了 ${placed + bagged} 棟建築", "${built.map { it.from }.distinct().joinToString(", ")} built ${placed + bagged} buildings for you") + (if (bagged > 0) tr("（$bagged 棟原位置被佔用，放進背包）", " ($bagged went to your bag because their spot was taken)") else ""))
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
    fun amount(n: Int): String = if (unlimited) tr("無限", "Unlimited") else formatAmount(n)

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

    // ---- 問題回報 and 建議回饋 (docs/supabase/feedback.sql) ----------------------------------

    var feedbackSending by mutableStateOf(false); private set

    fun openFeedback(kind: com.islandsurvival.app.domain.FeedbackKind) {
        route = Route.Feedback(kind)
    }

    /** The last crash saved on the phone, to attach to a 問題回報 (null when there is none). */
    fun lastCrash(): String? = com.islandsurvival.app.platform.CrashLog.recent(getApplication()).firstOrNull()

    /**
     * Sends a 問題回報 or 建議回饋 to the server, signed in or not. [done] gets true when it went
     * through; on false the page offers another app to send it with.
     */
    fun sendFeedback(kind: com.islandsurvival.app.domain.FeedbackKind, body: String, attachCrash: Boolean, done: (Boolean) -> Unit) {
        com.islandsurvival.app.domain.FeedbackRules.problem(body)?.let {
            message = it
            return
        }
        if (feedbackSending) return
        if (!cloudConfigured) {
            message = tr("回報功能尚未設定，請改用其他 App 傳送", "Reporting isn’t set up; please send it with another app")
            done(false)
            return
        }
        feedbackSending = true
        viewModelScope.launch {
            val app = getApplication<Application>()
            val crash = if (attachCrash && kind == com.islandsurvival.app.domain.FeedbackKind.BUG) withContext(Dispatchers.IO) { lastCrash() } else null
            val result = runCatching {
                cloud.sendFeedback(kind, body, com.islandsurvival.app.BuildConfigInfo.versionName(app), com.islandsurvival.app.platform.CrashLog.device, crash)
            }
            feedbackSending = false
            result.onSuccess {
                message = if (kind == com.islandsurvival.app.domain.FeedbackKind.BUG) tr("已送出問題回報，謝謝你！", "Problem report sent, thank you!") else tr("已送出建議，謝謝你！", "Feedback sent, thank you!")
                done(true)
            }.onFailure { e ->
                message = com.islandsurvival.app.domain.AccountRules.message((e as? com.islandsurvival.app.platform.CloudException)?.code ?: e.message)
                done(false)
            }
        }
    }

    /**
     * Players: admins' replies go into the 信箱 (taken back ones come out), and thank-you gifts
     * admins sent are collected and paid (a toast, no letter). Nothing happens on a server without
     * feedback_replies.sql.
     */
    private suspend fun syncFeedbackMessages() {
        if (!cloudConfigured) return
        val msgs = runCatching { cloud.myFeedbackMessages() }.getOrNull() ?: return
        applyFeedbackMessages(msgs)
        val paid = runCatching { cloud.claimFeedbackRewards() }.getOrDefault(emptyList())
        var coins = 0
        var diamonds = 0
        for ((id, c, d) in paid) {
            if (repo.grantFeedbackThanks(id, c, d, System.currentTimeMillis())) { coins += c; diamonds += d }
        }
        if (coins > 0 || diamonds > 0) {
            Sounds.play(Sfx.CHEST)
            message = tr("收到回饋謝禮：", "Thanks for your feedback: ") + com.islandsurvival.app.domain.FeedbackReplies.rewardText(coins, diamonds)
            refresh()
        }
    }

    private fun applyFeedbackMessages(msgs: List<com.islandsurvival.app.domain.FeedbackMessage>) {
        val now = System.currentTimeMillis()
        val deleted = uiPrefs.inboxDeleted
        val gone = msgs.filter { it.retracted }.map { com.islandsurvival.app.domain.FeedbackReplies.inboxId(it.id) }.toSet()
        var list = inbox.filterNot { it.id in gone }
        // 0.85.5: a reply the admin edited reads the new text in the letter already here.
        msgs.filter { it.kind == com.islandsurvival.app.domain.FeedbackMessageKind.REPLY && !it.retracted }.forEach { m ->
            val letter = com.islandsurvival.app.domain.FeedbackReplies.inbox(m, now)
            list = com.islandsurvival.app.domain.Inbox.updateContent(list, letter.id, letter.title, letter.body)
        }
        // Thank-you gifts are paid without a letter (the admin replies if they want to say why).
        val fresh = msgs.filter { it.kind == com.islandsurvival.app.domain.FeedbackMessageKind.REPLY && !it.retracted && com.islandsurvival.app.domain.FeedbackReplies.inboxId(it.id) !in deleted && list.none { m -> m.id == com.islandsurvival.app.domain.FeedbackReplies.inboxId(it.id) } }
        fresh.forEach { list = com.islandsurvival.app.domain.Inbox.add(list, com.islandsurvival.app.domain.FeedbackReplies.inbox(it, now)) }
        if (list != inbox) saveInbox(list)
        if (fresh.any { it.kind == com.islandsurvival.app.domain.FeedbackMessageKind.REPLY }) {
            message = tr("管理員回覆了你的回饋，到 我的 → 信箱 看看", "An admin replied to your feedback. See Me → Mailbox")
        }
    }

    // ---- 0.85.2: 限時活動、停權、系統信件 (ops.sql) ------------------------------------------

    /** The admins' events on now or this week (kept on the phone, so they hold offline too). */
    var liveEvents by mutableStateOf(com.islandsurvival.app.platform.CloudClient.parseLiveEvents(uiPrefs.liveEventsJson)); private set

    /** 1.0.0: this month's pass theme (server, else built in), shown on the pass page. */
    var passTheme by mutableStateOf(run {
        // 1.0.0: the passes set on the admin site, as last read (the points rules count from the first focus).
        PassSeasons.server = com.islandsurvival.app.platform.CloudClient.parsePassSeasons(uiPrefs.passSeasonsJson)
        com.islandsurvival.app.domain.PassThemes.overrides = com.islandsurvival.app.platform.CloudClient.parsePassThemes(uiPrefs.passThemesJson)
        com.islandsurvival.app.domain.PassThemes.forMonth(java.time.YearMonth.now())
    }); private set

    /** 無限資源 as last read for this account (管理後台 → App 設定); only admins' counts. */
    private var unlimitedOn by mutableStateOf(uiPrefs.unlimited)

    /** Coins, diamonds, flags and items never run out (an admin trying things out). */
    val unlimited: Boolean get() = role == com.islandsurvival.app.domain.Role.ADMIN && unlimitedOn

    /**
     * 1.0.14: 免費取得 no longer tops the island up; the repository only lets spending leave the
     * real numbers alone ([GameRepository.free]). Balances an older version topped up (it noted
     * the real ones first) are put back once.
     */
    private suspend fun applyUnlimited() {
        val noted = com.islandsurvival.app.domain.UnlimitedSnapshot.decode(uiPrefs.unlimitedSnapshot)
        if (noted != null) {
            repo.free = false
            repo.restoreUnlimited(noted)
            uiPrefs.unlimitedSnapshot = ""
        }
        repo.free = unlimited
    }

    /** Tests: 無限資源 switched on or off as if read from the server. */
    @androidx.annotation.VisibleForTesting
    internal fun unlimitedForTest(on: Boolean) = viewModelScope.launch {
        unlimitedOn = on
        uiPrefs.unlimited = on
        applyUnlimited()
        refresh()
    }

    /** This account's ban, as last read (null: none). */
    var ban by mutableStateOf(com.islandsurvival.app.platform.CloudClient.parseBan(uiPrefs.banJson)); private set

    /** A ban that is on now. */
    val activeBan: com.islandsurvival.app.domain.AccountBan?
        get() = ban?.takeIf { it.active(System.currentTimeMillis()) }

    /** The HUD pill's words for the events on now (null: none). */
    fun livePill(nowMs: Long = System.currentTimeMillis()): String? = com.islandsurvival.app.domain.LiveOps.pill(liveEvents, nowMs)

    fun showLiveEvents() {
        val now = System.currentTimeMillis()
        message = com.islandsurvival.app.domain.LiveOps.describe(liveEvents, now).ifBlank { tr("目前沒有活動", "No event on right now") }
    }

    private suspend fun syncOps() {
        if (!cloudConfigured) return
        runCatching { cloud.liveEventsJson() }.onSuccess { t ->
            if (t.startsWith("[")) {
                uiPrefs.liveEventsJson = t
                liveEvents = com.islandsurvival.app.platform.CloudClient.parseLiveEvents(t)
            }
        }
        runCatching { cloud.passThemesJson() }.onSuccess { t ->
            if (t.startsWith("[")) {
                uiPrefs.passThemesJson = t
                com.islandsurvival.app.domain.PassThemes.overrides = com.islandsurvival.app.platform.CloudClient.parsePassThemes(t)
                passTheme = com.islandsurvival.app.domain.PassThemes.forMonth(java.time.YearMonth.now())
            }
        }
        runCatching { cloud.passSeasonsJson() }.onSuccess { t ->
            if (t.startsWith("[") && t != uiPrefs.passSeasonsJson) {
                uiPrefs.passSeasonsJson = t
                PassSeasons.server = com.islandsurvival.app.platform.CloudClient.parsePassSeasons(t)
                runCatching { repo.awardDailyOpen(System.currentTimeMillis()) }
                loadPass(LocalDate.now())
            }
        }
        applyLiveSale()
        applyLiveGifts()
        if (!cloudStore.signedIn) {
            if (ban != null) applyBan("")
            return
        }
        // A server without ops.sql: nothing changes.
        runCatching { cloud.myStatus() }.onSuccess { (banText, unlimitedNow) ->
            applyBan(banText)
            if (unlimitedNow != unlimitedOn) {
                unlimitedOn = unlimitedNow
                uiPrefs.unlimited = unlimitedNow
                applyUnlimited()
                refresh()
                message = if (unlimited) tr("免費取得：開啟（付費按鈕直接拿到、沒有次數限制）", "Free mode on: paid buttons give it straight away, no limits") else tr("免費取得已關閉，回到原本的數量", "Free mode off: back to your real amounts")
            }
        }
        runCatching { cloud.mySurveys() }.onSuccess { surveys = it }
        runCatching { cloud.myMemberTrial() }.onSuccess { applyMemberTrial(it) }
        // 回歸獎勵 by the server's days (a new phone, a reinstall); a later local open wins.
        runCatching { cloud.myLastActive() }.getOrNull()?.let { server ->
            checkComeback(lastOpenBefore?.let { maxOf(it, server) } ?: server)
        }
        val mail = runCatching { cloud.myAdminMail() }.getOrNull() ?: return
        applyAdminMail(mail) { id -> runCatching { cloud.claimAdminMail(id) }.getOrNull() }
    }

    // ---- 島主月卡免費試用 (1.0.0) -----------------------------------------------------------

    /** The free trial this player can take now (shop → 島主月卡); null when none. */
    var memberTrial by mutableStateOf<com.islandsurvival.app.domain.MemberTrial?>(null); private set
    var trialClaiming by mutableStateOf(false); private set

    /** A trial taken on another island (or before a reinstall) is paid here too, once. */
    private suspend fun applyMemberTrial(t: com.islandsurvival.app.domain.MemberTrial?) {
        if (t?.claimed == true && !repo.trialGranted(t.id)) repo.grantMemberTrial(t.id, t.days, System.currentTimeMillis())
        memberTrial = t?.takeIf { !it.claimed }
    }

    fun claimMemberTrial() {
        val t = memberTrial ?: return
        if (trialClaiming) return
        trialClaiming = true
        viewModelScope.launch {
            try {
                val days = cloud.claimMemberTrial(t.id)
                if (repo.grantMemberTrial(t.id, days, System.currentTimeMillis())) {
                    Sounds.play(Sfx.CHEST)
                    message = tr("已開通島主月卡免費試用 $days 天！", "Your $days-day free trial has started!")
                }
                memberTrial = null
                loadDaily()
            } catch (e: Exception) {
                val known = com.islandsurvival.app.domain.MemberTrial.message(e.message)
                if (known != null) memberTrial = null
                message = known ?: tr("連不到伺服器，等一下再試", "Couldn't reach the server. Try again later")
            } finally {
                trialClaiming = false
            }
        }
    }

    // ---- 滿意度問卷 (1.0.0) ---------------------------------------------------------------

    /** Questionnaires this account was drawn for (the server picks; signed-in players only). */
    var surveys by mutableStateOf<List<com.islandsurvival.app.domain.Survey>>(emptyList()); private set
    /** The questionnaire open on screen. */
    var surveyOpen by mutableStateOf<com.islandsurvival.app.domain.Survey?>(null); private set
    var surveySending by mutableStateOf(false); private set

    fun openSurvey(s: com.islandsurvival.app.domain.Survey) { surveyOpen = s }
    fun closeSurvey() { if (!surveySending) surveyOpen = null }

    fun submitSurvey(s: com.islandsurvival.app.domain.Survey, answers: Map<Int, com.islandsurvival.app.domain.SurveyAnswer>) {
        if (surveySending) return
        val missing = com.islandsurvival.app.domain.SurveyRules.missing(s, answers)
        if (missing.isNotEmpty()) {
            message = tr("第 ${missing.first() + 1} 題是必填的", "Question ${missing.first() + 1} needs an answer")
            return
        }
        surveySending = true
        viewModelScope.launch {
            val result = runCatching { cloud.submitSurvey(s.id, com.islandsurvival.app.domain.SurveyRules.toJson(s, answers)) }
            surveySending = false
            val err = result.exceptionOrNull()?.message.orEmpty()
            when {
                result.isSuccess || "survey_done" in err -> {
                    surveys = surveys.filter { it.id != s.id }
                    surveyOpen = null
                    message = if (s.reward != null) tr("謝謝你的回覆！謝禮已經寄到信箱", "Thanks for your answers! Your gift is in your inbox")
                    else tr("謝謝你的回覆！", "Thanks for your answers!")
                    syncOps()
                }
                "survey_closed" in err || "survey_not_found" in err -> {
                    surveys = surveys.filter { it.id != s.id }
                    surveyOpen = null
                    message = tr("這份問卷已經結束了", "This survey has closed")
                }
                else -> message = tr("送不出去，檢查一下網路再試一次", "Couldn't send; check your connection and try again")
            }
        }
    }

    private fun applyBan(json: String) {
        uiPrefs.banJson = json
        ban = com.islandsurvival.app.platform.CloudClient.parseBan(json)
    }

    /** 每日登入禮 events on now (1.0.0): today's gift, once a day per event. */
    private suspend fun applyLiveGifts() {
        val now = System.currentTimeMillis()
        val today = LocalDate.now()
        val got = com.islandsurvival.app.domain.LiveOps.loginGifts(liveEvents, now).filter { e ->
            repo.grantLiveGift(e.id, today, e.reward!!, now)
        }
        if (got.isEmpty()) return
        message = got.joinToString("\n") { e ->
            tr("「${e.title}」今天的禮物：", "“${e.title}” today: ") + e.reward!!.lines().joinToString(tr("、", ", "))
        }
        Sounds.play(Sfx.CHEST)
        refresh()
    }

    /** A 商店半價 event on now starts the shop sale until it ends (once per event). */
    private suspend fun applyLiveSale() {
        val now = System.currentTimeMillis()
        var started = false
        for (e in com.islandsurvival.app.domain.LiveOps.active(liveEvents, now)) {
            if (e.kind == com.islandsurvival.app.domain.LiveEventKind.SHOP_SALE && repo.grantLiveSale(e.id, e.endsMs, now)) started = true
        }
        if (started) {
            message = tr("限時活動：商店半價開始了！", "Event: the shop is half price now!")
            refresh()
        }
    }

    /**
     * System letters into the 信箱 (taken-back ones come out), and their gifts paid once on this
     * island. [claim] asks the server for a letter's gift.
     */
    private suspend fun applyAdminMail(
        mail: List<com.islandsurvival.app.domain.AdminMail>,
        claim: suspend (Long) -> com.islandsurvival.app.domain.CodeReward?,
    ) {
        val now = System.currentTimeMillis()
        val deleted = uiPrefs.inboxDeleted
        val gone = mail.filter { it.retracted }.map { com.islandsurvival.app.domain.AdminMailRules.inboxId(it.id) }.toSet()
        var list = inbox.filterNot { it.id in gone }
        // 0.85.5: a letter the admin edited reads the new title and text where it's already here.
        mail.filter { !it.retracted }.forEach { m ->
            val letter = com.islandsurvival.app.domain.AdminMailRules.inbox(m, now)
            list = com.islandsurvival.app.domain.Inbox.updateContent(list, letter.id, letter.title, letter.body)
        }
        val fresh = mail.filter { m ->
            val id = com.islandsurvival.app.domain.AdminMailRules.inboxId(m.id)
            !m.retracted && id !in deleted && list.none { it.id == id }
        }
        fresh.forEach { list = com.islandsurvival.app.domain.Inbox.add(list, com.islandsurvival.app.domain.AdminMailRules.inbox(it, now)) }
        if (list != inbox) saveInbox(list)
        val paid = mutableListOf<String>()
        for (m in mail) {
            if (m.retracted || m.reward == null || repo.mailPaid(m.id)) continue
            val r = claim(m.id) ?: continue
            if (repo.grantMailReward(m.id, r, now)) paid += r.lines()
        }
        when {
            paid.isNotEmpty() -> {
                Sounds.play(Sfx.CHEST)
                message = tr("收到系統信件的禮物：", "A gift came with a letter: ") + paid.joinToString(tr("、", ", "))
                refresh()
            }
            fresh.isNotEmpty() -> message = tr("你有 ${fresh.size} 封新的信，到信箱看看", "You have ${fresh.size} new letter(s). See your mailbox")
        }
    }

    /** Tests: letters as if just read, their gifts given by [claim]. */
    @androidx.annotation.VisibleForTesting
    internal fun adminMailForTest(
        mail: List<com.islandsurvival.app.domain.AdminMail>,
        claim: suspend (Long) -> com.islandsurvival.app.domain.CodeReward? = { null },
    ) = viewModelScope.launch { applyAdminMail(mail, claim) }

    /** Tests: the server's events and ban as if just read. */
    @androidx.annotation.VisibleForTesting
    internal fun opsForTest(eventsJson: String? = null, banJson: String? = null) = viewModelScope.launch {
        eventsJson?.let {
            uiPrefs.liveEventsJson = it
            liveEvents = com.islandsurvival.app.platform.CloudClient.parseLiveEvents(it)
            applyLiveSale()
        }
        banJson?.let { applyBan(it) }
    }

    /** Tests: the player's replies as if just read. */
    @androidx.annotation.VisibleForTesting
    internal fun feedbackMessagesForTest(msgs: List<com.islandsurvival.app.domain.FeedbackMessage>) = applyFeedbackMessages(msgs)


    // ---- 0.81.8: what's new among friends goes to the 信箱; red dots on the home buttons -----

    /** Friend requests, new friends, board messages and friendship levels, each noted once. */
    fun checkSocialNews() {
        if (!cloudConfigured || !cloudStore.signedIn) return
        viewModelScope.launch {
            val list = runCatching { cloud.listFriends() }.getOrNull() ?: return@launch
            friends = list
            val me = cloudStore.userId
            val board = if (me != null) runCatching { cloud.islandMessages(me) }.getOrDefault(emptyList()) else emptyList()
            val bondList = runCatching { cloud.myBonds() }.getOrNull()
            if (bondList != null) {
                bonds = bondList.associateBy { it.friendId }
                bondsReady = true
            }
            runCatching { cloud.myBuildPermissions() }.onSuccess { buildPermissions = it }
            applySocialNews(list, board, bondList.orEmpty())
        }
    }

    private fun applySocialNews(
        list: List<com.islandsurvival.app.domain.Friend>,
        board: List<com.islandsurvival.app.domain.BoardMessage>,
        bondList: List<com.islandsurvival.app.domain.Bond>,
    ) {
        val news = com.islandsurvival.app.domain.SocialNews
        val friendNotices = news.friends(list)
        val boardNotices = news.board(board, System.currentTimeMillis())
        val names = list.filter { it.accepted }.associate { it.userId to it.name }
        val bondNotices = news.bonds(bondList, names) + news.builds(buildPermissions, names)
        var seen = uiPrefs.noticeSeen
        if (!uiPrefs.socialSeeded) {
            // The first look: friends already made and messages already there aren't news.
            seen = seen + friendNotices.filter { it.id.startsWith("friendok:") }.map { it.id } + boardNotices.map { it.id }
            uiPrefs.socialSeeded = true
        }
        val fresh = (friendNotices + boardNotices + bondNotices).filter { it.id !in seen }
        fresh.forEach { n ->
            val now = System.currentTimeMillis()
            saveInbox(com.islandsurvival.app.domain.Inbox.add(inbox, com.islandsurvival.app.domain.InboxMessage("social:${n.id}", com.islandsurvival.app.domain.InboxKind.FRIENDS, n.title, n.body, now)))
        }
        // Kept short: the newest few hundred ids are plenty to never repeat a notice.
        uiPrefs.noticeSeen = (seen + fresh.map { it.id }).toList().takeLast(300).toSet()
    }

    /** Tests: as if the server returned these friends, board messages and bonds. */
    @androidx.annotation.VisibleForTesting
    internal fun socialNewsForTest(
        list: List<com.islandsurvival.app.domain.Friend>,
        board: List<com.islandsurvival.app.domain.BoardMessage>,
        bondList: List<com.islandsurvival.app.domain.Bond> = emptyList(),
        perms: List<com.islandsurvival.app.domain.BuildPermission> = buildPermissions,
    ) {
        cloudSignedIn = true
        buildPermissions = perms
        friends = list
        bonds = bondList.associateBy { it.friendId }
        applySocialNews(list, board, bondList)
    }

    /**
     * Friend requests waiting for an answer: the only thing that lights up 朋友 (0.82.3). Friendship
     * gifts are taken as soon as the app opens (see [loadBonds]), so they never wait there.
     */
    val friendRequestsWaiting: Int get() = friends.count { !it.accepted && it.incoming }
    val friendsAlert: Boolean get() = friendRequestsWaiting > 0

    /** Unread messages in the 信箱. */
    val inboxUnread: Int get() = com.islandsurvival.app.domain.Inbox.unread(inbox)

    /** 信箱 on the island page: 我的 → 信箱, and 返回 goes straight back to the island. */
    fun openInbox() {
        closeNeighbor()
        openSection(SettingsSection.INBOX)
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

    fun readInbox(id: String) {
        val m = inbox.firstOrNull { it.id == id }
        saveInbox(com.islandsurvival.app.domain.Inbox.markRead(inbox, id))
        // Opening an announcement in the 信箱 counts as confirming it (the admins' 確認率).
        if (m != null && !m.read && m.kind == com.islandsurvival.app.domain.InboxKind.ANNOUNCEMENT) {
            m.id.removePrefix("ann:").toLongOrNull()?.let { reportConfirm(it) }
        }
    }

    /** Announcements taken back (retracted_announcements()); the last ones read. */
    private var retractedIds: Set<Long> = emptySet()

    /** Counts a confirmation on the server; offline, it waits for the next sync. */
    private fun reportConfirm(id: Long) {
        uiPrefs.announcementConfirmsUnsent = uiPrefs.announcementConfirmsUnsent + id.toString()
        sendConfirms()
    }

    private fun sendConfirms() {
        if (!cloudConfigured) return
        val unsent = uiPrefs.announcementConfirmsUnsent
        if (unsent.isEmpty()) return
        viewModelScope.launch {
            unsent.mapNotNull { it.toLongOrNull() }.forEach { id ->
                if (runCatching { cloud.confirmAnnouncement(id) }.isSuccess) {
                    uiPrefs.announcementConfirmsUnsent = uiPrefs.announcementConfirmsUnsent - id.toString()
                }
            }
        }
    }

    fun readAllInbox() = saveInbox(com.islandsurvival.app.domain.Inbox.markAllRead(inbox))

    /** Deletes one 信箱 message; a deleted announcement doesn't come back on the next sync. */
    fun deleteInbox(id: String) {
        uiPrefs.inboxDeleted = uiPrefs.inboxDeleted + id
        saveInbox(com.islandsurvival.app.domain.Inbox.delete(inbox, id))
    }

    /** 刪除已讀: every read message goes. */
    fun deleteReadInbox() {
        val gone = inbox.filter { it.read }.map { it.id }
        if (gone.isEmpty()) return
        uiPrefs.inboxDeleted = uiPrefs.inboxDeleted + gone
        saveInbox(com.islandsurvival.app.domain.Inbox.deleteRead(inbox))
        message = tr("已刪除 ${gone.size} 則已讀信件", "Deleted ${gone.size} read messages")
    }

    /** Announcements go into the 信箱; ones never confirmed pop up (the newest few). */
    private fun syncAnnouncements() {
        val now = System.currentTimeMillis()
        val seen = uiPrefs.announcementsSeen.mapNotNull { it.toLongOrNull() }.toSet()
        val deleted = uiPrefs.inboxDeleted
        // Taken back or past their 下架時間: gone from the 信箱 and the popups (admins still get these
        // rows, players don't; retracted_announcements() also lists the expired ones, 0.83.5).
        val retracted = retractedIds + announcements.filter { it.retracted || it.isExpired(now) }.map { it.id }
        // Scheduled ones (only admins get them before their time) wait until they are out.
        val out = announcements.filter { it.isOut(now) && it.id !in retracted }
        var list = com.islandsurvival.app.domain.Inbox.withoutAnnouncements(inbox, retracted)
        out.filter { com.islandsurvival.app.domain.Inbox.announcementId(it.id) !in deleted }.forEach { a ->
            // Edited since: the new title and text (no new popup).
            list = com.islandsurvival.app.domain.Inbox.updateContent(list, com.islandsurvival.app.domain.Inbox.announcementId(a.id), a.title, a.body)
            list = com.islandsurvival.app.domain.Inbox.add(
                list,
                com.islandsurvival.app.domain.InboxMessage(
                    com.islandsurvival.app.domain.Inbox.announcementId(a.id), com.islandsurvival.app.domain.InboxKind.ANNOUNCEMENT,
                    a.title, a.body, com.islandsurvival.app.domain.Inbox.timeOf(a.shownAt, now), read = a.id in seen,
                ),
            )
        }
        saveInbox(list)
        val showing = popupAnnouncement
        if (showing != null) {
            if (showing.id !in retracted) {
                // Edited while it is up: show the new text.
                out.firstOrNull { it.id == showing.id }?.let { if (it != showing) popupAnnouncement = it }
                popupQueue = popupQueue.filter { it.id !in retracted }.map { q -> out.firstOrNull { it.id == q.id } ?: q }
                return
            }
            popupAnnouncement = null
        }
        val notDeleted = out.filter { com.islandsurvival.app.domain.Inbox.announcementId(it.id) !in deleted }
        popupQueue = com.islandsurvival.app.domain.Inbox.popups(notDeleted, seen)
        // Older ones beyond the few shown don't pop up later either; they wait in the 信箱.
        val skipped = notDeleted.filter { it.id !in seen && popupQueue.none { q -> q.id == it.id } }
        if (skipped.isNotEmpty()) uiPrefs.announcementsSeen = uiPrefs.announcementsSeen + skipped.map { it.id.toString() }
        popupAnnouncement = popupQueue.firstOrNull()
    }

    /** Tests: act as an account with this role (e.g. an admin) without signing in. */
    @androidx.annotation.VisibleForTesting
    internal fun setRoleForTest(r: com.islandsurvival.app.domain.Role) { role = r }

    /** Tests: announcements as if just read from the server. */
    @androidx.annotation.VisibleForTesting
    internal fun announcementsForTest(list: List<com.islandsurvival.app.domain.Announcement>, retracted: Set<Long> = emptySet()) {
        announcements = list
        retractedIds = retracted
        syncAnnouncements()
    }

    /** 確認: this announcement won't pop up again (it stays in the 信箱). */
    fun confirmAnnouncement() {
        val a = popupAnnouncement ?: return
        uiPrefs.announcementsSeen = uiPrefs.announcementsSeen + a.id.toString()
        saveInbox(com.islandsurvival.app.domain.Inbox.markRead(inbox, com.islandsurvival.app.domain.Inbox.announcementId(a.id)))
        reportConfirm(a.id)
        popupQueue = popupQueue.filter { it.id != a.id }
        popupAnnouncement = popupQueue.firstOrNull()
    }

    /** Your 玩家 ID (friends search for it); null until set or read. */
    var myUsername by mutableStateOf<String?>(null); private set

    // ---- 榮譽身份組 (1.0.0, glory.sql) ---------------------------------------------------------

    /** Marks by the names on screen (friends, leaderboard, team, study room), by lowercase 玩家 ID. */
    var nameBadges by mutableStateOf<Map<String, com.islandsurvival.app.domain.NameBadge>>(emptyMap()); private set
    fun badgeOf(username: String?): com.islandsurvival.app.domain.NameBadge? = username?.let { nameBadges[it.lowercase()] }
    /** When my 榮譽 ends (set on the admin site); null = it doesn't. */
    var roleUntilMs by mutableStateOf<Long?>(null); private set
    /** When I was made 榮譽 (a 紀念碑 every 30 days from here). */
    var glorySinceMs by mutableStateOf<Long?>(null); private set
    /** My own badge is shown to others (榮譽 accounts only). */
    var showGlory by mutableStateOf(false); private set
    /** 島主月卡 months I've paid (會員勳章), and whether I hide the medal. */
    var memberMonths by mutableStateOf(0); private set
    var hideMedal by mutableStateOf(false); private set
    private val badgesAsked = mutableSetOf<String>()
    // Started here, after friends, leaderRows, team and studyRoom exist.
    @Suppress("unused") private val badgeWatch = watchBadges()

    /** The names on screen: asks the server about new ones. */
    private fun watchBadges() = viewModelScope.launch {
        androidx.compose.runtime.snapshotFlow {
            buildSet {
                friends.forEach { f -> f.username?.let { add(it.lowercase()) } }
                leaderRows?.forEach { r -> r.username?.let { add(it.lowercase()) } }
                team?.members?.forEach { m -> m.username?.let { add(it.lowercase()) } }
                studyRoom?.members?.forEach { m -> m.username?.let { add(it.lowercase()) } }
            }
        }.collectLatest { names ->
            val fresh = names - badgesAsked
            if (fresh.isEmpty()) return@collectLatest
            kotlinx.coroutines.delay(400)
            runCatching { cloud.nameBadges(fresh.toList()) }.onSuccess { got ->
                badgesAsked += fresh
                nameBadges = nameBadges - fresh + got
            }
        }
    }

    /** My own marks changed: show them on my rows right away. */
    private fun refreshMyBadge() {
        val me = myUsername?.lowercase() ?: return
        val mine = com.islandsurvival.app.domain.NameBadge(
            glory = role.glory && showGlory,
            medal = if (hideMedal || !subscribed()) 0 else com.islandsurvival.app.domain.MemberMedal.tier(memberMonths),
        )
        nameBadges = if (mine.glory || mine.medal > 0) nameBadges + (me to mine) else nameBadges - me
    }

    /** A 榮譽 account: the 紀念碑 due (one every 30 days), and whether the badge is on. */
    private suspend fun applyGlory() {
        val now = System.currentTimeMillis()
        val since = glorySinceMs ?: now
        val got = repo.grantGloryMonuments(com.islandsurvival.app.domain.GloryRules.monumentsDue(since, now), now)
        if (got.isNotEmpty()) {
            val names = got.groupingBy { it.label }.eachCount().entries.joinToString(tr("、", ", ")) { (n, c) -> if (c > 1) "$n ×$c" else n }
            message = tr("感謝你的貢獻！「$names」已放進背包", "Thank you! $names added to your bag")
        }
        runCatching { cloud.myShowGlory() }.onSuccess { showGlory = it }
    }

    fun setGloryShown(on: Boolean) = viewModelScope.launch {
        runCatching { cloud.setShowGlory(on) }
            .onSuccess {
                showGlory = it
                refreshMyBadge()
                message = if (it) tr("其他玩家會看到你的榮譽徽章", "Others now see your Glory badge") else tr("已隱藏榮譽徽章", "Glory badge hidden")
            }
            .onFailure { message = tr("連不到伺服器，等一下再試", "Couldn't reach the server. Try again later") }
    }

    fun setMedalHidden(hide: Boolean) = viewModelScope.launch {
        runCatching { cloud.setHideMemberMedal(hide) }
            .onSuccess {
                hideMedal = it
                refreshMyBadge()
                message = if (it) tr("已隱藏會員勳章", "Member medal hidden") else tr("其他玩家會看到你的會員勳章", "Others now see your member medal")
            }
            .onFailure { message = tr("連不到伺服器，等一下再試", "Couldn't reach the server. Try again later") }
    }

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
            message = tr("玩家 ID 要是 ${com.islandsurvival.app.domain.AccountRules.USERNAME_HINT}", "Player IDs must be ${com.islandsurvival.app.domain.AccountRules.USERNAME_HINT}")
            return
        }
        cloudTask {
            cloud.setUsername(name)
            myUsername = name
            askPlayerId = false
            message = tr("玩家 ID 已設定：$name", "Player ID set: $name")
            done()
        }
    }

    /** 禮包碼: checked by the server (once per account), then given here. */
    fun redeemGiftCode(raw: String, done: () -> Unit) {
        val code = com.islandsurvival.app.domain.GiftCodeRules.clean(raw)
        if (code == null) {
            message = tr("禮包碼是 4～32 個英文字母、數字、- 或 _", "Gift codes are 4–32 letters, digits, - or _")
            return
        }
        cloudTask {
            val reward = cloud.redeemGiftCode(code)
            if (repo.grantCodeReward(reward, System.currentTimeMillis())) {
                Sounds.play(Sfx.CHEST)
                val lines = reward.lines().joinToString(tr("、", ", ")).ifBlank { tr("（沒有內容）", "(nothing)") }
                message = tr("禮包碼兌換成功：$lines", "Gift code redeemed: $lines")
                note(com.islandsurvival.app.domain.InboxKind.GIFT, tr("禮包碼 ${reward.code}", "Gift code ${reward.code}"), lines)
                refresh()
                loadDaily()
            } else {
                message = tr("這個禮包碼已經在這支手機上兌換過了", "This gift code was already redeemed on this phone")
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
                message = tr("推薦獎勵：鑽石 +$claimed", "Referral reward: diamonds +$claimed")
                note(com.islandsurvival.app.domain.InboxKind.GIFT, tr("推薦獎勵", "Referral reward"), tr("朋友用了你的推薦碼：鑽石 +$claimed", "A friend used your referral code: diamonds +$claimed"))
            }
        }
    }

    fun setReferralCode(raw: String, done: () -> Unit) {
        val code = com.islandsurvival.app.domain.ReferralRules.cleanCode(raw)
        if (code == null) {
            message = tr("推薦碼要是 ${com.islandsurvival.app.domain.ReferralRules.CODE_HINT}", "Referral codes must be ${com.islandsurvival.app.domain.ReferralRules.CODE_HINT}")
            return
        }
        cloudTask {
            cloud.setReferralCode(code)
            message = tr("推薦碼已設定：$code", "Referral code set: $code")
            refreshReferral()
            done()
        }
    }

    /** Reads the role and the announcements from the server; offline keeps the saved ones. */
    fun refreshRoleAndNews() = viewModelScope.launch {
        if (com.islandsurvival.app.domain.Exp.on) return@launch
        if (!cloudConfigured) return@launch
        runCatching { cloud.fetchAnnouncements() }.onSuccess {
            cloudStore.announcements = it
            announcements = com.islandsurvival.app.platform.CloudClient.parseAnnouncements(it)
            retractedIds = cloud.retractedAnnouncements()
        }
        syncAnnouncements()
        sendConfirms()
        syncFeedbackMessages()
        syncOps()
        refreshReferral()
        if (playBilling && cloudStore.signedIn) {
            runCatching { cloud.discountPercent() }.onSuccess { serverPaid = when (it) { 75 -> 0; 80 -> 1; else -> 2 } }
        }
        if (cloudStore.signedIn) {
            runCatching { cloud.myProfile() }.onSuccess { (name, key) ->
                myUsername = name
                cloudStore.role = key
                role = com.islandsurvival.app.domain.Role.from(key)
                roleUntilMs = cloud.roleUntil?.let { com.islandsurvival.app.domain.Inbox.timeOf(it, 0L) }?.takeIf { it > 0 }
                glorySinceMs = cloud.glorySince?.let { com.islandsurvival.app.domain.Inbox.timeOf(it, 0L) }?.takeIf { it > 0 }
                memberMonths = cloud.memberMonths
                hideMedal = cloud.hideMedal
            }
            if (role.glory) applyGlory()
            refreshMyBadge()
            checkTutorialReissue()
            loadNeighbors()
        } else {
            myUsername = null
        }
        refreshDaily()
    }

    /** The 今日 page's bookmark tab. */
    var todaySection by mutableStateOf(TodaySection.OVERVIEW)

    /** The settings page that is open, or null for the category list. */
    var settingsSection by mutableStateOf<SettingsSection?>(null)
    /** The 設定 page is open on top of 我的. */
    var settingsOpen by mutableStateOf(false)
    var meSection by mutableStateOf(MeSection.PROGRESS)
    var cloudLabel by mutableStateOf(cloudStore.label); private set
    var cloudProvider by mutableStateOf(cloudStore.provider); private set
    var cloudLastSync by androidx.compose.runtime.mutableLongStateOf(cloudStore.lastSyncMs); private set
    var cloudBusy by mutableStateOf(false); private set
    /** The cloud save that differs from this phone's: the player picks which island to keep. */
    var cloudConflict by mutableStateOf<com.islandsurvival.app.domain.CloudSave?>(null); private set
    /** This phone's island belongs to another account than the one signed in. */
    val islandIsForeign: Boolean get() = com.islandsurvival.app.domain.SyncRules.foreign(cloudStore.islandOwner, cloudStore.userId)

    private fun refreshCloudState() {
        cloudSignedIn = cloudStore.signedIn
        cloudLabel = cloudStore.label
        cloudProvider = cloudStore.provider
        cloudLastSync = cloudStore.lastSyncMs
        lastAutoSave = autoSave.lastLocalMs
        uploadPending = autoSave.pending
        saveBytes = autoSave.saveBytes
        saveTooLarge = autoSave.tooLargeAt > 0
    }

    // ---- Autosave (競賽版): every 5 minutes and on leaving the app; uploaded when online ----

    private val autoSave = com.islandsurvival.app.platform.AutoSave(app)
    /** When the island was last saved on this phone. */
    var lastAutoSave by androidx.compose.runtime.mutableLongStateOf(autoSave.lastLocalMs); private set
    /** A save is waiting to be uploaded (no network yet). */
    var uploadPending by mutableStateOf(autoSave.pending); private set
    /** Size of the last save (the server takes up to [com.islandsurvival.app.platform.AutoSaveRules.MAX_BYTES]). */
    var saveBytes by androidx.compose.runtime.mutableLongStateOf(autoSave.saveBytes); private set
    /** The server refused the save as too large: the cloud isn't backing the island up (0.84.2). */
    var saveTooLarge by mutableStateOf(autoSave.tooLargeAt > 0); private set
    private var autoSaveTicks = 0

    /**
     * The periodic local save; every [com.islandsurvival.app.platform.AutoSaveRules.UPLOAD_EVERY_TICKS]
     * of them (15 minutes) an upload too, so a phone that dies with the app open loses little
     * (0.84.2; before, only leaving the app uploaded). An unchanged island isn't sent.
     */
    private suspend fun autoSaveTick() {
        if (!ready) return
        runCatching { autoSave.saveLocal() }
        checkAdminSave()
        autoSaveTicks++
        if (autoSaveTicks % com.islandsurvival.app.platform.AutoSaveRules.UPLOAD_EVERY_TICKS == 0) quietUpload()
        refreshCloudState()
    }

    private var uploadSoonJob: kotlinx.coroutines.Job? = null

    /**
     * Something worth keeping happened (a purchase, a session settled, a level-up): uploaded once
     * nothing else has happened for [com.islandsurvival.app.platform.AutoSaveRules.UPLOAD_SOON_MS],
     * so a burst of them is one upload (0.84.2).
     */
    private fun uploadSoon() {
        if (!cloudConfigured || !cloudStore.signedIn) return
        uploadSoonJob?.cancel()
        uploadSoonJob = viewModelScope.launch {
            delay(com.islandsurvival.app.platform.AutoSaveRules.UPLOAD_SOON_MS)
            quietUpload()
        }
    }

    /** An upload in the background of play: no message; a conflict opens the usual choice. */
    private suspend fun quietUpload() {
        if (com.islandsurvival.app.domain.Exp.on || !ready || !cloudConfigured || !cloudStore.signedIn || cloudConflict != null || autoSave.conflict || cloudBusy) return
        val r = runCatching { autoSave.upload() }.getOrNull()
        if (r == com.islandsurvival.app.platform.UploadResult.CONFLICT) checkUploadConflict()
        refreshCloudState()
    }

    /** Leaving the app: save once more and upload; without a network the upload waits for one. */
    private fun saveAndUpload() {
        if (com.islandsurvival.app.domain.Exp.on) return // the island stays on this phone
        viewModelScope.launch {
            runCatching { autoSave.saveLocal() }
            if (cloudConfigured && cloudStore.signedIn && cloudConflict == null && !autoSave.conflict) {
                // Upload now; offline, upload() itself leaves a job that uploads once the phone
                // is online, even if the app is closed by then. (Scheduling the job first as well
                // ran two uploads at once, and the second one hit a false "save_conflict".)
                if (!cloudBusy) {
                    val r = runCatching { autoSave.upload() }.getOrNull()
                    if (r == com.islandsurvival.app.platform.UploadResult.UPLOADED) runCatching { shareFocus() }
                    if (r == null) com.islandsurvival.app.platform.AutoSave.scheduleWhenOnline(getApplication())
                } else if (autoSave.pending) {
                    com.islandsurvival.app.platform.AutoSave.scheduleWhenOnline(getApplication())
                }
            }
            refreshCloudState()
        }
    }

    /**
     * Back in the app: a conflict a background upload ran into opens the choice, but only when
     * another phone really saved in between. A flag left over from this phone's own crossed
     * uploads (before 0.80.11) is settled quietly.
     */
    private fun checkUploadConflict() {
        if (!cloudConfigured || !cloudStore.signedIn || !autoSave.conflict || cloudConflict != null || cloudBusy) return
        viewModelScope.launch {
            val save = runCatching { cloud.fetchSave() }.getOrNull() ?: return@launch
            if (!islandIsForeign && save.deviceId == com.islandsurvival.app.domain.SyncRules.ADMIN_RESTORE) {
                autoSave.conflict = false
                cloudTask { takeAdminRestore(save) }
            } else if (!islandIsForeign && com.islandsurvival.app.domain.SyncRules.ownSave(save.deviceId, cloudStore.deviceId)) {
                autoSave.conflict = false
                cloudTask { upload(expected = save.revision, quiet = true) }
            } else {
                cloudConflict = save
            }
        }
    }

    private var adminSaveCheckMs = 0L

    /**
     * 1.0.12: a save an admin wrote (回復 or 手動調整 on the admin site) is taken as soon as the app
     * is back in front or within 5 minutes. Before, it was only found when this phone uploaded a
     * changed island, so an island left as it was never got the admin's change.
     */
    private fun checkAdminSave(force: Boolean = false) {
        if (!ready || !cloudConfigured || !cloudStore.signedIn || islandIsForeign || cloudBusy || cloudConflict != null) return
        val now = System.currentTimeMillis()
        if (!force && now - adminSaveCheckMs < 60_000L) return
        adminSaveCheckMs = now
        viewModelScope.launch {
            val head = runCatching { cloud.fetchSaveHead() }.getOrNull() ?: return@launch
            if (!com.islandsurvival.app.domain.SyncRules.adminSaveWaiting(head.first, head.second, cloudStore.syncedRevision)) return@launch
            val save = runCatching { cloud.fetchSave() }.getOrNull() ?: return@launch
            cloudTask { takeAdminRestore(save) }
        }
    }

    /** The cloud save in the choice was written by another phone (null: not known, older save). */
    fun cloudSaveFromOtherPhone(c: com.islandsurvival.app.domain.CloudSave): Boolean? =
        c.deviceId?.let { it != cloudStore.deviceId }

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

    /**
     * The one Google button. [activity] shows Google's account picker; a phone without Google
     * Play services, or where the picker can't sign in (no account, key not registered), goes on
     * to the default browser instead (BrowserAuth).
     */
    fun signInWithGoogle(activity: android.content.Context, inviteCode: String = "") {
        if (!com.islandsurvival.app.platform.GoogleSignIn.servicesAvailable(activity)) {
            signInWithBrowser(activity, inviteCode)
            return
        }
        cloudTask {
            val (idToken, nonce) = try {
                com.islandsurvival.app.platform.GoogleSignIn.idToken(activity)
            } catch (e: com.islandsurvival.app.platform.CloudException) {
                if (e.code != com.islandsurvival.app.platform.GoogleSignIn.UNAVAILABLE) throw e
                openBrowserSignIn(activity, inviteCode)
                return@cloudTask
            } ?: return@cloudTask
            cloud.signInWithGoogle(idToken, nonce)
            afterGoogleSignIn(inviteCode)
        }
    }

    /** Supabase's Google page in the default browser; [finishBrowserSignIn] completes it. */
    private fun signInWithBrowser(context: android.content.Context, inviteCode: String) {
        runCatching { openBrowserSignIn(context, inviteCode) }
            .onFailure { e -> message = com.islandsurvival.app.domain.AccountRules.message((e as? com.islandsurvival.app.platform.CloudException)?.code ?: e.message) }
    }

    private fun openBrowserSignIn(context: android.content.Context, inviteCode: String) {
        val url = cloud.startBrowserSignIn(inviteCode)
        message = if (com.islandsurvival.app.platform.GoogleSignIn.openInBrowser(context, url)) {
            tr("請在瀏覽器完成 Google 登入，完成後會自動回到孤島求生", "Finish signing in with Google in your browser; you’ll come back to Island Survival automatically")
        } else {
            tr("找不到可以開啟的瀏覽器", "No browser found to open")
        }
    }

    /** The browser came back to islandsurvival://auth-callback (MainActivity). */
    fun finishBrowserSignIn(uri: String) {
        when (val r = com.islandsurvival.app.domain.BrowserAuth.parse(uri)) {
            is com.islandsurvival.app.domain.BrowserAuth.Callback.Invalid -> Unit
            is com.islandsurvival.app.domain.BrowserAuth.Callback.Failed ->
                message = com.islandsurvival.app.domain.BrowserAuth.message(r.error, r.description)
            is com.islandsurvival.app.domain.BrowserAuth.Callback.Code -> viewModelScope.launch {
                // Another cloud call (an autosave upload) may be finishing; this one must not be dropped.
                while (cloudBusy) delay(200)
                cloudTask {
                    val invite = cloud.finishBrowserSignIn(r.code)
                    afterGoogleSignIn(invite.orEmpty())
                }
            }
        }
    }

    /** After either way of signing in with Google: the invite code, the island, the 玩家 ID. */
    private suspend fun afterGoogleSignIn(inviteCode: String) {
        message = tr("已用 Google 登入", "Signed in with Google")
        // A friend's code counts only for a brand-new account; the server says if it's too late.
        if (inviteCode.isNotBlank()) {
            runCatching { cloud.redeemReferral(inviteCode.trim()) }
                .onSuccess { message = tr("已用 Google 登入，邀請碼已生效", "Signed in with Google; invite code applied") }
                .onFailure { e -> message = tr("已用 Google 登入，但邀請碼沒有生效：", "Signed in with Google, but the invite code didn’t apply: ") + com.islandsurvival.app.domain.AccountRules.message((e as? com.islandsurvival.app.platform.CloudException)?.code ?: e.message) }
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
        message = tr("遊戲資料已重設，從新的島開始；帳號、好友和推薦碼都還在", "Game data reset. Starting a new island; your account, friends and referral code are kept")
        done()
    }

    /** 刪除帳號: the account and its cloud data go; the island stays on this phone. */
    fun deleteAccount(done: () -> Unit) = cloudTask {
        cloud.deleteAccount() // keeps islandOwner: the island stays playable here, but never joins another account
        autoSave.forgetUploads()
        cloudConflict = null
        role = com.islandsurvival.app.domain.Role.DEFAULT
        message = tr("帳號已刪除，雲端資料已清除；這支手機上的島嶼還在", "Account deleted and cloud data cleared; the island on this phone is still here")
        done()
    }

    /**
     * 登出: uploads the island first (it is about to leave this phone), then clears the phone and
     * shows the sign-in page, as on a first start. From there an account gets its own island, and
     * 先不登入 starts a new island. Offline (or with a conflict to settle) nothing happens yet.
     */
    fun signOut() = cloudTask {
        if (!uploadBeforeSignOut()) return@cloudTask
        endSession()
        freshIsland()
        islandFromSignOut = true
        message = tr("已登出", "Signed out")
        route = Route.Tabs
        tab = Tab.ISLAND
        showLogin = true
    }

    /**
     * 改用訪客模式: signs out but keeps playing this island on this phone, without an account. It
     * stays the account's island (CloudStore.islandOwner), so another account can't take it.
     */
    fun switchToGuest() = cloudTask {
        if (!uploadBeforeSignOut()) return@cloudTask
        endSession()
        cloudStore.playsOffline = true
        message = tr("已改用訪客模式，這座島留在這支手機上；登入原本的帳號就能繼續同步", "Now playing as a guest; the island stays on this phone. Sign in to its account to sync again")
    }

    /** The cloud must have this island before it can leave the account; false: not signed out. */
    private suspend fun uploadBeforeSignOut(): Boolean {
        if (islandIsForeign) return true // another account's island: never uploaded here
        return when (autoSave.upload()) {
            com.islandsurvival.app.platform.UploadResult.OFFLINE, com.islandsurvival.app.platform.UploadResult.FAILED -> {
                message = tr("登出前要先把島上傳到雲端，請連上網路再試一次", "Your island needs to be uploaded before signing out. Connect to the internet and try again")
                false
            }
            com.islandsurvival.app.platform.UploadResult.CONFLICT -> {
                cloudConflict = cloud.fetchSave()
                message = tr("另一支手機也存過這座島，先選要保留哪一份再登出", "Another phone saved this island too. Choose which one to keep, then sign out")
                false
            }
            else -> true
        }
    }

    /** Forgets the account on this phone (the island, and whose it is, stay). */
    private suspend fun endSession() {
        cloud.signOut()
        autoSave.forgetUploads()
        cloudConflict = null
        role = com.islandsurvival.app.domain.Role.DEFAULT
        referral = null
        myUsername = null
    }

    /** Right after signing in: upload, download, or ask, depending on both islands. */
    private suspend fun afterSignIn() {
        refreshCloudState()
        refreshRoleAndNews()
        val save = cloud.fetchSave()
        val localFresh = (repo.currentPlayer()?.xp ?: 0) == 0
        when (com.islandsurvival.app.domain.SyncRules.afterSignIn(cloudStore.syncedRevision, save, cloudStore.islandOwner, cloudStore.userId, localFresh, cloudStore.deviceId)) {
            com.islandsurvival.app.domain.FirstSync.UPLOAD -> upload(expected = save?.revision ?: 0)
            com.islandsurvival.app.domain.FirstSync.ASK -> cloudConflict = save
            com.islandsurvival.app.domain.FirstSync.NEW_ISLAND -> freshIslandForThisAccount()
            com.islandsurvival.app.domain.FirstSync.LOAD_CLOUD -> download(save!!)
            com.islandsurvival.app.domain.FirstSync.NOTHING -> Unit
        }
    }

    /** Uploads this island; a newer cloud save from another phone opens the choice instead. */
    private suspend fun upload(expected: Long? = null, quiet: Boolean = false) {
        when (autoSave.upload(expected, force = true)) {
            com.islandsurvival.app.platform.UploadResult.UPLOADED, com.islandsurvival.app.platform.UploadResult.UNCHANGED -> {
                if (!quiet) message = tr("已上傳到雲端", "Uploaded to the cloud")
                shareFocus()
            }
            com.islandsurvival.app.platform.UploadResult.CONFLICT -> cloud.fetchSave().let { s ->
                if (s != null && takeAdminRestore(s)) Unit else cloudConflict = s
            }
            com.islandsurvival.app.platform.UploadResult.OFFLINE ->
                if (!quiet) message = tr("沒有網路：島嶼已存在這支手機上，連上網路後會自動上傳", "No connection: your island is saved on this phone and will upload once you’re online")
            com.islandsurvival.app.platform.UploadResult.FAILED ->
                if (!quiet) message = tr("上傳失敗，稍後會自動再試", "Upload failed; it will retry automatically")
            com.islandsurvival.app.platform.UploadResult.SIGNED_OUT -> Unit
            com.islandsurvival.app.platform.UploadResult.FOREIGN_ISLAND -> swapInOwnIsland()
            // Said even when quiet: the cloud isn't backing this island up (0.84.2).
            com.islandsurvival.app.platform.UploadResult.TOO_LARGE ->
                message = tr("存檔太大，無法上傳到雲端；島嶼還在這支手機上。詳情在「設定 → 存檔」", "The save is too large to upload; your island is still on this phone. See Settings → Saves")
        }
        refreshCloudState()
    }

    /**
     * 0.85.2: an admin put an older copy of this island back (管理後台 → 存檔回復): it replaces the
     * one here without asking, since that is what the player asked the admins for. True if it was one.
     */
    private suspend fun takeAdminRestore(save: com.islandsurvival.app.domain.CloudSave): Boolean {
        if (islandIsForeign || save.deviceId != com.islandsurvival.app.domain.SyncRules.ADMIN_RESTORE) return false
        download(save)
        message = tr("管理員更新了你的島嶼存檔（回復或調整），已經套用", "An admin updated your island's save (restored or adjusted); it's applied")
        return true
    }

    private suspend fun download(save: com.islandsurvival.app.domain.CloudSave) {
        if (applySave(save.data)) {
            cloudStore.syncedRevision = save.revision
            cloudStore.lastSyncMs = System.currentTimeMillis()
            autoSave.markSynced()
            message = tr("已從雲端載入島嶼", "Island loaded from the cloud")
        }
    }

    fun uploadNow() = cloudTask { upload() }

    fun downloadNow() = cloudTask {
        val save = cloud.fetchSave()
        if (save == null) message = tr("雲端還沒有存檔", "No cloud save yet") else cloudConflict = save
    }

    /** The choice: keep this phone's island (overwrite the cloud) or the cloud's (overwrite this phone). */
    fun keepThisPhone() = cloudTask {
        val c = cloudConflict ?: return@cloudTask
        if (islandIsForeign) return@cloudTask // another account's island never goes into this one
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
        autoSave.conflict = false
        choiceMade()
    }

    /**
     * This account has no island yet and the one here is another account's: start a new island,
     * then the opening story.
     */
    private suspend fun freshIslandForThisAccount() {
        freshIsland()
        upload(expected = 0, quiet = true)
        message = tr("這個帳號還沒有島，已經幫你建立一座新的島", "This account didn’t have an island yet, so a new one was made for it")
        story = com.islandsurvival.app.domain.StoryChapter.INTRO
    }

    /**
     * A brand-new island on this phone (owned by whoever is signed in, nobody when signed out).
     * The name, story progress and inbox belong to the island too, so they start over.
     */
    private suspend fun freshIsland() {
        clearAllData().join()
        uiPrefs.islandName = ""
        uiPrefs.storySeen = emptySet()
        uiPrefs.inbox = emptyList()
        inbox = emptyList()
        reloadPrefs()
        autoSave.forgetUploads()
    }

    /** Back in the app with another account's island still here (e.g. offline at sign-in): fix it now. */
    private fun checkForeignIsland() {
        if (!cloudConfigured || !cloudStore.signedIn || cloudConflict != null || cloudBusy) return
        if (!islandIsForeign) return
        cloudTask { swapInOwnIsland() }
    }

    /** Replaces another account's island with this account's own (or a new one). */
    private suspend fun swapInOwnIsland() {
        val save = cloud.fetchSave()
        if (save == null) freshIslandForThisAccount() else download(save)
    }

    /** This phone's island, for the choice dialog: its level and name. */
    fun localSummary(): String {
        val level = player.value?.let { Progression.levelFor(it.xp) } ?: 1
        return tr("「$shownIslandName」Lv $level", "“$shownIslandName” Lv $level")
    }

    /** Settings that live outside the database, read again after an import. */
    private fun reloadPrefs() {
        dynamicColor = uiPrefs.dynamicColor
        soundOn = uiPrefs.sound
        musicOn = uiPrefs.music
        palette = ThemePalette.from(uiPrefs.palette)
        hungerReminder = uiPrefs.hungerReminder
        islandName = uiPrefs.islandName
        eveningReminder = uiPrefs.eveningReminder
        eveningMinute = uiPrefs.eveningMinute
        Reminders.rescheduleEvening(getApplication())
        focusLabel = com.islandsurvival.app.domain.FocusLabel.parse(uiPrefs.focusTag)
        focusSubs = com.islandsurvival.app.domain.FocusSubs.decode(uiPrefs.focusSubs)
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
            val id = repo.insertSession(s, focusLabel)
            loadHeavyApps()
            uiPrefs.sealBoost = "$id:" + sealBoost(repo.blockedPackages()).encode()
            if (com.islandsurvival.app.domain.Exp.on) exp.started(id, usage.hasAccess(), BlockerSetup.plan(getApplication()).ready)
            publish(s.copy(id = id))
            Reminders.cancelHunger(getApplication())
            Sounds.play(Sfx.FOCUS_START)
            buildMode = false
            expandMode = false
            route = Route.Tabs
        }
    }

    /** The running session is a 星期一礦坑 run (a stopwatch). */
    var mineSessionId by androidx.compose.runtime.mutableLongStateOf(uiPrefs.mineSessionId); private set

    /** 進入礦坑: this Monday's one stopwatch run starts. */
    fun startMine() = startMineOn(LocalDate.now())

    /** Tests: a mine run as if [day] were today. */
    @androidx.annotation.VisibleForTesting
    internal fun startMineForTest(day: LocalDate) = startMineOn(day)

    private fun startMineOn(today: LocalDate) = viewModelScope.launch {
        sessionLock.withLock {
            if (repo.activeSession() != null) return@withLock
            val now = time.now()
            val s = FocusEngine.start(com.islandsurvival.app.domain.MineRules.MAX_MINUTES, now)
            val id = repo.startMine(s, today, focusLabel)
            if (id == null) {
                message = if (com.islandsurvival.app.domain.MineRules.isOpen(today)) tr("這星期一的礦坑已經挖過了，下星期一再來", "You’ve had this Monday’s mine run. Come back next Monday")
                else tr("礦坑星期一才開放", "The mine opens on Mondays")
                return@withLock
            }
            uiPrefs.mineSessionId = id
            mineSessionId = id
            publish(s.copy(id = id))
            Reminders.cancelHunger(getApplication())
            Sounds.play(Sfx.FOCUS_START)
            buildMode = false
            expandMode = false
            route = Route.Tabs
        }
    }

    /** Diamonds a settled session paid (shown on a mine run's result). */
    suspend fun sessionDiamonds(id: Long): Int = repo.sessionDiamonds(id)

    /** 結束挖礦: stops the stopwatch; the minutes so far are dug out. */
    fun finishMine() = mutate { s, now -> FocusEngine.finish(s, now) }

    /** 暫停. A 星期一礦坑 run doesn't pause: it ends and pays the diamonds dug so far. */
    fun pause() = mutate { s, now -> if (s.id == mineSessionId) FocusEngine.finish(s, now) else FocusEngine.pause(s, now) }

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

    private suspend fun settleLocked(s: FocusSession, showResult: Boolean, checkUsage: Boolean = true) {
        val now = time.now()
        val blocked = repo.blockedPackages()
        var monitoring = checkUsage && blocked.isNotEmpty()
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
        val settled = repo.settle(s.id, violations, monitoring, LocalDate.now(), now.wallMs, bondLevel = bestBondLevel, live = com.islandsurvival.app.domain.LiveOps.boost(liveEvents, now.wallMs),
            seal = if (s.id == mineSessionId) com.islandsurvival.app.domain.SealBoost() else sealBoostAtEnd(s.id, blocked),
            studyRoom = !com.islandsurvival.app.domain.Exp.on && roomBonus(s), expUi = if (com.islandsurvival.app.domain.Exp.on) exp.uiOf(s.id) else null)
        val status = runCatching { FocusStatus.valueOf(settled.status) }.getOrNull()
        val levelGifts = repo.takeLevelUps()
        val lost = repo.takeGameOver()
        // A Game Over in this session wins over any level the session's XP would have reached.
        val levelUpUi = if (lost != null) null else xpBefore?.let { LevelUpUi.of(it, it + (settled.xpGained ?: 0)) }?.with(levelGifts)
            ?.let { if (com.islandsurvival.app.domain.Exp.on) it.copy(coins = 0, maxHpGain = 0, hungerGain = 0) else it }
        val leveledUp = levelUpUi != null
        if (lost != null) gameOver = lost
        if (levelUpUi != null) {
            levelUp = levelUpUi
            if (!com.islandsurvival.app.domain.Exp.on) queueStories(com.islandsurvival.app.domain.StoryChapter.reached(levelUpUi.from, levelUpUi.to))
        }
        Sounds.play(
            when {
                lost != null -> Sfx.GAME_OVER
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
        if (com.islandsurvival.app.domain.Exp.on) expRecord(s, blocked.size)
        if (showResult) route = Route.Result(s.id)
        if (com.islandsurvival.app.domain.Exp.on) return
        if (status == FocusStatus.COMPLETED || status == FocusStatus.UNVERIFIED) {
            queueRaidHit(s)
            if (lost == null) reviewPending = true
            tutorialDid(TutorialGoal.FOCUSED)
            syncCofocus() // a friend may have been focusing at the same time
            // 0.83.2: every finished session goes to the cloud at once, not only on leaving the
            // app (an unchanged island isn't sent twice; offline, it waits for a network).
            saveAndUpload()
        } else {
            // Given up or the emergency exit: HP and coins changed too (0.84.2).
            uploadSoon()
        }
    }

    // ---- The research build (domain/Experiment.kt) ---------------------------------------

    val exp: com.islandsurvival.app.platform.ExpStore by lazy { com.islandsurvival.app.platform.ExpStore(getApplication(), expApiForTest ?: cloud) }
    val expSessions = repo.recentSessions(200)
    var expBusy by mutableStateOf(false); private set
    var expError by mutableStateOf<String?>(null); private set
    /** A tester is entering another test code. */
    var expChangingCode by mutableStateOf(false)

    private suspend fun startStudy() {
        ready = true
        expFreshStart() // when the app was closed before it finished
        refresh()
        refreshDaily()
        // Time passes, and sessions get sent, while the app stays open.
        while (true) {
            expSync()
            delay(60_000)
        }
    }

    private var expSyncJob: kotlinx.coroutines.Job? = null

    /** Sends the sessions that wait and reads the phase; offline it just tries again later. */
    fun expSync() {
        if (expSyncJob?.isActive == true) return
        expSyncJob = viewModelScope.launch {
            exp.touch()
            try {
                exp.sync()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                // No network: the sessions stay on the phone and go next time.
            }
        }
    }

    private fun expTask(block: suspend () -> Unit) {
        if (expBusy) return
        expBusy = true
        expError = null
        viewModelScope.launch {
            try {
                block()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                val code = (e as? com.islandsurvival.app.platform.CloudException)?.code.orEmpty()
                expError = if (code.startsWith("network")) tr("沒有網路，請連上網路再試一次", "No connection. Please try again online")
                else com.islandsurvival.app.platform.ExpStore.errorText(code)
                message = expError
            } finally {
                expBusy = false
            }
        }
    }

    /** The researchers' code was entered: choosing which group to try. */
    var expPicking by mutableStateOf(false); private set

    fun expJoin(code: String) {
        if (code == com.islandsurvival.app.domain.Exp.FREE_CODE) {
            expError = null
            expChangingCode = false
            expPicking = true
        } else expJoinStudy(code)
    }

    fun expTry(group: com.islandsurvival.app.domain.ExpUi) {
        exp.tryGroup(group)
        expPicking = false
        route = Route.Tabs
        tab = if (exp.ui.game) Tab.ISLAND else Tab.FOCUS
    }

    /** Leaves the group being tried, back to choosing one. */
    fun expEndTry() {
        exitBuildMode()
        exp.endTry()
        expPicking = true
    }

    fun expPickCancel() { expPicking = false }

    /** On a phone the app was tried on, a participant begins like everyone else: nothing earned yet. */
    private suspend fun expFreshStart() {
        if (!exp.tried || !exp.state.joined || exp.state.test) return
        sessionLock.withLock {
            withContext(Dispatchers.IO) { repo.clearAll(System.currentTimeMillis()) }
            publish(null)
        }
        exp.tried = false
        refresh()
        refreshDaily()
    }

    private fun expJoinStudy(code: String) = expTask {
        expError = exp.join(code)
        if (expError == null) {
            expFreshStart()
            expChangingCode = false
            route = Route.Tabs
            tab = if (exp.ui.game) Tab.ISLAND else Tab.FOCUS
        }
    }

    fun expLeave() = expTask { exp.leave() }

    /** The researchers look at a questionnaire (records page of a test code or [com.islandsurvival.app.domain.Exp.FREE_CODE]). */
    var expPreview by mutableStateOf<com.islandsurvival.app.domain.ExpSurveyKind?>(null)
    /** ... and at the page after the last one. */
    var expPreviewEnd by mutableStateOf(false)
    /** ... and at the explanation everyone gets when all have finished: won or not. */
    var expPreviewTold by mutableStateOf<Boolean?>(null)

    fun expAnswer(kind: com.islandsurvival.app.domain.ExpSurveyKind, answers: org.json.JSONObject) {
        exp.answer(kind, answers)
        viewModelScope.launch {
            expSyncJob?.join() // one that started before the answers were there
            expSync()
        }
    }

    fun expRate(startMs: Long, rating: Int) {
        exp.rate(startMs, rating)
        expSync()
    }

    private suspend fun expRecord(s: FocusSession, sealed: Int) {
        val events = repo.observeEvents(s.id).first()
        // On at both ends of the session: switching one off halfway counts as off.
        val perms = exp.permsOf(s.id)
        exp.record(
            com.islandsurvival.app.domain.ExpRecord(
                startMs = s.wallStartMs, endMs = s.endWallMs, targetMin = s.targetMinutes,
                activeSec = ((s.activeMsAtEnd ?: 0) / 1000).toInt().coerceIn(0, 36_000), status = s.status.name,
                sealed = sealed, blocked = events.count { it.type == "BLOCKED" }, used = events.count { it.type == "VIOLATION" },
                forced = com.islandsurvival.app.domain.FocusRules.sealedAppLabel(s) != null, pauses = s.pauseCount,
                rating = null, ui = exp.uiOf(s.id), version = com.islandsurvival.app.BuildConfig.VERSION_NAME,
                usageOk = perms?.let { it.first && usage.hasAccess() },
                guardOk = perms?.let { it.second && BlockerSetup.plan(getApplication()).ready },
            ),
        )
        expSync()
    }

    fun observeSession(id: Long) = repo.observeSession(id)
    fun observeEvents(id: Long) = repo.observeEvents(id)

    /** Sets the running session and tells the blocker what to block until when. */
    private suspend fun publish(s: FocusSession?) {
        active = s
        syncBlocker()
        if (inStudyRoom) viewModelScope.launch { beatRoom() }
        // The widgets count down during a session and go back to today's minutes after it.
        IslandWidget.updateAll(getApplication())
    }

    private suspend fun syncBlocker() {
        FocusSync.apply(getApplication(), active, repo.blockedPackages(), time.now())
    }

    fun appInfoIntent() = BlockerSetup.appInfoIntent(getApplication())

    /** Raw UsageStats view of a session window, to debug detection on a real device. */
    suspend fun diagnose(sessionId: Long): List<String> {
        val s = repo.observeSession(sessionId).first() ?: return listOf(tr("找不到這場紀錄", "Couldn’t find that session"))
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
        releaseTarget = null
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
            message = tr("上一步：收回這塊地，退回 1 面開拓旗", "Undo: took back this land and returned 1 expansion flag")
            loadDaily()
        } else {
            Sounds.play(Sfx.ERROR)
            message = tr("這塊地已經不能收回了", "This land can no longer be taken back")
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
            message = tr("下一步：重新開拓這塊地", "Redo: claimed this land again")
            loadDaily()
        } else {
            Sounds.play(Sfx.ERROR)
            message = r.check.message
            expandRedo.clear()
        }
        syncExpandHistory()
    }

    /** 開拓 tool: a tile of your own land picked to give back for its flag, waiting for a yes. */
    var releaseTarget by mutableStateOf<Tile?>(null); private set

    /** Tapping your own land with the 開拓 tool: asks first, or says why it can't go back. */
    private fun askRelease(x: Int, y: Int) = viewModelScope.launch {
        val check = repo.releaseCheck(x, y)
        if (check == com.islandsurvival.app.domain.ReleaseCheck.OK) {
            Sounds.play(Sfx.TAP)
            releaseTarget = Tile(x, y)
        } else {
            Sounds.play(Sfx.ERROR)
            message = check.message
        }
    }

    fun cancelRelease() {
        releaseTarget = null
    }

    /** 收回土地: the picked tile goes back to the sea and its flag comes back. */
    fun confirmRelease() = viewModelScope.launch {
        val t = releaseTarget ?: return@launch
        releaseTarget = null
        val check = repo.releaseTile(t.x, t.y, System.currentTimeMillis())
        if (check == com.islandsurvival.app.domain.ReleaseCheck.OK) {
            // A claim from this session that is gone now can't be undone or redone any more.
            expandUndo.remove(t)
            expandRedo.clear()
            syncExpandHistory()
            Sounds.play(Sfx.TAP)
            message = tr("收回了這塊地，退回 1 面開拓旗", "Gave this land back and got 1 expansion flag back")
            loadDaily()
        } else {
            Sounds.play(Sfx.ERROR)
            message = check.message
        }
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
        message = if (r.check == ClaimCheck.OK) tr("開拓了一塊${r.terrain?.label ?: "土地"}！", "New land claimed: ${r.terrain?.label ?: "land"}!") else r.check.message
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
                message = if (r.check == ItemCheck.OK) tr("${item.label}恢復了 ${r.restored.size} 塊土地！", "${item.label} restored ${r.restored.size} tiles of land!") else r.check.message
                if (r.check == ItemCheck.OK) fertilizing = null
            }
            return
        }
        if (expandMode) {
            // Your own land: give it back for its flag (any time, not only right after claiming).
            if (world.value.any { it.owned && it.x == x && it.y == y }) askRelease(x, y) else claim(x, y)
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
                        message = tr("先從選單選一個背包裡的建築", "Pick a building from your bag in the menu first")
                        paletteCollapsed = false
                        return@launch
                    }
                    if (owned <= 0) {
                        Sounds.play(Sfx.ERROR)
                        message = tr("背包裡沒有${type.label}了，到商店購買後再放置", "No ${type.label} left in your bag; buy one in the shop to place it")
                        selectedFromBag = false
                        paletteCollapsed = false
                        return@launch
                    }
                    val r = repo.placeCollected(type, x, y, nowMs)
                    if (r.check == PlaceCheck.OK && r.buildingId != null) push(BuildStep.Placed(r.buildingId, type, x, y, type.cost, fromBag = true))
                    if (r.check == PlaceCheck.OK && owned - 1 <= 0) {
                        Sounds.play(Sfx.PLACE)
                        message = tr("${type.label}放好了，背包裡已經沒有了", "${type.label} placed; none left in your bag")
                        selectedFromBag = false
                        paletteCollapsed = false
                    } else {
                        report(r.check)
                    }
                    if (r.check == PlaceCheck.OK) {
                        refreshDaily()
                        if (tutorialStep?.goal == TutorialGoal.PLACED) {
                            exitBuildMode()
                            tutorialDid(TutorialGoal.PLACED)
                        }
                    }
                }
                BuildTool.MOVE -> {
                    val moving = movingId
                    if (moving == null) {
                        if (at == null) {
                            message = tr("先點一個要移動的建築", "Tap a building to move first")
                        } else {
                            movingId = at.id
                            message = tr("選好了，再點目的地（移動免費）", "Selected. Now tap where it should go (moving is free)")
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
                        message = tr("這格是空的", "This tile is empty")
                    } else {
                        val check = repo.remove(at.id, nowMs)
                        if (check == PlaceCheck.OK) push(BuildStep.Removed(at.type, x, y, refund = 0))
                        report(check, tr("${at.type.label}已收回背包", "${at.type.label} returned to your bag"))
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
        // Tapping a stall opens it for business (or says how long until it can).
        if (com.islandsurvival.app.domain.BuildingCategory.of(here.type) == com.islandsurvival.app.domain.BuildingCategory.STALL) {
            openStall(here.id)
            return
        }
        // Tapping a house opens the card of the islander who lives there (the i-th islander in the i-th house).
        if (com.islandsurvival.app.domain.BuildingCategory.of(here.type) == com.islandsurvival.app.domain.BuildingCategory.HOUSE) {
            val houses = buildings.value.filter { com.islandsurvival.app.domain.BuildingCategory.of(it.type) == com.islandsurvival.app.domain.BuildingCategory.HOUSE }.sortedBy { it.id }
            village.islanders.getOrNull(houses.indexOfFirst { it.id == here.id })?.let {
                islanderOpen = it.who
                return
            }
        }
        message = tr("「${here.type.label}」・${com.islandsurvival.app.domain.BuildingCategory.of(here.type).label}", "${here.type.label} · ${com.islandsurvival.app.domain.BuildingCategory.of(here.type).label}")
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
            report(check, tr("${b.type.label}移好了", "${b.type.label} moved"))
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
            PlaceCheck.OK -> tr("土地修復完成！花了 $cost", "Land repaired! Cost: $cost")
            PlaceCheck.NOT_ENOUGH_COINS, PlaceCheck.NOT_ENOUGH_DIAMONDS -> tr("${check.message}：修這塊要 $cost", "${check.message}: repairing this costs $cost")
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
            report(check, tr("上一步：已復原", "Undone"))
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
            report(check, tr("下一步：已重做", "Redone"))
            if (check == PlaceCheck.OK) refreshDaily()
        }
    }

    // ---- Daily -------------------------------------------------------------------------

    /** Rolls the day over (resets today, settles the streak) and rebuilds the "today" card. */
    fun refreshDaily() = viewModelScope.launch { loadDaily() }

    private suspend fun loadDaily() {
        if (com.islandsurvival.app.domain.Exp.on) {
            val today = LocalDate.now()
            val p = repo.rolloverDaily(today)
            val digest = repo.dayDigest(today)
            val claimed = repo.claimedToday(today)
            daily = DailyUi(
                today = today, goal = p.dailyGoalMinutes, minutes = p.focusMinutesToday, streak = p.streak, chestOpened = true,
                quests = DailyQuests.forDate(today).map { QuestUi(DailyQuests.progress(it, digest), "quest:$today:${it.name}" in claimed) },
                bonusClaimed = true,
            )
            return
        }
        applyUnlimited()
        bundlesBought = BundleShop.BUNDLES.associate { it.id to repo.bundlesBought(it) }
        // With Google Play, the server's count wins (reinstalling doesn't bring the first-purchase price back).
        paidBefore = maxOf(repo.paidPurchases(), serverPaid)
        val today = LocalDate.now()
        val before = repo.currentPlayer() ?: return
        val roll = StreakRules.rollover(before.streak, today)
        val p = repo.rolloverDaily(today)
        if (roll.broken) {
            message = tr("連續天數中斷了（最佳紀錄 ${p.streak.best} 天），今天重新開始！", "Your streak ended (best: ${p.streak.best} days). Starting again today!")
        }
        // The streak grows on the first day's quest done (not on a vacation day).
        repo.updateStreak(today, System.currentTimeMillis())?.let { count ->
            message = tr("完成每日任務，連續 $count 天！", "Daily quests done, $count days in a row!") +
                (StreakRules.milestone(count)?.let { tr("獲得連續里程碑：${it.label}", "Streak milestone reached: ${it.label}") } ?: "")
        }
        val vacation = repo.onVacation(today)
        eventsPlayed = repo.eventsPlayed(today)
        eventsDay = today
        recomputeEvents()
        newbie = repo.newbieProgress()
        starter = repo.starterPass()
        sleepNight = SleepMode.claimableNight(sleepStore)
        sleepClaimed = sleepNight?.let { repo.sleepClaimed(it.night) } ?: true
        adChestsLeft = (adChestsPerDay - repo.adChestsOpened(today)).coerceAtLeast(0)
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
        loadRecap(today)
        loadHoliday(today)
        checkNewYear(today)
        loadHeavyApps()
        repo.awardDailyOpen(System.currentTimeMillis())
        loadPass(today)
        IslandWidget.updateAll(getApplication())
    }

    /** This month's pass first, then the special passes being shown (1.0.0). */
    var passes by mutableStateOf<List<PassUi>>(emptyList()); private set

    /** The pass the 通行證 bookmark shows ([PassUi.key]); null: this month's. */
    var passKey by mutableStateOf<String?>(null); private set

    /** The pass the 通行證 bookmark shows. */
    val pass: PassUi? get() = passes.firstOrNull { it.key == passKey } ?: passes.firstOrNull()

    fun showPass(key: String) {
        passKey = key
    }

    /** What the last pass claim gave, for the reward dialog. */
    var passReward by mutableStateOf<List<String>?>(null)

    /** The special pass [key] names, else the one on now (a purchase picked up after the app closed). */
    private fun specialPassFor(key: String): com.islandsurvival.app.domain.PassSeason? {
        val now = System.currentTimeMillis()
        val shown = PassSeasons.shown(now)
        return shown.firstOrNull { it.key == key } ?: shown.firstOrNull { it.open(now) } ?: shown.lastOrNull()
    }

    private suspend fun loadPass(today: LocalDate) {
        val month = MonthlyPass.season(today)
        val now = System.currentTimeMillis()
        if (subscribed()) repo.markMemberPass(month, now)
        if (repo.undoAdminFill()) message = tr("通行證已恢復為實際進度：獎勵要累積點數再領取", "Pass restored to your real progress: earn points before claiming rewards")
        val week = repo.weekDigest(today)
        val weekClaimed = repo.weeklyClaimed(today)
        val goals = WeeklyGoals.forWeek(WeeklyGoals.weekStart(today)).map {
            WeeklyGoalUi(WeeklyGoals.progress(it, week), it.name in weekClaimed)
        }
        // Last month's pass stays 7 days for rewards not claimed yet (no more points).
        val seasons = listOf(PassSeasons.monthly(month)) + listOfNotNull(PassSeasons.lastMonthly(today, now)) + PassSeasons.shown(now)
        passes = seasons.map { season ->
            if (role.freePremiumPass && now < season.endMs) repo.markRolePass(season.key, now)
            PassUi(
                month = if (season.special) month else runCatching { YearMonth.parse(season.key) }.getOrDefault(month),
                season = season,
                points = repo.passPoints(season.key),
                premium = repo.passPremium(season.key),
                freeClaimed = repo.passClaimed(season.key, false),
                premiumClaimed = repo.passClaimed(season.key, true),
                daysLeft = season.daysLeft(now),
                goals = goals,
                daysToRefresh = WeeklyGoals.daysToRefresh(today),
                focusToday = repo.focusPassToday(season, today),
                focusCap = season.focusCap(today),
                ended = now >= season.endMs,
                graceDays = PassSeasons.graceDaysLeft(season, now),
            )
        }
        if (passKey != null && passes.none { it.key == passKey }) passKey = null
    }

    fun claimWeeklyGoal(goal: WeeklyGoal) = viewModelScope.launch {
        val today = LocalDate.now()
        val key = PassSeasons.monthly(MonthlyPass.season(today)).key
        val before = repo.passPoints(key)
        if (repo.claimWeeklyGoal(goal, today, System.currentTimeMillis())) {
            Sounds.play(Sfx.COIN)
            val got = repo.passPoints(key) - before
            message = if (got > 0) tr("週目標完成！通行證點數 +$got", "Weekly goal done! Pass points +$got") else tr("週目標完成！", "Weekly goal done!")
        }
        loadPass(today)
    }

    fun claimPassTier(tier: Int, premium: Boolean) = viewModelScope.launch {
        val p = pass ?: return@launch
        val xpBefore = player.value?.xp
        val gift = repo.claimPassTier(p.key, tier, premium, System.currentTimeMillis())
        if (gift != null) showPassGift(gift, xpBefore)
        loadPass(LocalDate.now())
    }

    fun claimAllPass() = viewModelScope.launch {
        val p = pass ?: return@launch
        val xpBefore = player.value?.xp
        val gifts = repo.claimAllPass(p.key, System.currentTimeMillis())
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
            uploadSoon() // a level-up is worth keeping (0.84.2)
        }
    }

    /** The shop's 豪華通行證: always this month's, whichever pass the bookmark shows. */
    fun buyMonthlyPass() = requestPurchase(Purchase.PassPremium)

    fun buyPassPremium() {
        val p = pass
        if (p != null && p.season.special) {
            uiPrefs.specialPassIntent = p.key
            requestPurchase(Purchase.SpecialPass(p.key, p.season.title))
        } else {
            requestPurchase(Purchase.PassPremium)
        }
    }

    fun claimQuest(type: QuestType) = viewModelScope.launch {
        val d = daily ?: return@launch
        if (repo.claimQuest(type, d.today, System.currentTimeMillis())) {
            Sounds.play(Sfx.COIN)
            message = if (com.islandsurvival.app.domain.Exp.on) tr("任務完成！開拓旗 +1", "Quest complete! Flag +1") else tr("任務完成！+${type.reward} 金幣", "Quest complete! +${type.reward} coins")
        }
        refreshDaily()
    }

    fun claimQuestBonus() = viewModelScope.launch {
        val d = daily ?: return@launch
        if (repo.claimQuestBonus(d.today, System.currentTimeMillis())) {
            Sounds.play(Sfx.CHEST)
            message = tr("今日任務全清！+${questCoins(DailyQuests.ALL_DONE_BONUS)} 金幣", "All of today’s quests done! +${questCoins(DailyQuests.ALL_DONE_BONUS)} coins")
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
            // A brand-new island: the account signed in now owns it (nobody, when signed out).
            cloudStore.islandOwner = if (cloudStore.signedIn) cloudStore.userId else null
            dev.clear()
            shortSessionsOn = false
            publish(null)
            exitBuildMode()
            cameraHome()
            route = Route.Tabs
            tab = Tab.ISLAND
            message = tr("所有資料已清除", "All data deleted")
        }
        refreshDaily()
        Reminders.rescheduleHunger(getApplication())
    }
}

/** Where the in-app update stands (Settings → App 更新). */

/** The one-time 天氣 question pops up by itself; not in unit tests (they open it with openWeatherAskForTest). */
private val AUTO_WEATHER_ASK: Boolean get() = android.os.Build.FINGERPRINT != "robolectric"

/** The daily wheel pops up by itself; not in unit tests, where it would cover every screen. */
private val AUTO_WHEEL: Boolean get() = android.os.Build.FINGERPRINT != "robolectric"

/** Tests of the research build: stands in for the server. */
@Volatile
internal var expApiForTest: com.islandsurvival.app.platform.ExpApi? = null
