package com.shivam1410.intervaltimer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Pick a routine's icon by tapping one, or type any emoji of your own. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun IconPicker(current: String, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val simple by IconStyle.simple.collectAsState()
    var own by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pick an icon") },
        text = {
            Column {
                FlowRow(
                    Modifier.fillMaxWidth().heightIn(max = 380.dp).verticalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    pickableIcons(simple).forEach { e ->
                        val on = if (simple) picOf(e)?.icon == picOf(current)?.icon else picKey(e) == picKey(current)
                        val shape = RoundedCornerShape(14.dp)
                        Box(
                            Modifier.size(48.dp).clip(shape).background(picTile(e))
                                .then(if (on) Modifier.border(2.dp, cs.primary, shape) else Modifier)
                                .selectable(on) { onPick(e) },
                            contentAlignment = Alignment.Center,
                        ) { PicText(e, fontSize = 20.sp) }
                    }
                }
                OutlinedTextField(
                    own, { own = it.clip(2) }, Modifier.fillMaxWidth().padding(top = 12.dp), singleLine = true,
                    label = { Text("Or type an emoji") }, shape = RoundedCornerShape(12.dp),
                )
            }
        },
        confirmButton = { TextButton({ onPick(own.trim()) }, enabled = own.isNotBlank()) { Text("Use emoji") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}
