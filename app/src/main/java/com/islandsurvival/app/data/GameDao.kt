package com.islandsurvival.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface GameDao {
    // Player
    @Query("SELECT * FROM player WHERE id = 1")
    suspend fun player(): PlayerEntity?

    @Query("SELECT * FROM player WHERE id = 1")
    fun observePlayer(): Flow<PlayerEntity?>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPlayer(p: PlayerEntity)

    @Update
    suspend fun updatePlayer(p: PlayerEntity)

    // Sessions
    @Insert
    suspend fun insertSession(s: FocusSessionEntity): Long

    @Update
    suspend fun updateSession(s: FocusSessionEntity)

    @Query("SELECT * FROM focus_session WHERE id = :id")
    suspend fun session(id: Long): FocusSessionEntity?

    @Query("SELECT * FROM focus_session WHERE id = :id")
    fun observeSession(id: Long): Flow<FocusSessionEntity?>

    @Query("SELECT * FROM focus_session WHERE status IN ('RUNNING','PAUSED') ORDER BY id DESC LIMIT 1")
    suspend fun activeSession(): FocusSessionEntity?

    @Query("SELECT * FROM focus_session WHERE status NOT IN ('RUNNING','PAUSED') AND settled = 0 ORDER BY id")
    suspend fun unsettledSessions(): List<FocusSessionEntity>

    @Query("SELECT * FROM focus_session WHERE settled = 1 ORDER BY id DESC LIMIT :limit")
    fun observeRecentSessions(limit: Int): Flow<List<FocusSessionEntity>>

    @Query("SELECT wallStartMs, status, effectiveMinutes, tag FROM focus_session WHERE settled = 1 ORDER BY wallStartMs")
    fun observeStatsRows(): Flow<List<StatsRow>>

    // Blocked apps
    @Query("SELECT * FROM blocked_app ORDER BY label")
    fun observeBlockedApps(): Flow<List<BlockedAppEntity>>

    @Query("SELECT * FROM blocked_app WHERE enabled = 1")
    suspend fun enabledBlockedApps(): List<BlockedAppEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBlockedApp(a: BlockedAppEntity)

    @Query("DELETE FROM blocked_app WHERE packageName = :pkg")
    suspend fun deleteBlockedApp(pkg: String)

    // Events
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEvent(e: FocusEventEntity): Long

    @Query("SELECT * FROM focus_event WHERE sessionId = :sessionId ORDER BY startMs")
    suspend fun events(sessionId: Long): List<FocusEventEntity>

    @Query("SELECT * FROM focus_event WHERE sessionId = :sessionId ORDER BY startMs")
    fun observeEvents(sessionId: Long): Flow<List<FocusEventEntity>>

    @Query("UPDATE focus_event SET penalized = 1 WHERE id = :id")
    suspend fun markPenalized(id: Long)

    @Query("SELECT * FROM focus_event WHERE id = :id")
    suspend fun event(id: Long): FocusEventEntity?

    @Query("UPDATE focus_event SET details = :details WHERE id = :id")
    suspend fun setEventDetails(id: Long, details: String?)

    @Query("SELECT COUNT(*) FROM ledger WHERE reason = :reason AND createdAtMs >= :fromMs")
    suspend fun countReasonSince(reason: String, fromMs: Long): Int

    // Island
    @Query("SELECT * FROM building ORDER BY y, x")
    fun observeBuildings(): Flow<List<BuildingEntity>>

    @Query("SELECT * FROM building")
    suspend fun buildings(): List<BuildingEntity>

    @Insert
    suspend fun insertBuilding(b: BuildingEntity): Long

    @Update
    suspend fun updateBuilding(b: BuildingEntity)

    @Query("DELETE FROM building WHERE id = :id")
    suspend fun deleteBuilding(id: Long)

    @Query("SELECT * FROM tile")
    fun observeTiles(): Flow<List<TileEntity>>

    @Query("SELECT * FROM tile")
    suspend fun tiles(): List<TileEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTiles(t: List<TileEntity>)

    @Query("UPDATE tile SET damaged = :damaged WHERE x = :x AND y = :y")
    suspend fun setTileDamaged(x: Int, y: Int, damaged: Boolean)

    // Ledger
    /** Returns -1 when the idempotency key already exists. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLedger(l: LedgerEntity): Long

    @Query("SELECT COUNT(*) FROM ledger WHERE idempotencyKey = :key")
    suspend fun ledgerKeyCount(key: String): Int

    @Query("SELECT delta FROM ledger WHERE idempotencyKey = :key LIMIT 1")
    suspend fun ledgerDelta(key: String): Int?

    /** 1.0.0: 副本 in the bag, by raid ([com.islandsurvival.app.domain.RaidItems]). */
    @Query("SELECT reason AS wire, SUM(delta) AS n FROM ledger WHERE currency = 'RAID_ITEM' GROUP BY reason")
    fun observeRaidStock(): kotlinx.coroutines.flow.Flow<List<RaidStockRow>>

    @Query("SELECT COALESCE(SUM(delta), 0) FROM ledger WHERE currency = 'RAID_TICKET'")
    fun observeRaidTickets(): kotlinx.coroutines.flow.Flow<Int>

    @Query("SELECT COALESCE(SUM(delta), 0) FROM ledger WHERE currency = 'RAID_TICKET'")
    suspend fun raidTickets(): Int

    @Query("SELECT COALESCE(SUM(delta), 0) FROM ledger WHERE currency = 'RAID_ITEM' AND reason = :wire")
    suspend fun raidStock(wire: String): Int

    @Query("SELECT idempotencyKey FROM ledger WHERE idempotencyKey LIKE :prefix || '%'")
    suspend fun ledgerKeysWithPrefix(prefix: String): List<String>

    @Query("DELETE FROM ledger WHERE idempotencyKey LIKE :prefix || '%'")
    suspend fun deleteLedgerWithPrefix(prefix: String)

    @Query("SELECT COUNT(*) FROM ledger WHERE (reason LIKE 'BUY_%' OR reason LIKE 'PLACE_%') AND createdAtMs >= :fromMs AND createdAtMs < :toMs")
    suspend fun placedBetween(fromMs: Long, toMs: Long): Int

    @Query("SELECT * FROM focus_session WHERE settled = 1 AND wallStartMs >= :fromMs AND wallStartMs < :toMs ORDER BY wallStartMs")
    suspend fun settledSessionsBetween(fromMs: Long, toMs: Long): List<FocusSessionEntity>

    @Query("SELECT COUNT(*) FROM focus_event WHERE sessionId = :sessionId AND type = :type")
    suspend fun eventCount(sessionId: Long, type: String): Int

    // Inventory
    @Query("SELECT * FROM inventory ORDER BY type")
    fun observeInventory(): Flow<List<InventoryEntity>>

    @Query("SELECT * FROM inventory WHERE type = :type")
    suspend fun inventory(type: String): InventoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInventory(e: InventoryEntity)

    @Query("UPDATE tile SET owned = 1 WHERE x = :x AND y = :y")
    suspend fun setTileOwned(x: Int, y: Int)

    @Query("UPDATE tile SET owned = 0 WHERE x = :x AND y = :y")
    suspend fun setTileUnowned(x: Int, y: Int)

    @Query("SELECT COUNT(*) FROM focus_session WHERE settled = 1 AND status IN ('COMPLETED', 'UNVERIFIED')")
    suspend fun countCompletedSessions(): Int

    /** Completed sessions of at least [minutes] focused minutes. */
    @Query("SELECT COUNT(*) FROM focus_session WHERE settled = 1 AND status IN ('COMPLETED', 'UNVERIFIED') AND effectiveMinutes >= :minutes")
    suspend fun countSessionsAtLeast(minutes: Int): Int

    /** 1.0.0: when every completed session started (days with focus, morning sessions). */
    @Query("SELECT wallStartMs FROM focus_session WHERE settled = 1 AND status IN ('COMPLETED', 'UNVERIFIED')")
    suspend fun completedStarts(): List<Long>

    @Query("SELECT COALESCE(SUM(effectiveMinutes), 0) FROM focus_session WHERE settled = 1 AND status IN ('COMPLETED', 'UNVERIFIED')")
    suspend fun completedMinutes(): Int

    @Query("SELECT type FROM inventory WHERE obtainedTotal > 0 OR count > 0")
    suspend fun obtainedTypes(): List<String>

    @Query("SELECT COALESCE(SUM(delta), 0) FROM ledger WHERE currency = :currency AND idempotencyKey LIKE :prefix || '%'")
    suspend fun ledgerSumWithPrefix(currency: String, prefix: String): Int

    @Query("SELECT COALESCE(SUM(delta), 0) FROM ledger WHERE currency = :currency AND createdAtMs >= :fromMs")
    suspend fun ledgerSumSince(currency: String, fromMs: Long): Int

    @Query("SELECT COUNT(*) FROM ledger WHERE reason LIKE :pattern")
    suspend fun countLedgerReason(pattern: String): Int

    @Query("SELECT COUNT(*) FROM ledger WHERE idempotencyKey = :key")
    suspend fun countLedgerKey(key: String): Int
}
