package com.shivam1410.intervaltimer

// Which of your Toggl tags fits an activity, by name (no Android), unit-tested in TogglGuessTest.

/**
 * Everyday words a tag may use for the same thing, best fit first. Only general words belong here: your
 * own tags are read from Toggl, and a word counts only when one of them contains it.
 */
private val RELATED = mapOf(
    "work" to "office job",
    "nsdr" to "sleep nap rest recovery relax",
    "breathing" to "breathwork meditation mindfulness calm relax",
    "meditation" to "meditate mindfulness breathwork calm relax",
    "nothing" to "rest break relax",
    "read" to "book study learn",
    "stretch" to "yoga mobility exercise workout fitness health",
    "shoulder" to "physio stretch exercise workout fitness health",
    "walk" to "exercise workout fitness health",
    "exercise" to "workout gym training fitness sport health",
    "eye" to "break rest",
    "sketch" to "draw art creative hobby",
).map { (word, related) -> stem(word) to related.split(' ').map(::stem) }.toMap()

private val FILLER = setOf("the", "and", "for", "with")

/** "Stretching", "stretches" and "Stretch" compare equal; the result is for comparing, not for showing. */
private fun stem(word: String): String {
    fun String.cut(end: String) = if (endsWith(end) && length - end.length >= 3) removeSuffix(end) else this
    val w = word.lowercase()
    return w.cut("ing").let { if (it != w) it else w.cut("es").let { e -> if (e != w) e else w.cut("s") } }.cut("e")
}

private fun words(text: String): Set<String> =
    text.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.length >= 3 && it !in FILLER }.map(::stem).toSet()

/** The one tag that fits [name] best, or null when none does or two fit equally well. */
fun guessTag(name: String, tags: List<String>): String? {
    val mine = words(name)
    val related = mine.flatMap { RELATED[it].orEmpty() }
    fun score(tag: String): Int {
        val theirs = words(tag)
        if ("not" in theirs && "not" !in mine) return 0 // "Not-Sleep" says the opposite
        val near = related.indexOfFirst { it in theirs }.let { if (it < 0) 0 else 50 - it }
        // The same words beat any shared word, which beats any related one.
        return (if (mine.isNotEmpty() && theirs == mine) 10_000 else 0) + 100 * (mine intersect theirs).size + near
    }
    val scored = tags.map { it to score(it) }
    val best = scored.maxOfOrNull { it.second } ?: return null
    return if (best == 0) null else scored.filter { it.second == best }.singleOrNull()?.first
}

/** Everything that can carry a tag in Settings › Toggl: mapping id to name. */
fun taggable(routines: List<Routine>): Map<String, String> =
    mapOf(TOGGL_WORK to "Work") + ACTIVITIES.filter(::togglable).associate { it.id to it.name } +
        routines.filterNot { it.deleted }.associate { TOGGL_ROUTINE + it.id to it.name }

/** Tags for what has no choice yet. "No tag" and "Don't send" are choices too, so they stay. */
fun guessTags(names: Map<String, String>, tags: List<String>, mapping: Map<String, String>): Map<String, String> =
    names.filterKeys { it !in mapping }.mapNotNull { (id, name) -> guessTag(name, tags)?.let { id to it } }.toMap()
