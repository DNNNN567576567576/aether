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
    return ExerciseAnimation(View.SIDE, repKeys(::at), glow = glow, props = props)
}

private val floorToe = Offset(-3.6f, GROUND)
private val plank = run {
    val toe = Offset(-3.6f, GROUND)
    // Forearms flat on the floor, elbows under the shoulders: the shoulder is one upper arm above the floor.
    val p = leanBase(bodyAt(3.47f - 1.55f, toe, 10f), toe, 10f) + same(UPPER_ARM_R to 0f, FOREARM_R to 90f, HAND_R to 90f)
    ExerciseAnimation(View.SIDE, listOf(Key(0f, p, effort = 0.8f), Key(4f, p, effort = 0.8f)), glow = Belly + SideDelts)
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

private val reverseWristCurl = run {
    // Forearm lying on a support (the thighs), pointing left, hand hanging over its edge; the knuckles lift.
    val arm = pose(UPPER_ARM_R to -6f, FOREARM_R to -90f, HAND_R to -90f)
    val wrist = solve(arm, View.HAND_CLOSEUP).getValue(Joint.WRIST_R)
    handSwing(arm, -50f, -140f, listOf(Box(wrist.x + 0.45f, wrist.y + 0.2f, 4f, 3f)))
}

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

private fun ringSqueeze(wide: Float, narrow: Float, y: Float, glow: List<Glow>): ExerciseAnimation {
    val open = ringStand(wide, y); val tight = ringStand(narrow, y)
    return ExerciseAnimation(
        View.FRONT,
        listOf(Key(0f, open), Key(0.5f, open), Key(1.6f, tight, EaseOut, effort = 1f), Key(3.6f, tight, effort = 1f), Key(5.6f, open, EaseInOut), Key(6f, open)),
        glow = glow, props = listOf(PilatesRing(HAND_R, HAND_L)),
    )
}
private val ringChestSqueeze = ringSqueeze(1.5f, 0.9f, -1.75f, ChestFront + FrontDelts)
// --- Plan v11 additions: push-up, wrist curl, side plank, mountain climber, burpee, bench dips --------------------------------

private val standardPushUp = pushUp(floorToe, 2.75f, PushChest + FrontDelts + ArmBack.take(1))

/** Palm up: same forearm-on-the-thigh set-up as the reverse curl, but the hand curls up on the palm side (a deeper hang, a higher finish). */
private val wristCurl = run {
    val arm = pose(UPPER_ARM_R to -6f, FOREARM_R to -90f, HAND_R to -90f)
    val wrist = solve(arm, View.HAND_CLOSEUP).getValue(Joint.WRIST_R)
    handSwing(arm, -40f, -150f, listOf(Box(wrist.x + 0.45f, wrist.y + 0.2f, 4f, 3f)))
        .let { ExerciseAnimation(it.view, it.keys, dumbbells = it.dumbbells, glow = glow2(FOREARM_R, 0.5f, -0.12f, 0.55f) + HandGlow, props = it.props) }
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
        glow = Quads + Glutes + PushChest + FrontDelts,
    )
}

internal val FloorAnimations: Map<String, ExerciseAnimation> = mapOf(
    "plank" to plank, "reverse-wrist-curl" to reverseWristCurl, "neck-press-front" to neckFront, "neck-press-back" to neckBack,
    "neck-press-sides" to neckSides, "ring-chest-squeeze" to ringChestSqueeze, "push-up" to standardPushUp, "wrist-curl" to wristCurl,
)
