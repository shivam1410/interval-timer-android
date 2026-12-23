package com.shivam1410.intervaltimer

import org.json.JSONException
import org.json.JSONObject

// The recipe an LLM writes for a figure: what it is asked, and the strict reading of its answer. Unit-tested in FigureTest.

const val MAX_FIGURE_CHARS = 20_000
private const val MAX_ANGLE = 360.0
private val POSES = 2..4
private val HOLD_MS = 0..10_000
private val MOVE_MS = 200..10_000

private const val MAX_BRACKETS = 20 // a figure has 6

/** An answer that can't be drawn. [byModel]: it says so itself, in words meant for you. */
class BadFigure(message: String, cause: Throwable? = null, val byModel: Boolean = false) : Exception(message, cause)

private val FIRST = mapOf(
    "lowerBack" to Seg.LOWER_BACK, "upperBack" to Seg.UPPER_BACK, "head" to Seg.HEAD, "upperArm" to Seg.UPPER_ARM, "foreArm" to Seg.FORE_ARM,
    "thigh" to Seg.THIGH, "shin" to Seg.SHIN, "foot" to Seg.FOOT,
)
private val ARM2 = mapOf("upperArm2" to Seg.UPPER_ARM2, "foreArm2" to Seg.FORE_ARM2)
private val LEG2 = mapOf("thigh2" to Seg.THIGH2, "shin2" to Seg.SHIN2, "foot2" to Seg.FOOT2)
private val ANCHORS = listOf(Body.HEEL, Body.TOE, Body.KNEE, Body.HIP, Body.HEEL2, Body.TOE2, Body.KNEE2).associateBy { it.name.lowercase() }
private val ACCENTS = mapOf(
    "back" to setOf(Seg.LOWER_BACK, Seg.UPPER_BACK), "arm" to setOf(Seg.UPPER_ARM, Seg.FORE_ARM), "arm2" to setOf(Seg.UPPER_ARM2, Seg.FORE_ARM2),
    "thigh" to setOf(Seg.THIGH), "shin" to setOf(Seg.SHIN), "foot" to setOf(Seg.FOOT),
    "thigh2" to setOf(Seg.THIGH2), "shin2" to setOf(Seg.SHIN2), "foot2" to setOf(Seg.FOOT2),
)

/** Reads an answer, trusting nothing in it. @throws BadFigure saying what is wrong. */
fun parseFigure(text: String): FigureRecipe {
    if (text.length > MAX_FIGURE_CHARS) throw BadFigure("The answer is too long to be a figure")
    // The parser goes one call deeper for each bracket, and a long run of them would crash it.
    if (text.count { it == '[' || it == '{' } > MAX_BRACKETS) throw BadFigure("The answer isn't a figure")
    try {
        val o = JSONObject(text)
        // Android reads a JSON null as the text "null".
        if (!o.isNull("error")) o.optString("error").takeIf { it.isNotBlank() }?.let { throw BadFigure(it.clip(200), byModel = true) }
        val list = o.getJSONArray("poses")
        if (list.length() !in POSES) throw BadFigure("A figure needs 2 to 4 poses, this has ${list.length()}")
        val raw = (0 until list.length()).map(list::getJSONObject)
        fun uses(limb: Map<String, Seg>) = raw.any { p -> limb.keys.any { !p.isNull(it) } }
        val wall = pick(o, "wall", Wall.entries.associateBy { it.name.lowercase() })
        fun real(t: Touch) = if (t == Touch.WALL && wall == Wall.NONE) Touch.NONE else t
        return FigureRecipe(
            pick(o, "anchor", ANCHORS), wall, pick(o, "accent", ACCENTS),
            raw.map(::pose).map { it.copy(hand = real(it.hand), hand2 = real(it.hand2)) }, arm2 = uses(ARM2), leg2 = uses(LEG2),
        )
    } catch (e: JSONException) {
        throw BadFigure("The answer isn't a figure: ${e.message}", e)
    }
}

private fun <T> pick(o: JSONObject, key: String, from: Map<String, T>): T {
    val v = o.getString(key)
    return from[v] ?: throw BadFigure("\"$v\" isn't a $key the figure knows")
}

private fun pose(p: JSONObject): FigurePose {
    fun angle(key: String): Float {
        val v = p.getDouble(key)
        if (!(v >= -MAX_ANGLE && v <= MAX_ANGLE)) throw BadFigure("$key is out of range: $v")
        return v.toFloat()
    }
    fun ms(key: String, range: IntRange) = p.getDouble(key).also { if (!(it >= range.first && it <= range.last)) throw BadFigure("$key is out of range: $it") }.toInt()
    fun touch(key: String) = if (p.isNull(key)) Touch.NONE else pick(p, key, Touch.entries.associateBy { it.name.lowercase() })
    val first = FIRST.entries.associate { (k, s) -> s to angle(k) }
    // The other limb copies the first wherever the answer leaves it out.
    fun other(limb: Map<String, Seg>) = limb.entries.associate { (k, s) -> s to angle(if (p.isNull(k)) k.dropLast(1) else k) }
    val hand = touch("hand")
    return FigurePose(ms("holdMs", HOLD_MS), ms("moveMs", MOVE_MS), first + other(ARM2) + other(LEG2), hand, if (p.isNull("hand2")) hand else touch("hand2"))
}

/** What the model is told; the stretch itself goes in the user message. */
val FIGURE_PROMPT = """
You animate a stick figure doing an exercise, seen from the side and facing right, by giving joint angles for 2 to 4 key poses. Reply with one JSON object and nothing else.

Each angle is the direction a part points, in degrees: 0 = right (forward), 90 = up, 180 = left (backward), -90 = down.
- lowerBack: hip to waist. upperBack: waist to neck. Same angle for a straight back; different to bend it.
- head: neck to head
- upperArm: shoulder to elbow. foreArm: elbow to hand
- thigh: hip to knee. shin: knee to heel. foot: heel to toes
- thigh2, shin2, foot2: the other leg, only if the two legs do different things (then in every pose)
- upperArm2, foreArm2: the other arm, only if the two arms do different things (then in every pose)

Body positions:
- standing: back 90, thigh -90, shin -90, foot 0
- on hands and knees, or face down: head to the right, back 0. Hands and knees: thigh -90, shin 180, foot 180, upperArm -90. Face down: thigh 180, shin 180, foot 180
- lunge, or half kneeling: back 90, front leg thigh 0, shin -90, foot 0; back leg thigh2 -100, shin2 180, foot2 180, anchor heel (or knee2 if that knee stays down)
- plank: back about 12, thigh and shin about -168, foot -80. Back and legs stay one line, so lowering it changes both: back 2, thigh and shin -178
- on the back, face up: head to the LEFT, back 180. Legs out: thigh 0, shin 0, foot 90. Knees bent, feet flat: thigh 50, shin -60, foot 0
- sitting on the floor: back 90, thigh 0, shin 0, foot 90

A bent back: rounding it (chest towards thighs) makes upperBack smaller than lowerBack, for example lowerBack 25, upperBack -25 on hands and knees. Arching it makes upperBack larger, for example lowerBack -15, upperBack 20.
Knees only fold the heel back (shin angle below the thigh angle, by up to 150). Elbows only fold the hand forward (foreArm above upperArm).
Hips fold the chest towards the thighs and no further: sitting with the legs out, the back goes from 90 down to about 25.
Between poses each angle moves straight from one number to the next, and the app turns every joint the way a body can. Use -180 to 180.

The app sets the bone lengths, puts the body on the floor, and makes the contacts you name:
- anchor: the joint that rests on the floor and stays there: heel or toe standing, knee kneeling, toe in a plank, hip sitting or lying; heel2, toe2, knee2 for the other leg. If only one leg is stood on or stretched behind, use that one
- hand, in each pose: "floor", "wall", "ankle" or "toes" if the hand touches that, else "none". Always name it when a hand supports the body, holds a foot or reaches the toes. hand2 is the same for the other arm. With two legs, ankle and toes mean the other leg's.
- wall: "behind" if the back is against a wall, "front" if a wall ahead is touched, else "none"

accent: the part that works or stretches most: back, arm, thigh, shin, foot, or arm2, thigh2, shin2, foot2.
holdMs: time in the pose, 0 to 10000. moveMs: time to move to the next one, 200 to 10000; the last returns to the first. For a stretch hold the end pose about 2500; for a repeated move about 300.

Show the start position first, then the end position. Make the difference between them clear and large enough to see.

{"anchor":"heel","wall":"none","accent":"thigh","poses":[{"holdMs":400,"moveMs":900,"lowerBack":90,"upperBack":90,"head":90,"upperArm":-90,"foreArm":-90,"thigh":-90,"shin":-90,"foot":0,"hand":"none"},{"holdMs":400,"moveMs":900,"lowerBack":55,"upperBack":55,"head":60,"upperArm":0,"foreArm":0,"thigh":15,"shin":-110,"foot":0,"hand":"none"}]}
(That is a squat.) If the exercise can't be shown from the side, reply {"error":"one short sentence saying why"}.
""".trim()
