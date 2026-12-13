package com.islandsurvival.app.platform

import com.islandsurvival.app.domain.BanKind
import com.islandsurvival.app.domain.LiveEventKind
import com.islandsurvival.app.domain.ShopItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** 0.85.2: what ops.sql's functions return, as PostgREST sends it. */
@RunWith(RobolectricTestRunner::class)
class OpsParsingTest {
    @Test
    fun liveEvents() {
        val json = """[{"id":3,"kind":"coins","percent":100,"title":"週末雙倍金幣","starts_at":"2026-11-20T16:00:00+00:00","ends_at":"2026-11-22T15:59:00.123456+00:00"},
            {"id":4,"kind":"party","percent":100,"title":"不認得的","starts_at":"2026-11-20T16:00:00+00:00","ends_at":"2026-11-22T16:00:00+00:00"},
            {"id":5,"kind":"shop_sale","percent":100,"title":"半價","starts_at":"bad","ends_at":"2026-11-22T16:00:00+00:00"}]"""
        val events = CloudClient.parseLiveEvents(json)
        assertEquals(1, events.size)
        val e = events[0]
        assertEquals(LiveEventKind.COINS, e.kind)
        assertEquals(100, e.percent)
        assertEquals(java.time.OffsetDateTime.parse("2026-11-20T16:00:00+00:00").toInstant().toEpochMilli(), e.startsMs)
        assertTrue(e.endsMs > e.startsMs)
        assertEquals(emptyList<Any>(), CloudClient.parseLiveEvents(""))
        assertEquals(emptyList<Any>(), CloudClient.parseLiveEvents("{\"message\":\"x\"}"))
    }

    @Test
    fun liveEventsWithGiftAndNote() {
        val json = """[{"id":7,"kind":"login_gift","percent":100,"title":"登入禮","starts_at":"2026-11-20T16:00:00+00:00","ends_at":"2026-11-22T16:00:00+00:00",
            "reward":{"coins":300,"diamonds":5,"coinMultiplier":3,"shopSaleHours":5,"items":{"POTION_SMALL":1}},"note":"每天來領"},
            {"id":8,"kind":"ad_chest","percent":2,"title":"寶箱","starts_at":"2026-11-20T16:00:00+00:00","ends_at":"2026-11-22T16:00:00+00:00","reward":null,"note":null}]"""
        val (gift, chest) = CloudClient.parseLiveEvents(json)
        assertEquals(LiveEventKind.LOGIN_GIFT, gift.kind)
        assertEquals(300, gift.reward!!.coins)
        // A login gift never multiplies coins or starts a sale.
        assertEquals(1.0, gift.reward!!.coinMultiplier, 0.0)
        assertEquals(0, gift.reward!!.shopSaleHours)
        assertEquals("每天來領", gift.note)
        assertEquals(LiveEventKind.AD_CHEST, chest.kind)
        assertEquals(null, chest.reward)
        assertEquals("", chest.note)
    }

    @Test
    fun bans() {
        val b = CloudClient.parseBan("""{"kind": "social", "until": "2026-11-21T13:45:58.792487+00:00", "reason": "騷擾別人"}""")!!
        assertEquals(BanKind.SOCIAL, b.kind)
        assertEquals("騷擾別人", b.reason)
        assertEquals(java.time.OffsetDateTime.parse("2026-11-21T13:45:58.792487+00:00").toInstant().toEpochMilli(), b.untilMs)
        val forever = CloudClient.parseBan("""{"kind":"full","reason":"","until":null}""")!!
        assertNull(forever.untilMs)
        assertNull(CloudClient.parseBan("null"))
        assertNull(CloudClient.parseBan(""))
        assertNull(CloudClient.parseBan(null))
    }

    @Test
    fun mail() {
        val json = """[{"id":1,"title":"補償","body":"昨天的錯誤","reward":{"coins": 500, "items": {"POTION_SMALL": 2, "NOPE": 1}},"created_at":"2026-11-18T13:45:58+00:00","retracted":false,"claimed":false},
            {"id":2,"title":"全體通知","body":"週末維修","reward":null,"created_at":"2026-11-18T13:45:58+00:00","retracted":true,"claimed":false}]"""
        val m = CloudClient.parseAdminMail(json)
        assertEquals(2, m.size)
        assertEquals(500, m[0].reward!!.coins)
        assertEquals(listOf(ShopItem.POTION_SMALL to 2), m[0].reward!!.items)
        assertNull(m[1].reward)
        assertTrue(m[1].retracted)
    }
}

/** 0.85.4: a sign-in the server ended (signed out on another device) reads as expired. */
class SessionGoneTest {
    @org.junit.Test
    fun refreshErrors() {
        org.junit.Assert.assertTrue(CloudErrors.sessionGone("refresh_token_not_found"))
        org.junit.Assert.assertTrue(CloudErrors.sessionGone("Invalid Refresh Token: Refresh Token Not Found"))
        org.junit.Assert.assertTrue(CloudErrors.sessionGone("refresh_token_already_used"))
        org.junit.Assert.assertFalse(CloudErrors.sessionGone("Unable to resolve host"))
        org.junit.Assert.assertFalse(CloudErrors.sessionGone("timeout"))
        org.junit.Assert.assertEquals("登入已過期，請重新登入", com.islandsurvival.app.domain.FriendErrors.message("refresh_token_not_found"))
        org.junit.Assert.assertEquals("登入已過期，請重新登入", com.islandsurvival.app.domain.FriendErrors.message("session_expired"))
        org.junit.Assert.assertEquals("登入已過期，請重新登入", com.islandsurvival.app.domain.AccountRules.message("session_expired"))
    }
}
