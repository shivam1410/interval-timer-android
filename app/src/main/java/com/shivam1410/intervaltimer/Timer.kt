package com.shivam1410.intervaltimer

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import kotlinx.coroutines.flow.MutableStateFlow
import java.text.DateFormat
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.util.Date

enum class Cue(val sound: String) { BREAK("gong"), WORK("gong_double"), DONE("gong_long"), SOFT("bell"), OVER("gong") }

/**
 * Side-effect boundary: persists the session, arms the next AlarmManager wake-up,
 * posts the notification and drives the sound service. Nothing ticks in the background.
 */
object Timer {
    private const val TAG = "Timer"
    const val NOTIF_ID = 1
    private const val ALERT_ID = 2
    private const val CH_STATUS = "status"
    // "phase" replaced "alert": channel settings are frozen once created, and this one needs a (silent) sound.
    private const val CH_ALERT = "phase"
    private const val REMINDER_ID = 3
    private const val CH_REMINDER = "reminder"

    val session = MutableStateFlow(Session())
    val settings = MutableStateFlow(Settings())
    /** Ambient loop played from home with no session running; null = silent. */
    val ambient = MutableStateFlow<String?>(null)
    /** One-off scheduled start of the workday (epoch ms), or null. Fires once, then clears itself. */
    val scheduledAt = MutableStateFlow<Long?>(null)
    /**
     * Hours for one day only: "today I start at eleven" without rewriting the hours you keep. Stored with
     * the date it belongs to, so tomorrow goes back to your own shape without you having to undo anything.
     */
    /** Cycles chosen for the run in progress; null = everything your hours hold. A late start fits fewer. */
    private var dayCycles: Int? = null

    /** The shortened count belongs to the run that chose it: once nothing is running, the whole day is back. */
    private val planCycles get() = (if (session.value.idle) null else dayCycles) ?: settings.value.cycles
    val plan get() = session.value.let { s -> s.quick?.let { quickPlan(it, s.quickMin) } } ?: plan(settings.value, planCycles)

    private lateinit var app: Context
    private val prefs get() = app.getSharedPreferences("state", Context.MODE_PRIVATE)

    fun init(ctx: Context) {
        app = ctx.applicationContext
        settings.value = loadSettings()
        dayCycles = prefs.getInt("dayCycles", -1).takeIf { it > 0 }
        session.value = prefs.run {
            Session(getInt("index", -1), getLong("endsAt", 0), getLong("pausedLeft", 0), getLong("startedAt", 0), getLong("finishedAt", 0),
                getLong("phaseMs", 0), getLong("bonus", 0),
                getLong("workMs", 0), getLong("breakMs", 0), getInt("cycles_done", 0), getString("quick", null),
                getInt("quickMin", -1).takeIf { it > 0 }, getString("forRoutine", null),
                runFrom = getLong("runFrom", 0), log = decodeSegments(getString("log", null)), act = getString("act", "").orEmpty())
        }
        prefs.edit().remove("ambientStart").apply() // a fresh process isn't playing ambient
        // Session saved by a version before the day graph: start its log from now rather than from 1970.
        if (session.value.running(plan) && session.value.runFrom == 0L) session.value = session.value.copy(runFrom = now())
        if (!session.value.running(plan)) resetFixedActivity()
        val nm = app.getSystemService(NotificationManager::class.java)
        // The gong and vibration are played by SoundService; channels add no audible sound of their own.
        // Status stays visible (not "Silent"); alerts pop up once per phase change.
        nm.createNotificationChannel(
            NotificationChannel(CH_STATUS, "Current phase", NotificationManager.IMPORTANCE_DEFAULT).apply {
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            }
        )
        // A channel with no sound makes Android treat phase alerts as silent, and silent alerts never
        // launch their full-screen (lock-screen) page. Half a second of silence keeps them "alerting"
        // without adding any noise; the audible gong is still SoundService's job.
        nm.createNotificationChannel(
            NotificationChannel(CH_ALERT, "Phase changes", NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(
                    android.net.Uri.parse("android.resource://${app.packageName}/${R.raw.silence}"),
                    android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION_EVENT).build(),
                )
                enableVibration(false)
                setShowBadge(false)
            }
        )
        nm.deleteNotificationChannel("alert") // old soundless channel from ≤ v1.5.0
        nm.createNotificationChannel(NotificationChannel(CH_REMINDER, "Daily start reminder", NotificationManager.IMPORTANCE_HIGH))
        armReminder()
        scheduledAt.value = prefs.getLong("scheduledAt", 0).takeIf { it > now() }
        armScheduled()
    }

    /** Re-armed on every process start (boot, update, app open), each time it fires, and when its setting changes. */
    private fun armReminder() {
        val pi = PendingIntent.getBroadcast(app, 1, Intent(app, Receiver::class.java).setAction(Receiver.REMINDER), PendingIntent.FLAG_IMMUTABLE)
        val am = app.getSystemService(AlarmManager::class.java)
        val s = settings.value
        if (s.reminder) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextDaily(now(), s.nudgeMin), pi) else am.cancel(pi)
    }

    private fun scheduledIntent() =
        PendingIntent.getBroadcast(app, 2, Intent(app, Receiver::class.java).setAction(Receiver.START_AT), PendingIntent.FLAG_IMMUTABLE)

    /** Re-armed on every process start too: alarms don't survive a reboot. A time already past is dropped. */
    private fun armScheduled() {
        val am = app.getSystemService(AlarmManager::class.java)
        val at = scheduledAt.value
        if (at != null) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, scheduledIntent()) else am.cancel(scheduledIntent())
    }

    /** Home's "Start at": [at] is a whole hour; null cancels. */
    fun scheduleStart(at: Long?) {
        scheduledAt.value = at
        prefs.edit().putLong("scheduledAt", at ?: 0).apply()
        armScheduled()
    }

    /** The scheduled hour arrived: start the workday as set up on home, unless something is already running. */
    fun startScheduled() {
        scheduleStart(null)
        if (session.value.idle) start()
    }

    /** Daily nudge (10:00 by default) to start the 8-hour 50:10 workday, unless something is already running. */
    fun remind() {
        armReminder()
        if (!settings.value.reminder || !session.value.idle || scheduledAt.value != null) return
        val st = settings.value
        app.getSystemService(NotificationManager::class.java).notify(
            REMINDER_ID,
            Notification.Builder(app, CH_REMINDER)
                .setSmallIcon(R.drawable.ic_gong)
                .setContentTitle("Time to start your workday")
                .setContentText("${fmtMinute(st.workStart)} — ${fmtMinute(st.workEnd)} · ${st.cycles} × ${st.workMin}:${st.breakMin}")
                .setContentIntent(openApp)
                .setAutoCancel(true)
                .addAction(action(Receiver.START_DAY, "Start"))
                .build(),
        )
    }

    /** Reminder's Start button: switch to the Workday preset and go. */
    fun startWorkday() {
        val p = PRESETS[0]
        saveSettings(settings.value.copy(workMin = p.work, breakMin = p.brk, custom = false))
        start()
    }

    /** Home-screen ambient tile; null stops it. Ignored while a session runs (it has its own music). */
    fun playAmbient(id: String?) {
        if (!session.value.idle) return
        setAmbient(id)
        commit(session.value, null)
    }

    /**
     * Home ambient listening is logged per day (History.addAmbient), separate from break time: it
     * plays in the background. A run cut short by the app being killed has no known end and is dropped.
     */
    private fun setAmbient(id: String?) {
        val was = ambient.value
        if (was == null && id != null) prefs.edit().putLong("ambientStart", now()).apply()
        if (was != null && id == null) {
            prefs.getLong("ambientStart", 0).takeIf { it > 0 }?.let { History.addAmbient(it, now()) }
            prefs.edit().remove("ambientStart").apply()
        }
        ambient.value = id
    }

    fun saveSettings(s: Settings) {
        val old = settings.value
        settings.value = s
        prefs.edit().apply {
            putInt("workMin", s.workMin); putInt("breakMin", s.breakMin); putInt("prepMin", s.prepMin)
            putInt("workStart", s.workStart); putInt("workEnd", s.workEnd)
            putString("activity", s.activity); putString("focusSound", s.focusSound)
            putBoolean("gong", s.gong); putBoolean("vibrate", s.vibrate); putInt("volume", s.volume)
            putBoolean("custom", s.custom); putBoolean("lockPage", s.lockPage)
            putBoolean("reminder", s.reminder); putInt("reminderMin", s.reminderMin ?: -1)
        }.apply()
        if (s.reminder != old.reminder || s.nudgeMin != old.nudgeMin) armReminder()
    }

    private fun loadSettings() = Settings().let { d ->
        prefs.run {
            Settings(
                workMin = getInt("workMin", d.workMin),
                breakMin = getInt("breakMin", d.breakMin),
                prepMin = getInt("prepMin", d.prepMin),
                // Upgrading from a stored cycle count: keep the day the same length it was.
                workStart = getInt("workStart", d.workStart),
                workEnd = getInt("workEnd", -1).takeIf { it >= 0 }
                    ?: oldEnd(getInt("workStart", d.workStart), getInt("cycles", 8), getInt("workMin", d.workMin), getInt("breakMin", d.breakMin)),
                activity = (getString("activity", d.activity) ?: d.activity),
                focusSound = (getString("focusSound", d.focusSound) ?: d.focusSound),
                gong = getBoolean("gong", d.gong),
                vibrate = getBoolean("vibrate", d.vibrate),
                volume = getInt("volume", d.volume),
                custom = getBoolean("custom", d.custom),
                lockPage = getBoolean("lockPage", d.lockPage),
                reminder = getBoolean("reminder", d.reminder),
                reminderMin = getInt("reminderMin", -1).takeIf { it >= 0 },
            )
        }
    }

    private fun now() = System.currentTimeMillis()

    /** [cycles] shortens the run to what still fits before your hours end; null runs the whole day. */
    fun start(cycles: Int? = null) {
        if (scheduledAt.value != null) scheduleStart(null)
        resetFixedActivity()
        setAmbient(null)
        app.getSystemService(NotificationManager::class.java).cancel(REMINDER_ID)
        dayCycles = cycles
        prefs.edit().putInt("dayCycles", cycles ?: -1).apply()
        commit(start(plan(settings.value, cycles ?: settings.value.cycles), now()), Cue.WORK)
    }

    /**
     * NSDR / nap / stretch (20 min) are chosen for one break only; every new break starts back on a
     * regular activity, so the workday's planned end time isn't stretched by the last pick.
     */
    private fun resetFixedActivity() {
        if (activity(settings.value.activity).minutes != null) saveSettings(settings.value.copy(activity = "breathing"))
    }

    /**
     * One gong on its own, with no session and no music: a routine's step bell, and its last-step gong.
     * [SoundService] honours the gong and vibration settings and stops itself again.
     */
    fun ping(cue: Cue) {
        try {
            app.startForegroundService(Intent(app, SoundService::class.java).putExtra("cue", cue.sound))
        } catch (e: IllegalStateException) {
            Log.w(TAG, "Sound service not started", e)
        }
    }

    /** One-off activity timer from home (NSDR, stretch, walk…): soft bell now, long gong at the end. */
    /**
     * [minutes]: a length this one run should take, when a routine step asked for its own.
     * [forRoutine]: the routine this timer is, when it is a routine of one timer step.
     */
    fun startQuick(id: String, minutes: Int? = null, forRoutine: String? = null) {
        setAmbient(null)
        commit(
            start(quickPlan(id, minutes), now()).copy(quick = id, quickMin = minutes, forRoutine = forRoutine),
            Cue.SOFT,
        )
    }
    fun pause() = commit(pause(plan, session.value, now()), null)
    fun resume() = commit(resume(session.value, now()), null)
    fun skip() {
        val s = session.value
        val next = skip(plan, s, now())
        commit(next, cueFor(s, next))
    }
    /** Ends the day early; whatever was done so far still goes into history. */
    fun stop() {
        val s = session.value
        if (s.running(plan)) {
            History.record(s.startedAt, credit(plan, close(plan, s, now()), now()))
            // The routine this timer was: finishing the walk is finishing the routine.
            s.forRoutine?.let { Routines.finish(it) }
        }
        commit(Session(), null)
        // A walk Strava is recording: its record screen comes up so Pause and Finish are one tap away.
        Strava.openRecording(app, s.quick)
        // Ending a workday early still gets its end-of-day cue ("Write tomorrow's first task · Close the laptop").
        if (s.running(plan) && s.quick == null) endCue(Cues.lists.value)?.let { line ->
            app.getSystemService(NotificationManager::class.java).notify(
                ALERT_ID,
                Notification.Builder(app, CH_ALERT).setSmallIcon(R.drawable.ic_gong).setContentTitle("Workday ended")
                    .setContentText("👉 $line").setStyle(Notification.BigTextStyle().bigText("👉 $line"))
                    .setContentIntent(openApp).setAutoCancel(true).setGroup("phase-alert").build(),
            )
        }
    }
    /** Ends without saving anything to History (or Toggl). */
    fun discard() {
        val s = session.value
        TogglSync.discard(s.startedAt)
        commit(Session(), null)
        // Throwing the timer away doesn't throw away the recording Strava is still making: the walk
        // you abandoned would otherwise keep the GPS on with nothing on screen to say so.
        Strava.openRecording(app, s.quick)
    }

    /** The notification's End, when it had to come through the app so Strava could be brought up. */
    fun handle(intent: Intent) {
        if (intent.action != Receiver.END) return
        // Cleared, or a task restored from recents replays it and ends whatever is running by then.
        intent.action = null
        stop()
    }

    /** In-session choices: switch the break activity or focus music right now, or lengthen this break. */
    fun chooseActivity(id: String) {
        val s = session.value
        val before = plan
        saveSettings(settings.value.copy(activity = id))
        // NSDR / power nap are 20 min: if the activity is already running, stretch or shrink it now.
        // The stretch so far is closed under the old activity, so History credits each one its own time.
        val after = s.takeIf { it.running(before) && before[it.index].kind == Kind.ACTIVITY }?.let { resize(close(before, it, now()), plan[it.index].ms - before[it.index].ms) } ?: s
        if (after.running(plan)) commit(after, null)
    }
    fun chooseFocus(id: String) = choose(settings.value.copy(focusSound = id))
    /** +10 min: lengthens a break, or restarts a 10-min countdown from overtime (work or break). */
    fun extendBreak() = commit(extend(plan, session.value, 10 * MIN, now()), null)

    private fun choose(s: Settings) {
        saveSettings(s)
        if (session.value.running(plan)) commit(session.value, null)
    }

    private val chosen get() = activity(session.value.quick ?: settings.value.activity)

    /** Alarm fired, device booted, or app opened: settle into whatever phase "now" is. */
    /** [resumeSound]: after an app update, start the focus/activity music again (the update stopped it). */
    fun sync(playCue: Boolean, resumeSound: Boolean = playCue) {
        val before = session.value
        if (!before.running(plan)) return
        val t = now()
        var after = catchUp(plan, before, t)
        var cue = cueFor(before, after)
        // Reaching 0 on work or a break activity doesn't advance: one "time's up" gong + alert, then it counts up.
        if (overtimeMs(plan, after, t) != null && !after.overAlerted) {
            after = after.copy(overAlerted = true)
            cue = Cue.OVER
        }
        // Nothing changed: skip (the UI's per-second check lands here during overtime). Boot/update
        // (playCue = false) still re-commits, because the system dropped our alarm.
        if (after == before && playCue) return
        commit(after, if (playCue) cue else null, restartSound = resumeSound)
    }

    private fun cueFor(before: Session, after: Session): Cue? = when {
        after.index == before.index -> null
        after.done(plan) -> Cue.DONE
        plan[after.index].kind == Kind.WORK -> Cue.WORK
        plan[after.index].kind == Kind.PREP || plan[before.index].kind == Kind.WORK -> Cue.BREAK
        else -> Cue.SOFT // prep -> activity
    }

    /** The break activity running in [s] (labels its stretches in History), or "". */
    private fun actFor(s: Session): String {
        val pl = s.quick?.let { quickPlan(it, s.quickMin) } ?: plan(settings.value, planCycles)
        return if (s.running(pl) && pl[s.index].kind == Kind.ACTIVITY) activity(s.quick ?: settings.value.activity).id else ""
    }

    private fun commit(next: Session, cue: Cue?, restartSound: Boolean = true) {
        if (cue == Cue.WORK && next.quick == null) resetFixedActivity()
        val s = next.copy(act = actFor(next))
        // Alerts (heads-up + lock-screen page) are for phase changes, not for the moment you press Start.
        val transition = session.value.running(plan)
        if (s.done(plan) && session.value.running(plan)) {
            History.record(s.startedAt, s)
            s.forRoutine?.let { Routines.finish(it) } // ran to the end on its own
        }
        session.value = s
        TogglSync.onSession(plan, s, chosen)
        prefs.edit().putInt("index", s.index).putLong("endsAt", s.endsAt).putLong("pausedLeft", s.pausedLeft)
            .putLong("startedAt", s.startedAt).putLong("finishedAt", s.finishedAt)
            .putLong("phaseMs", s.phaseMs).putLong("bonus", s.bonus)
            .putLong("workMs", s.workMs).putLong("breakMs", s.breakMs).putInt("cycles_done", s.cycles)
            .putString("quick", s.quick).putInt("quickMin", s.quickMin ?: -1)
            .putString("forRoutine", s.forRoutine).putLong("runFrom", s.runFrom).putString("log", encodeSegments(s.log)).putString("act", s.act).apply()

        val am = app.getSystemService(AlarmManager::class.java)
        val alarm = PendingIntent.getBroadcast(app, 0, Intent(app, Receiver::class.java).setAction(Receiver.ALARM), PendingIntent.FLAG_IMMUTABLE)
        am.cancel(alarm)
        // No alarm once in overtime: nothing happens until you press Next or +10.
        if (s.running(plan) && !s.paused && s.endsAt > now()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, s.endsAt, alarm)

        val nm = app.getSystemService(NotificationManager::class.java)
        nm.cancel(ALERT_ID)
        if (s.idle) nm.cancel(NOTIF_ID) else nm.notify(NOTIF_ID, notification())
        // A fresh post each time: Android only launches the lock-screen page for new notifications.
        if (cue != null && transition) nm.notify(ALERT_ID, alert(cue, s))

        if (!restartSound) return
        val music = musicFor(s)
        try {
            if (cue != null || music != null) {
                app.startForegroundService(
                    Intent(app, SoundService::class.java).putExtra("cue", cue?.sound).putExtra("music", music)
                )
            } else {
                app.stopService(Intent(app, SoundService::class.java))
            }
        } catch (e: IllegalStateException) {
            // e.g. BOOT_COMPLETED may not start a media FGS on Android 15+; the notification still updated.
            Log.w(TAG, "Sound service not started", e)
        }
    }

    fun musicFor(s: Session): String? {
        if (s.idle) return ambient.value
        if (!s.running(plan) || s.paused) return null
        val p = plan[s.index]
        return when (p.kind) {
            Kind.WORK -> settings.value.focusSound.ifEmpty { null }
            Kind.ACTIVITY -> chosen.sound
            Kind.PREP -> null
        }
    }

    fun title(s: Session): String {
        val pl = plan
        if (s.done(pl)) return if (s.quick != null) "${activity(s.quick).name} complete" else "Workday complete"
        val p = pl[s.index]
        val head = when (p.kind) {
            Kind.WORK -> "Work · cycle ${p.cycle}/${cyclesIn(plan)}"
            Kind.PREP -> "Break · prepare"
            Kind.ACTIVITY -> "${chosen.emoji} ${chosen.name}"
        }
        return when {
            s.paused -> "Paused · $head"
            overtimeMs(pl, s, now()) != null -> "$head · time's up"
            else -> head
        }
    }

    fun subtitle(s: Session, now: Long): String {
        val pl = plan
        if (s.done(pl) && s.quick != null) return "${fmtDur(s.breakMs)} · nicely done"
        if (s.done(pl)) return "${fmtDur(s.workMs)} focused · ${s.cycles} ${if (s.cycles == 1) "cycle" else "cycles"}"
        val p = pl[s.index]
        if (overtimeMs(pl, s, now) != null) return "Still going? Tap Next when you're done, or +10 min."
        // On a break the phone is face-down and this line is all you see. The hint alone never answered
        // the only question a break raises, which is when it ends.
        // First, not last: a notification line is cut off at the end, and the time is the part worth keeping.
        fun at(ms: Long) = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(ms))
        val back = if (s.paused) null else untilWork(pl, s.index, s.left(now))?.let { "Back at ${at(now + it)} · " }
            // A quick timer has nothing to go back to, but it still ends somewhere.
            ?: s.quick?.let { "Ends at ${at(now + s.left(now))} · " }
        return when (p.kind) {
            Kind.PREP -> back.orEmpty() + "Lie down. Put your phone aside. Close your eyes."
            Kind.ACTIVITY -> back.orEmpty() + chosen.hint
            Kind.WORK -> {
                val next = pl.getOrNull(s.index + 1) ?: return "Last block of the day"
                val breakMs = pl.drop(s.index + 1).takeWhile { it.kind != Kind.WORK }.sumOf { it.ms }
                val at = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(s.endsAt))
                "Next: Break · ${fmtDur(breakMs)}" + if (s.paused) "" else " at $at"
            }
        }
    }

    /** Launched by the system over the lock screen (screen off/locked); unlocked users get the heads-up. */
    private val lockScreen get() = PendingIntent.getActivity(
        app, 3, Intent(app, TransitionActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private val openApp get() = PendingIntent.getActivity(app, 0, Intent(app, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)

    /** Heads-up shown at a phase change, e.g. "Work session complete · 50m focused → 10m recovery". */
    private fun alert(cue: Cue, s: Session): Notification {
        val pl = plan
        val done = s.done(pl)
        val p = pl.getOrNull(s.index) ?: pl.last()
        val breakMs = pl.drop(s.index).takeWhile { it.kind != Kind.WORK }.sumOf { it.ms }
        val (title, text) = when {
            done -> title(s) to subtitle(s, now())
            else -> when (cue) {
            Cue.SOFT -> "${chosen.name} started" to chosen.hint
            Cue.OVER -> (if (p.kind == Kind.WORK) "Work time's up" else "${chosen.name} is over") to
                "Still going? It's counting up now. Tap Next when you're done, or +10 min."
            Cue.WORK -> "Break complete" to "Work cycle ${p.cycle}/${cyclesIn(plan)} · ${fmtDur(p.ms)}" +
                if (s.paused) " · tap Start when ready" else " started"
            else -> "Work session complete" to "${fmtDur(settings.value.workMin * MIN)} focused → ${fmtDur(breakMs)} recovery. " +
                "Lie down and get comfortable. Open to choose your recovery."
            }
        }
        // Workday cue on top of the phase text: break n's prompt, or the end-of-day one.
        val cueLine = when {
            done -> endCue(Cues.lists.value).takeIf { s.quick == null }
            cue == Cue.BREAK -> phaseCue(p, s.quick != null, Cues.lists.value, epochDay(s.startedAt))
            else -> null
        }
        val body = cueLine?.let { "👉 $it\n$text" } ?: text
        return Notification.Builder(app, CH_ALERT)
            .setSmallIcon(R.drawable.ic_gong)
            .setContentTitle(title)
            .setContentText(cueLine ?: text)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .setTimeoutAfter(15_000) // heads-up only: the status notification carries on in the shade
            .setCategory(Notification.CATEGORY_ALARM)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .apply { if (settings.value.lockPage) setFullScreenIntent(lockScreen, true) }
            // Own group: otherwise Android auto-groups it with the status notification, marks it SILENT,
            // and a silent alert never shows its heads-up or lock-screen page.
            .setGroup("phase-alert")
            .apply {
                if (done) return@apply // nothing left to skip or extend
                // Same order as the status notification: +10 min, then Next/Skip.
                if (cue == Cue.BREAK || cue == Cue.OVER) addAction(action(Receiver.EXTEND, "+10 min"))
                addAction(if (s.paused) action(Receiver.RESUME, "Start") else action(Receiver.SKIP, if (cue == Cue.OVER) "Next" else "Skip"))
            }
            .build()
    }

    fun notification(): Notification {
        val s = session.value
        val pl = plan
        if (s.idle) return ambientNotification()
        val b = Notification.Builder(app, CH_STATUS)
            .setSmallIcon(R.drawable.ic_gong)
            .setContentTitle(title(s))
            .setContentText(subtitle(s, now()))
            .setContentIntent(openApp)
            .setOnlyAlertOnce(true)
            .setGroup("phase-status")
            .setCategory(Notification.CATEGORY_STOPWATCH)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
        if (s.running(pl)) {
            b.setOngoing(true)
            val over = overtimeMs(pl, s, now()) != null
            if (!s.paused) {
                // Counts down to 0, then (overtime) Android counts up from the same moment — still no app ticks.
                b.setUsesChronometer(true).setChronometerCountDown(!over).setWhen(s.endsAt).setShowWhen(true)
                // Live Update: Android shows this as a status-bar chip + top of the lock screen and draws the
                // countdown itself, so the app still never wakes to tick. Ignored where unsupported.
                // No short text: the chip then shows the system-drawn countdown (e.g. "47:12") next to the icon.
                b.extras.putBoolean("android.requestPromotedOngoing", true) // Notification.EXTRA_REQUEST_PROMOTED_ONGOING (API 36.1)
            }
            // Android 17+: the countdown becomes a big system-ticked metric, and it stays a Live Update.
            // The metric drives the chip too, so the small header clock would only repeat it.
            if (Build.VERSION.SDK_INT >= 37) {
                b.setStyle(Notification.MetricStyle().addMetric(phaseMetric(s, over)))
                    .setUsesChronometer(false).setShowWhen(false)
            }
            if (over) {
                b.addAction(action(Receiver.EXTEND, "+10 min"))
                b.addAction(action(Receiver.SKIP, "Next"))
            } else {
                b.addAction(action(if (s.paused) Receiver.RESUME else Receiver.PAUSE, if (s.paused) "Resume" else "Pause"))
                // A quick timer has nothing after it to skip to: +10 min or End (which saves, like End and Save).
                if (s.quick != null) {
                    b.addAction(action(Receiver.EXTEND, "+10 min"))
                    // A walk's End goes through the app, not the receiver: only a foreground activity
                    // may bring Strava's record screen up, so from a broadcast the walk ends here and
                    // keeps recording there, with nothing to say so.
                    b.addAction(if (Strava.sportFor(s.quick) != null) appAction(Receiver.END, "End") else action(Receiver.END, "End"))
                } else b.addAction(action(Receiver.SKIP, "Skip"))
            }
        } else {
            b.setAutoCancel(true)
        }
        return b.build()
    }

    @RequiresApi(37)
    private fun phaseMetric(s: Session, over: Boolean): Notification.Metric {
        val fmt = Notification.Metric.TimeDifference.FORMAT_CHRONOMETER
        val end = Instant.ofEpochMilli(s.endsAt)
        val value = when {
            s.paused -> Notification.Metric.TimeDifference.forPausedTimer(Duration.ofMillis(s.pausedLeft), fmt)
            over -> Notification.Metric.TimeDifference.forStopwatch(end, fmt)
            else -> Notification.Metric.TimeDifference.forTimer(end, fmt)
        }
        // The style shows no body text, so a running work block's label carries the break time instead.
        // Labels should stay short (~10 characters); the title already names the activity.
        val label = when {
            over -> "Overtime"
            else -> when (plan[s.index].kind) {
                Kind.WORK -> if (s.paused || s.index + 1 >= plan.size) "Work"
                    else "Break " + DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(s.endsAt))
                Kind.PREP -> "Prepare"
                Kind.ACTIVITY -> if (s.quick != null) "Left" else "Break" // a quick timer isn't a break in a workday
            }
        }
        return Notification.Metric(value, label)
    }

    private fun ambientNotification(): Notification {
        val snd = Media.sounds.value.firstOrNull { it.id == ambient.value }
        return Notification.Builder(app, CH_STATUS)
            .setSmallIcon(R.drawable.ic_gong)
            .setContentTitle("${snd?.emoji.orEmpty()} ${snd?.name ?: "Ambient sound"}".trim())
            .setContentText("Ambient sound")
            .setContentIntent(openApp)
            .setOngoing(true)
            .addAction(action(Receiver.AMBIENT_OFF, "Stop"))
            .build()
    }

    private fun action(act: String, label: String) = Notification.Action.Builder(
        null, label,
        PendingIntent.getBroadcast(app, act.hashCode(), Intent(app, Receiver::class.java).setAction(act), PendingIntent.FLAG_IMMUTABLE)
    ).build()

    /** The same button routed through MainActivity, for work a receiver isn't allowed to do. */
    private fun appAction(act: String, label: String) = Notification.Action.Builder(
        null, label,
        PendingIntent.getActivity(app, act.hashCode(), Intent(app, MainActivity::class.java).setAction(act), PendingIntent.FLAG_IMMUTABLE)
    ).build()
}
