package com.islandsurvival.app.domain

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
    fun `sealing needs usage access and the overlay permission, nothing else`() {
        assertFalse(BlockerPlanner.plan(RomFamily.STOCK, BlockerGrants()).ready)
        assertFalse(BlockerPlanner.plan(RomFamily.STOCK, BlockerGrants(usageAccess = true)).ready)
        assertFalse(BlockerPlanner.plan(RomFamily.STOCK, BlockerGrants(overlay = true)).ready)
        assertTrue(BlockerPlanner.plan(RomFamily.COLOROS, BlockerGrants(usageAccess = true, overlay = true)).ready)
    }

    @Test
    fun `strict skins also list the background step`() {
        val coloros = BlockerPlanner.plan(RomFamily.COLOROS, BlockerGrants())
        assertEquals(
            listOf(BlockerStep.USAGE_ACCESS, BlockerStep.OVERLAY, BlockerStep.BATTERY, BlockerStep.BACKGROUND),
            coloros.steps.map { it.first },
        )
        assertEquals(listOf(true, true, false, false), coloros.steps.map { it.second })
        val stock = BlockerPlanner.plan(RomFamily.STOCK, BlockerGrants())
        assertEquals(listOf(BlockerStep.USAGE_ACCESS, BlockerStep.OVERLAY, BlockerStep.BATTERY), stock.steps.map { it.first })
        assertEquals(null, stock.granted(BlockerStep.BACKGROUND))
    }
}
