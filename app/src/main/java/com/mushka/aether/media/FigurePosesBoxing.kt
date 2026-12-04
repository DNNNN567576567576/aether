package com.mushka.aether.media

import com.mushka.aether.media.Bone.*

/* Boxing rounds (shadow and wall pad), chin tuck and tongue posture. See the how-to at the top of FigurePoses.kt. */

private val Punchers = FrontDelts + Triceps + SideDelts
private val NeckGlow = listOf(Glow(HEAD, 0.1f, 0f, 0.5f), Glow(HEAD, 0.3f, 0f, 0.45f))

// --- Straight punches, profile: orthodox stance, the far (_L) arm leads ---------------------------------------------------------

private fun stance(spine: Float, arms: Pose) = planted(
    sidePose(SPINE to spine, HEAD to spine - 2f, THIGH_R to -20f, SHIN_R to -6f, FOOT_R to 70f) +
        mapOf(THIGH_L to 22f, SHIN_L to 4f, FOOT_L to 82f) + arms,
) + (Root.X to -0.9f)

private val guard: Pose = mapOf(UPPER_ARM_L to 30f, FOREARM_L to 168f, HAND_L to 168f, UPPER_ARM_R to 15f, FOREARM_R to 160f, HAND_R to 160f)
// Lead hook seen from the side: the elbow lifts to shoulder height and the forearm folds up toward the camera (shortened).
private val hookArm: Pose = mapOf(UPPER_ARM_L to 84f, FOREARM_L to 150f, HAND_L to 150f, Fore(FOREARM_L) to 0.5f, Fore(HAND_L) to 0.5f)

private val ready = stance(180f, guard)
private val hook = stance(176f, guard + hookArm)

/** Rest in guard, then each punch snaps out and straight back; [punches] are the poses in order. */
private fun rounds(punches: List<Pose>, pad: Boolean): ExerciseAnimation {
    val keys = mutableListOf(Key(0f, ready), Key(0.4f, ready))
    var t = 0.4f
    for (p in punches) {
        keys += Key(t + 0.25f, p, EaseOut, effort = 1f); keys += Key(t + 0.4f, p, effort = 1f); keys += Key(t + 0.8f, ready, EaseIn)
        t += 1.0f; keys += Key(t, ready)
    }
    val fist = solve(punches.first(), View.SIDE).getValue(Joint.HAND_L)
    return ExerciseAnimation(
        View.SIDE, keys, glow = Punchers, props = if (pad) listOf(WallPad(fist.x + 0.3f, fist.y)) else emptyList(),
    )
}

// --- Hooks and slips, front view ----------------------------------------------------------------------------------------------

private val frontGuard = pose(UPPER_ARM_R to -20f, FOREARM_R to 170f, HAND_R to 170f)
/** Knees soft, head slips off the centre line to each side (the spine tilts, the hands stay up). */
private val slips = run {
    fun p(s: Float, dip: Float) = planted(frontGuard + mapOf(SPINE to s, HEAD to s, THIGH_R to dip, SHIN_R to -dip / 2f, THIGH_L to -dip, SHIN_L to dip / 2f), View.FRONT)
    val mid = p(180f, 8f); val left = p(190f, 12f); val right = p(170f, 12f)
    ExerciseAnimation(
        View.FRONT,
        listOf(Key(0f, mid), Key(0.6f, right, EaseInOut, effort = 0.6f), Key(1.2f, mid), Key(1.8f, left, EaseInOut, effort = 0.6f), Key(2.4f, mid)),
        glow = glow2(SPINE, 1.0f, 0.3f, 0.6f),
    )
}

// --- Jaw and neck posture ----------------------------------------------------------------------------------------------------

/** Standing in profile, the head glides back over the shoulders: from poking forward to level with a double chin. */
private val chinTuck = run {
    val poke = sidePose(SPINE to 176f, HEAD to 168f)
    val tuck = sidePose(SPINE to 180f, HEAD to 182f)
    ExerciseAnimation(
        View.SIDE,
        listOf(Key(0f, poke), Key(0.4f, poke), Key(1.4f, tuck, EaseOut, effort = 1f), Key(3.0f, tuck, effort = 1f), Key(4.0f, poke, EaseInOut), Key(4.4f, poke)),
        glow = NeckGlow,
    )
}

private val tonguePosture = run {
    val p = sidePose(HEAD to 181f) // jaw closed, head level; the work is inside the mouth, so it is a still hold
    ExerciseAnimation(View.SIDE, listOf(Key(0f, p, effort = 0.6f), Key(4f, p, effort = 0.6f)), glow = NeckGlow)
}

internal val BoxingAnimations: Map<String, ExerciseAnimation> = mapOf(
    "chin-tuck" to chinTuck, "tongue-posture-hold" to tonguePosture,
)
