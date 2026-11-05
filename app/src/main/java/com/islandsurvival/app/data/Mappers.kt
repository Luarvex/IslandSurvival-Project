package com.islandsurvival.app.data

import com.islandsurvival.app.domain.BuildingType
import com.islandsurvival.app.domain.Buffs
import com.islandsurvival.app.domain.Confidence
import com.islandsurvival.app.domain.FocusSession
import com.islandsurvival.app.domain.FocusStatus
import com.islandsurvival.app.domain.HungerState
import com.islandsurvival.app.domain.PauseInterval
import com.islandsurvival.app.domain.PlacedBuilding
import com.islandsurvival.app.domain.PlayerState
import com.islandsurvival.app.domain.Streak
import com.islandsurvival.app.domain.Terrain
import com.islandsurvival.app.domain.WorldTile
import com.islandsurvival.app.domain.Violation
import java.time.LocalDate

private fun String?.toDate(): LocalDate? = this?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

fun PlayerEntity.toDomain() = PlayerState(
    xp = xp,
    hp = hp,
    coins = coins,
    createdAtMs = createdAtMs,
    lastDailyBonusDate = lastDailyBonusDate.toDate(),
    focusCoinsDate = focusCoinsDate.toDate(),
    focusCoinsToday = focusCoinsToday,
    emergencyDate = emergencyDate.toDate(),
    emergencyCountToday = emergencyCountToday,
    lastDisasterAtMs = lastDisasterAtMs,
    dailyGoalMinutes = dailyGoalMinutes,
    focusMinutesToday = focusMinutesToday,
    streak = Streak(count = streakCount, best = bestStreak, restTickets = restTickets, lastDate = streakDate.toDate()),
    flags = expansionFlags,
    diamonds = diamonds,
    hunger = HungerState(hunger, hungerAtMs, starveCarryMs),
    subscriptionUntilMs = subscriptionUntilMs,
    restUntilMs = restUntilMs,
    mineDate = mineDate.toDate(),
    mineMinutes = mineMinutes,
    coinBoosts = coinBoosts,
    buffs = Buffs.decode(buffs),
    harvestCoins = harvestCoins,
    maxHpBonus = maxHpBonus,
    hungerCapBonus = hungerCapBonus,
)

fun PlayerState.toEntity() = PlayerEntity(
    xp = xp,
    hp = hp,
    coins = coins,
    createdAtMs = createdAtMs,
    lastDailyBonusDate = lastDailyBonusDate?.toString(),
    focusCoinsDate = focusCoinsDate?.toString(),
    focusCoinsToday = focusCoinsToday,
    emergencyDate = emergencyDate?.toString(),
    emergencyCountToday = emergencyCountToday,
    lastDisasterAtMs = lastDisasterAtMs,
    dailyGoalMinutes = dailyGoalMinutes,
    focusMinutesToday = focusMinutesToday,
    streakCount = streak.count,
    bestStreak = streak.best,
    restTickets = streak.restTickets,
    streakDate = streak.lastDate?.toString(),
    expansionFlags = flags,
    diamonds = diamonds,
    hunger = hunger.hunger,
    hungerAtMs = hunger.updatedAtMs,
    starveCarryMs = hunger.starveCarryMs,
    subscriptionUntilMs = subscriptionUntilMs,
    restUntilMs = restUntilMs,
    mineDate = mineDate?.toString(),
    mineMinutes = mineMinutes,
    coinBoosts = coinBoosts,
    buffs = Buffs.encode(buffs),
    harvestCoins = harvestCoins,
    maxHpBonus = maxHpBonus,
    hungerCapBonus = hungerCapBonus,
)

private fun encodePauses(p: List<PauseInterval>) = p.joinToString(";") { "${it.startWallMs}-${it.endWallMs}" }

private fun decodePauses(s: String): List<PauseInterval> = s.split(';').filter { it.isNotBlank() }.mapNotNull {
    val parts = it.split('-')
    val a = parts.getOrNull(0)?.toLongOrNull()
    val b = parts.getOrNull(1)?.toLongOrNull()
    if (a != null && b != null) PauseInterval(a, b) else null
}

fun FocusSessionEntity.toDomain() = FocusSession(
    id = id,
    targetMinutes = targetMinutes,
    status = FocusStatus.valueOf(status),
    wallStartMs = wallStartMs,
    elapsedStartMs = elapsedStartMs,
    bootCount = bootCount,
    pausedTotalMs = pausedTotalMs,
    pauseCount = pauseCount,
    pauseStartElapsedMs = pauseStartElapsedMs,
    pauseStartWallMs = pauseStartWallMs,
    pauses = decodePauses(pausesWall),
    endWallMs = endWallMs,
    activeMsAtEnd = activeMsAtEnd,
    crossedReboot = crossedReboot,
    clockChanged = clockChanged,
    emergencyReason = emergencyReason,
)

/** Copies timer state from the domain object onto an entity, keeping settlement columns. */
fun FocusSession.toEntity(base: FocusSessionEntity? = null): FocusSessionEntity {
    val e = base ?: FocusSessionEntity(
        targetMinutes = targetMinutes, status = status.name, wallStartMs = wallStartMs,
        elapsedStartMs = elapsedStartMs, bootCount = bootCount, pausedTotalMs = 0, pauseCount = 0,
        pauseStartElapsedMs = null, pauseStartWallMs = null, pausesWall = "", endWallMs = null,
        activeMsAtEnd = null, crossedReboot = false, clockChanged = false, emergencyReason = null,
    )
    return e.copy(
        id = id,
        targetMinutes = targetMinutes,
        status = status.name,
        wallStartMs = wallStartMs,
        elapsedStartMs = elapsedStartMs,
        bootCount = bootCount,
        pausedTotalMs = pausedTotalMs,
        pauseCount = pauseCount,
        pauseStartElapsedMs = pauseStartElapsedMs,
        pauseStartWallMs = pauseStartWallMs,
        pausesWall = encodePauses(pauses),
        endWallMs = endWallMs,
        activeMsAtEnd = activeMsAtEnd,
        crossedReboot = crossedReboot,
        clockChanged = clockChanged,
        emergencyReason = emergencyReason,
    )
}

fun BuildingEntity.toDomain(): PlacedBuilding? =
    runCatching { BuildingType.valueOf(type) }.getOrNull()?.let { PlacedBuilding(id, it, x, y, flipped) }

fun FocusEventEntity.toViolation() = Violation(packageName, startMs, endMs, Confidence.valueOf(confidence))

fun TileEntity.toWorldTile() = WorldTile(
    x = x,
    y = y,
    terrain = runCatching { Terrain.valueOf(terrain) }.getOrDefault(Terrain.GRASS),
    owned = owned,
    damaged = damaged,
)
