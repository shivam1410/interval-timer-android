package com.shivam1410.intervaltimer

import android.content.Context
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Settings › Icons: the simple drawn icons, or the emoji they stand in for. */
object IconStyle {
    private lateinit var app: Context
    private val prefs get() = app.getSharedPreferences("icons", Context.MODE_PRIVATE)
    private val _simple = MutableStateFlow(true)
    val simple: StateFlow<Boolean> = _simple

    fun init(ctx: Context) {
        app = ctx.applicationContext
        _simple.value = prefs.getBoolean("simple", true)
    }

    fun set(simple: Boolean) {
        prefs.edit().putBoolean("simple", simple).apply()
        _simple.value = simple
    }
}

/** What a picture is about, which is what gives it its colour: work, rest or movement. */
enum class Tone { WORK, REST, MOVE }

data class Pic(val icon: Int, val tone: Tone)

/** The drawn icon for each emoji the app uses, and a few you are likely to give a routine. */
private val PICS = mapOf(
    "🎯" to Pic(R.drawable.pic_track_changes, Tone.WORK),
    "💻" to Pic(R.drawable.pic_laptop_mac, Tone.WORK),
    "💼" to Pic(R.drawable.pic_work, Tone.WORK),
    "☕" to Pic(R.drawable.pic_local_cafe, Tone.WORK),
    "🌿" to Pic(R.drawable.pic_spa, Tone.REST),
    "💤" to Pic(R.drawable.pic_zzz, Tone.REST),
    "🫁" to Pic(R.drawable.pic_air, Tone.REST),
    "🧘" to Pic(R.drawable.pic_self_improvement, Tone.REST),
    "🫥" to Pic(R.drawable.pic_hourglass_empty, Tone.REST),
    "📖" to Pic(R.drawable.pic_menu_book, Tone.REST),
    "📚" to Pic(R.drawable.pic_auto_stories, Tone.REST),
    "🧎" to Pic(R.drawable.pic_accessibility_new, Tone.MOVE),
    "🙆" to Pic(R.drawable.pic_emoji_people, Tone.MOVE),
    "🤸" to Pic(R.drawable.pic_sports_gymnastics, Tone.MOVE),
    "🧍" to Pic(R.drawable.pic_man, Tone.MOVE),
    "🦵" to Pic(R.drawable.pic_airline_seat_legroom_extra, Tone.MOVE),
    "🚶" to Pic(R.drawable.pic_directions_walk, Tone.MOVE),
    "🏃" to Pic(R.drawable.pic_directions_run, Tone.MOVE),
    "💪" to Pic(R.drawable.pic_fitness_center, Tone.MOVE),
    "🏋" to Pic(R.drawable.pic_fitness_center, Tone.MOVE),
    "👁" to Pic(R.drawable.pic_visibility, Tone.MOVE),
    "👀" to Pic(R.drawable.pic_visibility, Tone.MOVE),
    "🌧" to Pic(R.drawable.pic_grain, Tone.REST),
    "🌊" to Pic(R.drawable.pic_waves, Tone.REST),
    "⛈" to Pic(R.drawable.pic_thunderstorm, Tone.REST),
    "🏞" to Pic(R.drawable.pic_landscape, Tone.REST),
    "🔥" to Pic(R.drawable.pic_local_fire_department, Tone.REST),
    "🐋" to Pic(R.drawable.pic_scuba_diving, Tone.REST),
    "🥣" to Pic(R.drawable.pic_radio_button_checked, Tone.REST),
    "⚪" to Pic(R.drawable.pic_graphic_eq, Tone.REST),
    "🌸" to Pic(R.drawable.pic_equalizer, Tone.REST),
    "🟤" to Pic(R.drawable.pic_bar_chart, Tone.REST),
    "🌫" to Pic(R.drawable.pic_blur_on, Tone.REST),
    "🔇" to Pic(R.drawable.pic_volume_off, Tone.REST),
    "🔔" to Pic(R.drawable.pic_notifications, Tone.REST),
    "🛎" to Pic(R.drawable.pic_notifications, Tone.REST),
    "✏" to Pic(R.drawable.pic_edit, Tone.WORK),
    "🎨" to Pic(R.drawable.pic_palette, Tone.WORK),
    "🎵" to Pic(R.drawable.pic_music_note, Tone.MOVE),
    "▶" to Pic(R.drawable.pic_play_arrow, Tone.WORK),
    "🎬" to Pic(R.drawable.pic_movie, Tone.WORK),
    "🎧" to Pic(R.drawable.pic_headphones, Tone.REST),
    "🎙" to Pic(R.drawable.pic_mic, Tone.WORK),
    "📸" to Pic(R.drawable.pic_photo_camera, Tone.WORK),
    "🎂" to Pic(R.drawable.pic_cake, Tone.MOVE),
    "✈" to Pic(R.drawable.pic_flight, Tone.WORK),
    "🩺" to Pic(R.drawable.pic_medical_services, Tone.REST),
    "🍳" to Pic(R.drawable.pic_restaurant, Tone.WORK),
    "🍛" to Pic(R.drawable.pic_restaurant, Tone.WORK),
    "🍲" to Pic(R.drawable.pic_restaurant, Tone.WORK),
    "🍪" to Pic(R.drawable.pic_restaurant, Tone.WORK),
    "🎉" to Pic(R.drawable.pic_celebration, Tone.MOVE),
    "🗺" to Pic(R.drawable.pic_map, Tone.WORK),
    "🖥" to Pic(R.drawable.pic_co_present, Tone.WORK),
    "🔍" to Pic(R.drawable.pic_search, Tone.WORK),
    "🎓" to Pic(R.drawable.pic_school, Tone.WORK),
    "☀" to Pic(R.drawable.pic_wb_sunny, Tone.WORK),
    "🌙" to Pic(R.drawable.pic_nights_stay, Tone.MOVE),
    "🚪" to Pic(R.drawable.pic_door_front, Tone.REST),
    "⭐" to Pic(R.drawable.pic_star, Tone.WORK),
    "➕" to Pic(R.drawable.pic_add, Tone.WORK),
    "⏱" to Pic(R.drawable.pic_timer, Tone.WORK),
    "⏰" to Pic(R.drawable.pic_alarm, Tone.WORK),
    "💊" to Pic(R.drawable.pic_medication, Tone.REST),
    "🚿" to Pic(R.drawable.pic_shower, Tone.REST),
    "💧" to Pic(R.drawable.pic_local_drink, Tone.REST),
    "❤" to Pic(R.drawable.pic_favorite, Tone.MOVE),
    "🏠" to Pic(R.drawable.pic_home, Tone.WORK),
)

private val EMOJI = Regex("(" + PICS.keys.joinToString("|") { Regex.escape(it) } + ")\uFE0F?")

/** The drawn icon for [emoji]; null for one there is no drawing of, which stays an emoji. */
fun picOf(emoji: String): Pic? = PICS[picKey(emoji)]

/** An emoji without the invisible mark that only asks for its colour version. */
fun picKey(emoji: String) = emoji.trim().removeSuffix("\uFE0F")

/** Drawings that stand for a sound or a button, which say nothing on a routine. */
private val NOT_FOR_ROUTINES = setOf("➕", "▶", "🔇", "🥣", "⚪", "🌸", "🟤", "🌫")

/** What a routine can wear, work then rest then movement; a drawing several emoji share is offered once. */
fun pickableIcons(simple: Boolean): List<String> = PICS.entries
    .filter { it.key !in NOT_FOR_ROUTINES }
    .let { all -> if (simple) all.distinctBy { it.value.icon } else all }
    .sortedBy { it.value.tone }
    .map { (e, _) -> if (e.length == 1) e + "\uFE0F" else e } // ☀ and ✏ are plain text without the mark

/** [text] cut into plain runs and the emoji that have a drawing, in order. */
fun cutAtPics(text: String): List<Pair<String, Pic?>> = buildList {
    var at = 0
    EMOJI.findAll(text).forEach { m ->
        if (m.range.first > at) add(text.substring(at, m.range.first) to null)
        add(m.value to picOf(m.value))
        at = m.range.last + 1
    }
    if (at < text.length) add(text.substring(at) to null)
}

@Composable
private fun Tone.ink() = MaterialTheme.colorScheme.run { when (this@ink) { Tone.WORK -> primary; Tone.REST -> tertiary; Tone.MOVE -> secondary } }

/** The tile behind [emoji] in a list: its tone's own tint when drawn, grey behind an emoji. */
@Composable
internal fun picTile(emoji: String): Color {
    val simple by IconStyle.simple.collectAsState()
    return picOf(emoji)?.takeIf { simple }?.tone?.ink()?.copy(alpha = 0.14f) ?: MaterialTheme.colorScheme.surfaceContainerHighest
}

/**
 * Text that may hold an emoji, drawn the way Settings › Icons says. An emoji on its own takes its
 * tone's colour unless [color] is given; one inside a line takes the line's.
 */
@Composable
internal fun PicText(
    text: String, modifier: Modifier = Modifier, color: Color = Color.Unspecified, fontSize: TextUnit = TextUnit.Unspecified,
    style: TextStyle = LocalTextStyle.current, fontWeight: FontWeight? = null, letterSpacing: TextUnit = TextUnit.Unspecified,
    textAlign: TextAlign? = null, maxLines: Int = Int.MAX_VALUE, overflow: TextOverflow = TextOverflow.Clip,
) {
    val simple by IconStyle.simple.collectAsState()
    val parts = if (simple) cutAtPics(text) else emptyList()
    if (parts.none { it.second != null }) {
        Text(text, modifier, color, fontSize = fontSize, style = style, fontWeight = fontWeight, letterSpacing = letterSpacing, textAlign = textAlign, maxLines = maxLines, overflow = overflow)
        return
    }
    val alone = parts.size == 1
    val inline = parts.mapIndexedNotNull { i, (_, pic) ->
        pic?.let {
            "$i" to InlineTextContent(Placeholder(1.25.em, 1.25.em, PlaceholderVerticalAlign.TextCenter)) {
                val line = color.takeOrElse { style.color }.takeOrElse { androidx.compose.material3.LocalContentColor.current }
                Icon(painterResource(pic.icon), null, Modifier.fillMaxSize(), tint = if (alone) color.takeOrElse { pic.tone.ink() } else line)
            }
        }
    }.toMap()
    val drawn = buildAnnotatedString {
        parts.forEachIndexed { i, (run, pic) -> if (pic == null) append(run) else appendInlineContent("$i", run) }
    }
    Text(
        drawn, modifier, color, fontSize = fontSize, style = style, fontWeight = fontWeight, letterSpacing = letterSpacing,
        textAlign = textAlign, maxLines = maxLines, overflow = overflow, inlineContent = inline,
    )
}
