package com.mushka.aether.media

import com.mushka.aether.media.Bone.*

/*
 * Exercise demos as data. To add one: write its keys (and dumbbells/trail) below and register it by exercise id.
 * Angles follow FigureAnimation.kt: degrees, 0 = down, -90 = toward screen left (the figure's right in front view).
 * The first and last key must be the same pose so the loop is seamless (FigureAnimationTest checks every entry).
 *
 * Finish knobs, all per exercise:
 *  - Key(effort = 0..1): how hard the target muscles work at that key; drives the glow. Equal-pose keys with effort > 0.5
 *    form a hold, during which the chest breathes.
 *  - glow: the target muscles (e.g. SideDelts), as spots anchored to bones so they move with them.
 *  - view: FRONT, SIDE (the _L limbs become far: darker gold, behind; override with `far`), or HAND_CLOSEUP (camera on
 *    the first dumbbell's grip, for grip/wrist cues).
 *  - props: WallPad(x, y) (a pad on a wall line) and PilatesRing(HAND_R, HAND_L) (a ring held between the grips). Stubs.
 */

/** Sets each _R bone and its mirror-image _L twin; centre bones (spine, head) as given. */
fun sym(vararg a: Pair<Bone, Float>): Pose = a.flatMap { (b, v) -> if (b.mirror == b) listOf(b to v) else listOf(b to v, b.mirror to -v) }.toMap()

/** Standing tall, front view, arms relaxed at the sides, feet hip-width. Poses override only the bones that move. */
val Standing: Pose = sym(
    SPINE to 180f, HEAD to 180f, CLAVICLE_R to -84f, UPPER_ARM_R to -8f, FOREARM_R to -3f, HAND_R to -3f,
    PELVIS_R to -90f, THIGH_R to 2f, SHIN_R to -1f, FOOT_R to -22f,
)

fun pose(vararg a: Pair<Bone, Float>): Pose = Standing + sym(*a)

/** Side (lateral) deltoids: the caps of both shoulders. */
val SideDelts = listOf(Glow(UPPER_ARM_R, 0.22f, 0.1f, 0.55f), Glow(UPPER_ARM_L, 0.22f, 0.1f, 0.55f))

private val lateralRaise = run {
    // Dumbbells by the thighs, a soft ~15° elbow bend held throughout; clavicles never move, so no shrug.
    val bottom = pose(UPPER_ARM_R to -12f, FOREARM_R to -6f, HAND_R to -6f)
    // Halfway: the elbows lead, hands trail a little below the line of the upper arm.
    val mid = pose(UPPER_ARM_R to -51f, FOREARM_R to -40f, HAND_R to -39f)
    // Top: upper arms exactly horizontal (elbows at shoulder height), hands just below the elbows, wrists straight.
    val top = pose(UPPER_ARM_R to -90f, FOREARM_R to -78f, HAND_R to -78f)
    ExerciseAnimation(
        View.FRONT,
        listOf(
            Key(0f, bottom), Key(0.3f, bottom), // brief rest
            Key(1.3f, mid, EaseIn, effort = 0.45f), Key(2.3f, top, EaseOut, effort = 1f), // 2 s raise
            Key(3.3f, top, effort = 1f), // 1 s hold: full glow, one slow breath
            Key(4.8f, mid, EaseIn, effort = 0.35f), Key(6.3f, bottom, EaseOut), // 3 s lower
        ),
        // Palms face in at the bottom and down at the top: either way the handle runs front-to-back, toward the viewer.
        dumbbells = listOf(Dumbbell(HAND_R, -18f, 0.36f), Dumbbell(HAND_L, 18f, 0.36f)),
        trail = listOf(HAND_R, HAND_L),
        glow = SideDelts,
    )
}

private fun glow2(b: Bone, along: Float, across: Float, r: Float) = listOf(Glow(b, along, across, r), Glow(b.mirror, along, across, r))
/** Front (anterior) deltoids, triceps, upper traps, biceps, and brachialis + brachioradialis (upper outer arm and forearm). */
val FrontDelts = glow2(UPPER_ARM_R, 0.25f, 0f, 0.5f)
val Triceps = glow2(UPPER_ARM_R, 0.95f, 0.12f, 0.45f)
val UpperTraps = glow2(CLAVICLE_R, 0.45f, 0f, 0.55f)
val Biceps = glow2(UPPER_ARM_R, 0.8f, 0f, 0.5f)
val ArmFlexors = glow2(UPPER_ARM_R, 1.0f, 0.12f, 0.4f) + glow2(FOREARM_R, 0.35f, 0.1f, 0.5f)

private fun bells(angle: Float, reach: Float) = listOf(Dumbbell(HAND_R, angle, reach), Dumbbell(HAND_L, -angle, reach))
private val both = listOf(HAND_R, HAND_L)

private val overheadPress = run {
    // Forearms vertical (-180 = straight up; unwrapped so the blend never sweeps through 0), elbows under wrists.
    val bottom = pose(UPPER_ARM_R to -50f, FOREARM_R to -180f, HAND_R to -180f)
    val mid = pose(UPPER_ARM_R to -105f, FOREARM_R to -178f, HAND_R to -178f)
    val top = pose(UPPER_ARM_R to -166f, FOREARM_R to -174f, HAND_R to -174f) // near lock-out, bells apart
    ExerciseAnimation(
        View.FRONT,
        listOf(
            Key(0f, bottom), Key(0.3f, bottom),
            Key(1.2f, mid, EaseIn, effort = 0.6f), Key(2.0f, top, EaseOut, effort = 1f), // ~1.7 s press
            Key(2.7f, top, effort = 1f),
            Key(4.2f, mid, EaseIn, effort = 0.4f), Key(5.6f, bottom, EaseOut), // ~2.9 s lower
        ),
        dumbbells = bells(-90f, 0.5f), trail = both, glow = FrontDelts + SideDelts + Triceps, zoom = 0.8f, lift = 0.9f,
    )
}

private val arnoldPress = run {
    // Start: elbows in front (arms close to the body), forearms up and slightly in, palms to me (handle across).
    val bottom = pose(UPPER_ARM_R to -10f, FOREARM_R to -200f, HAND_R to -200f)
    // Mid: elbows swept out wide, palms facing each other (handle toward the viewer).
    val mid = pose(UPPER_ARM_R to -75f, FOREARM_R to -182f, HAND_R to -182f)
    val top = pose(UPPER_ARM_R to -166f, FOREARM_R to -174f, HAND_R to -174f)
    ExerciseAnimation(
        View.FRONT,
        listOf(
            Key(0f, bottom), Key(0.4f, bottom),
            Key(1.3f, mid, EaseIn, effort = 0.6f), Key(2.2f, top, EaseOut, effort = 1f),
            Key(2.8f, top, effort = 1f),
            Key(4.3f, mid, EaseIn, effort = 0.4f), Key(5.8f, bottom, EaseOut),
        ),
        // Static handle (the engine cannot animate the grip); the elbow sweep carries the rotation cue.
        dumbbells = listOf(
            Dumbbell(HAND_R, -90f, 0.5f), Dumbbell(HAND_L, 90f, 0.5f),
        ),
        trail = both, glow = FrontDelts + SideDelts, zoom = 0.8f, lift = 0.9f,
    )
}

private val frontRaise = run {
    // No depth in this engine: the raised arm is shown foreshortened by bending the elbow, hand up at shoulder height.
    val down = pose(UPPER_ARM_R to -8f, FOREARM_R to -3f, HAND_R to -3f)
    val up = pose(UPPER_ARM_R to -8f, FOREARM_R to -3f, HAND_R to -3f).toMutableMap().apply {
        putAll(sym(UPPER_ARM_R to -35f, FOREARM_R to -165f, HAND_R to -165f).filterKeys { it.name.endsWith("_R") })
    }
    val upL = down.toMutableMap().apply {
        putAll(sym(UPPER_ARM_R to -35f, FOREARM_R to -165f, HAND_R to -165f).filterKeys { it.name.endsWith("_L") })
    }
    val midR = down + sym(UPPER_ARM_R to -20f, FOREARM_R to -80f, HAND_R to -80f).filterKeys { it.name.endsWith("_R") }
    val midL = down + sym(UPPER_ARM_R to -20f, FOREARM_R to -80f, HAND_R to -80f).filterKeys { it.name.endsWith("_L") }
    ExerciseAnimation(
        View.FRONT,
        listOf(
            Key(0f, down), Key(0.3f, down),
            Key(1.2f, midR, EaseIn, effort = 0.5f), Key(2.0f, up, EaseOut, effort = 1f),
            Key(2.6f, up, effort = 1f),
            Key(3.9f, midR, EaseIn, effort = 0.35f), Key(5.0f, down, EaseOut),
            Key(5.2f, down),
            Key(6.1f, midL, EaseIn, effort = 0.5f), Key(6.9f, upL, EaseOut, effort = 1f),
            Key(7.5f, upL, effort = 1f),
            Key(8.8f, midL, EaseIn, effort = 0.35f), Key(9.9f, down, EaseOut),
            Key(10.1f, down),
        ),
        dumbbells = bells(-18f, 0.36f), trail = both, glow = FrontDelts,
    )
}

private val shrugs = run {
    // Arms stay straight and hang from the shoulders; only the clavicles lift (-84 -> -112 is toward the ears).
    val down = pose(UPPER_ARM_R to -8f, FOREARM_R to -3f, HAND_R to -3f)
    val up = pose(CLAVICLE_R to -112f, UPPER_ARM_R to -8f, FOREARM_R to -3f, HAND_R to -3f)
    ExerciseAnimation(
        View.FRONT,
        listOf(
            Key(0f, down), Key(0.5f, down),
            Key(2.0f, up, EaseOut, effort = 1f), // ~1.5 s up
            Key(3.0f, up, effort = 1f), // 1 s squeeze
            Key(5.5f, down, EaseInOut), // ~2.5 s down
        ),
        dumbbells = bells(-18f, 0.36f), trail = both, glow = UpperTraps,
    )
}

private fun curl(grip: Pair<Float, Float>, glow: List<Glow>) = run {
    val bottom = pose(UPPER_ARM_R to -6f, FOREARM_R to -4f, HAND_R to -4f)
    val mid = pose(UPPER_ARM_R to -6f, FOREARM_R to -75f, HAND_R to -75f)
    val top = pose(UPPER_ARM_R to -6f, FOREARM_R to -150f, HAND_R to -150f) // elbows pinned; hands to the shoulders
    ExerciseAnimation(
        View.FRONT,
        listOf(
            Key(0f, bottom), Key(0.3f, bottom),
            Key(1.0f, mid, EaseIn, effort = 0.6f), Key(1.8f, top, EaseOut, effort = 1f),
            Key(2.5f, top, effort = 1f),
            Key(3.8f, mid, EaseIn, effort = 0.4f), Key(5.2f, bottom, EaseOut),
        ),
        dumbbells = bells(grip.first, grip.second), trail = both, glow = glow,
    )
}
private val bicepsCurl = curl(-85f to 0.5f, Biceps) // palms forward: handle across
private val hammerCurl = curl(-18f to 0.36f, ArmFlexors) // neutral grip: handle toward the viewer

val Calves = glow2(SHIN_R, 0.8f, 0f, 0.5f)
val Forearms = glow2(FOREARM_R, 0.5f, 0f, 0.55f)
val ObliqueL = listOf(Glow(SPINE, 1.0f, 0.55f, 0.6f))

private val sideBend = run {
    // Lean right (the figure's right = screen left): +15 on spine, head and clavicles; the right arm hangs, the left hand rests on the hip.
    fun lean(a: Float) = pose(SPINE to 180f + a, HEAD to 180f + a, CLAVICLE_R to -84f + a, UPPER_ARM_R to -4f, FOREARM_R to -2f, HAND_R to -2f) +
        mapOf(CLAVICLE_L to 84f + a, UPPER_ARM_L to 40f, FOREARM_L to -50f, HAND_L to -50f)
    val up = lean(0f); val bent = lean(20f); val past = lean(-4f)
    ExerciseAnimation(
        View.FRONT,
        listOf(
            Key(0f, up), Key(0.3f, up),
            Key(2.3f, bent, EaseInOut, effort = 1f), Key(2.8f, bent, effort = 1f), // 2 s down the thigh, brief pause
            Key(4.8f, past, EaseInOut, effort = 0.5f), Key(5.8f, up, EaseOut), // back up, slightly past centre
        ),
        dumbbells = listOf(Dumbbell(HAND_R, -8f, 0.36f)), trail = listOf(HAND_R), glow = ObliqueL,
    )
}

private val wideUprightRow = run {
    val bottom = pose(UPPER_ARM_R to -10f, FOREARM_R to -4f, HAND_R to -4f)
    val mid = pose(UPPER_ARM_R to -50f, FOREARM_R to 15f, HAND_R to 15f)
    val top = pose(UPPER_ARM_R to -82f, FOREARM_R to 40f, HAND_R to 40f) // elbows lead to shoulder height, hands at lower chest
    ExerciseAnimation(
        View.FRONT,
        listOf(
            Key(0f, bottom), Key(0.3f, bottom),
            Key(1.2f, mid, EaseIn, effort = 0.6f), Key(2.0f, top, EaseOut, effort = 1f),
            Key(2.6f, top, effort = 1f),
            Key(4.0f, mid, EaseIn, effort = 0.4f), Key(5.4f, bottom, EaseOut),
        ),
        dumbbells = bells(-90f, 0.5f), trail = both, glow = SideDelts + UpperTraps,
    )
}

private val calfRaise = run {
    // The pelvis is fixed in this engine, so the heel lift is the foot rolling onto the toes.
    val down = Standing
    val up = pose(FOOT_R to -4f)
    ExerciseAnimation(
        View.FRONT,
        listOf(
            Key(0f, down), Key(0.3f, down),
            Key(1.5f, up, EaseOut, effort = 1f), Key(2.5f, up, effort = 1f), // 1 s hold
            Key(5.5f, down, EaseInOut), // slow 3 s lower
        ),
        dumbbells = bells(-18f, 0.36f), glow = Calves,
    )
}

private fun hold(p: Pose, glow: List<Glow>, bells: List<Dumbbell>) = ExerciseAnimation(
    View.FRONT, listOf(Key(0f, p, effort = 0.8f), Key(4f, p, effort = 0.8f)), dumbbells = bells, glow = glow, // equal keys: breathing only
)
private val farmersHold = hold(pose(UPPER_ARM_R to -8f, FOREARM_R to -3f, HAND_R to -3f, CLAVICLE_R to -86f), Forearms + UpperTraps, bells(-18f, 0.36f))
private val suitcaseCarry = hold(pose(UPPER_ARM_R to -8f, FOREARM_R to -3f, HAND_R to -3f), Forearms.take(1) + ObliqueL, listOf(Dumbbell(HAND_R, -18f, 0.36f)))

private val armCircles = run {
    // Arms out at shoulder height; each hand traces a small circle (front view: up/down swing plus a little reach in and out).
    fun at(i: Int): Pose {
        val f = Math.toRadians((i % 8) * 45.0)
        val ua = -90f + 10f * kotlin.math.sin(f).toFloat()
        val fa = ua + 8f * kotlin.math.cos(f).toFloat()
        return pose(UPPER_ARM_R to ua, FOREARM_R to fa, HAND_R to fa)
    }
    ExerciseAnimation(
        View.FRONT, List(9) { Key(it * 0.3f, at(it), { x -> x }, effort = 0.6f) },
        trail = both, glow = SideDelts,
    )
}

/** Exercise id -> demo. Exercises not listed here fall back to their media file. */
val ExerciseAnimations: Map<String, ExerciseAnimation> = mapOf(
    "lateral-raise" to lateralRaise,
    "overhead-press" to overheadPress,
    "arnold-press" to arnoldPress,
    "front-raise" to frontRaise,
    "shrugs" to shrugs,
    "biceps-curl" to bicepsCurl,
    "hammer-curl" to hammerCurl,
    "dumbbell-side-bend" to sideBend,
    "wide-upright-row" to wideUprightRow,
    "calf-raise" to calfRaise,
    "farmers-walk" to farmersHold,
    "suitcase-carry" to suitcaseCarry,
    "arm-circles" to armCircles,
)
