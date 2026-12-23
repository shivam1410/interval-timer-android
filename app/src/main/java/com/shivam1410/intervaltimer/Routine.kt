package com.shivam1410.intervaltimer

import java.net.URLDecoder
import java.net.URLEncoder
import java.time.LocalDate

// Routines: a named list of short steps done one at a time (Morning, Leaving the house, Evening…).
// Pure logic, unit-tested in RoutineTest; stored by Routines (RoutineStore.kt).

/** [done] maps each day it was finished to the minute of day (so "did I already?" has an answer). */
data class Routine(
    val id: String,
    val emoji: String,
    val name: String,
    val steps: List<String>,
    val remindMin: Int?, // daily reminder, minutes after midnight; null = none
    val done: Map<LocalDate, Int>,
    val updatedAt: Long,
    val deleted: Boolean = false,
    val minutes: Int? = null, // how long it should take; null = no timer, just the steps
    val days: Int? = null, // how many days to keep it up, counted from [start]; null = no end
    val start: LocalDate? = null, // day 1 of [days]; null exactly when that is
) {
    /**
     * A timed routine runs on the quick-timer engine, so it is an activity like NSDR or a library item
     * ("routine:<id>", registered by [Routines]). An untimed one still has a length here, for when you
     * pick a timer on the start card without saving it to the routine.
     */
    fun toActivity() = Activity(
        id = "routine:$id", emoji = emoji, name = name, group = "Routine",
        hint = "${steps.size} steps", quickMin = minutes ?: DEFAULT_ROUTINE_MIN,
    )
}

/** This list with the item at [from] moved to [to], the rest closing up behind it. */
fun <T> List<T>.moved(from: Int, to: Int): List<T> = toMutableList().apply { add(to, removeAt(from)) }

/** Where row [from], dragged [dy] px, would land among rows of [heights]: it takes a place once past that row's middle. */
fun dropIndex(heights: List<Int>, from: Int, dy: Float): Int {
    var to = from
    var edge = 0f // how far the dragged row travels to clear the rows passed so far
    while (dy > 0 && to < heights.lastIndex && dy > edge + heights[to + 1] / 2f) edge += heights[++to]
    while (dy < 0 && to > 0 && -dy > edge + heights[to - 1] / 2f) edge += heights[--to]
    return to
}

/** The lengths the form offers; anything else is Custom. */
val ROUTINE_LENGTHS = listOf(7, 21, 30)
const val DEFAULT_ROUTINE_DAYS = 30

/** Which day of its length [today] is (1 = the first; past the end it keeps counting), or null with no length. */
fun routineDay(r: Routine, today: LocalDate): Int? =
    if (r.days == null || r.start == null) null else java.time.temporal.ChronoUnit.DAYS.between(r.start, today).toInt() + 1

/** Past its last day: no reminders, and its page asks what next. */
fun routineOver(r: Routine, today: LocalDate): Boolean = r.days != null && (routineDay(r, today) ?: 0) > r.days

/** [r] with a length of [days]. A first length counts from [today]; changing one keeps the days already behind you. */
fun withLength(r: Routine, days: Int?, today: LocalDate): Routine =
    r.copy(days = days, start = if (days == null) null else r.start ?: today)

/**
 * Catalogue stretches that were steps [before] and aren't [after]: they only live in a routine, so leaving it
 * ends them. A habit you made yourself has a life of its own and is left alone.
 */
fun stretchesLeftOut(before: List<String>, after: List<String>, habits: List<Habit>): Set<String> {
    val left = (before - after.toSet()).map(::stepOf).filterIsInstance<HabitStep>().map { it.habitId }.toSet()
    return habits.filter { h -> h.id in left && !h.ended && h.isCatalogueStretch }.map { it.id }.toSet()
}

/** The length a routine's timer offers when none was picked. */
const val DEFAULT_ROUTINE_MIN = 15

/** Shipped with the app; fixed ids so both phones' copies merge, updatedAt 0 so any edit of yours wins. */
val DEFAULT_ROUTINES = listOf(
    Routine("morning", "☀️", "Morning", listOf("Take meds", "Drink a glass of water", "Brush teeth", "Eat breakfast"), null, emptyMap(), 0),
    Routine("leaving", "🚪", "Leaving the house", listOf("Keys", "Wallet", "Phone", "Earbuds", "Water bottle"), null, emptyMap(), 0),
    Routine("evening", "🌙", "Evening", listOf("Charge phone", "Clothes out for tomorrow", "Lights off", "Phone away from bed"), null, emptyMap(), 0),
)

/**
 * A routine step: plain text you tick, one of your habits ([habitStep] strings) done with its count-along,
 * or a timer ([actStep]) — a quick timer or one of your library items, run where the step is.
 */
sealed interface RoutineStep
data class TextStep(val text: String) : RoutineStep
data class HabitStep(val habitId: String) : RoutineStep
/** [minutes]: the length picked when the step was added; null means the activity's own default. */
data class ActivityStep(val activityId: String, val minutes: Int? = null) : RoutineStep

private const val HABIT_PREFIX = "habit:"
private const val ACT_PREFIX = "act:"

/** The stored step string for habit [id]; steps stay plain strings so storage and Drive sync don't change. */
fun habitStep(id: String) = HABIT_PREFIX + id

/**
 * The stored step string for activity [id] ("walk", "lib:<id>"): the same plain-string trick as
 * [habitStep]. A length the activity doesn't have by itself goes after a "|", which an activity id
 * never contains; the suffix is only written when it differs, so steps older builds already have
 * stay exactly as they were.
 */
fun actStep(id: String, minutes: Int? = null) =
    ACT_PREFIX + id + (minutes?.takeIf { it != activity(id).quickMin }?.let { "|$it" } ?: "")

/** The activity a timer step runs ("walk", "lib:<id>"), or null when it is gone (a library item you deleted). */
fun stepActivity(id: String): Activity? = activity(id).takeIf { it.id == (RENAMED[id] ?: id) }

fun stepOf(s: String): RoutineStep = when {
    s.startsWith(HABIT_PREFIX) -> HabitStep(s.removePrefix(HABIT_PREFIX))
    s.startsWith(ACT_PREFIX) -> s.removePrefix(ACT_PREFIX)
        .let { ActivityStep(it.substringBefore('|'), it.substringAfter('|', "").toIntOrNull()) }
    else -> TextStep(s)
}

fun routineSteps(r: Routine): List<RoutineStep> = r.steps.map(::stepOf)

/**
 * Where to open [r] today: the first step you still have to do. Habit steps already done today (and ones
 * whose habit is gone or ended) are behind you; a text or timer step is never tracked, so it always counts as to do.
 * Everything done gives [Routine.steps].size: the finished screen. That takes something done today: steps that
 * are all gone are nothing done, not everything.
 */
fun firstUndoneStep(r: Routine, habits: List<Habit>, today: LocalDate): Int {
    val steps = routineSteps(r)
    val i = steps.indexOfFirst { st ->
        when (st) {
            // A text or timer step keeps no record of its own, so it is always still to do.
            is TextStep, is ActivityStep -> true
            is HabitStep -> stillToDo(st, habits, today)
        }
    }
    if (i >= 0) return i
    val anyDone = steps.any { st -> st is HabitStep && habits.any { it.id == st.habitId && today in it.done } }
    return if (anyDone) steps.size else 0
}

/** A stretch that exists and isn't done [today]. Its plan running out is no reason to skip it ([Habit.planDay]). */
private fun stillToDo(st: HabitStep, habits: List<Habit>, today: LocalDate): Boolean =
    habits.any { it.id == st.habitId && !it.ended && today !in it.done && it.stageOn(it.planDay(today)) != null }

/**
 * How long a routine takes on a timer. A routine whose only step is a timer *is* that timer, so its
 * length is the step's — the routine's own timer would be a second clock over the top of the first.
 */
fun routineMinutes(r: Routine): Int? =
    (routineSteps(r).singleOrNull() as? ActivityStep)
        ?.let { it.minutes ?: stepActivity(it.activityId)?.quickMin }
        ?: r.minutes

/** The line under a routine's name: "5 steps · 1 stretch · about 15 min". [minutes] null = no timer. */
fun routineSummary(r: Routine, minutes: Int?): String {
    val stretches = routineSteps(r).count { it is HabitStep }
    return "${r.steps.size} ${if (r.steps.size == 1) "step" else "steps"}" +
        (if (stretches > 0) " · $stretches ${if (stretches == 1) "stretch" else "stretches"}" else "") +
        (minutes?.let { " · about $it min" } ?: "")
}

/** Habits that live in a routine (not deleted): Home's deck leaves them out. */
fun habitsInRoutines(rs: List<Routine>): Set<String> =
    rs.filterNot { it.deleted }.flatMap(::routineSteps).filterIsInstance<HabitStep>().map { it.habitId }.toSet()

/** A routine not done by this many minutes after its reminder gets one more nudge. */
const val NUDGE_MIN = 30

/** The minute [r] was finished on [today], or null. */
fun doneToday(r: Routine, today: LocalDate): Int? = r.done[today]

/** Longer than this and you were not doing the step, you were somewhere else. */
const val STEP_MAX_MS = 30 * 60_000L

/**
 * A step's typical time with [sample] folded in: the past counts double, so the figure follows how long
 * you actually take without one interrupted run becoming the new normal. A sample under a second (tapped
 * straight through) or over [STEP_MAX_MS] (you walked away) was not a measurement and changes nothing.
 *
 * Steps are keyed by what they are — "Take meds", "habit:<id>", "act:walk" — not by where they sit, so
 * reordering a routine keeps what it learnt, and a step shared by two routines is timed once.
 */
fun blendStep(old: Long?, sample: Long): Long? = when {
    sample < 1_000L || sample > STEP_MAX_MS -> old
    old == null -> sample
    else -> (old * 2 + sample) / 3
}

/**
 * How long the steps in [remaining] usually take together — or null unless every one of them has been
 * timed, because a total missing a step is not an estimate, it is an underestimate presented as one.
 */
fun stepsLeftMs(remaining: List<String>, typical: Map<String, Long>): Long? {
    if (remaining.isEmpty()) return null
    var total = 0L
    for (step in remaining) total += typical[step] ?: return null
    return total
}

/**
 * How often [r] has been done lately, on the same forgiving terms as a habit's: the window is the routine's
 * own age — from the first time it was ever done — capped at [window] days. A routine you have never done
 * measures nothing, and [Density.worthShowing] keeps anything under three finishes off the screen entirely.
 */
fun routineDensity(r: Routine, today: LocalDate, window: Int = 14): Density {
    val first = r.done.keys.minOrNull() ?: return Density(0, 0)
    val of = (java.time.temporal.ChronoUnit.DAYS.between(first, today).toInt() + 1).coerceIn(0, window)
    if (of <= 0) return Density(0, 0)
    val from = today.minusDays((of - 1).toLong())
    return Density(r.done.keys.count { !it.isBefore(from) && !it.isAfter(today) }, of)
}

/**
 * The minute [r] was finished on [today], but only while nothing in it is still to do: a stretch added
 * after you finished (today's new one, say) puts the routine back on your list. The habit steps are what
 * count, because a text step keeps no record; a habit that ended or was deleted can't be done, so it is
 * never what holds the routine open.
 */
fun routineDoneToday(r: Routine, habits: List<Habit>, today: LocalDate): Int? =
    doneToday(r, today)?.takeIf { stepsLeftToday(r, habits, today) == 0 }

/** Habit steps of [r] you could still do [today]. */
fun stepsLeftToday(r: Routine, habits: List<Habit>, today: LocalDate): Int =
    routineSteps(r).filterIsInstance<HabitStep>().count { stillToDo(it, habits, today) }

/** 494 -> "8:14". */
fun fmtMinute(m: Int) = "%d:%02d".format(m / 60, m % 60)

private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
private fun dec(s: String) = URLDecoder.decode(s, "UTF-8")

/**
 * One routine per line, "|"-separated; steps ";"-separated and every text URL-encoded, so no separator leaks.
 * The length rides on the deleted flag ("0;30;2026-12-23") instead of taking a tenth field: older builds drop a
 * line whose field count they don't know, but read this one as "not 1", so they keep the routine.
 */
fun encodeRoutines(all: List<Routine>): String = all.joinToString("\n") { r ->
    listOf(
        r.id, enc(r.emoji), enc(r.name), r.steps.joinToString(";", transform = ::enc), r.remindMin ?: -1,
        r.done.entries.sortedBy { it.key }.joinToString(",") { "${it.key}=${it.value}" }, r.updatedAt,
        when { r.deleted -> "1"; r.days != null && r.start != null -> "0;${r.days};${r.start}"; else -> "0" },
        r.minutes ?: -1,
    ).joinToString("|")
}

fun decodeRoutines(text: String?): List<Routine> =
    text.orEmpty().lines().mapNotNull { line ->
        val p = line.split("|")
        if (p.size != 8 && p.size != 9) return@mapNotNull null // 8 = written before routines could be timed
        val flag = p[7].split(";")
        runCatching {
            Routine(
                p[0], dec(p[1]), dec(p[2]), p[3].split(";").filter { it.isNotEmpty() }.map(::dec), p[4].toInt().takeIf { it >= 0 },
                p[5].split(",").filter { it.isNotEmpty() }.associate { e -> e.split("=").let { LocalDate.parse(it[0]) to it[1].toInt() } },
                p[6].toLong(), flag[0] == "1", p.getOrNull(8)?.toInt()?.takeIf { it > 0 },
                flag.getOrNull(1)?.toInt(), flag.getOrNull(2)?.let(LocalDate::parse),
            )
        }.getOrNull()
    }

/** Newest edit of each routine wins; a finish from either phone is kept (the earlier time if both). */
fun mergeRoutines(a: List<Routine>, b: List<Routine>): List<Routine> =
    (a + b).groupBy { it.id }.values.map { same ->
        val done = same.flatMap { it.done.entries }.groupBy({ it.key }, { it.value }).mapValues { (_, v) -> v.min() }
        same.maxBy { it.updatedAt }.copy(done = done)
    }

/** When the routine alarm should next go off: the soonest reminder among routines, or null. */
fun nextRoutineAt(rs: List<Routine>, now: Long, zone: java.util.TimeZone = java.util.TimeZone.getDefault()): Long? =
    rs.filter { !it.deleted }.flatMap { r ->
        val m = r.remindMin ?: return@flatMap emptyList()
        val nudge = nextDaily(now, nudgeMin(m), zone).takeIf { dayOf(it, zone) !in r.done }
        listOfNotNull(nextDaily(now, m, zone), nudge).filterNot { routineOver(r, dayOf(it, zone)) }
    }.minOrNull()

// ponytail: a reminder after 23:30 nudges just after midnight and checks that new day's "done"; fine for one user.
private fun nudgeMin(m: Int) = (m + NUDGE_MIN) % (24 * 60)

private fun dayOf(at: Long, zone: java.util.TimeZone) = java.time.Instant.ofEpochMilli(at).atZone(zone.toZoneId()).toLocalDate()

/** Routines whose nudge ([NUDGE_MIN] after the reminder) is for exactly [at] and that aren't done that day. */
fun routineNudgeDue(rs: List<Routine>, at: Long, zone: java.util.TimeZone = java.util.TimeZone.getDefault()): List<Routine> =
    rs.filter { r -> !r.deleted && !routineOver(r, dayOf(at, zone)) && dayOf(at, zone) !in r.done && r.remindMin?.let { nextDaily(at - 1, nudgeMin(it), zone) == at } == true }

/** Routines whose reminder is for exactly [at], skipping deleted ones and ones already finished that day. */
fun routineDue(rs: List<Routine>, at: Long, zone: java.util.TimeZone = java.util.TimeZone.getDefault()): List<Routine> {
    val day = java.time.Instant.ofEpochMilli(at).atZone(zone.toZoneId()).toLocalDate()
    return rs.filter { r -> !r.deleted && !routineOver(r, day) && day !in r.done && r.remindMin?.let { nextDaily(at - 1, it, zone) == at } == true }
}

/** One time on Settings › Habits & routines: the routines and the habits of their own set for [min] (null = Anytime). */
data class Slot(val min: Int?, val routines: List<Routine>, val habits: List<Habit>)

/** Routines and running habits grouped by their reminder time, earliest first, Anytime last; habits in a routine show inside it. */
fun daySlots(habits: List<Habit>, routines: List<Routine>): List<Slot> {
    val live = routines.filterNot { it.deleted }
    val inside = habitsInRoutines(live)
    val loose = habits.filter { !it.ended && it.id !in inside }
    val times = (live.map { it.remindMin } + loose.map { it.remindMin }).distinct().sortedBy { it ?: Int.MAX_VALUE }
    return times.map { m -> Slot(m, live.filter { it.remindMin == m }, loose.filter { it.remindMin == m }) }
}


/** How many of the last [days] days (today included) [r] was finished. */
fun doneInLast(r: Routine, today: LocalDate, days: Int): Int = r.done.keys.count { !it.isAfter(today) && it.isAfter(today.minusDays(days.toLong())) }
