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

/** Exercise id -> demo. Exercises not listed here fall back to their media file. */
val ExerciseAnimations: Map<String, ExerciseAnimation> = mapOf(
    "lateral-raise" to lateralRaise,
)
