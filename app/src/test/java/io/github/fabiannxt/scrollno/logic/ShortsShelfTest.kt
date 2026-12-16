package io.github.fabiannxt.scrollno.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShortsShelfTest {
    private val screen = Box(0, 0, 1080, 2340)

    @Test
    fun onlyExactHeadingCounts() {
        assertTrue(ShortsShelf.isShortsHeading("Shorts"))
        assertTrue(ShortsShelf.isShortsHeading(" shorts "))
        assertFalse(ShortsShelf.isShortsHeading("Meine Shorts-Sammlung"))
        assertFalse(ShortsShelf.isShortsHeading(null))
    }

    @Test
    fun picksContainerWithTiles() {
        val header = Box(40, 800, 300, 860)
        val ancestors = listOf(
            Box(0, 790, 1080, 870), // nur Zeile der Überschrift
            Box(0, 780, 1080, 1700), // Überschrift + Kacheln
            Box(0, 0, 1080, 2340), // ganze Liste
        )
        assertEquals(Box(0, 780, 1080, 1700), ShortsShelf.shelfArea(header, ancestors, screen))
    }

    @Test
    fun noShelfWhenOnlyFullscreenParents() {
        val header = Box(40, 800, 300, 860)
        assertNull(ShortsShelf.shelfArea(header, listOf(Box(0, 0, 1080, 2340)), screen))
    }
}
