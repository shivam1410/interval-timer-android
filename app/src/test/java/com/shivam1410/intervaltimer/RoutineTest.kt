package com.shivam1410.intervaltimer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RoutineTest {
    private val today = LocalDate.of(2026, 11, 12)
    private fun r(id: String = "m", at: Long = 1, done: Map<LocalDate, Int> = emptyMap()) =
        Routine(id, "☀️", "Morning", listOf("Meds", "Water"), remindMin = 450, done = done, updatedAt = at)

    @Test fun defaultsAreMorningLeavingEvening() {
        assertEquals(listOf("Morning", "Leaving the house", "Evening"), DEFAULT_ROUTINES.map { it.name })
        assertEquals(listOf("Take meds", "Drink a glass of water", "Brush teeth", "Eat breakfast"), DEFAULT_ROUTINES[0].steps)
        assertEquals(listOf("Keys", "Wallet", "Phone", "Earbuds", "Water bottle"), DEFAULT_ROUTINES[1].steps)
        assertTrue(DEFAULT_ROUTINES.all { it.updatedAt == 0L }) // any edit of yours wins over the shipped defaults
    }

    // A routine is judged against its own age, like a habit — and says nothing until it has three finishes.
    @Test fun aRoutineIsJudgedAgainstItsOwnAgeAndStaysQuietUntilThree() {
        fun on(vararg n: Int) = n.associate { today.minusDays(it.toLong()) to 480 }
        // Never done: nothing to measure, and nothing printed.
        assertEquals(Density(0, 0), routineDensity(r(), today))
        assertFalse(routineDensity(r(), today).worthShowing)
        // Three days old, done on three of them.
        assertEquals(Density(3, 3), routineDensity(r(done = on(0, 1, 2)), today))
        assertTrue(routineDensity(r(done = on(0, 1, 2)).let { it }, today).worthShowing)
        // A gap counts against it, but only inside its own age.
        assertEquals(Density(3, 4), routineDensity(r(done = on(0, 2, 3)), today))
        // Older than the window: a fortnight, not its whole life.
        assertEquals(Density(2, 14), routineDensity(r(done = on(0, 1, 40)), today))
    }

    @Test fun doneTodayIsTheMinuteItWasFinished() {
        assertNull(doneToday(r(), today))
        assertEquals(8 * 60 + 14, doneToday(r(done = mapOf(today to 494)), today))
        assertNull(doneToday(r(done = mapOf(today.minusDays(1) to 494)), today))
        assertEquals("8:14", fmtMinute(494))
        assertEquals("22:05", fmtMinute(22 * 60 + 5))
    }

    @Test fun aRoutineOpensAtTheFirstStepStillToDo() {
        val stages = sameEveryDay(30, 1, 10)
        fun h(id: String, done: Set<LocalDate> = emptySet(), ended: Boolean = false) =
            Habit(id, "", today.minusDays(2), stages, null, done, 1, ended, title = id)
        val steps = listOf(habitStep("a"), habitStep("b"), "Water", habitStep("c"))
        val routine = r().copy(steps = steps)
        val habits = listOf(h("a", done = setOf(today)), h("b"), h("c"))
        assertEquals(1, firstUndoneStep(routine, habits, today)) // a is done today, b isn't
        assertEquals(2, firstUndoneStep(routine, listOf(h("a", setOf(today)), h("b", setOf(today)), h("c")), today))
        assertEquals(0, firstUndoneStep(routine, habits, today.plusDays(1))) // a new day starts at the top again
        // A habit that's gone or ended is behind you too; a text step is never tracked, so it's always to do.
        assertEquals(2, firstUndoneStep(routine, listOf(h("a", setOf(today)), h("b", ended = true)), today))
        assertEquals(2, firstUndoneStep(r().copy(steps = listOf(habitStep("a"), habitStep("b"))), listOf(h("a", setOf(today)), h("b", setOf(today))), today))
    }

    @Test fun addingAStretchAfterTheRoutineIsFinishedMakesItToDoAgain() {
        val stages = sameEveryDay(30, 1, 10)
        fun h(id: String, done: Set<LocalDate> = emptySet(), ended: Boolean = false) =
            Habit(id, "", today.minusDays(2), stages, null, done, 1, ended, title = id)
        val finished = r(done = mapOf(today to 540)).copy(steps = listOf(habitStep("a"), "Water"))
        val allDone = listOf(h("a", done = setOf(today)))
        assertEquals(540, routineDoneToday(finished, allDone, today)) // every stretch done: the routine is done
        // A stretch added at 11:00 to a routine finished at 9:00 is still to do, so the routine is too.
        val withNew = finished.copy(steps = finished.steps + habitStep("b"))
        assertNull(routineDoneToday(withNew, allDone + h("b"), today))
        assertEquals(540, routineDoneToday(withNew, allDone + h("b", done = setOf(today)), today)) // then done
        // A habit that ended or was deleted can't be done, so it never holds the routine open.
        assertEquals(540, routineDoneToday(withNew, allDone + h("b", ended = true), today))
        assertEquals(540, routineDoneToday(withNew, allDone, today))
        assertNull(routineDoneToday(finished.copy(done = emptyMap()), allDone, today)) // never finished today
    }

    @Test fun encodeRoundTripKeepsAwkwardText() {
        val odd = Routine("x", "🚪", "Out | door; now", listOf("Keys, wallet", "Phone|charger", "Water; bottle"), null, mapOf(today to 600), 7, deleted = true)
        val all = listOf(odd, r())
        assertEquals(all, decodeRoutines(encodeRoutines(all)))
        assertEquals(emptyList<Routine>(), decodeRoutines(null))
    }

    @Test fun aRoutineCanCarryHowLongItShouldTake() {
        val timed = r().copy(minutes = 15)
        assertEquals(listOf(timed), decodeRoutines(encodeRoutines(listOf(timed)))) // the length survives a round trip
        assertNull(r().minutes) // no timer unless you ask for one
        // Routines stored before lengths existed have 8 fields and read back with no timer.
        val old = encodeRoutines(listOf(r())).substringBeforeLast("|")
        assertEquals(8, old.split("|").size)
        assertEquals(listOf(r()), decodeRoutines(old))
    }

    @Test fun aTimedRoutineIsAnActivityOfItsOwnLength() {
        val a = r().copy(minutes = 20).toActivity()
        assertEquals("routine:m", a.id)
        assertEquals("Morning", a.name)
        assertEquals(20, a.quickMin)
        assertEquals(15, r().toActivity().quickMin) // no length set: a quick timer of 15 min
    }

    @Test fun remindersAtTheirTimeUnlessDoneOrDeleted() {
        val utc = java.util.TimeZone.getTimeZone("UTC")
        val morning = r("m").copy(remindMin = 7 * 60 + 30)
        val evening = r("e").copy(remindMin = 22 * 60)
        val gone = r("g").copy(remindMin = 9 * 60, deleted = true)
        val noTime = r("n").copy(remindMin = null)
        val all = listOf(morning, evening, gone, noTime)
        val eightAm = java.time.Instant.parse("2026-11-12T08:00:00Z").toEpochMilli()
        val tenPm = java.time.Instant.parse("2026-11-12T22:00:00Z").toEpochMilli()
        assertEquals(tenPm, nextRoutineAt(all, eightAm, utc)) // 07:30 passed, 09:00 is deleted
        assertEquals(listOf("e"), routineDue(all, tenPm, utc).map { it.id })
        val doneTonight = evening.copy(done = mapOf(today to 21 * 60))
        assertEquals(emptyList<Routine>(), routineDue(listOf(doneTonight), tenPm, utc)) // already did it: no nagging
        assertNull(nextRoutineAt(listOf(gone, noTime), eightAm, utc))
    }

    @Test fun typedTextIsCutWithoutSplittingAnEmoji() {
        assertEquals("ii🌙", "ii🌙x".clip(3)) // 3 characters as you see them, the moon kept whole
        assertEquals("ab", "ab".clip(4))
        assertEquals("🌙🌙", "🌙🌙🌙".clip(2))
    }

    @Test fun mergeKeepsNewestEditAndEveryFinish() {
        val mine = r(at = 5, done = mapOf(today to 494))
        val theirs = r(at = 9, done = mapOf(today.minusDays(1) to 500)).copy(name = "Mornings")
        val m = mergeRoutines(listOf(mine), listOf(theirs)).single()
        assertEquals("Mornings", m.name)
        assertEquals(mapOf(today to 494, today.minusDays(1) to 500), m.done)
    }

    @Test fun aStepCanBeOneOfYourHabits() {
        val r = r().copy(steps = listOf(habitStep("h1"), "Drink water"))
        assertEquals(listOf(HabitStep("h1"), TextStep("Drink water")), routineSteps(r))
        val gone = r("g").copy(steps = listOf(habitStep("h2")), deleted = true)
        assertEquals(setOf("h1"), habitsInRoutines(listOf(r, gone)))
    }

    @Test fun anUndoneRoutineNudgesThirtyMinutesLater() {
        val utc = java.util.TimeZone.getTimeZone("UTC")
        val ten = r("t").copy(remindMin = 10 * 60)
        val at10 = java.time.Instant.parse("2026-11-12T10:00:00Z").toEpochMilli()
        val at1030 = java.time.Instant.parse("2026-11-12T10:30:00Z").toEpochMilli()
        assertEquals(listOf("t"), routineDue(listOf(ten), at10, utc).map { it.id })
        assertEquals(emptyList<Routine>(), routineNudgeDue(listOf(ten), at10, utc))
        assertEquals(at1030, nextRoutineAt(listOf(ten), at10, utc)) // after the 10:00 alarm, the nudge is next
        assertEquals(listOf("t"), routineNudgeDue(listOf(ten), at1030, utc).map { it.id })
        val done = ten.copy(done = mapOf(today to 10 * 60 + 12))
        assertEquals(emptyList<Routine>(), routineNudgeDue(listOf(done), at1030, utc)) // finished: no nudge
        assertEquals(java.time.Instant.parse("2026-11-13T10:00:00Z").toEpochMilli(), nextRoutineAt(listOf(done), at10, utc))
    }

    @Test fun settingsGroupsRoutinesAndHabitsByTime() {
        fun h(id: String, remind: Int?, ended: Boolean = false) = Habit(id, "", today, TIB_RAISES, remind, emptySet(), 1, ended = ended, title = id)
        val ten = r("ten").copy(remindMin = 600, steps = listOf(habitStep("calf"), "Water"))
        val eve = r("eve").copy(remindMin = 1080)
        val loose = r("loose").copy(remindMin = null)
        val habits = listOf(h("calf", 600), h("tib", 780), h("free", null), h("old", 600, ended = true))
        val slots = daySlots(habits, listOf(eve, ten, loose, r("gone").copy(deleted = true)))
        assertEquals(listOf(600, 780, 1080, null), slots.map { it.min }) // by time, Anytime last
        assertEquals(listOf("ten"), slots[0].routines.map { it.id })
        assertEquals(emptyList<String>(), slots[0].habits.map { it.id }) // calf lives inside the 10:00 routine
        assertEquals(listOf("tib"), slots[1].habits.map { it.id })
        assertEquals(listOf("loose") to listOf("free"), slots[3].routines.map { it.id } to slots[3].habits.map { it.id })
    }

    @Test fun aRoutineRecordCountsTheLastThirtyDays() {
        val days = listOf(0, 1, 2, 4, 40).associate { today.minusDays(it.toLong()) to 600 }
        assertEquals(4, doneInLast(r(done = days), today, 30)) // day 40 is outside
    }

    @Test fun aTimerStepIsAnActivityAndIsAlwaysStillToDo() {
        assertEquals(ActivityStep("walk"), stepOf(actStep("walk")))
        assertEquals(ActivityStep("lib:abc"), stepOf(actStep("lib:abc"))) // a library item keeps its own "lib:" id
        assertEquals(TextStep("Water"), stepOf("Water"))
        assertEquals(HabitStep("calf"), stepOf(habitStep("calf")))
        // A timer step records nothing of its own, so the routine opens on it however often it was run.
        val routine = r().copy(steps = listOf(habitStep("a"), actStep("walk"), "Water"))
        val stages = sameEveryDay(30, 1, 10)
        val habits = listOf(Habit("a", "", today.minusDays(2), stages, null, setOf(today), 1, false, title = "a"))
        assertEquals(1, firstUndoneStep(routine, habits, today))
        // It is not a stretch, so it never holds a finished routine open either.
        assertEquals(540, routineDoneToday(routine.copy(done = mapOf(today to 540)), habits, today))
    }

    @Test fun theSummaryLineCountsAndPluralisesHonestly() {
        val plain = Routine("r", "☀️", "Morning", listOf("a", "b", "c"), null, emptyMap(), 0)
        assertEquals("3 steps", routineSummary(plain, null))
        assertEquals("3 steps · about 15 min", routineSummary(plain, 15))
        assertEquals("1 step", routineSummary(plain.copy(steps = listOf("a")), null))
        // One stretch is a stretch, not "1 stretches" — the line this app shipped for a while.
        assertEquals("2 steps · 1 stretch", routineSummary(plain.copy(steps = listOf("a", habitStep("h1"))), null))
        assertEquals("2 steps · 2 stretches", routineSummary(plain.copy(steps = listOf(habitStep("h1"), habitStep("h2"))), null))
    }

    // How long a routine's steps actually take, learnt from running it.

    @Test fun aStepsTypicalTimeFollowsYouWithoutChasingOneOddRun() {
        // Nothing known yet: the first honest measurement is the measurement.
        assertEquals(60_000L, blendStep(null, 60_000L))
        // A later run moves it, but the past still counts double.
        assertEquals(50_000L, blendStep(60_000L, 30_000L))
        // One run you walked away from does not become the new normal.
        assertEquals(60_000L, blendStep(60_000L, 45 * 60_000L))
        // Nor does a step you skipped through in half a second.
        assertEquals(60_000L, blendStep(60_000L, 500L))
        // Rubbish with nothing to fall back on stays unknown.
        assertNull(blendStep(null, 500L))
    }

    @Test fun whatIsLeftIsOnlyWorthSayingWhenEveryStepIsKnown() {
        val typical = mapOf("Take meds" to 30_000L, "act:walk" to 900_000L)
        assertEquals(930_000L, stepsLeftMs(listOf("Take meds", "act:walk"), typical))
        // One step never timed and there is no honest total to print.
        assertNull(stepsLeftMs(listOf("Take meds", "Brush teeth"), typical))
        // Nothing left to do is not "about 0 minutes".
        assertNull(stepsLeftMs(emptyList(), typical))
    }

    // A timer step can carry a length of its own. The suffix is only written when it differs from the
    // activity's, so every step an older build already wrote still reads back exactly as it did.
    @Test fun aTimerStepRemembersHowLongYouAskedFor() {
        assertEquals("act:walk", actStep("walk"))
        assertEquals("act:walk", actStep("walk", activity("walk").quickMin)) // the usual length adds nothing
        assertEquals("act:walk|25", actStep("walk", 25))
        assertEquals(ActivityStep("walk", null), stepOf("act:walk"))
        assertEquals(ActivityStep("walk", 25), stepOf("act:walk|25"))
        // A library item's id has a colon of its own; the length still comes off cleanly.
        assertEquals(ActivityStep("lib:abc123", 40), stepOf("act:lib:abc123|40"))
        assertEquals(ActivityStep("lib:abc123", null), stepOf("act:lib:abc123"))
        // Rubbish in the suffix is no length, not a crash.
        assertEquals(ActivityStep("walk", null), stepOf("act:walk|"))
        assertEquals(ActivityStep("walk", null), stepOf("act:walk|soon"))
    }

    // A routine of one timer is that timer, so its length is the step's — not the routine's own clock,
    // which Home was reading while the routine's own page read the step.
    @Test fun aRoutineOfOneTimerIsAsLongAsItsStep() {
        val walk = Routine("w", "\u2B50", "Walk", listOf(actStep("walk")), null, emptyMap(), 0, minutes = 10)
        assertEquals(activity("walk").quickMin, routineMinutes(walk))
        assertEquals(25, routineMinutes(walk.copy(steps = listOf(actStep("walk", 25)))))
        // More than one step, and the routine's own timer is the thing that covers them all.
        assertEquals(10, routineMinutes(walk.copy(steps = listOf(actStep("walk"), "Stretch"))))
        assertEquals(null, routineMinutes(walk.copy(steps = listOf("Keys", "Wallet"), minutes = null)))
    }

    // The bug: a routine of stretches whose 30 days were up ran through all of them in under a second.
    private fun stretch(id: String, from: LocalDate, done: Set<LocalDate> = emptySet(), title: String = "Squats · Beginner") =
        Habit(id, "", from, planFor(CATALOG.first { it.id == "squats" }, Level.BEGINNER), null, done, 1, title = title)

    @Test fun aStretchInARoutineNeverRunsOut() {
        val old = stretch("a", today.minusDays(40))
        assertNull(old.stageOn(old.dayOf(today))) // its own thirty days are over
        assertEquals("4 × 10", old.stageOn(old.planDay(today))?.let(::label)) // the last week's dose carries on
        val routine = r().copy(steps = listOf(habitStep("a"), habitStep("b")))
        val habits = listOf(old, stretch("b", today.minusDays(40)))
        assertEquals(0, firstUndoneStep(routine, habits, today))
        assertEquals(2, stepsLeftToday(routine, habits, today))
    }

    @Test fun aRoutineWhoseStretchesAreAllGoneIsNotFinished() {
        val routine = r().copy(steps = listOf(habitStep("a"), habitStep("b")))
        assertEquals(0, firstUndoneStep(routine, emptyList(), today))
    }

    @Test fun aRoutineHasALengthCountedFromItsStart() {
        val week = r().copy(days = 7, start = today.minusDays(6))
        assertEquals(7, routineDay(week, today))
        assertFalse(routineOver(week, today)) // the last day is still a day
        assertTrue(routineOver(week, today.plusDays(1)))
        assertNull(routineDay(r(), today)) // no length: no count, and it never ends
        assertFalse(routineOver(r(), today.plusDays(999)))
    }

    @Test fun pickingALengthStartsTheCountAndChangingItKeepsIt() {
        val fresh = withLength(r(), 30, today)
        assertEquals(30 to today, fresh.days to fresh.start)
        val longer = withLength(fresh, 45, today.plusDays(10))
        assertEquals(45 to today, longer.days to longer.start)
        val open = withLength(longer, null, today.plusDays(10))
        assertEquals(null to null, open.days to open.start)
    }

    @Test fun theLengthSurvivesStorageAndOlderBuildsStillReadTheLine() {
        val timed = r().copy(days = 21, start = today, minutes = 15)
        val gone = timed.copy(id = "g", deleted = true)
        val line = encodeRoutines(listOf(timed))
        assertEquals(listOf(timed), decodeRoutines(line))
        // Older builds accept exactly 9 fields and read the eighth as deleted only when it is "1".
        assertEquals(9, line.split("|").size)
        assertFalse(line.split("|")[7] == "1")
        assertEquals("1", encodeRoutines(listOf(gone)).split("|")[7])
        assertTrue(decodeRoutines(encodeRoutines(listOf(gone))).single().deleted)
    }

    @Test fun aRoutinePastItsLengthStopsReminding() {
        val utc = java.util.TimeZone.getTimeZone("UTC")
        val at = java.time.Instant.parse("2026-11-12T07:30:00Z").toEpochMilli()
        val nudge = at + NUDGE_MIN * 60_000L
        val last = r().copy(days = 7, start = today.minusDays(6))
        assertEquals(1, routineDue(listOf(last), at, utc).size)
        assertEquals(nudge, nextRoutineAt(listOf(last), at, utc))
        assertNull(nextRoutineAt(listOf(last), nudge, utc)) // tomorrow is past the end
        val over = last.copy(start = today.minusDays(7))
        assertEquals(emptyList<Routine>(), routineDue(listOf(over), at, utc))
        assertEquals(emptyList<Routine>(), routineNudgeDue(listOf(over), nudge, utc))
    }

    @Test fun aCatalogueStretchThatLeavesItsRoutineEnds() {
        val habits = listOf(stretch("a", today), stretch("b", today), stretch("own", today, title = "Squats"))
        val before = listOf(habitStep("a"), habitStep("b"), habitStep("own"), "Water")
        assertEquals(setOf("b"), stretchesLeftOut(before, listOf(habitStep("a"), "Water"), habits)) // your own "Squats" lives on
        assertEquals(emptySet<String>(), stretchesLeftOut(before, before, habits))
    }

    // Dragging a step by its handle: it lands where its middle passes the middle of a neighbour.
    @Test fun aDraggedStepLandsWhereItIsDropped() {
        val h = listOf(60, 60, 80, 60)
        assertEquals(1, dropIndex(h, 1, 0f))
        assertEquals(1, dropIndex(h, 1, 39f)) // not yet past the middle of the 80 below
        assertEquals(2, dropIndex(h, 1, 41f))
        assertEquals(3, dropIndex(h, 1, 111f)) // past all of the 80 and half the 60 after it
        assertEquals(3, dropIndex(h, 1, 9_999f)) // off the end is the end
        assertEquals(0, dropIndex(h, 1, -31f))
        assertEquals(0, dropIndex(h, 3, -9_999f))
        assertEquals(listOf("b", "c", "a"), listOf("a", "b", "c").moved(0, 2))
        assertEquals(listOf("c", "a", "b"), listOf("a", "b", "c").moved(2, 0))
    }
}
