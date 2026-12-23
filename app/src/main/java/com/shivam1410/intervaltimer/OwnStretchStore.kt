package com.shivam1410.intervaltimer

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * The stretches you made, in shared prefs (Google backup carries them) and on Drive as stretches.json.
 * [all] keeps deletes as tombstones so a sync can't bring them back.
 */
object OwnStretches {
    val all = MutableStateFlow<List<OwnStretch>>(emptyList())
    private lateinit var app: Context
    private val prefs get() = app.getSharedPreferences("stretches", Context.MODE_PRIVATE)

    fun init(ctx: Context) {
        app = ctx.applicationContext
        all.value = decodeOwn(prefs.getString("items", null))
    }

    fun find(id: String) = all.value.firstOrNull { it.id == id && !it.deleted }

    /** New when its id is unknown, otherwise an edit, which the habits already made from it follow. */
    fun save(s: OwnStretch) {
        val old = find(s.id)
        val new = s.copy(updatedAt = System.currentTimeMillis())
        replaceAll(mergeOwn(all.value, listOf(new)), sync = false)
        if (old != null) {
            Habits.follow(old, new)
            if (old.clip != new.clip) dropClip(old.clip)
        }
        Drive.sync()
    }

    /** Gone from the list and from every routine; the days you did it stay in its habits' records. */
    fun delete(id: String) {
        val s = find(id) ?: return
        val made = Habits.all.value.filter { it.ownId == id && !it.ended }.map { it.id }.toSet()
        routinesWith(id, Routines.all.value, Habits.all.value).forEach { Routines.removeHabits(it.id, made) }
        Habits.end(made)
        replaceAll(mergeOwn(all.value, listOf(s.copy(figure = "", clip = "", deleted = true, updatedAt = System.currentTimeMillis()))))
        dropClip(s.clip)
    }

    fun dropClip(name: String) {
        if (name.isNotEmpty()) LibraryFiles.file(app, name).delete()
    }

    fun replaceAll(list: List<OwnStretch>, sync: Boolean = true) {
        prefs.edit().putString("items", encodeOwn(list)).apply()
        all.value = list
        if (sync) Drive.sync()
    }
}
