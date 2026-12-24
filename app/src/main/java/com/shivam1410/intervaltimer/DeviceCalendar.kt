package com.shivam1410.intervaltimer

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.database.Cursor
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.CalendarContract.Attendees
import android.provider.CalendarContract.Calendars
import android.provider.CalendarContract.Events
import android.provider.CalendarContract.Instances
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** A calendar synced to this phone. [visible]: it is showing in the phone's own calendar app. */
data class PhoneCalendar(val id: Long, val name: String, val account: String, val color: Int, val visible: Boolean)

/** One happening of a calendar event ([id] is the event's, shared by its repeats). */
data class DayEvent(
    val id: Long, val calendarId: Long, val title: String, val calendar: String, val color: Int,
    val begin: Long, val end: Long, val allDay: Boolean, val declined: Boolean,
)

/** What of [events] belongs on [date]. All-day ones have no place in a day told by the clock. */
fun eventsOn(events: List<DayEvent>, date: LocalDate, zone: ZoneId, picked: Set<Long>): List<DayEvent> = events.filter { e ->
    val from = date.startOf(zone)
    !e.allDay && !e.declined && e.calendarId in picked && e.begin < date.plusDays(1).startOf(zone) && (e.end > from || e.begin >= from)
}

fun DayEvent.minuteOn(date: LocalDate, zone: ZoneId): Int = when {
    begin < date.startOf(zone) -> 0
    else -> Instant.ofEpochMilli(begin).atZone(zone).let { it.hour * 60 + it.minute }
}

fun DayEvent.over(now: Long) = end <= now

/** Ticked the first time you turn it on; a calendar that turns up later waits to be ticked. */
fun firstPick(calendars: List<PhoneCalendar>): Set<Long> = calendars.filter { it.visible }.map { it.id }.toSet()

/** What an event is, going by its title: the first line with a word in it wins. Meetings of
 * every kind (calls, standups, 1:1s, interviews) are left out on purpose: they keep the date. */
private val PICTURES = listOf(
    "🎂" to "birthday|anniversary",
    "✈️" to "flight|airport|travel|trip",
    "🩺" to "doctor|dentist|clinic|hospital|checkup|check-up",
    "🎨" to "painting|art",
    "🎵" to "music|song|guitar|piano|singing|concert",
    // What the app has a timer for keeps the timer's picture.
    activity("sketch").emoji to "sketch|sketching|drawing",
    activity("walk").emoji to "walk|walking",
    activity("read").emoji to "read|reading|book club",
    activity("meditation").emoji to "meditation|meditate",
    activity("breathing").emoji to "breathing|breathwork",
    "💤" to "nap|power nap",
    activity("stretch").emoji to "stretch|stretches|stretching|yoga|pilates",
    activity("exercise").emoji to "exercise",
    "🏋️" to "gym|workout",
    "🍳" to "breakfast|brunch",
    "🍛" to "lunch",
    "🍲" to "dinner|supper",
    "🍪" to "snack",
    "☕" to "coffee|tea|chai",
    "🎉" to "(?<!third[ -])party|celebration",
    "🗺️" to "planning|grooming|refinement|roadmap",
    "🖥️" to "demo|presentation|townhall|town hall|all hands|all-hands",
    "🔍" to "review|retro|retrospective",
    "🎓" to "training|workshop|webinar|class|course",
    "🎧" to "focus|focus time|deep work",
).map { (picture, words) -> picture to Regex("(?<![\\p{L}\\p{N}])(?:$words)s?(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE) }

/** Every picture an event can get. */
val EVENT_PICTURES = PICTURES.map { it.first }

/** Null: the title doesn't say, and the page shows the date. */
fun eventPicture(title: String): String? = PICTURES.firstOrNull { (_, words) -> words.containsMatchIn(title) }?.first

private fun LocalDate.startOf(zone: ZoneId) = atStartOfDay(zone).toInstant().toEpochMilli()

/**
 * The calendars already on this phone, read only. Events are shown and forgotten: nothing here stores, syncs or
 * sends them. What you picked stays on this phone (backup_rules.xml), as the ids mean nothing on another.
 */
object DeviceCalendar {
    private lateinit var app: Context
    private val prefs get() = app.getSharedPreferences("calendar", Context.MODE_PRIVATE)

    private val _on = MutableStateFlow(false)
    val on: StateFlow<Boolean> = _on
    private val _picked = MutableStateFlow(emptySet<Long>())
    val picked: StateFlow<Set<Long>> = _picked

    fun init(ctx: Context) {
        app = ctx.applicationContext
        _on.value = prefs.getBoolean("on", false)
        _picked.value = prefs.getStringSet("picked", null).orEmpty().mapNotNull { it.toLongOrNull() }.toSet()
    }

    fun allowed() = app.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    suspend fun turnOn() {
        if (!prefs.contains("picked")) calendars()?.let { pick(firstPick(it)) }
        setOn(true)
    }

    fun turnOff() = setOn(false)

    private fun setOn(v: Boolean) {
        prefs.edit().putBoolean("on", v).apply()
        _on.value = v
    }

    fun pick(ids: Set<Long>) {
        prefs.edit().putStringSet("picked", ids.map { it.toString() }.toSet()).apply()
        _picked.value = ids
    }

    /** Null: they could not be read. */
    suspend fun calendars(): List<PhoneCalendar>? = read(
        Calendars.CONTENT_URI,
        arrayOf(Calendars._ID, Calendars.CALENDAR_DISPLAY_NAME, Calendars.ACCOUNT_NAME, Calendars.CALENDAR_COLOR, Calendars.VISIBLE),
        "${Calendars.ACCOUNT_NAME}, ${Calendars.CALENDAR_DISPLAY_NAME}",
    ) { PhoneCalendar(it.getLong(0), it.getString(1).orEmpty().ifBlank { "Calendar" }, it.getString(2).orEmpty(), it.getInt(3), it.getInt(4) == 1) }

    suspend fun eventsOn(date: LocalDate, picked: Set<Long>): List<DayEvent> {
        val zone = ZoneId.systemDefault()
        val uri = Instances.CONTENT_URI.buildUpon()
            .let { ContentUris.appendId(it, date.startOf(zone)) }
            .let { ContentUris.appendId(it, date.plusDays(1).startOf(zone)) }.build()
        val columns = arrayOf(
            Instances.EVENT_ID, Instances.CALENDAR_ID, Instances.TITLE, Instances.CALENDAR_DISPLAY_NAME, Instances.BEGIN,
            Instances.END, Instances.ALL_DAY, Instances.SELF_ATTENDEE_STATUS, Instances.STATUS, Instances.CALENDAR_COLOR,
        )
        val all = read(uri, columns, Instances.BEGIN) {
            DayEvent(
                it.getLong(0), it.getLong(1), it.getString(2).orEmpty().ifBlank { "(No title)" }, it.getString(3).orEmpty(), it.getInt(9),
                it.getLong(4), it.getLong(5), it.getInt(6) == 1,
                it.getInt(7) == Attendees.ATTENDEE_STATUS_DECLINED || (!it.isNull(8) && it.getInt(8) == Events.STATUS_CANCELED),
            )
        }
        return eventsOn(all.orEmpty(), date, zone, picked)
    }

    /** Says when something in the phone's calendars changed, for as long as it is collected. */
    fun changes(): Flow<Unit> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(self: Boolean) { trySend(Unit) }
        }
        app.contentResolver.registerContentObserver(android.provider.CalendarContract.CONTENT_URI, true, observer)
        awaitClose { app.contentResolver.unregisterContentObserver(observer) }
    }.buffer(Channel.CONFLATED)

    private suspend fun <T> read(uri: Uri, columns: Array<String>, order: String, row: (Cursor) -> T): List<T>? = withContext(Dispatchers.IO) {
        if (!allowed()) return@withContext null
        try {
            app.contentResolver.query(uri, columns, null, null, order)?.use { c -> buildList { while (c.moveToNext()) add(row(c)) } }
        } catch (e: SecurityException) { // taken back between the check and the read
            Log.w("DeviceCalendar", "not allowed to read calendars", e)
            null
        } catch (e: android.database.sqlite.SQLiteException) { // a phone maker's own calendar store without one of these columns
            Log.w("DeviceCalendar", "could not read calendars", e)
            null
        } catch (e: IllegalArgumentException) {
            Log.w("DeviceCalendar", "could not read calendars", e)
            null
        }
    }
}
