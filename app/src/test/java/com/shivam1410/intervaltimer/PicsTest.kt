package com.shivam1410.intervaltimer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PicsTest {
    @Test fun everythingTheAppShipsHasASimpleIcon() {
        val shipped = ACTIVITIES.map { it.emoji } + DEFAULT_ROUTINES.map { it.emoji } + EVENT_PICTURES + listOf("🎯", "🌿", "⭐", "➕", "🔇")
        shipped.forEach { assertNotNull("no icon for $it", picOf(it)) }
    }

    @Test fun anEmojiWithNoDrawingStaysAnEmoji() {
        assertNull(picOf("🦄"))
        assertEquals(listOf("🦄 Magic" to null), cutAtPics("🦄 Magic"))
    }

    @Test fun aLineIsCutAroundItsEmoji() {
        assertEquals(listOf("Part of " to null, "☀️" to picOf("☀️"), " Morning" to null), cutAtPics("Part of ☀️ Morning"))
        assertEquals(emptyList<Pair<String, Pic?>>(), cutAtPics(""))
    }

    @Test fun aBreakAndACoffeeLookDifferent() {
        assert(picOf("🌿") != picOf("☕"))
    }

    @Test fun routinePickerOffersEachDrawingOnce() {
        val drawn = pickableIcons(simple = true)
        assertEquals(drawn.size, drawn.map { picOf(it)?.icon }.toSet().size)
        assertTrue(drawn.all { picOf(it) != null })
        assertTrue(picOf("🍲")?.icon in drawn.map { picOf(it)?.icon }) // meals are one icon, and it is there
        assertTrue(pickableIcons(simple = false).containsAll(listOf("🍳", "🍛", "🍲"))) // as emoji they differ
        assertTrue(drawn.none { picKey(it) == "🔇" })
    }
}
