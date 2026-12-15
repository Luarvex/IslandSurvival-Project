package com.islandsurvival.app.platform

import com.islandsurvival.app.domain.BuildingType
import com.islandsurvival.app.domain.FriendErrors
import com.islandsurvival.app.domain.GiftKind
import com.islandsurvival.app.domain.ShopItem
import com.islandsurvival.app.domain.Terrain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Friends: the server's JSON (docs/supabase/friends.sql) read into app data. */
@RunWith(RobolectricTestRunner::class)
class FriendsParsingTest {
    @Test
    fun `friend list with requests and build invites`() {
        val json = """[
          {"user_id":"b","username":"bob","name":"鮑伯","island_name":"鮑伯島","level":37,"status":"accepted",
           "incoming":false,"i_can_build":true,"they_can_build":false,"save_updated_at":"2026-11-06T01:00:00Z"},
          {"user_id":"c","username":"carol","name":null,"island_name":null,"level":1,"status":"pending",
           "incoming":true,"i_can_build":false,"they_can_build":false,"save_updated_at":null}
        ]"""
        val list = CloudClient.parseFriends(json)
        assertEquals(2, list.size)
        val bob = list[0]
        assertTrue(bob.accepted && bob.iCanBuild && !bob.theyCanBuild)
        assertEquals("鮑伯島", bob.islandName)
        val carol = list[1]
        assertEquals("carol", carol.name) // no display name: the username
        assertTrue(carol.incoming && !carol.accepted)
        assertNull(carol.saveUpdatedAt)
        assertTrue(CloudClient.parseFriends("not json").isEmpty())
    }

    @Test
    fun `a visited island is read from the save's own rows`() {
        val json = """{"name":"鮑伯","island_name":"鮑伯島","level":37,"can_build":true,
          "tile":[{"x":2,"y":2,"terrain":"FOREST","owned":1,"damaged":0},
                  {"x":3,"y":2,"terrain":"NOT_A_TERRAIN","owned":true,"damaged":true},
                  {"x":9,"y":9,"terrain":"GRASS","owned":0,"damaged":0}],
          "building":[{"id":1,"type":"HUT","x":4,"y":4,"createdAtMs":0},
                      {"id":2,"type":"PALM","x":2,"y":2,"flipped":1},
                      {"id":3,"type":"SOMETHING_NEWER","x":3,"y":3}]}"""
        val v = CloudClient.parseVisit(json)
        assertEquals(2, v.tiles.size) // the unowned row is not drawn
        assertEquals(Terrain.FOREST, v.tiles[0].terrain)
        assertEquals(Terrain.GRASS, v.tiles[1].terrain) // unknown terrain: plain grass
        assertTrue(v.tiles[1].damaged)
        assertEquals(listOf(BuildingType.HUT, BuildingType.PALM), v.buildings.map { it.type }) // unknown skipped
        assertTrue(v.buildings[1].flipped)
        assertTrue(v.canBuild)
        assertEquals(37, v.level)
    }

    @Test
    fun `gifts and contributions skip what this version can't use`() {
        val gifts = CloudClient.parseGifts(
            """[{"id":1,"sender_name":"愛麗絲","kind":"coins","item":null,"amount":500,"items":null},
                {"id":2,"sender_name":"愛麗絲","kind":"item","item":"POTION_SMALL","amount":3},
                {"id":3,"sender_name":"愛麗絲","kind":"item","item":"FUTURE_ITEM","amount":1},
                {"id":4,"sender_name":"愛麗絲","kind":"diamonds","item":null,"amount":30,"items":null},
                {"id":5,"sender_name":"愛麗絲","kind":"pack","item":null,"amount":5,"items":[{"item":"CAKE","n":3},{"item":"FUTURE_ITEM","n":1},{"item":"BENTO","n":1}]},
                {"id":6,"sender_name":"愛麗絲","kind":"membership","item":null,"amount":1,"items":null},
                {"id":7,"sender_name":"愛麗絲","kind":"pass","item":null,"amount":1,"items":null},
                {"id":8,"sender_name":"愛麗絲","kind":"future_kind","amount":1},
                {"id":9,"sender_name":"愛麗絲","kind":"paid_pack","amount":1,"items":[{"pack":"diamonds_80"}]},
                {"id":10,"sender_name":"愛麗絲","kind":"paid_pack","amount":1,"items":null}]""",
        )
        assertEquals(listOf(1L, 2L, 4L, 5L, 6L, 7L, 9L), gifts.map { it.id })
        assertEquals("diamonds_80", gifts[6].packId)
        assertEquals(listOf("鑽石 ×80"), gifts[6].lines())
        assertEquals(GiftKind.COINS, gifts[0].kind)
        assertEquals(500, gifts[0].amount)
        // The old one-item gift reads as a pack of that item.
        assertEquals(GiftKind.PACK, gifts[1].kind)
        assertEquals(listOf(ShopItem.POTION_SMALL to 3), gifts[1].items)
        assertEquals(GiftKind.DIAMONDS, gifts[2].kind)
        assertEquals(listOf("鑽石 ×30"), gifts[2].lines())
        // Unknown items in a pack are left out.
        assertEquals(listOf(ShopItem.CAKE to 3, ShopItem.BENTO to 1), gifts[3].items)
        assertEquals(GiftKind.MEMBERSHIP, gifts[4].kind)
        assertEquals(GiftKind.PASS, gifts[5].kind)
        val built = CloudClient.parseContributions(
            """[{"id":7,"builder_name":"愛麗絲","building":"PALM","x":3,"y":3},{"id":8,"building":"NOPE","x":0,"y":0}]""",
        )
        assertEquals(1, built.size)
        assertEquals(BuildingType.PALM, built[0].type)
        assertEquals("愛麗絲", built[0].from)
    }

    @Test
    fun `a random pack takes five things from the bag, never more than there are`() {
        val bag = mapOf(ShopItem.CAKE to 2, ShopItem.BENTO to 1, ShopItem.POTION_SMALL to 10, ShopItem.FLAG_COUPON to 0)
        repeat(200) { seed ->
            val pack = com.islandsurvival.app.domain.GiftRules.drawPack(bag, kotlin.random.Random(seed))!!
            assertEquals(5, pack.sumOf { it.second })
            pack.forEach { (item, n) -> assertTrue(n <= (bag[item] ?: 0)) }
            assertEquals(pack.map { it.first }.distinct().size, pack.size)
        }
        assertEquals(13, com.islandsurvival.app.domain.GiftRules.packable(bag))
        assertNull(com.islandsurvival.app.domain.GiftRules.drawPack(mapOf(ShopItem.CAKE to 4)))
        assertEquals(listOf(ShopItem.CAKE to 5), com.islandsurvival.app.domain.GiftRules.drawPack(mapOf(ShopItem.CAKE to 5)))
    }

    @Test
    fun `the leaderboard reads in place order with your own row`() {
        val rows = CloudClient.parseLeaderboard(
            """[{"place":522,"name":"我","username":"me_1","island_name":null,"level":3,"focus_minutes":100,"is_me":true},
                {"place":2,"name":"小卡","username":null,"island_name":"卡島","level":59,"focus_minutes":5000,"is_me":false,"land":144,"prosperity":3200,"month_gain":450},
                {"place":1,"name":"鮑伯","username":"bob","island_name":"鮑伯島","level":99,"focus_minutes":99999,"is_me":false},
                {"place":0,"name":"壞資料"}]""",
        )
        assertEquals(listOf(1, 2, 522), rows.map { it.place })
        assertTrue(rows.last().me)
        assertEquals("卡島", rows[1].islandName)
        assertNull(rows[1].username)
        // Island area: from servers with leaderboard_land.sql; 0 from older ones.
        assertEquals(144, rows[1].land)
        assertEquals(0, rows[0].land)
        // 繁榮度 and this month's growth (leaderboard_prosperity.sql, 0.84.0); 0 from older servers.
        assertEquals(3200, rows[1].prosperity)
        assertEquals(450, rows[1].monthGain)
        assertEquals(0, rows[0].prosperity)
        assertEquals("繁榮度 3,200" to "繁華城鎮", com.islandsurvival.app.domain.Leaderboard.figures(rows[1], com.islandsurvival.app.domain.LeaderBy.PROSPERITY))
        assertEquals("+450" to "繁榮度 3,200", com.islandsurvival.app.domain.Leaderboard.figures(rows[1], com.islandsurvival.app.domain.LeaderBy.MONTH))
    }

    @Test
    fun `a focus record goes to friends and back the same`() {
        val zone = java.time.ZoneId.of("Asia/Taipei")
        val today = java.time.LocalDate.of(2026, 11, 6)
        fun at(day: java.time.LocalDate, min: Int) = com.islandsurvival.app.domain.SessionRecord(day.atTime(9, 0).atZone(zone).toInstant().toEpochMilli(), min, min > 0)
        val records = listOf(at(today, 30), at(today.minusDays(1), 45), at(today.minusDays(2), 25), at(today.minusDays(4), 60), at(today.minusDays(60), 90))
        val share = com.islandsurvival.app.domain.FocusShareRules.build(records, today, zone, 60)
        assertEquals(30, share.days.size)
        assertEquals(today, share.days.last().day)
        assertEquals(250, share.totalMinutes) // every session, not only the last 30 days
        assertEquals(160, share.recentMinutes)
        assertEquals(3, share.streak) // today, yesterday, the day before
        val back = CloudClient.parseFocusShare(CloudClient.focusShareJson(share).put("updated_at", "2026-11-06T10:00:00+00:00").toString())!!
        assertEquals(share.days, back.days)
        assertEquals(share.copy(updatedAt = "2026-11-06T10:00:00+00:00"), back)
        assertNull(CloudClient.parseFocusShare("null"))
        // A day without focus yet doesn't break the streak.
        val tomorrow = com.islandsurvival.app.domain.DayTotal(today.plusDays(1), 0, 0)
        assertEquals(3, com.islandsurvival.app.domain.FocusShareRules.streak(share.days + tomorrow))
        // Two days without: the run is over.
        assertEquals(0, com.islandsurvival.app.domain.FocusShareRules.streak(share.days + tomorrow + tomorrow.copy(day = today.plusDays(2))))
    }

    @Test
    fun `a gift code's reward reads what this version knows`() {
        val r = CloudClient.parseCodeReward(
            "WELCOME",
            org.json.JSONObject("""{"code":"WELCOME2026","coins":500,"diamonds":30,"items":{"POTION_SMALL":3,"FUTURE":1},"buildings":{"PALM":2}}"""),
        )
        assertEquals("WELCOME2026", r.code)
        assertEquals(listOf("金幣 ×500", "鑽石 ×30", "${ShopItem.POTION_SMALL.label} ×3", "${BuildingType.PALM.label} ×2"), r.lines())
        assertEquals("ABC_123", com.islandsurvival.app.domain.GiftCodeRules.clean(" abc_123 "))
        assertNull(com.islandsurvival.app.domain.GiftCodeRules.clean("a b"))
        assertEquals("你已經用過這個禮包碼了", com.islandsurvival.app.domain.AccountRules.message("code_already_used"))
    }

    @Test
    fun `server errors read as plain sentences`() {
        assertEquals("找不到這個帳號", FriendErrors.message("user_not_found"))
        assertEquals("今天的免費禮物送過了，明天再來", FriendErrors.message("gift_limit"))
        // friends.sql not run yet: PostgREST can't find the function.
        assertTrue(FriendErrors.message("PGRST202").contains("暫時無法使用"))
        assertFalse(FriendErrors.message("something_else").isBlank())
    }

    @Test
    fun `gift code rewards read the shop sale and the coin multiplier`() {
        val r = CloudClient.parseCodeReward("TEST3", org.json.JSONObject(
            """{"code":"test3","coinMultiplier":1.5,"flags":5,"items":{"FERTILIZER_SMALL":1,"FERTILIZER_MEDIUM":1,"FERTILIZER_LARGE":1}}""",
        ))
        assertEquals(1.5, r.coinMultiplier, 0.0)
        assertEquals(5, r.flags)
        assertEquals(3, r.items.size)
        assertEquals(24, CloudClient.parseCodeReward("TEST1", org.json.JSONObject("""{"shopSaleHours":24}""")).shopSaleHours)
        assertEquals(100, CloudClient.parseCodeReward("TEST2", org.json.JSONObject("""{"diamonds":100}""")).diamonds)
        // Out of range: capped.
        val wild = CloudClient.parseCodeReward("X", org.json.JSONObject("""{"coinMultiplier":500,"shopSaleHours":99999}"""))
        assertEquals(10.0, wild.coinMultiplier, 0.0)
        assertEquals(24 * 30, wild.shopSaleHours)
    }

    @Test
    fun `rewards read membership days and deluxe passes, capped`() {
        val r = CloudClient.parseCodeReward("M", org.json.JSONObject("""{"memberDays":30,"passes":2}"""))
        assertEquals(30, r.memberDays)
        assertEquals(2, r.passes)
        assertEquals(listOf("島主月卡 30 天", "豪華通行證 ×2"), r.lines())
        val wild = CloudClient.parseCodeReward("M", org.json.JSONObject("""{"memberDays":9999,"passes":99}"""))
        assertEquals(365, wild.memberDays)
        assertEquals(12, wild.passes)
    }

    @Test
    fun `name badges read the glory badge and the medal tier`() {
        val m = CloudClient.parseNameBadges("""[{"username":"Gloria","glory":true,"medal":0},{"username":"max","glory":false,"medal":3},{"username":null}]""")
        assertEquals(2, m.size)
        assertTrue(m.getValue("gloria").glory)
        assertEquals(3, m.getValue("max").medal)
        assertTrue(CloudClient.parseNameBadges("{}").isEmpty())
    }

    @Test
    fun `a free trial reads its id and days`() {
        val t = CloudClient.parseMemberTrial("""[{"id":3,"days":7,"ends_at":"2026-12-31T00:00:00+00:00","claimed":false}]""")!!
        assertEquals(3L, t.id)
        assertEquals(7, t.days)
        assertFalse(t.claimed)
        assertNull(CloudClient.parseMemberTrial("[]"))
        assertNull(CloudClient.parseMemberTrial("""{"code":"PGRST202"}"""))
    }

    @Test
    fun `the update policy reads the minimum version and the message`() {
        val p = CloudClient.parseUpdatePolicy("""{"min_version_code": 95, "message": "請更新"}""")
        assertEquals(95, p.minVersionCode)
        assertEquals("請更新", p.message)
        assertEquals(com.islandsurvival.app.domain.UpdatePolicy(), CloudClient.parseUpdatePolicy("""{"min_version_code": 0, "message": null}"""))
        assertEquals(com.islandsurvival.app.domain.UpdatePolicy(), CloudClient.parseUpdatePolicy("not json"))
    }

    @Test
    fun `an absurd visited island is cut down instead of crashing the visitor`() {
        val far = """{"x":2000000000,"y":-2000000000,"terrain":"GRASS","owned":1}"""
        val many = (0 until 9000).joinToString(",") { """{"x":${it % 90},"y":${it / 90},"terrain":"GRASS","owned":1}""" }
        val houses = (0 until 9000).joinToString(",") { """{"id":$it,"type":"HUT","x":${it % 90},"y":${it / 90}}""" }
        val v = CloudClient.parseVisit("""{"name":"x","level":1,"tile":[$far,$many],"building":[{"id":1,"type":"HUT","x":99999,"y":0},$houses]}""")
        assertEquals(CloudClient.VISIT_MAX_ROWS - 1, v.tiles.size) // the far tile is dropped, the rest capped
        assertTrue(v.tiles.all { it.x in 0..89 })
        assertEquals(CloudClient.VISIT_MAX_ROWS - 1, v.buildings.size)
    }

    @Test
    fun `announcements carry their publish time, and scheduling sends it`() {
        val list = CloudClient.parseAnnouncements(
            """[{"id":3,"title":"排程","body":"b","created_at":"2026-11-12T00:00:00+00:00","publish_at":"2026-11-20T12:00:00+00:00"},
                {"id":2,"title":"舊","body":"b","created_at":"2026-11-01T00:00:00+00:00"}]""",
        )
        assertEquals("2026-11-20T12:00:00+00:00", list[0].publishAt)
        assertEquals(null, list[1].publishAt)
        assertEquals("2026-11-01T00:00:00+00:00", list[1].shownAt)
        val now = CloudClient.announcementJson("t", "b", null)
        assertFalse(now.has("publish_at")) // so a server without the column still takes it
        val later = CloudClient.announcementJson("t", "b", 1_795_176_000_000L)
        assertEquals("2026-11-20T12:00:00Z", later.getString("publish_at"))
    }

    @Test
    fun `announcements carry edits and retractions, and admins read the stats`() {
        val list = CloudClient.parseAnnouncements(
            """[{"id":5,"title":"t","body":"b","created_at":"2026-11-12T00:00:00+00:00","publish_at":"2026-11-12T00:00:00+00:00",
                 "updated_at":"2026-11-12T03:00:00+00:00","retracted_at":"2026-11-12T04:00:00+00:00"},
                {"id":4,"title":"t","body":"b","created_at":"2026-11-11T00:00:00+00:00","updated_at":null,"retracted_at":null}]""",
        )
        assertEquals("2026-11-12T03:00:00+00:00", list[0].updatedAt)
        assertTrue(list[0].retracted)
        assertEquals(null, list[1].updatedAt)
        assertFalse(list[1].retracted)
        val stats = CloudClient.parseAnnouncementStats("""[{"id":5,"confirmed":12,"confirmed_signed_in":10,"active_since":16},{"id":4,"confirmed":0,"confirmed_signed_in":0,"active_since":0}]""")
        assertEquals(com.islandsurvival.app.domain.AnnouncementStats(12, 10, 16), stats[5L])
        assertEquals("62.50%", stats[5L]!!.ratePercent)
        assertEquals(null, stats[4L]!!.ratePercent)
        assertTrue(CloudClient.parseAnnouncementStats("oops").isEmpty())
    }

    @Test
    fun `feedback replies and thank-yous parse for players and admins`() {
        val mine = CloudClient.parseFeedbackMessages(
            """[{"id":4,"kind":"thanks","body":"謝謝","coins":100,"diamonds":10,"created_at":"2026-11-12T10:00:00+00:00","retracted":false,"feedback_kind":"idea","feedback_body":"可以自訂類別"},
                {"id":2,"kind":"reply","body":"已修好","coins":0,"diamonds":0,"created_at":"2026-11-12T09:00:00+00:00","retracted":true,"feedback_kind":null,"feedback_body":null},
                {"id":9,"kind":"weird","body":"x"}]""",
        )
        assertEquals(2, mine.size)
        assertEquals(com.islandsurvival.app.domain.FeedbackMessageKind.THANKS, mine[0].kind)
        assertEquals(com.islandsurvival.app.domain.FeedbackKind.IDEA, mine[0].feedbackKind)
        assertTrue(mine[1].retracted)
        assertEquals(null, mine[1].feedbackBody)
        val admin = CloudClient.parseFeedbackReplies(
            """[{"id":1,"feedback_id":7,"kind":"reply","body":"好","coins":0,"diamonds":0,"created_at":"2026-11-12T09:00:00+00:00","retracted_at":null,"claimed_at":null},
                {"id":3,"feedback_id":7,"kind":"thanks","body":"謝","coins":100,"diamonds":10,"created_at":"2026-11-12T09:00:00+00:00","retracted_at":null,"claimed_at":"2026-11-12T10:00:00+00:00"}]""",
        )
        assertFalse(admin[0].retracted)
        assertTrue(admin[1].claimed)
        assertEquals(7L, admin[1].feedbackId)
    }

    @Test
    fun `focus subcategories survive the trip through the prefs`() {
        val subs = mapOf(com.islandsurvival.app.domain.FocusTag.STUDY to listOf("數學", "英文"), com.islandsurvival.app.domain.FocusTag.WORK to listOf("專案A"))
        assertEquals(subs, com.islandsurvival.app.domain.FocusSubs.decode(com.islandsurvival.app.domain.FocusSubs.encode(subs)))
        assertTrue(com.islandsurvival.app.domain.FocusSubs.decode("broken").isEmpty())
        assertTrue(com.islandsurvival.app.domain.FocusSubs.decode("").isEmpty())
    }
}
