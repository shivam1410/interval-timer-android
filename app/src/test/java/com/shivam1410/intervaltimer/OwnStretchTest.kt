package com.shivam1410.intervaltimer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class OwnStretchTest {
    private val roll = OwnStretch("a1", "Neck roll", "Slow | half circles; no force\nbreathe", hold = false, figure = """{"poses":[1,2]}""", clip = "", updatedAt = 5)
    private fun made(s: OwnStretch, level: Level = Level.BEGINNER, id: String = "h1") =
        Habit(id, "", LocalDate.of(2026, 12, 1), planFor(s.toEntry(), level), null, emptySet(), 1, title = "${s.name} · ${level.label}")

    @Test fun survivesStorageWithEveryCharacterItsTextCanHold() {
        val all = listOf(roll, roll.copy(id = "b2", name = "Übung 🤸", hold = true, figure = "", clip = "clip-1.gif", deleted = true))
        assertEquals(all, decodeOwn(encodeOwn(all)))
        assertEquals(emptyList<OwnStretch>(), decodeOwn(null))
    }

    @Test fun aDamagedLineIsDroppedAndTheRestKept() =
        assertEquals(listOf(roll), decodeOwn("junk\n" + encodeOwn(listOf(roll)) + "\nx|y|z|0|a|b|notanumber|0"))

    @Test fun aLaterBuildsExtraFieldIsNotTheEndOfTheStretch() = assertEquals(listOf(roll), decodeOwn(encodeOwn(listOf(roll)) + "|something new"))

    @Test fun newestEditWinsAndADeleteStaysDeleted() {
        val gone = roll.copy(updatedAt = 9, deleted = true)
        assertEquals(listOf(gone), mergeOwn(listOf(roll), listOf(gone)))
        assertEquals(listOf(gone), mergeOwn(listOf(gone), listOf(roll)))
    }

    @Test fun yoursComeFirstInTheCatalogueAndDeletedOnesNotAtAll() {
        val list = catalogue(listOf(roll, roll.copy(id = "b2", deleted = true)))
        assertEquals("own:a1", list.first().id)
        assertEquals(CATALOG.size + 1, list.size)
    }

    @Test fun joiningARoutineGivesItALevelsPlan() {
        assertEquals("2 × 15", label(planFor(roll.toEntry(), Level.INTERMEDIATE).first()))
        assertEquals("1 × 20 s", label(planFor(roll.copy(hold = true).toEntry(), Level.BEGINNER).first()))
        assertTrue(planFor(roll.toEntry(), Level.BEGINNER).all { it.note == roll.how && it.demo == "own:a1" })
    }

    // A stretch without an animation must not borrow one because of its name.
    @Test fun aStretchCalledTibetanDrawsNoShins() {
        val h = made(roll.copy(name = "Tibetan bow", figure = ""))
        assertEquals("own:a1", h.demoOn(1, h.title))
    }

    @Test fun aHabitKnowsItsStretchByIdNotByName() {
        val squats = CATALOG.first { it.id == "squats" }
        val h = made(roll.copy(name = "Squats · deep"))
        assertTrue(h.isFrom(roll.toEntry()))
        assertFalse(h.isFrom(squats))
        assertTrue(h.isCatalogueStretch)
        val builtIn = h.copy(stages = planFor(squats, Level.BEGINNER), title = "Squats · Beginner")
        assertFalse(builtIn.isFrom(roll.copy(name = "Squats").toEntry()))
        assertTrue(builtIn.isFrom(squats))
    }

    @Test fun aNameInUseIsRefusedButKeepingYourOwnIsFine() {
        assertTrue(nameTaken(" squats ", "", listOf(roll)))
        assertTrue(nameTaken("NECK ROLL", "", listOf(roll)))
        assertFalse(nameTaken("Neck roll", roll.id, listOf(roll)))
        assertFalse(nameTaken("Neck roll", "", listOf(roll.copy(deleted = true))))
    }

    @Test fun anEditReachesTheHabitsMadeFromIt() {
        val h = made(roll, Level.ADVANCED)
        val other = h.copy(id = "h2", stages = planFor(CATALOG.first(), Level.BEGINNER), title = "Neck roll · mine")
        val renamed = roll.copy(name = "Neck circles", how = "Slowly")
        val (a, b) = followEdit(listOf(h, other), roll, renamed)
        assertEquals("Neck circles · Advanced", a.title)
        assertTrue(a.stages.all { it.note == "Slowly" })
        assertEquals(h.stages.map { it.sets to it.reps }, a.stages.map { it.sets to it.reps })
        assertEquals(other, b)
        // Reps to a hold: the numbers would mean something else, so the level's own plan replaces them.
        assertEquals("3 × 45 s", label(followEdit(listOf(h), roll, roll.copy(hold = true)).single().stages.first()))
    }

    @Test fun anEditLeavesHabitsItDoesNotTouchAsTheyWere() {
        val h = made(roll)
        assertEquals(listOf(h), followEdit(listOf(h), roll, roll.copy(figure = "")))
        // Taken out of its routine: touching it here would make it newer than the ending on another phone.
        val ended = h.copy(ended = true)
        assertEquals(listOf(ended), followEdit(listOf(ended), roll, roll.copy(name = "Neck circles")))
    }

    @Test fun deletingNamesTheRoutinesItIsIn() {
        val h = made(roll)
        val r = Routine("r", "⭐", "Morning", listOf(habitStep("h1"), "Keys"), null, emptyMap(), 1)
        assertEquals(listOf(r), routinesWith(roll.id, listOf(r, r.copy(id = "q", steps = listOf("Keys")), r.copy(id = "z", deleted = true)), listOf(h)))
    }

    @Test fun itsClipIsKeptOnDriveWhileTheStretchIs() {
        val withClip = roll.copy(clip = "clip-1.gif")
        assertEquals(setOf("clip-1.gif"), clipsWanted(emptyList(), emptyList(), listOf(withClip)))
        assertEquals(emptySet<String>(), clipsWanted(emptyList(), emptyList(), listOf(withClip.copy(deleted = true))))
    }

    @Test fun ownIdReadsOnlyItsOwnDemos() {
        assertEquals("a1", ownIdOf("own:a1"))
        assertNull(ownIdOf("squat"))
    }
}
