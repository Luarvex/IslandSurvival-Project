package com.islandsurvival.app.ui

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.islandsurvival.app.data.GameDatabase
import com.islandsurvival.app.data.GameRepository
import com.islandsurvival.app.domain.BuildingCategory
import com.islandsurvival.app.domain.BuildingType
import com.islandsurvival.app.domain.JoinLink
import com.islandsurvival.app.domain.PlayProducts
import com.islandsurvival.app.domain.Raid
import com.islandsurvival.app.domain.RaidClaim
import com.islandsurvival.app.domain.RaidDamage
import com.islandsurvival.app.domain.RaidEvent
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
        // 30 for everyone, 20 only members can open; every one different.
        assertEquals(50, RaidKind.entries.size)
        assertEquals(20, RaidKind.entries.count { it.member })
        assertEquals(50, RaidKind.entries.map { it.wire }.toSet().size)
        assertEquals(50, RaidKind.entries.map { it.label }.toSet().size)
        assertTrue(RaidKind.entries.any { it.hasRage } && RaidKind.entries.any { !it.hasRage })
        RaidKind.entries.forEach { k ->
            assertTrue(k.wire, k.attackHours in 1..k.hours && k.attackPercent in 1..10)
            assertEquals(k.wire, k.hasRage, k.ultPercent > 0)
            // A whole raid's strikes (unguarded) stay under max HP.
            assertTrue(k.wire, k.hours / k.attackHours * k.attackPercent + (if (k.hasRage) k.perMember / k.ragePerMember * k.ultPercent else 0) < 100)
            val pages = k.storyPages(4)
            assertEquals(if (k.hasRage) 5 else 4, pages.size)
            assertTrue(pages.any { k.attackName in it })
        }
        assertEquals(80, RaidKind.PIRATE.hp(1))
        assertEquals(400, RaidKind.PIRATE.hp(10))
        // Every raid has its own building, only found there.
        val buildings = RaidKind.entries.map { it.reward.building }
        assertEquals(buildings.size, buildings.toSet().size)
        buildings.forEach {
            assertFalse(it.purchasable)
            assertEquals(BuildingCategory.COLLECTIBLE, BuildingCategory.of(it))
        }
        assertEquals(500, Teams.consolation(80))
        assertEquals(50, Teams.consolation(5))
    }

    @Test
    fun theTicketIsAPlayProductAndTeamLinksWork() {
        assertEquals(Teams.TICKET_PRICE_TWD, PlayProducts.catalog[Teams.TICKET_PRODUCT])
        assertTrue(PlayProducts.all().any { it.first == "raid_ticket_off75" })
        assertEquals(JoinLink.Team("K7PX2M"), JoinLink.parse(JoinLink.teamUrl("k7px2m")))
        assertEquals("https://luarvex.com/products/islandsurvival/join/?team=K7PX2M", JoinLink.teamUrl("K7PX2M"))
        assertEquals("團隊滿了（最多 10 人）", Teams.error("team_full"))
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
        assertNull(CloudClient.parseTeam("null"))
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
    fun aRaidIsPaidOnceAndItsRewardGivenOnce() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), GameDatabase::class.java).allowMainThreadQueries().build()
        try {
            val repo = GameRepository(db)
            val now = 1_800_000_000_000L
            repo.ensureInitialized(now)
            db.dao().updatePlayer(db.dao().player()!!.copy(coins = 1_000, diamonds = 50))
            val serpent = RaidKind.of("serpent")!! // 25 diamonds
            assertTrue(repo.payRaid(7, RaidKind.PIRATE, now))
            assertFalse(repo.payRaid(7, RaidKind.PIRATE, now))
            assertFalse(repo.payRaid(9, RaidKind.DRAGON, now)) // paid with a ticket on Google Play
            assertTrue(repo.payRaid(8, serpent, now))
            var p = repo.player.first()
            assertEquals(400, p.coins)
            assertEquals(25, p.diamonds)
            // Taken back before it started: paid back once.
            assertTrue(repo.refundRaid(8, serpent, now))
            assertFalse(repo.refundRaid(8, serpent, now))
            assertFalse(repo.refundRaid(99, serpent, now)) // never paid here
            assertEquals(50, repo.player.first().diamonds)
            assertTrue(repo.payRaid(11, serpent, now))
            p = repo.player.first()
            assertEquals(25, p.diamonds)

            val won = RaidClaim(7, RaidKind.PIRATE, won = true, minutes = 60)
            assertTrue(repo.grantRaidReward(won, now))
            assertFalse(repo.grantRaidReward(won, now))
            p = repo.player.first()
            assertEquals(400 + RaidKind.PIRATE.reward.coins, p.coins)
            assertEquals(25 + RaidKind.PIRATE.reward.diamonds, p.diamonds)
            assertEquals(1, repo.inventory.first()[BuildingType.RAID_PIRATE])

            assertTrue(repo.grantRaidReward(RaidClaim(8, RaidKind.KRAKEN, won = false, minutes = 12), now))
            assertEquals(400 + RaidKind.PIRATE.reward.coins + 120, repo.player.first().coins)
            assertEquals(null, repo.inventory.first()[BuildingType.RAID_KRAKEN]?.takeIf { it > 0 })

            assertTrue(repo.recordRaidTicket("tok", now))
            assertFalse(repo.recordRaidTicket("tok", now))

            // The boss's strikes: each taken once, never down to 0 HP.
            db.dao().updatePlayer(db.dao().player()!!.copy(hp = 10))
            assertEquals(4, repo.raidStrike(1, 4, now))
            assertNull(repo.raidStrike(1, 4, now))
            assertEquals(5, repo.raidStrike(2, 50, now))
            assertEquals(1, repo.player.first().hp)
            assertEquals(0, repo.raidStrike(3, 5, now))
            assertEquals(1, repo.player.first().hp)
        } finally {
            db.close()
        }
    }
}

/** 1.0.0: 團隊 and 副本 from the focus page and the shop. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class TeamFlowTest : FlowTestBase("team_") {

    private fun team(now: Long, raid: Raid?, claims: List<RaidClaim> = emptyList(), room: TeamRoom? = null) = Team(
        "K7PX2M", "讀書會", true,
        listOf(
            TeamMember("u1", "Amy", "amy", me = true, leader = true, raidMinutes = 30),
            TeamMember("u2", "Bob", "bob", me = false, leader = false, raidMinutes = 45),
        ),
        room, raid, claims, tickets = 0,
    )

    @Test
    fun theTeamShowsItsRaidAndRoom() {
        waitTag("island-map")
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        val now = System.currentTimeMillis()
        val raid = Raid(
            7, RaidKind.KRAKEN, 140, 135, now - 3_600_000, now + 26 * 3_600_000, won = false, over = false, mine = 30, by = "Amy", byMe = false,
            rage = 50, rageMax = 70, events = listOf(RaidEvent(1, false, now - 1_800_000)),
        )
        tab("focus")
        rule.onNodeWithTag("focus-list").performScrollToNode(hasTestTag("team-card"))
        waitText("建立或加入團隊")
        rule.runOnUiThread { vm.setTeamForTest(team(now, raid, room = TeamRoom("ABCDEF", "讀書會", 2, 1))) }
        waitText("剩 5 分・剩 1 天")
        // The team's open room shows on the study room card.
        rule.onNodeWithTag("focus-list").performScrollToNode(hasTestTag("study-room-card"))
        waitText("團隊的「讀書會」開著")
        rule.onNodeWithTag("focus-list").performScrollToNode(hasTestTag("team-open"))
        rule.onNodeWithTag("team-open").performClick()
        waitTag("team")
        waitText("K7P X2M")
        waitText("魔王剩 5 / 140 分・你打了 30 分")
        waitText("怒氣 50 / 70：滿了就放大招「深海漩渦」")
        waitTag("raid-next-attack")
        waitText("30 分前・「觸手拍擊」")
        waitText("加入團隊讀書室")
        shot("team")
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
        waitText("取消副本（退回1000 金幣）")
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
    fun theBossStrikesBackOnceAndLessForWhoeverFocused() {
        waitTag("island-map")
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        val now = System.currentTimeMillis()
        val p = vm.player.value!!
        val max = p.maxHp()
        val raid = Raid(
            7, RaidKind.KRAKEN, 140, 10, now - 20 * 3_600_000, now + 50 * 3_600_000, won = false, over = false, mine = 0, by = "Bob", byMe = false,
            events = listOf(RaidEvent(101, false, now - 8 * 3_600_000), RaidEvent(102, true, now - 3_600_000)),
        )
        runBlocking { vm.applyTeamForTest(team(now, raid)) }
        val a = RaidDamage.after(p.hp, RaidDamage.damage(max, RaidKind.KRAKEN.attackPercent, guarded = false))
        val expected = RaidDamage.after(a, RaidDamage.damage(max, RaidKind.KRAKEN.ultPercent, guarded = false))
        // Read from the database: Robolectric passes Room's changes on to the flows lazily.
        val db = com.islandsurvival.app.data.GameDatabase.get(rule.activity)
        assertEquals(expected, runBlocking { db.dao().player()?.hp })
        waitText("用大招「深海漩渦」 反擊！HP −8")
        // The same strikes again: nothing more.
        runBlocking { vm.applyTeamForTest(team(now, raid)) }
        rule.waitForIdle()
        assertEquals(expected, runBlocking { db.dao().player()?.hp })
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
        waitText("到商店挑副本")
        shot("claim")
        rule.onNodeWithTag("team-raid-shop").performScrollTo().performClick()
        waitTag("shop-raids")
        waitTag("raid-pirate")
        waitText("血量 80 分・2 天・600 金幣")
    }

    @Test
    fun theShopsFiftyRaidsFilterAndOpenTheirDetails() {
        waitTag("island-map")
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        rule.runOnUiThread { vm.setTeamForTest(null); vm.openShop(ShopSection.RAIDS) }
        waitTag("shop-raids")
        waitText("副本只有團隊能開")
        shot("shop_none")
        rule.onNodeWithTag("raid-start-pirate").performScrollTo().performClick()
        // No team: off to make or join one.
        waitTag("team-join")
        rule.onNodeWithTag("team-join-go").assertIsNotEnabled()
        rule.onNodeWithTag("team-code").performTextInput("k7p x2m")
        rule.onNodeWithTag("team-join-go").assertIsEnabled()
        // With a team: members-only raids are marked, and a non-member can't provide one.
        val now = System.currentTimeMillis()
        rule.runOnUiThread {
            vm.setTeamForTest(team(now, null))
            vm.openShop(ShopSection.RAIDS)
        }
        waitTag("raid-filter-member")
        rule.onNodeWithTag("raid-filter-member").performClick()
        waitTag("raid-moon_jelly")
        assertTrue(rule.onAllNodesWithTag("raid-pirate").fetchSemanticsNodes().isEmpty())
        waitText("會員才能提供（隊友提供就能一起打）")
        shot("shop_member")
        // Tapping a raid opens its details and story.
        rule.onNodeWithTag("raid-moon_jelly").performClick()
        waitTag("raid-detail")
        waitText("每 12 小時「")
        waitText("放大招「")
        shot("detail")
        rule.onNodeWithTag("raid-detail-story").performScrollTo().performClick()
        waitTag("raid-story")
        repeat(10) { if (vm.raidStory != null) rule.onNodeWithTag("raid-story-next").performClick() }
        rule.waitUntil(3_000) { vm.raidStory == null }
        rule.runOnUiThread { vm.closeRaidDetail() }
        // A raid for everyone: the confirm dialog.
        rule.onNodeWithTag("raid-filter-all").performClick()
        waitTag("raid-pirate")
        rule.runOnUiThread { vm.raidToStart = RaidKind.PIRATE }
        waitText("提供「黑帆海盜船」？")
        waitTag("raid-start-ok")
        shot("confirm")
        assertNotNull(vm.raidToStart)
    }
}
