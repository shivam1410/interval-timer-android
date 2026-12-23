package com.shivam1410.intervaltimer

import java.net.URLDecoder
import java.net.URLEncoder

// Stretches you made yourself, beside the built-in ones (Catalog.kt). Pure, unit-tested in OwnStretchTest;
// stored by OwnStretches (OwnStretchStore.kt).

/** [figure] is a recipe (FigureRecipe.kt) and [clip] a file of yours; at most one is set, and neither is fine. */
data class OwnStretch(
    val id: String,
    val name: String,
    val how: String,
    val hold: Boolean, // held for seconds rather than counted
    val figure: String,
    val clip: String,
    val updatedAt: Long,
    val deleted: Boolean = false,
)

private const val OWN = "own:"

/** What a habit's stages call this stretch's animation: looked up when drawn, so an edit shows everywhere at once. */
fun ownDemo(id: String) = OWN + id

/** The stretch of yours a demo id names, or null for a built-in one. */
fun ownIdOf(demo: String): String? = if (demo.startsWith(OWN)) demo.removePrefix(OWN) else null

/** The stretch of yours this habit was made from. By id, not by name: names can change and can look like a built-in's. */
val Habit.ownId: String? get() = stages.firstNotNullOfOrNull { ownIdOf(it.demo) }

fun OwnStretch.toEntry() = CatalogEntry(ownDemo(id), name, how, hold, demos = listOf(ownDemo(id)), notes = List(4) { how })

/** Every stretch there is to add: yours first, newest on top, then the built-in ones. */
fun catalogue(own: List<OwnStretch>): List<CatalogEntry> =
    own.filterNot { it.deleted }.sortedByDescending { it.updatedAt }.map { it.toEntry() } + CATALOG

/** Whether another stretch than [id] already goes by [name]. */
fun nameTaken(name: String, id: String, own: List<OwnStretch>): Boolean =
    catalogue(own).any { it.id != ownDemo(id) && it.name.equals(name.trim(), ignoreCase = true) }

/** [habits] after a stretch of yours went from [old] to [new]: the ones made from it take its new name and instructions. */
fun followEdit(habits: List<Habit>, old: OwnStretch, new: OwnStretch): List<Habit> = habits.map { h ->
    if (h.ownId != old.id || h.ended) return@map h
    val level = Level.entries.firstOrNull { h.title.endsWith(it.label) } ?: Level.BEGINNER
    h.copy(
        title = if (h.title.startsWith(old.name)) new.name + h.title.removePrefix(old.name) else h.title,
        stages = if (old.hold != new.hold) planFor(new.toEntry(), level) else h.stages.map { if (it.note == old.how) it.copy(note = new.how) else it },
    )
}

/** The routines a stretch of yours is a step of. */
fun routinesWith(id: String, routines: List<Routine>, habits: List<Habit>): List<Routine> {
    val steps = habits.filter { it.ownId == id }.map { habitStep(it.id) }.toSet()
    return routines.filter { r -> !r.deleted && r.steps.any { it in steps } }
}

private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
private fun dec(s: String) = URLDecoder.decode(s, "UTF-8")

/** One stretch per line, "|"-separated, text URL-encoded so no separator leaks. New fields go at the end: they are ignored here. */
fun encodeOwn(all: List<OwnStretch>): String = all.joinToString("\n") { s ->
    listOf(s.id, enc(s.name), enc(s.how), if (s.hold) 1 else 0, enc(s.figure), enc(s.clip), s.updatedAt, if (s.deleted) 1 else 0).joinToString("|")
}

fun decodeOwn(text: String?): List<OwnStretch> = text.orEmpty().lines().mapNotNull { line ->
    val p = line.split("|")
    val at = p.getOrNull(6)?.toLongOrNull()
    if (p.size < 8 || at == null) return@mapNotNull null
    // A name with a broken % escape is a damaged line, not a reason to lose the others.
    runCatching { OwnStretch(p[0], dec(p[1]), dec(p[2]), p[3] == "1", dec(p[4]), dec(p[5]), at, p[7] == "1") }.getOrNull()
}

/** Newest edit (or delete) of each stretch wins. */
fun mergeOwn(a: List<OwnStretch>, b: List<OwnStretch>): List<OwnStretch> = (a + b).groupBy { it.id }.values.map { same -> same.maxBy { it.updatedAt } }
