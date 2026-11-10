package com.islandsurvival.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateTest {
    private val none = UpdatePolicy()

    @Test
    fun `below the server's minimum version, updating is required`() {
        assertEquals(UpdateNeed.REQUIRED, AppUpdateRules.need(94, UpdatePolicy(minVersionCode = 95), available = null))
        assertEquals(UpdateNeed.REQUIRED, AppUpdateRules.need(94, UpdatePolicy(minVersionCode = 95), available = 96))
        assertEquals(UpdateNeed.NONE, AppUpdateRules.need(95, UpdatePolicy(minVersionCode = 95), available = null))
    }

    @Test
    fun `a newer Play release is optional unless its priority is high`() {
        assertEquals(UpdateNeed.OPTIONAL, AppUpdateRules.need(94, none, available = 95))
        assertEquals(UpdateNeed.OPTIONAL, AppUpdateRules.need(94, none, available = 95, priority = 3))
        assertEquals(UpdateNeed.REQUIRED, AppUpdateRules.need(94, none, available = 95, priority = 4))
        assertEquals(UpdateNeed.NONE, AppUpdateRules.need(94, none, available = 94))
        assertEquals(UpdateNeed.NONE, AppUpdateRules.need(94, none, available = null, priority = 5))
    }

    @Test
    fun `an optional update is offered once a day per version`() {
        val day = AppUpdateRules.OPTIONAL_EVERY_MS
        assertTrue(AppUpdateRules.offerOptional(95, lastOffered = 0, lastOfferedMs = 0, nowMs = 1_000))
        assertFalse(AppUpdateRules.offerOptional(95, lastOffered = 95, lastOfferedMs = 1_000, nowMs = 1_000 + day - 1))
        assertTrue(AppUpdateRules.offerOptional(95, lastOffered = 95, lastOfferedMs = 1_000, nowMs = 1_000 + day))
        assertTrue(AppUpdateRules.offerOptional(96, lastOffered = 95, lastOfferedMs = 1_000, nowMs = 2_000)) // a newer one
    }
}
