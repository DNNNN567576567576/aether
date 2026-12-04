package com.mushka.aether.media

import androidx.compose.ui.geometry.Offset
import com.mushka.aether.media.Bone.*
import kotlin.math.cos
import kotlin.math.sin

/* Lower-body and floor-core demos (squats, lunges, hinges, bridge, bird-dog...). See the how-to at the top of FigurePoses.kt. */

internal val Quads = glow2(THIGH_R, 0.9f, 0.18f, 0.6f) // SIDE: across > 0 = front of the thigh
internal val Hamstrings = glow2(THIGH_R, 0.9f, -0.18f, 0.6f)
internal val Glutes = listOf(Glow(SPINE, -0.1f, 0.42f, 0.65f)) // SIDE: across > 0 on the spine = the back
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

private fun side(keys: List<Key>, glow: List<Glow>, bells: List<Dumbbell> = emptyList(), props: List<Prop> = emptyList()) =
    ExerciseAnimation(View.SIDE, keys, dumbbells = bells, glow = glow, props = props)

// --- Squats ---------------------------------------------------------------------------------------------------------

/** Squat depth t (0 standing, 1 thighs parallel): knees travel forward, hips go back, torso leans, feet stay flat. */
internal fun squat(t: Float, a: Pose = arm(0f, 0f)) = planted(
    sidePose(THIGH_R to lerp(0f, 98f, t), SHIN_R to lerp(0f, -45f, t), SPINE to lerp(178f, 148f, t), HEAD to lerp(180f, 165f, t)) + a,
)

private fun squatKeys(a: (Float) -> Pose) = loop(a(0f), a(0.5f), a(1f), 2.0f, 0.5f, 1.4f)

// Elbows stay low and in, the bell vertical at the chest; the torso stays more upright than a bar-less squat.
private fun goblet(t: Float) = planted(
    sidePose(THIGH_R to lerp(0f, 98f, t), SHIN_R to lerp(0f, -45f, t), SPINE to lerp(179f, 158f, t), HEAD to lerp(180f, 170f, t)) +
        arm(lerp(22f, 28f, t), 188f, 188f),
)
private val gobletSquat = side(squatKeys(::goblet), Quads + Glutes + CoreFront, gobletBell)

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
private val bulgarianSplitSquat = side(loop(bulgarian(0f), bulgarian(0.5f), bulgarian(1f), 2.0f, 0.4f, 1.4f), Quads + Glutes, bells,
    props = listOf(Box(-3.4f, 2.2f, 2.1f, 1.45f))) // the bench: the rear foot rests on top, the shin leaves over its front edge

/** Near leg is the front leg, planted; the far leg steps straight back to the toes. The front ankle stays at one place. */
internal fun reverseLunge(t: Float): Pose {
    val th = lerp(0f, 85f, t); val sh = lerp(0f, -8f, t)
    return planted(
        sidePose(SPINE to 178f, HEAD to 180f, THIGH_R to th, SHIN_R to sh) +
            mapOf(THIGH_L to lerp(0f, -22f, t), SHIN_L to lerp(0f, -102f, t), FOOT_L to lerp(82f, 20f, t)),
    ) + (Root.X to 1.0f - (1.75f * sin(rad(th)) + 1.55f * sin(rad(sh))))
}
/** The near foot goes onto a Box [BOX] high; the far foot follows. Root.Y lifts the body by the box height. */
private const val BOX = 1.6f
// --- Hinges and calf ------------------------------------------------------------------------------------------------

/** Hinge depth t: hips go back, back stays flat (spine 180 -> 100), knees soft and fixed, dumbbells hang from the shoulders. */
private fun rdl(t: Float): Pose {
    val th = lerp(2f, 18f, t); val sh = lerp(0f, -10f, t)
    return planted(sidePose(SPINE to lerp(178f, 100f, t), HEAD to lerp(180f, 135f, t), THIGH_R to th, SHIN_R to sh) + arm(0f, 0f)) +
        (Root.X to -(1.75f * sin(rad(th)) + 1.55f * sin(rad(sh))) + 0.2f)
}
private val romanianDeadlift = side(loop(rdl(0f), rdl(0.5f), rdl(1f), 2.5f, 0.5f, 1.8f), Hamstrings + Glutes, bells)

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

// --- Floor work -----------------------------------------------------------------------------------------------------

/** On the back, head to screen left; Root.Y lays the back on the floor, Root.X fits the long body in the frame. */
private fun lie(a: Pose) = sidePose(SPINE to -90f, HEAD to -90f) + a + mapOf(Root.X to 1.2f)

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

internal val LowerAnimations: Map<String, ExerciseAnimation> = mapOf(
    "goblet-squat" to gobletSquat, "bulgarian-split-squat" to bulgarianSplitSquat, "romanian-deadlift" to romanianDeadlift,
    "single-leg-calf-raise" to singleLegCalfRaise, "stomach-vacuum" to stomachVacuum,
)
