package com.islandrebirth.app.data

import androidx.room.withTransaction
import com.islandrebirth.app.domain.BuildingType
import com.islandrebirth.app.domain.FocusSession
import com.islandrebirth.app.domain.IslandRules
import com.islandrebirth.app.domain.PlaceCheck
import com.islandrebirth.app.domain.PlacedBuilding
import com.islandrebirth.app.domain.PlayerState
import com.islandrebirth.app.domain.Settlement
import com.islandrebirth.app.domain.Tile
import com.islandrebirth.app.domain.Violation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.util.UUID
import kotlin.random.Random

class GameRepository(private val db: GameDatabase) {
    private val dao = db.dao()

    val player: Flow<PlayerState> = dao.observePlayer().filterNotNull().map { it.toDomain() }
    val buildings: Flow<List<PlacedBuilding>> = dao.observeBuildings().map { list -> list.mapNotNull { it.toDomain() } }
    val damagedTiles: Flow<Set<Tile>> = dao.observeTiles().map { t -> t.filter { it.damaged }.map { Tile(it.x, it.y) }.toSet() }
    val blockedApps: Flow<List<BlockedAppEntity>> = dao.observeBlockedApps()
    fun recentSessions(limit: Int = 20) = dao.observeRecentSessions(limit)
    fun observeSession(id: Long) = dao.observeSession(id)
    fun observeEvents(sessionId: Long) = dao.observeEvents(sessionId)

    suspend fun ensureInitialized(nowMs: Long) = db.withTransaction {
        if (dao.player() == null) {
            dao.insertPlayer(PlayerState.new(nowMs).toEntity())
            dao.insertTiles(IslandRules.allTiles().map { TileEntity(it.x, it.y) })
            val hut = IslandRules.HUT_START
            dao.insertBuilding(BuildingEntity(type = BuildingType.HUT.name, x = hut.x, y = hut.y, createdAtMs = nowMs))
            dao.insertBuilding(BuildingEntity(type = BuildingType.PALM.name, x = 1, y = 2, createdAtMs = nowMs))
            dao.insertBuilding(BuildingEntity(type = BuildingType.FLOWERS.name, x = 5, y = 4, createdAtMs = nowMs))
        }
    }

    suspend fun currentPlayer(): PlayerState? = dao.player()?.toDomain()

    // ---- Focus sessions -------------------------------------------------------------------

    suspend fun activeSession(): FocusSession? = dao.activeSession()?.toDomain()

    suspend fun unsettledSessions(): List<FocusSession> = dao.unsettledSessions().map { it.toDomain() }

    suspend fun insertSession(s: FocusSession): Long = dao.insertSession(s.toEntity())

    suspend fun saveSession(s: FocusSession) {
        val base = dao.session(s.id) ?: return
        if (base.settled) return
        dao.updateSession(s.toEntity(base))
    }

    suspend fun blockedPackages(): Set<String> = dao.enabledBlockedApps().map { it.packageName }.toSet()

    suspend fun setBlocked(pkg: String, label: String, blocked: Boolean) {
        if (blocked) dao.upsertBlockedApp(BlockedAppEntity(pkg, label, true)) else dao.deleteBlockedApp(pkg)
    }

    /**
     * Settles a finished session exactly once. Re-running it (crash, double tap, duplicate
     * events) is a no-op thanks to the `settle:<id>` ledger key and the unique event index.
     */
    suspend fun settle(
        sessionId: Long,
        violations: List<Violation>,
        monitoringAvailable: Boolean,
        today: LocalDate,
        nowMs: Long,
    ): FocusSessionEntity = db.withTransaction {
        val entity = dao.session(sessionId) ?: error("session $sessionId missing")
        if (entity.settled) return@withTransaction entity
        val session = entity.toDomain()

        for (v in violations) {
            dao.insertEvent(
                FocusEventEntity(
                    sessionId = sessionId, type = "VIOLATION", packageName = v.packageName,
                    startMs = v.startMs, endMs = v.endMs, confidence = v.confidence.name,
                ),
            )
        }
        val storedEvents = dao.events(sessionId).filter { it.type == "VIOLATION" }
        val player = dao.player()!!.toDomain()
        val tiles = dao.tiles()
        val result = Settlement.compute(
            session = session,
            violations = storedEvents.map { it.toViolation() },
            monitoringAvailable = monitoringAvailable,
            player = player,
            today = today,
            nowMs = nowMs,
            damagedTiles = tiles.filter { it.damaged }.map { Tile(it.x, it.y) },
            intactTiles = tiles.filter { !it.damaged }.map { Tile(it.x, it.y) },
            random = Random(sessionId * 31 + session.wallStartMs),
        )

        val marker = dao.insertLedger(
            LedgerEntity(currency = "SETTLE", delta = 0, reason = session.status.name, sessionId = sessionId,
                idempotencyKey = "settle:$sessionId", createdAtMs = nowMs),
        )
        if (marker == -1L) return@withTransaction entity

        result.ledger.forEach {
            dao.insertLedger(
                LedgerEntity(currency = it.currency, delta = it.delta, reason = it.reason, sessionId = sessionId,
                    idempotencyKey = "settle:$sessionId:${it.currency}", createdAtMs = nowMs),
            )
        }
        dao.updatePlayer(result.newPlayer.toEntity())
        result.repaired.forEach { dao.setTileDamaged(it.x, it.y, false) }
        result.scorched.forEach { dao.setTileDamaged(it.x, it.y, true) }
        val penalizedKeys = result.penalized.map { it.packageName to it.startMs }.toSet()
        storedEvents.filter { (it.packageName to it.startMs) in penalizedKeys }.forEach { dao.markPenalized(it.id) }

        val settled = entity.copy(
            settled = true,
            monitoringAvailable = monitoringAvailable,
            effectiveMinutes = result.effectiveMinutes,
            xpGained = result.xp,
            coinsGained = result.coins,
            hpDelta = result.hpDelta,
            disaster = result.disaster,
            notes = result.notes.joinToString("\n"),
        )
        dao.updateSession(settled)
        settled
    }

    // ---- Island building ------------------------------------------------------------------

    private suspend fun islandState(): Triple<PlayerState, List<PlacedBuilding>, Set<Tile>> {
        val p = dao.player()!!.toDomain()
        val b = dao.buildings().mapNotNull { it.toDomain() }
        val d = dao.tiles().filter { it.damaged }.map { Tile(it.x, it.y) }.toSet()
        return Triple(p, b, d)
    }

    private suspend fun spend(p: PlayerState, amount: Int, reason: String, nowMs: Long) {
        if (amount == 0) return
        dao.insertLedger(
            LedgerEntity(currency = "COINS", delta = -amount, reason = reason, sessionId = null,
                idempotencyKey = "build:${UUID.randomUUID()}", createdAtMs = nowMs),
        )
        dao.updatePlayer(p.copy(coins = p.coins - amount).toEntity())
    }

    data class BuildResult(val check: PlaceCheck, val buildingId: Long? = null)

    suspend fun place(type: BuildingType, x: Int, y: Int, nowMs: Long): BuildResult = db.withTransaction {
        val (p, b, d) = islandState()
        val check = IslandRules.checkPlace(type, x, y, b, d, p.coins)
        if (check != PlaceCheck.OK) return@withTransaction BuildResult(check)
        spend(p, type.cost, "BUY_${type.name}", nowMs)
        val id = dao.insertBuilding(BuildingEntity(type = type.name, x = x, y = y, createdAtMs = nowMs))
        BuildResult(PlaceCheck.OK, id)
    }

    suspend fun move(id: Long, x: Int, y: Int): PlaceCheck = db.withTransaction {
        val (_, b, d) = islandState()
        val building = b.firstOrNull { it.id == id } ?: return@withTransaction PlaceCheck.OUT_OF_BOUNDS
        val check = IslandRules.checkMove(building, x, y, b, d)
        if (check == PlaceCheck.OK) {
            val e = dao.buildings().first { it.id == id }
            dao.updateBuilding(e.copy(x = x, y = y))
        }
        check
    }

    /** Removes a building. [refund] defaults to the normal 50% refund; undo passes the full price. */
    suspend fun remove(id: Long, nowMs: Long, refund: Int? = null): PlaceCheck = db.withTransaction {
        val (p, b, _) = islandState()
        val building = b.firstOrNull { it.id == id } ?: return@withTransaction PlaceCheck.OUT_OF_BOUNDS
        val check = IslandRules.checkRemove(building)
        if (check != PlaceCheck.OK) return@withTransaction check
        dao.deleteBuilding(id)
        spend(p, -(refund ?: IslandRules.removeRefund(building.type)), "REMOVE_${building.type.name}", nowMs)
        PlaceCheck.OK
    }

    /** Puts a removed building back (undo of remove), charging back the refund it gave. */
    suspend fun restore(type: BuildingType, x: Int, y: Int, chargeBack: Int, nowMs: Long): BuildResult = db.withTransaction {
        val (p, b, d) = islandState()
        val check = when {
            b.any { it.x == x && it.y == y } -> PlaceCheck.OCCUPIED
            Tile(x, y) in d -> PlaceCheck.DAMAGED_TILE
            p.coins < chargeBack -> PlaceCheck.NOT_ENOUGH_COINS
            else -> PlaceCheck.OK
        }
        if (check != PlaceCheck.OK) return@withTransaction BuildResult(check)
        spend(p, chargeBack, "UNDO_REMOVE_${type.name}", nowMs)
        BuildResult(PlaceCheck.OK, dao.insertBuilding(BuildingEntity(type = type.name, x = x, y = y, createdAtMs = nowMs)))
    }

    suspend fun repair(x: Int, y: Int, nowMs: Long): PlaceCheck = db.withTransaction {
        val (p, _, d) = islandState()
        val check = IslandRules.checkRepair(Tile(x, y), d, p.coins)
        if (check == PlaceCheck.OK) {
            spend(p, IslandRules.REPAIR_COST, "REPAIR", nowMs)
            dao.setTileDamaged(x, y, false)
        }
        check
    }

    suspend fun clearAll(nowMs: Long) {
        db.clearAllTables()
        ensureInitialized(nowMs)
    }
}
