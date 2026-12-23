package com.shivam1410.intervaltimer

// The habit catalog: fixed 30-day plans you pick from, at three levels. Pure, unit-tested in CatalogTest.

enum class Level(val label: String, val reps: Int, val holdSec: Int, val sets: Int) {
    BEGINNER("Beginner", 10, 20, 1),
    INTERMEDIATE("Intermediate", 15, 30, 2),
    ADVANCED("Advanced", 20, 45, 3),
}

/** One exercise in the catalog: [demos] per week (the last repeats), [notes] shown when each week starts. */
data class CatalogEntry(
    val id: String,
    val name: String,
    val blurb: String,
    val hold: Boolean,
    val demos: List<String>,
    val notes: List<String> = emptyList(),
    val reps: Int? = null, // a fixed rep count instead of the level's
    val holdEach: Int = 0, // each rep held this many seconds
    val grow: Boolean = true, // one more set each week; off for a physio dose
    val sets: Int? = null, // a fixed set count instead of the level's (a circuit: one set per move)
)

val CATALOG = listOf(
    CatalogEntry(
        "tib-raises", "Tib raises", "Back against the wall, toes up and down. Stronger shins, kinder knees.", hold = false,
        demos = listOf("tib-raise", "tib-raise", "tib-raise-lean", "tib-raise-lean"),
        notes = TIB_RAISES.map { it.note },
    ),
    CatalogEntry(
        "calf-raises", "Calf raises", "Stand tall, rise onto your toes, lower slowly.", hold = false,
        demos = listOf("calf-raise"), notes = listOf("Rise onto the balls of your feet, pause, lower slowly. Hold a wall for balance if you need to."),
    ),
    CatalogEntry(
        "wall-push", "Shoulder wall push", "Press one hand into the wall and hold. No movement, just effort.", hold = true,
        demos = listOf("wall-push"), notes = listOf("Face the wall, arm straight at shoulder height, palm flat. Press steadily, keep the shoulder down, breathe."),
    ),
    CatalogEntry(
        "supraspinatus", "Supraspinatus · 6 presses", "Six isometric presses in one: arm at 90° in and out, by the wall forward and back, arm at 90° up and down. 5 presses of 5 s each.", hold = false,
        demos = listOf("supraspinatus-6"), reps = 5, holdEach = 5, grow = false, sets = 6,
        notes = listOf("Press against a wall or door frame; the hand doesn't move. Gentle, no pain, shoulder down, breathe. 10 s between moves."),
    ),
    CatalogEntry(
        "wall-sit", "Wall sit", "Back on the wall, slide down until your thighs are level, and hold.", hold = true,
        demos = listOf("wall-sit"), notes = listOf("Feet a step out, knees over the ankles, back flat on the wall. Go only as low as your knees allow."),
    ),
    CatalogEntry(
        "glute-bridge", "Glute bridge", "On your back, knees bent, lift the hips and squeeze.", hold = false,
        demos = listOf("glute-bridge"), notes = listOf("Feet flat, hip-width. Push through the heels, lift until shoulders, hips and knees line up, pause, lower slowly."),
    ),
    CatalogEntry(
        "squats", "Squats", "Hips back and down, heels flat, chest up.", hold = false,
        demos = listOf("squat"), notes = listOf("Feet shoulder-width, sit the hips back, knees over toes, heels down. Stand up through the heels."),
    ),
    CatalogEntry(
        "hamstring-stretch", "Hamstring stretch", "One heel forward, toes up, lean over the straight leg.", hold = true,
        demos = listOf("hamstring-stretch"), notes = listOf("Bend the back knee, keep the front leg straight and hinge at the hips with a long back. Half the time on each side."),
    ),
    CatalogEntry(
        "cat-cow", "Cat-cow", "On hands and knees, arch the back, then round it.", hold = false,
        demos = listOf("cat-cow"), notes = listOf("Hands under shoulders, knees under hips. Breathe in as the belly drops, breathe out as you round up."),
    ),
    CatalogEntry(
        "hip-flexor-stretch", "Hip flexor stretch", "Half kneeling, ease the hips forward until the front of the back hip pulls.", hold = true,
        demos = listOf("hip-flexor-stretch"), notes = listOf("Tuck the tailbone and keep the chest up; don't lean back. Half the time on each side."),
    ),
    CatalogEntry(
        "cobra", "Cobra", "Face down, press the chest up, hips stay on the floor.", hold = true,
        demos = listOf("cobra"), notes = listOf("Hands under the shoulders, elbows close, shoulders away from the ears. Go only as high as your back is happy."),
    ),
    CatalogEntry(
        "wall-calf-stretch", "Wall calf stretch", "Hands on the wall, back leg straight, heel down, lean in.", hold = true,
        demos = listOf("wall-calf-stretch"), notes = listOf("Toes point at the wall and the back heel stays on the floor. Half the time on each side."),
    ),
    CatalogEntry(
        "seated-forward-fold", "Seated forward fold", "Legs straight out, fold from the hips towards your toes.", hold = true,
        demos = listOf("seated-forward-fold"), notes = listOf("Reach with the chest, not the head. Bend the knees a little if the backs of your legs pull hard."),
    ),
    CatalogEntry(
        "push-ups", "Push-ups", "Body in one line, chest to the floor and back up.", hold = false,
        demos = listOf("push-ups"), notes = listOf("Hands under the shoulders, elbows back at an angle, belly tight. Drop to your knees if your hips sag."),
    ),
    CatalogEntry(
        "quad-stretch", "Quad stretch", "Stand on one leg, hold the other ankle behind you.", hold = true,
        demos = listOf("quad-stretch"), notes = listOf("Knees side by side, hips tucked. Hold a wall for balance. Half the time on each side."),
    ),
    CatalogEntry(
        "reverse-lunge", "Reverse lunges", "Step one leg back, lower the knee, push up through the front heel.", hold = false,
        demos = listOf("reverse-lunge"), notes = listOf("Front knee over the ankle, chest up. Do every rep on both sides."),
    ),
    CatalogEntry(
        "bird-dog", "Bird dog", "On hands and knees, reach one arm and the opposite leg out long.", hold = false,
        demos = listOf("bird-dog"), notes = listOf("Keep the back flat and the hips level; reach long, not high. Do every rep on both sides."),
    ),
    CatalogEntry(
        "dead-bug", "Dead bug", "On your back, lower one arm and the opposite leg, back flat.", hold = false,
        demos = listOf("dead-bug"), notes = listOf("Press your lower back into the floor all the way through; stop lowering if it lifts. Do every rep on both sides."),
    ),
    CatalogEntry(
        "knee-raise", "Knee raises", "Stand tall and lift one knee to hip height.", hold = false,
        demos = listOf("knee-raise"), notes = listOf("Stand straight, lift without leaning back, lower slowly. Do every rep on both sides."),
    ),
    CatalogEntry(
        "superman", "Superman", "Face down, lift arms, chest and legs together, then lower.", hold = false,
        demos = listOf("superman"), notes = listOf("Look at the floor, squeeze the glutes, lift only as far as is comfortable and pause at the top."),
    ),
    CatalogEntry(
        "sit-ups", "Sit-ups", "On your back, knees bent, curl up and lower slowly.", hold = false,
        demos = listOf("sit-ups"), notes = listOf("Feet flat, arms reaching past your knees. Roll up one part at a time; don't pull on your neck."),
    ),
)

/** A catalog plan: four weeks (7, 7, 7, 9 days), the level's reps (or seconds), one more set each week unless [CatalogEntry.grow] is off. */
fun planFor(e: CatalogEntry, level: Level): List<Stage> =
    listOf(7, 7, 7, 9).mapIndexed { week, days ->
        Stage(
            days, e.sets ?: (level.sets + if (e.grow) week else 0), if (e.hold) 0 else e.reps ?: level.reps, if (e.hold) level.holdSec else e.holdEach,
            note = e.notes.getOrNull(week).orEmpty(), demo = e.demos.getOrElse(week) { e.demos.last() },
        )
    }

/**
 * The catalog plans [habits] has never started, by name: a habit made from one is titled after it
 * ("Calf raises · Beginner"), so the level it was started at doesn't hide it. Ended plans count as
 * tried — the shelf offers what is new to you, not what you gave up on.
 */
fun untriedPlans(habits: List<Habit>): List<CatalogEntry> =
    CATALOG.filter { e -> habits.none { it.isFrom(e) } }

/** Whether this habit was made from catalogue entry [e], at any level. */
fun Habit.isFrom(e: CatalogEntry): Boolean {
    val own = ownId
    return if (own != null || ownIdOf(e.id) != null) own == ownIdOf(e.id) else title == e.name || title.startsWith(e.name + " ·")
}

/** Added from the catalogue, so its title carries a level; your own habit named just "Squats" isn't one. */
val Habit.isCatalogueStretch get() = ownId != null || CATALOG.any { title.startsWith(it.name + " ·") }
