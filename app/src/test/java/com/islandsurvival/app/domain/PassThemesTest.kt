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
        assertTrue(BuildingType.PASS_MOM_GIFT in MonthlyPass.premium(50, YearMonth.of(2027, 5)).buildings)
    }

    @Test
    fun `limited buildings are never sold and all have a theme`() {
        PassThemes.ALL.forEach { assertFalse(it.purchasable); assertTrue(it.collectible) }
        assertEquals(36, PassThemes.ALL.size)
        // Every building belongs to exactly one theme and every one has a sprite category.
        assertEquals(36, PassTheme.entries.sumOf { it.buildings.size })
        PassThemes.ALL.forEach { assertEquals(BuildingCategory.COLLECTIBLE, BuildingCategory.of(it)) }
    }

    @Test
    fun `every month of 2027 has its own theme`() {
        val year = (1..12).map { PassThemes.forMonth(YearMonth.of(2027, it))!! }
        assertEquals(12, year.map { it.titleZh }.toSet().size)
        assertEquals(36, year.flatMap { it.buildings }.toSet().size)
        assertEquals("萬聖節", PassThemes.forMonth(YearMonth.of(2027, 10))!!.titleZh)
    }

    @Test
    fun `members can buy a building once its month is over, not while it is given`() {
        val lion = BuildingType.PASS_NY_LION
        assertEquals(160, PassThemes.price(lion))
        assertEquals(100, PassThemes.price(BuildingType.PASS_HW_GHOST))
        assertEquals(240, PassThemes.price(BuildingType.PASS_DEC_COUNTDOWN))
        assertNull(PassThemes.price(BuildingType.CAMPFIRE))
        // Not before its first month, not during it, yes after.
        assertFalse(PassThemes.buyable(lion, java.time.LocalDate.of(2026, 12, 20)))
        assertFalse(PassThemes.buyable(lion, java.time.LocalDate.of(2027, 1, 20)))
        assertTrue(PassThemes.buyable(lion, java.time.LocalDate.of(2027, 2, 1)))
        // December 2026 (the first themed month) opens on 2027-01-01.
        assertFalse(PassThemes.buyable(BuildingType.PASS_DEC_WISH_TREE, java.time.LocalDate.of(2026, 12, 31)))
        assertTrue(PassThemes.buyable(BuildingType.PASS_DEC_WISH_TREE, java.time.LocalDate.of(2027, 1, 1)))
        // Given again next January: off sale that month only.
        assertFalse(PassThemes.buyable(lion, java.time.LocalDate.of(2028, 1, 5)))
        assertTrue(PassThemes.buyable(lion, java.time.LocalDate.of(2028, 2, 5)))
        assertEquals(YearMonth.of(2028, 1), PassThemes.nextShown(lion, YearMonth.of(2027, 2)))
        // A month an admin moved a building into closes it that month.
        PassThemes.overrides = mapOf(YearMonth.of(2027, 6) to MonthTheme(YearMonth.of(2027, 6), "再來", "Again", listOf(lion, null, null)))
        assertFalse(PassThemes.buyable(lion, java.time.LocalDate.of(2027, 6, 2)))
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
