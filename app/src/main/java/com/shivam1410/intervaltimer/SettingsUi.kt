package com.shivam1410.intervaltimer

import androidx.compose.runtime.getValue
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.unit.sp
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Card
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.clickable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.text.DateFormat
import java.util.Date

/**
 * Opened from the profile photo: four entries (Profile, Notifications, Toggl Track, Habits), each opening
 * its own page. Back goes to the list, then home; opened straight on a page ([start], e.g. Home's
 * "Add a habit"), back from that page goes home.
 */
@Composable
fun SettingsScreen(s: Settings, start: String = "", onBack: () -> Unit) {
    // Where a habit's calendar goes back to: it opens from Habits & routines and from Stretches, and
    // landing on the other one is a small, repeated disorientation.
    var habitBack by rememberSaveable { mutableStateOf("habits") }
    var sub by rememberSaveable { mutableStateOf(start) } // "", "profile", "notifications", "toggl", "calendar", "habits", "stretches", "openai", "plan:<id>", "habit:<id>"
    val own by OwnStretches.all.collectAsState()
    fun back() = when {
        sub.startsWith("plan:") || sub == NEW_STRETCH -> sub = "stretches"
        sub.startsWith(EDIT_STRETCH) -> sub = "plan:" + ownDemo(sub.removePrefix(EDIT_STRETCH))
        sub.startsWith("habit:") || sub.startsWith("routine-cal:") -> sub = habitBack
        sub.isEmpty() || sub == start -> onBack()
        else -> sub = ""
    }
    BackHandler { back() }
    // A catalogue stretch and a habit's calendar are full screens with their own back arrow.
    if (sub.startsWith("plan:")) return StretchScreen(sub.removePrefix("plan:"), onEdit = { sub = EDIT_STRETCH + it }) { back() }
    if (sub == NEW_STRETCH || sub.startsWith(EDIT_STRETCH)) {
        val id = sub.removePrefix(EDIT_STRETCH).takeIf { sub != NEW_STRETCH }
        return OwnStretchForm(id, onBack = { back() }) { sub = "plan:" + ownDemo(it) } // where it joins a routine
    }
    if (sub.startsWith("habit:")) return HabitCalendarScreen(sub.removePrefix("habit:")) { back() }
    if (sub.startsWith("routine-cal:")) return RoutineCalendarScreen(sub.removePrefix("routine-cal:")) { back() }
    val title = when (sub) { "profile" -> "Profile"; "notifications" -> "Alerts and cues"; "toggl" -> "Toggl Track"; "calendar" -> "Calendar"; "openai" -> "OpenAI"; "habits" -> "Habits & routines"; "stretches" -> "Stretches"; "icon" -> "Icons"; else -> "Settings" }
    // The boards give each page a quiet line saying what is on it, not just its name.
    val subtitle = when (sub) {
        "stretches" -> "${catalogue(own).size} to choose from"
        "habits" -> "Your day by time"
        "notifications" -> "Gong, lock screen, reminder, cues"
        else -> null
    }
    val cs = MaterialTheme.colorScheme

    val signedIn = Drive.profile.collectAsState().value != null
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        ScreenBar(title, subtitle, onBack = { back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            when (sub) {
                "profile" -> ProfilePage()
                "notifications" -> NotificationsPage(s)
                "toggl" -> TogglSection()
                "calendar" -> CalendarSection()
                "openai" -> OpenAiSection()
                "habits" -> HabitsPage { habitBack = "habits"; sub = it }
                "stretches" -> StretchesPage { habitBack = "stretches"; sub = it }
                "icon" -> IconsPage()
                else -> SettingsList { sub = it }
            }
            Box(Modifier.height(24.dp))
        }
        // Pinned to the bottom of the Profile page, in red: it's the one action here that takes something away.
        if (sub == "profile" && signedIn) OutlinedButton(
            { Drive.signOut() }, Modifier.fillMaxWidth().padding(bottom = 16.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = cs.error),
            border = BorderStroke(1.dp, cs.error),
        ) { Text("Sign out") }
    }
}

@Composable
private fun SettingsList(open: (String) -> Unit) {
    val p by Drive.profile.collectAsState()
    val toggl by TogglSync.connected.collectAsState()
    val c by Nudges.config.collectAsState()
    val s by Timer.settings.collectAsState()
    val cs = MaterialTheme.colorScheme
    Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // You first, then what you touch daily, then what the app talks to.
        Group {
        Entry(first = true, open = { open("profile") }) {
            Avatar(p, 48.dp)
            Column(Modifier.weight(1f).padding(start = 16.dp)) {
                Text(p?.displayName?.ifEmpty { null } ?: if (p == null) "Not signed in" else "Google account", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(syncLine(p), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
        }
        }
        Group("YOUR DAY") {
        val habits by Habits.all.collectAsState()
        val own by OwnStretches.all.collectAsState()
        Entry(first = true, open = { open("habits") }) {
            Glyph { Icon(painterResource(R.drawable.ic_calendar), null, Modifier.size(26.dp), tint = cs.primary) }
            Column(Modifier.weight(1f).padding(start = 16.dp)) {
                Text("Habits & routines", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                val n = habits.count { !it.ended }
                Text("Your day by time" + if (n > 0) " · $n habits" else "", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
        }
        Entry(open = { open("stretches") }) {
            Glyph { PicText("🤸", fontSize = 21.sp) }
            Column(Modifier.weight(1f).padding(start = 16.dp)) {
                Text("Stretches", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text("${catalogue(own).size} to add to a routine · make your own", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
        }
        }
        Group("WHEN IT SPEAKS") {
        Entry(first = true, open = { open("notifications") }) {
            Glyph { Icon(painterResource(R.drawable.ic_gong), null, Modifier.size(26.dp), tint = cs.primary) }
            Column(Modifier.weight(1f).padding(start = 16.dp)) {
                // The page it opens is called "Alerts and cues"; the row that opens it should say so.
                Text("Alerts and cues", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    listOfNotNull(if (s.gong) "Gong" else null, if (s.vibrate) "vibration" else null, if (s.reminder) "daily reminder" else null, if (c.enabled) "nudges" else null)
                        .joinToString(", ").replaceFirstChar { it.uppercase() }.ifEmpty { "All off" },
                    style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                )
            }
        }
        }
        Group("INTEGRATIONS") {
        Entry(first = true, open = { open("toggl") }) {
            Glyph { Icon(painterResource(R.drawable.ic_toggl), null, Modifier.size(32.dp), tint = Color.Unspecified) }
            Column(Modifier.weight(1f).padding(start = 16.dp)) {
                Text("Toggl Track", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(if (toggl) "Connected" else "Not connected", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
        }
        val hasKey by FigureAi.hasKey.collectAsState()
        Entry(open = { open("openai") }) {
            Glyph { Icon(painterResource(R.drawable.ic_openai), null, Modifier.size(26.dp), tint = cs.onSurface) }
            Column(Modifier.weight(1f).padding(start = 16.dp)) {
                Text("OpenAI", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(if (hasKey) "Draws figures for your stretches" else "No key", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
        }
        Entry(open = { open("calendar") }) {
            Glyph { CalendarPage(cs.primary) }
            Column(Modifier.weight(1f).padding(start = 16.dp)) {
                Text("Calendar", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(calendarLine(), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
        }
        }
        Group {
        val ctx = LocalContext.current
        Entry(first = true, open = { open("icon") }) {
            Glyph { AppIconPreview(AppIcons.current(ctx), 32) }
            Column(Modifier.weight(1f).padding(start = 16.dp)) {
                Text("Icons", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                val simple by IconStyle.simple.collectAsState()
                Text((if (simple) "Simple" else "Emoji") + " · " + APP_ICONS.firstOrNull { it.id == AppIcons.current(ctx) }?.label.orEmpty(), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
        }
        }
        Text(
            "Work day ${BuildConfig.VERSION_NAME}",
            Modifier.fillMaxWidth().padding(top = 16.dp),
            style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, textAlign = TextAlign.Center,
        )
    }
}

/**
 * Every row's leading glyph in the same slot, whatever it is — a vector, an emoji, a photo or the app's
 * own icon. Without it each one was its own size and the names below them never lined up.
 */
@Composable
private fun Glyph(content: @Composable () -> Unit) {
    Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) { content() }
}

/** One card holding the group's rows, divided — the board's shape, not a card each — under a small [label], if it needs one. */
@Composable
private fun Group(label: String? = null, content: @Composable () -> Unit) {
    val cs = MaterialTheme.colorScheme
    if (label != null) Text(
        label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold,
        letterSpacing = 1.sp, color = cs.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp, start = 4.dp, bottom = 9.dp),
    )
    Column(
        Modifier.padding(top = if (label == null) 8.dp else 0.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(cs.surface)
            .border(1.dp, cs.outlineVariant, RoundedCornerShape(16.dp)),
    ) { content() }
}

/** A tappable card row with a › at the end. */
@Composable
private fun Entry(first: Boolean = false, open: () -> Unit, content: @Composable RowScope.() -> Unit) {
    Column {
        if (!first) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(Modifier.fillMaxWidth().clickable(onClick = open).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            content()
            Text("›", fontSize = 24.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun syncLine(p: Drive.Profile?) = when {
    p == null -> "Sign in to back up history to your Google Drive"
    p.lastSync == 0L -> "Not synced yet"
    else -> "Last synced " + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(p.lastSync))
}

/** Account, Drive sync, app updates; sign out at the bottom. */
@Composable
private fun ProfilePage() {
    val p by Drive.profile.collectAsState()
    val status by Drive.status.collectAsState()
    val update by Updater.ready.collectAsState()
    val ctx = LocalContext.current
    val activity = ctx as? MainActivity
    val cs = MaterialTheme.colorScheme

    Section("ACCOUNT") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(p, 56.dp)
            Column(Modifier.weight(1f).padding(start = 16.dp)) {
                Text(p?.displayName?.ifEmpty { null } ?: if (p == null) "Not signed in" else "Google account", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                p?.email?.takeIf { it.isNotEmpty() }?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant) }
            }
        }
        if (p == null) Button({ activity?.signIn() }) { Text("Sign in with Google") }
    }
    if (p != null) Section("SYNC") {
        // The button belongs beside the line it acts on, as the update row below it has it.
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(syncLine(p), style = MaterialTheme.typography.bodyMedium)
                if (status.isNotEmpty()) Text(status, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
            Button({ Drive.sync() }) { Text("Sync now") }
        }
    }
    Section("APP UPDATES") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Work day", style = MaterialTheme.typography.titleMedium)
                Text("Version ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
            val checking by Updater.checking.collectAsState()
            val downloading = Updater.progress.collectAsState().value
            when {
                update != null -> Button({ Updater.install(ctx) }) { Text("Install $update") }
                checking && downloading == null -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text("  Checking…", color = cs.onSurfaceVariant)
                }
                downloading == null -> FilledTonalButton({ Updater.check(ctx, manual = true) }) { Text("Check for updates") }
            }
        }
        Updater.progress.collectAsState().value?.let { (tag, p) -> UpdateProgress(tag, p) }
    }
}

/** Gong / vibration / volume, lock screen, daily reminder, Instagram & YouTube nudges. */
@Composable
private fun NotificationsPage(s: Settings) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    fun set(f: Settings.() -> Settings) = Timer.saveSettings(s.f())

        Section("ALERTS") {
            Toggle(R.drawable.ic_gong, "Gong", s.gong) { v -> set { copy(gong = v) } }
            Toggle(R.drawable.ic_vibrate, "Vibration", s.vibrate) { v -> set { copy(vibrate = v) } }
            Text("Volume ${s.volume}%", style = MaterialTheme.typography.bodyMedium)
            Slider(s.volume.toFloat(), { v -> set { copy(volume = v.toInt()) } }, valueRange = 10f..100f)
        }

        Section("LOCK SCREEN") {
            val nm = ctx.getSystemService(android.app.NotificationManager::class.java)
            val allowed = nm.canUseFullScreenIntent()
            Toggle(R.drawable.ic_lock, "Show phase changes on the lock screen", s.lockPage) { v -> set { copy(lockPage = v) } }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    when {
                        !s.lockPage -> "Off · phase changes only show as a normal alert"
                        allowed -> "Black-and-white, display only · screen on ~12 s per change"
                        else -> "Android needs your OK for full-screen alerts"
                    },
                    Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                )
                if (s.lockPage && !allowed) FilledTonalButton({
                    ctx.startActivity(
                        android.content.Intent(android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, android.net.Uri.parse("package:${ctx.packageName}"))
                    )
                }) { Text("Allow") }
            }
        }

        Section("DAILY REMINDER") {
            Toggle(R.drawable.ic_gong, "Remind me to start the ${s.cycles} × ${s.workMin}:${s.breakMin}", s.reminder) { v -> set { copy(reminder = v) } }
            if (s.reminder) Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (s.reminderMin == null) "Every day at the start of your hours" else "Every day at",
                    Modifier.weight(1f),
                )
                val cal = java.util.Calendar.getInstance().apply {
                    set(java.util.Calendar.HOUR_OF_DAY, s.nudgeMin / 60); set(java.util.Calendar.MINUTE, s.nudgeMin % 60)
                }
                FilledTonalButton({
                    android.app.TimePickerDialog(
                        ctx, { _, h, m -> set { copy(reminderMin = (h * 60 + m).takeIf { it != workStart }) } },
                        s.nudgeMin / 60, s.nudgeMin % 60, android.text.format.DateFormat.is24HourFormat(ctx),
                    ).show()
                }) { Text(DateFormat.getTimeInstance(DateFormat.SHORT).format(cal.time)) }
            }
        }

        CuesSection()
        NudgeSection()
}
