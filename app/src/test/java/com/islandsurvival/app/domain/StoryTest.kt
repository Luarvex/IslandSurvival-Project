package com.islandsurvival.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StoryTest {
    @Test
    fun `chapters come at their levels, the opening and the ending bracket them`() {
        assertEquals(listOf(StoryChapter.SHIP), StoryChapter.reached(9, 10))
        assertTrue(StoryChapter.reached(10, 24).isEmpty()) // already past 10
        assertEquals(listOf(StoryChapter.FESTIVAL, StoryChapter.LIGHTHOUSE), StoryChapter.reached(20, 60))
        assertEquals(listOf(StoryChapter.ENDING), StoryChapter.reached(99, Progression.MAX_LEVEL))
        assertTrue(StoryChapter.INTRO !in StoryChapter.reached(0, 100))
        assertEquals(listOf(StoryChapter.INTRO), StoryChapter.unlocked(1))
        assertEquals(StoryChapter.entries.size, StoryChapter.unlocked(100).size)
        assertEquals(StoryScene.NAMING, StoryChapter.INTRO.pages.last().scene)
        assertEquals(Progression.MAX_LEVEL, StoryChapter.ENDING.level)
    }

    @Test
    fun `island names are trimmed and kept short`() {
        assertEquals("海角七號", IslandName.clean("  海角七號 "))
        assertEquals("Blue Lagoon", IslandName.clean("Blue   Lagoon"))
        assertNull(IslandName.clean("   "))
        assertNull(IslandName.clean("一二三四五六七八九十十一十二"))
        assertEquals("一二三四五六七八九十壹貳", IslandName.clean("一二三四五六七八九十壹貳"))
    }
}
