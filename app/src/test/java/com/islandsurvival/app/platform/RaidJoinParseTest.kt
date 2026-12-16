package com.islandsurvival.app.platform

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** 1.0.11 raid_join.sql: who joined a raid, and an older server (no joining) leaving everyone in. */
@RunWith(RobolectricTestRunner::class)
class RaidJoinParseTest {
    private fun raid(extra: String) = JSONObject("""{"id":5,"kind":"pirate","hp":140,"done":0,"started":null,"ends":null,"won":false,"over":false,"mine":0,"by":"阿島","by_me":false$extra}""")

    @Test
    fun joinedDeclinedAndCountComeFromTheServer() {
        val r = CloudClient.parseRaid(raid(""","joined":false,"declined":true,"joined_n":2"""))!!
        assertFalse(r.joined)
        assertTrue(r.declined)
        assertEquals(2, r.joinedCount)
    }

    @Test
    fun anOlderServerCountsEveryoneIn() {
        val r = CloudClient.parseRaid(raid(""))!!
        assertTrue(r.joined)
        assertFalse(r.declined)
        assertEquals(0, r.joinedCount)
    }
}
