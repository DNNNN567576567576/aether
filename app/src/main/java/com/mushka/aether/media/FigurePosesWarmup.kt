package com.mushka.aether.media

import com.mushka.aether.media.Bone.*
import kotlin.math.cos
import kotlin.math.sin

/* Bodyweight warm-up demos (no dumbbells, gentle tempo). See the how-to at the top of FigurePoses.kt. */

private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t
private fun armsSame(ua: Float, fa: Float, ha: Float = fa) = same(UPPER_ARM_R to ua, FOREARM_R to fa, HAND_R to ha)

private val warmMarch = run {
    // Near/far legs lift in turn (thigh forward, shin hanging), the opposite arm swings forward, the same-side arm back.
    fun p(lifted: String) = planted(
        sidePose(SPINE to 180f, HEAD to 180f) +
            mapOf(
                Bone.valueOf("THIGH_$lifted") to 85f, Bone.valueOf("SHIN_$lifted") to -5f, Bone.valueOf("FOOT_$lifted") to 60f,
            ) + if (lifted == "R")
            mapOf(UPPER_ARM_L to 40f, FOREARM_L to 85f, HAND_L to 85f, UPPER_ARM_R to -25f, FOREARM_R to 10f, HAND_R to 10f)
        else mapOf(UPPER_ARM_R to 40f, FOREARM_R to 85f, HAND_R to 85f, UPPER_ARM_L to -25f, FOREARM_L to 10f, HAND_L to 10f),
    )
    val stand = planted(sidePose(UPPER_ARM_R to 8f, FOREARM_R to 45f, HAND_R to 45f))
    val r = p("R"); val l = p("L")
    ExerciseAnimation(
        View.SIDE,
        listOf(
            Key(0f, stand), Key(0.5f, r, EaseInOut, effort = 0.5f), Key(1f, stand), Key(1.5f, l, EaseInOut, effort = 0.5f), Key(2f, stand),
        ),
        glow = Quads,
    )
}

private val warmShoulderRolls = run {
    // Front view, arms hanging: the shoulders circle up -> back (wider) -> down -> forward (rounded in, narrower) -> up.
    // Up/down is the clavicle angle (a shrug); back/forward is the clavicle's on-screen length (Fore: < 0 wider, > 0 narrower).
    fun p(i: Int): Pose {
        val f = Math.toRadians(i * 30.0); val up = cos(f).toFloat(); val fwd = -sin(f).toFloat()
        val fore = 0.18f * fwd
        return pose(CLAVICLE_R to -88f - 14f * up) + mapOf(Fore(CLAVICLE_R) to fore, Fore(CLAVICLE_L) to fore)
    }
    ExerciseAnimation(View.FRONT, List(13) { Key(it * 0.25f, p(it % 12), { x -> x }, effort = 0.35f) }, glow = UpperTraps)
}

private val warmTorsoTwist = run {
    // Arms straight out in a T, hips and legs square. The upper body turns: the arm coming toward the camera shortens
    // (Fore), the other stays long, swinging back; the shoulder line narrows and the chest and head follow a little.
    fun p(s: Float): Pose {
        val a = kotlin.math.abs(s); val near = 0.6f * a; val farK = 0.08f * a // s > 0: the figure's right arm comes forward
        val (r, l) = if (s >= 0f) near to farK else farK to near
        return pose(UPPER_ARM_R to -90f, FOREARM_R to -90f, HAND_R to -90f) + mapOf(
            Fore(UPPER_ARM_R) to r, Fore(FOREARM_R) to r, Fore(HAND_R) to r,
            Fore(UPPER_ARM_L) to l, Fore(FOREARM_L) to l, Fore(HAND_L) to l,
            Fore(CLAVICLE_R) to 0.2f * a + 0.15f * s, Fore(CLAVICLE_L) to 0.2f * a - 0.15f * s,
            SPINE to 180f + 2f * s, HEAD to 180f + 3f * s,
        )
    }
    val c = p(0f); val r = p(1f); val l = p(-1f)
    ExerciseAnimation(
        View.FRONT,
        listOf(Key(0f, c), Key(0.9f, r, EaseOut, effort = 0.6f), Key(1.8f, c, EaseIn, effort = 0.3f), Key(2.7f, l, EaseOut, effort = 0.6f), Key(3.6f, c, EaseIn)),
        glow = listOf(Glow(SPINE, 0.7f, 0.45f, 0.6f), Glow(SPINE, 0.7f, -0.45f, 0.6f)), zoom = 0.85f,
    )
}

private val warmLegSwings = run {
    // Far leg planted, far hand out in front for balance; the near leg swings forward and back like a pendulum, knee straight.
    fun p(a: Float) = planted(
        sidePose() + mapOf(
            THIGH_R to a, SHIN_R to a * 0.9f, FOOT_R to 82f + a * 0.4f,
        ) + mapOf(UPPER_ARM_R to -15f, FOREARM_R to -5f, HAND_R to -5f, UPPER_ARM_L to 60f, FOREARM_L to 66f, HAND_L to 66f),
    )
    val front = p(50f); val back = p(-30f)
    ExerciseAnimation(
        View.SIDE,
        listOf(Key(0f, front), Key(1.5f, back, EaseInOut, effort = 0.5f), Key(3f, front, EaseInOut, effort = 0.5f)),
        glow = Quads + Hamstrings,
    )
}

private val warmSquat = run {
    // The dumbbell-squat poses, hands free: arms reach forward as the hips sink, for balance.
    fun p(t: Float) = squat(t, armsSame(mix(0f, 68f, t), mix(0f, 70f, t)))
    ExerciseAnimation(View.SIDE, loop(p(0f), p(0.5f), p(1f), 1.4f, 0.3f, 1.0f), glow = Quads + Glutes, zoom = 0.8f)
}

private val warmReverseLunge = run {
    // The reverse-lunge poses, hands free (arms hang at the sides).
    ExerciseAnimation(
        View.SIDE, loop(reverseLunge(0f), reverseLunge(0.5f), reverseLunge(1f), 1.2f, 0.2f, 1.0f),
        glow = Quads + Glutes, zoom = 0.9f, lift = 0.17f,
    )
}

private val warmCatCow = run {
    // Hands and knees (bird-dog start), hands and knees planted; the spine bows (Bend) between pelvis and shoulders.
    // Cat: back rounds up, head tucks, tailbone tucks under; cow: belly drops, head and tailbone lift.
    val flat = table(0f, 0f, 0f, 0f)
    fun p(k: Float) = flat + mapOf(Bend(SPINE) to (if (k > 0f) 24f else 30f) * k, HEAD to tableSpine + 12f - (if (k > 0f) 70f else 45f) * k)
    val cat = p(1f); val cow = p(-1f)
    ExerciseAnimation(
        View.SIDE,
        listOf(Key(0f, cat, effort = 0.5f), Key(2.25f, cow, EaseInOut, effort = 0.5f), Key(4.5f, cat, EaseInOut, effort = 0.5f)),
        glow = CoreFront(), zoom = 0.75f, lift = 0.5f,
    )
}

private fun CoreFront() = listOf(Glow(SPINE, 1.0f, -0.25f, 0.8f))

private val warmArmSwings = run {
    // Open hugs: arms wide at shoulder height, then swing in (toward the camera, so short) to cross in front of the chest.
    val open = pose(UPPER_ARM_R to -95f, FOREARM_R to -95f, HAND_R to -95f) + mapOf(Fore(UPPER_ARM_R) to 0.15f, Fore(FOREARM_R) to 0.15f, Fore(UPPER_ARM_L) to 0.15f, Fore(FOREARM_L) to 0.15f)
    val mid = pose(UPPER_ARM_R to -20f, FOREARM_R to -20f, HAND_R to -20f) + mapOf(Fore(UPPER_ARM_R) to 0.7f, Fore(FOREARM_R) to 0.7f, Fore(UPPER_ARM_L) to 0.7f, Fore(FOREARM_L) to 0.7f)
    val cross = pose(UPPER_ARM_R to 80f, FOREARM_R to 80f, HAND_R to 80f) + mapOf(Fore(UPPER_ARM_R) to 0.35f, Fore(FOREARM_R) to 0.35f, Fore(UPPER_ARM_L) to 0.35f, Fore(FOREARM_L) to 0.35f)
    ExerciseAnimation(
        View.FRONT,
        listOf(Key(0f, open), Key(0.75f, mid, EaseIn, effort = 0.4f), Key(1.5f, cross, EaseOut, effort = 0.6f), Key(2.25f, mid, EaseIn, effort = 0.4f), Key(3f, open, EaseOut)),
        glow = FrontDelts, zoom = 0.8f,
    )
}

internal val WarmupAnimations: Map<String, ExerciseAnimation> = mapOf(
    "march-in-place" to warmMarch, "shoulder-rolls" to warmShoulderRolls, "torso-twist" to warmTorsoTwist,
    "leg-swings" to warmLegSwings, "bodyweight-squat" to warmSquat, "bodyweight-reverse-lunge" to warmReverseLunge,
    "cat-cow" to warmCatCow, "arm-swings" to warmArmSwings,
)
