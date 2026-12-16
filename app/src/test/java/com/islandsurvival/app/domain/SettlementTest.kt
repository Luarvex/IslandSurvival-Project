package com.islandsurvival.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.random.Random

class SettlementTest {
    private val min = 60_000L
    private val today = LocalDate.of(2026, 11, 3)
    private val now = 1_800_000_000_000L
    // Hunger not started yet (as in an upgraded save), so it doesn't affect the other tests.
    private val oldPlayer = PlayerState.new(now - 30L * 24 * 3_600_000).copy(lastDailyBonusDate = today, hunger = HungerState())

    private fun session(status: FocusStatus, target: Int = 25, activeMin: Int = target, clockChanged: Boolean = false, reboot: Boolean = false) =
        FocusSession(
            id = 42, targetMinutes = target, status = status, wallStartMs = now - target * min,
            elapsedStartMs = 0, bootCount = 1, activeMsAtEnd = activeMin * min,
            crossedReboot = reboot, clockChanged = clockChanged,
        )

    private fun violation(seconds: Long, c: Confidence = Confidence.HIGH, at: Long = 0) =
        Violation("com.instagram.android", now - 20 * min + at, now - 20 * min + at + seconds * 1000, c)

    private fun settle(
        s: FocusSession,
        v: List<Violation> = emptyList(),
        player: PlayerState = oldPlayer,
        monitoring: Boolean = true,
        damaged: List<Tile> = emptyList(),
    ) = Settlement.compute(
        s, v, monitoring, player, today, now, damaged,
        IslandRules.allTiles().filter { it !in damaged }, Random(1),
        zone = neutralZone,
    )

    // Sessions here start at 07:35 UTC; +13 h makes it 20:35, the night phase, which with no
    // lamps on the island adds nothing, so only the session-length bonus applies.
    private val neutralZone = java.time.ZoneOffset.ofHours(13)
    private val m25 = FocusRewards.lengthMultiplier(25)

    @Test
    fun `completion pays xp coins and hp`() {
        val r = settle(session(FocusStatus.COMPLETED, 25), player = oldPlayer.copy(hp = 50))
        assertEquals(25, r.effectiveMinutes)
        assertEquals(60, r.xp) // 50 × 1.21 for a 25-minute session
        assertEquals(91, r.coins) // 75 × 1.21
        assertEquals(0, r.hpDelta) // already at the cap
        assertEquals(oldPlayer.coins + 91, r.newPlayer.coins)
    }

    @Test
    fun `first completion of the day gives bonus`() {
        val p = oldPlayer.copy(lastDailyBonusDate = today.minusDays(1), hp = 20)
        val r = settle(session(FocusStatus.COMPLETED, 25), player = p)
        assertEquals(91, r.coins) // the daily coin bonus moved to the daily chest
        assertEquals(20 + 10, r.hpDelta) // 25 min → 6 HP with the length bonus, ×1.6 at HP 20 of 50
        assertEquals(today, r.newPlayer.lastDailyBonusDate)
    }

    @Test
    fun `long sessions heal more`() {
        val r = settle(session(FocusStatus.COMPLETED, 45), player = oldPlayer.copy(hp = 20))
        assertEquals(19, r.hpDelta) // 9 × 1.375 = 12, × 1.6
    }

    @Test
    fun `low hp recovers faster`() {
        val high = settle(session(FocusStatus.COMPLETED, 25), player = oldPlayer.copy(hp = 45))
        val low = settle(session(FocusStatus.COMPLETED, 25), player = oldPlayer.copy(hp = 5))
        assertEquals(5, high.hpDelta) // 6 × 1.1 = 7, capped at the Lv1 max of 50
        assertEquals(11, low.hpDelta) // 6 × 1.9
        assertTrue(low.notes.any { "加成" in it })
    }

    @Test
    fun `time in a sealed app doesn't count but costs no hp`() {
        val r = settle(session(FocusStatus.COMPLETED, 25), listOf(violation(120)), player = oldPlayer.copy(hp = 40))
        assertEquals(23, r.effectiveMinutes)
        assertEquals(6, r.hpDelta) // heal 5 × 1.2, nothing taken
        assertTrue(r.penalized.isEmpty())
        assertTrue(r.notes.any { "不扣 HP" in it })
        val many = settle(session(FocusStatus.COMPLETED, 25), (0 until 4).map { violation(30, at = it * 60_000L) }, player = oldPlayer.copy(hp = 40))
        assertEquals(6, many.hpDelta)
    }

    @Test
    fun `choosing to use a sealed app fails the session like giving up`() {
        val running = FocusEngine.start(25, TimeReading(now - 25 * min, 0, 1))
        val failed = FocusEngine.failForSealedApp(running, TimeReading(now - 25 * min, 0, 1), "Instagram")
        assertEquals(FocusStatus.ABANDONED, failed.status)
        assertEquals("Instagram", FocusRules.sealedAppLabel(failed))
        val r = settle(session(FocusStatus.ABANDONED, 25, activeMin = 0).copy(emergencyReason = failed.emergencyReason))
        assertEquals(-18, r.hpDelta) // the same as giving up with 25 minutes left
        assertTrue(r.notes.any { "Instagram" in it })
        val guarded = settle(
            session(FocusStatus.ABANDONED, 25, activeMin = 0).copy(emergencyReason = failed.emergencyReason),
            player = oldPlayer.copy(buffs = mapOf(BuffType.GUARD_SHIELD to BuffState(untilMs = now + 1))),
        )
        assertEquals(-9, guarded.hpDelta)
        assertNull(FocusRules.sealedAppLabel(running))
    }

    @Test
    fun `low confidence violations never cost hp`() {
        val r = settle(session(FocusStatus.COMPLETED, 25), listOf(violation(120, Confidence.LOW)), player = oldPlayer.copy(hp = 40))
        assertEquals(7, r.hpDelta)
        assertEquals(25, r.effectiveMinutes)
    }

    @Test
    fun `no monitoring means no penalty`() {
        val r = settle(session(FocusStatus.COMPLETED, 25), listOf(violation(120)), player = oldPlayer.copy(hp = 40), monitoring = false)
        assertEquals(7, r.hpDelta)
        assertTrue(r.penalized.isEmpty())
    }

    @Test
    fun `clock change disables penalties but keeps rewards`() {
        val r = settle(session(FocusStatus.COMPLETED, 25, clockChanged = true), listOf(violation(120)), player = oldPlayer.copy(hp = 40))
        assertEquals(7, r.hpDelta)
        assertEquals(60, r.xp)
    }

    @Test
    fun `abandon costs hp and gives half xp, no coins`() {
        val r = settle(session(FocusStatus.ABANDONED, 25, activeMin = 10))
        assertEquals(-13, r.hpDelta) // 15 minutes left: 5 + 15 / 2
        assertEquals(10, r.xp)
        assertEquals(-23, r.coins) // 15 × 1.5
    }

    @Test
    fun `defense takes some of the hp off giving up`() {
        val s = session(FocusStatus.ABANDONED, 25, activeMin = 10)
        fun quit(land: Int) = Settlement.compute(
            s, emptyList(), true, oldPlayer, today, now, emptyList(),
            IslandRules.allTiles(), Random(1), zone = neutralZone, defenseLand = land,
        )
        assertEquals(-13, quit(0).hpDelta)
        assertEquals(-11, quit(500).hpDelta) // 繁榮度 500 = 20% off: 13 − 2
        assertEquals(-6, quit(5_000).hpDelta) // at most 60% off: 13 − 7
        assertTrue(quit(500).notes.none { it.contains("防禦") }) // 1.0.14: works quietly, never shown
    }

    @Test
    fun `giving up later costs less`() {
        val early = settle(session(FocusStatus.ABANDONED, 25, activeMin = 0))
        val late = settle(session(FocusStatus.ABANDONED, 25, activeMin = 24))
        assertEquals(-18, early.hpDelta) // 25 minutes left
        assertEquals(-6, late.hpDelta) // 1 minute left
        assertTrue(early.coins < late.coins)
    }

    @Test
    fun `emergency exit is neutral and counts toward the daily limit`() {
        val r = settle(session(FocusStatus.EMERGENCY, 25, activeMin = 10), listOf(violation(120)))
        assertEquals(0, r.hpDelta)
        assertEquals(0, r.xp)
        assertEquals(0, r.coins)
        assertEquals(1, r.newPlayer.emergencyCountToday)
        assertEquals(1, r.newPlayer.emergencyLeft(today))
    }

    @Test
    fun `unverified session pays base rewards without hp or bonus`() {
        val p = oldPlayer.copy(lastDailyBonusDate = null, hp = 50)
        val r = settle(session(FocusStatus.UNVERIFIED, 25, reboot = true), listOf(violation(120)), player = p)
        assertEquals(0, r.hpDelta)
        assertEquals(23 * 3, r.coins) // violation time still subtracted
        assertEquals(null, r.newPlayer.lastDailyBonusDate)
    }

    @Test
    fun `minutes past the daily goal earn less`() {
        val p = oldPlayer.copy(focusCoinsDate = today, focusMinutesToday = 50) // goal 60
        val r = settle(session(FocusStatus.COMPLETED, 25), player = p)
        assertEquals(Math.round((10 * 3 + 15 * 1) * m25).toInt(), r.coins)
        assertEquals(60, r.xp)
        assertEquals(75, r.newPlayer.focusMinutesToday)
    }

    @Test
    fun `past twice the goal there are no coins and half xp`() {
        val p = oldPlayer.copy(focusCoinsDate = today, focusMinutesToday = 120)
        val r = settle(session(FocusStatus.COMPLETED, 25), player = p)
        assertEquals(0, r.coins)
        assertEquals(30, r.xp) // 25 × 1.21
    }

    @Test
    fun `reaching the goal opens the chest once and leaves the streak to daily quests`() {
        val p = oldPlayer.copy(focusCoinsDate = today, focusMinutesToday = 50,
            streak = Streak(count = 4, best = 4, lastDate = today.minusDays(1)))
        val r = settle(session(FocusStatus.COMPLETED, 25), player = p)
        assertTrue(r.goalReachedNow)
        // The streak now follows daily quests (GameRepository.updateStreak), not the focus goal.
        assertEquals(p.streak, r.newPlayer.streak)
        // A second session the same day doesn't reach it again.
        val r2 = settle(session(FocusStatus.COMPLETED, 25), player = r.newPlayer)
        assertFalse(r2.goalReachedNow)
    }

    @Test
    fun `abandoned minutes do not count toward the goal`() {
        val r = settle(session(FocusStatus.ABANDONED, 60, activeMin = 59))
        assertEquals(0, r.newPlayer.focusMinutesToday)
        assertFalse(r.goalReachedNow)
    }

    @Test
    fun `daily counters reset on a new day`() {
        val p = oldPlayer.copy(focusCoinsDate = today.minusDays(1), focusCoinsToday = 600, emergencyDate = today.minusDays(1), emergencyCountToday = 2)
        val r = settle(session(FocusStatus.COMPLETED, 25), player = p)
        assertEquals(91, r.coins)
        assertEquals(2, r.newPlayer.emergencyLeft(today))
    }

    @Test
    fun `hp reaching zero burns the whole territory and stays at zero`() {
        val r = settle(session(FocusStatus.ABANDONED, 25, activeMin = 1), player = oldPlayer.copy(hp = 5))
        assertTrue(r.disaster)
        assertEquals(IslandRules.allTiles().toSet(), r.scorched.toSet())
        assertEquals(0, r.newPlayer.hp)
        assertEquals(now, r.newPlayer.lastDisasterAtMs)
    }

    @Test
    fun `hp reaching zero is a game over - the level's xp gone, the level kept`() {
        val lv5 = Progression.xpForLevel(5) + 100 // part way through Lv5
        val r = settle(session(FocusStatus.ABANDONED, 25, activeMin = 10), player = oldPlayer.copy(hp = 5, xp = lv5))
        val g = r.gameOver!!
        assertEquals(5, g.fromLevel)
        assertEquals(5, g.toLevel)
        assertEquals(Progression.xpForLevel(5), r.newPlayer.xp) // the start of Lv5: 0 XP into it
        assertEquals(lv5 + r.xp - Progression.xpForLevel(5), g.xpLost) // what the session earned goes too
        assertNull(r.levelUp)
        assertTrue(r.notes.any { "Game Over" in it })
        assertTrue(r.ledger.any { it.currency == "XP_LOST" && it.delta == -g.xpLost })
    }

    @Test
    fun `game over at lv1 keeps lv1 with no xp`() {
        val r = settle(session(FocusStatus.ABANDONED, 25, activeMin = 1), player = oldPlayer.copy(hp = 5, xp = 40))
        assertEquals(GameOver(1, 1, 40 + r.xp), r.gameOver)
        assertEquals(0, r.newPlayer.xp)
    }

    @Test
    fun `no game over when hp was already zero or a fire charm holds it at 1`() {
        val already = settle(session(FocusStatus.ABANDONED, 25, activeMin = 1), player = oldPlayer.copy(hp = 0, xp = 1_000), damaged = IslandRules.allTiles())
        assertNull(already.gameOver)
        assertEquals(1_000 + already.xp, already.newPlayer.xp)
        val charm = Settlement.compute(
            session(FocusStatus.ABANDONED, 25, activeMin = 1), emptyList(), true, oldPlayer.copy(hp = 5, xp = 1_000), today, now,
            emptyList(), IslandRules.allTiles(), Random(1), hasFireCharm = true, zone = neutralZone,
        )
        assertNull(charm.gameOver)
        assertEquals(1, charm.newPlayer.hp)
    }

    @Test
    fun `the friendship bonus adds focus coins and xp`() {
        val plain = settle(session(FocusStatus.COMPLETED, 25), player = oldPlayer.copy(hp = 50))
        val bonded = Settlement.compute(
            session(FocusStatus.COMPLETED, 25), emptyList(), true, oldPlayer.copy(hp = 50), today, now,
            emptyList(), IslandRules.allTiles(), Random(1), zone = neutralZone, bond = BondRules.buff(10),
        )
        assertEquals(plain.coins * 118 / 100, bonded.coins)
        assertEquals(plain.xp * 118 / 100, bonded.xp)
        assertTrue(bonded.notes.any { it.startsWith("友誼加成") })
        // Not for a session given up.
        val quit = Settlement.compute(
            session(FocusStatus.ABANDONED, 25, activeMin = 1), emptyList(), true, oldPlayer.copy(hp = 50), today, now,
            emptyList(), IslandRules.allTiles(), Random(1), zone = neutralZone, bond = BondRules.buff(10),
        )
        val quitPlain = Settlement.compute(
            session(FocusStatus.ABANDONED, 25, activeMin = 1), emptyList(), true, oldPlayer.copy(hp = 50), today, now,
            emptyList(), IslandRules.allTiles(), Random(1), zone = neutralZone,
        )
        assertEquals(quitPlain.coins, quit.coins)
        assertEquals(quitPlain.xp, quit.xp)
    }

    @Test
    fun `game over rules`() {
        assertTrue(GameOverRules.happens(3, 0))
        assertFalse(GameOverRules.happens(0, 0))
        assertFalse(GameOverRules.happens(3, 1))
        val (xp, g) = GameOverRules.penalty(Progression.xpForLevel(100) + 5_000) // past the top
        assertEquals(Progression.xpForLevel(100), xp)
        assertEquals(100, g.fromLevel)
        assertEquals(100, g.toLevel)
        assertEquals(5_000, g.xpLost)
        assertEquals(0 to GameOver(1, 1, 0), GameOverRules.penalty(0))
    }

    @Test
    fun `new players are not protected from the fire`() {
        val p = PlayerState.new(now - 3_600_000).copy(hp = 5)
        val r = settle(session(FocusStatus.ABANDONED, 25, activeMin = 1), player = p)
        assertTrue(r.disaster)
        assertEquals(0, r.newPlayer.hp)
    }

    @Test
    fun `fire burns only the land that is still intact`() {
        val damaged = IslandRules.allTiles().take(4)
        val r = settle(session(FocusStatus.ABANDONED, 25, activeMin = 1), player = oldPlayer.copy(hp = 5), damaged = damaged)
        assertEquals(IslandRules.allTiles().drop(4).toSet(), r.scorched.toSet())
    }

    @Test
    fun `an island that is already burned has nothing left to burn`() {
        val r = settle(session(FocusStatus.ABANDONED, 25, activeMin = 1), player = oldPlayer.copy(hp = 0), damaged = IslandRules.allTiles())
        assertFalse(r.disaster)
        assertTrue(r.scorched.isEmpty())
        assertEquals(0, r.newPlayer.hp)
    }

    @Test
    fun `focus brings hp back up from zero`() {
        val r = settle(session(FocusStatus.COMPLETED, 25), player = oldPlayer.copy(hp = 0), damaged = IslandRules.allTiles())
        assertEquals(12, r.newPlayer.hp) // 6 × 2.0 comeback bonus
        assertEquals(1, r.repaired.size)
        assertFalse(r.disaster)
    }

    @Test
    fun `completion repairs one damaged tile`() {
        val r = settle(session(FocusStatus.COMPLETED, 25), damaged = listOf(Tile(1, 1), Tile(2, 2)))
        assertEquals(listOf(Tile(1, 1)), r.repaired)
    }

    @Test
    fun `levelling up gives no diamonds`() {
        val p = oldPlayer.copy(xp = 40, diamonds = 0) // 60 XP reaches Lv2
        val r = settle(session(FocusStatus.COMPLETED, 25), player = p)
        assertEquals(2, r.levelUp)
        assertEquals(0, r.diamonds)
        assertEquals(0, r.newPlayer.diamonds)
        assertEquals(null, settle(session(FocusStatus.COMPLETED, 15)).levelUp) // 34 XP < 60
    }

    @Test
    fun `a mine run pays a diamond every five minutes, nothing when given up`() {
        // A stopwatch run: the target is the longest session, stopped after 47 minutes.
        fun run(status: FocusStatus, minutes: Int, mine: Boolean = true) = Settlement.compute(
            session(status, MineRules.MAX_MINUTES, activeMin = minutes), emptyList(), true, oldPlayer, today, now, emptyList(),
            IslandRules.allTiles(), Random(1), zone = neutralZone, mine = mine,
        )
        val r = run(FocusStatus.COMPLETED, 47)
        assertEquals(9, r.diamonds)
        assertEquals(9, r.newPlayer.diamonds)
        assertEquals(47, r.newPlayer.mineMinutes)
        // HP, diamonds and XP; no coins (0.80.23), even with a coin buff or the friendship bonus.
        assertEquals(0, r.coins)
        assertTrue(r.xp > 0)
        val boosted = Settlement.compute(
            session(FocusStatus.COMPLETED, MineRules.MAX_MINUTES, activeMin = 47), emptyList(), true,
            oldPlayer.copy(hp = 30, coinBoosts = 1), today, now, emptyList(), IslandRules.allTiles(), Random(1),
            zone = neutralZone, mine = true, bond = BondRules.buff(10),
        )
        assertEquals(0, boosted.coins)
        assertEquals(1, boosted.newPlayer.coinBoosts) // the coupon is kept for a normal session
        assertTrue(boosted.hpDelta > 0)
        assertTrue(r.notes.any { it.contains("挖到鑽石 +9") })
        assertEquals(MineRules.MAX_DIAMONDS, run(FocusStatus.COMPLETED, MineRules.MAX_MINUTES).diamonds)
        // Given up or a sealed app opened: the try is spent, nothing dug.
        val quit = run(FocusStatus.ABANDONED, 40)
        assertEquals(0, quit.diamonds)
        assertEquals(0, quit.newPlayer.mineMinutes)
        // The emergency exit pays what was dug (and nothing else).
        val out = run(FocusStatus.EMERGENCY, 40)
        assertEquals(8, out.diamonds)
        assertEquals(0, out.coins)
        // An ordinary session (even on a Monday) digs nothing.
        assertEquals(0, run(FocusStatus.COMPLETED, 60, mine = false).diamonds)
    }

    @Test
    fun `members get bonuses and a fire charm stops the wildfire`() {
        val member = oldPlayer.copy(subscriptionUntilMs = now + 1, hp = 50)
        val r = settle(session(FocusStatus.COMPLETED, 25), player = member)
        assertEquals(60 + 12, r.xp)
        assertEquals(91 + 18, r.coins)
        val boosted = settle(session(FocusStatus.COMPLETED, 25), player = oldPlayer.copy(coinBoosts = 1))
        assertEquals(182, boosted.coins)
        assertEquals(0, boosted.newPlayer.coinBoosts)
        val saved = Settlement.compute(
            session(FocusStatus.ABANDONED, 25, activeMin = 1), emptyList(), true, oldPlayer.copy(hp = 5), today, now,
            emptyList(), IslandRules.allTiles(), Random(1), hasFireCharm = true,
        )
        assertTrue(saved.charmUsed)
        assertFalse(saved.disaster)
        assertEquals(1, saved.newPlayer.hp)
    }

    @Test
    fun `hunger pauses during focus and the session feeds the island`() {
        val start = now - 25 * min
        val p = oldPlayer.copy(hp = 40, hunger = HungerState(60, start - 288 * min)) // +10 before the session (28.8 min a point)
        val r = settle(session(FocusStatus.COMPLETED, 25), player = p)
        assertEquals(70 - 50, r.newPlayer.hunger.hunger)
        assertTrue(r.notes.any { "補充了土地養分" in it })
    }

    @Test
    fun `a starving island loses hp at settlement and can burn`() {
        // Full hunger for two hours before an abandoned session: 6 ticks of 20 minutes (Lv1) = −60 HP.
        val start = now - 25 * min
        val p = oldPlayer.copy(hp = 50, hunger = HungerState(100, start - 7_200_000))
        val r = settle(session(FocusStatus.ABANDONED, 25, activeMin = 1), player = p)
        assertEquals(60, r.hungerHpLoss)
        assertEquals(0, r.newPlayer.hp) // −60 hunger, −15 abandon
        assertTrue(r.disaster)
    }

    @Test
    fun `max hp starts at 50 and grows with level`() {
        assertEquals(50, HpRules.max(1))
        assertEquals(55, HpRules.max(2)) // +5
        assertEquals(97, HpRules.max(10))
        assertEquals(451, HpRules.max(50))
        assertEquals(1_239, HpRules.max(100))
        assertEquals(5, HpRules.gain(2))
        assertEquals(20, HpRules.gain(100))
        assertTrue((2..100).all { HpRules.gain(it) in 5..20 })
        assertTrue((3..100).all { HpRules.gain(it) >= HpRules.gain(it - 1) }) // never shrinks
        assertTrue(HpRules.smoking(19, 50) && !HpRules.smoking(20, 50))
        assertTrue(HpRules.onFire(9, 50) && !HpRules.onFire(10, 50))
        // Over the cap (an older save at 100 HP) is brought down to the level's max.
        assertEquals(50, settle(session(FocusStatus.COMPLETED, 25), player = oldPlayer.copy(hp = 100)).newPlayer.hp)
    }

    @Test
    fun `longer sessions pay more per minute`() {
        val short = settle(session(FocusStatus.COMPLETED, 15))
        val long = settle(session(FocusStatus.COMPLETED, 60))
        assertTrue(long.xp.toDouble() / 60 > short.xp.toDouble() / 15)
        assertEquals(180, long.xp) // 120 × 1.5
    }

    @Test
    fun `time of day changes the rewards`() {
        fun at(hourOffset: Int) = Settlement.compute(
            session(FocusStatus.COMPLETED, 25), emptyList(), true, oldPlayer, today, now, emptyList(),
            IslandRules.allTiles(), Random(1), zone = java.time.ZoneOffset.ofHours(hourOffset), lights = 5,
        )
        val dawn = at(0) // 07:35
        val afternoon = at(10) // 17:35
        val night = at(13) // 20:35, 5 lamps → +10%
        assertEquals(DayPhase.DAWN, dawn.phase)
        assertEquals(72, dawn.xp) // 60 × 1.2
        assertEquals(DayPhase.AFTERNOON, afternoon.phase)
        assertEquals(100, afternoon.coins) // 91 × 1.1
        assertEquals(DayPhase.NIGHT, night.phase)
        assertEquals(100, night.coins)
    }

    @Test
    fun `buffs boost rewards and soften penalties`() {
        val nowBuffs = mapOf(
            BuffType.XP_BOOK to BuffState(charges = 1),
            BuffType.COIN_MAGNET to BuffState(untilMs = now + 3_600_000),
        )
        val r = settle(session(FocusStatus.COMPLETED, 25), player = oldPlayer.copy(buffs = nowBuffs))
        assertEquals(120, r.xp) // ×2
        assertEquals(136, r.coins) // 91 × 1.5
        assertTrue(BuffType.XP_BOOK !in r.newPlayer.buffs) // used up
        val grit = settle(session(FocusStatus.ABANDONED, 25, activeMin = 10), player = oldPlayer.copy(buffs = mapOf(BuffType.GRIT_BADGE to BuffState(untilMs = now + 1))))
        assertEquals(-6, grit.hpDelta) // 13 halved
    }

    @Test(expected = IllegalArgumentException::class)
    fun `running session cannot be settled`() {
        settle(session(FocusStatus.RUNNING))
    }
}

class LevelScaleTest {
    @org.junit.Test
    fun `numbers grow with the level and stay put at Lv1`() {
        org.junit.Assert.assertEquals(60, LevelScale.xp(60, 1))
        org.junit.Assert.assertEquals(120, LevelScale.xp(60, 21))
        org.junit.Assert.assertEquals(357, LevelScale.xp(60, 100)) // ×5.95
        org.junit.Assert.assertEquals(91, LevelScale.coins(91, 1))
        org.junit.Assert.assertEquals(470, LevelScale.coins(91, 51)) // ×5.17 (0.56.0: (level − 1) / 12)
        org.junit.Assert.assertEquals(15, LevelScale.hp(15, 1))
        // HP moves keep their share of the bar: −15 of 50 at Lv1 is about −30% at any level.
        for (lv in listOf(10, 50, 100)) {
            val share = LevelScale.hp(15, lv).toDouble() / HpRules.max(lv)
            org.junit.Assert.assertEquals(0.3, share, 0.01)
        }
        org.junit.Assert.assertEquals(10, HungerRules.starveHp(1))
        org.junit.Assert.assertEquals(248, HungerRules.starveHp(100))
    }
}
