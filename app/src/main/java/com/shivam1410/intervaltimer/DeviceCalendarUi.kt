package com.shivam1410.intervaltimer

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import java.time.LocalDate

/** [read] again whenever the screen comes back, a calendar on the phone changes or one of [keys] does. */
@Composable
private fun <T> rememberFromCalendar(initial: T, vararg keys: Any?, read: suspend () -> T): State<T> {
    val owner = LocalLifecycleOwner.current
    return produceState(initial, owner, *keys) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            value = read()
            if (DeviceCalendar.allowed()) DeviceCalendar.changes().collect { value = read() }
        }
    }
}

/** The calendar events of [date], from the calendars you picked; none while it is off. */
@Composable
internal fun rememberEvents(date: LocalDate): List<DayEvent> {
    val on by DeviceCalendar.on.collectAsState()
    val picked by DeviceCalendar.picked.collectAsState()
    return rememberFromCalendar(emptyList(), date, on, picked) { if (on) DeviceCalendar.eventsOn(date, picked) else emptyList() }.value
}

internal fun openEvent(ctx: Context, e: DayEvent) {
    val intent = Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, e.id))
        .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, e.begin).putExtra(CalendarContract.EXTRA_EVENT_END_TIME, e.end)
    try {
        ctx.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(ctx, "No calendar app to open it in", Toast.LENGTH_SHORT).show()
    }
}

/**
 * A page off a tear-off calendar, [color] along its top: today's date, or [picture]. Sized in dp, text too: it is a
 * picture of a page, and one that grew with the font setting would spill out of its slot.
 */
@Composable
internal fun CalendarPage(color: Color, picture: String? = null) {
    val size = with(LocalDensity.current) { 12.dp.toSp() }
    Column(
        Modifier.size(24.dp).clip(RoundedCornerShape(5.dp)).background(Color(0xFFFAFBFD)).clearAndSetSemantics {},
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().height(6.dp).background(color))
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            Text(
                picture ?: History.today().dayOfMonth.toString(), color = Color(0xFF15171E), fontSize = size, lineHeight = size,
                fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false,
            )
        }
    }
}

/** A calendar's colour as Android gives it, which can come without its alpha. */
internal fun calendarColor(argb: Int) = Color(argb).copy(alpha = 1f)

/** What the Settings row says under "Calendar". */
@Composable
internal fun calendarLine(): String {
    val on by DeviceCalendar.on.collectAsState()
    val picked by DeviceCalendar.picked.collectAsState()
    val allowed by rememberFromCalendar(true) { DeviceCalendar.allowed() }
    return when {
        !on -> "Off"
        !allowed -> "Needs your OK to read calendars"
        else -> "Events in your day" + if (picked.isEmpty()) " · none picked" else ""
    }
}

/** Settings: show the phone's calendar events in "The day", and which calendars they come from. */
@Composable
fun CalendarSection() {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val on by DeviceCalendar.on.collectAsState()
    val picked by DeviceCalendar.picked.collectAsState()
    var refused by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        refused = !ok
        if (ok) scope.launch { DeviceCalendar.turnOn() }
    }
    val allowed by rememberFromCalendar(true) { DeviceCalendar.allowed() }

    Section("YOUR DAY") {
        Toggle(R.drawable.ic_calendar, "Show calendar events", on) { v ->
            when {
                !v -> DeviceCalendar.turnOff()
                DeviceCalendar.allowed() -> scope.launch { DeviceCalendar.turnOn() }
                else -> ask.launch(Manifest.permission.READ_CALENDAR)
            }
        }
        Text(
            "Today's events, in The day on Home; all-day ones are left out. They are only read, never changed, and don't leave this phone.",
            style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
        )
        if (!allowed && (on || refused)) {
            Text("Android isn't letting the app read your calendars. Allow it under Permissions › Calendar.", style = MaterialTheme.typography.bodySmall, color = cs.error)
            FilledTonalButton({
                ctx.startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}")))
            }) { Text("Open app settings") }
        }
    }
    if (!on || !allowed) return

    val calendars = rememberFromCalendar<List<PhoneCalendar>?>(emptyList(), on) { DeviceCalendar.calendars() }.value
    calendars.orEmpty().groupBy { it.account }.forEach { (account, list) ->
        Section(account) {
            list.forEach { c -> CalendarRow(c, c.id in picked) { v -> DeviceCalendar.pick(if (v) picked + c.id else picked - c.id) } }
        }
    }
    Text(
        when {
            calendars == null -> "Your calendars couldn't be read."
            calendars.isEmpty() -> "No calendars on this phone yet. Add an account in Android's settings."
            else -> "Missing one? Turn on its sync in your calendar app."
        },
        Modifier.padding(top = 12.dp, start = 4.dp), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
    )
}

@Composable
private fun CalendarRow(c: PhoneCalendar, ticked: Boolean, onTick: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(ticked, role = Role.Checkbox, onValueChange = onTick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(12.dp).clip(CircleShape).background(calendarColor(c.color)))
        Text(c.name, Modifier.weight(1f).padding(horizontal = 14.dp))
        Checkbox(ticked, null)
    }
}
