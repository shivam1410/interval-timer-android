package com.shivam1410.intervaltimer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import java.time.LocalDate

/**
 * Settings › Habits & routines: your day by time. Each time ("10:00", then Anytime) lists its routines (tap to
 * edit; their habits and steps inside) and the habits with their own reminder (tap for the calendar), then
 * New routine. New habits come from Settings › Stretches. [open] takes "habit:<id>".
 */
@Composable
fun HabitsPage(open: (String) -> Unit) {
    val habits by Habits.all.collectAsState()
    val items by Library.items.collectAsState()
    val routines by Routines.all.collectAsState()
    val cs = MaterialTheme.colorScheme
    var editing by remember { mutableStateOf<Routine?>(null) }

    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        daySlots(habits, routines).forEach { slot ->
            SlotCard(slot, habits, items, onEdit = { editing = it }, onCalendar = { open("routine-cal:$it") }, onHabit = { open("habit:$it") })
        }
        AddRow("➕", "New routine", "Steps and habits you do together, at a time") {
            editing = newRoutine()
        }
    }
    editing?.let { r -> RoutineEditor(r, isNew = routines.none { it.id == r.id }) { editing = null } }
}

/** A habit's name and "Day 3/30 · Today: 1 × 10" (or "Completed today ✓"). */
@Composable
private fun HabitLine(h: Habit, items: List<LibraryItem>) {
    val today = LocalDate.now()
    val day = h.dayOf(today)
    val todayLine = if (today in h.done) "Completed today ✓" else h.stageOn(day)?.let { "Today: ${label(it)}" } ?: "Finished"
    Text(habitTitle(h, items), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    Text("Day ${day.coerceAtMost(h.totalDays)}/${h.totalDays} · $todayLine", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/**
 * One time of your day as a card ("8:00 · 3 to do"): everything set for then, as a list. A routine shows its
 * name (tap to edit) with its habits and steps under it; a habit of its own is a line (tap for its calendar).
 */
@Composable
private fun SlotCard(slot: Slot, habits: List<Habit>, items: List<LibraryItem>, onEdit: (Routine) -> Unit, onCalendar: (String) -> Unit, onHabit: (String) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val today = LocalDate.now()
    val total = slot.routines.size + slot.habits.size
    val done = slot.routines.count { routineDoneToday(it, habits, today) != null } + slot.habits.count { today in it.done }
    Column(card().padding(vertical = 12.dp)) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(slot.min?.let(::fmtMinute) ?: "Anytime", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(if (done == total) "✓ all done" else "${total - done} to do", style = MaterialTheme.typography.labelLarge, color = if (done == total) cs.primary else cs.onSurfaceVariant)
        }
        slot.routines.forEach { r ->
            val at = routineDoneToday(r, habits, today)
            val inside = routineSteps(r).filterIsInstance<HabitStep>().mapNotNull { s -> habits.firstOrNull { it.id == s.habitId && !it.ended } }
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    PicText("${r.emoji}  ${r.name}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    // One status for the whole routine instead of a line per habit.
                    val doneHabits = inside.count { today in it.done }
                    Text(
                        (routineDay(r, today)?.let { if (routineOver(r, today)) "${r.days} days finished · " else "Day $it of ${r.days} · " } ?: "") + when {
                            at != null -> "✓ done ${fmtMinute(at)}"
                            inside.isEmpty() -> "Pending · ${r.steps.size} steps"
                            // "0 of 1 done" over a list of six read as six steps, one done. It counts
                            // the stretches inside, so it says so.
                            else -> "Pending · $doneHabits of ${inside.size} ${if (inside.size == 1) "stretch" else "stretches"} done"
                        },
                        style = MaterialTheme.typography.bodySmall, color = if (at != null) cs.primary else cs.onSurfaceVariant,
                    )
                }
                IconButton({ onCalendar(r.id) }) { Icon(painterResource(R.drawable.ic_calendar), "${r.name} calendar", Modifier.size(20.dp), tint = cs.primary) }
                IconButton({ onEdit(r) }) { Icon(painterResource(R.drawable.ic_edit), "Edit ${r.name}", Modifier.size(20.dp), tint = cs.primary) }
            }
            routineSteps(r).forEach { st ->
                when (st) {
                    // ✓ or ○, the name and today's dose; the day count lives in the habit's calendar (tap).
                    is HabitStep -> inside.firstOrNull { it.id == st.habitId }?.let { h ->
                        val done = today in h.done
                        val dose = h.stageOn(h.planDay(today))?.let(::label)
                        Row(Modifier.fillMaxWidth().clickable(onClickLabel = "Open calendar") { onHabit(h.id) }.padding(start = 20.dp, end = 16.dp, top = 6.dp, bottom = 6.dp)) {
                            Text(if (done) "✓" else "○", Modifier.width(28.dp), color = if (done) cs.primary else cs.onSurfaceVariant)
                            Text(habitTitle(h, items).substringBefore(" · "), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                            if (!done && dose != null) Text(dose, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        }
                    }
                    is TextStep -> Row(Modifier.padding(start = 20.dp, end = 16.dp, top = 4.dp, bottom = 4.dp)) {
                        Text("•", Modifier.width(28.dp), color = cs.onSurfaceVariant)
                        Text(st.text, style = MaterialTheme.typography.bodyLarge)
                    }
                    // A timer step: the activity or library item it runs, and how long for.
                    is ActivityStep -> stepActivity(st.activityId).let { a ->
                        Row(Modifier.padding(start = 20.dp, end = 16.dp, top = 4.dp, bottom = 4.dp)) {
                            PicText("⏱", Modifier.width(28.dp), color = cs.onSurfaceVariant)
                            Text(a?.let { "${it.name} · ${it.quickMin ?: DEFAULT_ROUTINE_MIN} min" } ?: "Removed timer", style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        }
        slot.habits.forEach { h ->
            Column(Modifier.fillMaxWidth().clickable(onClickLabel = "Open calendar") { onHabit(h.id) }.padding(horizontal = 16.dp, vertical = 8.dp)) { HabitLine(h, items) }
        }
    }
}

/** A row at the bottom of the page: an icon, a title and a line under it. */
@Composable
private fun AddRow(icon: String, title: String, sub: String, enabled: Boolean = true, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(card().clickable(enabled, onClickLabel = title, onClick = onClick).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        PicText(icon, fontSize = 20.sp)
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        }
        if (enabled) Text("›", fontSize = 24.sp, color = cs.onSurfaceVariant)
    }
}

/** Where the form for a stretch of yours opens: a new one, or the one after the prefix. */
const val NEW_STRETCH = "new-stretch"
const val EDIT_STRETCH = "edit-stretch:"

/** Settings › Stretches: yours, with the way to make one, then the built-in ones; tap one to see it and add it to a routine ("plan:<id>"). */
@Composable
fun StretchesPage(open: (String) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val own by OwnStretches.all.collectAsState()
    val (yours, builtIn) = catalogue(own).partition { ownIdOf(it.id) != null }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionLabel("YOUR STRETCHES")
        yours.forEach { StretchRow(it, open) }
        Row(
            Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(16.dp)).dashedBorder(cs.outlineVariant)
                .clickable(onClickLabel = "Make your own stretch") { open(NEW_STRETCH) },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
        ) {
            Text("+", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = cs.secondary)
            Text("  Make your own", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = cs.onSurface)
        }
        SectionLabel("BUILT IN")
        builtIn.forEach { StretchRow(it, open) }
    }
}

@Composable
private fun StretchRow(e: CatalogEntry, open: (String) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(card().clickable(onClickLabel = "See the stretch") { open("plan:${e.id}") }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        StretchThumb(e, 72.dp)
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(e.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (e.blurb.isNotEmpty()) Text(e.blurb, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        Text("›", fontSize = 24.sp, color = cs.onSurfaceVariant)
    }
}

/** A stretch in a list: its movement, small. One without any gets a glyph, so the names still line up. */
@Composable
fun StretchThumb(e: CatalogEntry, size: Dp) {
    val own = OwnStretches.all.collectAsState().value.firstOrNull { ownDemo(it.id) == e.id }
    val still = own != null && own.figure.isEmpty() && own.clip.isEmpty()
    Box(Modifier.width(size), contentAlignment = Alignment.Center) {
        if (still) PicText("🤸", fontSize = 25.sp) else MovementDemo(e.demos.first(), size)
    }
}

/** A list row's background: full width, rounded, card colour. */
@Composable
private fun card(): Modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainer)

/**
 * A stretch in the catalogue: the movement and how to do it, then the routines it can go in. It never runs on
 * its own; its level is asked when it joins one, because that is a fact about your routine, not the stretch.
 */
@Composable
fun StretchScreen(entryId: String, onEdit: (String) -> Unit, onBack: () -> Unit) {
    val all by OwnStretches.all.collectAsState()
    val e = catalogue(all).firstOrNull { it.id == entryId } ?: return onBack()
    val own = all.firstOrNull { ownDemo(it.id) == entryId } // null: a built-in one, which can't be changed
    var deleting by remember { mutableStateOf(false) }
    if (deleting && own != null) DeleteStretchDialog(own) { deleting = false }
    val cs = MaterialTheme.colorScheme
    val routines by Routines.all.collectAsState()
    val habits by Habits.all.collectAsState()
    var editing by remember { mutableStateOf<Routine?>(null) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        ScreenBar(e.name, onBack = onBack, trailing = own?.let { s -> { RoundIcon(R.drawable.ic_edit, "Edit this stretch") { onEdit(s.id) } } })
        if (own == null) Text(e.blurb, color = cs.onSurfaceVariant) // yours has only the one text, shown below
        MovementDemo(e.demos.first(), 200.dp)
        // Later weeks' notes say what changes that week, which only means something inside a plan.
        e.notes.firstOrNull()?.takeIf { it.isNotBlank() }?.let {
            SectionLabel("HOW TO DO IT")
            Text(it, style = MaterialTheme.typography.bodyMedium)
        }
        SectionLabel("ADD IT TO A ROUTINE")
        Column(Modifier.padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            routines.filterNot { it.deleted }.forEach { r ->
                val inside = habits.any { h -> !h.ended && h.isFrom(e) && habitStep(h.id) in r.steps }
                AddRow(r.emoji, r.name, if (inside) "✓ Already in it" else routineSummary(r, null), enabled = !inside) { editing = r }
            }
            AddRow("➕", "New routine", "Start one with this stretch in it") { editing = newRoutine() }
            if (own != null) TextButton({ deleting = true }, colors = ButtonDefaults.textButtonColors(contentColor = cs.error)) { Text("Delete this stretch") }
        }
    }
    editing?.let { r -> RoutineEditor(r, isNew = routines.none { it.id == r.id }, adding = e) { editing = null } }
}

/** An empty routine for the form to fill in. */
private fun newRoutine() = Routine(
    java.util.UUID.randomUUID().toString().take(8), "⭐", "", listOf(""), null, emptyMap(), 0, days = DEFAULT_ROUTINE_DAYS,
)

@Composable
private fun SectionLabel(text: String) = Text(
    text, Modifier.padding(top = 20.dp, bottom = 8.dp), style = MaterialTheme.typography.labelSmall,
    fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
)
