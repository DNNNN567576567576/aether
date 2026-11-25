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
 *   `down + mapOf(UPPER_ARM_L to 90f, FOREARM_L to 95f, HAND_L to 95f)` (see frontRaise). Keep FOOT ~82 when flat.
 *   CLAVICLE_* and PELVIS_* point into the screen in SIDE: leave them at the Standing values (a shrug still works).
 *   Dumbbells: handle across the body (palms down/up) = toward the viewer: Dumbbell(HAND_R, 30f, 0.22f).
 *   Handle in the plane we see (neutral grip): Dumbbell(HAND_R, 90f, 0.6f, relative = true) turns with the hand.
 *
 * WHOLE-BODY MOTION: a pose may carry Root.X / Root.Y (pelvis offset in head units; Y + = down). The floor stays put.
 *   - planted(p) sets Root.Y so the lowest ankle/toe stands on the floor: squats sink, calf raises rise (calfRaise).
 *     Write the leg angles, wrap the pose in planted(...), never guess Root.Y by hand when the feet are on the floor.
 *   - Torso tilt is just SPINE (and HEAD) angles: they are absolute like every bone. Bent-over row: SPINE to 120f.
 *
 * LYING / FLOOR (SIDE view): every angle stays absolute, so lie the body down by turning SPINE and HEAD:
 *   on the back, head to screen left: SPINE to -90f, HEAD to -90f (face turns up by itself); arms to the ceiling = 180,
 *   arms along the floor toward the feet = 90. Face down, head to screen right (plank, push-up): SPINE to 90f, HEAD to 90f,
 *   arms to the floor = 0, legs back toward screen left = -90 (feet: FOOT_R to 0f, toes on the floor).
 *   Feet on the floor (glute bridge): planted(...). Body resting on the floor without feet down (dead bug, plank on
 *   forearms): set Root.Y so the back/elbows touch: the floor is 3.65 below the standing pelvis, the torso is ~0.5 thick.
 *   A lying body is 7.5 heads wide: add Root.X ~ +1 (head left) or -1 (head right) and zoom = 0.85f, lift = -1.2f so it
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
 *   hinged toward us, see backSweep; > 1 on HEAD = head hanging below the shoulders; < 0 on HAND = fingers opened, the bell
 *   rolls to the tips, see fingerCurl). Twist(HAND_R) turns a dumbbell's grip (0 -> 180 = palms up -> down, see zottmanCurl).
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
        dumbbells = bells(-90f, 0.5f), trail = both, glow = FrontDelts + SideDelts + Triceps, zoom = 0.8f, lift = 0.9f,
    )
}

private val arnoldPress = run {
    // Start: elbows in front (arms close to the body), forearms up and slightly in, palms to me (handle across).
    val bottom = pose(UPPER_ARM_R to -10f, FOREARM_R to -200f, HAND_R to -200f)
    // Mid: elbows swept out wide, palms facing each other (handle toward the viewer).
    val mid = pose(UPPER_ARM_R to -75f, FOREARM_R to -182f, HAND_R to -182f)
    val top = pose(UPPER_ARM_R to -166f, FOREARM_R to -174f, HAND_R to -174f)
    ExerciseAnimation(
        View.FRONT,
        listOf(
            Key(0f, bottom), Key(0.4f, bottom),
            Key(1.3f, mid, EaseIn, effort = 0.6f), Key(2.2f, top, EaseOut, effort = 1f),
            Key(2.8f, top, effort = 1f),
            Key(4.3f, mid, EaseIn, effort = 0.4f), Key(5.8f, bottom, EaseOut),
        ),
        // Static handle (the engine cannot animate the grip); the elbow sweep carries the rotation cue.
        dumbbells = listOf(
            Dumbbell(HAND_R, -90f, 0.5f), Dumbbell(HAND_L, 90f, 0.5f),
        ),
        trail = both, glow = FrontDelts + SideDelts, zoom = 0.8f, lift = 0.9f,
    )
}

private val frontRaise = run {
    // Side view, alternating arms: near (right) arm first, then the far one. Straight arms, soft elbow, up to shoulder height.
    val down = sidePose(UPPER_ARM_R to 0f, FOREARM_R to 4f, HAND_R to 4f)
    fun arm(side: String, ua: Float, fa: Float) = down + mapOf(Bone.valueOf("UPPER_ARM_$side") to ua, Bone.valueOf("FOREARM_$side") to fa, Bone.valueOf("HAND_$side") to fa)
    val midR = arm("R", 45f, 52f); val up = arm("R", 90f, 96f)
    val midL = arm("L", 45f, 52f); val upL = arm("L", 90f, 96f)
    ExerciseAnimation(
        View.SIDE,
        listOf(
            Key(0f, down), Key(0.3f, down),
            Key(1.2f, midR, EaseIn, effort = 0.5f), Key(2.0f, up, EaseOut, effort = 1f),
            Key(2.6f, up, effort = 1f),
            Key(3.9f, midR, EaseIn, effort = 0.35f), Key(5.0f, down, EaseOut),
            Key(5.2f, down),
            Key(6.1f, midL, EaseIn, effort = 0.5f), Key(6.9f, upL, EaseOut, effort = 1f),
            Key(7.5f, upL, effort = 1f),
            Key(8.8f, midL, EaseIn, effort = 0.35f), Key(9.9f, down, EaseOut),
            Key(10.1f, down),
        ),
        // Palms down: the handle runs across the body, i.e. toward the viewer, so the plates show nearly round.
        dumbbells = listOf(Dumbbell(HAND_R, 30f, 0.22f), Dumbbell(HAND_L, 30f, 0.22f)), trail = both, glow = FrontDelts,
    )
}

private val shrugs = run {
    // Arms stay straight and hang from the shoulders; only the clavicles lift (-84 -> -112 is toward the ears).
    val down = pose(UPPER_ARM_R to -8f, FOREARM_R to -3f, HAND_R to -3f)
    val up = pose(CLAVICLE_R to -112f, UPPER_ARM_R to -8f, FOREARM_R to -3f, HAND_R to -3f)
    ExerciseAnimation(
        View.FRONT,
        listOf(
            Key(0f, down), Key(0.5f, down),
            Key(2.0f, up, EaseOut, effort = 1f), // ~1.5 s up
            Key(3.0f, up, effort = 1f), // 1 s squeeze
            Key(5.5f, down, EaseInOut), // ~2.5 s down
        ),
        dumbbells = bells(-18f, 0.36f), trail = both, glow = UpperTraps,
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
val ObliqueL = listOf(Glow(SPINE, 1.0f, 0.55f, 0.6f))

private val sideBend = run {
    // Lean right (the figure's right = screen left): +15 on spine, head and clavicles; the right arm hangs, the left hand rests on the hip.
    fun lean(a: Float) = pose(SPINE to 180f + a, HEAD to 180f + a, CLAVICLE_R to -84f + a, UPPER_ARM_R to -4f, FOREARM_R to -2f, HAND_R to -2f) +
        mapOf(CLAVICLE_L to 84f + a, UPPER_ARM_L to 40f, FOREARM_L to -50f, HAND_L to -50f)
    val up = lean(0f); val bent = lean(20f); val past = lean(-4f)
    ExerciseAnimation(
        View.FRONT,
        listOf(
            Key(0f, up), Key(0.3f, up),
            Key(2.3f, bent, EaseInOut, effort = 1f), Key(2.8f, bent, effort = 1f), // 2 s down the thigh, brief pause
            Key(4.8f, past, EaseInOut, effort = 0.5f), Key(5.8f, up, EaseOut), // back up, slightly past centre
        ),
        dumbbells = listOf(Dumbbell(HAND_R, -8f, 0.36f)), trail = listOf(HAND_R), glow = ObliqueL,
    )
}

private val wideUprightRow = run {
    val bottom = pose(UPPER_ARM_R to -10f, FOREARM_R to -4f, HAND_R to -4f)
    val mid = pose(UPPER_ARM_R to -50f, FOREARM_R to 15f, HAND_R to 15f)
    val top = pose(UPPER_ARM_R to -82f, FOREARM_R to 40f, HAND_R to 40f) // elbows lead to shoulder height, hands at lower chest
    ExerciseAnimation(
        View.FRONT,
        listOf(
            Key(0f, bottom), Key(0.3f, bottom),
            Key(1.2f, mid, EaseIn, effort = 0.6f), Key(2.0f, top, EaseOut, effort = 1f),
            Key(2.6f, top, effort = 1f),
            Key(4.0f, mid, EaseIn, effort = 0.4f), Key(5.4f, bottom, EaseOut),
        ),
        dumbbells = bells(-90f, 0.5f), trail = both, glow = SideDelts + UpperTraps,
    )
}

private val calfRaise = run {
    // Side view: the feet point (toes stay on the floor) and planted() lifts the whole body by the heel rise.
    val down = planted(SideStanding)
    val up = planted(sidePose(FOOT_R to 18f))
    ExerciseAnimation(
        View.SIDE,
        listOf(
            Key(0f, down), Key(0.3f, down),
            Key(1.5f, up, EaseOut, effort = 1f), Key(2.5f, up, effort = 1f), // 1 s hold
            Key(5.5f, down, EaseInOut), // slow 3 s lower
        ),
        dumbbells = listOf(Dumbbell(HAND_R, 90f, 0.6f, relative = true), Dumbbell(HAND_L, 90f, 0.6f, relative = true)), glow = Calves,
    )
}

private fun hold(p: Pose, glow: List<Glow>, bells: List<Dumbbell>) = ExerciseAnimation(
    View.FRONT, listOf(Key(0f, p, effort = 0.8f), Key(4f, p, effort = 0.8f)), dumbbells = bells, glow = glow, // equal keys: breathing only
)
private val farmersHold = hold(pose(UPPER_ARM_R to -8f, FOREARM_R to -3f, HAND_R to -3f, CLAVICLE_R to -86f), Forearms + UpperTraps, bells(-18f, 0.36f))
private val farmersWalk = run {
    // Side view, walking in place: legs swing in turn (planted() puts the lowest foot on the floor, which makes the bob),
    // arms hang straight with a tiny counter-swing, the bells hang with the handle in the plane we see.
    fun leg(s: String, th: Float, sh: Float, ft: Float) = mapOf(Bone.valueOf("THIGH_$s") to th, Bone.valueOf("SHIN_$s") to sh, Bone.valueOf("FOOT_$s") to ft)
    fun arms(sw: Float) = mapOf(UPPER_ARM_R to -sw, FOREARM_R to -sw, HAND_R to -sw, UPPER_ARM_L to sw, FOREARM_L to sw, HAND_L to sw)
    fun contact(front: String, back: String, sw: Float) = planted(sidePose(SPINE to 180f, HEAD to 180f) + leg(front, 24f, 20f, 95f) + leg(back, -22f, -30f, 30f) + arms(sw))
    fun pass(swing: String, stance: String) = planted(sidePose(SPINE to 180f, HEAD to 180f) + leg(stance, 0f, 0f, 82f) + leg(swing, 22f, -35f, 60f) + arms(0f))
    val a = contact("R", "L", 7f); val b = pass("L", "R"); val c = contact("L", "R", -7f); val d = pass("R", "L")
    val lin = { x: Float -> 0.6f * x + 0.4f * EaseInOut(x) } // near-linear (a steady stride) but flat enough at the loop seam
    ExerciseAnimation(
        View.SIDE,
        listOf(Key(0f, a, lin, effort = 0.8f), Key(0.4f, b, lin, effort = 0.8f), Key(0.8f, c, lin, effort = 0.8f), Key(1.2f, d, lin, effort = 0.8f), Key(1.6f, a, lin, effort = 0.8f)),
        dumbbells = listOf(Dumbbell(HAND_R, 90f, 0.6f, relative = true), Dumbbell(HAND_L, 90f, 0.6f, relative = true)), glow = Forearms + UpperTraps,
    )
}
private val suitcaseCarry = hold(pose(UPPER_ARM_R to -8f, FOREARM_R to -3f, HAND_R to -3f), Forearms.take(1) + ObliqueL, listOf(Dumbbell(HAND_R, -18f, 0.36f)))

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
        trail = both, glow = SideDelts, zoom = 0.85f,
    )
}

/** Exercise id -> demo. Exercises not listed here fall back to their media file. */
val ExerciseAnimations: Map<String, ExerciseAnimation> = mapOf(
    "lateral-raise" to lateralRaise,
    "overhead-press" to overheadPress,
    "arnold-press" to arnoldPress,
    "front-raise" to frontRaise,
    "shrugs" to shrugs,
    "biceps-curl" to bicepsCurl,
    "hammer-curl" to hammerCurl,
    "dumbbell-side-bend" to sideBend,
    "wide-upright-row" to wideUprightRow,
    "calf-raise" to calfRaise,
    "farmers-walk" to farmersWalk,
    "suitcase-carry" to suitcaseCarry,
    "arm-circles" to armCircles,
) + UpperAnimations + LowerAnimations + FloorAnimations + BoxingAnimations + WarmupAnimations + CabinetAnimations
