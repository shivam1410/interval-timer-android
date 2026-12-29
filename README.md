# Work day

Called Interval Timer until v2.20.0; the repo, the APK and the app id keep that name so updates and your data carry over.

A low-power workday timer for Android (built for the Pixel 10 / Android 16): start it once in the
morning, put the phone away, and it runs **8 × (50 min work + 10 min break)** on its own.

- **Gong + vibration** at every transition (single gong → break, double → work, long → day done)
- **Home is today**: your hours (10:00 AM — 6:00 PM) and the cycles they buy, the day drawn as a
  strip with the clock marked on it where you are, what the day has come to so far (focused, cycles,
  routines, and its shape once a workday has run), and the whole day as one thread: what you have done, struck
  through on a filled dot, and what is still to come, in the order the clock puts them (the ones with
  no hour of their own gather at the end under "Any"). It stays there while a workday or a timer runs, under what is on now and next. A workday
  adds a row for every work block and every break, struck through as each one ends. Tap any of them to open it; the way into the
  Library is at the foot. Tapping the hours opens **Shape of the day** —
  the two ends of the day as a pair of tiles, the rhythm (Workday 50:10 · Deep 90:15 · Pomodoro 25:5 ·
  Custom) and **what that makes**: the cycle count, the day's shape under it, focus, breaks, and the
  minutes that don't fill another cycle, left free rather than padded out. Start late and you get two
  equal offers, **Fit to 6:00 PM** or **Run all 8**. Start before your hours begin and it says so.
  Past the end of them the card steps back: your hours ended, tomorrow starts at 10:00, and one
  block is there if you want one — hours that run past midnight are never "over", since the gap is
  tonight's run waiting to begin
- **Library** (a row on Home): everything you can start, in one place — **quick timers** for one-off
  sessions (NSDR, Sketch, Stretch, Exercise, Walk, Breathing; tapping one counts down
  5-4-3-2-1-Start first), **My library**, the 30-day **plans** you have running with the way into the
  catalogue, and ambient sound. Every startable thing is a row with its name, the first line of what it
  actually is and its length, rather than a tile with room for a name and a number
- **One timer at a time, and it keeps running**: **Back** on a running workday, quick timer or routine puts
  it away and gives you Home back instead of leaving the app — a bar at the bottom shows what is running and
  how long is left, and **Open** returns to it. While something runs, **Start now** is gone, and tapping
  another timer asks first ("End Breathing and start Walk?"), so nothing is ended by a stray tap
- **My library** (in the Library): your own quick exercises, one card each with a thumbnail (YouTube's, a video
  frame or the track's cover art), title, tag label and length. Add a YouTube / YouTube Music link or
  pick an audio / video file; title and length fill themselves in and stay editable; the tag is a
  dropdown of your Toggl and used tags. **Tap starts it at once** (no 5-4-3-2-1): its timer runs and it
  opens in YouTube, YouTube Music (music.youtube.com links) or the app you pick for files.
  Long-press to edit or delete. Synced to Drive (`library.json`)
  - **Plain exercises**: leave the link empty for your own exercise (tib raises, stairs, a shoulder
    isometric), with a "How to do it" note and, optionally, a short clip of the movement (video or GIF
    from the photo picker) that loops muted on the timer. Tib raises get a built-in animated figure
- **Stretches** (the Library's catalogue row, or Settings › Stretches): a plain catalogue of the movements, each
  with a built-in animated figure and how to do it: **Tib raises**, **Calf raises**, **Shoulder wall push** (a hold,
  in seconds), **Supraspinatus · 6 presses** (arm at 90° in / out / up / down, by the wall forward / back; 5 presses
  of 5 s each, a figure per move), **Wall sit**, **Glute bridge**, **Squats**, **Hamstring stretch**,
  **Cat-cow**, **Hip flexor stretch**, **Cobra**, **Wall calf stretch**, **Seated forward fold**, **Push-ups**,
  **Quad stretch**, **Reverse lunges**, **Bird dog**, **Dead bug**, **Knee raises**, **Superman** and **Sit-ups**. Tap one to add it to a routine you
  have or a new one; a catalogue stretch only ever runs inside a routine. Adding it asks the level: **Beginner**
  (10 × 1), **Intermediate** (15 × 2) or **Advanced** (20 × 3), one more set each week for four weeks (holds:
  20 s / 30 s / 45 s), then that dose carries on
- **Your own stretches**: **Make your own** at the top of the catalogue takes a name, how to do it, and reps or a
  hold. Attach a GIF or video from Photos or Files, or leave it without one. With an OpenAI API key in Settings ›
  OpenAI the form can also draw a moving figure from what you wrote; say what is off and it draws it again. They sit
  above the built-in ones and join routines the same way. Edit one and it changes wherever it is used; delete one
  and it comes out of its routines. Synced to Drive (`stretches.json`, clips too)
- **Habits** (several at once): from an exercise in your library, with its own length and reminder.
  Home shows the habits as a stacked deck (only the top card; done ones go under, **Next ›** for the rest): the animation, today's sets × reps, the note, **Completed** and **Start**
  (counts the reps with the figure, 30 s rest between sets, then marks the day done); **📅 Day x/30** opens its
  calendar (tap a day to change it, a past day to mark it done). Each habit has its own reminder with a
  Completed button. Done days get a dot in History. Synced to Drive (`habits.json`, clips too)
- **Cues** (Settings › Notifications › Cues): a one-line prompt on the workday's gongs — *Pick today's top 3*
  on the first work block, a rotating break cue (*Drink water*, *Stand up and stretch*, *Look out a window for
  20 s*, …) on each break's notification and screen, and *Write tomorrow's first task · Close the laptop* at
  the end (also when you End and Save early). Edit or turn off the lists there
- **Routines**: Morning, Leaving the house and Evening as rows on Home, each with what is in it, its
  reminder time and how often you keep it; tap one for a single step at a time in
  big text with a big **✓ Done**. Finishing records the time ("☀️ Morning ✓ 8:14"). Optional daily reminder
  with **Start** (runs the routine's timer and opens its first undone step; a timer already going asks first)
  and **Open** (just takes you there), and a *Still to do* nudge 30 min later if it isn't done; edit, add or delete routines in
  Settings › Habits & routines, which shows your day by time: one card per time with its routines (✏️ edit,
  📅 the routine's calendar with its streak) and habits. A routine lasts **7, 21 or 30 days**, a custom number, or has **no end**: its
  page counts the days, and past the last one its reminders stop and it offers another round (its stretches back at
  day 1) or carrying on. A stretch in it never runs out before the routine does, and no step is ever skipped for
  you. A routine can hold your **habits** too (**+ Stretch**), so a "10 am" routine runs your stretches with their figure and count, then your other
  steps; habits in a routine leave the Home deck. **+ Stretch** also offers the whole stretch catalog,
  at the level you pick; taking a catalogue stretch out of its routine, or deleting the routine, ends it. **+ Timer** puts a quick timer or one of your library items in
  the routine (a 15-min walk in the evening, say): that step shows the activity with **▶ Start · N min**, runs
  it on the quick-timer engine with its clock, Pause and End right there, opens the video or file for a library
  item and records a walk in Strava, and the time lands in History. Only one timer runs at a time, so starting a
  step's timer ends the routine's own and banks its time. Opening a routine lands on the first step still to do, and a
  bell marks each step done. Before it starts, pick a **Timer** (Off, 10, 15, 20 or 30 min): the length sticks
  to that routine, the countdown runs on the quick-timer engine (notification, Pause, +10 min, long gong at
  the end), the time lands in History as "🚪 Leaving the house", and **Back to the steps** returns from
  Home. A routine counts as done for the day only while nothing in it is left: add a stretch to it after you
  finished and it is to do again, with just that stretch to go. A stretch that lives in a routine has no
  reminder of its own (its calendar says which routine it's part of) and leaves by **Remove from <routine>**.
  Synced to Drive (`routines.json`)
  - **Share into it**: in YouTube or YouTube Music tap Share -> Work day; the link and its title
    are filled in, you pick a tag and length
  - **MP3 / MP4 files**: share one from Files, Downloads or any app -> Work day. It's kept in the app
    (up to 500 MB) and backed up to your Drive's hidden app folder, so your other phone gets it too.
    It opens in the app you pick ("Play with…")
- **Icons** (Settings): the pictures inside the app are **simple icons** (work blue, rest green, movement purple)
  or **emoji**, whichever you like. An emoji of your own with no simple icon stays an emoji.
  **On your home screen**, pick one of thirteen launcher icons (the flat gong, a gong ringing, work and rest,
  the day's list, standing up, a leaf in the timer ring, the classic gong, three more gongs, the interval
  ring, a stretch figure, a focus dot). Some launchers take a few seconds, or drop the home-screen icon, when
  it changes: add it again from the app drawer
- **Toggl Track** (Settings): paste your API token (stored encrypted on the phone, never synced). Work
  blocks and break activities start and stop Toggl timers as the phases change; prepare, pauses and
  ambient sounds don't. Turning **Send sessions to Toggl** on (or connecting, or **Reload tags**) picks a tag
  for whatever has none yet, by name: the same name, a shared word (Work -> "office work"), then a related
  one (NSDR -> "Sleep"). No fit, or two equally good ones, leaves it to you. Pick another tag, "No tag" or
  "Don't send" per activity and it is kept; library items send their own
  tag. Routines get a tag too (off until one is picked): opening a routine starts a Toggl entry named after
  it with that tag, finishing or leaving it stops it. **Nothing under five minutes is sent**: a phase is
  held back until it has lasted that long, then created with its true start — so a two-minute prepare, a
  break you cut short or a mistaken tap never appears in Toggl at all, rather than appearing and being
  deleted a minute later. Offline changes are queued and sent later with their real times; Discard
  deletes that session's entries from Toggl too
- **Calendar** (Settings, off until you turn it on): today's events from the calendars already on your phone, among
  your routines in Home's day, struck through once they have ended; tap one to open it in your calendar app. Tick which calendars to
  show: it starts with the ones showing in your calendar app, and one added later waits to be ticked. An
  event is a calendar page with its calendar's colour on top and today's date, or a picture when its title says what
  it is (lunch, a flight, music, a sketch). All-day
  events and ones you declined stay out. It only reads (Android asks you once), keeps no copy and sends nothing; the ticks stay on this phone
- **OpenAI** (Settings, optional): paste an OpenAI API key to have figures drawn for your own stretches. The key is
  stored encrypted on the phone, never synced or backed up. Each try sends the stretch's name, how to do it, whether
  it is reps or a hold and, when you ask for another, the last figure and what you said was off; it is billed to your
  OpenAI account. Without a key the app never offers it and sends nothing
- **Strava**: the Walk quick timer starts a GPS recording in the Strava app as a Walk, so it comes with a
  map, distance and pace. The 5-4-3-2-1 countdown runs first, then Strava opens already recording — no
  setup, no account linking (Strava's API can't start a recording; this uses the app's own NFC recording
  intent). Ending the walk brings Strava's record screen back to the front, so Pause and Finish are one
  tap away — the recording itself has to be finished there, since nothing can stop one from outside
- **Instagram nudges** (Settings): after 5–30 min (your pick) of Instagram
  within a rolling window twice that long (e.g. 5 min in the last 10, gaps and all),
  a notification suggests sketching or relaxing instead; its buttons start the Sketch or Breathing
  quick timer. At most
  once per 10 min. Cross **15 min on Instagram today** (your pick, or off) and the ask changes
  to **Just breathe**: one button, five minutes of box breathing. It arrives the moment you cross the
  line — it keeps its own clock, so the nudge's cooldown never holds it back, and only its own spaces
  repeats. It is ongoing, so Clear all leaves it, and promoted, so Android 16 shows it as a status-bar
  chip over whatever you are scrolling; it clears itself after 10 min. It cannot take the screen over
  — that needs the overlay permission, which payment apps such as Google Pay refuse to transact under.
  Needs Usage access. YouTube isn't watched: that took Notification access, and Play Protect blocks
  installing an APK that asks for it. No background loop: one alarm set for when the limit could next be reached
- **Start at** a whole hour: the last row of **Shape of the day** (Now or one of the next four hours);
  the big button then reads "Start at 2:00 PM" and tapping it schedules that start ("Scheduled for
  2:00 PM"); the workday starts by itself then, once. Home shows the armed start with Cancel, and
  "Start now" still starts right away (the daily 10:00
  reminder stays a notification; nothing auto-starts every day)
- **How often, never a streak**: the pill next to your photo reads "9 of 14" — the days you showed up,
  out of the days there were. It is just a clock icon until there are three to count, so a bad week is a gap
  rather than a number you broke; tap it for History
- **Settings** (tap your photo on Home, while a timer runs too): you at the top
  (account and Drive sync), then **Your day** (Habits & routines, Stretches), **When it speaks** (gong / vibration /
  volume, lock screen, daily reminder, cues, nudges), **Integrations** (Toggl Track, OpenAI, Calendar) and Icons, with the version
  at the foot
- **Breaks start with a 2-min prepare phase**; on the break screen you choose the activity (your
  library is there too, folded under "My library")
  and can make it a **long break** (+10 min each tap, also from the notification); the rest of
  the day shifts later. The break screen and its notification both say when you are **back at it**. Activities have their own cues:
  - **NSDR** (20 min): plays Yog Nidra or Huberman's NSDR on YouTube Music, picked at random
  - **Stretch** (20 min): one of four 20-min videos, or a guided step routine
  - **Exercise**, **Eye + neck reset**: guided step-by-step with a timer per step
  - **Meditation**: sit in silence with a live stillness meter — how quiet you stayed (nothing recorded)
  - **Sketch**: opens [Sketch Seed](https://github.com/shivam1410/sketchseed) (the button shows its app icon)
  - **Refresh**: rain, thunderstorm, ocean, stream, fireplace, whales, white / pink / brown / grey noise (real recordings, see Credits)
  - **Nothing**: no phone, no task — just be
  - **Walk**: records in Strava (see above) while this timer runs
  - Breathing animation, walk
- **Focus music** is picked on the work screen (brown noise, rain, ocean, singing bowls) and
  keeps playing with the screen off
- **Actionable notification** with countdown, Pause and Skip — no need to open the app; on Android 16
  QPR+ it's a **Live Update** (status-bar chip with the countdown, pinned on the lock screen); on
  Android 17 the countdown is shown **big**, like the Clock app's timer, with the break time beside it
- **Overtime**: when a work block or break activity hits 0 it doesn't move on — one gong, then it
  counts up (+00:01…) with the block full; **+10 min** for another countdown or
  **Next** when you're done (overtime counts as work). Prepare still flows into the activity
- **Lock-screen page** at every phase change: black-and-white, display only, closes itself after ~12 s
- **Restart-proof**: phases are absolute timestamps, rebuilt after reboot; installing an update mid-session
  keeps the session and resumes its music
- **Each running screen offers what it is for**: a work block has Pause, **Break now** and End; a
  break has **+10 min** and **Back to work**; a timer on its own has Pause, **+10 min** and **Finish**,
  with the time centred on the page and, once it has happened a few times, how often lately ("9th walk
  in 14 days"). Everything a screen leaves off is one tap away under **⋯** — the cue, the activity
  picker or the focus music, today's totals, and the way to end or throw away what is running
- **End and Save / Discard**: one row — Discard (left), Keep going, End and Save (right). End and
  Save keeps what you've done in History; Discard throws the session away. Stretches under a minute (from skipping through unused slots) don't show in the day view
- **Activities**: every break stretch remembers its activity, so a day lists "💤 NSDR 20 min" and History
  shows time per activity (library items included) over the last 30 days. Ambient sounds played
  from home are logged as their own line, not as break time, and sync across phones via Drive
- **Progress**: how often you showed up ("9 of the last 14 days", in a card of its own, and nothing at
  all until three days have been), a last-7-days focus chart, a 12-week consistency heatmap (square
  cells, every weekday labelled), each habit's own fortnight on a card of its own, a month calendar
  whose dots mark the days that hold something, and, under a rule at the foot, the three numbers worth
  carrying away: focused, cycles, routines. Tap any day for **how the day went**: three tiles, a
  work/break wave over the hours (pauses as gaps, overtime in its own colour) and **what actually
  happened** — a thread you read downwards, a dot per thing with its length and a line of detail,
  the blocks, the routines and the habits in the order it happened. Arrows either side of the date
  step to the day next to it. Time is what you actually spent (skips and pauses don't inflate it);
  a day counts once one full work block is finished
- **Google account + Drive sync** (optional): sign in from the avatar on the home screen; history
  syncs to your Drive's private app folder (`drive.appdata`, invisible to you and other apps) and
  merges across phones. Without sign-in it all stays local; Android's built-in Google backup
  still covers settings and history
- **Making a routine** is a page, not a cramped dialog: **what it is** (name, and an icon you tap to pick from the app's own or type as an emoji), **what it asks
  of you** (the steps, each wearing its kind — TICK, STRETCH or TIMER — dragged into order by the six dots in front) and **remind me**, with **for how long** (its days) between the last two.
  Three buttons add a step — **Tick off**, **Stretch**, **Timer** — and Stretch and Timer go straight
  to what you are picking. The reminder is one row that sets or clears the time — no switch to find twice
- **A routine of one timer is that timer**: adding a timer step asks how long you want it for (tap the
  step to change it later), and the routine's Start starts it and gets out of the way — the walk's own
  screen takes over, and finishing the walk is what records the routine. The page says what the routine
  adds that the Library's timer doesn't: the reminder and the record
- **A routine learns how long it takes you**: each step is timed as you finish it, so the start card
  says "Usually takes you about 9 min", or "1 of 3 already done today · about 3 min left". Measured,
  never guessed — it stays quiet until every remaining step has been timed, and skipping teaches it
  nothing. Steps are keyed by what they are, so reordering a routine keeps what it learnt
- **A timer on its own** says when it lands ("ends 5:16 PM") and how often it has come round ("2nd in
  the last 14 days"). A walk says it starts a GPS recording before it does
- **Auto-update** from GitHub Releases

## Screenshots

| Home + quick timers | My library | Add to library (shared link) | Quick-timer countdown |
|:-:|:-:|:-:|:-:|
| <img src="docs/screenshots/setup.png" width="200"> | <img src="docs/screenshots/library.png" width="200"> | <img src="docs/screenshots/share.png" width="200"> | <img src="docs/screenshots/countdown.png" width="200"> |

| Custom: start at an hour | Work + focus music | Break · pick an activity | End and Save / Discard |
|:-:|:-:|:-:|:-:|
| <img src="docs/screenshots/custom-start.png" width="200"> | <img src="docs/screenshots/work.png" width="200"> | <img src="docs/screenshots/break-prepare.png" width="200"> | <img src="docs/screenshots/end.png" width="200"> |

| Overtime: counts up at 0 | Lock screen: time's up | Live Update (Android 16 QPR+) | Custom: type a value |
|:-:|:-:|:-:|:-:|
| <img src="docs/screenshots/overtime.png" width="200"> | <img src="docs/screenshots/lock-overtime.png" width="200"> | <img src="docs/screenshots/live-update.png" width="200"> | <img src="docs/screenshots/custom-edit.png" width="200"> |

| Breathing | History (sample data) | Activities | A day in History (sample data) |
|:-:|:-:|:-:|:-:|
| <img src="docs/screenshots/break-activity.png" width="200"> | <img src="docs/screenshots/history.png" width="200"> | <img src="docs/screenshots/history-activities.png" width="200"> | <img src="docs/screenshots/history-day.png" width="200"> |

| Calendar | Settings | Notifications | Toggl Track |
|:-:|:-:|:-:|:-:|
| <img src="docs/screenshots/history-calendar.png" width="200"> | <img src="docs/screenshots/settings.png" width="200"> | <img src="docs/screenshots/settings-notifications.png" width="200"> | <img src="docs/screenshots/toggl.png" width="200"> |

| Dark: break |
|:-:|
| <img src="docs/screenshots/break-dark.png" width="200"> |

Light and dark follow the system theme, with Material You colours from the wallpaper.

## How it stays light

No background ticking. Each phase end is one `AlarmManager` exact alarm; the notification shows
a system-rendered countdown. A foreground service exists only while audio is playing.

Measured on the emulator with gong and music off: **0.14 s of CPU over 129 s** of a running workday,
including two phase changes and the lock-screen page. The countdown in the notification and the
Live Update chip is drawn by Android, not the app. What does cost battery is optional and visible:
the lock-screen page turns the screen on for ~12 s per phase change (about 5 min a day for a full
8-cycle workday), and focus music plays audio like any music app.

## Resources

Audio is **not bundled in the APK**. [`resources/`](resources) holds the sounds and
`manifest.json`; the app downloads them from this repo on first launch and caches them offline.
Sounds are synthesized by [`tools/gen_sounds.py`](tools/gen_sounds.py), except the nature recordings (see [Credits](#credits)). To add a sound, drop a file
in `resources/` and add an entry to `manifest.json` (`"loop": true` makes it selectable as music).

## Google Drive sync setup (one-time, Google Cloud Console)

1. Enable **Google Drive API** for the project.
2. **OAuth consent screen**: External, status *Testing*, add your Gmail as a test user, add scope
   `https://www.googleapis.com/auth/drive.appdata`.
3. **Credentials → OAuth client ID → Android**, package `com.shivam1410.intervaltimer`:
   - `debug.keystore` SHA-1 `B6:05:3F:F4:89:38:1A:BB:0F:E1:C7:6D:6E:0C:41:1E:43:41:CD:D4`
     (debug and release builds both use this key)

No Web client or API key is needed: the app uses Google's `AuthorizationClient`, which returns the
Drive token and your name/photo in one consent.

## Credits

Real recordings in `resources/` (everything else there is synthesized by `tools/gen_sounds.py`), all from
Wikimedia Commons:

- **Rain** — [“Bourne woods rain 2020-05-10 0800”](https://commons.wikimedia.org/wiki/File:Bourne_woods_rain_2020-05-10_0800.mp3)
  by **Robert EA Harvey**, [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/); used unmodified.
- **Thunderstorm** — [“Thunderstorm after hot summer day 17 minutes 02 of 04”](https://commons.wikimedia.org/wiki/File:Thunderstorm_after_hot_summer_day_17_minutes_02_of_04.ogg)
  by stephan, public domain; its Ogg Skeleton stream removed (Android's player rejects it), audio untouched.
- **Ocean** — [“Ocean Waves on a Tropical Beach”](https://commons.wikimedia.org/wiki/File:Ocean_Waves_on_a_Tropical_Beach.ogg)
  by Jarrod Stanley, [CC0](https://creativecommons.org/publicdomain/zero/1.0/).
- **Stream** — [“stream-river-water-up-close”](https://commons.wikimedia.org/wiki/File:433589_jackthemurray_stream-river-water-up-close.wav)
  by jackthemurray, [CC0](https://creativecommons.org/publicdomain/zero/1.0/); converted to AAC.
- **Fireplace** — [“Campfire sound ambience”](https://commons.wikimedia.org/wiki/File:Campfire_sound_ambience.ogg)
  by **Glaneur de sons**, [CC BY 3.0](https://creativecommons.org/licenses/by/3.0/); used unmodified.
- **Whales** — [“Whales and Dolphins, Nueva Esparta”](https://commons.wikimedia.org/wiki/File:Whales_and_Dolphins_whale_nature_sounds_songs_nueva_esparta.ogg)
  by Wilfredo R. Rodriguez H., [CC0](https://creativecommons.org/publicdomain/zero/1.0/) (public domain).

## Build & release

```bash
./gradlew testDebugUnitTest assembleDebug
scripts/release.sh 1.0.1 "What changed"
```

**Without the Android tools**: GitHub builds, you only sign (about 110 MB of memory; needs Java 17+). The key stays on your computer.

1. Raise `VERSION_NAME` in `gradle.properties` on `main`, then run **Actions > Build unsigned APK**. It tests, builds and
   leaves an unsigned APK in a draft release.
2. Read the changes linked in the run's summary, download the `.apk.unsigned` file and sign it:
   `scripts/sign-apk.sh ~/Downloads/interval-timer-v1.0.1.apk.unsigned`
3. Edit the draft: add the signed `.apk`, delete the `.apk.unsigned` file and publish.

**With them**, `release.sh` does it all on your computer: it bumps `VERSION_NAME`, builds a signed APK, tags, pushes and creates the GitHub
release. The installed app checks `releases/latest` on launch, downloads a newer APK and offers
**Install**. Signing uses the shared
`~/.android/debug.keystore`; it stays out of git — **back it up**, every update must be signed with the
same key. Versions up to 2.20.1 used a different key, so moving on from them means uninstalling first:
sync to Drive before you do.
