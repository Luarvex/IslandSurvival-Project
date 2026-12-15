package com.islandsurvival.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GloryRulesTest {
    private val day = 86_400_000L

    @Test
    fun `one monument at once, then one every 30 days, finer the longer`() {
        assertEquals(1, GloryRules.monumentsDue(0, 0))
        assertEquals(1, GloryRules.monumentsDue(0, 29 * day))
        assertEquals(2, GloryRules.monumentsDue(0, 30 * day))
        assertEquals(13, GloryRules.monumentsDue(0, 360 * day))
        assertEquals(30 * day, GloryRules.nextAtMs(0, 5 * day))
        assertEquals(BuildingType.GLORY_MONUMENT, GloryRules.monument(1))
        assertEquals(BuildingType.GLORY_MONUMENT_BRONZE, GloryRules.monument(3))
        assertEquals(BuildingType.GLORY_MONUMENT_SILVER, GloryRules.monument(6))
        assertEquals(BuildingType.GLORY_MONUMENT_GOLD, GloryRules.monument(12))
        assertEquals(BuildingType.GLORY_MONUMENT_DIAMOND, GloryRules.monument(13))
        assertEquals("glory-monument", GloryRules.key(1))
        assertEquals("glory-monument:2", GloryRules.key(2))
    }

    @Test
    fun `member medal tiers by months paid`() {
        assertEquals(0, MemberMedal.tier(0))
        assertEquals(1, MemberMedal.tier(2))
        assertEquals(2, MemberMedal.tier(3))
        assertEquals(3, MemberMedal.tier(11))
        assertEquals(4, MemberMedal.tier(12))
        assertEquals(5, MemberMedal.tier(40))
        assertEquals(1 to 2, MemberMedal.next(2))
        assertNull(MemberMedal.next(24))
    }
}
