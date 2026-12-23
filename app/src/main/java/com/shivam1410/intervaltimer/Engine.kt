package com.shivam1410.intervaltimer

// Pure timer logic: no Android imports, so it is unit-testable on the JVM.
// The source of truth is absolute timestamps (endsAt), never a ticking counter.

const val MIN = 60_000L

/**
 * Minutes in a working window. A window that ends before it starts runs past midnight,
 * so 22:00–06:00 is eight hours, not minus sixteen.
 */
fun windowMin(startMin: Int, endMin: Int): Int = (endMin - startMin).let { if (it > 0) it else it + 24 * 60 }

/** Whole work+break cycles that fit between [startMin] and [endMin]. */
fun cyclesFor(startMin: Int, endMin: Int, workMin: Int, breakMin: Int): Int =
    (workMin + breakMin).let { each -> if (each <= 0) 0 else windowMin(startMin, endMin) / each }

/**
 * Minutes of your hours still ahead at [nowMin]: the whole window before they start, 0 once they are over.
 * Starting at 11:40 against 09:00–17:30 leaves 350, not a deficit of 160.
 */
/**
 * How long from now until work starts again, given [leftMs] of the phase at [index] — the phase's own
 * remainder plus every break phase between it and the next work block. Null in the last break of the day,
 * where there is no work to come back to and a time would be an invention.
 */
fun untilWork(plan: List<Phase>, index: Int, leftMs: Long): Long? {
    val rest = plan.drop(index + 1)
    if (rest.none { it.kind == Kind.WORK }) return null
    return leftMs + rest.takeWhile { it.kind != Kind.WORK }.sumOf { it.ms }
}

/**
 * Where now falls across a planned day of [planMin] minutes that starts at [startMin], as 0..1 — or null
 * before it begins and once it is over, where a marker would be a claim rather than a location. Drawn on
 * an idle morning it answers the question a clock cannot: how much of today's shape is already behind you.
 */
fun dayGone(nowMin: Int, startMin: Int, planMin: Int): Float? {
    if (planMin <= 0) return null
    val since = ((nowMin - startMin) % (24 * 60) + 24 * 60) % (24 * 60)
    return (since.toFloat() / planMin).takeIf { it > 0f && it < 1f }
}

/**
 * Has the day's window closed? Only hours that stay inside one calendar day can be over: hours that
 * run past midnight are always either in progress or waiting for tonight. Asked of the clock, not of
 * how many cycles fit, so a window too short for a whole cycle isn't mistaken for an evening.
 */
fun dayIsOver(nowMin: Int, startMin: Int, endMin: Int): Boolean = startMin < endMin && nowMin >= endMin

fun minsLeftOfDay(nowMin: Int, startMin: Int, endMin: Int): Int {
    // Hours that run past midnight have no "after the end" to sit in: the gap between the end and the
    // next start is simply before tomorrow's day, so the whole window is still ahead.
    val overnight = startMin >= endMin
    val inside = if (overnight) nowMin >= startMin || nowMin < endMin else nowMin in startMin until endMin
    return when {
        inside -> ((endMin - nowMin) % (24 * 60) + 24 * 60) % (24 * 60)
        // Past the end of a normal day: nothing of it is left. It used to return the whole window, so
        // at eleven at night the app would offer a full day finishing after sunrise.
        !overnight && nowMin >= endMin -> 0
        else -> windowMin(startMin, endMin) // before it begins: all of it still fits
    }
}

/** The local day [at] falls on, as an epoch day. Taken from a session's start, it stays put past midnight. */
fun epochDay(at: Long, zone: java.util.TimeZone = java.util.TimeZone.getDefault()): Long =
    java.time.Instant.ofEpochMilli(at).atZone(zone.toZoneId()).toLocalDate().toEpochDay()

/** Where [at] falls in its own day, as minutes after midnight. */
fun minuteOfDay(at: Long, zone: java.util.TimeZone = java.util.TimeZone.getDefault()): Int =
    java.time.Instant.ofEpochMilli(at).atZone(zone.toZoneId()).let { it.hour * 60 + it.minute }

/** Whole cycles that still fit before your hours end. */
fun cyclesLeftToday(s: Settings, nowMin: Int): Int =
    (s.workMin + s.breakMin).let { each -> if (each <= 0) 0 else minsLeftOfDay(nowMin, s.workStart, s.workEnd) / each }

/** The end time a stored cycle count used to imply, so an upgrade keeps the day the same length. */
fun oldEnd(startMin: Int, cycles: Int, workMin: Int, breakMin: Int): Int =
    (startMin + cycles * (workMin + breakMin)) % (24 * 60)

/** Minutes left over after the whole cycles: they stay free rather than being padded out. */
fun spareMin(startMin: Int, endMin: Int, workMin: Int, breakMin: Int): Int =
    (workMin + breakMin).let { each ->
        if (each <= 0) windowMin(startMin, endMin) else windowMin(startMin, endMin) % each
    }

data class Settings(
    val workMin: Int = 50,
    val breakMin: Int = 10,
    val prepMin: Int = 2,
    // You set your hours; the cycle count follows. 10:00–18:00 at 50:10 is the old default of 8.
    val workStart: Int = 10 * 60,
    val workEnd: Int = 18 * 60,
    // Picked during the session, remembered as the default for the next break / work block.
    val activity: String = "breathing",
    val focusSound: String = "", // "" = off
    val gong: Boolean = true,
    val vibrate: Boolean = true,
    val volume: Int = 70,
    val custom: Boolean = false, // "Custom" preset chosen: the schedule steppers are shown
    val lockPage: Boolean = true, // wake the screen with the black-and-white page at phase changes
    val reminder: Boolean = true, // daily nudge to start the workday
    val reminderMin: Int? = null, // its time; null = follow [workStart]
) {
    /** How many cycles fit in your hours. Derived, never stored. */
    val cycles: Int get() = cyclesFor(workStart, workEnd, workMin, breakMin)

    /** Minutes at the end of the day too short for another cycle. */
    val spare: Int get() = spareMin(workStart, workEnd, workMin, breakMin)

    /** When the daily nudge fires: your own time if you set one, otherwise the start of your hours. */
    val nudgeMin: Int get() = reminderMin ?: workStart
}

/** A rhythm, not a length: how many of these fit is decided by your hours. */
data class Preset(val name: String, val work: Int, val brk: Int)

val PRESETS = listOf(
    Preset("Workday", 50, 10),
    Preset("Deep work", 90, 15),
    Preset("Pomodoro", 25, 5),
)

/** A guided step; [demo] is a built-in figure ([DEMOS]) shown while it runs. */
data class Step(val name: String, val sec: Int, val demo: String? = null)

data class Activity(
    val id: String,
    val emoji: String,
    val name: String,
    val group: String,
    val hint: String,
    val sound: String? = null, // id from resources/manifest.json, looped during the activity
    val minutes: Int? = null, // the activity part of the break lasts at least this long
    val steps: List<Step> = emptyList(), // guided routine, looped for the activity's length
    val tracks: List<String> = emptyList(), // YouTube / YouTube Music links; one is picked at random on play
    val playLabel: String = "",
    val app: String? = null, // package launched by the activity's button
    val media: String? = null, // library file name played with the phone's player (shared MP3/MP4)
    val quickMin: Int? = null,
    // The routine this quick timer *is*: a routine of one timer step runs as that timer, and finishing
    // it is what marks the routine done. Without this the routine's record depended on its own screen
    // still being open, which there is no reason for it to be.
    val forRoutine: String? = null, // offered as a one-off quick timer on home, for this long
    val clip: String? = null, // library clip looped on the activity card (your own exercises)
)

const val SKETCH_SEED = "com.shivam.sketchseed"

val ACTIVITIES = listOf(
    Activity("breathing", "🫁", "Breathing", "Recover", "Box breathing: inhale 4 · hold 4 · exhale 4 · hold 4", quickMin = 5),
    // Meditation and the old "Silence" were the same thing; one activity: silent, with the stillness meter.
    Activity("meditation", "🧘", "Meditation", "Recover", "Sit still, eyes closed. Follow the breath; let thoughts pass."),
    Activity("nothing", "🫥", "Nothing", "Recover", "Do nothing. No phone, no task — just be."),
    Activity("read", "📖", "Read", "Recover", "Read a real book. Paper if you have it, and leave the phone face down.", quickMin = 15),
    Activity(
        "nsdr", "😌", "NSDR", "Recover", "Lie down, press play and follow the voice. 20-minute Non-Sleep Deep Rest.",
        minutes = 20,
        tracks = listOf(
            "https://music.youtube.com/watch?v=bk_lD69u204", // Yog Nidra — Sri Sri Ravi Shankar
            "https://music.youtube.com/watch?v=iRR2yCoIaYY", // 20 Minute NSDR — Dr. Andrew Huberman
        ),
        playLabel = "Play NSDR",
        quickMin = 20,
    ),
    Activity(
        "stretch", "🧎", "Stretch", "Move", "Play a guided video, or follow the steps below.",
        minutes = 20,
        tracks = listOf(
            "https://www.youtube.com/watch?v=AF9d2Icl4fA", // Yoga Stretch — Yoga With Adriene
            "https://www.youtube.com/watch?v=sTANio_2E0Q", // 20 min Full Body Stretch for stress — MadFit
            "https://www.youtube.com/watch?v=aGcwjh4kETQ", // 20 Min Daily Yoga Stretch — Mady Morrison
            "https://www.youtube.com/watch?v=FFYQ4MEvueY", // 20 min Deep Yoga Stretch — YOGATX
        ),
        playLabel = "Play video",
        quickMin = 20,
        steps = listOf(
            Step("Neck rolls, slow circles", 40), Step("Shoulder rolls, back and down", 40),
            Step("Chest opener: hands clasped behind you", 40), Step("Side bend, left then right", 40),
            Step("Forward fold, knees soft", 40), Step("Hip flexor lunge, switch at halfway", 60),
        ),
    ),
    Activity(
        "shoulder", "🙆", "Shoulder", "Move", "Six isometric presses: press 5 s, let go, press again. Gentle, no pain.",
        quickMin = 5,
        steps = listOf(
            Step("Arm out at 90°, press in", 50, "shoulder-in"), Step("Arm out at 90°, press out", 50, "shoulder-out"),
            Step("By the wall, arm down, press forward", 50, "shoulder-forward"), Step("By the wall, arm down, press back", 50, "shoulder-back"),
            Step("Arm out at 90°, press up", 50, "shoulder-up"), Step("Arm out at 90°, press down", 50, "shoulder-down"),
        ),
    ),
    Activity("walk", "🚶", "Walk", "Move", "Stand up and walk until the gong. Leave the phone.", quickMin = 15),
    Activity(
        "exercise", "💪", "Exercise", "Move", "Bodyweight circuit: 40 s on, 20 s rest. Repeat until the gong.",
        quickMin = 15,
        steps = listOf(
            Step("Squats", 40), Step("Rest", 20), Step("Push-ups (knees are fine)", 40), Step("Rest", 20),
            Step("Reverse lunges, alternate legs", 40), Step("Rest", 20), Step("Plank", 40), Step("Rest", 20),
            Step("Glute bridges", 40), Step("Rest", 20), Step("Jumping jacks", 40), Step("Rest", 20),
        ),
    ),
    Activity(
        "eyes", "👀", "Eye + neck reset", "Move", "Rest your eyes and release the neck.",
        steps = listOf(
            Step("Look at something 20 ft away", 30), Step("Palming: warm palms over closed eyes", 40),
            Step("Slow eye circles, both directions", 30), Step("Near–far focus: thumb, then the wall", 30),
            Step("Chin tucks, hold 3 seconds each", 30), Step("Ear to shoulder, left then right", 40),
        ),
    ),
    // Refresh: one tile per soundscape (files live in resources/ on GitHub).
    Activity("rain", "🌧", "Rain", "Refresh", "Rain. Just listen.", "rain"),
    Activity("ocean", "🌊", "Ocean", "Refresh", "Waves rolling in and out.", "ocean"),
    Activity("thunderstorm", "⛈", "Storm", "Refresh", "Rain and rolling thunder.", "thunderstorm"),
    Activity("stream", "🏞", "Stream", "Refresh", "Water running over stones.", "stream"),
    Activity("fireplace", "🔥", "Fireplace", "Refresh", "A crackling fire.", "fireplace"),
    Activity("whales", "🐋", "Whales", "Refresh", "Whale song over the deep.", "whales"),
    Activity("white_noise", "⚪", "White noise", "Refresh", "Even hiss that masks everything.", "white_noise"),
    Activity("pink_noise", "🌸", "Pink noise", "Refresh", "Softer than white; like steady rain.", "pink_noise"),
    Activity("brown_noise", "🟤", "Brown noise", "Refresh", "Deep rumble, like a distant waterfall.", "brown_noise"),
    Activity("grey_noise", "🌫", "Grey noise", "Refresh", "Balanced to sound even to the ear.", "grey_noise"),
    Activity("sketch", "✏️", "Sketch", "Create", "Draw today's prompt in Sketch Seed.", app = SKETCH_SEED, minutes = 15, quickMin = 15),
)

/** The step of a guided routine at [elapsedMs] into the activity (routine loops), and seconds left in it. */
fun stepAt(steps: List<Step>, elapsedMs: Long): Pair<Int, Int>? {
    if (steps.isEmpty()) return null
    var t = ((elapsedMs / 1000) % steps.sumOf { it.sec }).toInt()
    steps.forEachIndexed { i, st ->
        if (t < st.sec) return i to st.sec - t
        t -= st.sec
    }
    return null
}

internal val RENAMED = mapOf("silence" to "meditation", "ambient" to "rain", "nap" to "nsdr")

/** Your library items as activities ("lib:<id>"), set by Library; looked up like the built-in ones. */
@Volatile var extraActivities: List<Activity> = emptyList()

/** Your timed routines as activities ("routine:<id>"), set by [Routines]; a list of its own, because both stores assign theirs whole. */
@Volatile var routineActivities: List<Activity> = emptyList()

private val known get() = ACTIVITIES + extraActivities + routineActivities

fun activity(id: String) = known.firstOrNull { it.id == (RENAMED[id] ?: id) } ?: ACTIVITIES[0]

/** "😌 NSDR" for an activity id in History; a deleted library item can't fall back to Breathing. */
fun activityLabel(id: String): String =
    if (id == "nap") "💤 Power nap" // gone from the app, but the naps you took were naps, not NSDR
    else known.firstOrNull { it.id == (RENAMED[id] ?: id) }?.let { "${it.emoji} ${it.name}" } ?: "▶️ Removed library item"

enum class Kind { WORK, PREP, ACTIVITY }

data class Phase(val kind: Kind, val cycle: Int, val ms: Long)

/** Home quick timers, in the order shown. */
val QUICK = listOf("nsdr", "sketch", "read", "stretch", "exercise", "walk", "breathing")

/** A one-off quick timer is a single activity phase. */
/** [minutes]: the length a routine step asked for; without one the activity's own default. */
fun quickPlan(id: String, minutes: Int? = null): List<Phase> =
    listOf(Phase(Kind.ACTIVITY, 1, (minutes ?: activity(id).quickMin ?: 10) * MIN))

/**
 * One block of the day drawn to scale: work or break, how long it lasts, and how much of it is behind you.
 * A break's prepare and its activity are one block to the eye, so a 50:10 cycle is two blocks, not three.
 */
data class DayBlock(val work: Boolean, val ms: Long, val done: Float)

/**
 * The planned day as blocks, sized by real length so a 10-minute break is a fifth of a 50-minute block.
 * Idle fills nothing, a finished day fills everything, and the phase in progress is part-filled.
 */
fun dayBlocks(plan: List<Phase>, s: Session, now: Long): List<DayBlock> {
    val out = mutableListOf<DayBlock>()
    plan.forEachIndexed { i, p ->
        val done = when {
            s.idle -> 0f
            i < s.index -> 1f
            i > s.index -> 0f
            s.phaseMs <= 0L -> 0f
            else -> ((s.phaseMs - s.left(now)).toFloat() / s.phaseMs).coerceIn(0f, 1f)
        }
        val work = p.kind == Kind.WORK
        val last = out.lastOrNull()
        if (last != null && !last.work && !work) {
            val ms = last.ms + p.ms
            out[out.lastIndex] = DayBlock(false, ms, (last.done * last.ms + done * p.ms) / ms)
        } else {
            out += DayBlock(work, p.ms, done)
        }
    }
    return out
}

/** A block still ahead: when it begins, whether it is work, which cycle it belongs to, and how long it runs. */
data class Upcoming(val at: Long, val work: Boolean, val cycle: Int, val ms: Long)

/**
 * The blocks after the one running, with real clock times rather than "in 32 minutes". A break's prepare
 * and its activity are one entry, so the list reads as the day does: work, break, work.
 */
fun upNext(plan: List<Phase>, s: Session, now: Long, limit: Int = 3): List<Upcoming> {
    if (s.idle || s.done(plan) || limit <= 0) return emptyList()
    var at = now + s.left(now)
    val out = mutableListOf<Upcoming>()
    for (i in s.index + 1 until plan.size) {
        val p = plan[i]
        val work = p.kind == Kind.WORK
        val last = out.lastOrNull()
        if (last != null && !last.work && !work) {
            out[out.lastIndex] = last.copy(ms = last.ms + p.ms) // prepare and its activity are one break
        } else {
            if (out.size == limit) break
            out += Upcoming(at, work, p.cycle, p.ms)
        }
        at += p.ms
    }
    return out
}

/**
 * Work blocks still to come after the last entry [upNext] returned. Whether that entry is a cycle's work
 * or its break, what remains is every cycle after it — the break belongs to the cycle it follows.
 */
fun cyclesAfter(plan: List<Phase>, shown: List<Upcoming>): Int =
    shown.lastOrNull()?.let { (cyclesIn(plan) - it.cycle).coerceAtLeast(0) } ?: 0

/** Cycles a built plan actually holds — the truth while one is running, since a late start can shorten it. */
fun cyclesIn(plan: List<Phase>): Int = plan.count { it.kind == Kind.WORK }

/**
 * Flattens the workday into phases: WORK, then a break split into PREP + ACTIVITY, per cycle.
 * [cycles] defaults to everything your hours hold; a late start passes the smaller count that still fits.
 */
fun plan(s: Settings, cycles: Int = s.cycles): List<Phase> = buildList {
    for (c in 1..cycles) {
        add(Phase(Kind.WORK, c, s.workMin * MIN))
        val prep = s.prepMin.coerceIn(0, s.breakMin)
        if (prep > 0) add(Phase(Kind.PREP, c, prep * MIN))
        val minutes = maxOf(s.breakMin - prep, activity(s.activity).minutes ?: 0)
        if (minutes > 0) add(Phase(Kind.ACTIVITY, c, minutes * MIN))
    }
}

/**
 * index: -1 idle, 0..plan.size-1 running, plan.size done.
 * pausedLeft > 0 means paused with that many ms left in the current phase.
 * phaseMs is the current phase's real length (planned + any break extension);
 * bonus is extra time requested during PREP, applied when the activity starts.
 * runFrom is when the current stretch started running (phase start or resume); log holds the
 * stretches already finished this session, for the day graph.
 */
data class Session(
    val index: Int = -1,
    val endsAt: Long = 0,
    val pausedLeft: Long = 0,
    val startedAt: Long = 0,
    val finishedAt: Long = 0,
    val phaseMs: Long = 0,
    val bonus: Long = 0,
    // Actual time spent in finished phases (skips count only what elapsed) and work blocks run to the end.
    val workMs: Long = 0,
    val breakMs: Long = 0,
    val cycles: Int = 0,
    val quick: String? = null, // activity id when this is a one-off quick timer, not a workday
    // The length this quick timer was started for, when it isn't the activity's own: a routine step can
    // ask for 20 minutes of a walk that is usually 15. Kept here so the plan survives a restart.
    val quickMin: Int? = null,
    // The routine this quick timer *is*: a routine of one timer step runs as that timer, and finishing
    // it is what marks the routine done. Without this the routine's record depended on its own screen
    // still being open, which there is no reason for it to be.
    val forRoutine: String? = null,
    val overAlerted: Boolean = false, // the "time's up" gong/alert for the current phase already fired
    val runFrom: Long = 0,
    val log: List<Segment> = emptyList(),
    val act: String = "", // activity id of the break activity running now (set by Timer), labels its stretches
) {
    val idle get() = index < 0
    val paused get() = pausedLeft > 0
    fun done(plan: List<Phase>) = index >= plan.size
    fun running(plan: List<Phase>) = !idle && !done(plan)
    fun left(now: Long) = if (paused) pausedLeft else (endsAt - now).coerceAtLeast(0)
}

fun start(plan: List<Phase>, now: Long) = Session(0, now + plan[0].ms, 0, now, phaseMs = plan[0].ms, runFrom = now)

fun pause(plan: List<Phase>, s: Session, now: Long) = close(plan, s, now).copy(pausedLeft = (s.endsAt - now).coerceAtLeast(1))

fun resume(s: Session, now: Long) = s.copy(endsAt = now + s.pausedLeft, pausedLeft = 0, runFrom = now)

/** Logs the stretch running since runFrom up to [at] (split where overtime began) and starts a new one there. */
fun close(plan: List<Phase>, s: Session, at: Long): Session {
    if (!s.running(plan) || s.paused) return s
    val overFrom = if (holds(plan, s)) s.endsAt else null
    val kind = plan[s.index].kind
    return s.copy(log = s.log + splitRun(kind == Kind.WORK, s.runFrom, at, overFrom, if (kind == Kind.ACTIVITY) s.act else ""), runFrom = at)
}

/** Jump to the next phase immediately. */
fun skip(plan: List<Phase>, s: Session, now: Long): Session = enter(plan, s, s.index + 1, now)

/** Work blocks and break activities wait at 0 and count up until you pick Next or +10; prepare flows on, quick timers finish. */
fun holds(plan: List<Phase>, s: Session) = s.quick == null && s.running(plan) && plan[s.index].kind != Kind.PREP

/** Time past the end of a held phase (ms), or null when not in overtime. */
fun overtimeMs(plan: List<Phase>, s: Session, now: Long): Long? =
    if (holds(plan, s) && !s.paused && now >= s.endsAt) now - s.endsAt else null

/** Banks the time spent in the current phase (overtime included), as if it ended at [at]. */
fun credit(plan: List<Phase>, s: Session, at: Long): Session {
    if (!s.running(plan)) return s
    val left = if (s.paused) s.pausedLeft else s.endsAt - at // negative in overtime
    val spent = (s.phaseMs - left).coerceAtLeast(0)
    return if (plan[s.index].kind == Kind.WORK) s.copy(workMs = s.workMs + spent, cycles = s.cycles + if (left <= 0L) 1 else 0)
    else s.copy(breakMs = s.breakMs + spent)
}

private fun enter(plan: List<Phase>, prev: Session, i: Int, startAt: Long): Session {
    val s = credit(plan, close(plan, prev, startAt), startAt)
    if (i >= plan.size) return s.copy(index = plan.size, endsAt = startAt, pausedLeft = 0, finishedAt = startAt, bonus = 0)
    val ms = plan[i].ms + if (plan[i].kind == Kind.ACTIVITY) s.bonus else 0
    return s.copy(
        index = i, endsAt = startAt + ms, pausedLeft = 0, phaseMs = ms, bonus = if (plan[i].kind == Kind.WORK) 0 else s.bonus,
        overAlerted = false, runFrom = startAt,
    )
}

/**
 * +10: in overtime (work or break) restarts a countdown of [ms] from now; otherwise lengthens the
 * current break. Everything after shifts later.
 */
fun extend(plan: List<Phase>, s: Session, ms: Long, now: Long): Session {
    if (!s.running(plan)) return s
    if (overtimeMs(plan, s, now) != null) {
        val end = now + ms
        val work = plan[s.index].kind == Kind.WORK
        // Bank the overtime so far first: once endsAt moves, it would otherwise read as a normal stretch.
        return close(plan, s, now).copy(endsAt = end, phaseMs = s.phaseMs + (end - s.endsAt), bonus = if (work) s.bonus else s.bonus + ms, overAlerted = false)
    }
    return when (plan[s.index].kind) {
        Kind.WORK -> s
        Kind.PREP -> s.copy(bonus = s.bonus + ms)
        Kind.ACTIVITY -> s.copy(
            endsAt = s.endsAt + if (s.paused) 0 else ms,
            pausedLeft = if (s.paused) s.pausedLeft + ms else 0,
            phaseMs = s.phaseMs + ms,
            bonus = s.bonus + ms,
        )
    }
}

/** Grows or shrinks the phase in progress by [deltaMs] (activity switched to/from a fixed-length one). */
fun resize(s: Session, deltaMs: Long): Session = s.copy(
    phaseMs = s.phaseMs + deltaMs,
    endsAt = if (s.paused) s.endsAt else s.endsAt + deltaMs,
    pausedLeft = if (s.paused) (s.pausedLeft + deltaMs).coerceAtLeast(1) else 0,
)

/** Minutes this break has been lengthened by (shown on the break screen). */
fun extraMin(s: Session) = s.bonus / MIN

/**
 * Advances through every passed boundary that doesn't hold (prepare → activity, quick timer → done).
 * Work and break activities stay put in overtime. Restart-proof: after a reboot this rebuilds the
 * right phase from timestamps alone.
 */
fun catchUp(plan: List<Phase>, s: Session, now: Long): Session {
    var cur = s
    while (cur.running(plan) && !cur.paused && now >= cur.endsAt && !holds(plan, cur)) {
        cur = enter(plan, cur, cur.index + 1, cur.endsAt)
    }
    return cur
}

/** Work and break time actually spent so far, including the phase in progress (ms). */
fun totals(plan: List<Phase>, s: Session, now: Long): Pair<Long, Long> =
    credit(plan, s, now).let { it.workMs to it.breakMs }

/** "1.2.10" > "1.2.9"; tolerates a leading "v". */
fun isNewer(remote: String, local: String): Boolean {
    fun parts(v: String) = v.trimStart('v').split(".").map { it.toIntOrNull() ?: 0 }
    val a = parts(remote)
    val b = parts(local)
    for (i in 0 until maxOf(a.size, b.size)) {
        val d = a.getOrElse(i) { 0 } - b.getOrElse(i) { 0 }
        if (d != 0) return d > 0
    }
    return false
}

fun fmt(ms: Long): String {
    val t = (ms + 999) / 1000
    return if (t >= 3600) "%d:%02d:%02d".format(t / 3600, t / 60 % 60, t % 60) else "%02d:%02d".format(t / 60, t % 60)
}

fun fmtDur(ms: Long): String {
    val m = ms / MIN
    return if (m >= 60) "${m / 60}h %02dm".format(m % 60) else "${m}m"
}

// ponytail: phone mics and rooms vary; -45 dBFS is "quiet" on a Pixel in a still room. Tune here if needed.
const val QUIET_DB = -45f

/** Loudness of a mic buffer in dBFS (0 = full scale, about -90 = digital silence). */
fun dbfs(buf: ShortArray, n: Int): Float {
    if (n <= 0) return -90f
    var sum = 0.0
    for (i in 0 until n) sum += buf[i].toDouble() * buf[i]
    val rms = kotlin.math.sqrt(sum / n) / 32768.0
    return if (rms <= 0) -90f else (20 * kotlin.math.log10(rms)).toFloat().coerceAtLeast(-90f)
}

/** Fraction of measured moments at or below the quiet line. */
fun quietShare(levels: List<Float>, threshold: Float = QUIET_DB): Float =
    if (levels.isEmpty()) 1f else levels.count { it <= threshold }.toFloat() / levels.size

/**
 * Equal-power crossfade at progress [t] in 0..1: (outgoing, incoming) gains. Their powers sum to 1,
 * so loudness stays even through the blend instead of dipping in the middle like a linear fade.
 */
fun crossfadeGains(t: Float): Pair<Float, Float> {
    val x = t.coerceIn(0f, 1f) * (Math.PI / 2)
    return kotlin.math.cos(x).toFloat() to kotlin.math.sin(x).toFloat()
}

/** Next [minuteOfDay] (e.g. 600 = 10:00) strictly after [now] in [zone]: today if still ahead, else tomorrow. */
fun nextDaily(now: Long, minuteOfDay: Int, zone: java.util.TimeZone = java.util.TimeZone.getDefault()): Long =
    java.util.Calendar.getInstance(zone).run {
        timeInMillis = now
        set(java.util.Calendar.HOUR_OF_DAY, minuteOfDay / 60); set(java.util.Calendar.MINUTE, minuteOfDay % 60)
        set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
        if (timeInMillis <= now) add(java.util.Calendar.DAY_OF_MONTH, 1)
        timeInMillis
    }

/** The next [n] whole hours strictly after [now] (09:20 -> 10:00, 11:00, …), offered for a scheduled start. */
fun nextFullHours(now: Long, n: Int, zone: java.util.TimeZone = java.util.TimeZone.getDefault()): List<Long> {
    val first = java.util.Calendar.getInstance(zone).run {
        timeInMillis = now
        set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
        add(java.util.Calendar.HOUR_OF_DAY, 1)
        timeInMillis
    }
    return List(n) { first + it * 60 * MIN }
}
