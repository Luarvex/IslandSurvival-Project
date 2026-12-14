package com.islandsurvival.app.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "player")
data class PlayerEntity(
    @PrimaryKey val id: Int = 1,
    val xp: Int,
    val hp: Int,
    val coins: Int,
    val createdAtMs: Long,
    val lastDailyBonusDate: String?,
    val focusCoinsDate: String?,
    val focusCoinsToday: Int,
    val emergencyDate: String?,
    val emergencyCountToday: Int,
    val lastDisasterAtMs: Long?,
    // v2: daily goal and streak
    @ColumnInfo(defaultValue = "60") val dailyGoalMinutes: Int = 60,
    @ColumnInfo(defaultValue = "0") val focusMinutesToday: Int = 0,
    @ColumnInfo(defaultValue = "0") val streakCount: Int = 0,
    @ColumnInfo(defaultValue = "0") val bestStreak: Int = 0,
    @ColumnInfo(defaultValue = "1") val restTickets: Int = 1,
    val streakDate: String? = null,
    // v3: territory
    @ColumnInfo(defaultValue = "3") val expansionFlags: Int = 3,
    // v4: diamonds and hunger
    @ColumnInfo(defaultValue = "0") val diamonds: Int = 0,
    @ColumnInfo(defaultValue = "0") val hunger: Int = 0,
    @ColumnInfo(defaultValue = "0") val hungerAtMs: Long = 0,
    @ColumnInfo(defaultValue = "0") val starveCarryMs: Long = 0,
    // v5: membership, rest tickets for hunger, Monday mine, coin boosts
    @ColumnInfo(defaultValue = "0") val subscriptionUntilMs: Long = 0,
    @ColumnInfo(defaultValue = "0") val restUntilMs: Long = 0,
    val mineDate: String? = null,
    @ColumnInfo(defaultValue = "0") val mineMinutes: Int = 0,
    @ColumnInfo(defaultValue = "0") val coinBoosts: Int = 0,
    // v6: buff items
    @ColumnInfo(defaultValue = "") val buffs: String = "",
    // v9: stall takings waiting to be collected
    @ColumnInfo(defaultValue = "0") val harvestCoins: Int = 0,
    // v10: permanent bonuses from the monthly pass
    @ColumnInfo(defaultValue = "0") val maxHpBonus: Int = 0,
    @ColumnInfo(defaultValue = "0") val hungerCapBonus: Int = 0,
)

@Entity(tableName = "focus_session", indices = [Index("status")])
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val targetMinutes: Int,
    val status: String,
    val wallStartMs: Long,
    val elapsedStartMs: Long,
    val bootCount: Int,
    val pausedTotalMs: Long,
    val pauseCount: Int,
    val pauseStartElapsedMs: Long?,
    val pauseStartWallMs: Long?,
    /** "start-end;start-end" in wall ms. */
    val pausesWall: String,
    val endWallMs: Long?,
    val activeMsAtEnd: Long?,
    val crossedReboot: Boolean,
    val clockChanged: Boolean,
    val emergencyReason: String?,
    // Settlement outcome (filled once, idempotently).
    val settled: Boolean = false,
    val monitoringAvailable: Boolean? = null,
    val effectiveMinutes: Int? = null,
    val xpGained: Int? = null,
    val coinsGained: Int? = null,
    val hpDelta: Int? = null,
    val disaster: Boolean = false,
    /** Newline separated user-facing notes. */
    val notes: String? = null,
    /** v8: what the session was for ([com.islandsurvival.app.domain.FocusTag] name), null = untagged. */
    val tag: String? = null,
)

/** The columns the statistics page needs from a settled session. */
data class StatsRow(
    val wallStartMs: Long,
    val status: String,
    val effectiveMinutes: Int?,
    val tag: String?,
)

@Entity(tableName = "blocked_app")
data class BlockedAppEntity(
    @PrimaryKey val packageName: String,
    val label: String,
    val enabled: Boolean = true,
)

@Entity(
    tableName = "focus_event",
    indices = [Index(value = ["sessionId", "type", "packageName", "startMs"], unique = true)],
)
data class FocusEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    /** VIOLATION for now; room for PERMISSION_REVOKED etc. */
    val type: String,
    val packageName: String,
    val startMs: Long,
    val endMs: Long,
    val confidence: String,
    val penalized: Boolean = false,
    val details: String? = null,
)

@Entity(tableName = "building")
data class BuildingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val x: Int,
    val y: Int,
    val createdAtMs: Long,
    /** v7: drawn mirrored left-right. */
    @ColumnInfo(defaultValue = "0") val flipped: Boolean = false,
)

@Entity(tableName = "tile", primaryKeys = ["x", "y"])
data class TileEntity(
    val x: Int,
    val y: Int,
    val terrain: String = "GRASS",
    val damaged: Boolean = false,
    // v3: tiles outside the territory existed too, unowned. v4 stores owned tiles only.
    @ColumnInfo(defaultValue = "1") val owned: Boolean = true,
)

/** Append-only ledger. The unique idempotency key prevents double rewards. */
@Entity(tableName = "ledger", indices = [Index(value = ["idempotencyKey"], unique = true)])
data class LedgerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val currency: String,
    val delta: Int,
    val reason: String,
    val sessionId: Long?,
    val idempotencyKey: String,
    val createdAtMs: Long,
)

/** v2: decorations owned but not placed (daily chest, streak milestones). */
@Entity(tableName = "inventory")
data class InventoryEntity(
    @PrimaryKey val type: String,
    val count: Int,
    val obtainedTotal: Int,
)

/** 1.0.0: one raid's count in the bag (ledger rows summed, [GameDao.observeRaidStock]). */
data class RaidStockRow(val wire: String, val n: Int)
