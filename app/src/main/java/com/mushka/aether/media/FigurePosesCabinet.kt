package com.mushka.aether.media

import androidx.compose.ui.geometry.Offset
import com.mushka.aether.media.Bone.*

/* Cabinet moves (a knee-high box under the upper back: bench press, fly, hip thrust) and the bent-over Y-T-W raise. See FigurePoses.kt. */

private const val BOX_H = 1.6f
private const val BOX_TOP = 3.65f - BOX_H
private const val BODY_HALF = 0.45f // the shoulder line sits this far above the box top
private val ChestG = listOf(Glow(SPINE, 1.9f, 0.3f, 0.75f))
private val acrossBells = listOf(Dumbbell(HAND_R, 30f, 0.22f), Dumbbell(HAND_L, 30f, 0.22f))

private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

/**
 * Upper back on the box, feet flat on the floor. t = 0: hips sunk (knees up); t = 1: hips high, torso level (shoulders-hips-knees line).
 * The spine is solved so the shoulder stays at box height; planted() keeps the feet down.
 */
private fun onBox(t: Float, arms: Pose = emptyMap()): Pose {
    fun legs(spine: Float) = planted(
        sidePose(SPINE to spine, HEAD to -90f, THIGH_R to lerp(128f, 94f, t), SHIN_R to lerp(11f, -2f, t), FOOT_R to 82f) + arms,
    ) + (Root.X to 0.9f)
    var lo = -140f; var hi = -60f
    repeat(30) {
        val m = (lo + hi) / 2
        if (solve(legs(m), View.SIDE).getValue(Joint.SHOULDER_R).y > BOX_TOP - BODY_HALF) hi = m else lo = m
    }
    return legs((lo + hi) / 2)
}

private fun cabinetBox(): Prop {
    val sh = solve(onBox(1f), View.SIDE).getValue(Joint.SHOULDER_R)
    return Box(sh.x - 1.3f, BOX_TOP, 1.9f, BOX_H)
}

/** Dumbbells pressed up from beside the chest: the forearms stay vertical, the upper arms swing from level with the body to vertical. */
private val benchPress = run {
    fun p(ua: Float) = onBox(1f, same(UPPER_ARM_R to ua, FOREARM_R to 180f, HAND_R to 180f))
    val bottom = p(62f); val mid = p(120f); val top = p(178f)
    ExerciseAnimation(
        View.SIDE,
        listOf(
            Key(0f, bottom), Key(0.3f, bottom),
            Key(1.2f, mid, EaseIn, effort = 0.6f), Key(2.0f, top, EaseOut, effort = 1f), Key(2.7f, top, effort = 1f),
            Key(4.0f, mid, EaseIn, effort = 0.4f), Key(5.4f, bottom, EaseOut),
        ),
        dumbbells = acrossBells, trail = listOf(HAND_R), glow = ChestG + FrontDelts + Triceps, props = listOf(cabinetBox()), zoom = 0.85f, lift = -1.0f,
    )
}

/** Arms nearly straight, a soft elbow: the bells open out to the sides (toward us, so the arms shorten) and sweep back over the chest. */
private val benchFly = run {
    fun p(f: Float) = onBox(
        1f,
        same(UPPER_ARM_R to lerp(176f, 112f, f), FOREARM_R to lerp(176f, 122f, f), HAND_R to lerp(176f, 122f, f)) +
            mapOf(Fore(UPPER_ARM_R) to 0.7f * f, Fore(UPPER_ARM_L) to 0.7f * f, Fore(FOREARM_R) to 0.6f * f, Fore(FOREARM_L) to 0.6f * f),
    )
    val top = p(0f); val mid = p(0.5f); val bottom = p(1f)
    ExerciseAnimation(
        View.SIDE,
        listOf(
            Key(0f, top), Key(0.3f, top),
            Key(1.5f, mid, EaseIn, effort = 0.4f), Key(2.7f, bottom, EaseOut, effort = 0.5f), Key(3.0f, bottom, effort = 0.5f),
            Key(4.0f, mid, EaseIn, effort = 0.8f), Key(5.0f, top, EaseOut, effort = 1f), Key(5.6f, top, effort = 1f), Key(6.0f, top),
        ),
        dumbbells = acrossBells, trail = listOf(HAND_R), glow = ChestG + FrontDelts, props = listOf(cabinetBox()), zoom = 0.85f, lift = -1.0f,
    )
}

/** Drive the hips up until the torso is level: one dumbbell rests across the hip crease, held by both hands. */
private val hipThrust = run {
    fun p(t: Float): Pose {
        val b = onBox(t)
        val hip = solve(b, View.SIDE).getValue(Joint.PELVIS)
        return b.armsTo(Offset(hip.x + 0.1f, hip.y - 0.3f), 90f, 0f) { it.y }
    }
    val low = p(0f); val mid = p(0.5f); val top = p(1f)
    ExerciseAnimation(
        View.SIDE,
        listOf(
            Key(0f, low), Key(0.4f, low),
            Key(1.3f, mid, EaseIn, effort = 0.6f), Key(2.0f, top, EaseOut, effort = 1f), Key(3.0f, top, effort = 1f),
            Key(4.2f, mid, EaseIn, effort = 0.4f), Key(5.4f, low, EaseOut), Key(5.8f, low),
        ),
        dumbbells = listOf(Dumbbell(HAND_R, 30f, 0.22f)), glow = Glutes + Hamstrings, props = listOf(cabinetBox()), zoom = 0.85f, lift = -1.0f,
    )
}

/**
 * FRONT view of a figure hinged toward the camera (as in reverse-fly): arms hang, then rise into a Y (up and out overhead), a T
 * (straight out to the sides) and a W (elbows bent and pulled back and down, hands by the shoulders), each held briefly.
 */
private val ytwRaise = run {
    val bent = mapOf(Fore(SPINE) to 0.42f, Fore(HEAD) to 1.5f, Fore(THIGH_R) to 0.14f, Fore(THIGH_L) to 0.14f)
    fun p(ua: Float, fa: Float, fore: Float = 0f) = planted(
        pose(UPPER_ARM_R to ua, FOREARM_R to fa, HAND_R to fa) + bent +
            mapOf(Fore(UPPER_ARM_R) to fore, Fore(UPPER_ARM_L) to fore, Fore(FOREARM_R) to fore, Fore(FOREARM_L) to fore), View.FRONT,
    )
    val hang = p(-4f, -2f)
    val y = p(-152f, -158f, 0.2f)
    val t = p(-90f, -90f)
    val w = p(-35f, -150f)
    ExerciseAnimation(
        View.FRONT,
        listOf(
            Key(0f, hang), Key(0.3f, hang),
            Key(1.2f, y, EaseOut, effort = 1f), Key(1.9f, y, effort = 1f), Key(2.7f, hang, EaseInOut, effort = 0.2f), Key(3.0f, hang),
            Key(3.9f, t, EaseOut, effort = 1f), Key(4.6f, t, effort = 1f), Key(5.4f, hang, EaseInOut, effort = 0.2f), Key(5.7f, hang),
            Key(6.6f, w, EaseOut, effort = 1f), Key(7.3f, w, effort = 1f), Key(8.1f, hang, EaseInOut), Key(8.4f, hang),
        ),
        glow = glow2(UPPER_ARM_R, 0.2f, -0.1f, 0.5f) + Glow(SPINE, 2.1f, 0f, 0.75f) + UpperTraps, zoom = 0.85f, lift = -0.3f,
    )
}

/**
 * Tripod one-arm row, side view: staggered stance, hips back, torso hinged (about 18 degrees above level), far hand flat on the cube,
 * near arm hangs beside it, rows the bell to the hip with the elbow tight past the torso, lowers. The far arm is straight and its
 * angle is solved so the fist rests on the box top in every frame.
 */
private const val ROW_SPINE = 108f
private fun rowPose(ua: Float, fa: Float): Pose {
    val base = sidePose(SPINE to ROW_SPINE, HEAD to ROW_SPINE + 12f, THIGH_R to 32f, SHIN_R to -22f) + mapOf(
        THIGH_L to -18f, SHIN_L to -4f, UPPER_ARM_R to ua, FOREARM_R to fa, HAND_R to fa,
    )
    val grounded = planted(base) + (Root.X to -1.6f)
    val sh = solve(grounded, View.SIDE).getValue(Joint.SHOULDER_L)
    var lo = 0f; var hi = 90f // far arm straight, angle from vertical: solved so the fist rests on the box top
    repeat(30) {
        val m = (lo + hi) / 2
        val h = sh.y + (1.55f + 1.3f + 0.3f) * kotlin.math.cos(m * kotlin.math.PI.toFloat() / 180)
        if (h > BOX_TOP - 0.12f) lo = m else hi = m
    }
    val a = (lo + hi) / 2
    return grounded + mapOf(UPPER_ARM_L to a, FOREARM_L to a, HAND_L to a)
}

private val singleArmRow = run {
    val down = rowPose(2f, 0f); val mid = rowPose(-55f, -6f); val top = rowPose(-108f, -8f)
    val j = solve(down, View.SIDE)
    val hand = j.getValue(Joint.HAND_L) // a cube (as wide as tall) under the support hand; the working arm hangs behind its back edge
    ExerciseAnimation(
        View.SIDE,
        listOf(
            Key(0f, down), Key(0.4f, down),
            Key(1.2f, mid, EaseIn, effort = 0.6f), Key(1.8f, top, EaseOut, effort = 1f), Key(2.5f, top, effort = 1f),
            Key(4.0f, mid, EaseIn, effort = 0.4f), Key(5.4f, down, EaseOut), Key(5.8f, down),
        ),
        dumbbells = listOf(Dumbbell(HAND_R, 90f, 0.6f, relative = true)), trail = listOf(HAND_R),
        glow = listOf(Glow(SPINE, 1.2f, -0.3f, 0.8f), Glow(SPINE, 1.9f, -0.3f, 0.7f)) + glow2(UPPER_ARM_R, 0.2f, -0.1f, 0.5f).take(1) + Biceps.take(1),
        props = listOf(Box(hand.x - BOX_H / 2, BOX_TOP, BOX_H, BOX_H)), zoom = 0.85f, lift = 0.1f,
    )
}

internal val CabinetAnimations: Map<String, ExerciseAnimation> = mapOf(
    "bench-press" to benchPress, "bench-fly" to benchFly, "hip-thrust" to hipThrust, "ytw-raise" to ytwRaise, "single-arm-row" to singleArmRow,
)
