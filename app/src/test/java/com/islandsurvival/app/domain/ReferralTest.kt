package com.islandsurvival.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReferralTest {
    @Test
    fun `codes are 4 to 16 of a-z, digits and underscore`() {
        assertEquals("eric2026", ReferralRules.cleanCode(" Eric2026 "))
        assertNull(ReferralRules.cleanCode("abc"))
        assertNull(ReferralRules.cleanCode("a.b.c.d"))
        assertNull(ReferralRules.cleanCode("x".repeat(17)))
    }

    @Test
    fun `100 diamonds at the second sign-up, then 75 each`() {
        assertEquals(0, ReferralRules.earned(0))
        assertEquals(0, ReferralRules.earned(1))
        assertEquals(100, ReferralRules.earned(2))
        assertEquals(175, ReferralRules.earned(3))
        assertEquals(100 + 8 * 75, ReferralRules.earned(10))
        assertEquals(1_450, ReferralRules.earned(20)) // counts at most 20
        assertEquals(1_450, ReferralRules.earned(50))
        assertEquals("再 1 位朋友升到 Lv 5，就能拿 100 鑽石", ReferralRules.nextStep(1))
        assertEquals("不能用推薦人自己的手機填他的邀請碼", AccountRules.message("own_device"))
        assertEquals("不能填自己的推薦碼", AccountRules.message("own_code"))
        assertEquals("邀請碼只能在註冊時填寫", AccountRules.message("too_late"))
    }
}
