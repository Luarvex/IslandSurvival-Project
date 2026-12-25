package com.islandsurvival.app.data

import com.islandsurvival.app.domain.tr
import com.islandsurvival.app.domain.isFloor

import com.islandsurvival.app.domain.isAnimal

import androidx.room.withTransaction
import com.islandsurvival.app.domain.BuildingType
import com.islandsurvival.app.domain.Bundle
import com.islandsurvival.app.domain.BundleShop
import com.islandsurvival.app.domain.ClaimCheck
import com.islandsurvival.app.domain.ReleaseCheck
import com.islandsurvival.app.domain.Terrain
import com.islandsurvival.app.domain.Territory
import com.islandsurvival.app.domain.World
import com.islandsurvival.app.domain.WorldTile
import com.islandsurvival.app.domain.DailyQuests
import com.islandsurvival.app.domain.DailyRules
import com.islandsurvival.app.domain.DayDigest
import com.islandsurvival.app.domain.DriftLoot
import com.islandsurvival.app.domain.FocusStatus
import com.islandsurvival.app.domain.ComebackRules
import com.islandsurvival.app.domain.ComebackGift
import com.islandsurvival.app.domain.HungerState
import com.islandsurvival.app.domain.PassRuleKind
import com.islandsurvival.app.domain.PassSeason
import com.islandsurvival.app.domain.PassSeasons
import com.islandsurvival.app.domain.PassRulesEngine
import com.islandsurvival.app.domain.PassFocus
import com.islandsurvival.app.domain.StarterCell
import com.islandsurvival.app.domain.StarterPass
import com.islandsurvival.app.domain.StarterPassState
import com.islandsurvival.app.domain.AppealCheck
import com.islandsurvival.app.domain.Achievement
import com.islandsurvival.app.domain.AchievementRules
import com.islandsurvival.app.domain.AchievementStats
import com.islandsurvival.app.domain.LevelRewards
import com.islandsurvival.app.domain.LevelScale
import com.islandsurvival.app.domain.LevelUpGift
import com.islandsurvival.app.domain.Islander
import com.islandsurvival.app.domain.AppealRules
import com.islandsurvival.app.domain.FocusTag
import com.islandsurvival.app.domain.SessionRecord
import com.islandsurvival.app.domain.HungerRules
import com.islandsurvival.app.domain.Defense
import com.islandsurvival.app.domain.HpRules
import com.islandsurvival.app.domain.Contribution
import com.islandsurvival.app.domain.FriendGift
import com.islandsurvival.app.domain.GiftKind
import com.islandsurvival.app.domain.Wildfire
import com.islandsurvival.app.domain.BuildingCategory
import com.islandsurvival.app.domain.BuffType
import com.islandsurvival.app.domain.Buffs
import com.islandsurvival.app.domain.EconomyRules
import com.islandsurvival.app.domain.StreakRules
import com.islandsurvival.app.domain.Subscription
import com.islandsurvival.app.domain.MonthlyPass
import com.islandsurvival.app.domain.PassGift
import com.islandsurvival.app.domain.WeekDigest
import com.islandsurvival.app.domain.WeekSession
import com.islandsurvival.app.domain.WeeklyGoal
import com.islandsurvival.app.domain.WeeklyGoals
import java.time.YearMonth
import com.islandsurvival.app.domain.AdChestRules
import com.islandsurvival.app.domain.AdPrize
import com.islandsurvival.app.domain.AdPrizeKind
import com.islandsurvival.app.domain.NewbieRewards
import com.islandsurvival.app.domain.NewbieTask
import com.islandsurvival.app.domain.NewbieProgress
import com.islandsurvival.app.domain.ItemRules
import com.islandsurvival.app.domain.ItemCheck
import com.islandsurvival.app.domain.ItemKind
import com.islandsurvival.app.domain.ShopItem
import com.islandsurvival.app.domain.Progression
import com.islandsurvival.app.domain.QuestType
import com.islandsurvival.app.domain.SessionDigest
import com.islandsurvival.app.domain.FocusSession
import com.islandsurvival.app.domain.IslandRules
import com.islandsurvival.app.domain.PlaceCheck
import com.islandsurvival.app.domain.PlacedBuilding
import com.islandsurvival.app.domain.PlayerState
import com.islandsurvival.app.domain.Settlement
import com.islandsurvival.app.domain.Tile
import com.islandsurvival.app.domain.Violation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.distinctUntilChanged
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlin.random.Random


/** How far apart two reads of 免費取得's free 島主月卡 end may be and still be the same card. */
private const val FREE_CARD_SLACK_MS = 60 * 60_000L

class GameRepository(private val db: GameDatabase) {
    private val dao = db.dao()

    /**
     * 1.0.14 免費取得 (admins): coins, diamonds, flags, rest tickets and bag items read as plenty
     * and a free 島主月卡 is on, but spending never takes from the real numbers (gains still add
     * to them). The saved island keeps the player's real balances.
     */
    private val freeFlow = kotlinx.coroutines.flow.MutableStateFlow(false)
    var free: Boolean
        get() = freeFlow.value
        set(v) { freeFlow.value = v }

    /** What the game sees: the real row, plus the 免費取得 headroom when it's on. */
    private fun virtual(e: PlayerEntity, nowMs: Long = System.currentTimeMillis()): PlayerEntity = if (!free) e else e.copy(
        coins = e.coins + com.islandsurvival.app.domain.AdminRules.AMOUNT,
        diamonds = e.diamonds + com.islandsurvival.app.domain.AdminRules.AMOUNT,
        expansionFlags = e.expansionFlags + com.islandsurvival.app.domain.AdminRules.AMOUNT,
        restTickets = StreakRules.MAX_TICKETS,
        subscriptionUntilMs = maxOf(e.subscriptionUntilMs, nowMs + com.islandsurvival.app.domain.AdminRules.MEMBER_DAYS * 86_400_000L),
    )

    /** Writes the player row; with 免費取得 on, only what was gained reaches the real numbers. */
    private suspend fun savePlayer(e: PlayerEntity) {
        val real = if (free) dao.player() else null
        if (real == null) return dao.updatePlayer(e)
        val v = virtual(real)
        fun gained(written: Int, seen: Int, was: Int) = was + (written - seen).coerceAtLeast(0)
        dao.updatePlayer(
            e.copy(
                coins = gained(e.coins, v.coins, real.coins),
                diamonds = gained(e.diamonds, v.diamonds, real.diamonds),
                expansionFlags = gained(e.expansionFlags, v.expansionFlags, real.expansionFlags),
                restTickets = gained(e.restTickets, v.restTickets, real.restTickets).coerceAtMost(StreakRules.MAX_TICKETS),
                // 1.0.15: the free card's end moves with the clock (read time + 30 days), so the one
                // read a moment ago is a few ms off this one; it counts as untouched within an hour
                // (real changes are whole days). Comparing exactly wrote the free card into the real
                // row whenever a millisecond passed between reading and saving.
                subscriptionUntilMs = if (kotlin.math.abs(e.subscriptionUntilMs - v.subscriptionUntilMs) < FREE_CARD_SLACK_MS) real.subscriptionUntilMs else e.subscriptionUntilMs,
            ),
        )
    }

    /** Bag items 免費取得 shows (flags and rest tickets live on the player row). */
    private fun freeItem(item: ShopItem) = free && item.kind != ItemKind.FLAG && item.kind != ItemKind.REST

    val player: Flow<PlayerState> = kotlinx.coroutines.flow.combine(dao.observePlayer().filterNotNull(), freeFlow) { e, _ -> virtual(e).toDomain() }
    // Mapped off the main thread, and only passed on when something really changed (the map
    // redraws its recorded layer for every new list).
    val buildings: Flow<List<PlacedBuilding>> = dao.observeBuildings().map { list -> list.mapNotNull { it.toDomain() } }
        .flowOn(kotlinx.coroutines.Dispatchers.Default).distinctUntilChanged()
    val damagedTiles: Flow<Set<Tile>> = dao.observeTiles().map { t -> t.filter { it.damaged && it.owned }.map { Tile(it.x, it.y) }.toSet() }
    /** The territory (owned tiles only; the rest of the world is derived from coordinates). */
    val world: Flow<List<WorldTile>> = dao.observeTiles().map { list -> list.filter { it.owned }.map { it.toWorldTile() } }
        .flowOn(kotlinx.coroutines.Dispatchers.Default).distinctUntilChanged()
    val blockedApps: Flow<List<BlockedAppEntity>> = dao.observeBlockedApps()
    val inventory: Flow<Map<BuildingType, Int>> = dao.observeInventory().map { list ->
        list.mapNotNull { e -> runCatching { BuildingType.valueOf(e.type) }.getOrNull()?.let { it to e.count } }.toMap()
    }
    /** The bag: consumables bought in the item shop or received as gifts. */
    val items: Flow<Map<ShopItem, Int>> = kotlinx.coroutines.flow.combine(dao.observeInventory(), freeFlow) { list, _ ->
        val real = list.mapNotNull { e -> ShopItem.fromKey(e.type)?.let { it to e.count } }.toMap()
        if (!free) real else ShopItem.entries.filter { freeItem(it) }.associateWith { (real[it] ?: 0) + com.islandsurvival.app.domain.AdminRules.ITEMS } + real.filterKeys { !freeItem(it) }
    }
    fun recentSessions(limit: Int = 20) = dao.observeRecentSessions(limit)
    fun observeSession(id: Long) = dao.observeSession(id)
    fun observeEvents(sessionId: Long) = dao.observeEvents(sessionId)

    /**
     * A new island the first time (player row, the starting land and the hut). Also mends a
     * database where the player row or the land went missing (say, a clear cut short): only
     * what is missing is added, so whatever is still there (buildings, bag, records) stays.
     */
    suspend fun ensureInitialized(nowMs: Long) = db.withTransaction {
        if (dao.player() == null) dao.insertPlayer(PlayerState.new(nowMs).toEntity())
        if (dao.tiles().isEmpty()) {
            dao.insertTiles(IslandRules.allTiles().map { TileEntity(it.x, it.y) })
            if (dao.buildings().isEmpty()) {
                val hut = IslandRules.HUT_START
                dao.insertBuilding(BuildingEntity(type = BuildingType.HUT.name, x = hut.x, y = hut.y, createdAtMs = nowMs))
            }
        }
    }

    /**
     * The player row. It exists from the first start on ([ensureInitialized]); if it is ever
     * missing, a fresh one is put back (insert-or-ignore on the one fixed id, so never a second
     * row) instead of the app crashing, and the rest of the island is left as it is.
     */
    private suspend fun player(): PlayerEntity = virtual(
        dao.player() ?: run {
            dao.insertPlayer(PlayerState.new(System.currentTimeMillis()).toEntity())
            dao.player() ?: error("player row missing")
        },
    )

    suspend fun currentPlayer(): PlayerState? = dao.player()?.let { virtual(it) }?.toDomain()

    // ---- Focus sessions -------------------------------------------------------------------

    suspend fun activeSession(): FocusSession? = dao.activeSession()?.toDomain()

    /** Diamonds a settled session paid (a 星期一礦坑 run's dig). */
    suspend fun sessionDiamonds(id: Long): Int = dao.ledgerSumWithPrefix("DIAMONDS", "settle:$id:DIAMONDS")

    /** The session is a 星期一礦坑 run (0.80.21). */
    suspend fun isMineSession(id: Long): Boolean = com.islandsurvival.app.domain.MineRules.isMine(dao.session(id)?.tag)

    suspend fun unsettledSessions(): List<FocusSession> = dao.unsettledSessions().map { it.toDomain() }

    suspend fun insertSession(s: FocusSession, label: com.islandsurvival.app.domain.FocusLabel? = null, tag: String? = null): Long =
        dao.insertSession(s.toEntity().copy(tag = tag ?: label?.key))

    /** Starts this Monday's one mine run: the try is used from now on, whatever happens. */
    suspend fun startMine(s: FocusSession, today: LocalDate, label: com.islandsurvival.app.domain.FocusLabel? = null): Long? = db.withTransaction {
        val p = player().toDomain()
        if (!com.islandsurvival.app.domain.MineRules.isOpen(today) || p.mineTried(today)) return@withTransaction null
        savePlayer(p.copy(mineDate = today, mineMinutes = 0).toEntity())
        dao.insertSession(s.toEntity().copy(tag = com.islandsurvival.app.domain.MineRules.tag(label)))
    }

    /** Every settled session for the statistics page; minutes only count for completed ones. */
    val sessionRecords: Flow<List<SessionRecord>> = dao.observeStatsRows().map { rows ->
        rows.map { r ->
            val completed = r.status == FocusStatus.COMPLETED.name || r.status == FocusStatus.UNVERIFIED.name
            val label = com.islandsurvival.app.domain.FocusLabel.parse(r.tag)
            SessionRecord(r.wallStartMs, if (completed) r.effectiveMinutes ?: 0 else 0, completed, label?.tag, label?.sub)
        }
    }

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
        zone: ZoneId = ZoneId.systemDefault(),
        bondLevel: Int = 0,
        live: com.islandsurvival.app.domain.LiveBoost = com.islandsurvival.app.domain.LiveBoost(),
        seal: com.islandsurvival.app.domain.SealBoost = com.islandsurvival.app.domain.SealBoost(),
        studyRoom: Boolean = false,
        expUi: com.islandsurvival.app.domain.ExpUi? = null,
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
        val player = player().toDomain()
        val tiles = dao.tiles()
        val result = if (com.islandsurvival.app.domain.Exp.on) com.islandsurvival.app.domain.ExpSettlement.compute(
            session, storedEvents.map { it.toViolation() }, monitoringAvailable, player, today, nowMs, expUi ?: com.islandsurvival.app.domain.Exp.ui,
        ) else Settlement.compute(
            session = session,
            violations = storedEvents.map { it.toViolation() },
            monitoringAvailable = monitoringAvailable,
            player = player,
            today = today,
            nowMs = nowMs,
            damagedTiles = tiles.filter { it.damaged && it.owned }.map { Tile(it.x, it.y) },
            intactTiles = tiles.filter { !it.damaged && it.owned }.map { Tile(it.x, it.y) },
            random = Random(sessionId * 31 + session.wallStartMs),
            hasFireCharm = itemCount(ShopItem.FIRE_CHARM) > 0,
            lights = dao.buildings().mapNotNull { it.toDomain() }.count { BuildingCategory.glowsAtNight(it.type) },
            prosperity = com.islandsurvival.app.domain.Prosperity.bonusFor(dao.buildings().mapNotNull { it.toDomain()?.type }, tiles.count { it.owned }),
            zone = zone,
            bond = com.islandsurvival.app.domain.BondRules.buff(bondLevel),
            mine = com.islandsurvival.app.domain.MineRules.isMine(entity.tag),
            live = live,
            seal = seal,
            studyRoom = studyRoom,
            defenseLand = com.islandsurvival.app.domain.Defense.of(dao.buildings().mapNotNull { it.toDomain()?.type }, tiles.count { it.owned }),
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
        // 1.0.0: sessions with the seal / study-room bonus, counted for achievements.
        if (result.sealApplied) dao.insertLedger(LedgerEntity(currency = "STAT", delta = 0, reason = "SEALED", sessionId = sessionId, idempotencyKey = "stat:sealed:$sessionId", createdAtMs = nowMs))
        if (result.roomApplied) dao.insertLedger(LedgerEntity(currency = "STAT", delta = 0, reason = "STUDY_ROOM", sessionId = sessionId, idempotencyKey = "stat:room:$sessionId", createdAtMs = nowMs))
        // Stalls fill their bars from completed sessions (read back in stalls(), nothing to store here).
        val np = result.newPlayer
        result.gameOver?.let { pendingGameOver = it }
        savePlayer(np.toEntity())
        // Level-up gifts, once per level ever.
        val levelNotes = grantLevelUps(player.xp, np.xp, player.createdAtMs, nowMs) +
            if (com.islandsurvival.app.domain.Exp.on) emptyList() else listOfNotNull(awardPassFocus(today, session.wallStartMs, (np.focusMinutesToday - player.rolledTo(today).focusMinutesToday).coerceAtLeast(0), np.focusMinutesToday, sessionId, nowMs, live.passPercent, zone).takeIf { it > 0 }?.let { tr("通行證點數 +$it", "Pass points +$it") })
        if (result.charmUsed) addItem(ShopItem.FIRE_CHARM, -1)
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
            notes = (levelNotes + result.notes).joinToString("\n"),
        )
        dao.updateSession(settled)
        settled
    }

    /** Real-money purchases made so far (each grants under one `purchase:<token>` key). */
    suspend fun paidPurchases(): Int =
        dao.ledgerKeysWithPrefix("purchase:").count { ':' !in it.removePrefix("purchase:") }

    /** Level-ups from settlements not yet celebrated on screen. */
    @Volatile private var pendingLevelUps: List<LevelUpGift> = emptyList()

    /**
     * Gives the gifts of every level reached between [fromXp] and [toXp] (once per level ever)
     * and queues them for the level-up animation. Returns one line per level for the result page.
     */
    private suspend fun grantLevelUps(fromXp: Int, toXp: Int, createdAtMs: Long, nowMs: Long): List<String> {
        val notes = mutableListOf<String>()
        val gifts = mutableListOf<LevelUpGift>()
        // 島主月卡 members get a little more of everything.
        val member = player().toDomain().subscribed(nowMs)
        for (level in LevelRewards.reached(fromXp, toXp)) {
            // The research build: flags only, so coins come only from focusing.
            val g = LevelRewards.gift(level, createdAtMs, member).let { if (com.islandsurvival.app.domain.Exp.on) it.copy(coins = 0, items = emptyList(), diamonds = 0, maxHp = 0, hungerCap = 0) else it }
            if (addCoins(g.coins, "LEVEL_UP", LevelRewards.key(level), nowMs)) {
                addFlags(g.flags, "LEVEL_UP", "${LevelRewards.key(level)}:flag", nowMs)
                note("DIAMONDS", g.diamonds, "LEVEL_UP", "${LevelRewards.key(level)}:d", nowMs)
                g.items.forEach { (item, n) -> addItem(item, n) }
                val p = player().toDomain()
                savePlayer(
                    p.copy(
                        diamonds = p.diamonds + g.diamonds,
                        // The extra max HP comes filled in.
                        maxHpBonus = p.maxHpBonus + g.maxHp,
                        hp = p.hp + g.maxHp,
                        hungerCapBonus = p.hungerCapBonus + g.hungerCap,
                    ).toEntity(),
                )
                notes += tr("升到 Lv $level：", "Reached Lv $level: ") + LevelRewards.lines(g).joinToString(tr("、", ", "))
                gifts += g
            }
        }
        if (gifts.isNotEmpty()) pendingLevelUps = pendingLevelUps + gifts
        return notes
    }

    fun takeLevelUps(): List<LevelUpGift> = pendingLevelUps.also { pendingLevelUps = emptyList() }

    /** The last Game Over ([com.islandsurvival.app.domain.GameOverRules]) not yet shown on screen. */
    @Volatile private var pendingGameOver: com.islandsurvival.app.domain.GameOver? = null

    fun takeGameOver(): com.islandsurvival.app.domain.GameOver? = pendingGameOver.also { pendingGameOver = null }

    // ---- Village: stalls, islanders, achievements ----------------------------------------

    private suspend fun placedOf(category: BuildingCategory): Int =
        dao.buildings().mapNotNull { it.toDomain() }.count { BuildingCategory.of(it.type) == category }

    suspend fun stallCount(): Int = placedOf(BuildingCategory.STALL)

    suspend fun houseCount(): Int = placedOf(BuildingCategory.HOUSE)

    /** One stall on the island and its bar ([com.islandsurvival.app.domain.StallRules]). */
    data class StallState(
        val id: Long, val type: BuildingType, val x: Int, val y: Int, val open: Boolean, val minutes: Int,
        /** Stalls of this kind on the island (1.0.0: 同款加成, more pays more). */
        val sameKind: Int = 1,
    ) {
        val fill: Int get() = com.islandsurvival.app.domain.StallRules.minutesToFill(type)
        val progress: Float get() = com.islandsurvival.app.domain.StallRules.progress(type, minutes)
        val ready: Boolean get() = open && com.islandsurvival.app.domain.StallRules.ready(type, minutes)
        val bonusPercent: Int get() = com.islandsurvival.app.domain.StallRules.sameKindPercent(sameKind)
        val reward: Int get() = com.islandsurvival.app.domain.StallRules.reward(type, sameKind)
    }

    /**
     * Every stall on the island, the earliest placed first. Only the first
     * [com.islandsurvival.app.domain.StallRules.slots] are [StallState.open]; their bars hold the
     * completed focus minutes since they were placed or last did business (capped at full).
     */
    suspend fun stalls(): List<StallState> {
        val placed = dao.buildings().filter { b -> runCatching { BuildingType.valueOf(b.type) }.getOrNull()?.let { BuildingCategory.of(it) == BuildingCategory.STALL } == true }
            .sortedBy { it.id }
        if (placed.isEmpty()) return emptyList()
        val slots = com.islandsurvival.app.domain.StallRules.slots(dao.tiles().count { it.owned })
        val lastRound = dao.ledgerKeysWithPrefix("stall:").mapNotNull { k ->
            val parts = k.split(':')
            if (parts.size == 3) parts[1].toLongOrNull()?.let { id -> parts[2].toLongOrNull()?.let { id to it } } else null
        }.groupBy({ it.first }, { it.second }).mapValues { (_, v) -> v.max() }
        val since = placed.minOf { maxOf(it.createdAtMs, lastRound[it.id] ?: 0L) }
        val sessions = dao.settledSessionsBetween(since, Long.MAX_VALUE)
            .filter { it.status == FocusStatus.COMPLETED.name || it.status == FocusStatus.UNVERIFIED.name }
        val kinds = placed.groupingBy { it.type }.eachCount()
        return placed.mapIndexed { i, b ->
            val type = BuildingType.valueOf(b.type)
            val start = maxOf(b.createdAtMs, lastRound[b.id] ?: 0L)
            val minutes = sessions.filter { it.wallStartMs >= start }.sumOf { it.effectiveMinutes ?: 0 }
            StallState(b.id, type, b.x, b.y, open = i < slots, minutes = minutes.coerceAtMost(com.islandsurvival.app.domain.StallRules.minutesToFill(type)), sameKind = kinds[b.type] ?: 1)
        }
    }

    /**
     * One round of business at stall [id] with a full bar: its coins plus the mini-game's
     * [bonusPercent] (capped). The bar starts over. Returns the coins paid, 0 when not ready.
     */
    suspend fun runStall(id: Long, bonusPercent: Int, nowMs: Long): Int = db.withTransaction {
        val st = stalls().firstOrNull { it.id == id } ?: return@withTransaction 0
        if (!st.ready) return@withTransaction 0
        val coins = com.islandsurvival.app.domain.StallGame.total(st.reward, bonusPercent)
        if (!addCoins(coins, "STALL", com.islandsurvival.app.domain.StallRules.key(id, nowMs), nowMs)) return@withTransaction 0
        coins
    }

    /** Another stall would be more than the land allows ([com.islandsurvival.app.domain.StallRules.slots]). */
    private suspend fun stallsFull(type: BuildingType, placed: List<PlacedBuilding>): Boolean =
        BuildingCategory.of(type) == BuildingCategory.STALL &&
            placed.count { BuildingCategory.of(it.type) == BuildingCategory.STALL } >= com.islandsurvival.app.domain.StallRules.slots(ownedLand().size)

    /** Takings left in the old till (before progress bars): paid out once. Returns how many. */
    suspend fun cashOldTill(nowMs: Long): Int = db.withTransaction {
        val p = player().toDomain()
        val amount = p.harvestCoins
        if (amount <= 0) return@withTransaction 0
        dao.insertLedger(
            LedgerEntity(currency = "COINS", delta = amount, reason = "HARVEST", sessionId = null,
                idempotencyKey = "harvest:$nowMs", createdAtMs = nowMs),
        )
        savePlayer(p.copy(coins = p.coins + amount, harvestCoins = 0).toEntity())
        amount
    }

    suspend fun islanderClaimed(today: LocalDate): Set<String> = dao.ledgerKeysWithPrefix("islander:$today:").toSet()

    /** An islander's request for [today] is done: their reward, once. */
    suspend fun claimIslander(who: Islander, today: LocalDate, nowMs: Long): Boolean = db.withTransaction {
        if (who !in Islander.livingWith(houseCount())) return@withTransaction false
        if (!DailyQuests.progress(Islander.requestFor(who, today), dayDigest(today)).done) return@withTransaction false
        val key = Islander.key(who, today)
        val ok = addCoins(who.coins, "ISLANDER_${who.name}", key, nowMs)
        if (ok && who.flags > 0) addFlags(who.flags, "ISLANDER_${who.name}", "$key:flag", nowMs)
        ok
    }

    suspend fun achievementStats(): AchievementStats {
        val p = player().toDomain()
        val owned = dao.obtainedTypes().toSet() + dao.buildings().map { it.type }
        val placed = dao.buildings().mapNotNull { it.toDomain()?.type }
        val collection = owned.mapNotNull { runCatching { BuildingType.valueOf(it) }.getOrNull() }.count { AchievementRules.collectible(it) }
        val (focusDays, morning) = AchievementRules.fromStarts(dao.completedStarts(), ZoneId.systemDefault())
        return AchievementStats(
            minutes = dao.completedMinutes(),
            sessions = dao.countCompletedSessions(),
            bestStreak = maxOf(p.streak.best, p.streak.count),
            level = Progression.levelFor(p.xp),
            land = dao.tiles().count { it.owned },
            collection = collection,
            longSessions = dao.countSessionsAtLeast(60),
            // Buildings standing on the island: not floors, animals or the hut.
            buildings = placed.count { !it.isFloor && !it.isAnimal && it != BuildingType.HUT },
            animals = placed.count { it.isAnimal },
            // Each round of business serves StallGame.ROUNDS customers ("stall:<id>:<time>");
            // the test builds before progress bars wrote one key per customer.
            customers = dao.ledgerKeysWithPrefix("stall:").sumOf { if (it.count { c -> c == ':' } == 2) com.islandsurvival.app.domain.StallGame.ROUNDS else 1 },
            quests = dao.ledgerKeysWithPrefix("quest:").count { !it.endsWith(":all") },
            focusDays = focusDays,
            studyRoom = dao.ledgerKeysWithPrefix("stat:room:").size,
            sealed = dao.ledgerKeysWithPrefix("stat:sealed:").size,
            morning = morning,
        )
    }

    /** Building types ever obtained or placed (for the collection book). */
    suspend fun collectedTypes(): Set<BuildingType> =
        (dao.obtainedTypes().toSet() + dao.buildings().map { it.type })
            .mapNotNull { runCatching { BuildingType.valueOf(it) }.getOrNull() }.toSet()

    suspend fun claimedAchievements(): Set<String> = dao.ledgerKeysWithPrefix("ach:").toSet()

    suspend fun claimAchievement(a: Achievement, nowMs: Long): Boolean = db.withTransaction {
        if (!AchievementRules.reached(a, achievementStats())) return@withTransaction false
        val ok = addCoins(a.coins, "ACHIEVEMENT", a.key, nowMs)
        if (ok && a.diamonds > 0) {
            dao.insertLedger(
                LedgerEntity(currency = "DIAMONDS", delta = a.diamonds, reason = "ACHIEVEMENT", sessionId = null,
                    idempotencyKey = "${a.key}:diamonds", createdAtMs = nowMs),
            )
            val p = player().toDomain()
            savePlayer(p.copy(diamonds = p.diamonds + a.diamonds).toEntity())
        }
        ok
    }

    /** Appeals left in the current 7-day window. */
    suspend fun appealsLeft(nowMs: Long): Int =
        (AppealRules.PER_WEEK - dao.countReasonSince(AppealRules.LEDGER_REASON, nowMs - AppealRules.WINDOW_MS)).coerceAtLeast(0)

    /** Appeals a penalised violation: returns its HP (once per event, [AppealRules.PER_WEEK] per 7 days). */
    suspend fun appeal(eventId: Long, reason: AppealRules.Reason, nowMs: Long): Pair<AppealCheck, Int> = db.withTransaction {
        val e = dao.event(eventId)
        if (e == null || e.type != "VIOLATION" || !e.penalized) return@withTransaction AppealCheck.NOT_PENALIZED to 0
        if (dao.countLedgerKey(AppealRules.key(eventId)) > 0) return@withTransaction AppealCheck.ALREADY to 0
        if (!AppealRules.canAppeal(dao.countReasonSince(AppealRules.LEDGER_REASON, nowMs - AppealRules.WINDOW_MS))) {
            return@withTransaction AppealCheck.LIMIT to 0
        }
        val penalized = dao.events(e.sessionId).filter { it.type == "VIOLATION" && it.penalized }.sortedBy { it.startMs }
        val k = penalized.indexOfFirst { it.id == eventId } + 1
        val p = player().toDomain()
        val refund = AppealRules.refund(k.coerceAtLeast(1), p.hp, p.maxHp())
        dao.insertLedger(
            LedgerEntity(currency = "HP", delta = refund, reason = AppealRules.LEDGER_REASON, sessionId = e.sessionId,
                idempotencyKey = AppealRules.key(eventId), createdAtMs = nowMs),
        )
        if (refund > 0) savePlayer(p.copy(hp = p.hp + refund).toEntity())
        dao.setEventDetails(eventId, AppealRules.details(reason))
        AppealCheck.OK to refund
    }

    // ---- Island building ------------------------------------------------------------------

    private suspend fun islandState(): Triple<PlayerState, List<PlacedBuilding>, Set<Tile>> {
        val p = player().toDomain()
        val b = dao.buildings().mapNotNull { it.toDomain() }
        val d = dao.tiles().filter { it.damaged }.map { Tile(it.x, it.y) }.toSet()
        return Triple(p, b, d)
    }

    private suspend fun ownedLand(): Set<Tile> = dao.tiles().filter { it.owned }.map { Tile(it.x, it.y) }.toSet()

    private suspend fun spend(p: PlayerState, amount: Int, reason: String, nowMs: Long) {
        if (amount == 0) return
        dao.insertLedger(
            LedgerEntity(currency = "COINS", delta = -amount, reason = reason, sessionId = null,
                idempotencyKey = "build:${UUID.randomUUID()}", createdAtMs = nowMs),
        )
        savePlayer(p.copy(coins = p.coins - amount).toEntity())
    }

    private suspend fun spendDiamonds(p: PlayerState, amount: Int, reason: String, nowMs: Long) {
        dao.insertLedger(
            LedgerEntity(currency = "DIAMONDS", delta = -amount, reason = reason, sessionId = null,
                idempotencyKey = "diamond:${UUID.randomUUID()}", createdAtMs = nowMs),
        )
        savePlayer(p.copy(diamonds = p.diamonds - amount).toEntity())
    }

    /** Adds purchased coins once per purchase token. */
    suspend fun grantCoins(amount: Int, purchaseToken: String, nowMs: Long): Boolean =
        db.withTransaction { addCoins(amount, "PURCHASE", "purchase:$purchaseToken", nowMs) }

    /** The sleep-mode reward for the night ending on [night], once. */
    suspend fun claimSleepReward(night: LocalDate, coins: Int, nowMs: Long): Boolean =
        db.withTransaction { addCoins(coins, "SLEEP", "sleep:$night", nowMs) }

    suspend fun sleepClaimed(night: LocalDate): Boolean = dao.countLedgerKey("sleep:$night") > 0

    /** Adds purchased diamonds once per purchase token (for the future payment integration). */
    suspend fun grantDiamonds(amount: Int, purchaseToken: String, nowMs: Long): Boolean = db.withTransaction {
        val id = dao.insertLedger(
            LedgerEntity(currency = "DIAMONDS", delta = amount, reason = "PURCHASE", sessionId = null,
                idempotencyKey = "purchase:$purchaseToken", createdAtMs = nowMs),
        )
        if (id == -1L) return@withTransaction false
        val p = player().toDomain()
        savePlayer(p.copy(diamonds = p.diamonds + amount).toEntity())
        true
    }

    /**
     * 限時活動「儲值鑽石加贈」(1.0.0): [amount] extra diamonds for top-up [purchaseToken], once.
     * Keyed with the purchase, so the admin site counts it with (and revokes it with) the purchase.
     */
    suspend fun grantDiamondBonus(amount: Int, purchaseToken: String, nowMs: Long): Boolean = db.withTransaction {
        if (amount <= 0) return@withTransaction false
        val id = dao.insertLedger(
            LedgerEntity(currency = "DIAMONDS", delta = amount, reason = "LIVE_BONUS", sessionId = null,
                idempotencyKey = "purchase:$purchaseToken:bonus", createdAtMs = nowMs),
        )
        if (id == -1L) return@withTransaction false
        val p = player().toDomain()
        savePlayer(p.copy(diamonds = p.diamonds + amount).toEntity())
        true
    }

    /** Finished focus sessions (completed or unverified), for [com.islandsurvival.app.domain.ReviewRules]. */
    suspend fun completedSessions(): Int = dao.countCompletedSessions()

    /** How many times this island has bought [bundle]. */
    suspend fun bundlesBought(bundle: Bundle): Int = dao.countLedgerReason(bundle.ledgerReason)

    /**
     * Grants everything in [bundle] once per purchase token, and only while under its limit.
     * Returns false (and grants nothing) for a repeated token or a sold-out bundle.
     */
    suspend fun grantBundle(bundle: Bundle, purchaseToken: String, nowMs: Long): Boolean = db.withTransaction {
        if (!BundleShop.canBuy(bundle, dao.countLedgerReason(bundle.ledgerReason))) return@withTransaction false
        val id = dao.insertLedger(
            LedgerEntity(currency = "BUNDLE", delta = 1, reason = bundle.ledgerReason, sessionId = null,
                idempotencyKey = "purchase:$purchaseToken", createdAtMs = nowMs),
        )
        if (id == -1L) return@withTransaction false
        if (bundle.flags > 0) note("FLAG", bundle.flags, "PURCHASE", "purchase:$purchaseToken:f", nowMs)
        if (bundle.coins > 0) addCoins(bundle.coins, "PURCHASE", "purchase:$purchaseToken:coins", nowMs)
        if (bundle.diamonds > 0) {
            dao.insertLedger(
                LedgerEntity(currency = "DIAMONDS", delta = bundle.diamonds, reason = "PURCHASE", sessionId = null,
                    idempotencyKey = "purchase:$purchaseToken:diamonds", createdAtMs = nowMs),
            )
        }
        val p = player().toDomain()
        savePlayer(
            p.copy(
                diamonds = p.diamonds + bundle.diamonds,
                flags = p.flags + bundle.flags,
                streak = StreakRules.addTickets(p.streak, bundle.restTickets),
            ).toEntity(),
        )
        bundle.items.forEach { (item, n) -> giveItem(item, n) }
        true
    }

    data class HungerResult(val hpLoss: Int, val burned: List<Tile>, val gameOver: com.islandsurvival.app.domain.GameOver? = null)

    /**
     * Applies hunger up to [nowMs]: starving costs HP, and HP reaching 0 sends the wildfire.
     * Safe to call often (on resume, every minute); time is only consumed once.
     */
    /**
     * Brings HP above the level's max down to it. Saves from 0.28.0–0.29.1 (max HP 60 at Lv1)
     * would otherwise show "HP 60/50" until their next settlement. True when HP changed.
     */
    suspend fun clampHpToMax(): Boolean = db.withTransaction {
        val p = dao.player()?.let { virtual(it) }?.toDomain() ?: return@withTransaction false
        val max = p.maxHp()
        if (p.hp <= max) return@withTransaction false
        savePlayer(p.copy(hp = max).toEntity())
        true
    }

    private val NEIGHBOR_MET = "neighbor:met"

    // ---- Island life (競賽版 0.80.0): the day's event, islanders' hearts ---------


    /**
     * 0.81.5: the gift for finishing tutorial chapter [n] — once per save, so replaying the
     * tutorial doesn't pay again. True if paid now.
     */
    suspend fun grantTutorialChapter(n: Int, reward: com.islandsurvival.app.domain.EventReward, nowMs: Long): Boolean = db.withTransaction {
        val key = "tutorial:chapter:$n"
        val first = dao.insertLedger(LedgerEntity(currency = "TUTORIAL", delta = 0, reason = "TUTORIAL_CHAPTER_$n", sessionId = null, idempotencyKey = key, createdAtMs = nowMs))
        if (first == -1L) return@withTransaction false
        if (reward.coins > 0) addCoins(reward.coins, "TUTORIAL_CHAPTER_$n", "$key:c", nowMs)
        if (reward.diamonds > 0) addDiamonds(reward.diamonds, "TUTORIAL_CHAPTER_$n", "$key:d", nowMs)
        if (reward.flags > 0) addFlags(reward.flags, "TUTORIAL_CHAPTER_$n", "$key:f", nowMs)
        reward.item?.let { item ->
            dao.insertLedger(LedgerEntity(currency = "ITEM", delta = reward.itemCount, reason = "TUTORIAL_${item.name}", sessionId = null, idempotencyKey = "$key:i", createdAtMs = nowMs))
            giveItem(item, reward.itemCount)
        }
        true
    }

    /**
     * 0.81.7: the reward for focusing together with [friendId] on [day] (the server said it's
     * theirs to take). Once per friend and day; returns what it paid (coins scaled to the
     * level), or null if already paid.
     */
    suspend fun grantCofocus(friendId: String, day: LocalDate, nowMs: Long): com.islandsurvival.app.domain.EventReward? = db.withTransaction {
        val rules = com.islandsurvival.app.domain.CoFocusRules
        val key = rules.key(friendId, day)
        val first = dao.insertLedger(LedgerEntity(currency = "COFOCUS", delta = 0, reason = "COFOCUS", sessionId = null, idempotencyKey = key, createdAtMs = nowMs))
        if (first == -1L) return@withTransaction null
        val r = rules.REWARD.scaled(Progression.levelFor(player().xp))
        if (r.coins > 0) addCoins(r.coins, "COFOCUS", "$key:c", nowMs)
        if (r.diamonds > 0) addDiamonds(r.diamonds, "COFOCUS", "$key:d", nowMs)
        r
    }

    private suspend fun addDiamonds(amount: Int, reason: String, key: String, nowMs: Long): Boolean {
        val id = dao.insertLedger(LedgerEntity(currency = "DIAMONDS", delta = amount, reason = reason, sessionId = null, idempotencyKey = key, createdAtMs = nowMs))
        if (id == -1L) return false
        val p = player().toDomain()
        savePlayer(p.copy(diamonds = p.diamonds + amount).toEntity())
        return true
    }

    // ---- 競賽版 0.80.3: thank-you gifts for feedback marked 已處理 -------------------------------

    /** Pays thank-you [messageId] once (the server hands each out once too). True if paid now. */
    suspend fun grantFeedbackThanks(messageId: Long, coins: Int, diamonds: Int, nowMs: Long): Boolean = db.withTransaction {
        val key = "fbthanks:$messageId"
        val first = dao.insertLedger(LedgerEntity(currency = "FEEDBACK", delta = 0, reason = "FEEDBACK_THANKS", sessionId = null, idempotencyKey = key, createdAtMs = nowMs))
        if (first == -1L) return@withTransaction false
        if (coins > 0) addCoins(coins, "FEEDBACK_THANKS", "$key:c", nowMs)
        if (diamonds > 0) addDiamonds(diamonds, "FEEDBACK_THANKS", "$key:d", nowMs)
        true
    }

    // ---- 競賽版 0.80.2: the daily login wheel ------------------------------------------------

    suspend fun wheelSpun(today: LocalDate): Boolean = dao.countLedgerKey(com.islandsurvival.app.domain.DailyWheel.key(today)) > 0

    /** The account already spun today (on another phone, or before a reset): noted here, nothing paid. */
    suspend fun markWheelSpun(today: LocalDate, nowMs: Long) {
        dao.insertLedger(LedgerEntity(currency = "WHEEL", delta = 0, reason = "WHEEL_ELSEWHERE", sessionId = null, idempotencyKey = com.islandsurvival.app.domain.DailyWheel.key(today), createdAtMs = nowMs))
    }

    /**
     * Today's spin: the prize is drawn and given in one go (closing the app mid-spin can't redraw
     * it). Returns the prize and the coins it paid (scaled to the level), or null if already spun.
     */
    suspend fun spinWheel(
        today: LocalDate,
        nowMs: Long,
        random: kotlin.random.Random = kotlin.random.Random.Default,
        drawn: com.islandsurvival.app.domain.WheelPrize? = null,
    ): Pair<com.islandsurvival.app.domain.WheelPrize, Int>? = db.withTransaction {
        val prize = drawn ?: com.islandsurvival.app.domain.DailyWheel.spin(random)
        val key = com.islandsurvival.app.domain.DailyWheel.key(today)
        val first = dao.insertLedger(LedgerEntity(currency = "WHEEL", delta = 0, reason = "WHEEL_${prize.name}", sessionId = null, idempotencyKey = key, createdAtMs = nowMs))
        if (first == -1L) return@withTransaction null
        val level = Progression.levelFor(player().xp)
        val coins = LevelScale.coins(prize.coins, level)
        if (coins > 0) addCoins(coins, "WHEEL_${prize.name}", "$key:c", nowMs)
        if (prize.diamonds > 0) addDiamonds(prize.diamonds, "WHEEL_${prize.name}", "$key:d", nowMs)
        if (prize.flags > 0) addFlags(prize.flags, "WHEEL_${prize.name}", "$key:f", nowMs)
        prize.item(level, today)?.let { item ->
            dao.insertLedger(LedgerEntity(currency = "ITEM", delta = prize.itemCount, reason = "WHEEL_${item.name}", sessionId = null, idempotencyKey = "$key:i", createdAtMs = nowMs))
            giveItem(item, prize.itemCount)
        }
        prize to coins
    }

    /** Which of today's events (by number) have been played. */
    suspend fun eventsPlayed(today: LocalDate): Set<Int> =
        dao.ledgerKeysWithPrefix("event:$today:").mapNotNull { k ->
            k.split(':').takeIf { it.size == 3 }?.get(2)?.toIntOrNull()
        }.toSet()

    /**
     * Event number [slot] today ([com.islandsurvival.app.domain.EventSchedule]), played with
     * [score] (taps, the card picked, catches or rounds). Once each; returns the event and what
     * it gave (coins scaled to the level), or null if already played.
     */
    suspend fun claimIslandEvent(today: LocalDate, nowMs: Long, slot: Int, score: Int = 0): Pair<com.islandsurvival.app.domain.IslandEvent, com.islandsurvival.app.domain.EventReward>? = db.withTransaction {
        val e = com.islandsurvival.app.domain.EventSchedule.slots(today).firstOrNull { it.n == slot }?.event ?: return@withTransaction null
        val key = com.islandsurvival.app.domain.EventSchedule.key(today, slot)
        val r = e.reward(today, score).scaled(Progression.levelFor(player().xp))
        val first = dao.insertLedger(LedgerEntity(currency = "EVENT", delta = score, reason = "EVENT_${e.name}", sessionId = null, idempotencyKey = key, createdAtMs = nowMs))
        if (first == -1L) return@withTransaction null
        if (r.coins > 0) addCoins(r.coins, "EVENT_${e.name}", "$key:c", nowMs)
        if (r.diamonds > 0) addDiamonds(r.diamonds, "EVENT_${e.name}", "$key:d", nowMs)
        if (r.flags > 0) addFlags(r.flags, "EVENT_${e.name}", "$key:f", nowMs)
        r.item?.let { item ->
            dao.insertLedger(LedgerEntity(currency = "ITEM", delta = r.itemCount, reason = "EVENT_${item.name}", sessionId = null, idempotencyKey = "$key:i", createdAtMs = nowMs))
            giveItem(item, r.itemCount)
        }
        e to r
    }

    /** Requests [who] has thanked the player for, ever. */
    suspend fun islanderRequestsDone(): Map<Islander, Int> {
        val keys = dao.ledgerKeysWithPrefix("islander:")
        return Islander.entries.associateWith { who -> keys.count { it.endsWith(":${who.name}") } }
    }

    suspend fun affectionClaimed(): Set<String> = dao.ledgerKeysWithPrefix("affection:").toSet()

    /** The reward for reaching [heart] with [who], once. Returns the coins paid, or null. */
    suspend fun claimAffection(who: Islander, heart: Int, nowMs: Long): Int? = db.withTransaction {
        val done = islanderRequestsDone()[who] ?: 0
        if (heart < 1 || com.islandsurvival.app.domain.Affection.hearts(done) < heart) return@withTransaction null
        val key = com.islandsurvival.app.domain.Affection.key(who, heart)
        val coins = LevelScale.coins(com.islandsurvival.app.domain.Affection.coins(heart), Progression.levelFor(player().xp))
        if (!addCoins(coins, "AFFECTION_${who.name}", key, nowMs)) return@withTransaction null
        val d = com.islandsurvival.app.domain.Affection.diamonds(heart)
        if (d > 0) addDiamonds(d, "AFFECTION_${who.name}", "$key:d", nowMs)
        coins
    }

    // ---- Helping a neighbour build (競賽版 0.80.0) ----------------------------------------

    /** One [type] out of the bag to build on a neighbour's island. False when there is none. */
    suspend fun takeFromBag(type: BuildingType, nowMs: Long): Boolean = db.withTransaction {
        if ((dao.inventory(type.name)?.count ?: 0) <= 0) return@withTransaction false
        dao.insertLedger(LedgerEntity(currency = "ITEM", delta = -1, reason = "HELP_OUT_${type.name}", sessionId = null, idempotencyKey = "helpout:${UUID.randomUUID()}", createdAtMs = nowMs))
        addInventory(type, -1, countAsObtained = false)
        true
    }

    /** Puts back what [takeFromBag] took when the server said no. */
    suspend fun returnToBag(type: BuildingType) = db.withTransaction { addInventory(type, +1, countAsObtained = false) }

    /**
     * The helper's thanks for building on a neighbour's island: the first
     * [HELP_PER_DAY][com.islandsurvival.app.domain.BestFriendRules.HELP_PER_DAY] a day pay
     * coins. Returns the coins (0 once today's are used).
     */
    suspend fun helpReward(today: LocalDate, type: BuildingType, nowMs: Long): Int = db.withTransaction {
        val rules = com.islandsurvival.app.domain.BestFriendRules
        val n = (0 until rules.HELP_PER_DAY).firstOrNull { dao.countLedgerKey(rules.key(today, it)) == 0 } ?: return@withTransaction 0
        val coins = rules.helperCoins(type)
        if (addCoins(coins, "HELP_BUILD", rules.key(today, n), nowMs)) coins else 0
    }

    /**
     * 上一步 while helping build: the building comes back to the bag, and the coin thank-you it
     * earned ([coins], from [day]'s slots) is paid back so that slot can be earned again. False
     * (nothing changed) when the player no longer has those coins.
     */
    suspend fun undoHelp(type: BuildingType, day: LocalDate, coins: Int, nowMs: Long): Boolean = db.withTransaction {
        if (coins > 0) {
            val p = player().toDomain()
            if (p.coins < coins) return@withTransaction false
            val rules = com.islandsurvival.app.domain.BestFriendRules
            val slot = (rules.HELP_PER_DAY - 1 downTo 0).firstOrNull { dao.countLedgerKey(rules.key(day, it)) > 0 }
            if (slot != null) dao.deleteLedgerWithPrefix(rules.key(day, slot))
            dao.insertLedger(LedgerEntity(currency = "COINS", delta = -coins, reason = "HELP_BUILD_UNDO", sessionId = null, idempotencyKey = "helpundo:${UUID.randomUUID()}", createdAtMs = nowMs))
            savePlayer(p.copy(coins = p.coins - coins).toEntity())
        }
        dao.insertLedger(LedgerEntity(currency = "ITEM", delta = 1, reason = "HELP_UNDO_${type.name}", sessionId = null, idempotencyKey = "helpback:${UUID.randomUUID()}", createdAtMs = nowMs))
        addInventory(type, +1, countAsObtained = false)
        true
    }

    /** Gives back one of [day]'s builds on 汐川's island (上一步 there). */
    suspend fun undoNpcHelp(day: LocalDate) = db.withTransaction {
        dao.ledgerKeysWithPrefix("npchelp:$day:").maxByOrNull { it.substringAfterLast(':').toIntOrNull() ?: -1 }
            ?.let { dao.deleteLedgerWithPrefix(it) }
    }

    /** The player has been to a neighbour's island (a starter quest). */
    suspend fun noteNeighborVisit(nowMs: Long) {
        dao.insertLedger(LedgerEntity(currency = "HELP", delta = 0, reason = "NEIGHBOR_VISIT", sessionId = null, idempotencyKey = NEIGHBOR_MET, createdAtMs = nowMs))
    }

    /** Buildings put on 阿潮's island today (he takes as many a day as a 摯友's island). */
    suspend fun npcHelpsToday(today: LocalDate): Int = dao.ledgerKeysWithPrefix("npchelp:$today:").size

    /** Notes one more building on 阿潮's island today; false at the daily limit. */
    suspend fun useNpcHelp(today: LocalDate, nowMs: Long): Boolean = db.withTransaction {
        val n = npcHelpsToday(today)
        if (n >= com.islandsurvival.app.domain.BestFriendRules.HELP_PER_DAY) return@withTransaction false
        dao.insertLedger(LedgerEntity(currency = "HELP", delta = 0, reason = "NPC_HELP", sessionId = null, idempotencyKey = "npchelp:$today:$n", createdAtMs = nowMs)) != -1L
    }

    // ---- Friends (0.47.0) ------------------------------------------------------------

    /**
     * Takes a gift's worth from the player before it is sent: [amount] coins, or [amount] of
     * [item] from the bag. False (and nothing taken) when there isn't enough.
     */
    suspend fun takeForGift(g: FriendGift, nowMs: Long): Boolean = db.withTransaction {
        val p = dao.player()?.let { virtual(it) }?.toDomain() ?: return@withTransaction false
        fun out(currency: String, delta: Int, reason: String) =
            LedgerEntity(currency = currency, delta = -delta, reason = reason, sessionId = null, idempotencyKey = "giftout:${UUID.randomUUID()}", createdAtMs = nowMs)
        when (g.kind) {
            GiftKind.COINS -> {
                if (g.amount <= 0 || p.coins < g.amount) return@withTransaction false
                dao.insertLedger(out("COINS", g.amount, "GIFT_OUT"))
                savePlayer(p.copy(coins = p.coins - g.amount).toEntity())
            }
            GiftKind.DIAMONDS -> {
                if (g.amount <= 0 || p.diamonds < g.amount) return@withTransaction false
                dao.insertLedger(out("DIAMONDS", g.amount, "GIFT_OUT"))
                savePlayer(p.copy(diamonds = p.diamonds - g.amount).toEntity())
            }
            GiftKind.PACK -> {
                if (g.items.isEmpty() || g.items.any { (item, n) -> n <= 0 || itemCount(item) < n }) return@withTransaction false
                g.items.forEach { (item, n) ->
                    dao.insertLedger(out("ITEM", n, "GIFT_OUT_${item.name}"))
                    addItem(item, -n)
                }
            }
            GiftKind.RAID -> {
                val k = g.raid ?: return@withTransaction false
                if (!takeRaidItem(k, "giftout:raid:${UUID.randomUUID()}", nowMs)) return@withTransaction false
            }
            // Paid gifts are bought, not taken from the save.
            GiftKind.MEMBERSHIP, GiftKind.PASS, GiftKind.PAID_PACK -> Unit
        }
        true
    }

    /** Puts back what [takeForGift] took when sending the gift failed. */
    suspend fun refundGift(g: FriendGift, nowMs: Long) = db.withTransaction {
        when (g.kind) {
            GiftKind.COINS -> addCoins(g.amount, "GIFT_REFUND", "giftrefund:${UUID.randomUUID()}", nowMs)
            GiftKind.DIAMONDS -> {
                dao.insertLedger(LedgerEntity(currency = "DIAMONDS", delta = g.amount, reason = "GIFT_REFUND", sessionId = null, idempotencyKey = "giftrefund:${UUID.randomUUID()}", createdAtMs = nowMs))
                val p = player().toDomain()
                savePlayer(p.copy(diamonds = p.diamonds + g.amount).toEntity())
            }
            GiftKind.PACK -> g.items.forEach { (item, n) -> addItem(item, n) }
            GiftKind.RAID -> g.raid?.let { addRaidItem(it, 1, "giftrefund:${UUID.randomUUID()}", nowMs) }
            GiftKind.MEMBERSHIP, GiftKind.PASS, GiftKind.PAID_PACK -> Unit
        }
    }

    /** A 禮包碼's reward, once per code on this save. */
    suspend fun grantCodeReward(r: com.islandsurvival.app.domain.CodeReward, nowMs: Long): Boolean =
        grantReward(r, "giftcode:${r.code.uppercase()}", "GIFT_CODE", nowMs)

    /** Letter [id]'s gift was already paid on this island. */
    suspend fun mailPaid(id: Long): Boolean = db.withTransaction { dao.countLedgerKey(com.islandsurvival.app.domain.AdminMailRules.key(id)) > 0 }

    /** A 系統信件's gift (0.85.2), once per letter on this save. */
    suspend fun grantMailReward(id: Long, r: com.islandsurvival.app.domain.CodeReward, nowMs: Long): Boolean =
        grantReward(r, com.islandsurvival.app.domain.AdminMailRules.key(id), "ADMIN_MAIL", nowMs)

    /**
     * A 商店半價 event (0.85.2): the shop-sale buff until the event ends, once per event. True
     * when started now.
     */
    suspend fun grantLiveSale(id: Long, untilMs: Long, nowMs: Long): Boolean = db.withTransaction {
        val first = dao.insertLedger(LedgerEntity(currency = "LIVE", delta = 0, reason = "LIVE_SALE", sessionId = null,
            idempotencyKey = com.islandsurvival.app.domain.LiveOps.saleKey(id), createdAtMs = nowMs))
        if (first == -1L || untilMs <= nowMs) return@withTransaction false
        val p = player().toDomain()
        val cur = p.buffs[BuffType.SHOP_SALE] ?: com.islandsurvival.app.domain.BuffState()
        savePlayer(p.copy(buffs = p.buffs + (BuffType.SHOP_SALE to cur.copy(untilMs = maxOf(cur.untilMs, untilMs)))).toEntity())
        true
    }

    /**
     * 限時活動「每日登入禮」(1.0.0): event [id]'s gift for [day], once. The coins, diamonds and
     * flags are also written to the ledger (key + :c/:d/:f) so the admin site's save check counts them.
     */
    suspend fun grantLiveGift(id: Long, day: LocalDate, r: com.islandsurvival.app.domain.CodeReward, nowMs: Long): Boolean = db.withTransaction {
        val key = com.islandsurvival.app.domain.LiveOps.giftKey(id, day)
        val gift = r.copy(coinMultiplier = 1.0, shopSaleHours = 0, memberDays = 0, passes = 0)
        if (!grantReward(gift, key, "LIVE_GIFT", nowMs)) return@withTransaction false
        listOf(Triple("COINS", gift.coins, "c"), Triple("DIAMONDS", gift.diamonds, "d"), Triple("FLAG", gift.flags, "f")).forEach { (cur, n, k) ->
            if (n > 0) dao.insertLedger(LedgerEntity(currency = cur, delta = n, reason = "LIVE_GIFT", sessionId = null, idempotencyKey = "$key:$k", createdAtMs = nowMs))
        }
        true
    }

    private suspend fun grantReward(r: com.islandsurvival.app.domain.CodeReward, key: String, reason: String, nowMs: Long): Boolean = db.withTransaction {
        val id = dao.insertLedger(
            LedgerEntity(currency = "CODE", delta = 0, reason = reason, sessionId = null,
                idempotencyKey = key, createdAtMs = nowMs),
        )
        if (id == -1L) return@withTransaction false
        val p = player().toDomain()
        // "現有金幣 ×1.5" multiplies what the player has before this code's own coins.
        val bonus = com.islandsurvival.app.domain.GiftCodeRules.multiplierBonus(p.coins, r.coinMultiplier)
        var buffs = p.buffs
        if (r.shopSaleHours > 0) {
            val cur = buffs[BuffType.SHOP_SALE] ?: com.islandsurvival.app.domain.BuffState()
            buffs = buffs + (BuffType.SHOP_SALE to cur.copy(untilMs = maxOf(cur.untilMs, nowMs) + r.shopSaleHours * 3_600_000L))
        }
        savePlayer(
            p.copy(
                coins = p.coins + bonus + r.coins, diamonds = p.diamonds + r.diamonds, flags = p.flags + r.flags, buffs = buffs,
            ).toEntity(),
        )
        r.items.forEach { (item, n) -> giveItem(item, n) }
        r.buildings.forEach { (type, n) -> addInventory(type, n, countAsObtained = true) }
        r.raids.forEach { (k, n) -> addRaidItem(k, n, "$key:raid:${k.wire}", nowMs) }
        if (r.memberDays > 0) grantMemberDays("$key:member", r.memberDays, nowMs)
        repeat(r.passes) { i ->
            val month = giftedPassMonth(nowMs)
            dao.insertLedger(LedgerEntity(currency = "PASS_PREMIUM", delta = 1, reason = "PASS_PREMIUM_$month", sessionId = null,
                idempotencyKey = "$key:pass:$i", createdAtMs = nowMs))
        }
        true
    }

    /**
     * 島主月卡 [days] given by the team (後台贈送, 免費試用), once per [key]: added after the
     * current membership, with this month's 豪華版. No welcome gift (that's for purchases). The
     * ledger row's reason "MEMBER_DAYS_<n>" tells the admin site's save check how long it was.
     */
    suspend fun grantMemberDays(key: String, days: Int, nowMs: Long): Boolean = db.withTransaction {
        val d = days.coerceIn(1, com.islandsurvival.app.domain.GiftCodeRules.MAX_MEMBER_DAYS)
        val id = dao.insertLedger(LedgerEntity(currency = "MEMBER", delta = 1, reason = "MEMBER_DAYS_$d", sessionId = null,
            idempotencyKey = key, createdAtMs = nowMs))
        if (id == -1L) return@withTransaction false
        val p = player().toDomain()
        savePlayer(p.copy(subscriptionUntilMs = maxOf(p.subscriptionUntilMs, nowMs) + d * 86_400_000L).toEntity())
        markMemberPass(MonthlyPass.season(java.time.Instant.ofEpochMilli(nowMs).atZone(ZoneId.systemDefault()).toLocalDate()), nowMs)
        true
    }

    /** 免費試用 [trialId] (member_trial.sql), once per island. */
    suspend fun grantMemberTrial(trialId: Long, days: Int, nowMs: Long): Boolean = grantMemberDays("trial:$trialId", days, nowMs)

    suspend fun trialGranted(trialId: Long): Boolean = dao.countLedgerKey("trial:$trialId") > 0

    /** A paid gift was bought: counted like any other purchase (first-purchase discounts). */
    suspend fun recordGiftPurchase(kind: GiftKind, purchaseToken: String, nowMs: Long): Boolean =
        dao.insertLedger(
            LedgerEntity(currency = "GIFT", delta = 0, reason = "GIFT_PAID_${kind.name}", sessionId = null,
                idempotencyKey = "purchase:$purchaseToken", createdAtMs = nowMs),
        ) != -1L

    /**
     * A friendship level's gift ([com.islandsurvival.app.domain.BondRules.reward]), paid once per
     * friend and level on this island. True when paid now.
     */
    suspend fun grantBondReward(friendId: String, level: Int, nowMs: Long): Boolean = db.withTransaction {
        val key = com.islandsurvival.app.domain.BondRules.key(friendId, level)
        val first = dao.insertLedger(LedgerEntity(currency = "BOND", delta = 0, reason = "BOND_$level", sessionId = null, idempotencyKey = key, createdAtMs = nowMs))
        if (first == -1L) return@withTransaction false
        val r = com.islandsurvival.app.domain.BondRules.reward(level)
        if (r.coins > 0) addCoins(r.coins, "BOND_$level", "$key:c", nowMs)
        if (r.diamonds > 0) addDiamonds(r.diamonds, "BOND_$level", "$key:d", nowMs)
        r.building?.let { grantItem(it, "BOND_$level", "$key:b", nowMs) }
        r.items.forEachIndexed { i, (item, n) ->
            dao.insertLedger(LedgerEntity(currency = "ITEM", delta = n, reason = "BOND_${level}_${item.name}", sessionId = null, idempotencyKey = "$key:i$i", createdAtMs = nowMs))
            giveItem(item, n)
        }
        true
    }

    // ---- 1.0.0: 副本 (domain/Teams.kt) ----------------------------------------------------------

    /**
     * Pays for raid [raidId] this player started (coins or diamonds), once per raid. Takes what
     * there is if the balance dropped since. True when paid now.
     */
    // ---- 1.0.0: 副本 in the bag (domain/Teams.kt RaidItems) ------------------------------------

    /** 副本 in the bag. */
    val raidStock: Flow<Map<com.islandsurvival.app.domain.RaidKind, Int>> = dao.observeRaidStock().map { rows ->
        rows.mapNotNull { r -> com.islandsurvival.app.domain.RaidKind.of(r.wire)?.takeIf { r.n > 0 }?.let { it to r.n } }.toMap()
    }

    suspend fun raidCount(kind: com.islandsurvival.app.domain.RaidKind): Int = dao.raidStock(kind.wire)

    /** [n] of [kind] into the bag, once per [key]. */
    private suspend fun addRaidItem(kind: com.islandsurvival.app.domain.RaidKind, n: Int, key: String, nowMs: Long): Boolean =
        n > 0 && dao.insertLedger(
            LedgerEntity(currency = com.islandsurvival.app.domain.RaidItems.CURRENCY, delta = n, reason = kind.wire, sessionId = null,
                idempotencyKey = key, createdAtMs = nowMs),
        ) != -1L

    /** One [kind] out of the bag, once per [key]; false when there is none (or [key] was used). */
    private suspend fun takeRaidItem(kind: com.islandsurvival.app.domain.RaidKind, key: String, nowMs: Long): Boolean {
        if (dao.raidStock(kind.wire) < 1) return false
        return dao.insertLedger(
            LedgerEntity(currency = com.islandsurvival.app.domain.RaidItems.CURRENCY, delta = -1, reason = kind.wire, sessionId = null,
                idempotencyKey = key, createdAtMs = nowMs),
        ) != -1L
    }

    /** Buys one [kind] into the bag with coins or diamonds (a 副本券 one comes from Google Play). */
    suspend fun buyRaid(kind: com.islandsurvival.app.domain.RaidKind, nowMs: Long, quantity: Int = 1): PlaceCheck = db.withTransaction {
        if (quantity < 1) return@withTransaction PlaceCheck.NOT_PURCHASABLE
        val p = player().toDomain()
        val reason = "BUY_RAID_${kind.wire.uppercase()}"
        val key = "buy:raid:${kind.wire}:$nowMs:${UUID.randomUUID()}"
        val cost = kind.price * quantity
        when (kind.pay) {
            com.islandsurvival.app.domain.RaidPay.COINS -> {
                if (p.coins < cost) return@withTransaction PlaceCheck.NOT_ENOUGH_COINS
                note("COINS", -cost, reason, "$key:c", nowMs)
                savePlayer(p.copy(coins = p.coins - cost).toEntity())
            }
            com.islandsurvival.app.domain.RaidPay.DIAMONDS -> {
                if (p.diamonds < cost) return@withTransaction PlaceCheck.NOT_ENOUGH_DIAMONDS
                spendDiamonds(p, cost, reason, nowMs)
            }
            else -> return@withTransaction PlaceCheck.NOT_PURCHASABLE
        }
        addRaidItem(kind, quantity, key, nowMs)
        PlaceCheck.OK
    }

    /** 會員專區: a past month's 豪華通行證 raid, for members, with diamonds. */
    suspend fun buyPastRaid(kind: com.islandsurvival.app.domain.RaidKind, nowMs: Long, zone: ZoneId = ZoneId.systemDefault(), quantity: Int = 1): PlaceCheck = db.withTransaction {
        if (quantity < 1) return@withTransaction PlaceCheck.NOT_PURCHASABLE
        val p = player().toDomain()
        val check = when {
            !kind.pass -> PlaceCheck.NOT_PURCHASABLE
            !com.islandsurvival.app.domain.RaidItems.buyable(kind, com.islandsurvival.app.domain.PassThemes.today(nowMs, zone)) -> PlaceCheck.PASS_SEASON
            !p.subscribed(nowMs) -> PlaceCheck.MEMBERS_ONLY
            p.diamonds < kind.price * quantity -> PlaceCheck.NOT_ENOUGH_DIAMONDS
            else -> PlaceCheck.OK
        }
        if (check != PlaceCheck.OK) return@withTransaction check
        spendDiamonds(p, kind.price * quantity, "BUY_RAID_${kind.wire.uppercase()}", nowMs)
        addRaidItem(kind, quantity, "buy:raid:${kind.wire}:$nowMs:${UUID.randomUUID()}", nowMs)
        PlaceCheck.OK
    }

    /**
     * A raid I provided to the team takes one [kind] out of the bag, once per raid (also if the
     * app closed right after). False when it was already taken, or the bag has none.
     */
    suspend fun payRaid(raidId: Long, kind: com.islandsurvival.app.domain.RaidKind, nowMs: Long): Boolean = db.withTransaction {
        takeRaidItem(kind, "raid:pay:$raidId", nowMs)
    }

    /** A raid I provided and took back before it started goes back into the bag, once (only if it came out of it). */
    suspend fun refundRaid(raidId: Long, kind: com.islandsurvival.app.domain.RaidKind, nowMs: Long): Boolean = db.withTransaction {
        dao.ledgerDelta("raid:pay:$raidId") ?: return@withTransaction false
        addRaidItem(kind, 1, "raid:refund:$raidId", nowMs)
    }


    /** 1.0.0: 防禦值, the owned land that isn't burnt ([com.islandsurvival.app.domain.Defense]). */
    /** 防禦值 (1.0.14: the island's 繁榮度). */
    suspend fun defense(): Int = com.islandsurvival.app.domain.Defense.of(dao.buildings().mapNotNull { it.toDomain()?.type }, dao.tiles().count { it.owned })

    /**
     * 1.0.0: the boss's strikes of the days before [day], settled once (each strike once, by its
     * id). HP can reach 0: then it's a Game Over like hunger's (a 防火符 stops the fire once). The
     * HP it took (null: nothing new).
     */
    suspend fun raidSettle(day: LocalDate, hits: List<Pair<Long, Int>>, nowMs: Long): Int? = db.withTransaction {
        val fresh = hits.filter { (id, _) -> dao.countLedgerKey("raid:hit:$id") == 0 }
        if (fresh.isEmpty()) return@withTransaction null
        fresh.forEach { (id, dmg) ->
            dao.insertLedger(LedgerEntity(currency = "HP", delta = 0, reason = "RAID_STRIKE_$dmg", sessionId = null, idempotencyKey = "raid:hit:$id", createdAtMs = nowMs))
        }
        val p = player().toDomain()
        var newHp = (p.hp - fresh.sumOf { it.second }).coerceAtLeast(0)
        if (newHp == 0 && p.hp > 0 && itemCount(ShopItem.FIRE_CHARM) > 0) {
            addItem(ShopItem.FIRE_CHARM, -1)
            newHp = 1
        }
        dao.insertLedger(LedgerEntity(currency = "HP", delta = newHp - p.hp, reason = "RAID_STRIKE", sessionId = null,
            idempotencyKey = "raid:day:$day:${UUID.randomUUID()}", createdAtMs = nowMs))
        var next = p.copy(hp = newHp)
        if (com.islandsurvival.app.domain.GameOverRules.happens(p.hp, newHp)) {
            val burned = Wildfire.burn(dao.tiles().filter { it.owned && !it.damaged }.map { Tile(it.x, it.y) })
            burned.forEach { dao.setTileDamaged(it.x, it.y, true) }
            if (burned.isNotEmpty()) next = next.copy(lastDisasterAtMs = nowMs)
            val (xp, g) = com.islandsurvival.app.domain.GameOverRules.penalty(p.xp)
            pendingGameOver = g
            next = next.copy(xp = xp)
            if (g.xpLost > 0) {
                dao.insertLedger(LedgerEntity(currency = "XP_LOST", delta = -g.xpLost, reason = "GAME_OVER", sessionId = null,
                    idempotencyKey = "gameover:${UUID.randomUUID()}", createdAtMs = nowMs))
            }
        }
        savePlayer(next.toEntity())
        p.hp - newHp
    }

    /** A session was finished between [fromMs] and [toMs] (it guards against a raid boss's strike). */
    suspend fun focusedBetween(fromMs: Long, toMs: Long): Boolean =
        dao.settledSessionsBetween(fromMs, toMs).any { it.status == FocusStatus.COMPLETED.name || it.status == FocusStatus.UNVERIFIED.name }

    /** A 副本券 bought on Google Play: the limited raid it was bought for, into the bag, once per purchase. */
    /** 副本券 held (bought on Google Play, not yet redeemed). */
    val raidTickets: Flow<Int> = dao.observeRaidTickets()

    suspend fun raidTicketCount(): Int = dao.raidTickets()

    /** One 副本券 into the bag, once per purchase. */
    suspend fun recordRaidTicket(purchaseToken: String, nowMs: Long): Boolean =
        dao.insertLedger(
            LedgerEntity(currency = com.islandsurvival.app.domain.RaidItems.TICKET_CURRENCY, delta = 1, reason = "PURCHASE", sessionId = null,
                idempotencyKey = "purchase:$purchaseToken", createdAtMs = nowMs),
        ) != -1L

    /** Swaps [quantity] 副本券 for [quantity] of the limited raid [kind] (into the bag). */
    suspend fun redeemRaidTickets(kind: com.islandsurvival.app.domain.RaidKind, quantity: Int, nowMs: Long): PlaceCheck = db.withTransaction {
        if (!kind.limited || quantity < 1) return@withTransaction PlaceCheck.NOT_PURCHASABLE
        if (dao.raidTickets() < quantity) return@withTransaction PlaceCheck.NO_RAID_TICKET
        val key = "redeem:${kind.wire}:$nowMs:${java.util.UUID.randomUUID()}"
        dao.insertLedger(
            LedgerEntity(currency = com.islandsurvival.app.domain.RaidItems.TICKET_CURRENCY, delta = -quantity, reason = "REDEEM_${kind.wire.uppercase()}", sessionId = null,
                idempotencyKey = key, createdAtMs = nowMs),
        )
        addRaidItem(kind, quantity, "$key:raid", nowMs)
        PlaceCheck.OK
    }

    /**
     * A finished raid's reward, once per raid: a beaten raid pays its [com.islandsurvival.app.domain.RaidReward]
     * (and its building), one that wasn't beaten a few coins for the minutes put in. True when paid now.
     */
    suspend fun grantRaidReward(claim: com.islandsurvival.app.domain.RaidClaim, nowMs: Long): Boolean = db.withTransaction {
        val key = "raid:${claim.id}"
        val first = dao.insertLedger(LedgerEntity(currency = "RAID", delta = 0, reason = "RAID_REWARD_${claim.kind.wire.uppercase()}", sessionId = null, idempotencyKey = key, createdAtMs = nowMs))
        if (first == -1L) return@withTransaction false
        val reason = "RAID_REWARD_${claim.kind.wire.uppercase()}"
        if (claim.won) {
            val r = claim.kind.reward
            addCoins(com.islandsurvival.app.domain.Teams.raidCoins(r.coins, claim.bonus), reason, "$key:c", nowMs)
            addDiamonds(r.diamonds, reason, "$key:d", nowMs)
            grantItem(r.building, reason, "$key:b", nowMs)
        } else {
            val c = com.islandsurvival.app.domain.Teams.raidCoins(com.islandsurvival.app.domain.Teams.consolation(claim.kind, claim.minutes), claim.bonus)
            if (c > 0) addCoins(c, reason, "$key:c", nowMs)
        }
        true
    }

    /**
     * A friend's gift, paid once per gift (its server id is the ledger key). A gifted pass opens
     * 豪華版 for this month, or the first month after it that doesn't have it yet.
     */
    suspend fun receiveGift(g: FriendGift, nowMs: Long): Boolean = db.withTransaction {
        val key = "gift:${g.id}"
        when (g.kind) {
            GiftKind.COINS -> addCoins(g.amount, "GIFT_IN", key, nowMs)
            GiftKind.DIAMONDS -> {
                val id = dao.insertLedger(LedgerEntity(currency = "DIAMONDS", delta = g.amount, reason = "GIFT_IN", sessionId = null, idempotencyKey = key, createdAtMs = nowMs))
                if (id == -1L) return@withTransaction false
                val p = player().toDomain()
                savePlayer(p.copy(diamonds = p.diamonds + g.amount).toEntity())
                true
            }
            GiftKind.PACK -> {
                val id = dao.insertLedger(LedgerEntity(currency = "ITEM", delta = g.items.sumOf { it.second }, reason = "GIFT_IN_PACK", sessionId = null, idempotencyKey = key, createdAtMs = nowMs))
                if (id == -1L) return@withTransaction false
                g.items.forEach { (item, n) -> giveItem(item, n) }
                true
            }
            // "purchase:gift:<id>": not counted as the player's own purchase.
            GiftKind.MEMBERSHIP -> subscribe(key, nowMs)
            // 儲值禮物 (1.0.0): the pack's diamonds or coins, bonus included. A pack this version
            // doesn't know is still marked as received, so it isn't asked for again.
            GiftKind.PAID_PACK -> {
                val id = g.packId.orEmpty()
                val diamonds = com.islandsurvival.app.domain.TopUpGift.diamonds(id)?.total ?: 0
                val coins = com.islandsurvival.app.domain.TopUpGift.coins(id)?.total ?: 0
                val first = dao.insertLedger(LedgerEntity(currency = "GIFT", delta = 0, reason = "GIFT_IN_TOPUP", sessionId = null, idempotencyKey = key, createdAtMs = nowMs))
                if (first == -1L) return@withTransaction false
                if (diamonds > 0) addDiamonds(diamonds, "GIFT_IN_TOPUP", "$key:d", nowMs)
                if (coins > 0) addCoins(coins, "GIFT_IN_TOPUP", "$key:c", nowMs)
                true
            }
            // 副本 from a friend: into the bag. One this version doesn't know is marked received anyway.
            GiftKind.RAID -> {
                val k = g.raid
                if (k == null) {
                    dao.insertLedger(LedgerEntity(currency = "GIFT", delta = 0, reason = "GIFT_IN_RAID", sessionId = null, idempotencyKey = key, createdAtMs = nowMs)) != -1L
                } else {
                    addRaidItem(k, 1, key, nowMs)
                }
            }
            GiftKind.PASS -> giftedPassMonth(nowMs).let { month ->
                dao.insertLedger(
                    LedgerEntity(currency = "PASS_PREMIUM", delta = 1, reason = "PASS_PREMIUM_$month", sessionId = null,
                        idempotencyKey = key, createdAtMs = nowMs),
                ) != -1L
            }
        }
    }

    /** The month a gifted pass goes to: this one, or the next without 豪華版. */
    suspend fun giftedPassMonth(nowMs: Long): YearMonth {
        var month = MonthlyPass.season(java.time.Instant.ofEpochMilli(nowMs).atZone(ZoneId.systemDefault()).toLocalDate())
        repeat(24) { if (passPremium(month)) month = month.plusMonths(1) else return month }
        return month
    }

    /** What happened to a friend's building: placed on its tile, or put in the bag. */
    enum class ContributionResult { PLACED, TO_BAG, ALREADY }

    /**
     * A building a friend placed on this island: on its tile when that is still free land,
     * otherwise into the bag. Once per contribution (its server id is the ledger key).
     */
    suspend fun applyContribution(c: Contribution, nowMs: Long): ContributionResult = db.withTransaction {
        val id = dao.insertLedger(LedgerEntity(currency = "ITEM", delta = 1, reason = "FRIEND_BUILT_${c.type.name}", sessionId = null, idempotencyKey = "contrib:${c.id}", createdAtMs = nowMs))
        if (id == -1L) return@withTransaction ContributionResult.ALREADY
        val (_, buildings, damaged) = islandState()
        val free = IslandRules.fits(c.type, c.x, c.y, ownedLand()) && !IslandRules.onDamaged(c.type, c.x, c.y, damaged) &&
            !IslandRules.occupied(c.x, c.y, buildings, null, c.type)
        if (free) {
            dao.insertBuilding(BuildingEntity(type = c.type.name, x = c.x, y = c.y, createdAtMs = nowMs))
            ContributionResult.PLACED
        } else {
            addInventory(c.type, 1, countAsObtained = true)
            ContributionResult.TO_BAG
        }
    }

    /**
     * 度假模式 on ([com.islandsurvival.app.domain.VacationRules]): hunger is brought up to now
     * first (a Game Over included), then it stops. False while a focus session runs.
     */
    suspend fun startVacation(nowMs: Long): Boolean = db.withTransaction {
        if (dao.activeSession() != null) return@withTransaction false
        applyHunger(nowMs).gameOver?.let { pendingGameOver = it }
        val p = player().toDomain()
        savePlayer(p.copy(restUntilMs = com.islandsurvival.app.domain.VacationRules.ON).toEntity())
        true
    }

    /** 度假模式 off: hunger carries on from now; the time away isn't counted. */
    suspend fun endVacation(nowMs: Long) = db.withTransaction {
        val p = player().toDomain()
        if (!com.islandsurvival.app.domain.VacationRules.on(p.restUntilMs)) return@withTransaction
        savePlayer(com.islandsurvival.app.domain.VacationRules.end(p, nowMs).toEntity())
    }

    suspend fun applyHunger(nowMs: Long): HungerResult = db.withTransaction {
        val p = dao.player()?.let { virtual(it) }?.toDomain() ?: return@withTransaction HungerResult(0, emptyList())
        val tick = HungerRules.advance(p.hunger, nowMs, Progression.levelFor(p.xp), p.restUntilMs, p.subscribed(nowMs), p.hungerCapBonus, Defense.percent(defense()))
        if (tick.state == p.hunger) return@withTransaction HungerResult(0, emptyList())
        var newHp = (p.hp - tick.hpLoss).coerceAtLeast(0)
        if (newHp == 0 && p.hp > 0 && itemCount(ShopItem.FIRE_CHARM) > 0) {
            addItem(ShopItem.FIRE_CHARM, -1)
            newHp = 1
        }
        var burned = emptyList<Tile>()
        var next = p.copy(hunger = tick.state, hp = newHp)
        var gameOver: com.islandsurvival.app.domain.GameOver? = null
        if (tick.hpLoss > 0) {
            dao.insertLedger(
                LedgerEntity(currency = "HP", delta = newHp - p.hp, reason = "HUNGER", sessionId = null,
                    idempotencyKey = "hunger:${UUID.randomUUID()}", createdAtMs = nowMs),
            )
            if (com.islandsurvival.app.domain.GameOverRules.happens(p.hp, newHp)) {
                burned = Wildfire.burn(dao.tiles().filter { it.owned && !it.damaged }.map { Tile(it.x, it.y) })
                burned.forEach { dao.setTileDamaged(it.x, it.y, true) }
                if (burned.isNotEmpty()) next = next.copy(lastDisasterAtMs = nowMs)
                // Game Over: the XP inside the level is gone (1.0.0: the level stays).
                val (xp, g) = com.islandsurvival.app.domain.GameOverRules.penalty(p.xp)
                gameOver = g
                next = next.copy(xp = xp)
                if (g.xpLost > 0) {
                    dao.insertLedger(
                        LedgerEntity(currency = "XP_LOST", delta = -g.xpLost, reason = "GAME_OVER", sessionId = null,
                            idempotencyKey = "gameover:${UUID.randomUUID()}", createdAtMs = nowMs),
                    )
                }
            }
        }
        savePlayer(next.toEntity())
        HungerResult(p.hp - newHp, burned, gameOver)
    }

    data class BuildResult(val check: PlaceCheck, val buildingId: Long? = null)

    suspend fun place(type: BuildingType, x: Int, y: Int, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): BuildResult = db.withTransaction {
        val (p, b, d) = islandState()
        val check = IslandRules.checkPlace(
            type, x, y, b, d, p.coins, Progression.levelFor(p.xp), ownedLand(), p.diamonds, p.subscribed(nowMs),
            Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate(),
            p.onSale(nowMs),
        )
        if (check != PlaceCheck.OK) return@withTransaction BuildResult(check)
        if (stallsFull(type, b)) return@withTransaction BuildResult(PlaceCheck.STALL_LIMIT)
        val sale = p.onSale(nowMs)
        if (type.premium) {
            spendDiamonds(p, com.islandsurvival.app.domain.ShopSale.price(type.diamondCost, sale), "BUY_${type.name}", nowMs)
        } else {
            spend(p, com.islandsurvival.app.domain.ShopSale.price(type.cost, sale), "BUY_${type.name}", nowMs)
        }
        val id = dao.insertBuilding(BuildingEntity(type = type.name, x = x, y = y, createdAtMs = nowMs))
        BuildResult(PlaceCheck.OK, id)
    }

    suspend fun move(id: Long, x: Int, y: Int): PlaceCheck = db.withTransaction {
        val (_, b, d) = islandState()
        val building = b.firstOrNull { it.id == id } ?: return@withTransaction PlaceCheck.OUT_OF_BOUNDS
        val check = IslandRules.checkMove(building, x, y, b, d, ownedLand())
        if (check == PlaceCheck.OK) {
            val e = dao.buildings().first { it.id == id }
            dao.updateBuilding(e.copy(x = x, y = y))
        }
        check
    }

    /** Takes a building off the island and puts it back in the bag (nothing is sold). */
    suspend fun remove(id: Long, @Suppress("UNUSED_PARAMETER") nowMs: Long): PlaceCheck = db.withTransaction {
        val (_, b, _) = islandState()
        val building = b.firstOrNull { it.id == id } ?: return@withTransaction PlaceCheck.OUT_OF_BOUNDS
        val check = IslandRules.checkRemove(building)
        if (check != PlaceCheck.OK) return@withTransaction check
        dao.deleteBuilding(id)
        addInventory(building.type, +1, countAsObtained = false)
        PlaceCheck.OK
    }

    /** Takes a building that was placed from the bag back into the bag (undo of that placement). */
    suspend fun returnToBag(id: Long): PlaceCheck = db.withTransaction {
        val (_, b, _) = islandState()
        val building = b.firstOrNull { it.id == id } ?: return@withTransaction PlaceCheck.OUT_OF_BOUNDS
        dao.deleteBuilding(id)
        addInventory(building.type, +1, countAsObtained = false)
        PlaceCheck.OK
    }

    /** Puts a removed building back from the bag (undo of remove). */
    suspend fun restore(type: BuildingType, x: Int, y: Int, nowMs: Long): BuildResult = placeCollected(type, x, y, nowMs)

    /** What it takes to repair ([x], [y]), by the building standing on it. */
    suspend fun repairCost(x: Int, y: Int, nowMs: Long): IslandRules.RepairCost {
        val p = player().toDomain()
        val on = dao.buildings().mapNotNull { it.toDomain() }.filter { it.covers(x, y) }.map { it.type }
        return IslandRules.repairCost(IslandRules.mostValuable(on), p.subscribed(nowMs), Progression.levelFor(p.xp))
    }

    suspend fun repair(x: Int, y: Int, nowMs: Long): PlaceCheck = db.withTransaction {
        val (p, b, d) = islandState()
        val on = b.filter { it.covers(x, y) }.map { it.type }
        val cost = IslandRules.repairCost(IslandRules.mostValuable(on), p.subscribed(nowMs), Progression.levelFor(p.xp))
        val check = IslandRules.checkRepair(Tile(x, y), d, p.coins, p.diamonds, cost)
        if (check == PlaceCheck.OK) {
            spend(p, cost.coins, "REPAIR", nowMs)
            spendDiamonds(player().toDomain(), cost.diamonds, "REPAIR", nowMs)
            dao.setTileDamaged(x, y, false)
        }
        check
    }

    /** Places one collected item (no coins). */
    suspend fun placeCollected(type: BuildingType, x: Int, y: Int, nowMs: Long): BuildResult = db.withTransaction {
        val (_, b, d) = islandState()
        val owned = dao.inventory(type.name)?.count ?: 0
        val check = IslandRules.checkPlaceCollected(type, x, y, b, d, owned, ownedLand())
        if (check != PlaceCheck.OK) return@withTransaction BuildResult(check)
        if (stallsFull(type, b)) return@withTransaction BuildResult(PlaceCheck.STALL_LIMIT)
        addInventory(type, -1, countAsObtained = false)
        dao.insertLedger(
            LedgerEntity(currency = "ITEM", delta = -1, reason = "PLACE_${type.name}", sessionId = null,
                idempotencyKey = "place:${UUID.randomUUID()}", createdAtMs = nowMs),
        )
        BuildResult(PlaceCheck.OK, dao.insertBuilding(BuildingEntity(type = type.name, x = x, y = y, createdAtMs = nowMs)))
    }

    private suspend fun addInventory(type: BuildingType, delta: Int, countAsObtained: Boolean) {
        val cur = dao.inventory(type.name) ?: InventoryEntity(type.name, 0, 0)
        dao.upsertInventory(
            cur.copy(
                count = (cur.count + delta).coerceAtLeast(0),
                obtainedTotal = cur.obtainedTotal + if (countAsObtained && delta > 0) delta else 0,
            ),
        )
    }

    /** Grants an item once per [key]. Returns false when it was already granted. */
    private suspend fun grantItem(type: BuildingType, reason: String, key: String, nowMs: Long): Boolean {
        val id = dao.insertLedger(
            LedgerEntity(currency = "ITEM", delta = 1, reason = reason, sessionId = null, idempotencyKey = key, createdAtMs = nowMs),
        )
        if (id == -1L) return false
        addInventory(type, +1, countAsObtained = true)
        return true
    }

    /**
     * 榮譽身份組 (1.0.0): the first [due] 榮譽紀念碑 into the bag ([com.islandsurvival.app.domain.GloryRules]),
     * each once per island. Returns the ones given now.
     */
    suspend fun grantGloryMonuments(due: Int, nowMs: Long): List<BuildingType> = db.withTransaction {
        (1..due.coerceIn(1, 240)).mapNotNull { n ->
            val type = com.islandsurvival.app.domain.GloryRules.monument(n)
            type.takeIf { grantItem(it, "GLORY_MONUMENT", com.islandsurvival.app.domain.GloryRules.key(n), nowMs) }
        }
    }

    // ---- Daily: goal, streak, quests, chest ------------------------------------------------

    /** Resets today's counters and settles the streak for missed days. Idempotent. */
    /**
     * Counts [today] toward the streak once any of today's daily quests is done (0.18.0), and
     * grants the streak milestone building it reaches. Nothing on a day already counted or taken
     * as a vacation. Returns the new streak length when it just grew.
     */
    suspend fun updateStreak(today: LocalDate, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): Int? = db.withTransaction {
        val p = player().toDomain()
        val s = StreakRules.rollover(p.streak, today).streak
        if (StreakRules.reachedToday(s, today)) return@withTransaction null
        val digest = dayDigest(today, zone)
        if (DailyQuests.forDate(today).none { DailyQuests.progress(it, digest).done }) return@withTransaction null
        val next = StreakRules.countDay(s, today)
        savePlayer(p.copy(streak = next).toEntity())
        // Every streak building up to today's count that hasn't been given yet (the key makes each day
        // pay once): today's, plus any missed while the rule didn't exist yet (a 30-day streak on 0.85.10
        // gets the 21-day 營火 and the 28-day 燈塔 the first time it counts on 0.85.11).
        for (d in 1..next.count) {
            val type = StreakRules.milestone(d) ?: continue
            if (dao.ledgerKeyCount("milestone:$d") == 0) grantItem(type, "MILESTONE_$d", "milestone:$d", nowMs)
        }
        next.count
    }

    suspend fun onVacation(today: LocalDate): Boolean = dao.ledgerKeyCount(StreakRules.vacationKey(today)) > 0

    suspend fun rolloverDaily(today: LocalDate): PlayerState = db.withTransaction {
        val p = player().toDomain()
        val r = p.rolledTo(today)
        if (r != p) savePlayer(r.toEntity())
        r
    }

    suspend fun setDailyGoal(minutes: Int, today: LocalDate) = db.withTransaction {
        require(minutes in DailyRules.GOAL_OPTIONS)
        val p = player().toDomain().rolledTo(today)
        savePlayer(p.copy(dailyGoalMinutes = minutes).toEntity())
    }

    private fun dayBounds(day: LocalDate, zone: ZoneId): Pair<Long, Long> =
        day.atStartOfDay(zone).toInstant().toEpochMilli() to day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()

    suspend fun dayDigest(today: LocalDate, zone: ZoneId = ZoneId.systemDefault()): DayDigest {
        val (from, to) = dayBounds(today, zone)
        val sessions = dao.settledSessionsBetween(from, to).map { s ->
            SessionDigest(
                completed = s.status == FocusStatus.COMPLETED.name || s.status == FocusStatus.UNVERIFIED.name,
                targetMinutes = s.targetMinutes,
                pauseCount = s.pauseCount,
                startHour = Instant.ofEpochMilli(s.wallStartMs).atZone(zone).hour,
                blockedCount = dao.eventCount(s.id, "BLOCKED"),
            )
        }
        val p = player().toDomain().rolledTo(today)
        return DayDigest(sessions, p.focusMinutesToday, dao.placedBetween(from, to))
    }

    /** Ledger keys already used today: quests, the all-quests bonus and the chest. */
    suspend fun claimedToday(today: LocalDate): Set<String> =
        (dao.ledgerKeysWithPrefix("quest:$today:") + dao.ledgerKeysWithPrefix("chest:$today")).toSet()

    /**
     * Records an amount the caller adds to the player itself, so the ledger shows what was really
     * given (the admin save check reads `<marker>:c/:d/:x/:f`). Never changes the player.
     */
    private suspend fun note(currency: String, amount: Int, reason: String, key: String, nowMs: Long) {
        dao.insertLedger(LedgerEntity(currency = currency, delta = amount, reason = reason, sessionId = null, idempotencyKey = key, createdAtMs = nowMs))
    }

    private suspend fun addCoins(amount: Int, reason: String, key: String, nowMs: Long): Boolean {
        val id = dao.insertLedger(
            LedgerEntity(currency = "COINS", delta = amount, reason = reason, sessionId = null, idempotencyKey = key, createdAtMs = nowMs),
        )
        if (id == -1L) return false
        val p = player().toDomain()
        savePlayer(p.copy(coins = p.coins + amount).toEntity())
        return true
    }

    suspend fun claimQuest(type: QuestType, today: LocalDate, nowMs: Long): Boolean = db.withTransaction {
        if (type !in DailyQuests.forDate(today)) return@withTransaction false
        if (!DailyQuests.progress(type, dayDigest(today)).done) return@withTransaction false
        val level = Progression.levelFor(player().xp)
        val ok = addCoins(if (com.islandsurvival.app.domain.Exp.on) 0 else LevelScale.coins(type.reward, level), "QUEST_${type.name}", "quest:$today:${type.name}", nowMs)
        val mult = if (player().toDomain().buff(BuffType.FLAG_COUPON, nowMs)) 2 else 1
        if (ok) addFlags(Territory.FLAGS_PER_QUEST * mult, "QUEST_${type.name}", "quest-flag:$today:${type.name}", nowMs)
        if (ok) awardPassEvent(PassRuleKind.QUEST, today, today, type.name, nowMs)
        ok
    }

    suspend fun claimQuestBonus(today: LocalDate, nowMs: Long): Boolean = db.withTransaction {
        val all = DailyQuests.forDate(today).all { dao.ledgerKeyCount("quest:$today:${it.name}") > 0 }
        if (!all) return@withTransaction false
        val level = Progression.levelFor(player().xp)
        val ok = addCoins(LevelScale.coins(DailyQuests.ALL_DONE_BONUS, level), "QUEST_BONUS", "quest:$today:all", nowMs)
        val mult = if (player().toDomain().buff(BuffType.FLAG_COUPON, nowMs)) 2 else 1
        if (ok) addFlags(Territory.FLAGS_ALL_QUESTS * mult, "QUEST_BONUS", "quest-flag:$today:all", nowMs)
        if (ok) awardPassEvent(PassRuleKind.ALL_QUESTS, today, today, "all", nowMs)
        ok
    }

    private suspend fun addFlags(amount: Int, reason: String, key: String, nowMs: Long): Boolean {
        val id = dao.insertLedger(
            LedgerEntity(currency = "FLAG", delta = amount, reason = reason, sessionId = null, idempotencyKey = key, createdAtMs = nowMs),
        )
        if (id == -1L) return false
        val p = player().toDomain()
        savePlayer(p.copy(flags = p.flags + amount).toEntity())
        return true
    }

    data class ClaimResult(val check: ClaimCheck, val terrain: Terrain? = null)

    /** Claims one unowned tile next to the territory for one flag. */
    suspend fun claimTile(x: Int, y: Int, nowMs: Long): ClaimResult = db.withTransaction {
        val p = player().toDomain()
        val damaged = dao.tiles().filter { it.damaged }.map { Tile(it.x, it.y) }.toSet()
        val check = Territory.checkClaim(Tile(x, y), ownedLand(), p.flags, damaged)
        if (check != ClaimCheck.OK) return@withTransaction ClaimResult(check)
        dao.insertLedger(
            LedgerEntity(currency = "FLAG", delta = -1, reason = "CLAIM_${x}_$y", sessionId = null,
                idempotencyKey = "claim:$x:$y", createdAtMs = nowMs),
        )
        val terrain = World.terrainAt(x, y)
        dao.insertTiles(listOf(TileEntity(x, y, terrain = terrain.name, damaged = false, owned = true)))
        dao.setTileOwned(x, y) // a leftover unowned row from an older save
        savePlayer(p.copy(flags = p.flags - 1).toEntity())
        ClaimResult(ClaimCheck.OK, World.terrainAt(x, y))
    }

    /**
     * Gives back a claimed tile: it goes back to unclaimed land and its flag is refunded. Only land
     * claimed with a flag, with nothing on it, not burnt, and never the starting island or a tile
     * that would cut the territory in two (see [Territory.checkRelease]). Used by the 開拓 tool's
     * 上一步 and by tapping your own land with it, any time.
     */
    suspend fun releaseTile(x: Int, y: Int, nowMs: Long): ReleaseCheck = db.withTransaction {
        val check = releaseCheck(x, y)
        if (check != ReleaseCheck.OK) return@withTransaction check
        dao.insertLedger(
            LedgerEntity(currency = "FLAG", delta = 1, reason = "UNCLAIM_${x}_$y", sessionId = null,
                idempotencyKey = "unclaim:$x:$y:${UUID.randomUUID()}", createdAtMs = nowMs),
        )
        dao.setTileUnowned(x, y)
        val p = player().toDomain()
        savePlayer(p.copy(flags = p.flags + 1).toEntity())
        ReleaseCheck.OK
    }

    /** Whether ([x], [y]) could be given back now (nothing changes). */
    suspend fun releaseCheck(x: Int, y: Int): ReleaseCheck {
        val tiles = dao.tiles()
        val owned = tiles.filter { it.owned }.map { Tile(it.x, it.y) }.toSet()
        val damaged = tiles.filter { it.owned && it.damaged }.map { Tile(it.x, it.y) }.toSet()
        return Territory.checkRelease(
            Tile(x, y), owned,
            claimedWithFlag = dao.ledgerKeyCount("claim:$x:$y") > 0,
            hasBuilding = dao.buildings().mapNotNull { it.toDomain() }.any { it.covers(x, y) },
            damaged = damaged,
        )
    }

    /** [releaseTile], true when the land was given back. */
    suspend fun unclaimTile(x: Int, y: Int, nowMs: Long): Boolean = releaseTile(x, y, nowMs) == ReleaseCheck.OK

    /** Opens today's chest once the daily goal is reached. Returns the item found, or null. */
    suspend fun openChest(today: LocalDate, nowMs: Long, random: Random = Random(nowMs)): BuildingType? = db.withTransaction {
        val p = player().toDomain().rolledTo(today)
        if (!p.goalReached()) return@withTransaction null
        if (!addCoins(DailyRules.CHEST_COINS, "CHEST", "chest:$today", nowMs)) return@withTransaction null
        val item = DriftLoot.roll(random)
        grantItem(item, "CHEST_ITEM", "chest-item:$today", nowMs)
        if (p.buff(BuffType.LUCKY_CLOVER, nowMs)) grantItem(DriftLoot.roll(random), "CHEST_LUCKY", "chest-lucky:$today", nowMs)
        item
    }

    // ---- Bag and item shop -----------------------------------------------------------------

    private suspend fun itemCount(item: ShopItem): Int =
        (dao.inventory(item.key)?.count ?: 0) + if (freeItem(item)) com.islandsurvival.app.domain.AdminRules.ITEMS else 0

    private suspend fun addItem(item: ShopItem, delta: Int) {
        if (delta < 0 && freeItem(item)) return // 免費取得: using one doesn't take from the real bag
        val cur = dao.inventory(item.key) ?: InventoryEntity(item.key, 0, 0)
        dao.upsertInventory(
            cur.copy(count = (cur.count + delta).coerceAtLeast(0), obtainedTotal = cur.obtainedTotal + delta.coerceAtLeast(0)),
        )
    }

    /** Gives [n] of an item: flags and rest tickets to the player, the rest into the bag. */
    private suspend fun giveItem(item: ShopItem, n: Int) {
        when (item.kind) {
            ItemKind.FLAG -> {
                val p = player().toDomain()
                savePlayer(p.copy(flags = p.flags + n * item.power).toEntity())
            }
            ItemKind.REST -> {
                val p = player().toDomain()
                savePlayer(p.copy(streak = StreakRules.addTickets(p.streak, n)).toEntity())
            }
            else -> addItem(item, n)
        }
    }

    /** Buys [quantity] of [item] in one go: all of them or none. */
    suspend fun buyItem(item: ShopItem, nowMs: Long, quantity: Int = 1): ItemCheck = db.withTransaction {
        val p = player().toDomain()
        val subscribed = p.subscribed(nowMs)
        val check = ItemRules.checkBuy(item, Progression.levelFor(p.xp), p.coins, p.streak.restTickets, subscribed, quantity, p.onSale(nowMs))
        if (check != ItemCheck.OK) return@withTransaction check
        val total = ItemRules.price(item, subscribed, p.onSale(nowMs)) * quantity
        dao.insertLedger(
            LedgerEntity(currency = "COINS", delta = -total, reason = "ITEM_BUY_${item.name}", sessionId = null,
                idempotencyKey = "item:${UUID.randomUUID()}", createdAtMs = nowMs),
        )
        savePlayer(p.copy(coins = p.coins - total).toEntity())
        giveItem(item, quantity)
        ItemCheck.OK
    }

    /** Uses a potion, food, coin boost or rest ticket. Fertilizers go through [useFertilizer]. */
    suspend fun useItem(item: ShopItem, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): ItemCheck = db.withTransaction {
        // These pause hunger from now on: bring it up to now first (a Game Over included).
        if (item.kind == ItemKind.REST || item.kind == ItemKind.FULL) applyHunger(nowMs).gameOver?.let { pendingGameOver = it }
        val p = player().toDomain()
        if (item.kind == ItemKind.REST) {
            if (p.restUntilMs > nowMs) return@withTransaction ItemCheck.ALREADY_RESTING
            if (p.streak.restTickets <= 0) return@withTransaction ItemCheck.NONE_OWNED
            // Hunger up to now first, so the pause starts now.
            val tick = HungerRules.advance(p.hunger, nowMs, Progression.levelFor(p.xp), p.restUntilMs, p.subscribed(nowMs), p.hungerCapBonus, Defense.percent(defense()))
            val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
            savePlayer(
                p.copy(
                    hunger = tick.state,
                    hp = (p.hp - tick.hpLoss).coerceAtLeast(0),
                    streak = p.streak.copy(restTickets = p.streak.restTickets - 1),
                    restUntilMs = ItemRules.restUntil(today, zone),
                ).toEntity(),
            )
            return@withTransaction ItemCheck.OK
        }
        if (itemCount(item) <= 0) return@withTransaction ItemCheck.NONE_OWNED
        if (item.kind == ItemKind.VACATION) {
            val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
            val s = StreakRules.rollover(p.streak, today).streak
            val (check, next) = StreakRules.takeVacation(s, today, onVacation(today))
            if (check != ItemCheck.OK) return@withTransaction check
            dao.insertLedger(
                LedgerEntity(currency = "ITEM", delta = -1, reason = "VACATION", sessionId = null,
                    idempotencyKey = StreakRules.vacationKey(today), createdAtMs = nowMs),
            )
            addItem(item, -1)
            savePlayer(p.copy(streak = next).toEntity())
            return@withTransaction ItemCheck.OK
        }
        val next = when (item.kind) {
            ItemKind.HEAL -> {
                val max = p.maxHp()
                if (p.hp >= max) return@withTransaction ItemCheck.HP_FULL
                // Healing grows with max HP, like everything else that moves HP (LevelScale).
                p.copy(hp = (p.hp + LevelScale.hp(item.power, Progression.levelFor(p.xp))).coerceAtMost(max))
            }
            ItemKind.FOOD -> {
                if (p.hunger.hunger <= 0) return@withTransaction ItemCheck.NOT_HUNGRY
                p.copy(hunger = HungerRules.eat(p.hunger, item.power, Progression.levelFor(p.xp)))
            }
            ItemKind.BOOST -> p.copy(coinBoosts = p.coinBoosts + 1)
            ItemKind.BUFF -> p.copy(buffs = Buffs.activate(p.buffs, item.buff!!, nowMs))
            ItemKind.FULL -> {
                // Hunger up to now, then no hunger for the pill's hours.
                val tick = HungerRules.advance(p.hunger, nowMs, Progression.levelFor(p.xp), p.restUntilMs, p.subscribed(nowMs), p.hungerCapBonus, Defense.percent(defense()))
                p.copy(
                    hunger = tick.state,
                    hp = (p.hp - tick.hpLoss).coerceAtLeast(0),
                    restUntilMs = maxOf(p.restUntilMs, nowMs) + item.power * 3_600_000L,
                )
            }
            ItemKind.ELIXIR -> {
                val max = p.maxHp()
                if (p.hp >= max && p.hunger.hunger <= 0) return@withTransaction ItemCheck.NOTHING_TO_DO
                p.copy(hp = (p.hp + LevelScale.hp(item.power, Progression.levelFor(p.xp))).coerceAtMost(max), hunger = HungerRules.eat(p.hunger, item.power, Progression.levelFor(p.xp)))
            }
            else -> return@withTransaction ItemCheck.NOT_USABLE
        }
        addItem(item, -1)
        savePlayer(next.toEntity())
        ItemCheck.OK
    }

    data class FertilizeResult(val check: ItemCheck, val restored: Set<Tile> = emptySet())

    /** Restores every scorched tile in the fertilizer's square around ([x], [y]). */
    suspend fun useFertilizer(item: ShopItem, x: Int, y: Int): FertilizeResult = db.withTransaction {
        require(item.kind == ItemKind.FERTILIZE)
        if (itemCount(item) <= 0) return@withTransaction FertilizeResult(ItemCheck.NONE_OWNED)
        val damaged = dao.tiles().filter { it.damaged && it.owned }.map { Tile(it.x, it.y) }.toSet()
        val restored = ItemRules.fertilized(item, Tile(x, y), damaged)
        if (restored.isEmpty()) return@withTransaction FertilizeResult(ItemCheck.NOTHING_TO_RESTORE)
        addItem(item, -1)
        restored.forEach { dao.setTileDamaged(it.x, it.y, false) }
        FertilizeResult(ItemCheck.OK, restored)
    }

    /** Buys a building into the bag (collection) to place later for free. */
    /** Buys [quantity] of a building into the bag in one go: all of them or none. */
    suspend fun buyBuilding(type: BuildingType, nowMs: Long, quantity: Int = 1, zone: ZoneId = ZoneId.systemDefault()): PlaceCheck = db.withTransaction {
        val p = player().toDomain()
        val level = Progression.levelFor(p.xp)
        val n = quantity.coerceAtLeast(1)
        val check = when {
            !type.purchasable -> PlaceCheck.NOT_PURCHASABLE
            !IslandRules.inSeason(type, Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate(), level) -> PlaceCheck.OUT_OF_SEASON
            type.subscriberOnly && !p.subscribed(nowMs) -> PlaceCheck.MEMBERS_ONLY
            level < type.unlockLevel -> PlaceCheck.LOCKED
            p.coins < com.islandsurvival.app.domain.ShopSale.price(type.cost, p.onSale(nowMs)) * n -> PlaceCheck.NOT_ENOUGH_COINS
            p.diamonds < com.islandsurvival.app.domain.ShopSale.price(type.diamondCost, p.onSale(nowMs)) * n -> PlaceCheck.NOT_ENOUGH_DIAMONDS
            else -> PlaceCheck.OK
        }
        if (check != PlaceCheck.OK) return@withTransaction check
        val sale = p.onSale(nowMs)
        if (type.premium) {
            spendDiamonds(p, com.islandsurvival.app.domain.ShopSale.price(type.diamondCost, sale) * n, "BUY_${type.name}", nowMs)
        } else {
            spend(p, com.islandsurvival.app.domain.ShopSale.price(type.cost, sale) * n, "BUY_${type.name}", nowMs)
        }
        addInventory(type, +n, countAsObtained = true)
        PlaceCheck.OK
    }

    /**
     * 過季限定 (1.0.0): a pass theme's building, bought by a member with diamonds once its month
     * is over ([com.islandsurvival.app.domain.PassThemes.buyable]). One at a time; into the bag.
     * The ledger reason is BUY_<building> like any diamond building, so the save check reads it.
     */
    suspend fun buyLimited(type: BuildingType, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): PlaceCheck = db.withTransaction {
        val p = player().toDomain()
        val price = com.islandsurvival.app.domain.PassThemes.price(type) ?: return@withTransaction PlaceCheck.NOT_PURCHASABLE
        val check = when {
            !com.islandsurvival.app.domain.PassThemes.buyable(type, com.islandsurvival.app.domain.PassThemes.today(nowMs, zone)) -> PlaceCheck.PASS_SEASON
            !p.subscribed(nowMs) -> PlaceCheck.MEMBERS_ONLY
            p.diamonds < price -> PlaceCheck.NOT_ENOUGH_DIAMONDS
            else -> PlaceCheck.OK
        }
        if (check != PlaceCheck.OK) return@withTransaction check
        spendDiamonds(p, price, "BUY_${type.name}", nowMs)
        addInventory(type, +1, countAsObtained = true)
        PlaceCheck.OK
    }

    // ---- Animals (競賽版): bought straight onto the island; the bag only keeps recalled ones ----

    /** What buying animals did: [placed] went onto the island, [toBag] waited in the bag (no free land). */
    data class AnimalBuy(val check: PlaceCheck, val placed: Int = 0, val toBag: Int = 0)

    /** A random free tile of the island an animal can start from, or null when there is none. */
    private suspend fun freeTileFor(type: BuildingType, random: kotlin.random.Random): Tile? {
        val (_, b, d) = islandState()
        val land = ownedLand()
        return land.filter { t ->
            IslandRules.fits(type, t.x, t.y, land) && !IslandRules.onDamaged(type, t.x, t.y, d) &&
                !IslandRules.occupied(t.x, t.y, b, null, type)
        }.randomOrNull(random)
    }

    /** Buys [quantity] of an animal and lets them out on the island right away. */
    suspend fun buyAnimal(type: BuildingType, nowMs: Long, quantity: Int = 1, random: kotlin.random.Random = kotlin.random.Random.Default): AnimalBuy = db.withTransaction {
        val check = buyBuilding(type, nowMs, quantity)
        if (check != PlaceCheck.OK) return@withTransaction AnimalBuy(check)
        var placed = 0
        repeat(quantity.coerceAtLeast(1)) { if (releaseAnimal(type, nowMs, random) == PlaceCheck.OK) placed++ }
        AnimalBuy(PlaceCheck.OK, placed, quantity.coerceAtLeast(1) - placed)
    }

    /** One [type] from the bag goes out onto a free tile of the island. */
    suspend fun releaseAnimal(type: BuildingType, nowMs: Long, random: kotlin.random.Random = kotlin.random.Random.Default): PlaceCheck = db.withTransaction {
        if ((dao.inventory(type.name)?.count ?: 0) < 1) return@withTransaction PlaceCheck.NOT_IN_COLLECTION
        val tile = freeTileFor(type, random) ?: return@withTransaction PlaceCheck.NO_FREE_LAND
        placeCollected(type, tile.x, tile.y, nowMs).check
    }

    /** One [type] comes back from the island into the bag (the most recently let out). */
    suspend fun recallAnimal(type: BuildingType): PlaceCheck = db.withTransaction {
        val (_, b, _) = islandState()
        val one = b.filter { it.type == type }.maxByOrNull { it.id } ?: return@withTransaction PlaceCheck.NOT_ON_ISLAND
        returnToBag(one.id)
    }

    /** Test tool: jumps to [level] (XP at the start of it); HP is kept within the new maximum. */
    suspend fun setLevel(level: Int) = db.withTransaction {
        val p = player().toDomain()
        val target = level.coerceIn(1, Progression.MAX_LEVEL)
        savePlayer(p.copy(xp = Progression.xpForLevel(target), hp = p.hp.coerceAtMost(p.maxHp(target))).toEntity())
    }

    // ---- Newbie quests, ads, membership ---------------------------------------------------

    suspend fun newbieProgress(): NewbieProgress {
        val done = buildSet {
            if (dao.countCompletedSessions() > 0) add(NewbieTask.FIRST_FOCUS)
            if (dao.countLedgerReason("BUY_%") > 0) add(NewbieTask.FIRST_BUILD)
            if (dao.countLedgerReason("CLAIM_%") > 0) add(NewbieTask.FIRST_CLAIM)
            if (dao.enabledBlockedApps().isNotEmpty()) add(NewbieTask.BLOCK_APP)
            if (dao.countLedgerReason("ITEM_BUY_%") > 0) add(NewbieTask.FIRST_ITEM)
            // An earlier fishing cast still counts (the task it replaced).
            if (dao.ledgerKeysWithPrefix("event:").isNotEmpty() || dao.ledgerKeysWithPrefix("fish:").isNotEmpty()) add(NewbieTask.FIRST_EVENT)
            if (dao.countLedgerKey(NEIGHBOR_MET) > 0) add(NewbieTask.MEET_NEIGHBOR)
        }
        return NewbieProgress(done, dao.countLedgerKey(NewbieRewards.LEDGER_KEY) > 0)
    }

    // ---- 回歸獎勵 (1.0.0) ---------------------------------------------------------------------

    /** The last 回歸獎勵 day, if any. */
    private suspend fun lastComeback(): LocalDate? =
        dao.ledgerKeysWithPrefix("${ComebackRules.KEY}:").mapNotNull { runCatching { LocalDate.parse(it.split(':')[1]) }.getOrNull() }.maxOrNull()

    /** Days away since [lastActive] if a 回歸獎勵 is due today, else null. */
    suspend fun comebackDue(lastActive: LocalDate, today: LocalDate): Int? {
        val p = player().toDomain()
        val vacation = dao.ledgerKeysWithPrefix("vacation:")
            .mapNotNull { runCatching { LocalDate.parse(it.removePrefix("vacation:")) }.getOrNull() }
            .count { it > lastActive && it < today }
        val away = ComebackRules.awayDays(lastActive, today, vacation)
        // A new island has nothing to come back to.
        val made = Instant.ofEpochMilli(p.createdAtMs).atZone(ZoneId.systemDefault()).toLocalDate()
        if (lastActive.isBefore(made)) return null
        return away.takeIf { ComebackRules.due(it, lastComeback(), today) }
    }

    /**
     * Gives the 回歸獎勵 once: HP full, hunger reset, burnt land repaired, the XP lost to Game Over
     * while away returned, a gift by level and the [BuffType.WELCOME_BACK] week.
     */
    suspend fun claimComeback(lastActive: LocalDate, today: LocalDate, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): ComebackGift? = db.withTransaction {
        val away = comebackDue(lastActive, today) ?: return@withTransaction null
        val key = ComebackRules.key(today)
        val id = dao.insertLedger(LedgerEntity(currency = "REWARD", delta = 0, reason = "COMEBACK", sessionId = null, idempotencyKey = key, createdAtMs = nowMs))
        if (id == -1L) return@withTransaction null
        val p = player().toDomain()
        val level = Progression.levelFor(p.xp)
        val since = lastActive.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val xpBack = (-dao.ledgerSumSince("XP_LOST", since)).coerceAtLeast(0)
        val burnt = dao.tiles().filter { it.damaged && it.owned }
        burnt.forEach { dao.setTileDamaged(it.x, it.y, false) }
        val gift = ComebackRules.gift(level, away).copy(xpBack = xpBack, repaired = burnt.size)
        addCoins(gift.coins, "COMEBACK", "$key:c", nowMs)
        note("DIAMONDS", gift.diamonds, "COMEBACK", "$key:d", nowMs)
        if (xpBack > 0) note("XP", xpBack, "COMEBACK", "$key:x", nowMs)
        val q = player().toDomain()
        val xp = q.xp + xpBack
        savePlayer(
            q.copy(
                xp = xp,
                diamonds = q.diamonds + gift.diamonds,
                hp = q.maxHp(Progression.levelFor(xp)),
                hunger = HungerState(updatedAtMs = nowMs),
                streak = StreakRules.addTickets(q.streak, gift.restTickets),
                buffs = Buffs.activate(q.buffs, BuffType.WELCOME_BACK, nowMs),
            ).toEntity(),
        )
        gift
    }

    // ---- 新手 14 天通行證 (1.0.0) ----------------------------------------------------------

    suspend fun starterPass(zone: ZoneId = ZoneId.systemDefault()): StarterPassState {
        val p = player().toDomain()
        val end = StarterPass.windowEnd(p.createdAtMs)
        val days = dao.settledSessionsBetween(p.createdAtMs - 24 * 3_600_000L, end)
            .filter { (it.status == FocusStatus.COMPLETED.name || it.status == FocusStatus.UNVERIFIED.name) && it.wallStartMs < end }
            .map { Instant.ofEpochMilli(it.wallStartMs).atZone(zone).toLocalDate() }
        val claimed = dao.ledgerKeysWithPrefix("${StarterPass.KEY}:").mapNotNull { it.removePrefix("${StarterPass.KEY}:").toIntOrNull() }.toSet()
        return StarterPassState(StarterPass.countDays(days), claimed, end)
    }

    /** Claims one opened cell of the starter pass, once. Returns what it gave, or null. */
    suspend fun claimStarterCell(day: Int, nowMs: Long): StarterCell? = db.withTransaction {
        val cell = StarterPass.cell(day) ?: return@withTransaction null
        if (day > starterPass().opened) return@withTransaction null
        val key = StarterPass.key(day)
        val id = dao.insertLedger(LedgerEntity(currency = "REWARD", delta = 0, reason = "STARTER_PASS", sessionId = null, idempotencyKey = key, createdAtMs = nowMs))
        if (id == -1L) return@withTransaction null
        if (cell.coins > 0) addCoins(cell.coins, "STARTER_PASS", "$key:c", nowMs)
        if (cell.flags > 0) addFlags(cell.flags, "STARTER_PASS", "$key:f", nowMs)
        if (cell.diamonds > 0) {
            note("DIAMONDS", cell.diamonds, "STARTER_PASS", "$key:d", nowMs)
            val p = player().toDomain()
            savePlayer(p.copy(diamonds = p.diamonds + cell.diamonds).toEntity())
        }
        cell.items.forEach { (item, n) -> giveItem(item, n) }
        cell.buildings.forEach { addInventory(it, +1, countAsObtained = true) }
        cell
    }

    /** Pays the newbie reward once, when every task is done. */
    suspend fun claimNewbieReward(nowMs: Long): Boolean = db.withTransaction {
        if (!newbieProgress().allDone) return@withTransaction false
        val id = dao.insertLedger(
            LedgerEntity(currency = "REWARD", delta = 0, reason = "NEWBIE", sessionId = null,
                idempotencyKey = NewbieRewards.LEDGER_KEY, createdAtMs = nowMs),
        )
        if (id == -1L) return@withTransaction false
        note("COINS", NewbieRewards.COINS, "NEWBIE", "${NewbieRewards.LEDGER_KEY}:c", nowMs)
        note("DIAMONDS", NewbieRewards.DIAMONDS, "NEWBIE", "${NewbieRewards.LEDGER_KEY}:d", nowMs)
        val p = player().toDomain()
        savePlayer(
            p.copy(
                coins = p.coins + NewbieRewards.COINS,
                diamonds = p.diamonds + NewbieRewards.DIAMONDS,
                streak = StreakRules.addTickets(p.streak, NewbieRewards.REST_TICKETS),
            ).toEntity(),
        )
        NewbieRewards.ITEMS.forEach { (item, n) -> giveItem(item, n) }
        true
    }

    /** 廣告禮包 already opened on [today] (0..[AdChestRules.PER_DAY]). */
    suspend fun adChestsOpened(today: LocalDate): Int =
        dao.ledgerKeysWithPrefix("ad:$today:").count { it.removePrefix("ad:$today:").toIntOrNull() != null }

    /** The chests of today's next 廣告禮包, or null when all of today's are opened. */
    suspend fun nextAdChests(today: LocalDate, perDay: Int = AdChestRules.PER_DAY): Pair<Int, List<AdPrize>>? {
        val n = adChestsOpened(today) + 1
        if (n > perDay) return null
        val p = player().toDomain()
        return n to AdChestRules.chests(today, n, Progression.levelFor(p.xp), p.createdAtMs)
    }

    /**
     * Opens chest [pick] of the [n]th 廣告禮包 of [today] (members get twice as much). Paid once:
     * null when that 廣告禮包 was already opened or the day's are used up; otherwise what was won.
     */
    suspend fun claimAdChest(today: LocalDate, n: Int, pick: Int, nowMs: Long, perDay: Int = AdChestRules.PER_DAY): AdPrize? = db.withTransaction {
        if (n !in 1..perDay || pick !in 0 until AdChestRules.CHESTS) return@withTransaction null
        val p = player().toDomain()
        val chests = AdChestRules.chests(today, n, Progression.levelFor(p.xp), p.createdAtMs)
        val key = AdChestRules.key(today, n)
        val first = dao.insertLedger(LedgerEntity(currency = "AD", delta = 0, reason = "AD_CHEST", sessionId = null, idempotencyKey = key, createdAtMs = nowMs))
        if (first == -1L) return@withTransaction null
        val prize = chests[pick].times(if (p.subscribed(nowMs)) 2 else 1)
        when (prize.kind) {
            AdPrizeKind.COINS -> addCoins(prize.amount, "AD", "$key:c", nowMs)
            AdPrizeKind.DIAMONDS -> addDiamonds(prize.amount, "AD", "$key:d", nowMs)
            AdPrizeKind.FLAGS -> {
                dao.insertLedger(LedgerEntity(currency = "FLAG", delta = prize.amount, reason = "AD", sessionId = null, idempotencyKey = "$key:f", createdAtMs = nowMs))
                val q = player().toDomain()
                savePlayer(q.copy(flags = q.flags + prize.amount).toEntity())
            }
            AdPrizeKind.REST_TICKET -> {
                dao.insertLedger(LedgerEntity(currency = "ITEM", delta = prize.amount, reason = "AD_REST_TICKET", sessionId = null, idempotencyKey = "$key:t", createdAtMs = nowMs))
                val q = player().toDomain()
                savePlayer(q.copy(streak = StreakRules.addTickets(q.streak, prize.amount)).toEntity())
            }
            AdPrizeKind.ITEM -> {
                val item = prize.item!!
                dao.insertLedger(LedgerEntity(currency = "ITEM", delta = prize.amount, reason = "AD_${item.name}", sessionId = null, idempotencyKey = "$key:i", createdAtMs = nowMs))
                giveItem(item, prize.amount)
            }
        }
        prize
    }

    /** Starts or extends the membership by a month and hands out the welcome pack (once per token). */
    /**
     * One paid month of 島主月卡 (each Google Play renewal is a new [purchaseToken] key:
     * token#order). Adds 30 days, and at least up to [paidUntilMs] (when Google Play says the
     * month ends), plus the welcome items. False when this key was already granted.
     */
    suspend fun subscribe(purchaseToken: String, nowMs: Long, paidUntilMs: Long? = null): Boolean = db.withTransaction {
        val id = dao.insertLedger(
            LedgerEntity(currency = "MEMBER", delta = 1, reason = "SUBSCRIBE", sessionId = null,
                idempotencyKey = "purchase:$purchaseToken", createdAtMs = nowMs),
        )
        if (id == -1L) return@withTransaction false
        note("FLAG", Subscription.WELCOME_FLAGS, "SUBSCRIBE", "purchase:$purchaseToken:f", nowMs)
        val p = player().toDomain()
        savePlayer(
            p.copy(
                subscriptionUntilMs = maxOf(Subscription.extend(p.subscriptionUntilMs, nowMs), paidUntilMs ?: 0L),
                flags = p.flags + Subscription.WELCOME_FLAGS,
                streak = StreakRules.addTickets(p.streak, Subscription.WELCOME_REST_TICKETS),
            ).toEntity(),
        )
        Subscription.WELCOME_ITEMS.forEach { (item, n) -> giveItem(item, n) }
        markMemberPass(MonthlyPass.season(java.time.Instant.ofEpochMilli(nowMs).atZone(ZoneId.systemDefault()).toLocalDate()), nowMs)
        true
    }

    // ---- Monthly pass ----------------------------------------------------------------------

    private suspend fun addPassPoints(amount: Int, season: String, source: String, nowMs: Long): Boolean =
        dao.insertLedger(
            LedgerEntity(currency = "PASS", delta = amount, reason = "PASS_POINTS", sessionId = null,
                idempotencyKey = "pass-pt:$season:$source", createdAtMs = nowMs),
        ) != -1L

    suspend fun passPoints(season: String): Int = dao.ledgerSumWithPrefix("PASS", "pass-pt:$season:")
    suspend fun passPoints(month: YearMonth): Int = passPoints(month.toString())

    /** Points [ruleId] of [season] gave on [day]. */
    private suspend fun ruleGiven(season: String, ruleId: String, day: LocalDate): Int =
        dao.ledgerSumWithPrefix("PASS", "pass-pt:$season:$ruleId:$day:")

    /** Today's points from [season]'s focus-every-N-minutes rules (the pass page's "today" line). */
    suspend fun focusPassToday(season: PassSeason, today: LocalDate): Int =
        season.rules.filter { it.kind == PassRuleKind.FOCUS_RATE }.map { it.id }.distinct().sumOf { ruleGiven(season.key, it, today) }

    suspend fun focusPassToday(today: LocalDate): Int = focusPassToday(PassSeasons.monthly(MonthlyPass.season(today)), today)

    /**
     * Pass points for one finished session, in every pass open when it started (this month's
     * and special ones), by each pass's rules ([PassRulesEngine]). Returns the points added
     * (the most any one pass got, for the result line).
     */
    private suspend fun awardPassFocus(day: LocalDate, startMs: Long, sessionMinutes: Int, minutesToday: Int, sessionId: Long, nowMs: Long, livePercent: Int, zone: ZoneId): Int {
        val start = Instant.ofEpochMilli(startMs).atZone(zone).toLocalDateTime()
        val from = day.atStartOfDay(zone).toInstant().toEpochMilli()
        val earlier = dao.settledSessionsBetween(from, day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli())
            .filter { it.id != sessionId && (it.status == FocusStatus.COMPLETED.name || it.status == FocusStatus.UNVERIFIED.name) }
            .map { PassFocus(Instant.ofEpochMilli(it.wallStartMs).atZone(zone).toLocalDateTime(), it.effectiveMinutes ?: 0) }
        var best = 0
        // The player's day decides the month (as before 1.0.0); special passes open when the session started.
        for (season in listOf(PassSeasons.monthly(MonthlyPass.season(day), zone)) + PassSeasons.specials(startMs)) {
            val given = mutableMapOf<String, Int>()
            for (id in season.rules.map { it.id }.distinct()) given[id] = ruleGiven(season.key, id, day)
            val awards = PassRulesEngine.focus(season, PassFocus(start, sessionMinutes), sessionId, earlier, minutesToday, day) { given[it] ?: 0 }
            var got = 0
            for (a in awards) if (addPassPoints(a.points, season.key, a.source, nowMs)) got += a.points
            // 限時活動「通行證點數加成」: its own key, outside every rule's daily cap.
            val bonus = com.islandsurvival.app.domain.LiveOps.passBonus(got, livePercent)
            if (bonus > 0 && addPassPoints(bonus, season.key, "live:focus:$day:$sessionId", nowMs)) got += bonus
            best = maxOf(best, got)
        }
        return best
    }

    /** Pass points for a quest, all quests, a weekly goal or the day's first open, in every open pass. */
    private suspend fun awardPassEvent(kind: PassRuleKind, today: LocalDate, keyDay: LocalDate, what: String, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): Int {
        val at = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDateTime()
        var best = 0
        // The player's day decides the month (as before 1.0.0); a rule's daily cap counts by the key's day.
        for (season in listOf(PassSeasons.monthly(MonthlyPass.season(today), zone)) + PassSeasons.specials(nowMs)) {
            val given = mutableMapOf<String, Int>()
            for (id in season.rules.map { it.id }.distinct()) given[id] = ruleGiven(season.key, id, keyDay)
            var got = 0
            for (a in PassRulesEngine.event(season, kind, at, keyDay, what) { given[it] ?: 0 }) {
                if (addPassPoints(a.points, season.key, a.source, nowMs)) got += a.points
            }
            best = maxOf(best, got)
        }
        return best
    }

    /** The day's 每天打開 App points (rules set on the admin site), once a day. */
    suspend fun awardDailyOpen(nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): Int = db.withTransaction {
        val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        awardPassEvent(PassRuleKind.DAILY_OPEN, today, today, "open", nowMs, zone)
    }

    /**
     * Members get 豪華版 for every month they are members in: the mark is written on subscribing
     * and whenever the pass is opened while the membership is active, and it stays for that month.
     */
    suspend fun markMemberPass(month: YearMonth, nowMs: Long) {
        dao.insertLedger(
            LedgerEntity(currency = "PASS_PREMIUM", delta = 0, reason = "PASS_MEMBER", sessionId = null,
                idempotencyKey = "pass-member:$month", createdAtMs = nowMs),
        )
    }

    suspend fun passPremium(season: String): Boolean =
        dao.countLedgerKey("pass-member:$season") > 0 || dao.countLedgerKey("pass-role:$season") > 0 ||
            dao.countLedgerKey("pass-team:$season") > 0 ||
            dao.countLedgerReason("PASS_PREMIUM_$season") > 0

    suspend fun passPremium(month: YearMonth): Boolean = passPremium(month.toString())

    /** 1.0.0: the team's 群島月卡 gave [month]'s 豪華版 (the server counted the seat). True the first time. */
    suspend fun markTeamPass(month: String, nowMs: Long): Boolean =
        dao.insertLedger(
            LedgerEntity(currency = "PASS_PREMIUM", delta = 0, reason = "PASS_TEAM", sessionId = null,
                idempotencyKey = "pass-team:$month", createdAtMs = nowMs),
        ) != -1L

    /** Admin and Glory accounts get 豪華版 for every month they open the pass in. */
    suspend fun markRolePass(month: YearMonth, nowMs: Long) = markRolePass(month.toString(), nowMs)

    suspend fun markRolePass(month: String, nowMs: Long) {
        dao.insertLedger(
            LedgerEntity(currency = "PASS_PREMIUM", delta = 0, reason = "PASS_ROLE", sessionId = null,
                idempotencyKey = "pass-role:$month", createdAtMs = nowMs),
        )
    }

    /**
     * 0.47.3 filled admins' pass to tier 50 and claimed everything; that was a misunderstanding
     * (admins get 豪華版, not the rewards). This takes it back once: the filled points and the
     * month's claims go, so the pass shows real progress again, and the permanent max HP and
     * hunger cap those claims gave are removed. XP, items and coins stay. Returns true if it ran.
     */
    suspend fun undoAdminFill(): Boolean = db.withTransaction {
        val months = dao.ledgerKeysWithPrefix("pass-pt:")
            .filter { ":admin:" in it }
            .mapNotNull { it.split(':').getOrNull(1) }
            .distinct()
        if (months.isEmpty()) return@withTransaction false
        var maxHp = 0
        var hungerCap = 0
        for (m in months) {
            val month = runCatching { YearMonth.parse(m) }.getOrNull() ?: continue
            passClaimed(month, false).forEach { t ->
                MonthlyPass.free(t, month).let { maxHp += it.maxHp; hungerCap += it.hungerCap }
            }
            passClaimed(month, true).forEach { t ->
                MonthlyPass.premium(t, month).let { maxHp += it.maxHp; hungerCap += it.hungerCap }
            }
            dao.deleteLedgerWithPrefix("pass-pt:$m:admin:")
            dao.deleteLedgerWithPrefix("pass-free:$m:")
            dao.deleteLedgerWithPrefix("pass-plus:$m:")
        }
        val p = player().toDomain()
        val np = p.copy(
            maxHpBonus = (p.maxHpBonus - maxHp).coerceAtLeast(0),
            hungerCapBonus = (p.hungerCapBonus - hungerCap).coerceAtLeast(0),
        )
        savePlayer(np.copy(hp = np.hp.coerceAtMost(np.maxHp())).toEntity())
        true
    }

    /** 推薦碼 diamonds, once per claim ([key] is the server's handed-out total after it). */
    suspend fun grantReferralDiamonds(amount: Int, key: Int, nowMs: Long): Boolean = db.withTransaction {
        if (amount <= 0) return@withTransaction false
        val id = dao.insertLedger(
            LedgerEntity(currency = "DIAMONDS", delta = amount, reason = "REFERRAL", sessionId = null,
                idempotencyKey = "referral:$key", createdAtMs = nowMs),
        )
        if (id == -1L) return@withTransaction false
        val p = player().toDomain()
        savePlayer(p.copy(diamonds = p.diamonds + amount).toEntity())
        true
    }

    /** 0.85.2: the balances 無限資源 will hide, to put back when it's switched off. */
    suspend fun unlimitedSnapshot(): com.islandsurvival.app.domain.UnlimitedSnapshot = db.withTransaction {
        val p = (dao.player() ?: return@withTransaction com.islandsurvival.app.domain.UnlimitedSnapshot(0, 0, 0, 0, emptyMap())).toDomain()
        com.islandsurvival.app.domain.UnlimitedSnapshot(
            p.coins, p.diamonds, p.flags, p.streak.restTickets,
            ShopItem.entries.filter { it.kind != ItemKind.FLAG && it.kind != ItemKind.REST }.associateWith { itemCount(it) }.filterValues { it > 0 },
            memberUntilMs = p.subscriptionUntilMs,
        )
    }

    /** 無限資源 switched off: the balances from before it was on. */
    suspend fun restoreUnlimited(s: com.islandsurvival.app.domain.UnlimitedSnapshot) = db.withTransaction {
        val p = player().toDomain()
        savePlayer(
            p.copy(
                coins = s.coins, diamonds = s.diamonds, flags = s.flags, streak = p.streak.copy(restTickets = s.restTickets.coerceIn(0, StreakRules.MAX_TICKETS)),
                // 1.0.8: the 島主月卡 goes back to when it really ended (an old snapshot without it: left as it is).
                subscriptionUntilMs = if (s.memberUntilMs >= 0) s.memberUntilMs else p.subscriptionUntilMs,
            ).toEntity(),
        )
        ShopItem.entries.filter { it.kind != ItemKind.FLAG && it.kind != ItemKind.REST }.forEach { item ->
            val diff = (s.items[item] ?: 0) - itemCount(item)
            if (diff != 0) addItem(item, diff)
        }
    }

    /** Buys 豪華版 for [month] (one purchase token, once a month). */
    suspend fun grantPassPremium(month: YearMonth, purchaseToken: String, nowMs: Long): Boolean = grantPassPremium(month.toString(), purchaseToken, nowMs)

    /** Buys 豪華版 for a pass by its key: a month, or a special pass ("sp-…"). */
    suspend fun grantPassPremium(month: String, purchaseToken: String, nowMs: Long): Boolean = db.withTransaction {
        if (passPremium(month)) return@withTransaction false
        dao.insertLedger(
            LedgerEntity(currency = "PASS_PREMIUM", delta = 1, reason = "PASS_PREMIUM_$month", sessionId = null,
                idempotencyKey = "purchase:$purchaseToken", createdAtMs = nowMs),
        ) != -1L
    }

    /** Tiers already claimed on each track this month. */
    suspend fun passClaimed(month: YearMonth, premium: Boolean): Set<Int> = passClaimed(month.toString(), premium)

    suspend fun passClaimed(month: String, premium: Boolean): Set<Int> =
        dao.ledgerKeysWithPrefix(passClaimPrefix(month, premium)).mapNotNull { it.substringAfterLast(':').toIntOrNull() }.toSet()

    private fun passClaimPrefix(month: String, premium: Boolean) = if (premium) "pass-plus:$month:" else "pass-free:$month:"

    /** Claims one tier on one track. Returns what it gave, or null if it can't be claimed. */
    suspend fun claimPassTier(month: YearMonth, tier: Int, premium: Boolean, nowMs: Long): PassGift? =
        claimPassTier(month.toString(), tier, premium, nowMs)

    suspend fun claimPassTier(month: String, tier: Int, premium: Boolean, nowMs: Long): PassGift? = db.withTransaction {
        val season = PassSeasons.find(month) ?: return@withTransaction null
        // An ended pass: 7 more days to claim, then it's closed.
        if (!PassSeasons.claimable(season, nowMs)) return@withTransaction null
        if (tier !in 1..season.tiers || tier > season.tier(passPoints(month))) return@withTransaction null
        if (premium && (!season.hasPremium || !passPremium(month))) return@withTransaction null
        val id = dao.insertLedger(
            LedgerEntity(currency = "PASS_TIER", delta = 0, reason = if (premium) "PASS_PLUS" else "PASS_FREE", sessionId = null,
                idempotencyKey = passClaimPrefix(month, premium) + tier, createdAtMs = nowMs),
        )
        if (id == -1L) return@withTransaction null
        val gift = season.gift(tier, premium)
        val marker = passClaimPrefix(month, premium) + tier
        val why = if (premium) "PASS_PLUS" else "PASS_FREE"
        note("COINS", gift.coins, why, "$marker:c", nowMs)
        if (gift.diamonds != 0) note("DIAMONDS", gift.diamonds, why, "$marker:d", nowMs)
        if (gift.xp != 0) note("XP", gift.xp, why, "$marker:x", nowMs)
        if (gift.flags != 0) note("FLAG", gift.flags, why, "$marker:f", nowMs)
        val p = player().toDomain()
        savePlayer(
            p.copy(
                coins = p.coins + gift.coins,
                diamonds = p.diamonds + gift.diamonds,
                flags = p.flags + gift.flags,
                xp = p.xp + gift.xp,
                // More max HP comes filled in.
                maxHpBonus = p.maxHpBonus + gift.maxHp,
                hp = p.hp + gift.maxHp,
                hungerCapBonus = p.hungerCapBonus + gift.hungerCap,
            ).toEntity(),
        )
        gift.items.forEach { (item, n) -> giveItem(item, n) }
        gift.buildings.forEach { addInventory(it, +1, countAsObtained = true) }
        gift.raids.groupingBy { it }.eachCount().forEach { (k, n) -> addRaidItem(k, n, "$marker:raid:${k.wire}", nowMs) }
        if (gift.xp > 0) grantLevelUps(p.xp, p.xp + gift.xp, p.createdAtMs, nowMs)
        gift
    }

    /** Claims every open tier on both tracks (豪華版 only when owned). */
    suspend fun claimAllPass(month: YearMonth, nowMs: Long): List<PassGift> = claimAllPass(month.toString(), nowMs)

    suspend fun claimAllPass(month: String, nowMs: Long): List<PassGift> {
        val season = PassSeasons.find(month) ?: return emptyList()
        val reached = season.tier(passPoints(month))
        val premium = season.hasPremium && passPremium(month)
        val free = passClaimed(month, false)
        val plus = passClaimed(month, true)
        return (1..reached).flatMap { t ->
            listOfNotNull(
                if (t !in free) claimPassTier(month, t, false, nowMs) else null,
                if (premium && t !in plus) claimPassTier(month, t, true, nowMs) else null,
            )
        }
    }

    suspend fun weekDigest(today: LocalDate, zone: ZoneId = ZoneId.systemDefault()): WeekDigest {
        val start = WeeklyGoals.weekStart(today)
        val from = start.atStartOfDay(zone).toInstant().toEpochMilli()
        val to = start.plusDays(7).atStartOfDay(zone).toInstant().toEpochMilli()
        val sessions = dao.settledSessionsBetween(from, to).map { s ->
            val at = Instant.ofEpochMilli(s.wallStartMs).atZone(zone)
            WeekSession(
                day = at.toLocalDate(),
                completed = s.status == FocusStatus.COMPLETED.name || s.status == FocusStatus.UNVERIFIED.name,
                targetMinutes = s.targetMinutes,
                effectiveMinutes = s.effectiveMinutes ?: 0,
                pauseCount = s.pauseCount,
                startHour = at.hour,
            )
        }
        val days = (0L until 7L).map { start.plusDays(it).toString() }.toSet()
        val quests = dao.ledgerKeysWithPrefix("quest:").count { k ->
            val parts = k.split(':')
            parts.size == 3 && parts[1] in days && parts[2] != "all"
        }
        val goal = player().toDomain().dailyGoalMinutes
        return WeekDigest(sessions, dao.placedBetween(from, to), quests, goal)
    }

    suspend fun weeklyClaimed(today: LocalDate): Set<String> =
        dao.ledgerKeysWithPrefix("pass-week:${WeeklyGoals.weekStart(today)}:").map { it.substringAfterLast(':') }.toSet()

    /** Claims a finished weekly goal: its points go to the month it is claimed in. */
    suspend fun claimWeeklyGoal(goal: WeeklyGoal, today: LocalDate, nowMs: Long): Boolean = db.withTransaction {
        val start = WeeklyGoals.weekStart(today)
        if (goal !in WeeklyGoals.forWeek(start)) return@withTransaction false
        if (!WeeklyGoals.progress(goal, weekDigest(today)).done) return@withTransaction false
        val id = dao.insertLedger(
            LedgerEntity(currency = "PASS_WEEK", delta = 0, reason = "PASS_WEEK_${goal.name}", sessionId = null,
                idempotencyKey = "pass-week:$start:${goal.name}", createdAtMs = nowMs),
        )
        if (id == -1L) return@withTransaction false
        awardPassEvent(PassRuleKind.WEEKLY_GOAL, today, start, goal.name, nowMs)
        true
    }

    suspend fun memberDailyClaimed(today: LocalDate): Boolean = dao.countLedgerKey(Subscription.dailyKey(today)) > 0

    suspend fun claimMemberDaily(today: LocalDate, nowMs: Long): Boolean = db.withTransaction {
        val p = player().toDomain()
        if (!p.subscribed(nowMs)) return@withTransaction false
        val id = dao.insertLedger(
            LedgerEntity(currency = "REWARD", delta = 0, reason = "MEMBER_DAILY", sessionId = null,
                idempotencyKey = Subscription.dailyKey(today), createdAtMs = nowMs),
        )
        if (id == -1L) return@withTransaction false
        note("FLAG", Subscription.DAILY_FLAGS, "MEMBER_DAILY", "${Subscription.dailyKey(today)}:f", nowMs)
        savePlayer(p.copy(flags = p.flags + Subscription.DAILY_FLAGS).toEntity())
        Subscription.DAILY_ITEMS.forEach { (item, n) -> giveItem(item, n) }
        true
    }

    suspend fun clearAll(nowMs: Long) {
        db.clearAllTables()
        ensureInitialized(nowMs)
    }
}
