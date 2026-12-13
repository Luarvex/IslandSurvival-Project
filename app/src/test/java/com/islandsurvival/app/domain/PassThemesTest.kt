package com.islandsurvival.app.domain

import com.islandsurvival.app.platform.CloudClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
class PassThemesTest {
    @After fun reset() { PassThemes.overrides = emptyMap() }

    @Test
    fun `built-in themes give a limited building at deluxe tiers 15, 30 and 50`() {
        val jan = YearMonth.of(2027, 1)
        assertEquals(listOf(BuildingType.PASS_NY_LANTERNS, BuildingType.PASS_NY_LION, BuildingType.PASS_NY_GATE),
            PassThemes.TIERS.map { PassThemes.building(jan, it) })
        assertTrue(BuildingType.PASS_NY_LANTERNS in MonthlyPass.premium(15, jan).buildings)
        assertTrue(BuildingType.PASS_NY_GATE in MonthlyPass.premium(50, jan).buildings)
        // The free track and the currencies don't change.
        assertTrue((1..MonthlyPass.TIERS).none { t -> MonthlyPass.free(t, jan).buildings.any { it in PassThemes.ALL } })
        assertNull(PassThemes.forMonth(YearMonth.of(2027, 5)))
        assertFalse((1..MonthlyPass.TIERS).any { t -> MonthlyPass.premium(t, YearMonth.of(2027, 5)).buildings.any { it in PassThemes.ALL } })
    }

    @Test
    fun `limited buildings are never sold and all have a theme`() {
        PassThemes.ALL.forEach { assertFalse(it.purchasable); assertTrue(it.collectible) }
        assertEquals(12, PassThemes.ALL.size)
    }

    @Test
    fun `server themes override, unknown buildings leave their tier empty`() {
        val json = """[{"month":"2027-05","title_zh":"母親節","title_en":"Mother's Day","buildings":["PASS_VAL_ROSES","FUTURE_THING","PASS_SPRING_BLOSSOM"]},
            {"month":"bad","title_zh":"x","buildings":[]}]"""
        val themes = CloudClient.parsePassThemes(json)
        assertEquals(1, themes.size)
        PassThemes.overrides = themes
        val may = YearMonth.of(2027, 5)
        assertEquals("母親節", PassThemes.forMonth(may)!!.titleZh)
        assertEquals(BuildingType.PASS_VAL_ROSES, PassThemes.building(may, 15))
        assertNull(PassThemes.building(may, 30))
        assertEquals(BuildingType.PASS_SPRING_BLOSSOM, PassThemes.building(may, 50))
        assertTrue(CloudClient.parsePassThemes("nonsense").isEmpty())
    }
}
