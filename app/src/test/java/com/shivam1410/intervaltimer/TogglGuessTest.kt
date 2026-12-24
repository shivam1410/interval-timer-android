package com.shivam1410.intervaltimer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TogglGuessTest {
    @Test fun aRelatedWordOrASharedOneFindsTheTag() {
        val tags = listOf("Office work", "Sleep", "Art", "Books")
        assertEquals("Sleep", guessTag("NSDR", tags))
        assertEquals("Office work", guessTag("Work", tags))
        assertEquals("Art", guessTag("Sketch", tags))
        assertEquals("Books", guessTag("Read", tags))
    }

    @Test fun caseEndingsAndEmojiDontMatter() {
        assertEquals("🧎 stretching", guessTag("Stretch", listOf("🧎 stretching", "Sleep")))
        assertEquals("EXERCISES", guessTag("Exercise", listOf("EXERCISES")))
        assertEquals("breathe", guessTag("Breathing", listOf("breathe")))
        assertEquals("Sketches", guessTag("Sketch", listOf("Sketches")))
    }

    @Test fun theClosestTagWins() {
        assertEquals("Work", guessTag("Work", listOf("Office work", "Work")))
        assertEquals("Office work", guessTag("Work", listOf("House work", "Office work"))) // "office" settles it
        assertEquals("Walk", guessTag("Walk", listOf("Health", "Walk", "Workout")))
        assertEquals("Sleep", guessTag("NSDR", listOf("Rest", "Sleep"))) // listed first
    }

    @Test fun noFitOrATieIsLeftToYou() {
        assertNull(guessTag("Work", listOf("Deep work", "House work")))
        assertNull(guessTag("NSDR", listOf("Groceries")))
        assertNull(guessTag("Work", listOf("Workout", "Network", "Homework"))) // whole words only
        assertNull(guessTag("10 am", listOf("Sleep")))
        assertNull(guessTag("Work", emptyList()))
    }

    @Test fun aTagThatSaysNotIsNeverAMatch() {
        assertEquals("Sleep", guessTag("NSDR", listOf("Not-Sleep", "Sleep")))
        assertNull(guessTag("NSDR", listOf("Not-Sleep")))
    }

    @Test fun yourOwnChoicesAreNeverChanged() {
        val names = mapOf(TOGGL_WORK to "Work", "nsdr" to "NSDR", "walk" to "Walk", "read" to "Read")
        val chosen = mapOf(TOGGL_WORK to "Client", "nsdr" to "", "walk" to TOGGL_SKIP)
        assertEquals(mapOf("read" to "Reading"), guessTags(names, listOf("Work", "Sleep", "Walk", "Reading"), chosen))
    }

    @Test fun routinesAreOfferedButAmbientSoundsAndDeletedRoutinesAreNot() {
        val live = Routine("m", "☀️", "Morning", listOf("Water"), null, emptyMap(), 1)
        val names = taggable(listOf(live, live.copy(id = "gone", deleted = true)))
        assertEquals("Morning", names[TOGGL_ROUTINE + "m"])
        assertNull(names[TOGGL_ROUTINE + "gone"])
        assertNull(names["rain"])
        assertEquals("Morning routine", guessTags(names, listOf("Morning routine"), emptyMap())[TOGGL_ROUTINE + "m"])
    }
}
