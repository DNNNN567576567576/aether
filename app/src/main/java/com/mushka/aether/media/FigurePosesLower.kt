package com.mushka.aether.media

import androidx.compose.ui.geometry.Offset
import com.mushka.aether.media.Bone.*
import kotlin.math.cos
import kotlin.math.sin

/* Lower-body and floor-core demos (squats, lunges, hinges, bridge, bird-dog...). See the how-to at the top of FigurePoses.kt. */

internal val Quads = glow2(THIGH_R, 0.9f, 0.18f, 0.6f) // SIDE: across > 0 = front of the thigh
internal val Hamstrings = glow2(THIGH_R, 0.9f, -0.18f, 0.6f)
internal val Glutes = listOf(Glow(SPINE, -0.1f, 0.42f, 0.65f)) // SIDE: across > 0 on the spine = the back
private val GluteSide = glow2(THIGH_R, 0.15f, 0.3f, 0.6f) // FRONT view: the hips
private val Inner = glow2(THIGH_R, 0.9f, -0.22f, 0.5f)
private val CoreFront = listOf(Glow(SPINE, 1.0f, -0.25f, 0.8f)) // SIDE: across < 0 = the belly
private val bells = listOf(Dumbbell(HAND_R, 90f, 0.6f, relative = true), Dumbbell(HAND_L, 90f, 0.6f, relative = true))
private val oneBell = listOf(Dumbbell(HAND_R, 90f, 0.6f, relative = true))
private val gobletBell = listOf(Dumbbell(HAND_R, 180f, 0.5f)) // vertical handle at the chest

private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
private fun rad(d: Float) = Math.toRadians(d.toDouble()).toFloat()
private fun arm(ua: Float, fa: Float, ha: Float = fa) = same(UPPER_ARM_R to ua, FOREARM_R to fa, HAND_R to ha)

/** One slow rep as keys: stand [a], descend through [m] to [b] (eccentric), hold, come back. */
internal fun loop(a: Pose, m: Pose, b: Pose, down: Float, hold: Float, up: Float): List<Key> {
    val t1 = 0.4f + down; val t2 = t1 + hold
    return listOf(
        Key(0f, a), Key(0.4f, a),
        Key(0.4f + down / 2, m, EaseIn, effort = 0.5f), Key(t1, b, EaseOut, effort = 1f),
        Key(t2, b, effort = 1f),
        Key(t2 + up / 2, m, EaseIn, effort = 0.6f), Key(t2 + up, a, EaseOut),
        Key(t2 + up + 0.4f, a),
    )
}

private fun side(keys: List<Key>, glow: List<Glow>, bells: List<Dumbbell> = emptyList(), zoom: Float = 1f, lift: Float = 0.17f, props: List<Prop> = emptyList()) =
    ExerciseAnimation(View.SIDE, keys, dumbbells = bells, glow = glow, zoom = zoom, lift = lift, props = props)

// --- Squats ---------------------------------------------------------------------------------------------------------

/** Squat depth t (0 standing, 1 thighs parallel): knees travel forward, hips go back, torso leans, feet stay flat. */
internal fun squat(t: Float, a: Pose = arm(0f, 0f)) = planted(
    sidePose(THIGH_R to lerp(0f, 98f, t), SHIN_R to lerp(0f, -45f, t), SPINE to lerp(178f, 148f, t), HEAD to lerp(180f, 165f, t)) + a,
)

private fun squatKeys(a: (Float) -> Pose) = loop(a(0f), a(0.5f), a(1f), 2.0f, 0.5f, 1.4f)

private val dumbbellSquat = side(squatKeys { squat(it) }, Quads + Glutes, bells)

// Elbows stay low and in, the bell vertical at the chest; the torso stays more upright than a bar-less squat.
private fun goblet(t: Float) = planted(
    sidePose(THIGH_R to lerp(0f, 98f, t), SHIN_R to lerp(0f, -45f, t), SPINE to lerp(179f, 158f, t), HEAD to lerp(180f, 170f, t)) +
        arm(lerp(22f, 28f, t), 188f, 188f),
)
private val gobletSquat = side(squatKeys(::goblet), Quads + Glutes + CoreFront, gobletBell)

/** Wide stance, toes out, FRONT view: the knees travel out over the feet and the hips sit straight down. */
private fun sumo(t: Float) = planted(
    pose(
        THIGH_R to lerp(-19f, -50f, t), SHIN_R to lerp(-19f, 8f, t), FOOT_R to -40f,
        UPPER_ARM_R to -5f, FOREARM_R to 135f, HAND_R to 135f,
    ),
    View.FRONT,
)
private val sumoGobletSquat = ExerciseAnimation(
    View.FRONT, squatKeys(::sumo), dumbbells = listOf(Dumbbell(HAND_R, 180f, 0.5f)), glow = Quads + Inner + GluteSide, zoom = 0.9f,
)

// --- Lunges and step-up ---------------------------------------------------------------------------------------------

/** Rear foot on a bench behind (a Box): it stays at one height and place while the front leg bends and the hips sink. */
private fun bulgarian(t: Float) = planted(
    sidePose(
        SPINE to 176f, HEAD to 180f,
        THIGH_R to lerp(23f, 80f, t), SHIN_R to lerp(23f, -15f, t),
    ) + mapOf(
        THIGH_L to lerp(-15f, -30f, t), SHIN_L to lerp(-86f, -128f, t), FOOT_L to -95f,
    ),
) + (Root.X to 0.6f)
private val bulgarianSplitSquat = side(loop(bulgarian(0f), bulgarian(0.5f), bulgarian(1f), 2.0f, 0.4f, 1.4f), Quads + Glutes, bells, zoom = 0.9f,
    props = listOf(Box(-3.4f, 2.2f, 2.1f, 1.45f))) // the bench: the rear foot rests on top, the shin leaves over its front edge

/** Near leg is the front leg, planted; the far leg steps straight back to the toes. The front ankle stays at one place. */
internal fun reverseLunge(t: Float): Pose {
    val th = lerp(0f, 85f, t); val sh = lerp(0f, -8f, t)
    return planted(
        sidePose(SPINE to 178f, HEAD to 180f, THIGH_R to th, SHIN_R to sh) +
            mapOf(THIGH_L to lerp(0f, -22f, t), SHIN_L to lerp(0f, -102f, t), FOOT_L to lerp(82f, 20f, t)),
    ) + (Root.X to 1.0f - (1.75f * sin(rad(th)) + 1.55f * sin(rad(sh))))
}
private val reverseLungeAnim = side(loop(reverseLunge(0f), reverseLunge(0.5f), reverseLunge(1f), 1.6f, 0.4f, 1.2f), Quads + Glutes + Hamstrings, bells, zoom = 0.9f)

/** FRONT view: the near-the-screen-left leg steps out and bends, the other stays straight and planted; the hips shift over. */
private fun lateralLunge(t: Float) = planted(
    pose(
        THIGH_R to lerp(2f, -55f, t), SHIN_R to lerp(-1f, 0f, t),
        UPPER_ARM_R to -5f, FOREARM_R to 135f, HAND_R to 135f,
    ) + mapOf(THIGH_L to lerp(-2f, 39.4f, t), SHIN_L to lerp(1f, 39.4f, t), FOOT_L to 22f) + (Root.X to 0.9f - 2.05f * t),
    View.FRONT,
)
private val lateralLungeAnim = ExerciseAnimation(
    View.FRONT, loop(lateralLunge(0f), lateralLunge(0.5f), lateralLunge(1f), 1.6f, 0.4f, 1.2f),
    dumbbells = listOf(Dumbbell(HAND_R, 180f, 0.5f)), glow = Quads + Inner + GluteSide, zoom = 0.8f,
)

/** The near foot goes onto a Box [BOX] high; the far foot follows. Root.Y lifts the body by the box height. */
private const val BOX = 1.6f
private val stepUp = run {
    fun p(rThigh: Float, rShin: Float, lThigh: Float, lShin: Float, x: Float, onBox: Boolean) =
        planted(sidePose(SPINE to 178f, HEAD to 180f, THIGH_R to rThigh, SHIN_R to rShin) + mapOf(THIGH_L to lThigh, SHIN_L to lShin)) +
            (Root.X to x) + (Root.Y to (planted(sidePose(THIGH_R to rThigh, SHIN_R to rShin) + mapOf(THIGH_L to lThigh, SHIN_L to lShin)).getValue(Root.Y) - if (onBox) BOX else 0f))
    val floor = p(0f, 0f, 0f, 0f, 0f, false)
    val foot = p(85f, -10f, 0f, 0f, 0f, false) // right foot placed on the box, left still on the floor
    val drive = p(14f, 14f, 70f, -20f, 0.8f, true) // right leg driving up, left knee lifted
    val top = p(0f, 0f, 0f, 0f, 1.5f, true) // standing tall on the box
    ExerciseAnimation(
        View.SIDE,
        listOf(
            Key(0f, floor), Key(0.4f, floor),
            Key(0.9f, foot, EaseInOut, effort = 0.4f), Key(1.6f, drive, EaseIn, effort = 0.9f), Key(2.2f, top, EaseOut, effort = 1f),
            Key(2.9f, top, effort = 0.5f),
            Key(3.9f, drive, EaseIn, effort = 0.6f), Key(4.6f, foot, EaseInOut, effort = 0.3f), Key(5.1f, floor, EaseOut),
            Key(5.5f, floor),
        ),
        dumbbells = bells, glow = Quads + Glutes, zoom = 0.85f, lift = 0.5f,
        props = listOf(Box(0.7f, 3.65f - BOX, 2.0f, BOX)),
    )
}

// --- Hinges and calf ------------------------------------------------------------------------------------------------

/** Hinge depth t: hips go back, back stays flat (spine 180 -> 100), knees soft and fixed, dumbbells hang from the shoulders. */
private fun rdl(t: Float): Pose {
    val th = lerp(2f, 18f, t); val sh = lerp(0f, -10f, t)
    return planted(sidePose(SPINE to lerp(178f, 100f, t), HEAD to lerp(180f, 135f, t), THIGH_R to th, SHIN_R to sh) + arm(0f, 0f)) +
        (Root.X to -(1.75f * sin(rad(th)) + 1.55f * sin(rad(sh))) + 0.2f)
}
private val romanianDeadlift = side(loop(rdl(0f), rdl(0.5f), rdl(1f), 2.5f, 0.5f, 1.8f), Hamstrings + Glutes, bells, zoom = 0.8f)

/** Near leg stands, far leg lifts straight back in line with the torso. */
private fun singleRdl(t: Float): Pose {
    val th = lerp(2f, 14f, t); val sh = lerp(0f, -8f, t)
    return planted(
        sidePose(SPINE to lerp(178f, 98f, t), HEAD to lerp(180f, 135f, t), THIGH_R to th, SHIN_R to sh) + arm(0f, 0f) +
            mapOf(THIGH_L to lerp(0f, -82f, t), SHIN_L to lerp(0f, -84f, t), FOOT_L to lerp(82f, -5f, t)),
    ) + (Root.X to -(1.75f * sin(rad(th)) + 1.55f * sin(rad(sh))) + 0.2f)
}
private val singleLegRdl = side(loop(singleRdl(0f), singleRdl(0.5f), singleRdl(1f), 2.5f, 0.6f, 1.8f), Hamstrings + Glutes + CoreFront, bells, zoom = 0.8f)

private val singleLegCalfRaise = run {
    // The far foot hangs just off the floor (knee bent back); the near heel rises, planted() lifts the body.
    val free = mapOf(THIGH_L to -8f, SHIN_L to -95f, FOOT_L to 30f)
    val down = planted(sidePose(FOOT_R to 82f) + free)
    val up = planted(sidePose(FOOT_R to 0f) + free + mapOf(Fore(FOOT_R) to -0.7f))
    ExerciseAnimation(
        View.SIDE,
        listOf(Key(0f, down), Key(0.3f, down), Key(1.3f, up, EaseOut, effort = 1f), Key(2.1f, up, effort = 1f), Key(4.0f, down, EaseInOut), Key(4.3f, down)),
        dumbbells = oneBell, glow = Calves,
    )
}

// --- Hips -----------------------------------------------------------------------------------------------------------

private val standingHipCircles = run {
    // FRONT view seen from a touch above, hands on hips, feet shoulder-width and fixed: the pelvis traces a circle (sideways
    // sway, and lower on screen as it swings toward us); each leg aims from hip to its fixed ankle and bends toward the camera
    // (Fore) to fit; the chest counter-leans so the shoulders stay over the feet.
    fun deg(r: Double) = Math.toDegrees(r).toFloat()
    fun leg(s: String, hip: Offset, ankle: Offset): Pose {
        val v = ankle - hip; val a = deg(kotlin.math.atan2(v.x.toDouble(), v.y.toDouble())); val f = 1f - v.getDistance() / 3.3f
        return mapOf(Bone.valueOf("THIGH_$s") to a, Bone.valueOf("SHIN_$s") to a, Fore(Bone.valueOf("THIGH_$s")) to f, Fore(Bone.valueOf("SHIN_$s")) to f)
    }
    fun p(i: Int): Pose {
        val a = rad(i * 22.5f); val dx = 0.42f * sin(a); val dy = 0.2f + 0.14f * cos(a)
        val b = deg(kotlin.math.asin(0.7 * dx / 2.55))
        return pose(SPINE to 180f + b, HEAD to 180f + b, CLAVICLE_R to -84f + b, UPPER_ARM_R to -40f, FOREARM_R to 50f, HAND_R to 50f) +
            mapOf(CLAVICLE_L to 84f + b, Root.X to dx, Root.Y to dy) +
            leg("R", Offset(dx - 0.45f, dy), Offset(-0.75f, 3.29f)) + leg("L", Offset(dx + 0.45f, dy), Offset(0.75f, 3.29f))
    }
    ExerciseAnimation(View.FRONT, List(17) { Key(it * 0.3f, p(it % 16), { x -> x }, effort = 0.5f) }, glow = GluteSide)
}

// --- Floor work -----------------------------------------------------------------------------------------------------

/** On the back, head to screen left; Root.Y lays the back on the floor, Root.X fits the long body in the frame. */
private fun lie(a: Pose) = sidePose(SPINE to -90f, HEAD to -90f) + a + mapOf(Root.X to 1.2f)

private val glueBridge = run {
    // Feet flat and planted; the hips rise until shoulders, hips and knees are one line (spine -90 -> -68, thigh 140 -> 112).
    fun p(t: Float) = planted(
        lie(
            same(SPINE to lerp(-90f, -68f, t), HEAD to -88f, THIGH_R to lerp(140f, 112f, t), SHIN_R to lerp(5f, -2f, t), FOOT_R to 90f) +
                arm(lerp(90f, 118f, t), lerp(90f, 125f, t)),
        ),
    )
    ExerciseAnimation(
        View.SIDE,
        listOf(
            Key(0f, p(0f)), Key(0.4f, p(0f)), Key(1.3f, p(0.5f), EaseIn, effort = 0.6f), Key(2.0f, p(1f), EaseOut, effort = 1f),
            Key(3.0f, p(1f), effort = 1f), Key(4.4f, p(0.5f), EaseIn, effort = 0.4f), Key(5.8f, p(0f), EaseOut), Key(6.2f, p(0f)),
        ),
        dumbbells = listOf(Dumbbell(HAND_R, 30f, 0.22f)), glow = Glutes + Hamstrings, zoom = 0.85f, lift = -1.2f,
    )
}

/**
 * Hands and knees, shins flat on the floor, hands flat under the shoulders, back level. The figure's arms are long for
 * its thighs, so the support arms are foreshortened a little (a hint of a 3/4 view) instead of tilting the back uphill;
 * a reaching arm swings out to full length.
 */
internal fun table(armR: Float, armL: Float, legR: Float, legL: Float, spine: Float = tableSpine): Pose {
    fun legBones(l: Float, s: String) = if (l == 0f) mapOf(Bone.valueOf("THIGH_$s") to 0f, Bone.valueOf("SHIN_$s") to -90f, Bone.valueOf("FOOT_$s") to -90f)
    else mapOf(Bone.valueOf("THIGH_$s") to lerp(0f, -80f, l), Bone.valueOf("SHIN_$s") to lerp(-90f, -84f, l), Bone.valueOf("FOOT_$s") to lerp(-90f, -70f, l))
    fun armBones(a: Float, s: String): Pose {
        val ua = Bone.valueOf("UPPER_ARM_$s"); val fa = Bone.valueOf("FOREARM_$s")
        return mapOf(ua to lerp(6f, 95f, a), fa to lerp(6f, 95f, a), Bone.valueOf("HAND_$s") to lerp(90f, 95f, a), Fore(ua) to lerp(0.3f, 0f, a), Fore(fa) to lerp(0.3f, 0f, a))
    }
    return planted(sidePose(SPINE to spine, HEAD to spine + 12f, CLAVICLE_R to -84f) + armBones(armR, "R") + armBones(armL, "L") + legBones(legR, "R") + legBones(legL, "L")) +
        mapOf(Root.X to -1.0f)
}

/** The spine angle at which the flat support hands rest on the floor (wrist ~0.13 above it; bisection). */
internal val tableSpine: Float = run {
    var lo = 80f; var hi = 135f
    repeat(30) { val m = (lo + hi) / 2; if (solve(table(0f, 0f, 0f, 0f, m), View.SIDE).getValue(Joint.WRIST_R).y < 3.47f) hi = m else lo = m }
    (lo + hi) / 2
}
private val birdDog = run {
    // Opposite arm and leg reach out, hold, return; then the other pair.
    val a = table(0f, 0f, 0f, 0f)
    val one = table(1f, 0f, 0f, 1f); val two = table(0f, 1f, 1f, 0f)
    val halfOne = table(0.5f, 0f, 0f, 0.5f); val halfTwo = table(0f, 0.5f, 0.5f, 0f)
    ExerciseAnimation(
        View.SIDE,
        listOf(
            Key(0f, a), Key(0.4f, a),
            Key(1.4f, halfOne, EaseIn, effort = 0.5f), Key(2.4f, one, EaseOut, effort = 1f), Key(4.4f, one, effort = 1f),
            Key(5.4f, halfOne, EaseIn, effort = 0.5f), Key(6.4f, a, EaseOut), Key(6.8f, a),
            Key(7.8f, halfTwo, EaseIn, effort = 0.5f), Key(8.8f, two, EaseOut, effort = 1f), Key(10.8f, two, effort = 1f),
            Key(11.8f, halfTwo, EaseIn, effort = 0.5f), Key(12.8f, a, EaseOut), Key(13.2f, a),
        ),
        glow = CoreFront + Glutes, zoom = 0.75f, lift = 0.5f,
    )
}

/** Dead bug on the back, spine pressed down: arms to the ceiling, thighs vertical, shins level; Root.Y rests the back on the floor. */
private fun bug(armR: Float, armL: Float, legR: Float, legL: Float): Pose {
    fun legBones(l: Float, s: String) = mapOf(
        Bone.valueOf("THIGH_$s") to lerp(180f, 98f, l), Bone.valueOf("SHIN_$s") to 90f, Bone.valueOf("FOOT_$s") to lerp(160f, 172f, l),
    )
    fun armBones(a: Float, s: String) = lerp(-180f, -100f, a).let { Bone.valueOf("UPPER_ARM_$s") to it }
    return lie(
        mapOf(armBones(armR, "R"), armBones(armL, "L")).flatMap { (b, v) -> listOf(b to v, Bone.valueOf(b.name.replace("UPPER_ARM", "FOREARM")) to v, Bone.valueOf(b.name.replace("UPPER_ARM", "HAND")) to v) }.toMap() +
            legBones(legR, "R") + legBones(legL, "L") + mapOf(Root.Y to 3.15f),
    )
}
private val deadBug = run {
    val a = bug(0f, 0f, 0f, 0f)
    val one = bug(1f, 0f, 0f, 1f); val two = bug(0f, 1f, 1f, 0f)
    val m1 = bug(0.5f, 0f, 0f, 0.5f); val m2 = bug(0f, 0.5f, 0.5f, 0f)
    ExerciseAnimation(
        View.SIDE,
        listOf(
            Key(0f, a), Key(0.5f, a),
            Key(2.0f, m1, EaseIn, effort = 0.7f), Key(3.5f, one, EaseOut, effort = 1f), Key(4.0f, one, effort = 1f),
            Key(5.5f, m1, EaseIn, effort = 0.7f), Key(7.0f, a, EaseOut), Key(7.5f, a),
            Key(9.0f, m2, EaseIn, effort = 0.7f), Key(10.5f, two, EaseOut, effort = 1f), Key(11.0f, two, effort = 1f),
            Key(12.5f, m2, EaseIn, effort = 0.7f), Key(14.0f, a, EaseOut), Key(14.5f, a),
        ),
        glow = CoreFront, zoom = 0.7f, lift = -1.0f,
    )
}

private val lyingLegRaise = run {
    // Straight legs together from just off the floor to vertical, back pressed down, hands beside the hips.
    fun p(a: Float) = lie(same(THIGH_R to a, SHIN_R to a, FOOT_R to a + 82f) + arm(95f, 95f) + mapOf(Root.Y to 3.15f))
    val low = p(100f); val mid = p(140f); val top = p(180f)
    ExerciseAnimation(
        View.SIDE,
        listOf(
            Key(0f, low), Key(0.4f, low),
            Key(1.2f, mid, EaseIn, effort = 0.7f), Key(2.0f, top, EaseOut, effort = 1f), Key(2.5f, top, effort = 1f),
            Key(4.0f, mid, EaseIn, effort = 0.8f), Key(5.5f, low, EaseOut), Key(5.9f, low),
        ),
        glow = CoreFront + glow2(THIGH_R, 0.3f, 0.2f, 0.5f), zoom = 0.72f, lift = -1.0f,
    )
}

/** Standing tall in profile: breathe out, draw the belly in hard toward the spine (BellyIn channel), hold, release. */
private val stomachVacuum = run {
    val rest = sidePose(SPINE to 180f, HEAD to 180f)
    val vac = rest + (BellyIn to 1f) + same(SPINE to 181f, UPPER_ARM_R to -12f)
    ExerciseAnimation(
        View.SIDE,
        listOf(Key(0f, rest), Key(1.5f, vac, EaseInOut, effort = 1f), Key(4.5f, vac, effort = 1f), Key(6f, rest, EaseInOut)),
        glow = listOf(Glow(SPINE, 0.55f, -0.1f, 0.7f)),
    )
}

/** Half-kneeling: near leg forward, foot flat, shin ~vertical; far knee on the floor. The hips glide forward over the planted foot (t 0..1). */
private fun halfKneel(t: Float): Pose {
    val th = lerp(88f, 78f, t); val x = lerp(0f, 0.3f, t)
    val sh = Math.toDegrees(kotlin.math.asin(((1.75f - x - 1.75f * sin(rad(th))) / 1.55f).toDouble())).toFloat() // the ankle stays put as the pelvis moves
    val front = planted(sidePose(SPINE to 180f, HEAD to 180f, THIGH_R to th, SHIN_R to sh) + arm(8f, 14f) + (Root.X to x))
    val back = lerp(-14f, -24f, t) // the far knee stays on the floor, so the thigh opens up as the hips advance
    return front + mapOf(THIGH_L to back, SHIN_L to -90f, FOOT_L to -90f)
}
private val hipFlexorStretch = run {
    val a = halfKneel(0f); val b = halfKneel(1f); val c = halfKneel(0.65f)
    ExerciseAnimation(
        View.SIDE,
        listOf(Key(0f, a), Key(0.5f, a), Key(2.5f, b, EaseInOut, effort = 1f), Key(5.5f, b, effort = 1f), Key(7f, c, EaseInOut, effort = 0.6f), Key(8.5f, a, EaseInOut)),
        glow = listOf(Glow(SPINE, 0.05f, -0.3f, 0.55f)) + Glutes, lift = 0.5f, zoom = 0.9f,
    )
}

internal val LowerAnimations: Map<String, ExerciseAnimation> = mapOf(
    "dumbbell-squat" to dumbbellSquat, "goblet-squat" to gobletSquat, "sumo-goblet-squat" to sumoGobletSquat,
    "bulgarian-split-squat" to bulgarianSplitSquat, "reverse-lunge" to reverseLungeAnim, "lateral-lunge" to lateralLungeAnim,
    "step-up" to stepUp, "romanian-deadlift" to romanianDeadlift, "single-leg-rdl" to singleLegRdl,
    "single-leg-calf-raise" to singleLegCalfRaise, "standing-hip-circles" to standingHipCircles, "glute-bridge" to glueBridge,
    "bird-dog" to birdDog, "dead-bug" to deadBug, "lying-leg-raise" to lyingLegRaise,
    "stomach-vacuum" to stomachVacuum, "hip-flexor-stretch" to hipFlexorStretch,
)
