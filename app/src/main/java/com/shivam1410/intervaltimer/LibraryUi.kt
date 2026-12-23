package com.shivam1410.intervaltimer

import androidx.compose.ui.res.painterResource
import androidx.compose.material3.Icon
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.UUID
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.produceState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * No 5-4-3-2-1 for your own items: the timer starts and the video / track opens right away
 * (YouTube or YouTube Music for links, "Play with…" for files), so it still counts in History.
 */
fun startLibraryItem(ctx: android.content.Context, item: LibraryItem) {
    Timer.startQuick("lib:${item.id}")
    if (item.isFile) LibraryFiles.play(ctx, item.file)?.let { android.widget.Toast.makeText(ctx, it, android.widget.Toast.LENGTH_SHORT).show() }
    else if (!item.isPlain) openLink(ctx, item.url) // a plain exercise only runs its timer, note on screen
}

/** Your own quick exercises: one card per row with thumbnail, title, tag and length; + to add. */
@Composable
fun MyLibrary(onQuick: (String) -> Unit = {}) {
    val ctx = LocalContext.current
    val all by Library.items.collectAsState()
    val items = all.filterNot { it.deleted }
    var editing by remember { mutableStateOf<LibraryItem?>(null) }
    var adding by remember { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    val tags = items.map { it.tag }.filter { it.isNotBlank() }.distinct()

    Text("YOUR OWN FILES", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 24.dp, bottom = 8.dp))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Guarded: one timer at a time, so a workday or another quick timer is ended only after you say so.
        val start = rememberStartGuard { id, _ -> items.firstOrNull { "lib:${it.id}" == id }?.let { startLibraryItem(ctx, it) } }
        items.forEach { item ->
            // An item that opens a video or a file starts at once, so the countdown doesn't strand you
            // mid-count in another app. A plain exercise opens nothing, so it gets the same 5-4-3-2-1
            // (and the same Cancel) as a quick timer — tapping one to see what it is shouldn't commit you.
            val open = if (item.isPlain) ({ onQuick("lib:${item.id}") }) else ({ start("lib:${item.id}") })
            LibraryCard(item, onOpen = open, onEdit = { editing = item })
        }
        // Dashed, as the board draws it: the way in, not another thing in the list.
        Row(
            Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(16.dp))
                .dashedBorder(cs.outlineVariant)
                .clickable(onClickLabel = "Add to library") { adding = true },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
        ) {
            Text("+", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = cs.secondary)
            Text(
                "  Add an exercise, a link or a file", style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold, color = cs.onSurface,
            )
        }
    }
    if (adding) LibraryDialog(null, existingTags = tags) { adding = false }
    editing?.let { LibraryDialog(it, existingTags = tags) { editing = null } }
}

/** Thumbnail, title, tag label and length; tap starts it, long-press edits. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LibraryCard(item: LibraryItem, onOpen: () -> Unit, onEdit: () -> Unit) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val thumb by produceState<ImageBitmap?>(null, item.id, item.url, item.file) {
        value = withContext(Dispatchers.IO) { Thumbs.get(ctx, item) }?.asImageBitmap()
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(cs.surface)
            .border(1.dp, cs.outlineVariant, RoundedCornerShape(16.dp))
            .combinedClickable(onClickLabel = "Start ${item.title}", onLongClickLabel = "Edit", onLongClick = onEdit, onClick = onOpen)
            .padding(horizontal = 13.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(picTile(item.toActivity().emoji)), contentAlignment = Alignment.Center) {
            thumb?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) } ?: PicText(item.toActivity().emoji, fontSize = 18.sp)
        }
        Column(Modifier.weight(1f).padding(start = 11.dp)) {
            Text(item.title, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                item.tag.ifBlank { if (item.isPlain) "Your own exercise" else "Your own clip" },
                Modifier.padding(top = 1.dp), style = MaterialTheme.typography.labelMedium,
                color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            "${item.minutes} min", Modifier.padding(start = 10.dp), style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
        )
    }
}

/**
 * Add ([item] null) or edit a library item: an https YouTube link, or an audio/video file picked here or
 * shared in. Title and length fill themselves in (from YouTube, or the file) until you change them.
 */
@Composable
fun LibraryDialog(
    item: LibraryItem?, existingTags: List<String>, initialUrl: String = "", initialTitle: String = "",
    initialFile: String = "", newId: String? = null, initialMinutes: Int? = null, onDismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var url by remember { mutableStateOf(item?.url ?: initialUrl) }
    var title by remember { mutableStateOf(item?.title ?: initialTitle) }
    var tag by remember { mutableStateOf(item?.tag.orEmpty()) }
    var minutes by remember { mutableStateOf(item?.minutes ?: initialMinutes ?: 10) }
    var minutesSet by remember { mutableStateOf(item != null || initialMinutes != null) } // you picked it, or the file told us
    var file by remember { mutableStateOf(item?.file ?: initialFile) }
    var note by remember { mutableStateOf(item?.note.orEmpty()) }
    var clip by remember { mutableStateOf(item?.clip.orEmpty()) }
    val pickClip = rememberClipPicker { clip = it }
    var id by remember { mutableStateOf(item?.id ?: newId) }
    var busy by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var makeHabit by remember { mutableStateOf(false) }
    val urlOk = isYouTubeUrl(url)
    val ok = (file.isNotEmpty() || urlOk || url.isBlank()) && title.isNotBlank() && busy.isEmpty() // blank link = plain exercise
    // A file brought in here (picked or shared) but not saved isn't kept.
    val cancel = {
        if (item == null && file.isNotEmpty()) LibraryFiles.file(ctx, file).delete()
        if (clip.isNotEmpty() && clip != item?.clip) LibraryFiles.file(ctx, clip).delete() // picked here, not saved
        onDismiss()
    }

    // Pasted or shared link: look up its title and length once typing settles.
    LaunchedEffect(url) {
        if (item != null || file.isNotEmpty() || !urlOk) return@LaunchedEffect
        delay(500)
        busy = "Looking up the video…"
        if (title.isBlank()) withContext(Dispatchers.IO) { YouTubeInfo.title(url) }?.let { if (title.isBlank()) title = it }
        if (!minutesSet) withContext(Dispatchers.IO) { YouTubeInfo.lengthSeconds(url) }?.let { minutes = minutesFor(it * 1000L) }
        busy = ""
    }

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val newFileId = id ?: UUID.randomUUID().toString().take(8)
        busy = "Adding file…"
        error = ""
        scope.launch {
            try {
                val (f, ms) = withContext(Dispatchers.IO) {
                    val f = LibraryFiles.import(ctx, uri, ctx.contentResolver.getType(uri), newFileId)
                    f to LibraryFiles.durationMs(ctx, f.name)
                }
                file = f.name
                id = newFileId
                if (title.isBlank()) title = f.title
                if (!minutesSet && ms != null) minutes = minutesFor(ms)
            } catch (e: IOException) {
                error = "Couldn't add the file: ${e.message}"
            } catch (e: SecurityException) {
                error = "Couldn't read that file"
            } finally {
                busy = ""
            }
        }
    }

    AlertDialog(
        onDismissRequest = cancel,
        title = { Text(if (item == null) "Add to library" else "Edit") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (file.isNotEmpty()) PicText("${if (isVideoFile(file)) "🎬 Video" else "🎵 Audio"} file · backed up to your Drive", color = MaterialTheme.colorScheme.onSurfaceVariant)
                else {
                    OutlinedTextField(
                        url, { url = it }, Modifier.fillMaxWidth(), label = { Text("YouTube link") }, singleLine = true, shape = FieldShape,
                        isError = url.isNotBlank() && !urlOk,
                        supportingText = if (url.isNotBlank() && !urlOk) ({ Text("Needs an https YouTube or YouTube Music link") })
                        else if (url.isBlank() && file.isEmpty()) ({ Text("Optional: leave empty for a plain exercise") }) else null,
                    )
                    if (item == null && url.isBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            HorizontalDivider(Modifier.weight(1f))
                            Text("or", Modifier.padding(horizontal = 12.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            HorizontalDivider(Modifier.weight(1f))
                        }
                        // Same height and corners as the link field above.
                        OutlinedButton({ pick.launch(arrayOf("audio/*", "video/*")) }, Modifier.fillMaxWidth().height(56.dp), shape = FieldShape) {
                            PicText("🎵  Pick an audio / video file")
                        }
                    }
                }
                OutlinedTextField(title, { title = it.clip(80) }, Modifier.fillMaxWidth(), label = { Text("Title") }, singleLine = true, shape = FieldShape)
                OutlinedTextField(note, { note = it.clip(300) }, Modifier.fillMaxWidth(), label = { Text("How to do it (optional)") }, minLines = 2, maxLines = 4, shape = FieldShape)
                // A plain exercise can carry a short looping clip of the movement.
                if (url.isBlank() && file.isEmpty()) {
                    if (clip.isNotEmpty()) {
                        LoopingClip(clip, 140.dp)
                        Row {
                            TextButton(pickClip) { Text("Change clip") }
                            TextButton({ clip = "" }) { Text("Remove clip") }
                        }
                    } else OutlinedButton(pickClip, Modifier.fillMaxWidth().height(56.dp), shape = FieldShape) { PicText("🎬  Add a clip of the movement") }
                }
                // Your Toggl tags first (the tag is what Toggl gets), then tags already used here.
                val toggl by TogglSync.tags.collectAsState()
                TagField(tag, (toggl + existingTags).filter { it != "Untagged" }.distinct()) { tag = it.clip(30) }
                Stepper("Length", minutes, "min", 1..120) { minutes = it; minutesSet = true }
                // An existing item can become the 30-day habit (unless it already is).
                if (item != null && Habits.running.none { it.itemId == item.id }) OutlinedButton({ makeHabit = true }, Modifier.fillMaxWidth(), shape = FieldShape) {
                    Icon(painterResource(R.drawable.ic_calendar), null, Modifier.padding(end = 8.dp).size(18.dp))
                    Text("Make it a 30-day habit")
                }
                if (busy.isNotEmpty()) Text(busy, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (error.isNotEmpty()) Text(error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton({ Library.save(id, title, url, tag, minutes, file, note, clip.takeIf { url.isBlank() && file.isEmpty() } ?: ""); onDismiss() }, enabled = ok) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (item != null) TextButton(
                    { Library.delete(item.id); onDismiss() },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text("Delete") }
                TextButton(cancel) { Text("Cancel") }
            }
        },
    )
    // Started (this item is now the habit): close the edit dialog too; Cancel goes back to it.
    if (makeHabit && item != null) HabitStartSheet(item) { makeHabit = false; if (Habits.running.any { it.itemId == item.id }) onDismiss() }
}

/** Rounded corners shared by every box in the Add to library form. */
private val FieldShape = RoundedCornerShape(12.dp)

/** Tag: a dropdown of known tags that narrows as you type; typing something new makes a new tag. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TagField(value: String, choices: List<String>, onChange: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val shown = choices.filter { it.contains(value, ignoreCase = true) && it != value }.ifEmpty { if (value.isEmpty()) choices else emptyList() }
    ExposedDropdownMenuBox(open, { open = it }) {
        OutlinedTextField(
            value, { onChange(it); open = true },
            Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryEditable),
            label = { Text("Tag") }, singleLine = true, shape = FieldShape,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(open) },
        )
        if (shown.isNotEmpty()) ExposedDropdownMenu(open, { open = false }) {
            shown.forEach { t -> DropdownMenuItem({ Text(t) }, { onChange(t); open = false }) }
        }
    }
}

/**
 * Every plan of your own you have running, in the Library beside everything else you can start. A row holds the
 * whole arc — a cell per day, filled where it was done — so a plan you fell off is visible instead of silent.
 * Tapping opens the same doer the Home card uses, so it can be done from here without going looking.
 */
@Composable
fun PlansShelf(onCatalogue: () -> Unit) {
    val habits by Habits.all.collectAsState()
    val items by Library.items.collectAsState()
    // A stretch in a routine is done there and counted there; here are the ones with days of their own.
    val inRoutines = habitsInRoutines(Routines.all.collectAsState().value)
    val running = habits.filter { !it.ended && it.id !in inRoutines }
    val cs = MaterialTheme.colorScheme
    Text("PLANS", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 24.dp, bottom = 4.dp))
    Text(
        if (running.isEmpty()) "Stretches go in your routines. Make your own to do one by itself."
        else "The dose grows over the days, and what you did is kept.",
        style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp),
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        running.forEach { PlanRow(it, items) }
        // The catalogue lived in Settings alone, so "everything you can start, in one place" stopped
        // short of the one shelf you add to. Starting a plan is not a setting.
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(cs.surfaceContainer)
                .clickable(onClickLabel = "Browse the catalogue", onClick = onCatalogue).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PicText("🤸", fontSize = 20.sp)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text("Browse the stretches", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                // "7 plans" counted the shelf; this counts what is actually new to you.
                val untried = untriedPlans(habits).size
                val count = catalogue(OwnStretches.all.collectAsState().value).size
                Text(
                    if (untried > 0) "$count stretches · $untried you haven't tried"
                    else "$count stretches · make your own",
                    style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                )
            }
            Text("›", fontSize = 24.sp, color = cs.onSurfaceVariant)
        }
    }
}

@Composable
private fun PlanRow(h: Habit, items: List<LibraryItem>) {
    val today = java.time.LocalDate.now()
    val day = h.dayOf(today)
    val stage = h.stageOn(day)
    val cs = MaterialTheme.colorScheme
    var open by remember(h.id) { mutableStateOf(false) }
    Card(colors = CardDefaults.cardColors(containerColor = cs.surfaceContainer)) {
        Column(
            Modifier.fillMaxWidth().clickable(onClickLabel = if (open) "Close" else "Do it now") { open = !open }.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(habitTitle(h, items), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                // Open, the doer prints the dose in full; printing it twice is just noise.
                if (!open) Text(
                    if (today in h.done) "✓ done" else stage?.let { label(it) } ?: "Finished",
                    style = MaterialTheme.typography.labelLarge, color = cs.primary,
                )
            }
            Text("Day ${day.coerceAtMost(h.totalDays)} of ${h.totalDays}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                (1..h.totalDays).forEach { d ->
                    val date = h.start.plusDays(d - 1L)
                    Box(
                        Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(2.dp))
                            .background(if (date in h.done) cs.primary else cs.surfaceContainerHighest),
                    )
                }
            }
            if (open && stage != null) HabitDoer(h, items, stage, day)
        }
    }
}


/** A dashed rounded outline, for the one row on a screen that adds rather than starts. */
internal fun Modifier.dashedBorder(color: Color, radius: Dp = 16.dp) = drawBehind {
    drawRoundRect(
        color, style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))),
        cornerRadius = CornerRadius(radius.toPx()),
    )
}
