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
private val jabArm: Pose = mapOf(UPPER_ARM_L to 86f, FOREARM_L to 88f, HAND_L to 88f)
private val crossArm: Pose = mapOf(UPPER_ARM_R to 86f, FOREARM_R to 88f, HAND_R to 88f)
// Lead hook seen from the side: the elbow lifts to shoulder height and the forearm folds up toward the camera (shortened).
private val hookArm: Pose = mapOf(UPPER_ARM_L to 84f, FOREARM_L to 150f, HAND_L to 150f, Fore(FOREARM_L) to 0.5f, Fore(HAND_L) to 0.5f)

private val ready = stance(180f, guard)
private val jab = stance(174f, guard + jabArm)
private val cross = stance(172f, guard + crossArm)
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
        View.SIDE, keys, glow = Punchers, props = if (pad) listOf(WallPad(fist.x + 0.3f, fist.y)) else emptyList(), zoom = 0.9f,
    )
}

private val jabCross = rounds(listOf(jab, cross), pad = false)
private val padJabCross = rounds(listOf(jab, cross), pad = true)
private val combo = rounds(listOf(jab, cross, hook), pad = false)
private val padCombo = rounds(listOf(jab, cross, hook), pad = true)

// Uppercuts, profile: the shoulder and knees dip, the fist drops to belt height, then the whole body drives up and the fist
// rises in front of the chin (elbow low, forearm pointing up and forward). Lead (far) arm first, then the rear (near) arm.
private val dipLead = stance(177f, guard + mapOf(UPPER_ARM_L to 15f, FOREARM_L to 100f, HAND_L to 100f))
private val upperLead = stance(171f, guard + mapOf(UPPER_ARM_L to 38f, FOREARM_L to 168f, HAND_L to 168f))
private val dipRear = stance(178f, guard + mapOf(UPPER_ARM_R to 12f, FOREARM_R to 100f, HAND_R to 100f))
private val upperRear = stance(168f, guard + mapOf(UPPER_ARM_R to 38f, FOREARM_R to 168f, HAND_R to 168f))

private fun uppercutRounds(pad: Boolean): ExerciseAnimation {
    val keys = mutableListOf(Key(0f, ready), Key(0.4f, ready))
    var t = 0.4f
    for ((dip, up) in listOf(dipLead to upperLead, dipRear to upperRear)) {
        keys += Key(t + 0.3f, dip, EaseIn, effort = 0.3f); keys += Key(t + 0.5f, up, EaseOut, effort = 1f)
        keys += Key(t + 0.65f, up, effort = 1f); keys += Key(t + 1.1f, ready, EaseIn)
        t += 1.3f; keys += Key(t, ready)
    }
    val fist = solve(upperLead, View.SIDE).getValue(Joint.HAND_L)
    return ExerciseAnimation(
        View.SIDE, keys, glow = Punchers, props = if (pad) listOf(WallPad(fist.x + 0.3f, fist.y)) else emptyList(), zoom = 0.9f,
    )
}
private val shadowUppercuts = uppercutRounds(pad = false)
private val padUppercuts = uppercutRounds(pad = true)

// --- Hooks and slips, front view ----------------------------------------------------------------------------------------------

private val frontGuard = pose(UPPER_ARM_R to -20f, FOREARM_R to 170f, HAND_R to 170f)
private val hookR = frontGuard + mapOf(UPPER_ARM_R to -92f, FOREARM_R to 130f, HAND_R to 130f, Fore(FOREARM_R) to 0.3f, Fore(HAND_R) to 0.3f, SPINE to 176f)
private val hookL = frontGuard + mapOf(UPPER_ARM_L to 92f, FOREARM_L to -130f, HAND_L to -130f, Fore(FOREARM_L) to 0.3f, Fore(HAND_L) to 0.3f, SPINE to 184f)

private fun hooks(pad: Boolean): ExerciseAnimation {
    val keys = listOf(
        Key(0f, frontGuard), Key(0.4f, frontGuard),
        Key(0.7f, hookL, EaseOut, effort = 1f), Key(0.9f, hookL, effort = 1f), Key(1.4f, frontGuard, EaseIn), Key(1.6f, frontGuard),
        Key(1.9f, hookR, EaseOut, effort = 1f), Key(2.1f, hookR, effort = 1f), Key(2.6f, frontGuard, EaseIn), Key(2.8f, frontGuard),
    )
    val l = solve(hookL, View.FRONT).getValue(Joint.ELBOW_L); val r = solve(hookR, View.FRONT).getValue(Joint.ELBOW_R) // the elbow is what lands on the pad
    return ExerciseAnimation(
        View.FRONT, keys, glow = Punchers, props = if (pad) listOf(WallPad(l.x + 0.3f, l.y), WallPad(r.x - 0.3f, r.y)) else emptyList(), zoom = 0.8f,
    )
}

private val shadowHooks = hooks(pad = false)
private val padHooks = hooks(pad = true)

/** Knees soft, head slips off the centre line to each side (the spine tilts, the hands stay up). */
private val slips = run {
    fun p(s: Float, dip: Float) = planted(frontGuard + mapOf(SPINE to s, HEAD to s, THIGH_R to dip, SHIN_R to -dip / 2f, THIGH_L to -dip, SHIN_L to dip / 2f), View.FRONT)
    val mid = p(180f, 8f); val left = p(190f, 12f); val right = p(170f, 12f)
    ExerciseAnimation(
        View.FRONT,
        listOf(Key(0f, mid), Key(0.6f, right, EaseInOut, effort = 0.6f), Key(1.2f, mid), Key(1.8f, left, EaseInOut, effort = 0.6f), Key(2.4f, mid)),
        glow = glow2(SPINE, 1.0f, 0.3f, 0.6f), zoom = 0.9f,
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
    "shadowboxing-jab-cross" to jabCross, "pad-jab-cross" to padJabCross, "shadowboxing-slips" to slips,
    "shadowboxing-hooks" to shadowHooks, "pad-hooks" to padHooks, "shadowboxing-combo" to combo, "pad-combo" to padCombo,
    "shadowboxing-uppercuts" to shadowUppercuts, "pad-uppercuts" to padUppercuts,
    "chin-tuck" to chinTuck, "tongue-posture-hold" to tonguePosture,
)
