package com.islandsurvival.app.platform

import com.islandsurvival.app.domain.BuildingType
import com.islandsurvival.app.domain.FriendErrors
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
            """[{"id":1,"sender_name":"愛麗絲","kind":"coins","item":null,"amount":500},
                {"id":2,"sender_name":"愛麗絲","kind":"item","item":"POTION_SMALL","amount":3},
                {"id":3,"sender_name":"愛麗絲","kind":"item","item":"FUTURE_ITEM","amount":1}]""",
        )
        assertEquals(2, gifts.size)
        assertEquals(500, gifts[0].coins)
        assertNull(gifts[0].item)
        assertEquals(ShopItem.POTION_SMALL, gifts[1].item)
        assertEquals(0, gifts[1].coins)
        val built = CloudClient.parseContributions(
            """[{"id":7,"builder_name":"愛麗絲","building":"PALM","x":3,"y":3},{"id":8,"building":"NOPE","x":0,"y":0}]""",
        )
        assertEquals(1, built.size)
        assertEquals(BuildingType.PALM, built[0].type)
        assertEquals("愛麗絲", built[0].from)
    }

    @Test
    fun `server errors read as plain sentences`() {
        assertEquals("找不到這個帳號", FriendErrors.message("user_not_found"))
        assertEquals("今天送禮的次數用完了，明天再來", FriendErrors.message("gift_limit"))
        // friends.sql not run yet: PostgREST can't find the function.
        assertTrue(FriendErrors.message("PGRST202").contains("尚未啟用"))
        assertFalse(FriendErrors.message("something_else").isBlank())
    }
}
