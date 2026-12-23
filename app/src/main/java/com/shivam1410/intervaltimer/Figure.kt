package com.shivam1410.intervaltimer

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

// Your own stretch's figure: a side view facing right, moved by joint angles. The recipe (FigureRecipe.kt) says
// which way each part points; this file owns everything a recipe can get wrong: bone lengths, which way a knee
// folds, and hands and feet that stay where they touch. Pure maths, unit-tested in FigureTest.

/** A straight part of the body; [len] in the units of the built-in figures (Pose.kt). */
enum class Seg(val len: Float) {
    LOWER_BACK(24.5f), UPPER_BACK(24.5f), HEAD(11f), UPPER_ARM(22f), FORE_ARM(22f), THIGH(30f), SHIN(30f), FOOT(22f),
    UPPER_ARM2(22f), FORE_ARM2(22f), THIGH2(30f), SHIN2(30f), FOOT2(22f),
}

enum class Body { HIP, WAIST, NECK, HEAD, SHOULDER, ELBOW, HAND, KNEE, HEEL, TOE, ELBOW2, HAND2, KNEE2, HEEL2, TOE2 }

enum class Touch { NONE, FLOOR, WALL, ANKLE, TOES }
enum class Wall { NONE, BEHIND, FRONT }

/** One key pose: [angles] point each part (0 = forward, 90 = up), all of them absolute. */
data class FigurePose(val holdMs: Int, val moveMs: Int, val angles: Map<Seg, Float>, val hand: Touch, val hand2: Touch)

/** [arm2] and [leg2]: whether the other limb is drawn apart from the first. */
data class FigureRecipe(val anchor: Body, val wall: Wall, val accent: Set<Seg>, val poses: List<FigurePose>, val arm2: Boolean, val leg2: Boolean)

data class Bone(val from: Pt, val to: Pt, val far: Boolean, val accent: Boolean)
data class FigureFrame(val joints: Map<Body, Pt>, val bones: List<Bone>, val scale: Float)

private const val SHOULDER_AT = 14.5f // along the upper back from the waist: a little below the neck
private const val BODY_R = 6f // lying down, the line through the trunk is this far off the floor
private const val LIMB_R = 2f
private const val STEP_PX = 15f // a foot that moves less than this between poses is meant to stay
private const val MAX_TIP = 30.0
private const val MAX_FOLD = -155f // a knee, heel to seat
private const val HIP_SHUT = -25f // thigh against the back's line, folded chest to legs
private const val HIP_OPEN = 145f // and with the leg out behind
private const val MAX_RAISE = 20
private const val ELBOW_SLIDE = 30

private val ARM = setOf(Body.ELBOW, Body.HAND, Body.ELBOW2, Body.HAND2)
private val TRUNK = setOf(Body.HIP, Body.WAIST, Body.NECK)

private class Limb(val upper: Seg, val lower: Seg, val root: Body, val end: Body, val bend: Int)

private val ARM_1 = Limb(Seg.UPPER_ARM, Seg.FORE_ARM, Body.SHOULDER, Body.HAND, 1)
private val ARM_2 = Limb(Seg.UPPER_ARM2, Seg.FORE_ARM2, Body.SHOULDER, Body.HAND2, 1)
private val LEG_1 = Limb(Seg.THIGH, Seg.SHIN, Body.HIP, Body.HEEL, -1)
private val LEG_2 = Limb(Seg.THIGH2, Seg.SHIN2, Body.HIP, Body.HEEL2, -1)

private fun rad(deg: Float) = deg * PI / 180
private fun wrap(deg: Float): Float = ((deg % 360 + 540) % 360) - 180
private fun mix(a: Float, b: Float, f: Float) = a + (b - a) * f
private fun mix(a: Pt, b: Pt, f: Float) = Pt(mix(a.x, b.x, f), mix(a.y, b.y, f))
private fun ease(f: Float) = (1 - cos(f * PI).toFloat()) / 2

/** A part whose angle is kept relative to the part it hangs from, within what a body can do. */
private class Hinge(val part: Seg, val on: Seg, val range: ClosedFloatingPointRange<Float>) {
    private val middle = (range.start + range.endInclusive) / 2
    /** Counted from the middle of the range, so easing always goes the way the joint can turn: an arm rises in front. */
    fun of(part: Float, on: Float) = middle + wrap(part - on - middle)
}

private val HINGES = listOf(
    Hinge(Seg.UPPER_BACK, Seg.LOWER_BACK, -75f..45f), Hinge(Seg.HEAD, Seg.UPPER_BACK, -80f..60f),
    Hinge(Seg.UPPER_ARM, Seg.UPPER_BACK, -240f..20f), Hinge(Seg.UPPER_ARM2, Seg.UPPER_BACK, -240f..20f),
    Hinge(Seg.FORE_ARM, Seg.UPPER_ARM, 0f..150f), Hinge(Seg.FORE_ARM2, Seg.UPPER_ARM2, 0f..150f),
    Hinge(Seg.THIGH, Seg.LOWER_BACK, -215f..-25f), Hinge(Seg.THIGH2, Seg.LOWER_BACK, -215f..-25f),
    Hinge(Seg.SHIN, Seg.THIGH, MAX_FOLD..0f), Hinge(Seg.SHIN2, Seg.THIGH2, MAX_FOLD..0f),
    Hinge(Seg.FOOT, Seg.SHIN, -20f..130f), Hinge(Seg.FOOT2, Seg.SHIN2, -20f..130f),
)

/** Hips can't fold past the legs or bend far backwards: the back gives way in front, the leg behind. */
private fun openHips(a: Map<Seg, Float>): Map<Seg, Float> = listOf(Seg.THIGH, Seg.THIGH2).fold(a) { b, thigh ->
    val hip = wrap(b.getValue(thigh) - b.getValue(Seg.LOWER_BACK))
    when {
        hip <= HIP_SHUT || hip >= HIP_OPEN -> b
        hip < (HIP_SHUT + HIP_OPEN) / 2 -> b + listOf(Seg.LOWER_BACK, Seg.UPPER_BACK, Seg.HEAD).map { it to b.getValue(it) + hip - HIP_SHUT }
        else -> b + (thigh to b.getValue(thigh) + HIP_OPEN - hip)
    }
}

/** Angles with every hinge relative ("the knee is bent 90°"), which is what gets eased between poses. */
private typealias Bends = Map<Seg, Float>

private fun bends(angles: Map<Seg, Float>): Bends =
    openHips(angles).let { a -> a + HINGES.map { it.part to it.of(a.getValue(it.part), a.getValue(it.on)).coerceIn(it.range) } }

private fun absolute(b: Bends): Map<Seg, Float> =
    HINGES.fold(b) { a, h -> a + (h.part to a.getValue(h.on) + b.getValue(h.part)) }

private fun step(p: Pt, deg: Float, len: Float) = Pt(p.x + len * cos(rad(deg)).toFloat(), p.y - len * sin(rad(deg)).toFloat())

/** What a frame must respect: where each touching hand is, and where the foot that isn't the anchor stays. */
private data class Holds(val hand: Pt? = null, val hand2: Pt? = null, val onFloor: Boolean = false, val foot: Pt? = null)

/** The anchor to use: a leg kneeling throughout, if the recipe names the other one, because a knee is what really stays put. */
private fun steady(r: FigureRecipe): Body {
    fun kneels(shin: Seg, thigh: Seg) = r.poses.all { abs(wrap(it.angles.getValue(shin) - 180)) < 25 && wrap(it.angles.getValue(thigh)) in -150f..-30f }
    val (one, two) = kneels(Seg.SHIN, Seg.THIGH) to kneels(Seg.SHIN2, Seg.THIGH2)
    return when { one && !two -> Body.KNEE; two && !one -> Body.KNEE2; else -> r.anchor }
}

class Figure(private val r: FigureRecipe) {
    private val anchor = steady(r)
    private data class Key(val b: Bends, val holds: Holds, val joints: Map<Body, Pt>)

    val loopMs: Long = r.poses.sumOf { (it.holdMs + it.moveMs).toLong() }

    private val otherLeg = if (anchor.name.endsWith("2")) LEG_1 else LEG_2
    private val otherToe = if (otherLeg === LEG_1) Body.TOE else Body.TOE2
    /** The leg being stood or knelt on: it decides where the floor is. Sitting or lying (anchor: hip) everything does. */
    private val support = when (anchor) {
        Body.HIP -> null
        Body.HEEL2, Body.TOE2, Body.KNEE2 -> setOf(Body.KNEE2, Body.HEEL2, Body.TOE2)
        else -> setOf(Body.KNEE, Body.HEEL, Body.TOE)
    }
    private var wallAt: Float? = handWall() // before scaling
    private val keys: List<Key> = settle()
    private val scale: Float
    private val mid: Float

    init {
        val all = (0L until loopMs step 16).flatMap { place(it).entries }
        if (r.wall == Wall.BEHIND && wallAt == null) wallAt = all.minOf { (b, p) -> p.x - r(b) } - LIMB_R
        else if (r.wall == Wall.FRONT && wallAt == null) wallAt = all.maxOf { (b, p) -> p.x + r(b) } + LIMB_R
        val left = minOf(all.minOf { (b, p) -> p.x - r(b) }, wallAt ?: Float.MAX_VALUE)
        val right = maxOf(all.maxOf { (b, p) -> p.x + r(b) }, wallAt ?: -Float.MAX_VALUE)
        val top = all.minOf { (b, p) -> p.y - r(b) }
        scale = minOf(1f, (DEMO_W - 8) / (right - left), (FLOOR_Y - 4) / -top)
        mid = (left + right) / 2
    }

    /** Where the wall stands in the drawing, or null for none. */
    val wallX: Float? = wallAt?.let(::boxX)

    private fun boxX(x: Float) = (DEMO_W / 2 + (x - mid) * scale).coerceIn(LIMB_R, DEMO_W - LIMB_R)

    /** The figure [ms] into the loop, in the 160 × 165 box of the built-in ones. */
    fun at(ms: Long): FigureFrame {
        val j = place(ms % loopMs).mapValues { (_, p) -> Pt(boxX(p.x), FLOOR_Y + p.y * scale) }
        fun bone(a: Body, b: Body, s: Seg, far: Boolean = false) = Bone(j.getValue(a), j.getValue(b), far, s in r.accent)
        val far = buildList {
            if (r.leg2) { add(bone(Body.HIP, Body.KNEE2, Seg.THIGH2, true)); add(bone(Body.KNEE2, Body.HEEL2, Seg.SHIN2, true)); add(bone(Body.HEEL2, Body.TOE2, Seg.FOOT2, true)) }
            if (r.arm2) { add(bone(Body.SHOULDER, Body.ELBOW2, Seg.UPPER_ARM2, true)); add(bone(Body.ELBOW2, Body.HAND2, Seg.FORE_ARM2, true)) }
        }
        return FigureFrame(
            j, far + listOf(
                bone(Body.HIP, Body.WAIST, Seg.LOWER_BACK), bone(Body.WAIST, Body.NECK, Seg.UPPER_BACK),
                bone(Body.HIP, Body.KNEE, Seg.THIGH), bone(Body.KNEE, Body.HEEL, Seg.SHIN), bone(Body.HEEL, Body.TOE, Seg.FOOT),
                bone(Body.SHOULDER, Body.ELBOW, Seg.UPPER_ARM), bone(Body.ELBOW, Body.HAND, Seg.FORE_ARM),
            ), scale,
        )
    }

    private fun place(ms: Long): Map<Body, Pt> {
        var t = ms
        val i = r.poses.indexOfFirst { p -> (t < p.holdMs + p.moveMs).also { if (!it) t -= p.holdMs + p.moveMs } }
        val pose = r.poses[i]
        val a = keys[i]
        val n = (i + 1) % keys.size
        val b = keys[n]
        if (t <= pose.holdMs) return a.joints
        val f = ease((t - pose.holdMs).toFloat() / pose.moveMs)
        val to = r.poses[n]
        fun both(x: Pt?, y: Pt?, same: Boolean) = if (same && x != null && y != null) mix(x, y, f) else null
        val holds = Holds(
            both(a.holds.hand, b.holds.hand, pose.hand == to.hand), both(a.holds.hand2, b.holds.hand2, pose.hand2 == to.hand2),
            a.holds.onFloor && b.holds.onFloor, both(a.holds.foot, b.holds.foot, true),
        )
        return solve(a.b.mapValues { (s, v) -> mix(v, b.b.getValue(s), f) }, holds).second
    }

    private fun r(b: Body) = if (b == Body.HEAD) HEAD_R else LIMB_R

    /** Where a wall that hands touch stands: at the hands' reach, but never inside the body. Null when none do. */
    private fun handWall(): Float? {
        val touching = r.poses.filter { it.hand == Touch.WALL || it.hand2 == Touch.WALL }.ifEmpty { return null }
        val hands = touching.take(1).flatMap { p -> stand(bends(p.angles)).let { listOfNotNull(it[Body.HAND].takeIf { p.hand == Touch.WALL }, it[Body.HAND2].takeIf { p.hand2 == Touch.WALL }) } }.map { it.x }
        // Leaning into a wall in front is held back at the wall (shortOfWall), so only the poses up to the first touch count.
        val poses = if (r.wall == Wall.FRONT) r.poses.take(r.poses.indexOf(touching.first()) + 1) else r.poses
        val body = poses.flatMap { stand(bends(it.angles)).filterKeys { k -> k !in ARM }.entries }
        return if (r.wall == Wall.FRONT) maxOf(hands.max(), body.maxOf { (k, p) -> p.x + r(k) } + LIMB_R)
        else minOf(hands.min(), body.minOf { (k, p) -> p.x - r(k) } - LIMB_R)
    }

    /** Each key pose with its contacts made, in order, so a hand or foot that stays put keeps the place it first took. */
    private fun settle(): List<Key> = r.poses.fold(emptyList()) { done, p ->
        val last = done.lastOrNull()
        val was = r.poses.getOrNull(done.size - 1)
        val b = shortOfWall(straighten(foldToHand(bends(p.angles), p), p), last?.b)
        val floor = p.hand == Touch.FLOOR || p.hand2 == Touch.FLOOR
        val free = solve(b, Holds(onFloor = floor)).second
        fun hold(touch: Touch, before: Touch?, kept: Pt?, hand: Body): Pt? {
            val at = free.getValue(hand)
            val foot2 = r.leg2
            return when (touch) {
                Touch.NONE -> null
                Touch.FLOOR -> kept.takeIf { before == touch } ?: clearElbow(b, free, if (hand == Body.HAND) ARM_1 else ARM_2, at.x)
                Touch.WALL -> kept.takeIf { before == touch } ?: Pt(wallAt ?: at.x, at.y)
                Touch.ANKLE -> free.getValue(if (foot2) Body.HEEL2 else Body.HEEL)
                Touch.TOES -> free.getValue(if (foot2) Body.TOE2 else Body.TOE)
            }
        }
        val heel = free.getValue(otherLeg.end)
        val before = last?.joints?.get(otherLeg.end)
        fun down(q: Pt) = q.y > -6f
        val stays = before != null && down(before) && down(heel) && abs(before.x - heel.x) < STEP_PX
        val foot = if (!r.leg2 || !down(heel)) null else Pt(if (stays && before != null) before.x else heel.x, heel.y + sink(free))
        val holds = Holds(hold(p.hand, was?.hand, last?.holds?.hand, Body.HAND), hold(p.hand2, was?.hand2, last?.holds?.hand2, Body.HAND2), floor, foot)
        val (solved, joints) = solve(b, holds)
        done + Key(solved, holds, joints)
    }

    /** Leaning into a wall goes only as far as the wall: back towards the pose before until head and knees are clear of it. */
    private fun shortOfWall(b: Bends, before: Bends?): Bends {
        val wall = wallAt.takeIf { r.wall == Wall.FRONT } ?: return b
        if (before == null) return b
        fun lean(f: Float) = b.mapValues { (s, v) -> mix(before.getValue(s), v, f) }
        fun clear(q: Bends) = stand(q).all { (k, p) -> k in ARM || p.x + r(k) + LIMB_R <= wall }
        return lean((20 downTo 1).map { it / 20f }.firstOrNull { clear(lean(it)) } ?: 0f)
    }

    /** How far down (or, negative, up) the foot that isn't stood on has to go to rest on the floor. */
    private fun sink(j: Map<Body, Pt>) = -LIMB_R - maxOf(j.getValue(otherLeg.end).y, j.getValue(otherToe).y)

    /** On hands and knees with straight arms, the chest comes up to the arms' length instead of the elbows folding. */
    private fun straighten(b: Bends, p: FigurePose): Bends {
        val arms = Seg.UPPER_ARM.len + Seg.FORE_ARM.len - 1
        if (p.hand != Touch.FLOOR || b.getValue(Seg.FORE_ARM) > 15 || anchor in setOf(Body.TOE, Body.TOE2)) return b
        fun up(deg: Int) = tip(b, deg.toFloat()) + listOf(Seg.THIGH, Seg.THIGH2, Seg.UPPER_ARM, Seg.UPPER_ARM2).map { it to b.getValue(it) - deg }
        return up((0 until MAX_RAISE).firstOrNull { -LIMB_R - stand(up(it)).getValue(Body.SHOULDER).y >= arms } ?: MAX_RAISE)
    }

    /** Where a hand near [x] can rest on the floor without its elbow going through it. */
    private fun clearElbow(b: Bends, j: Map<Body, Pt>, arm: Limb, x: Float): Pt {
        val elbow = if (arm === ARM_1) Body.ELBOW else Body.ELBOW2
        val near = (0..ELBOW_SLIDE).flatMap { listOf(x - it, x + it) }.map { Pt(it, -LIMB_R) }
        return near.firstOrNull { stand(reach(b, j, arm, it)).getValue(elbow).y <= -LIMB_R } ?: near.first()
    }

    /** A foot held behind you that the hand can't reach comes up to it: the knee folds as far as it takes. */
    private fun foldToHand(b: Bends, p: FigurePose): Bends {
        if (!r.leg2 || Touch.ANKLE !in setOf(p.hand, p.hand2)) return b
        fun gap(q: Bends) = stand(q).let { hypot(it.getValue(Body.HEEL2).x - it.getValue(Body.SHOULDER).x, it.getValue(Body.HEEL2).y - it.getValue(Body.SHOULDER).y) }
        val folds = generateSequence(b.getValue(Seg.SHIN2)) { (it - 5).takeIf { d -> d >= MAX_FOLD } }.map { b + (Seg.SHIN2 to it) }
        return folds.firstOrNull { gap(it) < Seg.UPPER_ARM.len + Seg.FORE_ARM.len } ?: folds.minBy(::gap)
    }

    /** The pose on the floor with its contacts made: the bends after the corrections, and where every joint is. */
    private fun solve(start: Bends, holds: Holds): Pair<Bends, Map<Body, Pt>> {
        var b = start
        var j = stand(b)
        // Hands that should reach the floor but can't: tip the whole body down about the anchor.
        if (holds.onFloor) {
            val reach = Seg.UPPER_ARM.len + Seg.FORE_ARM.len - 0.5f + LIMB_R
            fun short(q: Map<Body, Pt>) = -q.getValue(Body.SHOULDER).y > reach
            if (short(j)) {
                val way = if (j.getValue(Body.SHOULDER).x >= j.getValue(anchor).x) -1 else 1
                var lo = 0.0
                var hi = MAX_TIP
                repeat(16) { val m = (lo + hi) / 2; if (short(stand(tip(b, (way * m).toFloat())))) lo = m else hi = m }
                b = tip(b, (way * hi).toFloat())
                j = stand(b)
            }
        }
        val foot = holds.foot ?: if (r.leg2 && sink(j) < 0) j.getValue(otherLeg.end).let { Pt(it.x, it.y + sink(j)) } else null
        foot?.let {
            // Turning over as it steps, the foot goes up on its toes rather than through the floor.
            val toes = j.getValue(otherToe).y - j.getValue(otherLeg.end).y
            b = reach(b, j, otherLeg, Pt(it.x, minOf(it.y, -LIMB_R - toes)), keepFoot = true)
            j = stand(b)
        }
        for ((arm, target) in listOf(ARM_1 to holds.hand, ARM_2 to holds.hand2)) {
            val end = j.getValue(arm.end)
            // Any other hand that would go through the floor rests on it instead.
            val goal = target ?: if (end.y > -LIMB_R) Pt(end.x, -LIMB_R) else continue
            b = reach(b, j, arm, goal)
        }
        // Whatever is still through the floor, in a pose no body could hold, lifts the rest with it.
        val on = stand(b)
        val under = on.maxOf { (k, p) -> p.y + r(k) }
        return b to if (under > 0) on.mapValues { (_, p) -> Pt(p.x, p.y - under) } else on
    }

    private fun tip(b: Bends, deg: Float): Bends = b + (Seg.LOWER_BACK to b.getValue(Seg.LOWER_BACK) + deg)

    /** [limb] bent (only ever its own way) so that its end is at [goal], or as near as it reaches. */
    private fun reach(b: Bends, j: Map<Body, Pt>, limb: Limb, goal: Pt, keepFoot: Boolean = false): Bends {
        val root = j.getValue(limb.root)
        val (l1, l2) = limb.upper.len to limb.lower.len
        val max = l1 + l2 - 0.01f
        // On the floor or a wall, too far sideways still touches it: slide in along it instead of lifting off.
        val dy = goal.y - root.y
        val dx = (goal.x - root.x).let { if (abs(dy) < max) it.coerceIn(-sqrt(max * max - dy * dy), sqrt(max * max - dy * dy)) else it }
        val d = hypot(dx, dy).coerceIn(abs(l1 - l2) + 0.5f, max)
        val fold = acos(((d * d - l1 * l1 - l2 * l2) / (2 * l1 * l2)).coerceIn(-1f, 1f))
        val off = atan2(l2 * sin(fold), l1 + l2 * cos(fold))
        val deg = (180 / PI).toFloat()
        val hinge = HINGES.first { it.part == limb.upper }
        val upper = hinge.of((atan2(-dy, dx) - limb.bend * off) * deg, absolute(b).getValue(hinge.on))
        val out = b + mapOf(limb.upper to upper, limb.lower to limb.bend * fold * deg)
        if (!keepFoot) return out
        val foot = if (limb === LEG_1) Seg.FOOT else Seg.FOOT2
        return out + (foot to wrap(absolute(b).getValue(foot) - absolute(out).getValue(limb.lower)))
    }

    /** Joints for [b], lowest part on the floor (y = 0, up is negative) and the anchor at x = 0. */
    private fun stand(b: Bends): Map<Body, Pt> {
        val a = absolute(b)
        fun Pt.go(s: Seg) = step(this, a.getValue(s), s.len)
        val hip = Pt(0f, 0f)
        val waist = hip.go(Seg.LOWER_BACK)
        val neck = waist.go(Seg.UPPER_BACK)
        val shoulder = step(waist, a.getValue(Seg.UPPER_BACK), SHOULDER_AT)
        val elbow = shoulder.go(Seg.UPPER_ARM)
        val elbow2 = shoulder.go(Seg.UPPER_ARM2)
        val knee = hip.go(Seg.THIGH)
        val heel = knee.go(Seg.SHIN)
        val knee2 = hip.go(Seg.THIGH2)
        val heel2 = knee2.go(Seg.SHIN2)
        val j = mapOf(
            Body.HIP to hip, Body.WAIST to waist, Body.NECK to neck, Body.SHOULDER to shoulder, Body.HEAD to neck.go(Seg.HEAD),
            Body.ELBOW to elbow, Body.HAND to elbow.go(Seg.FORE_ARM), Body.ELBOW2 to elbow2, Body.HAND2 to elbow2.go(Seg.FORE_ARM2),
            Body.KNEE to knee, Body.HEEL to heel, Body.TOE to heel.go(Seg.FOOT), Body.KNEE2 to knee2, Body.HEEL2 to heel2, Body.TOE2 to heel2.go(Seg.FOOT2),
        )
        // Hands never hold the body up here (solve puts them down afterwards), nor does the head.
        val low = j.filterKeys { it in TRUNK || (it !in ARM && it != Body.HEAD && (support == null || it in support)) }.maxOf { (k, p) -> p.y + if (k in TRUNK) BODY_R else LIMB_R }
        val x = j.getValue(anchor).x
        val on = j.mapValues { (_, p) -> Pt(p.x - x, p.y - low) }
        // Lying down, the head is thicker than the neck: raise it until it rests on the floor.
        val n = on.getValue(Body.NECK)
        val h = on.getValue(Body.HEAD)
        if (h.y <= -HEAD_R) return on
        val up = (-HEAD_R - n.y).coerceIn(-Seg.HEAD.len, Seg.HEAD.len)
        val side = if (h.x >= n.x) 1 else -1
        return on + (Body.HEAD to Pt(n.x + side * sqrt(Seg.HEAD.len * Seg.HEAD.len - up * up), n.y + up))
    }
}
