package com.mushka.aether.media

import com.mushka.aether.media.Bone.*

/*
 * Exercise demos as data. To add one: write its keys (and dumbbells/trail) below and register it by exercise id.
 * Angles follow FigureAnimation.kt: degrees, 0 = down, -90 = toward screen left (the figure's right in front view).
 * The first and last key must be the same pose so the loop is seamless (FigureAnimationTest checks every entry).
 */

/** Sets each _R bone and its mirror-image _L twin; centre bones (spine, head) as given. */
fun sym(vararg a: Pair<Bone, Float>): Pose = a.flatMap { (b, v) -> if (b.mirror == b) listOf(b to v) else listOf(b to v, b.mirror to -v) }.toMap()

/** Standing tall, front view, arms relaxed at the sides, feet hip-width. Poses override only the bones that move. */
val Standing: Pose = sym(
    SPINE to 180f, HEAD to 180f, CLAVICLE_R to -84f, UPPER_ARM_R to -8f, FOREARM_R to -3f, HAND_R to -3f,
    PELVIS_R to -90f, THIGH_R to 2f, SHIN_R to -1f, FOOT_R to -32f,
)

fun pose(vararg a: Pair<Bone, Float>): Pose = Standing + sym(*a)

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
            Key(1.3f, mid, EaseIn), Key(2.3f, top, EaseOut), // 2 s raise
            Key(3.3f, top), // 1 s hold
            Key(4.8f, mid, EaseIn), Key(6.3f, bottom, EaseOut), // 3 s lower
        ),
        // Palms face in at the bottom and down at the top: either way the handle runs front-to-back, toward the viewer.
        dumbbells = listOf(Dumbbell(HAND_R, -18f, 0.36f), Dumbbell(HAND_L, 18f, 0.36f)),
        trail = listOf(HAND_R, HAND_L),
    )
}

/** Exercise id -> demo. Exercises not listed here fall back to their media file. */
val ExerciseAnimations: Map<String, ExerciseAnimation> = mapOf(
    "lateral-raise" to lateralRaise,
)
