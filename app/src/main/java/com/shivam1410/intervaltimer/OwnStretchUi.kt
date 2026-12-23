package com.shivam1410.intervaltimer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

private val FieldShape = RoundedCornerShape(12.dp)

/**
 * Make a stretch of your own, or change one ([id]): its name, how to do it, whether you count or hold it, and
 * what moves: a figure drawn for you (offered only once there is a key), a GIF or video of yours, or nothing.
 * Nothing is kept until Save. Days, sets and reminders belong to the routine it joins.
 */
@Composable
fun OwnStretchForm(id: String?, onBack: () -> Unit, onSaved: (String) -> Unit) {
    val old = remember(id) { id?.let(OwnStretches::find) }
    val own by OwnStretches.all.collectAsState()
    val hasKey by FigureAi.hasKey.collectAsState()
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    var name by rememberSaveable { mutableStateOf(old?.name.orEmpty()) }
    var how by rememberSaveable { mutableStateOf(old?.how.orEmpty()) }
    var hold by rememberSaveable { mutableStateOf(old?.hold ?: false) }
    var figure by rememberSaveable { mutableStateOf(old?.figure.orEmpty()) }
    var clip by rememberSaveable { mutableStateOf(old?.clip.orEmpty()) }
    var wrong by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf("") }
    // ponytail: turning the phone while it draws drops that try; move it out of the form if it ever costs more than a tap
    var drawing by remember { mutableStateOf(false) }
    var importing by remember { mutableStateOf(false) }
    val busy = drawing || importing
    val taken = nameTaken(name, old?.id.orEmpty(), own)

    /** One animation at a time; a clip brought in here and not saved isn't kept. */
    fun show(newFigure: String = "", newClip: String = "") {
        if (clip != old?.clip) OwnStretches.dropClip(clip)
        figure = newFigure
        clip = newClip
        wrong = ""
        error = ""
    }
    fun leave() {
        if (clip != old?.clip) OwnStretches.dropClip(clip)
        onBack()
    }
    fun make() {
        focus.clearFocus() // or the keyboard hides what is being drawn
        drawing = true
        error = ""
        val ask = FigureAsk(name.trim(), how.trim(), hold, if (wrong.isBlank()) "" else figure, wrong.trim())
        scope.launch {
            try {
                show(newFigure = withContext(Dispatchers.IO) { FigureAi.make(ask) })
            } catch (e: FigureFailed) {
                error = e.message.orEmpty() // what you typed and the last figure stay
            } finally {
                drawing = false
            }
        }
    }
    val pickPhoto = rememberClipPicker({ importing = it }) { show(newClip = it) }
    val pickFile = rememberClipFilePicker({ importing = it }) { show(newClip = it) }
    BackHandler { leave() }

    Column(Modifier.fillMaxSize().imePadding().padding(horizontal = 20.dp)) {
        ScreenBar(if (old == null) "New stretch" else "Edit stretch", onBack = ::leave)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            FormLabel("WHAT IT IS")
            OutlinedTextField(
                name, { name = it.clip(40) }, Modifier.fillMaxWidth(), label = { Text("Name") }, singleLine = true, shape = FieldShape,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences), isError = taken,
                supportingText = if (taken) ({ Text("There is already a stretch with this name") }) else null,
            )
            OutlinedTextField(
                how, { how = it.clip(300) }, Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text("How to do it (optional)") },
                minLines = 2, maxLines = 5, shape = FieldShape, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )

            FormLabel("HOW YOU MEASURE IT")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LengthChip("Count reps", !hold, Modifier.weight(1f)) { hold = false }
                LengthChip("Hold for seconds", hold, Modifier.weight(1f)) { hold = true }
            }
            Text(
                "You pick how many when you add it to a routine.", Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
            )

            FormLabel("WHAT MOVES")
            val shown = figure.isNotEmpty() || clip.isNotEmpty()
            if (clip.isNotEmpty()) LoopingClip(clip) else if (figure.isNotEmpty()) FigureDemo(figure)
            if (error.isNotEmpty()) Text(error, Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.bodyMedium, color = cs.error)
            if (busy) Row(Modifier.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                Text(if (importing) "  Adding the clip…" else "  Drawing the figure…", color = cs.onSurfaceVariant)
            } else if (figure.isNotEmpty() && hasKey) {
                OutlinedTextField(
                    wrong, { wrong = it.clip(200) }, Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text("What is off? (optional)") },
                    placeholder = { Text("The knee should bend more") }, maxLines = 3, shape = FieldShape,
                )
                OutlinedButton(::make, Modifier.fillMaxWidth().padding(top = 8.dp).height(48.dp), enabled = name.isNotBlank(), shape = FieldShape) { Text("Draw it again") }
            } else if (hasKey) {
                Button(::make, Modifier.fillMaxWidth().padding(top = if (shown) 12.dp else 0.dp).height(48.dp), enabled = name.isNotBlank(), shape = FieldShape) {
                    Text(if (shown) "Make a figure instead" else "Make a figure")
                }
                Text(
                    if (name.isBlank()) "Give it a name first. The figure is drawn from that and how to do it." else "Drawn by Claude from the name and how to do it.",
                    Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                )
            }
            Text(
                when {
                    clip.isNotEmpty() -> "Use another GIF or video"
                    figure.isNotEmpty() -> "Use a GIF or video of yours instead"
                    hasKey -> "Or attach a GIF or video"
                    else -> "Attach a GIF or video, if you have one"
                },
                Modifier.padding(top = 14.dp, bottom = 6.dp), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(pickPhoto, Modifier.weight(1f).height(48.dp), enabled = !busy, shape = FieldShape) { Text("From Photos") }
                OutlinedButton(pickFile, Modifier.weight(1f).height(48.dp), enabled = !busy, shape = FieldShape) { Text("From Files") }
            }
            if (shown && !busy) TextButton({ show() }) { Text("Remove the animation") }
        }
        Row(
            Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
        ) {
            TextButton(::leave) { Text("Cancel") }
            Button(
                {
                    val s = OwnStretch(old?.id ?: UUID.randomUUID().toString().take(8), name.trim(), how.trim(), hold, figure, clip, 0)
                    OwnStretches.save(s)
                    onSaved(s.id)
                },
                enabled = name.isNotBlank() && !taken && !busy, shape = RoundedCornerShape(14.dp),
            ) { Text("Save") }
        }
    }
}

/** Asks before a stretch of yours goes, naming the routines it goes from. */
@Composable
fun DeleteStretchDialog(s: OwnStretch, onDismiss: () -> Unit) {
    val routines by Routines.all.collectAsState()
    val habits by Habits.all.collectAsState()
    val inside = remember(routines, habits) { routinesWith(s.id, routines, habits).joinToString(" and ") { it.name } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete ${s.name}?") },
        text = { Text(if (inside.isEmpty()) "It isn't in any routine." else "It also comes out of $inside. The days you did it stay in your record.") },
        confirmButton = {
            TextButton({ onDismiss(); OwnStretches.delete(s.id) }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text("Delete") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}

/** Settings › Claude: the key that lets the stretch form draw figures. */
@Composable
fun ClaudeSection() {
    val hasKey by FigureAi.hasKey.collectAsState()
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val web = LocalUriHandler.current
    Section("API KEY") {
        Text(
            "With a key, Claude can draw the moving figure for a stretch you make. Each try should cost well under a cent, billed to your " +
                "Anthropic account. It is sent only what is in the stretch's form.",
            style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
        )
        if (hasKey) {
            Text("Your key is saved on this phone, encrypted. It isn't backed up or synced.", style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(FigureAi::forgetKey) { Text("Remove key") }
        } else {
            var key by remember { mutableStateOf("") }
            var busy by remember { mutableStateOf(false) }
            var error by remember { mutableStateOf("") }
            OutlinedTextField(
                key, { key = it.trim() }, Modifier.fillMaxWidth(), label = { Text("Claude API key") }, singleLine = true, shape = FieldShape,
                visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            )
            if (error.isNotEmpty()) Text(error, style = MaterialTheme.typography.bodySmall, color = cs.error)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({
                    busy = true
                    scope.launch {
                        error = withContext(Dispatchers.IO) { FigureAi.saveKey(key) }.orEmpty()
                        busy = false
                    }
                }, enabled = key.isNotEmpty() && !busy) { Text(if (busy) "Checking…" else "Save") }
                TextButton({ web.openUri("https://platform.claude.com/settings/keys") }) { Text("Get a key") }
            }
        }
    }
}
