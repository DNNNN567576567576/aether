package com.mushka.aether.media

import com.mushka.aether.media.Bone.*
import kotlin.math.cos
import kotlin.math.sin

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
 *
 * HOW TO WRITE EACH KIND OF DEMO (check every new demo on the PC, no phone needed:
 *   gradlew.bat testDebugUnitTest --tests "*FigurePreviewTest*"  ->  app/build/figure-previews/<id>.png, 5 frames each)
 *
 * FRONT (the approved look): start from pose(...), which mirrors each _R angle onto _L with the sign flipped.
 *   -90 = the figure's right arm out to screen left; 180 = straight up. Use FRONT for side-to-side motion (lateral raise).
 *
 * SIDE (profile, facing screen right): use for anything that moves forward/back (raises to the front, curls, squats,
 *   hinges, lunges, push-ups, floor work). Start from sidePose(...) / SideStanding and set limbs with same(...) semantics:
 *   _R and _L get the SAME angle. 0 = down, 90 = forward (screen right), 180 = up, -90 = backward. _R limbs are near
 *   (bright, in front), _L limbs far (darker, behind). To move one side only, override that side's bones in a map:
 *   `down + mapOf(UPPER_ARM_L to 90f, FOREARM_L to 95f, HAND_L to 95f)` (see lateralRaise). Keep FOOT ~82 when flat.
 *   CLAVICLE_* and PELVIS_* point into the screen in SIDE: leave them at the Standing values (a shrug still works).
 *   Dumbbells: handle across the body (palms down/up) = toward the viewer: Dumbbell(HAND_R, 30f, 0.22f).
 *   Handle in the plane we see (neutral grip): Dumbbell(HAND_R, 90f, 0.6f, relative = true) turns with the hand.
 *
 * WHOLE-BODY MOTION: a pose may carry Root.X / Root.Y (pelvis offset in head units; Y + = down). The floor stays put.
 *   - planted(p) sets Root.Y so the lowest ankle/toe stands on the floor: squats sink, calf raises rise (singleLegCalfRaise).
 *     Write the leg angles, wrap the pose in planted(...), never guess Root.Y by hand when the feet are on the floor.
 *   - Torso tilt is just SPINE (and HEAD) angles: they are absolute like every bone. Bent-over row: SPINE to 120f.
 *
 * LYING / FLOOR (SIDE view): every angle stays absolute, so lie the body down by turning SPINE and HEAD:
 *   on the back, head to screen left: SPINE to -90f, HEAD to -90f (face turns up by itself); arms to the ceiling = 180,
 *   arms along the floor toward the feet = 90. Face down, head to screen right (plank, push-up): SPINE to 90f, HEAD to 90f,
 *   arms to the floor = 0, legs back toward screen left = -90 (feet: FOOT_R to 0f, toes on the floor).
 *   Feet on the floor (glute bridge): planted(...). Body resting on the floor without feet down (dead bug, plank on
 *   forearms): set Root.Y so the back/elbows touch: the floor is 3.65 below the standing pelvis, the torso is ~0.5 thick.
 *   A lying body is 7.5 heads wide: add Root.X ~ +1 (head left) or -1 (head right) so it
 *   fits the frame and sits low. The floor line and shadow stretch under it by themselves.
 *   Hip lift (bridge): SPINE -90 -> -68 with planted(...) keeps the feet down while the hips rise.
 *
 * HAND_CLOSEUP: same poses as FRONT/SIDE; the camera centres on the first dumbbell's grip at ~5x. Put the dumbbell
 *   (or Dumbbell(HAND_R, ...) even for a bare-hand drill) first; animate FOREARM/HAND angles for wrist/finger curls.
 *   Glow (e.g. Forearms) still works. Legs/floor are not drawn; only the hand region is visible.
 *
 * PROPS: WallPad(x, y) draws a wall line at x and a pad centred at (x, y), figure units, pelvis = origin. For a wall
 *   push-up in SIDE shift the body left (Root.X to -1.3f) and place the pad at the extended arm's hand:
 *   solve(p, View.SIDE).getValue(Joint.HAND_R). There is no IK: tune the bent-arm key's angles until the hands stay on
 *   the pad and the feet barely slide (check the PNG). High plank / push-up top that works: planted(sidePose(SPINE to
 *   115f, HEAD to 110f, UPPER_ARM_R to 0f, FOREARM_R to 0f, HAND_R to 90f, THIGH_R to -65f, SHIN_R to -65f, FOOT_R to 10f)).
 *   PilatesRing(HAND_R, HAND_L): a ring whose diameter is the distance between the two grips, so the squeeze shows as the
 *   hands moving together; in FRONT, bring the hands in front of the chest ~1.0 apart.
 *
 * DEPTH CHANNELS (pose keys like Root): Fore(bone) foreshortens a bone pointing at the camera (0.42 on SPINE = a torso
 *   hinged toward us (reverseFly); > 1 on HEAD = head hanging below the shoulders; < 0 on HAND = fingers opened, the bell
 *   rolls to the tips, wristCurl). Twist(HAND_R) turns a dumbbell's grip (0 -> 180 = palms up -> down).
 *
 * Every loop's first and last key must be the same pose (tests check), and each frame should be eyeballed in the PNGs.
 */

/** Sets each _R bone and its mirror-image _L twin; centre bones (spine, head) as given. */
fun sym(vararg a: Pair<Bone, Float>): Pose = a.flatMap { (b, v) -> if (b.mirror == b) listOf(b to v) else listOf(b to v, b.mirror to -v) }.toMap()

/** Standing tall, front view, arms relaxed at the sides, feet hip-width. Poses override only the bones that move. */
val Standing: Pose = sym(
    SPINE to 180f, HEAD to 180f, CLAVICLE_R to -84f, UPPER_ARM_R to -8f, FOREARM_R to -3f, HAND_R to -3f,
    PELVIS_R to -90f, THIGH_R to 2f, SHIN_R to -1f, FOOT_R to -22f,
)

fun pose(vararg a: Pair<Bone, Float>): Pose = Standing + sym(*a)

/** SIDE view: sets each _R bone and its _L twin to the SAME angle (both limbs swing in the one plane we see). */
fun same(vararg a: Pair<Bone, Float>): Pose = a.flatMap { (b, v) -> listOf(b to v, b.mirror to v) }.toMap()

/** Standing tall in profile, facing screen right: arms hanging with a soft elbow, feet flat (FOOT 82 = toes forward). */
val SideStanding: Pose = Standing + same(UPPER_ARM_R to 0f, FOREARM_R to 6f, HAND_R to 6f, THIGH_R to 0f, SHIN_R to 0f, FOOT_R to 82f)

fun sidePose(vararg a: Pair<Bone, Float>): Pose = SideStanding + same(*a)

/**
 * Sets Root.Y so the lowest ankle or toe rests on the floor where standing feet do: bend the legs and the hips sink
 * (squat), point the feet and the body rises (calf raise), lie down and the feet stay on the floor (glute bridge).
 */
fun planted(p: Pose, view: View = View.SIDE): Pose {
    fun low(q: Pose) = solve(q - Root.Y, view).let { j -> listOf(Joint.ANKLE_R, Joint.ANKLE_L, Joint.TOE_R, Joint.TOE_L).maxOf { j.getValue(it).y } }
    return p + (Root.Y to low(if (view == View.SIDE) SideStanding else Standing) - low(p))
}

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

internal fun glow2(b: Bone, along: Float, across: Float, r: Float) = listOf(Glow(b, along, across, r), Glow(b.mirror, along, across, r))
/** Front (anterior) deltoids, triceps, upper traps, biceps, and brachialis + brachioradialis (upper outer arm and forearm). */
val FrontDelts = glow2(UPPER_ARM_R, 0.25f, 0f, 0.5f)
val Triceps = glow2(UPPER_ARM_R, 0.95f, 0.12f, 0.45f)
val UpperTraps = glow2(CLAVICLE_R, 0.45f, 0f, 0.55f)
val Biceps = glow2(UPPER_ARM_R, 0.8f, 0f, 0.5f)
val ArmFlexors = glow2(UPPER_ARM_R, 1.0f, 0.12f, 0.4f) + glow2(FOREARM_R, 0.35f, 0.1f, 0.5f)

private fun bells(angle: Float, reach: Float) = listOf(Dumbbell(HAND_R, angle, reach), Dumbbell(HAND_L, -angle, reach))
private val both = listOf(HAND_R, HAND_L)

private val overheadPress = run {
    // Forearms vertical (-180 = straight up; unwrapped so the blend never sweeps through 0), elbows under wrists.
    val bottom = pose(UPPER_ARM_R to -50f, FOREARM_R to -180f, HAND_R to -180f)
    val mid = pose(UPPER_ARM_R to -105f, FOREARM_R to -178f, HAND_R to -178f)
    val top = pose(UPPER_ARM_R to -166f, FOREARM_R to -174f, HAND_R to -174f) // near lock-out, bells apart
    ExerciseAnimation(
        View.FRONT,
        listOf(
            Key(0f, bottom), Key(0.3f, bottom),
            Key(1.2f, mid, EaseIn, effort = 0.6f), Key(2.0f, top, EaseOut, effort = 1f), // ~1.7 s press
            Key(2.7f, top, effort = 1f),
            Key(4.2f, mid, EaseIn, effort = 0.4f), Key(5.6f, bottom, EaseOut), // ~2.9 s lower
        ),
        dumbbells = bells(-90f, 0.5f), trail = both, glow = FrontDelts + SideDelts + Triceps,
    )
}

private fun curl(bells: List<Dumbbell>, glow: List<Glow>) = run {
    // Side view: elbows pinned at the ribs, only the forearms swing up in front, hands to the front of the shoulders.
    val bottom = sidePose(UPPER_ARM_R to -2f, FOREARM_R to 4f, HAND_R to 4f)
    val mid = sidePose(UPPER_ARM_R to -2f, FOREARM_R to 80f, HAND_R to 80f)
    val top = sidePose(UPPER_ARM_R to 4f, FOREARM_R to 150f, HAND_R to 155f)
    ExerciseAnimation(
        View.SIDE,
        listOf(
            Key(0f, bottom), Key(0.3f, bottom),
            Key(1.0f, mid, EaseIn, effort = 0.6f), Key(1.8f, top, EaseOut, effort = 1f),
            Key(2.5f, top, effort = 1f),
            Key(3.8f, mid, EaseIn, effort = 0.4f), Key(5.2f, bottom, EaseOut),
        ),
        dumbbells = bells, trail = listOf(HAND_R), glow = glow,
    )
}
// Palms forward/up: the handle runs across the body, toward the viewer (round plates).
private val bicepsCurl = curl(listOf(Dumbbell(HAND_R, 30f, 0.22f), Dumbbell(HAND_L, 30f, 0.22f)), Biceps)
// Neutral grip: the handle lies in the plane we see, across the fist, so it turns with the hand (plates edge-on).
private val hammerCurl = curl(listOf(Dumbbell(HAND_R, 90f, 0.6f, relative = true), Dumbbell(HAND_L, 90f, 0.6f, relative = true)), ArmFlexors)

val Calves = glow2(SHIN_R, 0.5f, -0.16f, 0.45f) // SIDE view: across < 0 is behind the shin
val Forearms = glow2(FOREARM_R, 0.5f, 0f, 0.55f)

private fun hold(p: Pose, glow: List<Glow>, bells: List<Dumbbell>) = ExerciseAnimation(
    View.FRONT, listOf(Key(0f, p, effort = 0.8f), Key(4f, p, effort = 0.8f)), dumbbells = bells, glow = glow, // equal keys: breathing only
)
private val armCircles = run {
    // Arms out at shoulder height; each hand traces a circle: up/down is the shoulder elevation, and the arm shortens (Fore)
    // as it swings toward or away from the camera, so the forward and back parts of the circle show.
    fun at(i: Int): Pose {
        val f = Math.toRadians((i % 16) * 22.5)
        val ua = -90f + 18f * sin(f).toFloat()
        val k = 0.32f * cos(f).toFloat().let { it * it }
        val fore = mapOf(Fore(UPPER_ARM_R) to k, Fore(UPPER_ARM_L) to k, Fore(FOREARM_R) to k, Fore(FOREARM_L) to k, Fore(HAND_R) to k, Fore(HAND_L) to k)
        return pose(UPPER_ARM_R to ua, FOREARM_R to ua, HAND_R to ua) + fore
    }
    ExerciseAnimation(
        View.FRONT, List(17) { Key(it * 0.25f, at(it), { x -> x }, effort = 0.6f) },
        trail = both, glow = SideDelts,
    )
}

/** Exercise id -> demo. An id not listed here shows no media (ExerciseMediaView draws nothing). */
val ExerciseAnimations: Map<String, ExerciseAnimation> = mapOf(
    "lateral-raise" to lateralRaise,
    "overhead-press" to overheadPress,
    "biceps-curl" to bicepsCurl,
    "hammer-curl" to hammerCurl,
    "arm-circles" to armCircles,
) + UpperAnimations + LowerAnimations + FloorAnimations + BoxingAnimations + WarmupAnimations + CabinetAnimations
