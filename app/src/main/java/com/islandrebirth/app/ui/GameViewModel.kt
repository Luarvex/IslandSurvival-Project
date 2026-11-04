package com.islandrebirth.app.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.islandrebirth.app.data.BlockedAppEntity
import com.islandrebirth.app.data.FocusSessionEntity
import com.islandrebirth.app.data.GameDatabase
import com.islandrebirth.app.data.GameRepository
import com.islandrebirth.app.domain.BuildingType
import com.islandrebirth.app.domain.ClaimCheck
import com.islandrebirth.app.domain.WorldTile
import com.islandrebirth.app.domain.DailyQuests
import com.islandrebirth.app.domain.QuestProgress
import com.islandrebirth.app.domain.QuestType
import com.islandrebirth.app.domain.Streak
import com.islandrebirth.app.domain.StreakRules
import com.islandrebirth.app.domain.FocusEngine
import com.islandrebirth.app.domain.FocusSession
import com.islandrebirth.app.domain.FocusStatus
import com.islandrebirth.app.domain.IslandRules
import com.islandrebirth.app.domain.PlaceCheck
import com.islandrebirth.app.domain.PlacedBuilding
import com.islandrebirth.app.domain.PlayerState
import com.islandrebirth.app.domain.Tile
import com.islandrebirth.app.domain.TimeReading
import com.islandrebirth.app.domain.Violation
import com.islandrebirth.app.domain.ViolationJudge
import com.islandrebirth.app.domain.DiamondPack
import com.islandrebirth.app.platform.AndroidTimeSource
import com.islandrebirth.app.platform.BillingGateway
import com.islandrebirth.app.platform.NoBilling
import com.islandrebirth.app.platform.PurchaseOutcome
import com.islandrebirth.app.platform.FocusSync
import com.islandrebirth.app.platform.BlockerStatus
import com.islandrebirth.app.platform.DevPrefs
import com.islandrebirth.app.platform.FocusNotifications
import com.islandrebirth.app.platform.InstalledApp
import com.islandrebirth.app.platform.InstalledApps
import com.islandrebirth.app.platform.UsageAccess
import kotlinx.coroutines.Dispatchers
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
enum class Tab(val label: String, val glyph: Glyph) {
    ISLAND("島嶼", Glyph.ISLAND),
    TODAY("今日", Glyph.CALENDAR),
    FOCUS("專注", Glyph.HOURGLASS),
    COLLECTION("收藏", Glyph.CHEST),
    SETTINGS("設定", Glyph.GEAR),
}

/** Full-screen pages shown above the tabs (no tab bar). */
sealed interface Route {
    data object Tabs : Route
    data class AppPicker(val from: Tab) : Route
    data class Result(val sessionId: Long) : Route
    data object DiamondShop : Route
}

enum class BuildTool(val label: String) { PLACE("放置"), MOVE("移動"), REMOVE("移除"), REPAIR("修復") }

/** Everything the "today" card shows. */
data class QuestUi(val progress: QuestProgress, val claimed: Boolean)

data class DailyUi(
    val today: LocalDate,
    val goal: Int,
    val minutes: Int,
    val streak: Streak,
    val chestOpened: Boolean,
    val quests: List<QuestUi>,
    val bonusClaimed: Boolean,
) {
    val goalReached: Boolean get() = minutes >= goal
    val allQuestsClaimed: Boolean get() = quests.all { it.claimed }
    val reachedToday: Boolean get() = StreakRules.reachedToday(streak, today)
}

private sealed interface UndoAction {
    data class Placed(val id: Long, val cost: Int) : UndoAction
    data class Moved(val id: Long, val fromX: Int, val fromY: Int) : UndoAction
    data class Removed(val type: BuildingType, val x: Int, val y: Int, val refund: Int) : UndoAction
}

class GameViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = GameRepository(GameDatabase.get(app))
    private val time = AndroidTimeSource(app)
    private val usage = UsageAccess(app)
    private val dev = DevPrefs(app)
    private val sessionLock = Mutex()

    val player: StateFlow<PlayerState?> = repo.player.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val buildings: StateFlow<List<PlacedBuilding>> = repo.buildings.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val damaged: StateFlow<Set<Tile>> = repo.damagedTiles.stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())
    val blockedApps: StateFlow<List<BlockedAppEntity>> = repo.blockedApps.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val world: StateFlow<List<WorldTile>> = repo.world.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val inventory: StateFlow<Map<BuildingType, Int>> = repo.inventory.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())
    val recentSessions: StateFlow<List<FocusSessionEntity>> = repo.recentSessions().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    var ready by mutableStateOf(false); private set
    var tab by mutableStateOf(Tab.ISLAND)
    var route by mutableStateOf<Route>(Route.Tabs)

    fun selectTab(t: Tab) {
        if (t != Tab.ISLAND) {
            buildMode = false
            expandMode = false
            movingId = null
        }
        tab = t
    }

    fun canHandleBack(): Boolean = route != Route.Tabs || buildMode || expandMode || tab != Tab.ISLAND

    /** System back: full-screen page → its tab; any tab → the island; island → leave the app. */
    fun back(): Boolean = when {
        route is Route.AppPicker -> { route = Route.Tabs; true }
        route is Route.Result -> { route = Route.Tabs; true }
        route is Route.DiamondShop -> { route = Route.Tabs; true }
        buildMode -> { exitBuildMode(); true }
        expandMode -> { exitExpandMode(); true }
        tab != Tab.ISLAND -> { tab = Tab.ISLAND; true }
        else -> false
    }
    var active by mutableStateOf<FocusSession?>(null); private set
    var hasUsageAccess by mutableStateOf(false); private set
    var canNotify by mutableStateOf(false); private set
    var blockerEnabled by mutableStateOf(false); private set
    var shortSessions by mutableStateOf(dev.shortSessions); private set
    var installedApps by mutableStateOf<List<InstalledApp>?>(null); private set
    var message by mutableStateOf<String?>(null)

    /** Tiles a wildfire just burned; the island map plays the fire over them once, then clears it. */
    var pendingFire by mutableStateOf<Set<Tile>?>(null)

    // Build mode
    var buildMode by mutableStateOf(false); private set
    var buildTool by mutableStateOf(BuildTool.PLACE)
    var selectedType by mutableStateOf(BuildingType.PALM)
    var movingId by mutableStateOf<Long?>(null); private set
    private val undoStack = ArrayDeque<UndoAction>()
    var canUndo by mutableStateOf(false); private set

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
            ready = true
            refresh()
            refreshDaily()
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
        val r = repo.applyHunger(System.currentTimeMillis())
        if (r.burned.isNotEmpty()) pendingFire = r.burned.toSet()
        if (r.hpLoss > 0) message = "島嶼餓壞了：HP −${r.hpLoss}。完成專注就能餵飽它"
    }

    // ---- Diamond shop ---------------------------------------------------------------------

    private val billing: BillingGateway = NoBilling

    fun openDiamondShop() {
        buildMode = false
        expandMode = false
        route = Route.DiamondShop
    }

    fun buyPack(pack: DiamondPack) = viewModelScope.launch {
        when (val r = billing.purchase(pack)) {
            is PurchaseOutcome.Success -> {
                repo.grantDiamonds(pack.total, r.token, System.currentTimeMillis())
                message = "已取得 ${pack.total} 鑽石"
            }
            PurchaseOutcome.Cancelled -> Unit
            is PurchaseOutcome.Unavailable -> message = r.reason
        }
    }

    fun now(): TimeReading = time.now()
    fun usageSettingsIntent() = usage.settingsIntent()

    fun onResume() {
        refreshPermissions()
        if (ready) {
            refresh()
            refreshDaily()
            viewModelScope.launch { applyHunger() }
        }
    }

    fun refreshPermissions() {
        hasUsageAccess = usage.hasAccess()
        canNotify = FocusNotifications.canNotify(getApplication())
        blockerEnabled = BlockerStatus.isEnabled(getApplication())
    }

    fun updateShortSessions(v: Boolean) {
        dev.shortSessions = v
        shortSessions = v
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
            val id = repo.insertSession(s)
            publish(s.copy(id = id))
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
        val settled = repo.settle(s.id, violations, monitoring, LocalDate.now(), now.wallMs)
        if (settled.disaster) {
            val burned = repo.damagedTiles.first() - damagedBefore
            if (burned.isNotEmpty()) pendingFire = burned
        }
        FocusNotifications.cancelCompletion(getApplication())
        publish(null)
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

    fun blockerSettingsIntent() = BlockerStatus.settingsIntent()
    fun appInfoIntent() = BlockerStatus.appInfoIntent(getApplication())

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
    }

    fun labelFor(pkg: String): String =
        blockedApps.value.firstOrNull { it.packageName == pkg }?.label
            ?: installedApps?.firstOrNull { it.packageName == pkg }?.label
            ?: pkg

    // ---- Build mode --------------------------------------------------------------------

    fun enterExpandMode() {
        exitBuildMode()
        expandMode = true
    }

    fun exitExpandMode() {
        expandMode = false
    }

    private fun claim(x: Int, y: Int) = viewModelScope.launch {
        val r = repo.claimTile(x, y, System.currentTimeMillis())
        message = if (r.check == ClaimCheck.OK) "開拓了一塊${r.terrain?.label ?: "土地"}！" else r.check.message
    }

    fun enterBuildMode() {
        expandMode = false
        buildMode = true
        buildTool = BuildTool.PLACE
        movingId = null
    }

    fun exitBuildMode() {
        buildMode = false
        movingId = null
        undoStack.clear()
        canUndo = false
    }

    fun selectTool(tool: BuildTool) {
        buildTool = tool
        movingId = null
    }

    private fun push(a: UndoAction) {
        undoStack.addLast(a)
        if (undoStack.size > 20) undoStack.removeFirst()
        canUndo = true
    }

    private fun report(check: PlaceCheck, ok: String? = null) {
        message = if (check == PlaceCheck.OK) ok else check.message
    }

    fun onTileTap(x: Int, y: Int) {
        if (expandMode) {
            claim(x, y)
            return
        }
        if (!buildMode) return
        val at = buildings.value.firstOrNull { it.x == x && it.y == y }
        val nowMs = System.currentTimeMillis()
        viewModelScope.launch {
            when (buildTool) {
                BuildTool.PLACE -> {
                    val type = selectedType
                    val r = if (type.collectible) repo.placeCollected(type, x, y, nowMs) else repo.place(type, x, y, nowMs)
                    if (r.check == PlaceCheck.OK && r.buildingId != null) push(UndoAction.Placed(r.buildingId, type.cost))
                    report(r.check)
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
                        if (check == PlaceCheck.OK && from != null) push(UndoAction.Moved(moving, from.x, from.y))
                        if (check == PlaceCheck.OK) movingId = null
                        report(check)
                    }
                }
                BuildTool.REMOVE -> {
                    if (at == null) {
                        message = "這格是空的"
                    } else {
                        val check = repo.remove(at.id, nowMs)
                        val refund = IslandRules.removeRefund(at.type)
                        if (check == PlaceCheck.OK) push(UndoAction.Removed(at.type, x, y, refund))
                        report(check, if (refund > 0) "已移除，退回 $refund 金幣" else "已移除")
                    }
                }
                BuildTool.REPAIR -> report(repo.repair(x, y, nowMs), "土地修復完成！")
            }
        }
    }

    fun undo() {
        val a = undoStack.removeLastOrNull() ?: return
        canUndo = undoStack.isNotEmpty()
        val nowMs = System.currentTimeMillis()
        viewModelScope.launch {
            val check = when (a) {
                is UndoAction.Placed -> repo.remove(a.id, nowMs, refund = a.cost)
                is UndoAction.Moved -> repo.move(a.id, a.fromX, a.fromY)
                is UndoAction.Removed -> repo.restore(a.type, a.x, a.y, a.refund, nowMs).check
            }
            report(check, "已復原")
        }
    }

    // ---- Daily -------------------------------------------------------------------------

    /** Rolls the day over (resets today, settles the streak) and rebuilds the "today" card. */
    fun refreshDaily() = viewModelScope.launch { loadDaily() }

    private suspend fun loadDaily() {
        val today = LocalDate.now()
        val before = repo.currentPlayer() ?: return
        val roll = StreakRules.rollover(before.streak, today)
        val p = repo.rolloverDaily(today)
        if (roll.broken) {
            message = "連續天數中斷了（最佳紀錄 ${p.streak.best} 天），今天重新開始！"
        } else if (roll.ticketsUsed > 0) {
            message = "沒達成目標的 ${roll.ticketsUsed} 天用掉了休息券，連續天數保住了"
        }
        val digest = repo.dayDigest(today)
        val claimed = repo.claimedToday(today)
        daily = DailyUi(
            today = today,
            goal = p.dailyGoalMinutes,
            minutes = p.focusMinutesToday,
            streak = p.streak,
            chestOpened = "chest:$today" in claimed,
            quests = DailyQuests.forDate(today).map {
                QuestUi(DailyQuests.progress(it, digest), "quest:$today:${it.name}" in claimed)
            },
            bonusClaimed = "quest:$today:all" in claimed,
        )
    }

    fun claimQuest(type: QuestType) = viewModelScope.launch {
        val d = daily ?: return@launch
        if (repo.claimQuest(type, d.today, System.currentTimeMillis())) message = "任務完成！+${type.reward} 金幣"
        refreshDaily()
    }

    fun claimQuestBonus() = viewModelScope.launch {
        val d = daily ?: return@launch
        if (repo.claimQuestBonus(d.today, System.currentTimeMillis())) message = "今日任務全清！+${DailyQuests.ALL_DONE_BONUS} 金幣"
        refreshDaily()
    }

    fun openChest() = viewModelScope.launch {
        val d = daily ?: return@launch
        chestReward = repo.openChest(d.today, System.currentTimeMillis())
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
            publish(null)
            exitBuildMode()
            route = Route.Tabs
            tab = Tab.ISLAND
            message = "所有資料已清除"
        }
        refreshDaily()
    }
}
