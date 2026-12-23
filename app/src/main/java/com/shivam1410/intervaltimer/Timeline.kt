package com.shivam1410.intervaltimer

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

// Pure timeline logic (no Android), unit-tested in TimelineTest. Drawn as the day graph in DayUi.

/**
 * One uninterrupted stretch of a session: work or break, whether it ran past the planned end, and for
 * break activities which one ([label] = activity id, "" for prepare / work / older records).
 */
data class Segment(val start: Long, val end: Long, val work: Boolean, val over: Boolean = false, val label: String = "") {
    val ms get() = end - start
}

/** "start,end,W;start,end,B+,nsdr" (+ = overtime, then the activity id when there is one). */
fun encodeSegments(segs: List<Segment>): String =
    segs.joinToString(";") { "${it.start},${it.end},${if (it.work) "W" else "B"}${if (it.over) "+" else ""}${if (it.label.isNotEmpty()) "," + it.label else ""}" }

fun decodeSegments(text: String?): List<Segment> =
    text.orEmpty().split(";").filter { it.isNotBlank() }.mapNotNull { item ->
        val p = item.split(",")
        val start = p.getOrNull(0)?.toLongOrNull()
        val end = p.getOrNull(1)?.toLongOrNull()
        val kind = p.getOrNull(2)
        if (start == null || end == null || kind == null || kind.isEmpty() || kind[0] !in "WB") null
        else Segment(start, end, work = kind[0] == 'W', over = kind.endsWith("+"), label = p.getOrNull(3).orEmpty())
    }

/** Splits the run [from, to) at [overFrom] (the planned end of a phase that holds at 0), if it crosses it. */
fun splitRun(work: Boolean, from: Long, to: Long, overFrom: Long?, label: String = ""): List<Segment> = when {
    to <= from -> emptyList()
    overFrom == null || overFrom >= to -> listOf(Segment(from, to, work, label = label))
    overFrom <= from -> listOf(Segment(from, to, work, over = true, label = label))
    else -> listOf(Segment(from, overFrom, work, label = label), Segment(overFrom, to, work, over = true, label = label))
}

/** Break time per activity id across [segs] (unlabelled stretches, e.g. prepare, left out). */
fun activityTotals(segs: List<Segment>): Map<String, Long> =
    segs.filter { !it.work && it.label.isNotEmpty() }.groupBy { it.label }.mapValues { (_, v) -> v.sumOf { it.ms } }

/**
 * How many times each break activity was started, across the recorded timelines. A stretch split at
 * the planned end (the overtime half) is one run, not two, so overrunning doesn't count double.
 */
fun usageCounts(timelines: Map<LocalDate, List<Segment>>): Map<String, Int> =
    timelines.values.flatMap { day ->
        val segs = day.filter { !it.work && it.label.isNotEmpty() }.sortedBy(Segment::start)
        segs.filterIndexed { i, s -> i == 0 || segs[i - 1].label != s.label || segs[i - 1].end != s.start }
    }.groupingBy { it.label }.eachCount()

/** [ids] with the ones you reach for most at the top; equal counts keep the order they came in. */
fun byUse(ids: List<String>, counts: Map<String, Int>): List<String> =
    ids.sortedByDescending { counts[it] ?: 0 }

/** The last day each break activity was actually used, read back from the recorded timelines. */
fun lastUsed(timelines: Map<LocalDate, List<Segment>>): Map<String, LocalDate> =
    timelines.flatMap { (date, segs) -> segs.filter { !it.work && it.label.isNotEmpty() }.map { it.label to date } }
        .groupBy({ it.first }, { it.second }).mapValues { (_, dates) -> dates.max() }

/** Days since [id] was last used, or null if it never has been. */
fun daysSinceUsed(last: Map<String, LocalDate>, id: String, today: LocalDate): Long? =
    last[id]?.let { ChronoUnit.DAYS.between(it, today) }

/**
 * Something you haven't touched in a while, to offer beside your usual pick: among [ids] the one used
 * longest ago, never-used first, skipping [exclude]. Null when everything is too recent to be a change.
 */
fun staleChoice(ids: List<String>, last: Map<String, LocalDate>, today: LocalDate, exclude: String, minDays: Long = 7): String? {
    fun since(id: String) = daysSinceUsed(last, id, today) ?: Long.MAX_VALUE
    return ids.filter { it != exclude }.maxByOrNull(::since)?.takeIf { since(it) >= minDays }
}

/** Each phone logs its own sessions, so the union (minus copies already synced both ways) is the full day. */
fun mergeTimelines(a: Map<LocalDate, List<Segment>>, b: Map<LocalDate, List<Segment>>): Map<LocalDate, List<Segment>> =
    (a.keys + b.keys).associateWith { (a[it].orEmpty() + b[it].orEmpty()).distinct().sortedBy(Segment::start) }

/** The whole hours the day graph spans: from the hour of the first start to the hour after the last end. */
fun hourSpan(segs: List<Segment>, zone: ZoneId): Pair<Long, Long> {
    fun hour(ms: Long) = Instant.ofEpochMilli(ms).atZone(zone).truncatedTo(ChronoUnit.HOURS)
    val from = hour(segs.minOf { it.start })
    val lastEnd = segs.maxOf { it.end }
    val endHour = hour(lastEnd)
    val to = if (endHour.toInstant().toEpochMilli() == lastEnd) endHour else endHour.plusHours(1)
    return from.toInstant().toEpochMilli() to to.toInstant().toEpochMilli()
}

/** Joins back-to-back stretches of the same kind (e.g. a break's prepare and its activity) for display. */
fun joined(segs: List<Segment>): List<Segment> = segs.fold(emptyList()) { acc, s ->
    val last = acc.lastOrNull()
    if (last != null && last.end == s.start && last.work == s.work && last.over == s.over) acc.dropLast(1) + last.copy(end = s.end)
    else acc + s
}

/**
 * Drops stretches under a minute, left behind by skipping through unused slots; [keepLast] keeps
 * the last one when it is still running, so today's graph doesn't wait a minute to show it.
 */
/**
 * How many times activity [id] has actually been done in the last [window] days, today included. Counts
 * runs, not days: two walks this afternoon are two walks. Anything under a minute was a false start, not
 * a walk, and is left out the same way [dropBlips] leaves it off the day graph.
 */
fun timesDone(all: Map<LocalDate, List<Segment>>, id: String, today: LocalDate, window: Int = 14): Int {
    val from = today.minusDays((window - 1).toLong())
    var n = 0
    all.filterKeys { !it.isBefore(from) && !it.isAfter(today) }.values.forEach { day ->
        // One doing of a thing leaves more than one stretch behind: a timer that holds at 0 and counts
        // up is split at its planned end, and almost every walk ends that way. Stretches that run into
        // each other are one sitting, measured whole — so a false start and the walk that followed it
        // are one walk, not a blip and a walk.
        var ms = 0L
        var end = Long.MIN_VALUE
        day.forEach { seg ->
            val joins = seg.label == id && seg.start == end
            if (!joins) {
                if (ms >= MIN) n++
                ms = 0
            }
            if (seg.label == id) {
                ms += seg.ms
                end = seg.end
            } else {
                end = Long.MIN_VALUE
            }
        }
        if (ms >= MIN) n++
    }
    return n
}

/** "1st", "2nd", "3rd", "11th", "21st" — said the way people say them, not "1th". */
fun ordinal(n: Int): String = n.toString() + when {
    n % 100 in 11..13 -> "th"
    n % 10 == 1 -> "st"
    n % 10 == 2 -> "nd"
    n % 10 == 3 -> "rd"
    else -> "th"
}

fun dropBlips(segs: List<Segment>, keepLast: Boolean): List<Segment> =
    segs.filterIndexed { i, s -> s.ms >= MIN || (keepLast && i == segs.lastIndex) }

/** One work block or one break of the day, however many pieces it was logged in. [ms] leaves pauses out. */
data class Stretch(val start: Long, val end: Long, val ms: Long, val work: Boolean, val label: String, val workday: Boolean)

// ponytail: a gap this short is a pause, a longer one a new block; log the phase index if that ever misreads.
private const val PAUSE_MS = 30 * MIN

/**
 * The day block by block, for Home's list. One break is logged as its prepare, its activity and any
 * overtime, and a pause cuts a block in two: each comes back as the one thing it was. [Stretch.workday]
 * is false for what you started on its own (a walk), which only ever has its activity's label.
 */
fun stretches(segs: List<Segment>): List<Stretch> = segs.fold(emptyList()) { acc, s ->
    val last = acc.lastOrNull()
    val same = last != null && last.work == s.work && when {
        s.start == last.end -> last.label.isEmpty() || last.label == s.label
        else -> last.workday && last.label == s.label && s.start - last.end in 0..PAUSE_MS
    }
    if (last != null && same) acc.dropLast(1) + last.copy(end = s.end, ms = last.ms + s.ms, label = s.label)
    else acc + Stretch(s.start, s.end, s.ms, s.work, s.label, workday = s.label.isEmpty())
}
