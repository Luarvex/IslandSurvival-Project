package com.islandrebirth.app.data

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
}
