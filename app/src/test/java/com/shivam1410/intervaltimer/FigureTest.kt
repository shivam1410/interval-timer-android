package com.shivam1410.intervaltimer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot

class FigureTest {
    private fun pose(vararg over: Pair<String, Any>): String {
        val all = linkedMapOf<String, Any>(
            "holdMs" to 500, "moveMs" to 900, "lowerBack" to 90, "upperBack" to 90, "head" to 90, "upperArm" to -90, "foreArm" to -90,
            "thigh" to -90, "shin" to -90, "foot" to 0,
        ) + over
        return all.entries.joinToString(",", "{", "}") { (k, v) -> "\"$k\":" + if (v is String) "\"$v\"" else "$v" }
    }

    private fun json(vararg poses: String, anchor: String = "heel", wall: String = "none", accent: String = "thigh") =
        """{"anchor":"$anchor","wall":"$wall","accent":"$accent","poses":[${poses.joinToString(",")}]}"""

    private val pushUp = json(
        pose("lowerBack" to 18, "upperBack" to 18, "head" to 18, "thigh" to -162, "shin" to -162, "foot" to -80, "hand" to "floor"),
        pose("lowerBack" to 4, "upperBack" to 4, "head" to 6, "upperArm" to -170, "foreArm" to -45, "thigh" to -176, "shin" to -176, "foot" to -80, "hand" to "floor"),
        anchor = "toe", accent = "arm",
    )
    private val kneel = json(
        pose("shin" to 180, "foot" to 180, "thigh2" to 0, "shin2" to -90, "foot2" to 0),
        pose("thigh" to -112, "shin" to 180, "foot" to 180, "thigh2" to 0, "shin2" to -112, "foot2" to 0),
        anchor = "knee",
    )
    private val squat = json(pose(), pose("lowerBack" to 50, "upperBack" to 50, "head" to 55, "upperArm" to 0, "foreArm" to 0, "thigh" to 15, "shin" to -110))

    private fun fig(s: String) = Figure(parseFigure(s))
    private fun frames(f: Figure) = (0L..f.loopMs step 16).map(f::at)
    private fun FigureFrame.p(b: Body) = joints.getValue(b)
    private fun dist(a: Pt, b: Pt) = hypot(a.x - b.x, a.y - b.y)

    @Test fun plantedHandsStayOnTheFloorInOnePlace() {
        val f = fig(pushUp)
        val hands = frames(f).map { it.p(Body.HAND) }
        hands.forEach { assertEquals(150f, it.y, 0.5f) /* where the built-in figures' feet stand */ }
        assertTrue("hands slid ${hands.maxOf { it.x } - hands.minOf { it.x }}", hands.maxOf { it.x } - hands.minOf { it.x } < 1f)
        assertTrue("the chest goes down", f.at(1600).p(Body.NECK).y > f.at(0).p(Body.NECK).y + 5)
    }

    @Test fun theFrontFootOfALungeDoesNotSlide() {
        val x = frames(fig(kneel)).map { it.p(Body.HEEL2).x }
        assertTrue("slid ${x.max() - x.min()}", x.max() - x.min() < 1f)
    }

    @Test fun bonesKeepTheirLengthAllTheWayThrough() = listOf(pushUp, kneel, squat).map(::fig).forEach { f ->
        val first = f.at(0)
        frames(f).forEach { now ->
            now.bones.zip(first.bones).forEach { (a, b) -> assertEquals(dist(b.from, b.to), dist(a.from, a.to), 0.1f) }
        }
    }

    @Test fun nothingGoesThroughTheFloorOrOutOfTheBox() = listOf(pushUp, kneel, squat).map(::fig).forEach { f ->
        frames(f).forEach { now ->
            now.joints.forEach { (b, p) ->
                val r = if (b == Body.HEAD) HEAD_R * now.scale else 0f
                assertTrue("$b $p", p.y + r <= FLOOR_Y + 0.6f && p.y - r >= 0 && p.x - r >= 0 && p.x + r <= DEMO_W)
            }
        }
    }

    @Test fun itMovesWithoutJumpsAndLoops() = listOf(pushUp, kneel, squat).map(::fig).forEach { f ->
        frames(f).zipWithNext().forEach { (a, b) -> a.joints.forEach { (j, p) -> assertTrue("$j jumped", dist(p, b.p(j)) < 4f) } }
        assertEquals(f.at(0).joints, f.at(f.loopMs).joints)
    }

    @Test fun aKneeCannotBendForwardsNorAnElbowBackwards() {
        val f = fig(json(pose("thigh" to -90, "shin" to -40, "upperArm" to -90, "foreArm" to -150), pose())).at(0)
        assertEquals("straight, not inside out", f.p(Body.KNEE).x, f.p(Body.HEEL).x, 0.5f)
        assertEquals(f.p(Body.ELBOW).x, f.p(Body.HAND).x, 0.5f)
    }

    @Test fun theBackCanArch() {
        val f = fig(json(pose("lowerBack" to 25, "upperBack" to -25, "shin" to 180, "foot" to 180, "hand" to "floor"), pose("lowerBack" to -10, "upperBack" to 20, "shin" to 180, "foot" to 180, "hand" to "floor"), anchor = "knee"))
        fun rise(now: FigureFrame) = (now.p(Body.HIP).y + now.p(Body.NECK).y) / 2 - now.p(Body.WAIST).y
        assertTrue("rounded up", rise(f.at(0)) > 4)
        assertTrue("dipped", rise(f.at(1400)) < -3)
    }

    @Test fun handsOnAWallMeetTheWall() {
        val f = fig(json(pose("upperArm" to -10, "foreArm" to 10, "hand" to "wall"), pose("lowerBack" to 80, "upperBack" to 80, "upperArm" to -25, "foreArm" to 32, "hand" to "wall"), wall = "front"))
        val wall = requireNotNull(f.wallX)
        frames(f).forEach { assertEquals(wall, it.p(Body.HAND).x, 1f) }
        assertNull(fig(squat).wallX)
    }

    @Test fun aHeldFootIsInTheHand() {
        val f = fig(json(pose("thigh2" to -90, "shin2" to -90, "foot2" to 0), pose("upperArm" to -120, "foreArm" to -112, "thigh2" to -94, "shin2" to -230, "foot2" to -200, "hand" to "ankle")))
        val now = f.at(1500)
        assertTrue("${dist(now.p(Body.HAND), now.p(Body.HEEL2))} apart", dist(now.p(Body.HAND), now.p(Body.HEEL2)) < 1f)
    }

    @Test fun theAnchoredBackFootStaysDownWhenTheBodyLeansIn() {
        val lean = arrayOf<Pair<String, Any>>("lowerBack" to 75, "upperBack" to 75, "thigh" to -70, "shin" to -100, "foot2" to 0)
        val f = fig(json(pose(*lean, "thigh2" to -110, "shin2" to -110), pose(*lean, "thigh2" to -128, "shin2" to -128), anchor = "heel2"))
        frames(f).forEach { now -> listOf(Body.HEEL, Body.TOE, Body.HEEL2, Body.TOE2).forEach { assertEquals("$it", 150f, now.p(it).y, 1.5f) } }
    }

    @Test fun aSeatedFoldStopsAtTheLegs() {
        val f = fig(json(pose("thigh" to 0, "shin" to 0, "foot" to 90), pose("lowerBack" to -40, "upperBack" to -40, "thigh" to 0, "shin" to 0, "foot" to 90), anchor = "hip"))
        frames(f).forEach { now -> assertTrue("chest above the legs", now.p(Body.NECK).y < now.p(Body.HIP).y) }
    }

    @Test fun kneelingShinsStayFlat() {
        val hands = arrayOf<Pair<String, Any>>("thigh" to -90, "shin" to 180, "foot" to 180, "hand" to "floor")
        val fours = fig(json(pose(*hands, "lowerBack" to 25, "upperBack" to -25, "head" to -30), pose(*hands, "lowerBack" to -15, "upperBack" to 20, "head" to 20), anchor = "knee"))
        frames(fours).forEach { assertEquals(it.p(Body.KNEE).y, it.p(Body.TOE).y, 0.5f) }
        val back = arrayOf<Pair<String, Any>>("shin2" to 180, "foot2" to 180)
        val lunge = fig(json(pose(*back, "thigh" to 0, "thigh2" to -90), pose(*back, "thigh" to 10, "shin" to -80, "thigh2" to -115)))
        frames(lunge).forEach { assertEquals(it.p(Body.KNEE2).y, it.p(Body.TOE2).y, 0.5f) }
    }

    @Test fun leaningIntoAWallStopsAtTheWall() {
        val f = fig(json(
            pose("lowerBack" to 80, "upperBack" to 80, "upperArm" to 0, "foreArm" to 0, "thigh" to -100, "shin" to -100, "hand" to "wall"),
            pose("lowerBack" to 60, "upperBack" to 60, "upperArm" to 0, "foreArm" to 0, "thigh" to -150, "shin" to -150, "hand" to "wall"), wall = "front",
        ))
        val wall = requireNotNull(f.wallX)
        frames(f).forEach { assertTrue(it.p(Body.HEAD).x + HEAD_R * it.scale <= wall) }
        assertTrue("still leans", f.at(1400).p(Body.NECK).x > f.at(0).p(Body.NECK).x + 5)
    }

    @Test fun aLegGoesBackBehindTheBodyWhicheverWayTheNumbersSay() {
        val fours = arrayOf<Pair<String, Any>>("lowerBack" to 5, "upperBack" to 5, "head" to 5, "thigh" to -90, "shin" to 180, "foot" to 180, "hand" to "floor")
        val f = fig(json(pose(*fours, "thigh2" to -90, "shin2" to 180, "foot2" to 180), pose(*fours, "thigh2" to 175, "shin2" to 175, "foot2" to 175), anchor = "knee"))
        frames(f).forEach { assertTrue("knee ahead of the hip", it.p(Body.KNEE2).x <= it.p(Body.HIP).x + 6) }
    }

    @Test fun lyingFaceDownTheElbowsStayAboveTheFloor() {
        val down = arrayOf<Pair<String, Any>>("thigh" to 180, "shin" to 180, "foot" to 180, "hand" to "floor")
        val f = fig(json(pose(*down, "lowerBack" to 0, "upperBack" to 0, "head" to 0, "foreArm" to 0), pose(*down, "lowerBack" to 20, "upperBack" to 45, "head" to 60), anchor = "hip"))
        frames(f).forEach { now -> assertTrue("elbow ${now.p(Body.ELBOW)}", now.p(Body.ELBOW).y <= FLOOR_Y) }
    }

    @Test fun anyAnglesAtAllStillDrawInsideTheBox() {
        val rnd = kotlin.random.Random(7)
        val parts = listOf("lowerBack", "upperBack", "head", "upperArm", "foreArm", "thigh", "shin", "foot", "upperArm2", "foreArm2", "thigh2", "shin2", "foot2")
        repeat(400) { n ->
            val poses = List(rnd.nextInt(2, 5)) {
                pose(*parts.map { it to rnd.nextInt(-360, 361) as Any }.toTypedArray(), "hand" to listOf("none", "floor", "wall", "ankle", "toes").random(rnd))
            }
            val f = fig(json(*poses.toTypedArray(), anchor = listOf("heel", "toe", "knee", "hip", "heel2", "toe2", "knee2").random(rnd), wall = listOf("none", "behind", "front").random(rnd)))
            (0L until f.loopMs step 7).forEach { ms ->
                f.at(ms).joints.forEach { (j, p) -> assertTrue("figure $n $j at $ms: $p", p.x in 0f..160f && p.y in 0f..165f) }
            }
        }
    }

    @Test fun theWallStandsClearOfTheBodyWithTheHandOnIt() {
        val hanging = fig(json(pose("hand" to "wall"), pose(), anchor = "knee", wall = "front"))
        assertTrue(frames(hanging).all { now -> now.p(Body.HEAD).x + HEAD_R * now.scale <= requireNotNull(hanging.wallX) + 0.5f })
        val behind = fig(json(pose("upperArm" to -150, "foreArm" to -150, "hand" to "wall"), pose(), wall = "behind"))
        assertEquals(requireNotNull(behind.wallX), behind.at(0).p(Body.HAND).x, 1f)
        assertTrue(frames(behind).all { now -> now.p(Body.HEAD).x - HEAD_R * now.scale >= requireNotNull(behind.wallX) - 0.5f })
        assertEquals("no wall unless asked for", null, fig(json(pose("hand" to "wall"), pose())).wallX)
    }

    /** Real answers from a model (src/test/resources/figures.json): they all read, and the frames go to build/figures.json for a look. */
    @Test fun realAnswersDraw() {
        val all = org.json.JSONArray(requireNotNull(javaClass.getResource("/figures.json")).readText())
        drawsSmoothly((0 until all.length()).map { all.getJSONObject(it).toString() }, "figures")
    }

    @Test fun theCataloguesFiguresDraw() = drawsSmoothly(FIGURES.values.toList(), "catalogue")

    private fun drawsSmoothly(recipes: List<String>, file: String) {
        val figures = recipes.map(::fig)
        val frames = figures.map { f -> (0L until f.loopMs step 40).map(f::at) }
        fun line(b: Bone) = listOf(b.from.x, b.from.y, b.to.x, b.to.y, if (b.accent) 2 else if (b.far) 1 else 0).joinToString(",", "[", "]")
        val js = figures.indices.joinToString(",", "[", "]") { i ->
            "{\"wall\":${figures[i].wallX},\"r\":${HEAD_R * frames[i][0].scale},\"f\":" + frames[i].joinToString(",", "[", "]") { n ->
                "[${n.p(Body.HEAD).x},${n.p(Body.HEAD).y},${n.bones.joinToString(",", "[", "]", transform = ::line)}]" } + "}"
        }
        java.io.File("build/$file.json").writeText(js)
        val jumps = figures.flatMapIndexed { i, f ->
            // A jerk, not just a fast leg: one frame's step much longer than the one before it.
            frames(f).windowed(3).flatMapIndexed { n, (a, b, c) -> a.joints.keys.map { "figure ${i + 1} $it at ${n * 16} ms" to dist(b.p(it), c.p(it)) - dist(a.p(it), b.p(it)) } }
        }.filter { it.second > 4f }
        assertTrue(jumps.take(8).joinToString("\n"), jumps.isEmpty())
        val sunk = figures.flatMapIndexed { i, f -> frames(f).flatMapIndexed { n, now -> now.joints.filterValues { it.y > FLOOR_Y + 1 }.map { (j, p) -> "figure ${i + 1} $j at ${n * 16} ms: ${p.y}" } } }
        assertTrue(sunk.take(8).joinToString("\n"), sunk.isEmpty())
    }

    @Test fun aBadAnswerIsRefusedWithAReason() {
        fun reason(s: String) = assertThrows(BadFigure::class.java) { parseFigure(s) }.message.orEmpty()
        assertTrue(reason("sorry, no").isNotBlank())
        assertTrue(reason("{\"a\":" + "[".repeat(19_000)).isNotBlank())
        assertTrue(reason(json(pose(), pose("holdMs" to 4_294_967_796))).contains("holdMs"))
        assertTrue(reason(json(pose())).contains("poses"))
        assertTrue(reason(json(pose(), pose("thigh" to 9000))).contains("thigh"))
        assertTrue(reason(json(pose(), pose("holdMs" to 60_000))).contains("holdMs"))
        assertTrue(reason(json(pose(), pose("hand" to "ceiling"))).contains("ceiling"))
        assertTrue(reason(json(pose(), pose(), anchor = "nose")).contains("nose"))
        assertTrue(reason(json(pose(), pose()).replace("\"shin\":-90,", "")).contains("shin"))
        assertTrue(reason(" ".repeat(MAX_FIGURE_CHARS + 1)).contains("long"))
        assertEquals("Only visible from the front", reason("""{"error":"Only visible from the front"}"""))
        assertTrue(abs(parseFigure(squat).poses[1].angles.getValue(Seg.THIGH) - 15f) < 0.01)
    }
}
