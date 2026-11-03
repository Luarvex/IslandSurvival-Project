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
import com.islandrebirth.app.domain.BlockState
import com.islandrebirth.app.domain.BuildingType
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
import com.islandrebirth.app.platform.AndroidTimeSource
import com.islandrebirth.app.platform.BlockStateStore
import com.islandrebirth.app.platform.BlockerStatus
import com.islandrebirth.app.platform.DevPrefs
import com.islandrebirth.app.platform.FocusNotifications
import com.islandrebirth.app.platform.InstalledApp
import com.islandrebirth.app.platform.InstalledApps
import com.islandrebirth.app.platform.UsageAccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate

sealed interface Screen {
    data object Home : Screen
    data object Setup : Screen
    data object AppPicker : Screen
    data object Settings : Screen
    data class Result(val sessionId: Long) : Screen
}

enum class BuildTool(val label: String) { PLACE("放置"), MOVE("移動"), REMOVE("移除"), REPAIR("修復") }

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
    private val blockStore = BlockStateStore(app)

    val player: StateFlow<PlayerState?> = repo.player.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val buildings: StateFlow<List<PlacedBuilding>> = repo.buildings.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val damaged: StateFlow<Set<Tile>> = repo.damagedTiles.stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())
    val blockedApps: StateFlow<List<BlockedAppEntity>> = repo.blockedApps.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val recentSessions: StateFlow<List<FocusSessionEntity>> = repo.recentSessions().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    var ready by mutableStateOf(false); private set
    var screen by mutableStateOf<Screen>(Screen.Home)
    var active by mutableStateOf<FocusSession?>(null); private set
    var hasUsageAccess by mutableStateOf(false); private set
    var canNotify by mutableStateOf(false); private set
    var blockerEnabled by mutableStateOf(false); private set
    var shortSessions by mutableStateOf(dev.shortSessions); private set
    var installedApps by mutableStateOf<List<InstalledApp>?>(null); private set
    var message by mutableStateOf<String?>(null)

    // Build mode
    var buildMode by mutableStateOf(false); private set
    var buildTool by mutableStateOf(BuildTool.PLACE)
    var selectedType by mutableStateOf(BuildingType.PALM)
    var movingId by mutableStateOf<Long?>(null); private set
    private val undoStack = ArrayDeque<UndoAction>()
    var canUndo by mutableStateOf(false); private set

    init {
        // Keep the blocker's snapshot in sync when the blacklist changes mid-session.
        viewModelScope.launch { repo.blockedApps.collect { syncBlocker() } }
        viewModelScope.launch {
            repo.ensureInitialized(System.currentTimeMillis())
            ready = true
            refresh()
        }
    }

    fun now(): TimeReading = time.now()
    fun usageSettingsIntent() = usage.settingsIntent()

    fun onResume() {
        refreshPermissions()
        if (ready) refresh()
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
        if (n != s) {
            viewModelScope.launch {
                sessionLock.withLock {
                    repo.saveSession(n)
                    if (n.status.isTerminal) settleLocked(n, showResult = true) else publish(n)
                }
            }
        }
    }

    fun startFocus(minutes: Int) = viewModelScope.launch {
        sessionLock.withLock {
            if (repo.activeSession() != null) return@withLock
            val now = time.now()
            val s = FocusEngine.start(minutes, now)
            val id = repo.insertSession(s)
            publish(s.copy(id = id))
            buildMode = false
            FocusNotifications.scheduleCompletion(getApplication(), now.wallMs + s.targetMs)
            screen = Screen.Home
        }
    }

    fun pause() = mutate { s, now ->
        FocusEngine.pause(s, now).also {
            if (it.status == FocusStatus.PAUSED) FocusNotifications.cancelCompletion(getApplication())
        }
    }

    fun resume() = mutate { s, now ->
        FocusEngine.resume(s, now).also {
            if (it.status.isActive) {
                FocusNotifications.scheduleCompletion(getApplication(), now.wallMs + FocusEngine.remainingMs(it, now))
            }
        }
    }

    fun abandon() = mutate { s, now -> FocusEngine.abandon(s, now) }

    fun emergencyExit(reason: String) = mutate { s, now -> FocusEngine.emergencyExit(s, now, reason) }

    private fun mutate(op: (FocusSession, TimeReading) -> FocusSession) = viewModelScope.launch {
        sessionLock.withLock {
            val s = active ?: return@withLock
            val n = op(s, time.now())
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
        repo.settle(s.id, violations, monitoring, LocalDate.now(), now.wallMs)
        FocusNotifications.cancelCompletion(getApplication())
        publish(null)
        if (showResult) screen = Screen.Result(s.id)
    }

    fun observeSession(id: Long) = repo.observeSession(id)
    fun observeEvents(id: Long) = repo.observeEvents(id)

    /** Sets the running session and tells the blocker what to block until when. */
    private suspend fun publish(s: FocusSession?) {
        active = s
        syncBlocker()
    }

    private suspend fun syncBlocker() {
        blockStore.write(BlockState.from(active, repo.blockedPackages(), time.now()))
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

    fun enterBuildMode() {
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
        if (!buildMode) return
        val at = buildings.value.firstOrNull { it.x == x && it.y == y }
        val nowMs = System.currentTimeMillis()
        viewModelScope.launch {
            when (buildTool) {
                BuildTool.PLACE -> {
                    val r = repo.place(selectedType, x, y, nowMs)
                    if (r.check == PlaceCheck.OK && r.buildingId != null) push(UndoAction.Placed(r.buildingId, selectedType.cost))
                    report(r.check)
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

    // ---- Settings ----------------------------------------------------------------------

    fun clearAllData() = viewModelScope.launch {
        sessionLock.withLock {
            FocusNotifications.cancelCompletion(getApplication())
            withContext(Dispatchers.IO) { repo.clearAll(System.currentTimeMillis()) }
            dev.clear()
            shortSessions = false
            publish(null)
            exitBuildMode()
            screen = Screen.Home
            message = "所有資料已清除"
        }
    }
}
