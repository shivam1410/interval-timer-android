package com.shivam1410.intervaltimer

import android.util.Log
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A stretch of yours ([ownDemo]), or a built-in movement demo ([DEMOS], [FIGURES]) looping on a Canvas in theme colours; a circuit ([CIRCUITS]) plays its moves in turn; nothing if [id] is unknown. */
@Composable
fun MovementDemo(id: String, height: Dp = 200.dp, clockMs: Long? = null) {
    val own = ownIdOf(id)
    if (own != null) return OwnMedia(own, height, clockMs)
    FIGURES[id]?.let { return FigureDemo(it, height, clockMs) }
    val circuit = CIRCUITS[id]
    if (circuit == null && DEMOS[id] == null) return
    val cs = MaterialTheme.colorScheme
    val (ink, line, accent) = Triple(cs.onSurface, cs.outline, cs.primary)
    val ms by rememberClock(id, clockMs)
    Canvas(Modifier.fillMaxWidth().height(height).semantics { contentDescription = "Animation of the movement" }) {
        // A circuit shows each move for one of its loops, then the next.
        val demo = circuit?.let { DEMOS.getValue(it[(ms / DEMOS.getValue(it.first().demo).loopMs % it.size).toInt()].demo) } ?: DEMOS.getValue(id)
        val s = minOf(size.width / DEMO_W, size.height / DEMO_H)
        val ox = (size.width - DEMO_W * s) / 2
        val oy = (size.height - DEMO_H * s) / 2
        fun o(p: Pt) = Offset(ox + p.x * s, oy + p.y * s)
        val w = 3f * s
        if (demo.wall) drawLine(line, o(Pt(WALL_X, 4f)), o(Pt(WALL_X, FLOOR_Y)), w, StrokeCap.Round)
        drawLine(line, o(Pt(12f, FLOOR_Y)), o(Pt(150f, FLOOR_Y)), w, StrokeCap.Round)
        demo.pads.forEach { (a, b) -> drawLine(line, o(a), o(b), w * 2, StrokeCap.Round) }
        demo.arrow?.let { (a, b) ->
            drawLine(accent, o(a), o(b), w, StrokeCap.Round)
            // Arrow head: two short strokes back from the tip at ±30°.
            val ang = kotlin.math.atan2(b.y - a.y, b.x - a.x)
            listOf(ang + 2.6f, ang - 2.6f).forEach { t -> drawLine(accent, o(b), o(Pt(b.x + 6f * kotlin.math.cos(t), b.y + 6f * kotlin.math.sin(t))), w, StrokeCap.Round) }
        }
        val pose = poseAt(demo, ms)
        demo.bones.forEachIndexed { i, (a, b) ->
            val moving = i == demo.bones.lastIndex
            drawLine(if (moving) accent else ink, o(pose.getValue(a)), o(pose.getValue(b)), if (moving) w * 1.2f else w, StrokeCap.Round)
        }
        drawCircle(ink, HEAD_R * s, o(pose.getValue(Joint.HEAD)), style = Stroke(w))
    }
}

/** Ms since [id] came on screen, every frame; or [clockMs] when something else (the rep counter) drives it. */
@Composable
private fun rememberClock(id: String, clockMs: Long?): State<Long> {
    val ms = remember { mutableLongStateOf(0L) }
    LaunchedEffect(id, clockMs == null) {
        if (clockMs != null) return@LaunchedEffect
        val start = withInfiniteAnimationFrameMillis { it }
        while (true) withInfiniteAnimationFrameMillis { ms.longValue = it - start } // stops with the composable
    }
    return if (clockMs == null) ms else rememberUpdatedState(clockMs)
}

/** What moves for a stretch of yours: your clip, its figure, or nothing. */
@Composable
private fun OwnMedia(id: String, height: Dp, clockMs: Long?) {
    val s = OwnStretches.all.collectAsState().value.firstOrNull { it.id == id } ?: return
    if (s.clip.isNotEmpty()) LoopingClip(s.clip, height) else if (s.figure.isNotEmpty()) FigureDemo(s.figure, height, clockMs)
}

/** The figure of [recipe], worked out off the main thread; null until then, and for one that can't be drawn. */
@Composable
fun rememberFigure(recipe: String): Figure? = produceState<Figure?>(null, recipe) {
    value = if (recipe.isEmpty()) null else withContext(Dispatchers.Default) {
        try {
            Figure(parseFigure(recipe))
        } catch (e: BadFigure) { // checked before it was saved, so only a damaged sync gets here
            Log.w("DemoUi", "Can't draw a stretch's figure", e)
            null
        }
    }
}.value

/** A figure drawn from a recipe (Figure.kt), looping in the look of the built-in ones. */
@Composable
fun FigureDemo(recipe: String, height: Dp = 200.dp, clockMs: Long? = null) {
    val figure = rememberFigure(recipe)
    val cs = MaterialTheme.colorScheme
    val (ink, line, accent) = Triple(cs.onSurface, cs.outline, cs.primary)
    val ms by rememberClock(recipe, clockMs)
    Canvas(Modifier.fillMaxWidth().height(height).semantics { contentDescription = "Animation of the movement" }) {
        val f = figure ?: return@Canvas
        val s = minOf(size.width / DEMO_W, size.height / DEMO_H)
        val ox = (size.width - DEMO_W * s) / 2
        val oy = (size.height - DEMO_H * s) / 2
        fun o(p: Pt) = Offset(ox + p.x * s, oy + p.y * s)
        val w = 3f * s
        f.wallX?.let { drawLine(line, o(Pt(it, 4f)), o(Pt(it, FLOOR_Y)), w, StrokeCap.Round) }
        drawLine(line, o(Pt(4f, FLOOR_Y)), o(Pt(DEMO_W - 4f, FLOOR_Y)), w, StrokeCap.Round)
        val frame = f.at(ms % f.loopMs)
        // The limb on the far side goes behind and fainter, or two legs read as one knot.
        frame.bones.sortedByDescending { it.far }.forEach { b ->
            val c = if (b.accent) accent else ink
            drawLine(if (b.far) c.copy(alpha = 0.45f) else c, o(b.from), o(b.to), if (b.accent) w * 1.2f else w, StrokeCap.Round)
        }
        drawCircle(ink, HEAD_R * frame.scale * s, o(frame.joints.getValue(Body.HEAD)), style = Stroke(w))
    }
}

/** Your own clip if there is one, else the built-in demo, else nothing at all (no empty box). */
@Composable
fun ExerciseMedia(clip: String?, demo: String?, height: Dp = 200.dp) {
    when {
        !clip.isNullOrEmpty() -> LoopingClip(clip, height)
        !demo.isNullOrEmpty() -> MovementDemo(demo, height)
    }
}
