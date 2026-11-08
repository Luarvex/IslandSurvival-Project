package com.islandsurvival.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AvatarTest {
    @Test
    fun `a look is saved and read back, bad values fall back`() {
        val a = Avatar(HairStyle.AFRO, 'H', 'W', 'R', 'K', FaceExtra.MUSTACHE)
        assertEquals(a, Avatar.decode(a.encode()))
        assertEquals(Avatar(), Avatar.decode(null))
        assertEquals(Avatar(), Avatar.decode("nonsense"))
        assertEquals(HairStyle.SHORT, Avatar.decode("NOPE,d,o,B,N,NONE").hair)
        assertEquals('d', Avatar.decode("SHORT,#,o,B,N,NONE").hairColour) // not a hair colour
    }

    @Test
    fun `every look draws a whole figure with two separate eyes`() {
        for (h in HairStyle.entries) for (e in FaceExtra.entries) for (step in listOf(false, true)) {
            val rows = Avatar.rows(Avatar(hair = h, extra = e), step)
            assertEquals(12, rows.size)
            rows.forEach { assertEquals("$h $e: $it", 10, it.length) }
            // No row is a solid black bar across the face.
            rows.take(6).forEach { assertFalse("$h $e: $it", it.contains("kkk")) }
            // Only palette letters and blanks are left.
            assertTrue(rows.joinToString("").none { it in "1234" })
        }
    }
}
