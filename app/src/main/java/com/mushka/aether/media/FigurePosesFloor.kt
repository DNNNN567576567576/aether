package com.mushka.aether.media

import androidx.compose.ui.geometry.Offset
import com.mushka.aether.media.Bone.*
import kotlin.math.acos
import kotlin.math.atan2

/*
 * Push-ups, plank, grip and wrist drills, neck presses and Pilates-ring demos. See the how-to at the top of FigurePoses.kt.
 * There is no IK in the engine, so this file solves the arms itself (armTo): give it where the hand must be and it returns
 * the arm angles. Bodies lean on a fixed toe (lean), so hands and feet never slide while the body lowers.
 */

private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
/** Angle of [v] in the 360 degrees starting at [from], so keys of one arm never wrap past +-180 and blend the long way round. */
private fun angleOf(v: Offset, from: Float = -180f): Float {
    val a = Math.toDegrees(atan2(v.x.toDouble(), v.y.toDouble())).toFloat()
    return a + 360f * kotlin.math.ceil((from - a) / 360f)
}

/** Two-bone arm: upper-arm and forearm angles (in the 360 degrees from [from]) that put the wrist at [w]; [elbow] scores the two solutions, lowest wins. */
private fun armIk(sh: Offset, w: Offset, from: Float, elbow: (Offset) -> Float): Pair<Float, Float> {
    val l1 = 1.55f; val l2 = 1.3f
    val v = w - sh; val dist = v.getDistance().coerceIn(0.4f, l1 + l2 - 0.001f)
    val a = Math.toDegrees(acos(((l1 * l1 + dist * dist - l2 * l2) / (2 * l1 * dist)).toDouble())).toFloat()
    val u = listOf(angleOf(v) + a, angleOf(v) - a).minBy { elbow(sh + dir(it) * l1) }
    return angleOf(Offset(dir(u).x, dir(u).y), from) to angleOf(w - (sh + dir(u) * l1), from)
}

/** Arm [side] ("R"/"L") reaching so the middle of its hand bone is at [grip] with the hand pointing [hand]. */
internal fun Pose.armTo(side: String, grip: Offset, hand: Float, view: View, from: Float = -180f, elbow: (Offset) -> Float): Pose {
    val (u, f) = armIk(solve(this, view).getValue(Joint.valueOf("SHOULDER_$side")), grip - dir(hand) * 0.15f, from, elbow)
    return this + mapOf(Bone.valueOf("UPPER_ARM_$side") to u, Bone.valueOf("FOREARM_$side") to f, Bone.valueOf("HAND_$side") to hand)
}
/** SIDE view: both arms share one shoulder spot, so both reach the same point. */
internal fun Pose.armsTo(grip: Offset, hand: Float, from: Float = -180f, elbow: (Offset) -> Float) = armTo("R", grip, hand, View.SIDE, from, elbow).armTo("L", grip, hand, View.SIDE, from, elbow)

// --- Leaning bodies (push-ups, plank, wall push-up): one straight line pivoting on a fixed toe ----------------------------

private const val GROUND = 3.347f // toe height (pelvis = 0) of a foot standing on the floor, see planted()

/** Spine at [s], legs the straight continuation of it, the toe at [toe] (so Root follows). */
private fun leanBase(s: Float, toe: Offset, foot: Float): Pose {
    val b = sidePose(SPINE to s, HEAD to s - 5f, THIGH_R to s - 180f, SHIN_R to s - 180f, FOOT_R to foot)
    val r = toe - solve(b, View.SIDE).getValue(Joint.TOE_R)
    return b + (Root.X to r.x) + (Root.Y to r.y)
}
private fun shoulderOf(p: Pose) = solve(p, View.SIDE).getValue(Joint.SHOULDER_R)

/** The body angle at which the shoulder is [y] high (it falls as the body flattens: bisection). */
private fun bodyAt(y: Float, toe: Offset, foot: Float): Float {
    var lo = 60f; var hi = 170f
    repeat(30) { val m = (lo + hi) / 2; if (shoulderOf(leanBase(m, toe, foot)).y > y) lo = m else hi = m }
    return (lo + hi) / 2
}

/** One slow rep through [at] (0 = start, 1 = lowest): down [down] s, brief hold, up [up] s, rest; first and last key identical. */
private fun repKeys(at: (Float) -> Pose, down: Float = 2.2f, up: Float = 1.5f): List<Key> {
    val n = 8; val t2 = 0.4f + down + 0.4f
    return buildList {
        add(Key(0f, at(0f), effort = 0.25f)); add(Key(0.4f, at(0f), effort = 0.25f))
        for (i in 1..n) add(Key(0.4f + down * i / n, at(EaseInOut(i / n.toFloat())), { it }, effort = 0.3f + 0.7f * i / n))
        add(Key(t2, at(1f), effort = 1f))
        for (i in 1..n) add(Key(t2 + up * i / n, at(EaseInOut(1f - i / n.toFloat())), { it }, effort = 1f - 0.75f * i / n))
        add(Key(t2 + up + 0.4f, at(0f), effort = 0.25f))
    }
}

private val PushChest = listOf(Glow(SPINE, 1.9f, 0.3f, 0.75f)) // SIDE: across > 0 = the chest
private val ArmBack = glow2(UPPER_ARM_R, 0.8f, -0.1f, 0.6f) // triceps in profile
private val Belly = listOf(Glow(SPINE, 1.0f, -0.25f, 0.8f))
private val HandGlow = glow2(HAND_R, 0.15f, 0f, 0.4f)

/** Hands flat on the floor under the shoulders at the top, toes on the floor (or a box), elbows going up and back. */
private fun pushUp(
    toe: Offset, bottomShoulderY: Float, glow: List<Glow>, props: List<Prop> = emptyList(), handX: Float = 0.15f, elbow: (Offset) -> Float = { it.y },
): ExerciseAnimation {
    val gy = 3.5f // hand centre when flat on the floor
    val top = bodyAt(gy - 2.83f, toe, 10f)
    val grip = Offset(shoulderOf(leanBase(top, toe, 10f)).x + handX, gy) // handX: hands ahead of (+) or behind (-) the shoulders
    val bottom = bodyAt(bottomShoulderY, toe, 10f)
    fun at(f: Float) = leanBase(lerp(top, bottom, f), toe, 10f).armsTo(grip, 90f, elbow = elbow)
    return ExerciseAnimation(View.SIDE, repKeys(::at), glow = glow, props = props, zoom = 0.78f, lift = 0.35f)
}

private val floorToe = Offset(-3.6f, GROUND)
// Wide: hands well ahead of the shoulders. Diamond: hands together under the sternum, elbows tucked back along the ribs.
private val widePushUp = pushUp(floorToe, 2.8f, PushChest + FrontDelts + ArmBack.take(1), handX = 0.4f) { it.x - it.y }
private val diamondPushUp = pushUp(floorToe, 2.65f, ArmBack + ArmBack + PushChest.map { Glow(it.bone, it.along, it.across, 0.5f) }, handX = -0.35f) { it.x }

private val feetElevatedPushUp = run {
    val h = 1.8f; val toe = Offset(-3.6f, GROUND - h)
    // The box sits under the feet and ends just past the toes: the legs (which dip below the toes at the bottom) clear it.
    pushUp(toe, 2.8f, PushChest + FrontDelts + ArmBack.take(1), listOf(Box(toe.x + 0.4f - 1.3f, toe.y + 0.12f, 1.3f, 3.65f - toe.y - 0.12f)))
}

private val plank = run {
    val toe = Offset(-3.6f, GROUND)
    // Forearms flat on the floor, elbows under the shoulders: the shoulder is one upper arm above the floor.
    val p = leanBase(bodyAt(3.47f - 1.55f, toe, 10f), toe, 10f) + same(UPPER_ARM_R to 0f, FOREARM_R to 90f, HAND_R to 90f)
    ExerciseAnimation(View.SIDE, listOf(Key(0f, p, effort = 0.8f), Key(4f, p, effort = 0.8f)), glow = Belly + SideDelts, zoom = 0.78f, lift = 0.35f)
}

private val fingertipWallPushUp = run {
    val toe = Offset(-2.7f, GROUND); val tilt = 125f // fingers up and toward the wall, palm well off it
    val top = 163f; val bottom = 146f
    val wrist = shoulderOf(leanBase(top, toe, 82f)) + Offset(2.8f, 0.1f)
    val grip = wrist + dir(tilt) * 0.15f; val tip = wrist + dir(tilt) * 0.3f
    fun at(f: Float) = leanBase(lerp(top, bottom, f), toe, 82f).armsTo(grip, tilt, -90f) { -it.y }
    ExerciseAnimation(
        View.SIDE, repKeys(::at, 1.6f, 1.4f), glow = PushChest + Forearms + HandGlow, props = listOf(WallPad(tip.x + 0.28f, tip.y)),
        zoom = 0.9f, lift = 0.17f,
    )
}

/** Pike: legs straight on fixed toes, hips high; the torso folds toward the hands (hips shift forward) and the head drops between them. */
private val pikePushUp = run {
    val toe = Offset(-3.4f, GROUND); val gy = 3.5f
    fun base(s: Float, leg: Float): Pose {
        val b = sidePose(SPINE to s, HEAD to s, THIGH_R to leg, SHIN_R to leg, FOOT_R to 10f)
        val r = toe - solve(b, View.SIDE).getValue(Joint.TOE_R)
        return b + (Root.X to r.x) + (Root.Y to r.y)
    }
    val sh = shoulderOf(base(55f, -25f))
    val grip = Offset(sh.x + kotlin.math.sqrt(2.8f * 2.8f - (gy - sh.y) * (gy - sh.y)), gy) // arms nearly straight at the top
    val hip = solve(base(55f, -13f), View.SIDE).getValue(Joint.PELVIS)
    val bottomS = Math.toDegrees(atan2((grip.x - hip.x).toDouble(), (grip.y - hip.y).toDouble())).toFloat() // torso pointing at the hands
    fun at(f: Float) = base(lerp(55f, bottomS, f), lerp(-25f, -13f, f)).armsTo(grip, 90f) { it.x }
    ExerciseAnimation(View.SIDE, repKeys(::at), glow = FrontDelts + SideDelts + ArmBack.take(1), zoom = 0.78f, lift = 0.35f)
}

/** On the back, low back pressed down: shoulders and straight legs lifted, arms overhead by the ears. */
private val hollowHold = run {
    fun p(spine: Float, arm: Float, leg: Float) = sidePose(
        SPINE to spine, HEAD to spine - 2f, UPPER_ARM_R to arm, FOREARM_R to arm, HAND_R to arm,
        THIGH_R to leg, SHIN_R to leg, FOOT_R to leg + 82f,
    ) + mapOf(Root.X to 1.2f, Root.Y to 3.15f)
    val flat = p(-90f, -90f, 90f); val hollow = p(-100f, -108f, 106f)
    ExerciseAnimation(
        View.SIDE,
        listOf(Key(0f, flat), Key(0.4f, flat), Key(1.4f, hollow, EaseOut, effort = 1f), Key(4.4f, hollow, effort = 1f), Key(5.6f, flat, EaseInOut), Key(6f, flat)),
        glow = Belly, zoom = 0.72f, lift = -1.0f,
    )
}

// --- Grip and wrist drills, close-up on the hand ----------------------------------------------------------------------------

/** Arm hanging out to the side of the body so the camera sees only forearm, hand and bell. */
private val hanging = pose(UPPER_ARM_R to -35f, FOREARM_R to -3f, HAND_R to -3f)
private val bellInFist = listOf(Dumbbell(HAND_R, 90f, 0.6f, relative = true))

/** Hand swings between [a] and [b] (degrees), forearm still: rest, slow curl, squeeze, slow lower. */
private fun handSwing(base: Pose, a: Float, b: Float, props: List<Prop> = emptyList(), bells: List<Dumbbell> = bellInFist) = ExerciseAnimation(
    View.HAND_CLOSEUP,
    listOf(
        Key(0f, base + (HAND_R to a)), Key(0.4f, base + (HAND_R to a)),
        Key(1.6f, base + (HAND_R to b), EaseOut, effort = 1f), Key(2.2f, base + (HAND_R to b), effort = 1f),
        Key(3.8f, base + (HAND_R to a), EaseInOut), Key(4.2f, base + (HAND_R to a)),
    ),
    dumbbells = bells, glow = Forearms + HandGlow, props = props,
)

/** Hand opened: fingers out straight, so the bell (gripped half a fist short of the hand's end) sits at the fingertips. */
private fun open(p: Pose, k: Float = 1f): Pose = p + mapOf(Fore(HAND_R) to -0.9f * k, Fore(HAND_L) to -0.9f * k)

private val behindBackWristCurl = run {
    // Whole body in profile: arms straight down behind the hips, bells behind the glutes, palms facing back. The fingers open
    // so the bells roll to the fingertips, close again, then the wrists curl the bells up and back.
    fun p(hand: Float) = sidePose(UPPER_ARM_R to -14f, FOREARM_R to -14f, HAND_R to hand)
    val rest = p(-12f); val curled = p(-95f)
    ExerciseAnimation(
        View.SIDE,
        listOf(
            Key(0f, rest), Key(0.4f, rest),
            Key(1.4f, open(p(-6f)), EaseInOut, effort = 0.3f), Key(2.2f, rest, EaseInOut, effort = 0.7f),
            Key(3.0f, curled, EaseOut, effort = 1f), Key(3.6f, curled, effort = 1f),
            Key(5.2f, rest, EaseInOut), Key(5.6f, rest),
        ),
        dumbbells = listOf(Dumbbell(HAND_R, 30f, 0.22f), Dumbbell(HAND_L, 30f, 0.22f)), trail = listOf(HAND_R), glow = Forearms + HandGlow,
        zoom = 1.55f, lift = 1.6f, // head to mid-thigh
    )
}

private val fingerCurl = run {
    // Arm and wrist still, palm forward: the fingers open and the bell rolls down to the fingertips, then curl it back into the palm.
    val shut = hanging; val opened = open(hanging)
    ExerciseAnimation(
        View.HAND_CLOSEUP,
        listOf(
            Key(0f, shut), Key(0.4f, shut),
            Key(1.8f, opened, EaseInOut, effort = 0.4f), Key(2.2f, opened, effort = 0.4f),
            Key(3.2f, shut, EaseInOut, effort = 1f), Key(3.8f, shut, effort = 1f), Key(4.2f, shut),
        ),
        dumbbells = bellInFist, glow = Forearms + HandGlow,
    )
}

private val reverseWristCurl = run {
    // Forearm lying on a support (the thighs), pointing left, hand hanging over its edge; the knuckles lift.
    val arm = pose(UPPER_ARM_R to -6f, FOREARM_R to -90f, HAND_R to -90f)
    val wrist = solve(arm, View.HAND_CLOSEUP).getValue(Joint.WRIST_R)
    handSwing(arm, -50f, -140f, listOf(Box(wrist.x + 0.45f, wrist.y + 0.2f, 4f, 3f)))
}

private val pinchHold = ExerciseAnimation(
    View.HAND_CLOSEUP, listOf(Key(0f, hanging, effort = 0.8f), Key(4f, hanging, effort = 0.8f)),
    dumbbells = listOf(Dumbbell(HAND_R, 0f, 0.62f, hold = -1f)), glow = Forearms + HandGlow, // hangs below the fist, its top plate pinched
)

// --- Neck presses: the hand holds the head still against it -----------------------------------------------------------------

private val Neck = listOf(Glow(HEAD, 0.1f, 0f, 0.5f), Glow(HEAD, 0.3f, 0f, 0.45f))

private fun neckHold(view: View, p: Pose) = ExerciseAnimation(
    view, listOf(Key(0f, p), Key(3f, p, EaseIn, effort = 0.6f), Key(5f, p, effort = 0.6f), Key(8f, p, EaseOut)), glow = Neck,
)
private fun headOf(p: Pose, view: View) = solve(p, view).getValue(Joint.HEAD)

private val neckFront = SideStanding.let { neckHold(View.SIDE, it.armTo("R", headOf(it, View.SIDE) + Offset(0.45f, -0.3f), 178f, View.SIDE) { y -> -y.y }) }
private val neckBack = SideStanding.let { neckHold(View.SIDE, it.armTo("R", headOf(it, View.SIDE) + Offset(-0.6f, -0.05f), 182f, View.SIDE) { e -> e.x }) }
private val neckSides = Standing.let { neckHold(View.FRONT, it.armTo("R", headOf(it, View.FRONT) + Offset(-0.5f, -0.1f), 180f, View.FRONT) { e -> e.x }) }

// --- Pilates ring ---------------------------------------------------------------------------------------------------------

private val ChestFront = listOf(Glow(SPINE, 1.85f, 0f, 0.8f))

/** Palms on the sides of the ring, fingers up, the ring as wide as the hands are apart; elbows out. */
private fun ringStand(gap: Float, y: Float): Pose =
    Standing.armTo("R", Offset(-gap / 2, y), 180f, View.FRONT) { it.x }.armTo("L", Offset(gap / 2, y), -180f, View.FRONT) { -it.x }

private fun ringSqueeze(wide: Float, narrow: Float, y: Float, glow: List<Glow>, zoom: Float = 1f, lift: Float = 0.17f): ExerciseAnimation {
    val open = ringStand(wide, y); val tight = ringStand(narrow, y)
    return ExerciseAnimation(
        View.FRONT,
        listOf(Key(0f, open), Key(0.5f, open), Key(1.6f, tight, EaseOut, effort = 1f), Key(3.6f, tight, effort = 1f), Key(5.6f, open, EaseInOut), Key(6f, open)),
        glow = glow, props = listOf(PilatesRing(HAND_R, HAND_L)), zoom = zoom, lift = lift,
    )
}
private val ringChestSqueeze = ringSqueeze(1.5f, 0.9f, -1.75f, ChestFront + FrontDelts)
private val ringOverheadSqueeze = ringSqueeze(1.3f, 0.8f, -5.3f, ChestFront + FrontDelts + SideDelts + Triceps, zoom = 0.8f, lift = 0.9f)

/** On the back, ring held over the chest (near hand on its top, far hand on its bottom, so it shows face-on); the shoulders curl up. */
private val ringCrunch = run {
    fun at(t: Float): Pose {
        val body = planted(sidePose(SPINE to lerp(-90f, -108f, t), HEAD to lerp(-90f, -125f, t), THIGH_R to 125f, SHIN_R to 10f, FOOT_R to 90f)) + (Root.X to 1.2f)
        // Both arms reach up and a little toward the knees, fanned so the hands press the ring's two sides (it shows face-on).
        val sh = shoulderOf(body); val c = 155f + 12f * t
        return body.armTo("R", sh + dir(c - 9f) * 2.9f, c - 9f, View.SIDE, 90f) { it.x }.armTo("L", sh + dir(c + 9f) * 2.9f, c + 9f, View.SIDE, 90f) { it.x }
    }
    ExerciseAnimation(
        View.SIDE,
        listOf(
            Key(0f, at(0f)), Key(0.4f, at(0f)),
            Key(1.0f, at(0.5f), EaseIn, effort = 0.6f), Key(1.7f, at(1f), EaseOut, effort = 1f),
            Key(2.3f, at(1f), effort = 1f),
            Key(3.3f, at(0.5f), EaseIn, effort = 0.4f), Key(4.2f, at(0f), EaseOut), Key(4.6f, at(0f)),
        ),
        glow = Belly, props = listOf(PilatesRing(HAND_R, HAND_L)), zoom = 0.85f, lift = -1.2f,
    )
}

// --- Plan v11 additions: push-up, wrist curl, side plank, mountain climber, burpee, bench dips --------------------------------

private val standardPushUp = pushUp(floorToe, 2.75f, PushChest + FrontDelts + ArmBack.take(1))

/** Palm up: same forearm-on-the-thigh set-up as the reverse curl, but the hand curls up on the palm side (a deeper hang, a higher finish). */
private val wristCurl = run {
    val arm = pose(UPPER_ARM_R to -6f, FOREARM_R to -90f, HAND_R to -90f)
    val wrist = solve(arm, View.HAND_CLOSEUP).getValue(Joint.WRIST_R)
    handSwing(arm, -40f, -150f, listOf(Box(wrist.x + 0.45f, wrist.y + 0.2f, 4f, 3f)))
        .let { ExerciseAnimation(it.view, it.keys, dumbbells = it.dumbbells, glow = glow2(FOREARM_R, 0.5f, -0.12f, 0.55f) + HandGlow, props = it.props) }
}

/** Front view, resting on the right forearm (elbow under the shoulder), body one straight diagonal, left arm to the ceiling. */
private val sidePlank = run {
    fun at(a: Float) = planted(
        Standing + mapOf(
            SPINE to 180f + a, HEAD to 180f + a, THIGH_R to a, THIGH_L to a, SHIN_R to a, SHIN_L to a, FOOT_R to a + 12f, FOOT_L to a + 12f,
            UPPER_ARM_R to 0f, FOREARM_R to 0f, HAND_R to 0f, Fore(FOREARM_R) to 0.8f, Fore(HAND_R) to 0.8f,
            UPPER_ARM_L to 180f, FOREARM_L to 180f, HAND_L to 180f,
        ),
        View.FRONT,
    )
    var lo = 30f; var hi = 85f
    repeat(30) {
        val m = (lo + hi) / 2; val j = solve(at(m), View.FRONT)
        if (j.getValue(Joint.ELBOW_R).y > 3.45f) hi = m else lo = m
    }
    val p = at((lo + hi) / 2) + (Root.X to 1.1f)
    ExerciseAnimation(View.FRONT, listOf(Key(0f, p, effort = 0.8f), Key(4f, p, effort = 0.8f)), glow = ObliqueL + glow2(THIGH_R, 0.15f, 0.3f, 0.6f), zoom = 0.8f, lift = -0.3f)
}

/** High plank on straight arms; each knee drives toward the chest in turn. */
private val mountainClimber = run {
    fun at(r: Float, l: Float) = planted(
        sidePose(
            SPINE to 115f, HEAD to 110f, UPPER_ARM_R to 0f, FOREARM_R to 0f, HAND_R to 90f,
            THIGH_R to -65f, SHIN_R to -65f, FOOT_R to 10f,
        ) + mapOf(
            THIGH_R to lerp(-65f, 75f, r), SHIN_R to lerp(-65f, -5f, r), FOOT_R to lerp(10f, 40f, r),
            THIGH_L to lerp(-65f, 75f, l), SHIN_L to lerp(-65f, -5f, l), FOOT_L to lerp(10f, 40f, l),
        ),
    ) + (Root.X to -1.2f)
    val base = at(0f, 0f); val a = at(1f, 0f); val b = at(0f, 1f)
    ExerciseAnimation(
        View.SIDE,
        listOf(
            Key(0f, base, effort = 0.7f), Key(0.35f, a, effort = 0.9f), Key(0.7f, b, effort = 0.9f), Key(1.05f, a, effort = 0.9f),
            Key(1.4f, b, effort = 0.9f), Key(1.75f, base, effort = 0.7f),
        ),
        glow = Belly + FrontDelts + glow2(THIGH_R, 0.3f, 0.2f, 0.5f), zoom = 0.78f, lift = 0.35f,
    )
}

/** Stand, squat and put the hands down, jump the feet back to a plank, jump them in, then jump up with the arms overhead. */
private val burpee = run {
    val gy = 3.5f
    val stand = planted(SideStanding)
    fun squatBase(s: Float) = planted(sidePose(SPINE to s, HEAD to s - 5f, THIGH_R to 118f, SHIN_R to -28f, FOOT_R to 82f))
    val sq0 = squatBase(125f)
    val grip = Offset(shoulderOf(sq0).x + 0.35f, gy)
    val squat = sq0.armsTo(grip, 90f) { it.x }
    val plank0 = planted(
        sidePose(SPINE to 115f, HEAD to 110f, UPPER_ARM_R to 0f, FOREARM_R to 0f, HAND_R to 90f, THIGH_R to -65f, SHIN_R to -65f, FOOT_R to 10f),
    )
    val hand = solve(plank0, View.SIDE).getValue(Joint.HAND_R)
    val plank = plank0 + (Root.X to grip.x - hand.x + 0.15f)
    val air = planted(sidePose(UPPER_ARM_R to 175f, FOREARM_R to 178f, HAND_R to 178f, THIGH_R to 6f, SHIN_R to -12f, FOOT_R to 40f)) + (Root.Y to -0.6f)
    val land = planted(sidePose(SPINE to 170f, HEAD to 172f, THIGH_R to 40f, SHIN_R to -18f, FOOT_R to 82f, UPPER_ARM_R to 60f, FOREARM_R to 70f, HAND_R to 70f))
    ExerciseAnimation(
        View.SIDE,
        listOf(
            Key(0f, stand), Key(0.2f, stand),
            Key(0.9f, squat, EaseInOut, effort = 0.5f), Key(1.1f, squat, effort = 0.5f), Key(1.6f, plank, EaseOut, effort = 0.8f), Key(2.3f, plank, effort = 0.8f),
            Key(2.8f, squat, EaseOut, effort = 0.8f), Key(3.1f, squat, effort = 0.8f), Key(3.7f, air, EaseOut, effort = 1f), Key(4.2f, air, effort = 1f),
            Key(4.55f, land, EaseIn, effort = 0.6f), Key(4.85f, stand, EaseInOut), Key(5.0f, stand),
        ),
        glow = Quads + Glutes + PushChest + FrontDelts, zoom = 0.7f, lift = 0.55f,
    )
}

/** Hands on the edge of a knee-high box behind the hips, legs straight out front, heels on the floor; the elbows bend back as the body sinks. */
private val benchDips = run {
    val boxTop = 3.65f - 1.6f; val boxEdge = -0.6f
    val grip = Offset(boxEdge - 0.1f, boxTop - 0.15f)
    fun at(t: Float): Pose {
        val leg = lerp(54f, 65f, t)
        val b = planted(sidePose(SPINE to 176f, HEAD to 178f, THIGH_R to leg, SHIN_R to leg, FOOT_R to 82f))
        return b.armsTo(grip, 90f) { it.x }
    }
    ExerciseAnimation(
        View.SIDE, repKeys(::at), glow = ArmBack + PushChest.take(1).map { Glow(it.bone, it.along, it.across, 0.5f) },
        props = listOf(Box(boxEdge - 2.4f, boxTop, 2.4f, 3.65f - boxTop)), zoom = 0.8f, lift = 0.3f,
    )
}

internal val FloorAnimations: Map<String, ExerciseAnimation> = mapOf(
    "plank" to plank, "close-grip-push-up" to diamondPushUp, "wide-push-up" to widePushUp, "diamond-push-up" to diamondPushUp, "feet-elevated-push-up" to feetElevatedPushUp,
    "fingertip-wall-push-up" to fingertipWallPushUp, "behind-back-wrist-curl" to behindBackWristCurl, "reverse-wrist-curl" to reverseWristCurl,
    "finger-curl" to fingerCurl, "dumbbell-pinch-hold" to pinchHold, "neck-press-front" to neckFront, "neck-press-back" to neckBack,
    "neck-press-sides" to neckSides, "ring-chest-squeeze" to ringChestSqueeze, "ring-crunch" to ringCrunch,
    "ring-overhead-squeeze" to ringOverheadSqueeze, "pike-push-up" to pikePushUp, "hollow-hold" to hollowHold,
    "push-up" to standardPushUp, "wrist-curl" to wristCurl, "side-plank" to sidePlank, "mountain-climber" to mountainClimber,
    "burpee" to burpee, "bench-dips" to benchDips,
)
