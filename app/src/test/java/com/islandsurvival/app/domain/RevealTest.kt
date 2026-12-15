package com.islandsurvival.app.domain

import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

/** 1.0.0: later months' pass content isn't shown before its month. */
@RunWith(RobolectricTestRunner::class)
class RevealTest {
    @After fun reset() { PassThemes.overrides = emptyMap() }

    @Test
    fun `only this and past months' pass raids and buildings are out`() {
        val dec = LocalDate.of(2026, 12, 15)
        val blizzard = RaidKind.of("blizzard")!!
        val nian = RaidKind.of("nian")!!
        assertTrue(Reveal.raid(blizzard, dec))
        assertFalse(Reveal.raid(nian, dec))
        assertTrue(Reveal.raid(RaidKind.PIRATE, dec))
        assertTrue(Reveal.building(BuildingType.PASS_DEC_TANGYUAN, dec))
        assertFalse(Reveal.building(BuildingType.PASS_NY_LANTERNS, dec))
        assertFalse(Reveal.building(nian.reward.building, dec))
        assertTrue(Reveal.building(blizzard.reward.building, dec))
        assertTrue(Reveal.building(BuildingType.PALM, dec))
        // Once January comes, its pass is out (and December's stays).
        val jan = LocalDate.of(2027, 1, 1)
        assertTrue(Reveal.raid(nian, jan))
        assertTrue(Reveal.building(BuildingType.PASS_NY_LANTERNS, jan))
        assertTrue(Reveal.building(BuildingType.PASS_DEC_TANGYUAN, jan))
        // In December nothing later is out.
        val later = RaidItems.PASS_KINDS.filter { it.month != 12 }
        assertTrue(later.none { Reveal.raid(it, dec) })
        assertTrue(PassThemes.ALL.filter { PassThemes.theme(it) != PassTheme.WINTER_FEST }.none { Reveal.building(it, dec) })
    }
}
