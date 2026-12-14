package com.islandsurvival.app.ui

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.onNodeWithTag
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
import com.islandsurvival.app.domain.RaidKind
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
            assertTrue("${k.wire} in raid_spec", text.contains("('${k.wire}', ${k.perMember}, ${k.hours}, '${k.pay.name.lowercase()}')"))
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
        assertTrue(PlayProducts.all().any { it.first == "raid_dragon_off75" })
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
            assertTrue(repo.payRaid(7, RaidKind.PIRATE, now))
            assertFalse(repo.payRaid(7, RaidKind.PIRATE, now))
            assertFalse(repo.payRaid(9, RaidKind.DRAGON, now)) // paid with a ticket on Google Play
            assertTrue(repo.payRaid(8, RaidKind.KRAKEN, now))
            var p = repo.player.first()
            assertEquals(200, p.coins)
            assertEquals(10, p.diamonds)

            val won = RaidClaim(7, RaidKind.PIRATE, won = true, minutes = 60)
            assertTrue(repo.grantRaidReward(won, now))
            assertFalse(repo.grantRaidReward(won, now))
            p = repo.player.first()
            assertEquals(200 + RaidKind.PIRATE.reward.coins, p.coins)
            assertEquals(10 + RaidKind.PIRATE.reward.diamonds, p.diamonds)
            assertEquals(1, repo.inventory.first()[BuildingType.RAID_PIRATE_WHEEL])

            assertTrue(repo.grantRaidReward(RaidClaim(8, RaidKind.KRAKEN, won = false, minutes = 12), now))
            assertEquals(200 + RaidKind.PIRATE.reward.coins + 120, repo.player.first().coins)
            assertEquals(null, repo.inventory.first()[BuildingType.RAID_KRAKEN]?.takeIf { it > 0 })

            assertTrue(repo.recordRaidTicket("tok", now))
            assertFalse(repo.recordRaidTicket("tok", now))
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
        val raid = Raid(7, RaidKind.PIRATE, 80, 75, now - 3_600_000, now + 26 * 3_600_000, won = false, over = false, mine = 30, by = "Amy", byMe = false)
        tab("focus")
        rule.onNodeWithTag("focus-list").performScrollToNode(hasTestTag("team-card"))
        waitText("建立或加入團隊")
        rule.runOnUiThread { vm.setTeamForTest(team(now, raid, room = TeamRoom("ABCDEF", "讀書會", 2, 1))) }
        waitText("副本「黑帆海盜船」剩 5 分")
        // The team's open room shows on the study room card.
        rule.onNodeWithTag("focus-list").performScrollToNode(hasTestTag("study-room-card"))
        waitText("團隊的「讀書會」開著")
        rule.onNodeWithTag("focus-list").performScrollToNode(hasTestTag("team-open"))
        rule.onNodeWithTag("team-open").performClick()
        waitTag("team")
        waitText("K7P X2M")
        waitText("魔王剩 5 / 80 分・你打了 30 分")
        waitText("加入團隊讀書室")
        shot("team")
        rule.onNodeWithTag("team-member-bob").performScrollTo()
        waitText("這場副本打了 45 分")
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
        waitText("血量 80 分（每人 40 分）・限時 2 天")
    }

    @Test
    fun theShopsRaidsNeedATeamAndAConfirm() {
        waitTag("island-map")
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        rule.runOnUiThread { vm.setTeamForTest(null); vm.openShop(ShopSection.RAIDS) }
        waitTag("shop-raids")
        waitText("副本要組團隊才能打")
        shot("shop_none")
        rule.onNodeWithTag("raid-start-pirate").performScrollTo().performClick()
        // No team: off to make or join one.
        waitTag("team-join")
        rule.onNodeWithTag("team-join-go").assertIsNotEnabled()
        rule.onNodeWithTag("team-code").performTextInput("k7p x2m")
        rule.onNodeWithTag("team-join-go").assertIsEnabled()
        rule.onNodeWithTag("team-create").performScrollTo()
        // With a team and enough coins: the confirm dialog.
        val now = System.currentTimeMillis()
        rule.runOnUiThread {
            vm.setTeamForTest(team(now, null))
            vm.openShop(ShopSection.RAIDS)
        }
        waitTag("raid-pirate")
        rule.runOnUiThread { vm.raidToStart = RaidKind.PIRATE }
        waitText("開打「黑帆海盜船」？")
        waitTag("raid-start-ok")
        shot("confirm")
        assertNotNull(vm.raidToStart)
    }
}
