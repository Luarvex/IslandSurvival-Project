package com.islandsurvival.app.ui

import com.islandsurvival.app.data.toDomain
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.islandsurvival.app.data.GameDatabase
import com.islandsurvival.app.data.GameRepository
import com.islandsurvival.app.domain.BuildingCategory
import com.islandsurvival.app.domain.BuildingType
import com.islandsurvival.app.domain.PlayProducts
import com.islandsurvival.app.domain.Raid
import com.islandsurvival.app.domain.RaidClaim
import com.islandsurvival.app.domain.RaidDamage
import com.islandsurvival.app.domain.RaidEvent
import com.islandsurvival.app.domain.PlaceCheck
import com.islandsurvival.app.domain.RaidKind
import com.islandsurvival.app.domain.RaidPay
import com.islandsurvival.app.domain.Team
import com.islandsurvival.app.domain.TeamMember
import com.islandsurvival.app.domain.TeamRoom
import com.islandsurvival.app.domain.Teams
import com.islandsurvival.app.platform.CloudClient
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class TeamRulesTest {

    @Test
    fun raidsScaleWithTheTeamAndMatchTheServer() {
        // raid_spec() in docs/supabase/teams.sql has the same numbers.
        val sql = java.io.File("../docs/supabase/teams.sql").takeIf { it.exists() } ?: java.io.File("docs/supabase/teams.sql")
        val text = sql.readText()
        RaidKind.entries.forEach { k ->
            assertTrue("${k.wire} in raid_spec", text.contains("('${k.wire}', ${k.perMember}, ${k.hours}, '${k.pay.wire}', ${k.attackHours}, ${k.ragePerMember}, ${k.member})"))
        }
        // 37 for everyone (10 of them 副本券), 20 only members can open, 12 from the monthly pass; every one different.
        assertEquals(69, RaidKind.entries.size)
        assertEquals(20, RaidKind.entries.count { it.member })
        assertEquals((1..12).toList(), RaidKind.entries.filter { it.pass }.map { it.month }.sorted())
        assertTrue(RaidKind.entries.filter { it.pass }.all { !it.member && !it.inShop && it.price == 30 })
        assertEquals(12, RaidKind.entries.count { it.pay == com.islandsurvival.app.domain.RaidPay.TICKET })
        assertEquals(69, RaidKind.entries.map { it.wire }.toSet().size)
        assertEquals(69, RaidKind.entries.map { it.label }.toSet().size)
        assertTrue(RaidKind.entries.any { it.hasRage } && RaidKind.entries.any { !it.hasRage })
        RaidKind.entries.forEach { k ->
            assertTrue(k.wire, k.attackHours in 1..k.hours && k.attackPercent in 1..10)
            assertEquals(k.wire, k.hasRage, k.ultPercent > 0)
            // A whole raid's strikes (unguarded) stay under max HP.
            assertTrue(k.wire, k.hours / k.attackHours * k.attackPercent + (if (k.hasRage) k.perMember / k.ragePerMember * k.ultPercent else 0) < 100)
            assertEquals(3, k.endingPages(true).size)
            assertTrue(k.endingPages(true).last().contains(k.reward.building.label))
            assertTrue(k.endingPages(false).first().contains(k.label))
            val pages = k.storyPages(4)
            assertEquals(if (k.hasRage) 5 else 4, pages.size)
            assertTrue(pages.any { k.attackName in it })
        }
        assertEquals(140, RaidKind.PIRATE.hp(1))
        assertEquals(700, RaidKind.PIRATE.hp(10))
        // 1.0.6: the full reward needs 5% of the HP (the server's raid_full_need).
        assertEquals(7, Teams.fullRewardNeed(RaidKind.PIRATE.hp(1)))
        assertEquals(36, Teams.fullRewardNeed(RaidKind.of("phoenix")!!.hp(2)))
        assertEquals(1, Teams.fullRewardNeed(0))
        // A cheaper raid never pays back more coins than it cost and a 5-star never beats its old 9000.
        RaidKind.entries.filter { it.pay == com.islandsurvival.app.domain.RaidPay.COINS }.forEach { assertTrue(it.wire, it.reward.coins <= it.price * 2) }
        assertTrue(RaidKind.entries.all { it.reward.coins <= 1100 })
        // Every raid has its own building, only found there.
        val buildings = RaidKind.entries.map { it.reward.building }
        assertEquals(buildings.size, buildings.toSet().size)
        buildings.forEach {
            assertFalse(it.purchasable)
            assertEquals(BuildingCategory.COLLECTIBLE, BuildingCategory.of(it))
        }
        // A quarter of its reward at most (1.0.6).
        assertEquals(RaidKind.PIRATE.reward.coins / 4, Teams.consolation(RaidKind.PIRATE, 80))
        assertEquals(10, Teams.consolation(RaidKind.PIRATE, 5))
        assertTrue(RaidKind.entries.all { Teams.consolation(it, 10_000) < it.reward.coins })
    }

    @Test
    fun theTicketIsAPlayProduct() {
        assertEquals(Teams.TICKET_PRICE_TWD, PlayProducts.catalog[Teams.TICKET_PRODUCT])
        assertTrue(PlayProducts.all().any { it.first == "raid_ticket_off75" })
        assertEquals("團隊滿了（免費團隊最多 10 人，有群島月卡最多 20 人）", Teams.error("team_full"))
        // 群島月卡: NT$400, a one-time product like the rest.
        assertEquals(400, PlayProducts.catalog[Teams.CARD_PRODUCT])
        // 1.0.1: a monthly subscription, so no discounted copies.
        assertTrue(PlayProducts.isSubscription(Teams.CARD_PRODUCT))
        assertTrue(PlayProducts.all().none { it.first.startsWith("${Teams.CARD_PRODUCT}_off") })
        assertEquals(120, Teams.raidCoins(100, bonus = true))
        assertEquals(100, Teams.raidCoins(100, bonus = false))
        assertTrue(Teams.cardPerks().any { "20" in it } && Teams.cardPerks().any { "不含特殊通行證" in it })
        assertEquals("你已經在一個團隊裡了，先離開才能加入別的", com.islandsurvival.app.domain.FriendErrors.message("already_in_team"))
    }

    @Test
    fun readsTheServersTeam() {
        val t = CloudClient.parseTeam(
            """{"code":"K7PX2M","name":"讀書會","mine":true,
               "members":[{"id":"u1","name":"Amy","username":"amy","me":true,"leader":true,"raid":60},
                          {"id":"u2","name":"Bob","username":null,"me":false,"leader":false,"raid":25}],
               "room":{"code":"ABCDEF","name":"讀書會","members":2,"focusing":1},
               "raid":{"id":7,"kind":"pirate","hp":80,"done":85,"started":1000,"ends":2000,"won":true,"over":true,"mine":60,"by":"Amy","by_me":true,"paid":"coins"},
               "unclaimed":[{"id":7,"kind":"pirate","won":true,"minutes":60},{"id":8,"kind":"nope","won":false,"minutes":1}],
               "tickets":2}""",
        )!!
        assertEquals("讀書會", t.name)
        assertTrue(t.members[0].leader)
        assertEquals(25, t.members[1].raidMinutes)
        assertEquals(TeamRoom("ABCDEF", "讀書會", 2, 1), t.room)
        val r = t.raid!!
        assertEquals(RaidKind.PIRATE, r.kind)
        assertTrue(r.byMe)
        assertEquals(0, r.left)
        assertEquals(1f, r.progress)
        assertFalse(r.running(1500))
        assertEquals(listOf(RaidClaim(7, RaidKind.PIRATE, true, 60)), t.unclaimed) // an unknown raid is left out
        assertEquals(2, t.tickets)
        // Before 1.0.0's settings: the defaults.
        assertEquals(Teams.MAX_MEMBERS, t.max)
        assertTrue(t.showFocus && t.open && !t.hasCard && t.suspended == null)
        assertTrue(t.canProvide)
        assertNull(CloudClient.parseTeam("null"))
    }

    @Test
    fun readsTheLeadersSettingsTheCardAndFocusRecords() {
        val t = CloudClient.parseTeam(
            """{"code":"K7PX2M","name":"讀書會","mine":false,
               "members":[{"id":"u1","name":"Amy","me":true,"leader":false,"vice":true,"raid":0,
                           "focus":{"today":25,"week":90,"month":300,"sessions":[{"at":1000,"minutes":25}]}},
                          {"id":"u2","name":"Bob","me":false,"leader":true,"raid":0,"focus":null}],
               "unclaimed":[],"tickets":0,"notice":"週末衝副本","emblem":5,"max":20,"show_focus":false,"open":false,
               "raid_rule":"leader","suspended":null,"card":{"until":5000,"by":"Bob"},"pass_month":"2026-12"}""",
        )!!
        val me = t.me!!
        assertTrue(me.vice)
        assertEquals(com.islandsurvival.app.domain.MemberFocus(25, 90, 300, listOf(com.islandsurvival.app.domain.FocusMark(1000, 25))), me.focus)
        assertNull(t.members[1].focus) // hidden by the leader
        assertEquals("週末衝副本", t.notice)
        assertEquals(5, t.emblem)
        assertEquals(20, t.max)
        assertFalse(t.showFocus || t.open)
        assertEquals(com.islandsurvival.app.domain.RaidRule.LEADER, t.raidRule)
        assertEquals(com.islandsurvival.app.domain.TeamCardState(5000, "Bob"), t.card)
        assertEquals("2026-12", t.passMonth)
        // A 副隊長 manages and provides under the leader-only rule; a suspended team does neither.
        assertTrue(t.canManage && t.canProvide)
        assertFalse(t.copy(members = t.members.map { it.copy(vice = false) }).canProvide)
        val s = CloudClient.parseTeam(
            """{"code":"K7PX2M","name":"讀書會","members":[],"unclaimed":[],"tickets":0,"suspended":{"at":9,"reason":"名稱不當"}}""",
        )!!
        assertEquals(com.islandsurvival.app.domain.TeamSuspension(9, "名稱不當"), s.suspended)
        assertFalse(s.canProvide)
        assertEquals(RaidClaim(7, RaidKind.PIRATE, true, 60, bonus = true), CloudClient.parseRaidClaim(org.json.JSONObject("""{"id":7,"kind":"pirate","won":true,"minutes":60,"bonus":true}""")))
    }

    @Test
    fun readsARaidWaitingToStartAndOneStrikingBack() {
        val ready = CloudClient.parseTeam(
            """{"code":"K7PX2M","name":"讀書會","members":[],
               "raid":{"id":9,"kind":"moon_jelly","state":"ready","hp":100,"done":0,"created":500,"started":null,"ends":null,"won":false,"over":false,
                       "mine":0,"by":"Bob","by_me":false,"paid":"coins","member":true,"rage":0,"rage_max":0,"events":[]},"unclaimed":[],"tickets":0}""",
        )!!.raid!!
        assertEquals(com.islandsurvival.app.domain.RaidState.READY, ready.state)
        assertTrue(ready.ready)
        assertNull(ready.startedMs)
        assertFalse(ready.running(1000))
        assertNull(ready.nextAttackMs(1000))
        assertTrue(ready.kind.member)

        val h = 3_600_000L
        val running = CloudClient.parseTeam(
            """{"code":"K7PX2M","name":"讀書會","members":[],
               "raid":{"id":10,"kind":"kraken","state":"running","hp":140,"done":40,"started":0,"ends":${72 * h},"won":false,"over":false,
                       "mine":10,"by":"Amy","by_me":true,"paid":"diamonds","rage":30,"rage_max":70,
                       "events":[{"id":1,"kind":"attack","at":${12 * h}},{"id":2,"kind":"ult","at":${13 * h}}]},"unclaimed":[],"tickets":0}""",
        )!!.raid!!
        assertTrue(running.running(13 * h + 1))
        assertEquals(RaidPay.DIAMONDS, running.paid)
        assertEquals(listOf(RaidEvent(1, false, 12 * h), RaidEvent(2, true, 13 * h)), running.events)
        assertEquals(30f / 70f, running.rageProgress, 0.001f)
        assertEquals(24 * h, running.nextAttackMs(13 * h))
        assertNull(running.nextAttackMs(71 * h)) // it ends before the next one
    }

    @Test
    fun aStrikeIsAShareOfMaxHpHalvedForWhoeverFocused() {
        assertEquals(5, RaidDamage.damage(100, 5, guarded = false))
        assertEquals(3, RaidDamage.damage(100, 5, guarded = true))
        assertEquals(1, RaidDamage.damage(10, 1, guarded = true))
        assertEquals(1, RaidDamage.after(4, 10)) // never down to 0
        assertEquals(0, RaidDamage.after(0, 10))
        assertEquals(40, RaidDamage.after(50, 10))
    }
}

@RunWith(RobolectricTestRunner::class)
class RaidRewardTest {
    @Test
    fun raidsAreBagItemsBoughtProvidedAndRewardedOnce() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), GameDatabase::class.java).allowMainThreadQueries().build()
        try {
            val repo = GameRepository(db)
            val now = System.currentTimeMillis()
            repo.ensureInitialized(now)
            val serpent = RaidKind.of("serpent")!! // paid with diamonds
            db.dao().updatePlayer(db.dao().player()!!.copy(coins = RaidKind.PIRATE.price * 2 - 1, diamonds = serpent.price + 7))
            // Bought into the bag.
            assertEquals(com.islandsurvival.app.domain.PlaceCheck.OK, repo.buyRaid(RaidKind.PIRATE, now))
            assertEquals(com.islandsurvival.app.domain.PlaceCheck.OK, repo.buyRaid(serpent, now))
            assertEquals(com.islandsurvival.app.domain.PlaceCheck.NOT_ENOUGH_COINS, repo.buyRaid(RaidKind.PIRATE, now))
            assertEquals(com.islandsurvival.app.domain.PlaceCheck.NOT_PURCHASABLE, repo.buyRaid(RaidKind.DRAGON, now)) // a 副本券 on Play
            var p = repo.player.first()
            assertEquals(RaidKind.PIRATE.price - 1, p.coins)
            assertEquals(7, p.diamonds)
            assertEquals(mapOf(RaidKind.PIRATE to 1, serpent to 1), repo.raidStock.first())
            // Provided: out of the bag once per raid; nothing to take, nothing provided.
            assertTrue(repo.payRaid(7, RaidKind.PIRATE, now))
            assertFalse(repo.payRaid(7, RaidKind.PIRATE, now))
            assertFalse(repo.payRaid(9, RaidKind.DRAGON, now))
            assertEquals(0, repo.raidCount(RaidKind.PIRATE))
            // Cancelled before it started: back in the bag, once.
            assertTrue(repo.refundRaid(7, RaidKind.PIRATE, now))
            assertFalse(repo.refundRaid(7, RaidKind.PIRATE, now))
            assertFalse(repo.refundRaid(99, serpent, now)) // never provided here
            assertEquals(1, repo.raidCount(RaidKind.PIRATE))
            // A 副本券 bought on Play: one ticket per purchase, then swapped for a limited raid.
            assertTrue(repo.recordRaidTicket("tok", now))
            assertFalse(repo.recordRaidTicket("tok", now))
            assertTrue(repo.recordRaidTicket("tok2", now))
            assertEquals(2, repo.raidTicketCount())
            assertEquals(PlaceCheck.NOT_PURCHASABLE, repo.redeemRaidTickets(RaidKind.PIRATE, 1, now)) // not a limited raid
            assertEquals(PlaceCheck.NO_RAID_TICKET, repo.redeemRaidTickets(RaidKind.DRAGON, 3, now))
            assertEquals(PlaceCheck.OK, repo.redeemRaidTickets(RaidKind.DRAGON, 1, now))
            assertEquals(1, repo.raidTicketCount())
            assertEquals(1, repo.raidCount(RaidKind.DRAGON))

            // Given to a friend: taken, put back when sending fails, and received once.
            val gift = com.islandsurvival.app.domain.FriendGift(0, "", com.islandsurvival.app.domain.GiftKind.RAID, 1, raid = serpent)
            assertTrue(repo.takeForGift(gift, now))
            assertFalse(repo.takeForGift(gift, now))
            repo.refundGift(gift, now)
            assertEquals(1, repo.raidCount(serpent))
            assertTrue(repo.receiveGift(gift.copy(id = 41), now))
            assertFalse(repo.receiveGift(gift.copy(id = 41), now))
            assertEquals(2, repo.raidCount(serpent))

            // From a 禮包碼 (or mail, events, surveys).
            assertTrue(repo.grantCodeReward(com.islandsurvival.app.domain.CodeReward("RAID2", raids = listOf(RaidKind.KRAKEN to 2)), now))
            assertEquals(2, repo.raidCount(RaidKind.KRAKEN))

            // Past pass raids: members only, with diamonds, once their month is over.
            val nian = RaidKind.of("nian")!!
            com.islandsurvival.app.domain.PassThemes.testToday = java.time.LocalDate.of(2027, 1, 20)
            try {
                assertEquals(com.islandsurvival.app.domain.PlaceCheck.PASS_SEASON, repo.buyPastRaid(nian, now)) // January gives it now
                com.islandsurvival.app.domain.PassThemes.testToday = java.time.LocalDate.of(2027, 2, 3)
                assertEquals(com.islandsurvival.app.domain.PlaceCheck.MEMBERS_ONLY, repo.buyPastRaid(nian, now))
                assertEquals(com.islandsurvival.app.domain.PlaceCheck.PASS_SEASON, repo.buyPastRaid(RaidKind.of("pollen_queen")!!, now)) // March not yet
                repo.subscribe("sub", now)
                db.dao().updatePlayer(db.dao().player()!!.copy(diamonds = 200))
                assertEquals(com.islandsurvival.app.domain.PlaceCheck.OK, repo.buyPastRaid(nian, now))
                assertEquals(1, repo.raidCount(nian))
                assertEquals(200 - nian.price, repo.player.first().diamonds)
            } finally {
                com.islandsurvival.app.domain.PassThemes.testToday = null
            }

            val coins = repo.player.first().coins
            val won = RaidClaim(7, RaidKind.PIRATE, won = true, minutes = 60)
            assertTrue(repo.grantRaidReward(won, now))
            assertFalse(repo.grantRaidReward(won, now))
            assertEquals(coins + RaidKind.PIRATE.reward.coins, repo.player.first().coins)
            assertEquals(1, repo.inventory.first()[BuildingType.RAID_PIRATE])
            // 群島月卡: +20% coins.
            assertTrue(repo.grantRaidReward(RaidClaim(8, RaidKind.KRAKEN, won = false, minutes = 12, bonus = true), now))
            assertEquals(coins + RaidKind.PIRATE.reward.coins + Teams.raidCoins(Teams.consolation(RaidKind.KRAKEN, 12), true), repo.player.first().coins)
            // Beaten, but under the 5% (1.0.6): only the consolation, no building.
            val under = RaidClaim(9, RaidKind.of("crab")!!, won = false, minutes = 3, teamWon = true, need = 5)
            assertTrue(under.underNeed)
            assertTrue(repo.grantRaidReward(under, now))
            assertEquals(coins + RaidKind.PIRATE.reward.coins + Teams.raidCoins(Teams.consolation(RaidKind.KRAKEN, 12), true) + 6, repo.player.first().coins)
            assertNull(repo.inventory.first()[BuildingType.RAID_CRAB])

            // The boss's strikes, settled once a day: each strike once; HP can reach 0 (Game Over).
            val day = java.time.LocalDate.of(2026, 12, 14)
            db.dao().updatePlayer(db.dao().player()!!.copy(hp = 10))
            assertEquals(7, repo.raidSettle(day, listOf(1L to 4, 2L to 3), now))
            assertNull(repo.raidSettle(day, listOf(1L to 4, 2L to 3), now))
            assertEquals(3, repo.player.first().hp)
            assertNull(repo.takeGameOver())
            // Only the new one; a 防火符 (if any) stops the first fall to 0, then it's Game Over.
            var id = 3L
            while (repo.player.first().hp > 0 && id < 10) repo.raidSettle(day.plusDays(id), listOf(id++ to 50), now)
            assertEquals(0, repo.player.first().hp)
            assertNotNull(repo.takeGameOver())
            // 防禦值 (1.0.14: the 繁榮度): 1% off per 25, up to 60%.
            assertEquals(1, com.islandsurvival.app.domain.Defense.percent(25))
            assertEquals(5, com.islandsurvival.app.domain.Defense.percent(125))
            assertEquals(40, com.islandsurvival.app.domain.Defense.percent(1000))
            assertEquals(60, com.islandsurvival.app.domain.Defense.percent(1500))
            assertEquals(60, com.islandsurvival.app.domain.Defense.percent(9000))
            assertEquals(8, com.islandsurvival.app.domain.Defense.reduce(10, 20))
            assertEquals(1, com.islandsurvival.app.domain.Defense.reduce(1, 60))
            assertEquals(0, com.islandsurvival.app.domain.Defense.reduce(0, 60))
            assertEquals(com.islandsurvival.app.domain.Prosperity.score(db.dao().buildings().mapNotNull { it.toDomain()?.type }, db.dao().tiles().count { it.owned }), repo.defense())
        } finally {
            db.close()
        }
    }

    @Test
    fun theDeluxePassGivesTheMonthsRaidAndTheTeamCardGivesThePass() = runBlocking {
        // Tier 40 of 豪華版: that month's raid.
        assertEquals(listOf(RaidKind.of("nian")), com.islandsurvival.app.domain.MonthlyPass.premium(40, java.time.YearMonth.of(2027, 1)).raids)
        assertEquals(listOf(RaidKind.of("blizzard")), com.islandsurvival.app.domain.MonthlyPass.premium(40, java.time.YearMonth.of(2026, 12)).raids)
        assertTrue(com.islandsurvival.app.domain.MonthlyPass.premium(39, java.time.YearMonth.of(2027, 1)).raids.isEmpty())
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), GameDatabase::class.java).allowMainThreadQueries().build()
        try {
            val repo = GameRepository(db)
            val now = System.currentTimeMillis()
            repo.ensureInitialized(now)
            // The archipelago card: that month's deluxe pass, once (not a special pass).
            assertFalse(repo.passPremium("2026-12"))
            assertTrue(repo.markTeamPass("2026-12", now))
            assertFalse(repo.markTeamPass("2026-12", now))
            assertTrue(repo.passPremium("2026-12"))
            assertFalse(repo.passPremium("2027-01"))
        } finally {
            db.close()
        }
    }
}

/** 1.0.0: 團隊 and 副本 from the focus page and the shop. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class TeamFlowTest : FlowTestBase("team_") {
    @org.junit.After fun unpin() { com.islandsurvival.app.domain.PassThemes.testToday = null }

    /** 1.0.1: the team page's tabs (副本, 讀書室, 隊員, 群島月卡, 設定). */
    private fun teamTab(name: String) {
        rule.onNodeWithTag("team").performScrollToNode(hasTestTag("team-sections"))
        rule.onNodeWithTag("team-tab-$name").performClick()
    }

    private fun team(now: Long, raid: Raid?, claims: List<RaidClaim> = emptyList(), room: TeamRoom? = null) = Team(
        "K7PX2M", "讀書會", true,
        listOf(
            TeamMember("u1", "Amy", "amy", me = true, leader = true, raidMinutes = 30),
            TeamMember("u2", "Bob", "bob", me = false, leader = false, raidMinutes = 45),
        ),
        room, raid, claims, tickets = 0,
    )

    @Test
    fun aTeamHasSeveralRoomsUpToItsLimit() {
        waitTag("island-map")
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        val now = System.currentTimeMillis()
        val rooms = listOf(TeamRoom("AAAAAA", "數學", 3, 2), TeamRoom("BBBBBB", "英文", 2, 0), TeamRoom("CCCCCC", "讀書會", 1, 1))
        rule.runOnUiThread {
            vm.setTeamForTest(team(now, null, room = rooms.last()).copy(rooms = rooms, roomLimit = 3))
            vm.route = Route.Team
        }
        waitTag("team")
        teamTab("room")
        waitText("3/3")
        for (r in rooms) waitTag("team-room-go-${r.code}")
        waitText("數學")
        waitTag("team-room-full")
        waitText("免費團隊最多同時開 3 間（有群島月卡 5 間）")
        assertTrue(rule.onAllNodesWithTag("team-room-new").fetchSemanticsNodes().isEmpty())
        shot("team_rooms_full")
        // Two open, room for more: the new-room form is there.
        rule.runOnUiThread { vm.setTeamForTest(team(now, null, room = rooms[1]).copy(rooms = rooms.take(2), roomLimit = 5)) }
        waitText("2/5")
        waitTag("team-room-new")
        waitTag("team-room-name")
        // The social card counts them and sends you to pick one.
        rule.runOnUiThread { vm.route = Route.Tabs; vm.openFriends() }
        waitTag("settings-list")
        rule.onNodeWithTag("settings-list").performScrollToNode(hasTestTag("study-room-card"))
        waitText("團隊有 2 間讀書室開著")
        waitText("選一間加入")
    }

    @Test
    fun theTeamShowsItsRaidAndRoom() {
        waitTag("island-map")
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        val now = System.currentTimeMillis()
        val raid = Raid(
            7, RaidKind.KRAKEN, 140, 135, now - 3_600_000, now + 26 * 3_600_000, won = false, over = false, mine = 30, by = "Amy", byMe = false,
            rage = 50, rageMax = 70, events = listOf(RaidEvent(1, false, now - 1_800_000)),
        )
        rule.runOnUiThread { vm.openFriends() }
        rule.onNodeWithTag("settings-list").performScrollToNode(hasTestTag("team-card"))
        waitText("建立或加入團隊")
        rule.runOnUiThread { vm.setTeamForTest(team(now, raid, room = TeamRoom("ABCDEF", "讀書會", 2, 1))) }
        waitText("HP 5/140・剩 1 天")
        // The team's open room shows on the study room card.
        rule.onNodeWithTag("settings-list").performScrollToNode(hasTestTag("study-room-card"))
        waitText("團隊的「讀書會」開著")
        rule.onNodeWithTag("settings-list").performScrollToNode(hasTestTag("team-open"))
        rule.onNodeWithTag("team-open").performClick()
        waitTag("team")
        waitTag("team-sections")
        waitText("魔王 HP 5/140・你造成 30 傷害")
        waitText("怒氣滿了就會放大招「深海漩渦」")
        waitTag("raid-next-attack")
        waitText("30 分前・「觸手拍擊」")
        shot("team")
        teamTab("room")
        waitTag("team-room-go-ABCDEF")
        waitText("1/3")
        waitTag("team-room-new")
        shot("team_room")
        teamTab("members")
        waitText("K7P X2M")
        waitTag("team-share")
        rule.onNodeWithTag("team").performScrollToNode(hasTestTag("team-member-bob"))
        waitText("這場副本打了 45 分")
    }

    @Test
    fun theProviderStartsOrCancelsTheRaidAndTheStoryPlays() {
        waitTag("island-map")
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        val now = System.currentTimeMillis()
        val moon = RaidKind.of("moon_jelly")!!
        // A teammate (not a member) waits for whoever provided it.
        val waiting = Raid(9, moon, 100, 0, null, null, won = false, over = false, mine = 0, by = "Bob", byMe = false)
        rule.runOnUiThread {
            vm.setTeamForTest(team(now, waiting))
            vm.route = Route.Team
        }
        waitTag("team-raid")
        rule.onNodeWithTag("team").performScrollToNode(hasTestTag("team-raid"))
        waitText("等 Bob 按「開始」就開打")
        assertTrue(rule.onAllNodesWithTag("raid-begin").fetchSemanticsNodes().isEmpty())
        // Mine: start or take it back.
        rule.runOnUiThread { vm.setTeamForTest(team(now, waiting.copy(by = "Amy", byMe = true))) }
        waitTag("raid-begin")
        rule.onNodeWithTag("team").performScrollToNode(hasTestTag("raid-cancel"))
        waitText("取消副本（放回背包）")
        shot("ready")
        rule.onNodeWithTag("raid-cancel").performClick()
        waitText("取消「月光水母」？")
        rule.onNodeWithText("留著").performClick()
        // Once it runs, its story plays (once) when the team is read.
        val running = waiting.copy(startedMs = now - 60_000, endsMs = now + 48 * 3_600_000, state = com.islandsurvival.app.domain.RaidState.RUNNING, rageMax = 50)
        runBlocking { vm.applyTeamForTest(team(now, running)) }
        waitTag("raid-story")
        waitText("月光水母", 3_000)
        shot("story")
        rule.onNodeWithTag("raid-story-skip").performClick()
        rule.waitUntil(3_000) { vm.raidStory == null }
        runBlocking { vm.applyTeamForTest(team(now, running)) }
        rule.waitForIdle()
        assertNull(vm.raidStory)
    }

    @Test
    fun theBossesStrikesAreSettledOnceADay() {
        waitTag("island-map")
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        val now = System.currentTimeMillis()
        val p = vm.player.value!!
        val max = p.maxHp()
        val dayStart = java.time.LocalDate.now().atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        // Two strikes yesterday (settled now), one today (waits for tomorrow).
        val raid = Raid(
            7, RaidKind.KRAKEN, 140, 10, dayStart - 30 * 3_600_000, dayStart + 40 * 3_600_000, won = false, over = false, mine = 0, by = "Bob", byMe = false,
            events = listOf(RaidEvent(101, false, dayStart - 8 * 3_600_000), RaidEvent(102, true, dayStart - 3_600_000), RaidEvent(103, false, minOf(now, dayStart + 60_000))),
        )
        runBlocking { vm.applyTeamForTest(team(now, raid)) }
        // The new island's land already gives a little defense.
        val off = com.islandsurvival.app.domain.Defense.percent(vm.defense)
        assertTrue(vm.defense > 0)
        val lost = listOf(RaidKind.KRAKEN.attackPercent, RaidKind.KRAKEN.ultPercent).sumOf {
            com.islandsurvival.app.domain.Defense.reduce(RaidDamage.damage(max, it, guarded = false), off)
        }
        // Read from the database: Robolectric passes Room's changes on to the flows lazily.
        val db = com.islandsurvival.app.data.GameDatabase.get(rule.activity)
        assertEquals((p.hp - lost).coerceAtLeast(0), runBlocking { db.dao().player()?.hp })
        waitText("副本每日結算：「深海巨魷」反擊了 2 次（含大招 1 次），HP −$lost")
        assertEquals(1, vm.raidPending?.strikes)
        // The same strikes again: nothing more.
        runBlocking { vm.applyTeamForTest(team(now, raid)) }
        rule.waitForIdle()
        assertEquals((p.hp - lost).coerceAtLeast(0), runBlocking { db.dao().player()?.hp })
        rule.runOnUiThread { vm.route = Route.Team }
        rule.onNodeWithTag("team").performScrollToNode(hasTestTag("raid-pending"))
        waitText("今天被打了 1 次：明天結算 HP −")
        shot("pending")
    }

    @Test
    fun aBeatenRaidsRewardIsClaimedOnTheTeamPage() {
        waitTag("island-map")
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        val now = System.currentTimeMillis()
        val raid = Raid(7, RaidKind.KRAKEN, 160, 160, now - 3_600_000, now + 3_600_000, won = true, over = true, mine = 90, by = "Bob", byMe = false)
        rule.runOnUiThread {
            vm.setTeamForTest(team(now, raid, listOf(RaidClaim(7, RaidKind.KRAKEN, true, 90))))
            vm.route = Route.Team
        }
        waitTag("raid-claim-7")
        waitText("打倒了「深海巨魷」！")
        waitText("上一場：打倒了「深海巨魷」！")
        waitText("背包裡還沒有副本")
        shot("claim")
        rule.onNodeWithTag("team-raid-shop").performScrollTo().performClick()
        waitTag("shop-raids")
        waitTag("raid-pirate")
        waitText("HP 140・36 小時・200 金幣")
        waitText("買進背包（200 金幣）")
    }

    @Test
    fun theShopSellsRaidsIntoTheBagAndTheyAreProvidedFromIt() {
        waitTag("island-map")
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        val db = com.islandsurvival.app.data.GameDatabase.get(rule.activity)
        runBlocking { db.dao().updatePlayer(db.dao().player()!!.copy(coins = 5_000)) }
        rule.runOnUiThread { vm.setTeamForTest(null); vm.openShop(ShopSection.RAIDS) }
        waitTag("shop-raids")
        waitText("副本只有團隊能開")
        shot("shop_none")
        // Bought into the bag without a team: first how many and the total, like items.
        rule.onNodeWithTag("raid-buy-pirate").performScrollTo().performClick()
        waitTag("raid-buy-ok")
        waitText("購買「黑帆海盜船」")
        waitText("合計")
        shot("buy_confirm")
        rule.onNodeWithTag("raid-buy-ok").performClick()
        rule.waitUntil(5_000) { runBlocking { db.dao().raidStock("pirate") } == 1 }
        waitText("已放進背包")
        // The shop only sells: no 提供 there.
        assertTrue(rule.onAllNodesWithTag("raid-start-pirate").fetchSemanticsNodes().isEmpty())
        // Members-only raids are marked; a non-member can't buy one.
        rule.onNodeWithTag("raid-filter-member").performClick()
        waitTag("raid-moon_jelly")
        assertTrue(rule.onAllNodesWithTag("raid-pirate").fetchSemanticsNodes().isEmpty())
        waitText("會員限定（加入會員才能買）")
        shot("shop_member")
        // The pass raids say where they come from.
        // (This month's pass raid: December's is the blizzard.)
        com.islandsurvival.app.domain.PassThemes.testToday = java.time.LocalDate.of(2026, 12, 14)
        rule.onNodeWithTag("raid-filter-pass").performScrollTo().performClick()
        rule.onNodeWithTag("shop-raids").performScrollToNode(hasTestTag("raid-blizzard"))
        rule.onNodeWithTag("raid-how-blizzard", useUnmergedTree = true).assertExists()
        // Later months' pass raids aren't shown ahead of time (January's is the Nian beast).
        assertTrue(rule.onAllNodesWithTag("raid-nian").fetchSemanticsNodes().isEmpty())
        shot("shop_pass")
        // Tapping a raid opens its details and story.
        rule.onNodeWithTag("shop-raids").performScrollToNode(hasTestTag("raid-filter-all"))
        rule.onNodeWithTag("raid-filter-all").performClick()
        rule.onNodeWithTag("shop-raids").performScrollToNode(hasTestTag("raid-moon_jelly"))
        rule.onNodeWithTag("raid-moon_jelly").performClick()
        waitTag("raid-detail")
        waitText("定時用「")
        waitText("怒氣滿了會放大招「")
        waitText("反擊隔天才扣 HP")
        shot("detail")
        // The shop doesn't tell the story: it starts with the fight.
        assertTrue(rule.onAllNodesWithTag("raid-detail-story").fetchSemanticsNodes().isEmpty())
        assertTrue(rule.onAllNodesWithText(RaidKind.of("moon_jelly")!!.story).fetchSemanticsNodes().isEmpty())
        rule.runOnUiThread { vm.closeRaidDetail() }
        // In a team: 提供副本 on the team page opens the bag's raids, where it is provided.
        val now = System.currentTimeMillis()
        rule.runOnUiThread { vm.setTeamForTest(team(now, null)); vm.route = Route.Team }
        rule.onNodeWithTag("team").performScrollToNode(hasTestTag("team-provide"))
        assertTrue(rule.onAllNodesWithText("黑帆海盜船 ×1").fetchSemanticsNodes().isEmpty())
        shot("team_pick")
        rule.onNodeWithTag("team-provide").performClick()
        waitTag("bag-tab")
        waitText("黑帆海盜船 ×1")
        shot("bag_raids")
        rule.onNodeWithTag("bag-raid-pirate").performClick()
        waitText("提供「黑帆海盜船」？")
        waitText("從背包拿出一個")
        waitTag("raid-start-ok")
        shot("confirm")
        assertNotNull(vm.raidToStart)
        // The bag lists it too.
        rule.runOnUiThread { vm.raidToStart = null; vm.route = Route.Tabs }
    }

    @Test
    fun theLeaderManagesTheTeamAndTheCardAddsMore() {
        waitTag("island-map")
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        val now = System.currentTimeMillis()
        val members = listOf(
            TeamMember("u1", "Amy", "amy", me = true, leader = true, raidMinutes = 0,
                focus = com.islandsurvival.app.domain.MemberFocus(25, 120, null, listOf(com.islandsurvival.app.domain.FocusMark(now - 3_600_000, 25)))),
            TeamMember("u2", "Bob", "bob", me = false, leader = false, raidMinutes = 0, focus = com.islandsurvival.app.domain.MemberFocus(50, 200, null, emptyList())),
        )
        val free = Team("K7PX2M", "讀書會", true, members, null, null, emptyList(), 0)
        rule.runOnUiThread { vm.setTeamForTest(free); vm.route = Route.Team }
        waitTag("team")
        teamTab("card")
        rule.onNodeWithTag("team").performScrollToNode(hasTestTag("team-card-offer"))
        waitTag("team-card-hero")
        waitText("一個人訂閱，全隊一起升級")
        waitTag("team-card-perk-5")
        waitTag("team-card-buy")
        shot("card_offer")
        teamTab("members")
        rule.onNodeWithTag("team").performScrollToNode(hasTestTag("team-focus"))
        waitText("本週專注排行")
        teamTab("settings")
        rule.onNodeWithTag("team").performScrollToNode(hasTestTag("team-settings"))
        waitText("團隊公告、徽章顏色和副隊長要有群島月卡才能用。")
        shot("settings_free")
        teamTab("members")
        rule.onNodeWithTag("team").performScrollToNode(hasTestTag("team-member-bob"))
        rule.onNodeWithTag("team-member-menu-bob").performClick()
        waitText("轉讓隊長")
        assertTrue(rule.onAllNodesWithText("設為副隊長").fetchSemanticsNodes().isEmpty())
        rule.onNodeWithText("轉讓隊長").performClick()
        waitText("把隊長交給 Bob？")
        rule.onNodeWithText("取消").performClick()
        // With the card: 20 members, a notice, an emblem, 副隊長.
        val card = free.copy(
            max = 20, notice = "週末衝副本", emblem = 3, card = com.islandsurvival.app.domain.TeamCardState(now + 20 * 86_400_000L, "Amy", auto = true, renewsMs = now + 19 * 86_400_000L),
            passMonth = java.time.YearMonth.now().toString(),
            members = members.map { it.copy(focus = it.focus?.copy(month = it.focus!!.week * 3)) },
        )
        rule.runOnUiThread { vm.setTeamForTest(card) }
        rule.onNodeWithTag("team").performScrollToNode(hasTestTag("team-head"))
        waitTag("team-card-badge")
        waitTag("team-notice")
        waitText("週末衝副本")
        shot("card_head")
        rule.onNodeWithTag("team").performScrollToNode(hasTestTag("team-focus"))
        waitText("本月專注排行")
        teamTab("card")
        rule.onNodeWithTag("team").performScrollToNode(hasTestTag("team-card-offer"))
        waitText("Amy 訂閱中・每月自動續訂")
        // Someone else pays: nothing to buy; the payer manages it in Google Play instead.
        assertTrue(rule.onAllNodesWithTag("team-card-buy").fetchSemanticsNodes().isEmpty())
        rule.runOnUiThread { vm.setTeamForTest(card.copy(card = card.card!!.copy(payer = true))) }
        waitTag("team-card-manage")
        shot("card_payer")
        // Not renewing any more (the payer left or cancelled): it runs out, and can be bought again.
        rule.runOnUiThread { vm.setTeamForTest(card.copy(card = card.card!!.copy(auto = false, renewsMs = null))) }
        waitText("Amy 的月卡：剩 19 天")
        waitTag("team-card-buy")
        rule.runOnUiThread { vm.setTeamForTest(card) }
        teamTab("members")
        rule.onNodeWithTag("team").performScrollToNode(hasTestTag("team-member-bob"))
        rule.onNodeWithTag("team-member-menu-bob").performClick()
        waitText("設為副隊長")
        rule.onNodeWithText("設為副隊長").performClick()
        // Suspended: a banner, no raids or room.
        rule.runOnUiThread { vm.setTeamForTest(card.copy(suspended = com.islandsurvival.app.domain.TeamSuspension(now, "名稱不當"))) }
        rule.onNodeWithTag("team").performScrollToNode(hasTestTag("team-suspended"))
        waitText("原因：名稱不當")
        assertTrue(rule.onAllNodesWithTag("team-raid").fetchSemanticsNodes().isEmpty())
        shot("suspended")
    }

    /** 1.0.1: up to 3 teams: chips to switch, 加入或建立 for one more, and the team room has no code. */
    @Test
    fun severalTeamsSwitchAndAddMore() {
        waitTag("island-map")
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        val members = listOf(TeamMember("u1", "Amy", "amy", me = true, leader = true, raidMinutes = 0))
        val briefs = listOf(
            com.islandsurvival.app.domain.TeamBrief("K7PX2M", "讀書會", true, 1, false, 0, null, false),
            com.islandsurvival.app.domain.TeamBrief("Q2W3E4", "早起隊", false, 6, true, 3, null, true),
        )
        val t = Team("K7PX2M", "讀書會", true, members, null, null, emptyList(), 0, teams = briefs)
        rule.runOnUiThread { vm.setTeamForTest(t); vm.route = Route.Team }
        waitTag("team-switcher")
        waitTag("team-switch-Q2W3E4")
        waitText("早起隊 •")
        shot("switcher")
        rule.onNodeWithTag("team-add").performClick()
        waitTag("team-join")
        waitTag("team-create")
        waitText("最多可以同時參加 3 個團隊（現在 2 個）。每個團隊的副本都會被你的專注攻擊。")
        shot("add_team")
        rule.onNodeWithTag("team-add").performClick()
        waitTag("team-head")
        // Three teams: no more to add.
        val full = t.copy(teams = briefs + com.islandsurvival.app.domain.TeamBrief("Z9Z9Z9", "第三隊", false, 2, false, 0, null, false))
        rule.runOnUiThread { vm.setTeamForTest(full) }
        waitTag("team-limit")
        assertTrue(rule.onAllNodesWithTag("team-add").fetchSemanticsNodes().isEmpty())
        // A team's study room: no code or invite, members come in from the team page.
        val room = com.islandsurvival.app.domain.StudyRoom(
            "LP52RL", "讀書會", true,
            listOf(com.islandsurvival.app.domain.RoomMember("u1", "Amy", "amy", me = true, owner = true, state = com.islandsurvival.app.domain.RoomState.IDLE, startedMs = null, untilMs = null, todayMinutes = 0, seenSec = 0)),
            team = "讀書會", max = 10,
        )
        rule.runOnUiThread { vm.setStudyRoomForTest(room); vm.route = Route.StudyRoom }
        waitTag("room-team")
        waitText("1 / 10 人・0 人專注中")
        assertTrue(rule.onAllNodesWithTag("room-code-shown").fetchSemanticsNodes().isEmpty())
        assertTrue(rule.onAllNodesWithTag("room-share").fetchSemanticsNodes().isEmpty())
        shot("team_room")
        rule.runOnUiThread { vm.setStudyRoomForTest(null); vm.setTeamForTest(null); vm.route = Route.Tabs }
    }
}
