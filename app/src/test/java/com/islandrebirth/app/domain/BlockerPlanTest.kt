package com.islandrebirth.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockerPlanTest {
    @Test
    fun `skins are told apart by maker and system properties`() {
        assertEquals(RomFamily.COLOROS, RomFamily.detect("OPPO", "OPPO"))
        assertEquals(RomFamily.COLOROS, RomFamily.detect("realme", "realme"))
        assertEquals(RomFamily.COLOROS, RomFamily.detect("OnePlus", "OnePlus"))
        assertEquals(RomFamily.COLOROS, RomFamily.detect("Unknown", "x", mapOf("ro.build.version.oplusrom" to "V17.0")))
        assertEquals(RomFamily.MIUI, RomFamily.detect("Xiaomi", "Redmi"))
        assertEquals(RomFamily.MIUI, RomFamily.detect("x", "y", mapOf("ro.mi.os.version.name" to "OS2.0")))
        assertEquals(RomFamily.EMUI, RomFamily.detect("HUAWEI", "HUAWEI"))
        assertEquals(RomFamily.EMUI, RomFamily.detect("HONOR", "HONOR"))
        assertEquals(RomFamily.VIVO, RomFamily.detect("vivo", "iQOO"))
        assertEquals(RomFamily.SAMSUNG, RomFamily.detect("samsung", "samsung"))
        assertEquals(RomFamily.STOCK, RomFamily.detect("Google", "google"))
        assertEquals(RomFamily.STOCK, RomFamily.detect("Google", "google", mapOf("ro.miui.ui.version.name" to "")))
    }

    @Test
    fun `on ColorOS the overlay guard always runs, even with the accessibility service on`() {
        val none = BlockerPlanner.plan(BlockerMode.AUTO, RomFamily.COLOROS, BlockerGrants())
        assertTrue(none.useGuard)
        assertFalse(none.ready)
        assertEquals(
            listOf(BlockerStep.USAGE_ACCESS, BlockerStep.OVERLAY, BlockerStep.BATTERY, BlockerStep.BACKGROUND, BlockerStep.ACCESSIBILITY),
            none.steps.map { it.first },
        )
        // Accessibility on alone isn't trusted there… but it still counts as a working method.
        val a11y = BlockerPlanner.plan(BlockerMode.AUTO, RomFamily.COLOROS, BlockerGrants(accessibility = true))
        assertTrue(a11y.ready)
        assertEquals(BlockerPlanner.GUARD_GRACE_MS, a11y.guardGraceMs) // the accessibility shield goes first
        val guard = BlockerPlanner.plan(BlockerMode.AUTO, RomFamily.COLOROS, BlockerGrants(usageAccess = true, overlay = true))
        assertTrue(guard.guardReady)
        assertEquals(0L, guard.guardGraceMs)
        assertEquals("懸浮窗守護", guard.summary)
        val both = BlockerPlanner.plan(BlockerMode.AUTO, RomFamily.COLOROS, BlockerGrants(true, true, true))
        assertEquals("無障礙服務＋懸浮窗守護（備援）", both.summary)
    }

    @Test
    fun `on stock Android the accessibility service is the method and the guard is only a fallback`() {
        val a11y = BlockerPlanner.plan(BlockerMode.AUTO, RomFamily.STOCK, BlockerGrants(accessibility = true, usageAccess = true, overlay = true))
        assertTrue(a11y.ready)
        assertFalse(a11y.useGuard) // no second shield where the service works
        val fallback = BlockerPlanner.plan(BlockerMode.AUTO, RomFamily.STOCK, BlockerGrants(usageAccess = true, overlay = true))
        assertTrue(fallback.useGuard)
        assertTrue(fallback.ready)
        assertFalse(BlockerPlanner.plan(BlockerMode.AUTO, RomFamily.STOCK, BlockerGrants(usageAccess = true)).ready)
    }

    @Test
    fun `a chosen method is used as chosen`() {
        val onlyA11y = BlockerPlanner.plan(BlockerMode.ACCESSIBILITY, RomFamily.COLOROS, BlockerGrants(usageAccess = true, overlay = true))
        assertFalse(onlyA11y.useGuard)
        assertFalse(onlyA11y.ready)
        val onlyGuard = BlockerPlanner.plan(BlockerMode.OVERLAY, RomFamily.STOCK, BlockerGrants(accessibility = true))
        assertFalse(onlyGuard.useAccessibility)
        assertFalse(onlyGuard.ready) // needs usage access and the overlay permission
        assertTrue(BlockerPlanner.plan(BlockerMode.OVERLAY, RomFamily.STOCK, BlockerGrants(usageAccess = true, overlay = true)).ready)
        assertEquals(BlockerMode.AUTO, BlockerMode.fromName(null))
        assertEquals(BlockerMode.OVERLAY, BlockerMode.fromName("OVERLAY"))
        assertEquals(BlockerMode.AUTO, BlockerMode.fromName("nonsense"))
    }
}
