package com.mushka.aether.media

import com.mushka.aether.media.Bone.*

/* Upper-body dumbbell demos (curl variations, triceps, back, chest, woodchop). See the how-to at the top of FigurePoses.kt. */

private val Lats = listOf(Glow(SPINE, 1.2f, -0.3f, 0.8f))
private val RearDelts = glow2(UPPER_ARM_R, 0.2f, -0.1f, 0.5f) + Lats
private val Core = listOf(Glow(SPINE, 1.0f, 0f, 0.9f))
private fun sp(p: Pose): Pose = SideStanding + p
private fun arm(ua: Float, fa: Float, ha: Float = fa) = same(UPPER_ARM_R to ua, FOREARM_R to fa, HAND_R to ha)
/** Standard rep timing: ~1.8 s up, 0.7 s hold, ~2.7 s down. */
private fun rep(bottom: Pose, mid: Pose, top: Pose) = listOf(
    Key(0f, bottom), Key(0.3f, bottom),
    Key(1.2f, mid, EaseIn, effort = 0.6f), Key(2.0f, top, EaseOut, effort = 1f),
    Key(2.7f, top, effort = 1f),
    Key(4.0f, mid, EaseIn, effort = 0.4f), Key(5.4f, bottom, EaseOut),
)

private fun sideDemo(bottom: Pose, mid: Pose, top: Pose, bells: List<Dumbbell>, glow: List<Glow>) =
    ExerciseAnimation(View.SIDE, rep(bottom, mid, top), dumbbells = bells, trail = listOf(HAND_R), glow = glow)

private val overheadTriceps = run {
    fun p(fa: Float) = sp(arm(176f, fa))
    sideDemo(p(-38f), p(-100f), p(176f), listOf(Dumbbell(HAND_R, 0f, 0.62f, relative = true)), Triceps)
}

/**
 * FRONT view of a figure hinged toward the camera (torso and bowed head foreshortened, knees soft), so the arms open out
 * to the sides in the plane we see. [ua]/[fa]: the figure's right upper arm and forearm at the bottom, middle and top.
 */
private fun backSweep(ua: FloatArray, fa: FloatArray, bells: List<Dumbbell>): ExerciseAnimation {
    // The head hangs toward us, below the line of the shoulders (Fore > 1 turns the bone past "pointing at the camera");
    // knees bent toward us a little.
    // The torso keeps ~0.6 of its height: its length shortens, but its chest-to-back depth now shows top to bottom.
    val bent = mapOf(Fore(SPINE) to 0.42f, Fore(HEAD) to 1.5f, Fore(THIGH_R) to 0.14f, Fore(THIGH_L) to 0.14f)
    fun p(i: Int) = planted(pose(UPPER_ARM_R to ua[i], FOREARM_R to fa[i], HAND_R to fa[i]) + bent, View.FRONT)
    return ExerciseAnimation(View.FRONT, rep(p(0), p(1), p(2)), dumbbells = bells, trail = listOf(HAND_R, HAND_L),
        glow = RearDelts.take(2) + Glow(SPINE, 2.1f, 0f, 0.75f))
}
// Palms facing each other (handle toward the viewer), arms nearly straight in a wide arc to shoulder height.
private val reverseFly = backSweep(floatArrayOf(-4f, -48f, -88f), floatArrayOf(-2f, -40f, -80f), listOf(Dumbbell(HAND_R, -18f, 0.3f), Dumbbell(HAND_L, 18f, 0.3f)))
private val woodchop = run {
    // Front view, hands together on one dumbbell: from high over one shoulder to low across the body, spine leaning with it.
    // Arm angles solved so both hands meet at the grip (upper arm, forearm+hand).
    fun p(ur: Float, fr: Float, ul: Float, fl: Float, lean: Float) = pose(SPINE to 180f + lean, HEAD to 180f + lean, THIGH_R to 12f, SHIN_R to -8f) +
        mapOf(UPPER_ARM_R to ur, FOREARM_R to fr, HAND_R to fr, UPPER_ARM_L to ul, FOREARM_L to fl, HAND_L to fl)
    val high = p(114f, 172f, 138f, 229f, -6f); val mid = p(80f, 76f, 45f, 112f, 3f); val low = p(45f, -20f, -48f, -5f, 12f)
    ExerciseAnimation(
        View.FRONT,
        listOf(
            Key(0f, high), Key(0.4f, high, effort = 0.4f),
            Key(1.2f, mid, EaseIn, effort = 0.8f), Key(2.0f, low, EaseOut, effort = 1f),
            Key(2.6f, low, effort = 1f),
            Key(3.8f, mid, EaseIn, effort = 0.4f), Key(5.0f, high, EaseOut),
        ),
        dumbbells = listOf(Dumbbell(HAND_R, 90f, 0.5f)), trail = listOf(HAND_R), glow = Core + FrontDelts,
    )
}

internal val UpperAnimations: Map<String, ExerciseAnimation> = mapOf(
    "overhead-triceps-extension" to overheadTriceps, "reverse-fly" to reverseFly,
)
