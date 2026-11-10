package com.mushka.aether.media

import com.mushka.aether.media.Bone.*

/* Upper-body dumbbell demos (curl variations, triceps, back, chest, woodchop). See the how-to at the top of FigurePoses.kt. */

private val Lats = listOf(Glow(SPINE, 1.2f, -0.3f, 0.8f))
private val Chest = listOf(Glow(SPINE, 1.9f, 0.3f, 0.75f))
private val RearDelts = glow2(UPPER_ARM_R, 0.2f, -0.1f, 0.5f) + Lats
private val Core = listOf(Glow(SPINE, 1.0f, 0f, 0.9f))
private val acrossBell = listOf(Dumbbell(HAND_R, 30f, 0.22f), Dumbbell(HAND_L, 30f, 0.22f)) // handle toward the viewer
private val neutralBell = listOf(Dumbbell(HAND_R, 90f, 0.6f, relative = true), Dumbbell(HAND_L, 90f, 0.6f, relative = true))

private fun sp(p: Pose): Pose = SideStanding + p
private fun arm(ua: Float, fa: Float, ha: Float = fa) = same(UPPER_ARM_R to ua, FOREARM_R to fa, HAND_R to ha)
private fun armOne(side: String, ua: Float, fa: Float, ha: Float = fa): Pose =
    mapOf(Bone.valueOf("UPPER_ARM_$side") to ua, Bone.valueOf("FOREARM_$side") to fa, Bone.valueOf("HAND_$side") to ha)

/** Bent over from the hips (spine angle [s], 180 = upright, 90 = flat), knees soft, feet on the floor. */
private fun hinge(s: Float, a: Pose, extra: Pose = emptyMap()) =
    planted(sidePose(SPINE to s, HEAD to s + 35f, THIGH_R to 25f, SHIN_R to -12f) + a + extra) + (Root.X to -1f)

/** Standard rep timing: ~1.8 s up, 0.7 s hold, ~2.7 s down. */
private fun rep(bottom: Pose, mid: Pose, top: Pose) = listOf(
    Key(0f, bottom), Key(0.3f, bottom),
    Key(1.2f, mid, EaseIn, effort = 0.6f), Key(2.0f, top, EaseOut, effort = 1f),
    Key(2.7f, top, effort = 1f),
    Key(4.0f, mid, EaseIn, effort = 0.4f), Key(5.4f, bottom, EaseOut),
)

private fun sideDemo(bottom: Pose, mid: Pose, top: Pose, bells: List<Dumbbell>, glow: List<Glow>, zoom: Float = 1f, lift: Float = 0.17f) =
    ExerciseAnimation(View.SIDE, rep(bottom, mid, top), dumbbells = bells, trail = listOf(HAND_R), glow = glow, zoom = zoom, lift = lift)

private val concentrationCurl = run {
    // Hinged forward, working upper arm hangs still; far hand braces on the knee.
    fun p(fa: Float, ha: Float) = hinge(120f, arm(0f, fa, ha), armOne("L", 35f, 30f))
    sideDemo(p(2f, 2f), p(70f, 72f), p(150f, 155f), listOf(Dumbbell(HAND_R, 30f, 0.22f)), Biceps.take(1))
}

// Elbows travel back so the bells slide up the torso.
private val dragCurl = sideDemo(sp(arm(0f, 4f)), sp(arm(-18f, 70f)), sp(arm(-38f, 125f, 130f)), acrossBell, Biceps)

private val zottmanCurl = run {
    // Palms up on the way up (wrist leads); at the top the grip turns over (the bells swing edge-on and back), palms down on the
    // way down (wrist trails, as in a reverse curl); at the bottom it turns back.
    val over = mapOf(Twist(HAND_R) to 180f, Twist(HAND_L) to 180f)
    val up0 = sp(arm(-2f, 4f)); val upMid = sp(arm(-2f, 80f)); val top = sp(arm(4f, 150f, 155f))
    val topDown = sp(arm(4f, 145f, 128f)) + over; val downMid = sp(arm(-2f, 80f, 62f)) + over; val down0 = sp(arm(-2f, 4f, 0f)) + over
    ExerciseAnimation(
        View.SIDE,
        listOf(
            Key(0f, up0), Key(0.3f, up0),
            Key(1.2f, upMid, EaseIn, effort = 0.6f), Key(2.0f, top, EaseOut, effort = 1f),
            Key(3.0f, topDown, { it }, effort = 1f),
            Key(4.4f, downMid, EaseIn, effort = 0.5f), Key(5.8f, down0, EaseOut, effort = 0.3f),
            Key(6.8f, up0, { it }),
        ),
        dumbbells = acrossBell, trail = listOf(HAND_R), glow = Biceps + Forearms,
    )
}

// Overhand grip: wrists stay a touch extended (hand angle trails the forearm).
private val reverseCurl = sideDemo(sp(arm(-2f, 4f, 0f)), sp(arm(-2f, 80f, 62f)), sp(arm(4f, 140f, 120f)), acrossBell, ArmFlexors + Forearms)

private val kickback = run {
    // Torso near flat, upper arms pinned parallel to it; only the forearms swing back.
    val s = 105f; val up = s - 180f
    sideDemo(hinge(s, arm(up, 0f)), hinge(s, arm(up, -40f)), hinge(s, arm(up, up + 5f)), neutralBell, Triceps)
}

private fun overhead(oneArm: Boolean): ExerciseAnimation {
    fun p(fa: Float) = sp(arm(176f, fa)).let { if (oneArm) it + armOne("L", 0f, 6f) else it }
    return sideDemo(p(-38f), p(-100f), p(176f), listOf(Dumbbell(HAND_R, 0f, 0.62f, relative = true)), if (oneArm) Triceps.take(1) else Triceps, zoom = 0.8f, lift = 0.9f)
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
        glow = RearDelts.take(2) + Glow(SPINE, 2.1f, 0f, 0.75f), zoom = 0.85f, lift = -0.3f)
}
// Palms facing each other (handle toward the viewer), arms nearly straight in a wide arc to shoulder height.
private val reverseFly = backSweep(floatArrayOf(-4f, -48f, -88f), floatArrayOf(-2f, -40f, -80f), listOf(Dumbbell(HAND_R, -18f, 0.3f), Dumbbell(HAND_L, 18f, 0.3f)))
// Palms facing back (handle across, in our plane), elbows bent and leading: the hands stay under the elbows.
private val rearDeltRaise = backSweep(floatArrayOf(-10f, -52f, -88f), floatArrayOf(6f, -12f, -24f), neutralBell)

private val bentOverRow = run {
    val s = 120f
    sideDemo(hinge(s, arm(4f, 4f)), hinge(s, arm(-30f, 0f)), hinge(s, arm(-70f, -12f)), neutralBell, Lats + Biceps)
}

private val singleArmRow = run {
    // Far hand braced on the chair (drawn as a hand on the thigh), near arm rows.
    fun p(ua: Float, fa: Float) = hinge(100f, arm(ua, fa) + same(THIGH_R to -15f, SHIN_R to -15f), armOne("L", -35f, -50f) + same(THIGH_L to 40f, SHIN_L to -8f))
    sideDemo(p(2f, 2f), p(-35f, -2f), p(-75f, -15f), listOf(Dumbbell(HAND_R, 90f, 0.6f, relative = true)), Lats + Biceps.take(1))
}

/** On the back, head to screen left, knees up, feet down; the body shifts right to fit the frame. */
private fun lying(a: Pose) =
    planted(sidePose(SPINE to -90f, HEAD to -90f, THIGH_R to 125f, SHIN_R to 10f, FOOT_R to 90f) + a) + (Root.X to 1.2f)

private val pullover = run {
    // Arms straight over the chest, lowered in an arc to behind the head and pulled back.
    fun p(ua: Float) = lying(arm(ua, ua))
    sideDemo(p(180f), p(205f), p(240f), listOf(Dumbbell(HAND_R, 30f, 0.22f)), Lats + Chest, zoom = 0.78f, lift = -1.2f)
}

private val floorPress = run {
    // Upper arms rest on the floor at the bottom (elbows just under shoulder level), forearms vertical.
    fun p(ua: Float) = lying(arm(ua, 180f))
    sideDemo(p(70f), p(125f), p(180f), acrossBell, Chest + FrontDelts + Triceps, zoom = 0.85f, lift = -1.2f)
}

// Bells pressed together at the chest, pushed straight out at chest height, squeezing the whole way.
private val squeezePress = sideDemo(sp(arm(40f, 210f, 200f)), sp(arm(65f, 150f, 140f)), sp(arm(85f, 90f, 90f)), acrossBell, Chest + FrontDelts)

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
        dumbbells = listOf(Dumbbell(HAND_R, 90f, 0.5f)), trail = listOf(HAND_R), glow = Core + FrontDelts, zoom = 0.85f, lift = 0.6f,
    )
}

internal val UpperAnimations: Map<String, ExerciseAnimation> = mapOf(
    "concentration-curl" to concentrationCurl, "drag-curl" to dragCurl, "zottman-curl" to zottmanCurl, "reverse-curl" to reverseCurl,
    "dumbbell-kickback" to kickback, "overhead-triceps-extension" to overhead(false), "single-arm-overhead-extension" to overhead(true),
    "rear-delt-raise" to rearDeltRaise, "reverse-fly" to reverseFly, "bent-over-row" to bentOverRow, "single-arm-row" to singleArmRow,
    "dumbbell-pullover" to pullover, "floor-press" to floorPress, "squeeze-press" to squeezePress, "woodchop" to woodchop,
)
