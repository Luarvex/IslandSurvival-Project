package com.islandsurvival.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.random.Random

/** 0.85.2: 限時活動, 停權 and 系統信件 (docs/supabase/ops.sql). */
class LiveOpsTest {
    private val now = 1_800_000_000_000L
    private val h = 3_600_000L
    private fun ev(id: Long, kind: LiveEventKind, percent: Int, from: Long, to: Long, title: String = "活動$id") =
        LiveEvent(id, kind, percent, title, from, to)

    @Test
    fun `events count only while they are on and add up`() {
        val events = listOf(
            ev(1, LiveEventKind.COINS, 100, now - h, now + h, "週末雙倍金幣"),
            ev(2, LiveEventKind.COINS, 50, now - h, now + 2 * h, "加碼"),
            ev(3, LiveEventKind.XP, 30, now + h, now + 2 * h),
            ev(4, LiveEventKind.COINS, 300, now - 2 * h, now - h),
            ev(5, LiveEventKind.SHOP_SALE, 100, now - h, now + h),
        )
        val b = LiveOps.boost(events, now)
        assertEquals(150, b.coinPercent)
        assertEquals(0, b.xpPercent)
        assertEquals(listOf("週末雙倍金幣", "加碼"), b.titles)
        assertEquals(30, LiveOps.boost(events, now + h + 1).xpPercent)
        // Never more than MAX_PERCENT.
        assertEquals(LiveOps.MAX_PERCENT, LiveOps.boost(List(5) { ev(10L + it, LiveEventKind.XP, 200, now - h, now + h) }, now).xpPercent)
        assertTrue(LiveOps.boost(emptyList(), now).none)
        // An event ends at its end time.
        assertFalse(events[0].on(now + h))
    }

    @Test
    fun `1_0_0 kinds - pass points, ad chests, diamond bonus, login gifts`() {
        val gift = CodeReward("live:5", coins = 300, diamonds = 5)
        val events = listOf(
            ev(1, LiveEventKind.PASS_POINTS, 100, now - h, now + h),
            ev(2, LiveEventKind.PASS_POINTS, 50, now - h, now + h),
            ev(3, LiveEventKind.AD_CHEST, 2, now - h, now + h),
            ev(4, LiveEventKind.AD_CHEST, 4, now - h, now + h),
            ev(5, LiveEventKind.DIAMOND_BONUS, 20, now - h, now + h),
            ev(6, LiveEventKind.DIAMOND_BONUS, 50, now - h, now + h),
            LiveEvent(7, LiveEventKind.LOGIN_GIFT, 100, "登入禮", now - h, now + h, reward = gift, note = "每天來領"),
            LiveEvent(8, LiveEventKind.LOGIN_GIFT, 100, "空的", now - h, now + h),
        )
        val b = LiveOps.boost(events, now)
        assertEquals(150, b.passPercent)
        // Pass points alone don't change focus coins or XP.
        assertTrue(b.none)
        assertEquals(LiveOps.MAX_EXTRA_AD_CHESTS, LiveOps.extraAdChests(events, now))
        assertEquals(0, LiveOps.extraAdChests(events, now + h))
        // The biggest diamond bonus, not the sum.
        assertEquals(50, LiveOps.diamondBonusPercent(events, now))
        assertEquals(165, LiveOps.diamondBonus(330, 50))
        assertEquals(0, LiveOps.diamondBonus(330, 0))
        assertEquals(4, LiveOps.passBonus(9, 50))
        // Only events with a gift.
        assertEquals(listOf(7L), LiveOps.loginGifts(events, now).map { it.id })
        assertEquals("livegift:7:2026-12-13", LiveOps.giftKey(7, LocalDate.of(2026, 12, 13)))
        assertTrue(LiveOps.describe(listOf(events[6]), now).contains("每天來領"))
    }

    @Test
    fun `the pill and the words`() {
        assertEquals(" ×2", LiveOps.boostText(100))
        assertEquals(" ×3", LiveOps.boostText(200))
        assertEquals(" +50%", LiveOps.boostText(50))
        assertEquals("活動・專注金幣 ×2", LiveOps.pill(listOf(ev(1, LiveEventKind.COINS, 100, now - h, now + h)), now))
        assertEquals("活動・商店半價", LiveOps.pill(listOf(ev(1, LiveEventKind.SHOP_SALE, 100, now - h, now + h)), now))
        assertEquals("活動・2 個活動中", LiveOps.pill(listOf(ev(1, LiveEventKind.COINS, 100, now - h, now + h), ev(2, LiveEventKind.XP, 50, now - h, now + h)), now))
        assertNull(LiveOps.pill(listOf(ev(1, LiveEventKind.COINS, 100, now + h, now + 2 * h)), now))
        val zone = java.time.ZoneOffset.ofHours(8)
        val text = LiveOps.describe(listOf(ev(1, LiveEventKind.XP, 50, now - h, now + h, "期中考衝刺")), now, zone)
        assertEquals("期中考衝刺：專注經驗 +50%，到 " + LiveOps.endText(now + h, zone), text)
    }

    @Test
    fun `an event adds to a finished session's coins and XP`() {
        val today = LocalDate.of(2027, 1, 15)
        val player = PlayerState.new(now - 30L * 24 * h).copy(lastDailyBonusDate = today, hunger = HungerState(), hp = 20)
        fun settle(live: LiveBoost, status: FocusStatus = FocusStatus.COMPLETED, activeMin: Int = 25) = Settlement.compute(
            FocusSession(id = 7, targetMinutes = 25, status = status, wallStartMs = now - 25 * 60_000L, elapsedStartMs = 0, bootCount = 1, activeMsAtEnd = activeMin * 60_000L),
            emptyList(), true, player, today, now, emptyList(), IslandRules.allTiles(), Random(1),
            zone = java.time.ZoneOffset.ofHours(13), live = live,
        )
        val plain = settle(LiveBoost())
        val double = settle(LiveBoost(coinPercent = 100, xpPercent = 50, titles = listOf("週末雙倍")))
        assertTrue(plain.coins > 0)
        assertEquals(plain.coins * 2, double.coins)
        assertEquals(plain.xp * 150 / 100, double.xp)
        assertTrue(double.notes.any { it.startsWith("限時活動「週末雙倍」") })
        // Given up: nothing extra.
        val quit = settle(LiveBoost(coinPercent = 100), FocusStatus.ABANDONED, activeMin = 1)
        assertEquals(settle(LiveBoost(), FocusStatus.ABANDONED, activeMin = 1).coins, quit.coins)
        assertTrue(quit.notes.none { it.startsWith("限時活動") })
    }

    @Test
    fun `bans end on time and say what they stop`() {
        val social = AccountBan(BanKind.SOCIAL, "騷擾", now + h)
        assertTrue(social.active(now))
        assertFalse(social.active(now + h))
        assertTrue(AccountBan(BanKind.FULL, "", null).active(now + 1_000 * h))
        assertTrue(social.body.contains("不能加好友"))
        assertTrue(social.body.contains("原因：騷擾"))
        assertEquals("永久", AccountBan(BanKind.FULL, "", null).untilText)
        assertTrue(AccountBan(BanKind.FULL, "", null).body.contains("期限：永久"))
        assertEquals(BanKind.FULL, BanKind.of("full"))
        assertNull(BanKind.of("x"))
    }

    @Test
    fun `a letter in the mailbox says what comes with it`() {
        val gift = AdminMail(9, "補償", "昨天的問題，抱歉！", CodeReward("mail:9", coins = 500, items = listOf(ShopItem.POTION_SMALL to 2)), "2026-11-18T10:00:00+00:00", false)
        val m = AdminMailRules.inbox(gift, now)
        assertEquals("mail:9", m.id)
        assertEquals(InboxKind.GIFT, m.kind)
        assertEquals("昨天的問題，抱歉！\n\n附上：金幣 ×500、小傷藥 ×2", m.body)
        val plain = AdminMailRules.inbox(gift.copy(reward = null), now)
        assertEquals(InboxKind.ANNOUNCEMENT, plain.kind)
        assertEquals("昨天的問題，抱歉！", plain.body)
        assertEquals("adminmail:9", AdminMailRules.key(9))
    }

    @Test
    fun `the balances before unlimited round-trip`() {
        val s = UnlimitedSnapshot(1234, 56, 7, 2, mapOf(ShopItem.POTION_SMALL to 3, ShopItem.FIRE_CHARM to 1))
        assertEquals(s, UnlimitedSnapshot.decode(s.encode()))
        assertEquals(UnlimitedSnapshot(0, 0, 0, 0, emptyMap()), UnlimitedSnapshot.decode("0|0|0|0|"))
        assertNull(UnlimitedSnapshot.decode(""))
        assertNull(UnlimitedSnapshot.decode("1|2|x|4|"))
        // Unknown items are skipped.
        assertEquals(mapOf(ShopItem.FLAG_BOX to 2), UnlimitedSnapshot.decode("1|2|3|4|NOPE:5,FLAG_BOX:2")!!.items)
    }
}
