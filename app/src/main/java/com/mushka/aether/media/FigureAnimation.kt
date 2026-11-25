package com.mushka.aether.media

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import com.mushka.aether.ui.Palette
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Code-drawn exercise demos: a skeleton of fixed-length bones posed by angles, keyframed over a loop, and painted as a
 * gilded statue with engraved line work. Exercises are pure data (FigurePoses.kt); this file is the engine and painter.
 *
 * Units: one head height = 1, the figure is ~7.5 tall, y grows downward, origin at the pelvis.
 * Angles: degrees, absolute (not relative to the parent bone): 0 = straight down, 90 = toward screen right, 180 = up.
 * Absolute angles keep pose data readable ("upper arm at -90 = horizontal"). Bones never stretch because joint
 * positions are always rebuilt from the fixed lengths, whatever the angles are.
 */

enum class View {
    FRONT, SIDE,
    /** Camera on the grip of the first dumbbell, ~5x closer: a big hand + dumbbell in the same finish. */
    HAND_CLOSEUP;

    /** Limbs on the far side of the body in this view: drawn first, behind, in darker gold. */
    val far: Set<Bone> get() = if (this == SIDE) Bone.entries.filter { it.name.endsWith("_L") }.toSet() else emptySet()
}

enum class Joint {
    PELVIS, NECK, HEAD,
    SHOULDER_R, ELBOW_R, WRIST_R, HAND_R, SHOULDER_L, ELBOW_L, WRIST_L, HAND_L,
    HIP_R, KNEE_R, ANKLE_R, TOE_R, HIP_L, KNEE_L, ANKLE_L, TOE_L,
}

/** A channel of a [Pose]: a bone's angle, or a whole-body [Root] offset. A channel missing from a pose reads as 0. */
sealed interface PoseKey

/** Whole-body translation of the pelvis, in head units: X + = screen right, Y + = down (toward the floor). */
enum class Root : PoseKey { X, Y }

/**
 * Foreshortening of [bone]: the share of its length lost on screen because it points toward or away from the camera
 * (0 = full length, 0.6 = a torso hinged toward the viewer). Negative stretches: a hand at -0.8 is a hand opening its fingers.
 */
data class Fore(val bone: Bone) : PoseKey

/** Grip turn of the dumbbell held by [bone], degrees: 0 = as declared, 90 = handle across the fist in the plane we see, 180 = reversed. */
data class Twist(val bone: Bone) : PoseKey

/**
 * Bow of [bone] (only SPINE is read), degrees each end turns off the pelvis-neck line: + rounds the back up (cat),
 * - sags it (cow). Pelvis and neck stay put; the outline past either end follows the curve (a cat tucks the tailbone).
 */
data class Bend(val bone: Bone) : PoseKey

/** Side view only: how far the belly is drawn in toward the spine (0 = relaxed, 1 = stomach vacuum). Moves the torso's front edge at the abdomen. */
data object BellyIn : PoseKey

/** Bones in parent-first order. R = the figure's right (screen left in FRONT view). */
enum class Bone(val from: Joint, val to: Joint, val length: Float) : PoseKey {
    SPINE(Joint.PELVIS, Joint.NECK, 2.55f), // drawn as the torso shape
    HEAD(Joint.NECK, Joint.HEAD, 0.85f),
    CLAVICLE_R(Joint.NECK, Joint.SHOULDER_R, 0.92f),
    UPPER_ARM_R(Joint.SHOULDER_R, Joint.ELBOW_R, 1.55f),
    FOREARM_R(Joint.ELBOW_R, Joint.WRIST_R, 1.3f),
    HAND_R(Joint.WRIST_R, Joint.HAND_R, 0.3f),
    CLAVICLE_L(Joint.NECK, Joint.SHOULDER_L, 0.92f),
    UPPER_ARM_L(Joint.SHOULDER_L, Joint.ELBOW_L, 1.55f),
    FOREARM_L(Joint.ELBOW_L, Joint.WRIST_L, 1.3f),
    HAND_L(Joint.WRIST_L, Joint.HAND_L, 0.3f),
    PELVIS_R(Joint.PELVIS, Joint.HIP_R, 0.45f),
    THIGH_R(Joint.HIP_R, Joint.KNEE_R, 1.75f),
    SHIN_R(Joint.KNEE_R, Joint.ANKLE_R, 1.55f),
    FOOT_R(Joint.ANKLE_R, Joint.TOE_R, 0.34f),
    PELVIS_L(Joint.PELVIS, Joint.HIP_L, 0.45f),
    THIGH_L(Joint.HIP_L, Joint.KNEE_L, 1.75f),
    SHIN_L(Joint.KNEE_L, Joint.ANKLE_L, 1.55f),
    FOOT_L(Joint.ANKLE_L, Joint.TOE_L, 0.34f);

    val mirror: Bone get() = when (name.last()) { 'R' -> valueOf(name.dropLast(1) + "L"); 'L' -> valueOf(name.dropLast(1) + "R"); else -> this }
}

typealias Pose = Map<PoseKey, Float>

val EaseInOut: (Float) -> Float = { 0.5f - 0.5f * cos(PI.toFloat() * it) }
/** Halves of EaseInOut: chaining EaseIn then EaseOut through a midpoint key keeps the motion one smooth sweep. */
val EaseIn: (Float) -> Float = { 1f - cos(PI.toFloat() / 2 * it) }
val EaseOut: (Float) -> Float = { sin(PI.toFloat() / 2 * it) }

/**
 * The figure reaches [pose] at [at] seconds, easing in from the previous key with [ease]. [effort] (0..1) drives the
 * working-muscle glow; two keys with the same pose and effort > 0.5 make a hold, during which the chest breathes.
 */
class Key(val at: Float, val pose: Pose, val ease: (Float) -> Float = EaseInOut, val effort: Float = 0f)

/**
 * A dumbbell gripped at the middle of [bone] (exactly: half its length short of its end, so an opened hand holds it at the fingertips). [angle]: on-screen direction of the handle toward its near plate.
 * [reach]: on-screen handle length; shorter = pointing more toward the viewer (plates turn rounder).
 * [relative]: [angle] is measured from [bone]'s own direction, so the handle turns with the hand (90 = across the fist).
 * [hold]: 0 = gripped at the handle's middle; 1 = gripped at its near plate (a bell hanging from a pinch).
 */
class Dumbbell(val bone: Bone, val angle: Float, val reach: Float = HANDLE, val relative: Boolean = false, val hold: Float = 0f)

/** A working muscle: glows [along] head units down [bone], [across] toward the limb's outer (lateral) side. */
class Glow(val bone: Bone, val along: Float, val across: Float = 0f, val radius: Float = 0.5f)

/** Scenery and equipment that is not a dumbbell. Positions in figure units (pelvis = origin). */
sealed interface Prop
/** A padded pad on a wall: the wall line runs vertically at [x]; the pad is centred at ([x], [y]). TODO: stub look. */
class WallPad(val x: Float, val y: Float, val w: Float = 0.28f, val h: Float = 1.1f) : Prop
/** A solid block resting on the floor (step, bench, chair): top-left corner ([x], [y]), [w] wide, [h] tall. Gold outline, drawn behind the figure. */
class Box(val x: Float, val y: Float, val w: Float, val h: Float) : Prop
/** A Pilates ring squeezed between the grips of [a] and [b] (its handles sit in the hands). TODO: stub look. */
class PilatesRing(val a: Bone, val b: Bone) : Prop

class ExerciseAnimation(
    val view: View,
    val keys: List<Key>,
    val dumbbells: List<Dumbbell> = emptyList(),
    /** Bones whose grip point leaves a faint path, to show where the hands travel. */
    val trail: List<Bone> = emptyList(),
    /** Target muscles, lit in proportion to the keys' effort. */
    val glow: List<Glow> = emptyList(),
    val props: List<Prop> = emptyList(),
    /** Limbs drawn as far (behind, darker); defaults to what [view] implies. */
    val far: Set<Bone> = view.far,
) {
    val duration = keys.last().at

    private inline fun <T> segment(time: Float, f: (Key, Key, Float) -> T): T {
        val t = ((time % duration) + duration) % duration
        val i = keys.indexOfLast { it.at <= t }.coerceIn(0, keys.size - 2)
        return f(keys[i], keys[i + 1], ((t - keys[i].at) / (keys[i + 1].at - keys[i].at)).coerceIn(0f, 1f))
    }

    fun poseAt(time: Float): Pose = segment(time) { a, b, r ->
        val f = b.ease(r)
        (a.pose.keys + b.pose.keys).associateWith { k -> val v = a.pose[k] ?: 0f; v + ((b.pose[k] ?: 0f) - v) * f }
    }

    fun effortAt(time: Float): Float = segment(time) { a, b, r -> a.effort + (b.effort - a.effort) * b.ease(r) }

    /** 0..1..0 over each hold: a slow breath that starts and ends at rest, so the loop stays seamless. */
    fun breathAt(time: Float): Float = segment(time) { a, b, r -> if (a.pose == b.pose && a.effort > 0.5f) sin(PI.toFloat() * r) else 0f }
}

private const val HANDLE = 0.62f // full dumbbell handle length, plate to plate
private const val FLOOR = 3.65f // below the pelvis, standing

fun dir(deg: Float): Offset = (deg * PI / 180).let { Offset(sin(it).toFloat(), cos(it).toFloat()) }

private val across = setOf(Bone.CLAVICLE_R, Bone.CLAVICLE_L, Bone.PELVIS_R, Bone.PELVIS_L)

/**
 * Forward kinematics: joint positions in figure units. In [View.SIDE] the clavicles and hip bones point into the screen,
 * so only their run along the spine shows (their angle read as in the upright front pose: a shrug still lifts).
 */
fun solve(pose: Pose, view: View = View.FRONT): Map<Joint, Offset> {
    val p = HashMap<Joint, Offset>(Joint.entries.size)
    p[Joint.PELVIS] = Offset(pose[Root.X] ?: 0f, pose[Root.Y] ?: 0f)
    val up = dir(pose[Bone.SPINE] ?: 0f)
    for (b in Bone.entries) {
        val a = pose[b] ?: 0f; val len = b.length * (1f - (pose[Fore(b)] ?: 0f))
        p[b.to] = p.getValue(b.from) + if (view == View.SIDE && b in across) up * (-len * cos(a * PI.toFloat() / 180)) else dir(a) * len
    }
    return p
}

private fun Offset.unit() = this / getDistance().coerceAtLeast(1e-6f)
/** On-screen length of [b] over its true length (1 unless the pose foreshortens it): scales anything placed "along" it. */
private fun foreK(j: Map<Joint, Offset>, b: Bone, s: Float) = (j.getValue(b.to) - j.getValue(b.from)).getDistance() / (b.length * s)
private fun Offset.normal() = Offset(-y, x)

/**
 * Where torso point [q] (px) moves under [bend] degrees: between pelvis and neck it shifts toward the back along a parabola
 * through both; below the pelvis (glutes) it turns rigidly about the pelvis by half the bend (max 12°), keeping its shape.
 */
private fun bow(j: Map<Joint, Offset>, bend: Float, q: Offset): Offset {
    if (bend == 0f) return q
    val pel = j.getValue(Joint.PELVIS); val c = j.getValue(Joint.NECK) - pel; val len = c.getDistance(); val u = c.unit(); val n = u.normal()
    val v = q - pel; val a = v.x * u.x + v.y * u.y; val t = a / len
    if (t >= 0f) return q - n * (len * kotlin.math.tan(bend * PI.toFloat() / 180) * t * (1 - t))
    val r = (bend / 2).coerceIn(-12f, 12f) * PI.toFloat() / 180; val b = v.x * n.x + v.y * n.y
    return pel + (u * cos(r) - n * sin(r)) * a + (n * cos(r) + u * sin(r)) * b // the up axis tips toward the back, as the curve leaves the pelvis
}

// --- Body shape: per-bone muscle profiles, unioned into one silhouette ---------------------------------------------

/** Half-widths (head units) at 0, ¼, ½, ¾ and the full length of a bone, on its outer and inner side; round end caps. */
private class Prof(val lat: FloatArray, val med: FloatArray, val cap0: Float, val cap1: Float)
private fun f(vararg v: Float) = v

private val profiles: Map<Bone, Prof> = mapOf(
    Bone.UPPER_ARM_R to Prof(f(0.33f, 0.28f, 0.21f, 0.18f, 0.15f), f(0.16f, 0.2f, 0.21f, 0.17f, 0.14f), 0.24f, 0.12f), // deltoid, biceps
    Bone.FOREARM_R to Prof(f(0.15f, 0.185f, 0.15f, 0.11f, 0.09f), f(0.14f, 0.165f, 0.13f, 0.1f, 0.08f), 0.1f, 0.06f),
    Bone.HAND_R to Prof(f(0.1f, 0.13f, 0.135f, 0.125f, 0.1f), f(0.1f, 0.125f, 0.13f, 0.12f, 0.095f), 0.05f, 0.08f), // a fist round the handle
    Bone.THIGH_R to Prof(f(0.29f, 0.37f, 0.34f, 0.27f, 0.19f), f(0.24f, 0.3f, 0.27f, 0.22f, 0.17f), 0.1f, 0.15f), // quad sweep
    Bone.SHIN_R to Prof(f(0.18f, 0.25f, 0.19f, 0.12f, 0.095f), f(0.18f, 0.27f, 0.2f, 0.12f, 0.09f), 0.12f, 0.07f), // calves
    Bone.FOOT_R to Prof(f(0.1f, 0.13f, 0.14f, 0.14f, 0.12f), f(0.1f, 0.13f, 0.14f, 0.14f, 0.12f), 0.04f, 0.07f),
)
private val neckProf = Prof(f(0.26f, 0.22f, 0.2f, 0.19f, 0.19f), f(0.26f, 0.22f, 0.2f, 0.19f, 0.19f), 0.05f, 0.05f)

/**
 * Unit vector toward a bone's outer side on screen. Mirrored (_L) bones flip, so profiles and contours stay lateral.
 * In SIDE both sides face the same way and "outer" is the front (quads, biceps); calves and triceps fall behind.
 */
private fun lateral(b: Bone, u: Offset, side: Boolean = false) =
    u.normal() * (if (side) -1f else if (b.name.endsWith("_L")) -1f else 1f)

private fun limbPath(a: Offset, b: Offset, p: Prof, lat: Offset, s: Float): Path {
    val d = b - a; val u = d.unit()
    val pts = ArrayList<Offset>(12)
    pts += a - u * (p.cap0 * s)
    for (i in 0..4) pts += a + d * (i / 4f) - lat * (p.med[i] * s)
    pts += b + u * (p.cap1 * s)
    for (i in 4 downTo 0) pts += a + d * (i / 4f) + lat * (p.lat[i] * s)
    return smoothClosed(pts)
}

/** Torso: trapezius, shoulders, a V-taper to the waist, hips; [breath] widens the chest ~1%. */
private fun torsoPath(j: Map<Joint, Offset>, s: Float, breath: Float, bend: Float): Path {
    val pel = j.getValue(Joint.PELVIS); val up = (j.getValue(Joint.NECK) - pel).unit(); val n = up.normal()
    val k = foreK(j, Bone.SPINE, s) // a torso hinged toward the camera shortens, it does not narrow
    fun p(along: Float, across: Float) = (pel + up * (along * s * k) + n * (across * s * if (along > 1.3f) 1f + 0.012f * breath else 1f)).let { bow(j, bend, it) }
    // One side, neck down to the groin, as (along, across); the other side mirrors it.
    val half = listOf(2.74f to 0.22f, 2.66f to 0.55f, 0f to 0f, 2.05f to 0.9f, 1.55f to 0.74f, 0.95f to 0.5f, 0.5f to 0.5f, 0.1f to 0.5f, -0.35f to 0.3f)
    fun side(sign: Float, sh: Offset) = half.map { (al, ac) -> if (al == 0f && ac == 0f) sh + up * (0.1f * s) else p(al, ac * sign) }
    val r = side(-1f, j.getValue(Joint.SHOULDER_R)); val l = side(1f, j.getValue(Joint.SHOULDER_L))
    return smoothClosed(l + listOf(p(-0.5f, 0f)) + r.reversed())
}

/** Torso in profile, chest toward +normal of the spine (screen right when upright): (along, front, back) half-depths. */
private fun sideTorsoPath(j: Map<Joint, Offset>, s: Float, breath: Float, bend: Float, belly: Float = 0f): Path {
    val pel = j.getValue(Joint.PELVIS); val up = (j.getValue(Joint.NECK) - pel).unit(); val n = up.normal(); val k = foreK(j, Bone.SPINE, s)
    fun p(along: Float, across: Float) = (pel + up * (along * s * k) + n * (across * s * if (along > 1.3f && across > 0f) 1f + 0.03f * breath else 1f)).let { bow(j, bend, it) }
    val prof = listOf( // neck, traps, upper chest / shoulder blades, pec / lats, ribs, abs / lumbar curve, flat belly, gentle glutes
        f(2.74f, 0.18f, 0.2f), f(2.5f, 0.3f, 0.4f), f(2.15f, 0.5f, 0.48f), f(1.7f, 0.54f, 0.42f), f(1.25f, 0.46f, 0.37f),
        f(0.8f, 0.38f, 0.31f), f(0.35f, 0.36f, 0.31f), f(0f, 0.34f, 0.33f), f(-0.35f, 0.24f, 0.27f),
    )
    val pull = floatArrayOf(0f, 0f, 0f, 0.03f, 0.12f, 0.28f, 0.3f, 0.14f, 0f) // belly draw-in per row, front edge only
    return smoothClosed(prof.mapIndexed { i, r -> p(r[0], r[1] - belly * pull[i]) } + listOf(p(-0.55f, -0.05f)) + prof.reversed().map { p(it[0], -it[2]) })
}

/** Head with cranium, cheekbones, jaw angle and chin, tilted with the neck. */
private fun headPath(c: Offset, up: Offset, s: Float): Path {
    val n = up.normal()
    val half = listOf(0.45f to 0.25f, 0.22f to 0.36f, -0.02f to 0.36f, -0.24f to 0.33f, -0.4f to 0.22f, -0.52f to 0.1f)
    fun p(a: Float, b: Float) = c + up * (a * s) + n * (b * s)
    return smoothClosed(listOf(p(0.53f, 0f)) + half.map { p(it.first, it.second) } + listOf(p(-0.55f, 0f)) + half.reversed().map { p(it.first, -it.second) })
}

/** Head in profile, face toward +normal (screen right when upright): brow, nose, lips, chin, then jaw, nape and skull. */
private fun sideHeadPath(c: Offset, up: Offset, s: Float): Path {
    val n = up.normal()
    fun p(a: Float, b: Float) = c + up * (a * s) + n * (b * s)
    return smoothClosed(listOf(p(0.53f, -0.05f), p(0.38f, 0.3f), p(0.12f, 0.4f), p(-0.04f, 0.5f), p(-0.13f, 0.38f), p(-0.26f, 0.4f),
        p(-0.44f, 0.33f), p(-0.52f, 0.1f), p(-0.32f, -0.12f), p(-0.28f, -0.36f), p(0.02f, -0.48f), p(0.32f, -0.42f)))
}

/** Closed Catmull-Rom spline through [pts], as cubic Beziers. */
private fun smoothClosed(pts: List<Offset>) = Path().apply {
    val n = pts.size
    moveTo(pts[0].x, pts[0].y)
    for (i in 0 until n) {
        val p0 = pts[(i - 1 + n) % n]; val p1 = pts[i]; val p2 = pts[(i + 1) % n]; val p3 = pts[(i + 2) % n]
        val c1 = p1 + (p2 - p0) / 6f; val c2 = p2 - (p3 - p1) / 6f
        cubicTo(c1.x, c1.y, c2.x, c2.y, p2.x, p2.y)
    }
    close()
}

private fun union(paths: List<Path>): Path = paths.fold(Path()) { acc, p -> Path().apply { op(acc, p, PathOperation.Union) } }
private fun minus(a: Path, b: Path) = Path().apply { op(a, b, PathOperation.Difference) }
private fun Path.shifted(o: Offset) = Path().apply { addPath(this@shifted, o) }

// --- Engraving: contour lines carried by their bones ----------------------------------------------------------------

/** A carved line from [p0] through control [c] to [p1], each (head units along [bone], across toward its outer side). */
private class Contour(val bone: Bone, val p0: Pair<Float, Float>, val c: Pair<Float, Float>, val p1: Pair<Float, Float>)

private val contours: List<Contour> = run {
    fun both(b: Bone, p0: Pair<Float, Float>, c: Pair<Float, Float>, p1: Pair<Float, Float>) = listOf(Contour(b, p0, c, p1), Contour(b.mirror, p0, c, p1))
    // Torso lines are drawn once per side: across is mirrored instead of the bone.
    fun torso(p0: Pair<Float, Float>, c: Pair<Float, Float>, p1: Pair<Float, Float>) = listOf(1f, -1f).map { k ->
        Contour(Bone.SPINE, p0.first to p0.second * k, c.first to c.second * k, p1.first to p1.second * k)
    }
    listOf(Contour(Bone.SPINE, 2.36f to 0f, 2.1f to 0f, 1.82f to 0f), Contour(Bone.SPINE, 1.62f to 0f, 1.1f to 0f, 0.5f to 0f)) + // sternum, linea alba
        torso(2.42f to 0.08f, 2.5f to 0.4f, 2.4f to 0.64f) + // clavicle
        torso(1.8f to 0.04f, 1.58f to 0.46f, 2.1f to 0.68f) + // pec
        torso(1.38f to 0.03f, 1.32f to 0.15f, 1.4f to 0.27f) + torso(1.08f to 0.03f, 1.02f to 0.16f, 1.1f to 0.29f) +
        torso(0.8f to 0.03f, 0.75f to 0.16f, 0.82f to 0.29f) + // abs rows
        torso(1.55f to 0.3f, 1.05f to 0.4f, 0.58f to 0.3f) + // abs outer edge
        torso(0.62f to 0.43f, 0.36f to 0.4f, 0.18f to 0.21f) + // oblique / iliac line
        both(Bone.UPPER_ARM_R, 0.12f to -0.12f, 0.5f to -0.06f, 0.66f to 0.16f) + // deltoid cap
        both(Bone.UPPER_ARM_R, 0.75f to 0.02f, 1.05f to -0.01f, 1.35f to 0.01f) + // biceps / triceps split
        both(Bone.FOREARM_R, 0.08f to 0.08f, 0.4f to 0.1f, 0.85f to -0.02f) +
        both(Bone.HAND_R, 0.17f to -0.1f, 0.25f to 0f, 0.17f to 0.1f) + both(Bone.HAND_R, 0.06f to -0.1f, 0.12f to -0.06f, 0.22f to -0.05f) + // knuckles, thumb
        both(Bone.THIGH_R, 0.4f to 0.2f, 1.0f to 0.2f, 1.55f to 0.05f) + // quad sweep
        both(Bone.THIGH_R, 0.15f to 0.15f, 0.8f to 0f, 1.4f to -0.18f) + // sartorius
        both(Bone.THIGH_R, 1.22f to -0.2f, 1.6f to -0.16f, 1.62f to 0f) + // teardrop
        both(Bone.THIGH_R, 1.7f to -0.1f, 1.8f to 0f, 1.7f to 0.1f) + // kneecap
        both(Bone.SHIN_R, 0.25f to 0.03f, 0.8f to 0.06f, 1.3f to 0f) + // shin
        both(Bone.SHIN_R, 0.1f to -0.16f, 0.45f to -0.12f, 0.85f to -0.08f) // calf
}

// --- Painter ---------------------------------------------------------------------------------------------------------

private val GoldHi = Color(0xFFEBCD85)
private val GoldMid = Color(0xFFC9A24A)
private val GoldLo = Color(0xFF8A6524)
private val Bronze = Color(0xFF3E2A0C)
private val BronzeLine = Color(0xFF5A3F12)
private val Ivory = Color(0xFFFFF4D6)
private val GlowGold = Color(0xFFFFE7A8)
private val Lilac = Color(0xFFB79BE0)
private val LilacDark = Color(0xFF4E3878)
private val LilacLight = Color(0xFFDCCCF3)
private fun Color.dim(k: Float) = Color(red * k, green * k, blue * k, alpha)

/** The looping demo, drawn to fill [modifier]'s bounds on a transparent background. */
@Composable
fun FigureDemo(anim: ExerciseAnimation, modifier: Modifier = Modifier) {
    val t by rememberInfiniteTransition(label = "figure").animateFloat(
        0f, anim.duration, infiniteRepeatable(tween((anim.duration * 1000).toInt(), easing = LinearEasing)), label = "t",
    )
    val trails = remember(anim) { trailsOf(anim) }
    Canvas(modifier) { drawFigure(anim, t, trails) } // t is read while drawing: frames redraw, no recomposition
}

private val frames = java.util.WeakHashMap<ExerciseAnimation, Rect>()

/**
 * Everything drawn (body, halo, dumbbells, props, floor) over the whole loop, as a box in figure units. Cached per animation:
 * the painter fits this one box to the canvas, so the camera never moves and any aspect ratio frames the demo well.
 */
internal fun frameOf(anim: ExerciseAnimation): Rect = synchronized(frames) { frames.getOrPut(anim) { computeFrame(anim) } }

private fun computeFrame(anim: ExerciseAnimation): Rect {
    var l = Float.MAX_VALUE; var t = Float.MAX_VALUE; var r = -Float.MAX_VALUE; var b = -Float.MAX_VALUE
    fun add(p: Offset, m: Float) { l = minOf(l, p.x - m); r = maxOf(r, p.x + m); t = minOf(t, p.y - m); b = maxOf(b, p.y + m) }
    val closeup = anim.view == View.HAND_CLOSEUP
    val gripBone = anim.dumbbells.firstOrNull()?.bone ?: Bone.HAND_R
    val sfx = gripBone.name.takeLast(1)
    for (i in 0 until 32) {
        val pose = anim.poseAt(anim.duration * i / 32); val j = solve(pose, anim.view)
        for ((joint, p) in j) when {
            closeup -> if (joint.name.endsWith("_$sfx") && joint.ordinal in Joint.SHOULDER_R.ordinal..Joint.HAND_L.ordinal && joint.name.let { !it.startsWith("SHOULDER") }) add(p, 0.4f)
            joint == Joint.HEAD -> add(p, 0.6f)
            joint.name.startsWith("SHOULDER") -> add(p, 0.55f)
            else -> add(p, 0.45f)
        }
        for (d in anim.dumbbells.let { if (closeup) it.take(1) else it }) bell(d, j, 1f, pose).let { add(it.grip + it.axis, 0.32f); add(it.grip - it.axis, 0.32f) }
        if (closeup) continue
        val up = dir(pose[Bone.HEAD] ?: 0f); add(j.getValue(Joint.HEAD) + up * 0.82f, 0.7f) // halo
        add(Offset(j.getValue(Joint.PELVIS).x, FLOOR), 0.3f)
        for (prop in anim.props) when (prop) {
            is WallPad -> { add(Offset(prop.x - prop.w, prop.y - prop.h / 2), 0.05f); add(Offset(prop.x, prop.y + prop.h / 2), 0.05f); add(Offset(prop.x, FLOOR), 0.05f) }
            is Box -> { add(Offset(prop.x, prop.y), 0.05f); add(Offset(prop.x + prop.w, prop.y + prop.h), 0.05f) }
            is PilatesRing -> { val a = (j.getValue(prop.a.from) + j.getValue(prop.a.to)) / 2f; val c = (a + (j.getValue(prop.b.from) + j.getValue(prop.b.to)) / 2f) / 2f; add(c, (c - a).getDistance() + 0.15f) }
        }
    }
    return Rect(l, t, r, b)
}

internal fun trailsOf(anim: ExerciseAnimation) =
    anim.trail.map { bone -> List(121) { i -> solve(anim.poseAt(anim.duration * i / 120), anim.view).let { (it.getValue(bone.from) + it.getValue(bone.to)) / 2f } } }

/** Internal so FigurePreviewTest can render the exact app drawing to PNG on the PC. */
internal fun DrawScope.drawFigure(anim: ExerciseAnimation, time: Float, trails: List<List<Offset>>) {
    val pose = anim.poseAt(time)
    val solved = solve(pose, anim.view)
    val closeup = anim.view == View.HAND_CLOSEUP
    val side = anim.view == View.SIDE
    val frame = frameOf(anim)
    val s = minOf(size.width * 0.84f / frame.width, size.height * 0.84f / frame.height) // px per head: the loop's box fits the canvas with 8% padding
    val origin = center - frame.center * s // the same transform every frame: no zoom jitter
    val gripSide = (anim.dumbbells.firstOrNull()?.bone ?: Bone.HAND_R).name.takeLast(1)
    fun px(p: Offset) = origin + p * s
    val breath = anim.breathAt(time)
    val effort = anim.effortAt(time)
    // Breathing: shoulders (and the arms they carry) rise and widen ~1% at the top of each breath.
    val j = solved.mapValues { (joint, p) ->
        val k = when { joint.name.endsWith("_R") && joint.ordinal <= Joint.HAND_R.ordinal -> -1f; joint.name.endsWith("_L") && joint.ordinal <= Joint.HAND_L.ordinal -> 1f; else -> 0f }
        px(p + Offset(if (side) 0f else 0.012f * k, -0.025f * kotlin.math.abs(k)) * breath)
    }
    val floorY = origin.y + FLOOR * s
    val topY = if (closeup) origin.y + frame.top * s else j.getValue(Joint.NECK).y
    val botY = if (closeup) origin.y + frame.bottom * s else floorY

    // Glow, floor and its shadow; both stretch under the body's length, so a lying figure gets a long floor.
    val glowAt = if (closeup) center else px(Offset(0f, -1f))
    drawCircle(Brush.radialGradient(listOf(Palette.Violet.copy(alpha = 0.55f), Color.Transparent), glowAt, 4.6f * s), 4.6f * s, glowAt)
    if (!closeup) {
        val xs = listOf(Joint.PELVIS, Joint.NECK, Joint.HEAD, Joint.ANKLE_R, Joint.ANKLE_L).map { solved.getValue(it).x }
        val cx = origin.x + (xs.min() + xs.max()) / 2 * s; val half = maxOf(1.6f, (xs.max() - xs.min()) / 2 + 0.6f) * s
        val line = maxOf(3.4f * s, half + 1.8f * s)
        drawOval(Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.6f), Color.Transparent), Offset(cx, floorY), half),
            Offset(cx - half, floorY - 0.28f * s), Size(2 * half, 0.56f * s))
        drawLine(Brush.horizontalGradient(listOf(Color.Transparent, Palette.Border, Palette.Border, Color.Transparent), cx - line, cx + line),
            Offset(cx - line, floorY), Offset(cx + line, floorY), 0.035f * s)
    }
    for (prop in anim.props) { if (prop is WallPad) wallPad(prop, ::px, s); if (prop is Box) box(prop, ::px, s) }

    for (path in trails) drawPath(
        Path().apply { path.forEachIndexed { i, p -> px(p).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } } },
        Palette.Gold.copy(alpha = 0.14f), style = Stroke(0.045f * s, cap = StrokeCap.Round),
    )

    // Body parts as paths, grouped into chains that read as one piece (an arm, the core) and layered near / far.
    fun bonePath(b: Bone) = j.getValue(b.from).let { a -> val e = j.getValue(b.to); limbPath(a, e, profiles[b] ?: profiles.getValue(b.mirror), lateral(b, (e - a).unit(), side), s) }
    val headUp = dir(pose[Bone.HEAD] ?: 0f) // from the angle, not the joints: a foreshortened (bowed) head stays upright
    val head = if (side) sideHeadPath(j.getValue(Joint.HEAD), headUp, s) else headPath(j.getValue(Joint.HEAD), headUp, s)
    val bend = pose[Bend(Bone.SPINE)] ?: 0f
    // The close-up shows the gripping arm only: no torso, head or legs bleed in from the edges.
    val core = mutableListOf<Path>()
    if (!closeup) core += if (side) sideTorsoPath(j, s, breath, bend, pose[BellyIn] ?: 0f) else torsoPath(j, s, breath, bend)
    // A head hanging toward us (Fore > 1, below the shoulders) is its own outlined piece in front of the chest, with no neck.
    val bowed = (pose[Fore(Bone.HEAD)] ?: 0f) > 1f
    if (!bowed && !closeup) core += listOf(head, limbPath(j.getValue(Joint.NECK) - headUp * (0.15f * s), j.getValue(Joint.NECK) + headUp * (0.42f * s), neckProf, headUp.normal(), s))
    val chains = mutableListOf<Pair<Boolean, MutableList<Path>>>() // (far, paths); the core is chains[0]
    if (core.isNotEmpty()) chains += false to core
    if (bowed && !closeup) chains += false to mutableListOf(head)
    for (side in listOf("R", "L")) {
        if (closeup && side != gripSide) continue
        val legs = listOf("THIGH_", "SHIN_", "FOOT_").map { Bone.valueOf(it + side) }
        val arms = listOf("UPPER_ARM_", "FOREARM_", "HAND_").map { Bone.valueOf(it + side) }
        if (closeup) Unit else if (legs.first() in anim.far) chains += true to legs.map(::bonePath).toMutableList() else core += legs.map(::bonePath)
        chains += (arms.first() in anim.far) to arms.let { if (closeup) it.drop(1) else it }.map(::bonePath).toMutableList() // close-up: forearm and hand only
    }
    val gradA = if (closeup) px(frame.topLeft) else px(Offset(-2.6f, -4.4f)); val gradB = if (closeup) px(frame.bottomRight) else px(Offset(2.6f, 3.8f))
    val grad = Brush.linearGradient(listOf(GoldHi, GoldMid, GoldLo), gradA, gradB)
    val gradFar = Brush.linearGradient(listOf(GoldHi.dim(0.7f), GoldMid.dim(0.7f), GoldLo.dim(0.7f)), gradA, gradB)
    val shoulders = Path().apply {
        for (sh in listOf(Joint.SHOULDER_R, Joint.SHOULDER_L)) j.getValue(sh).let { addOval(androidx.compose.ui.geometry.Rect(it, 0.5f * s)) }
    }

    for (far in listOf(true, false)) {
        val layer = chains.filter { it.first == far }.map { union(it.second) }
        if (layer.isEmpty()) continue
        val sil = union(layer)
        val bells = anim.dumbbells.let { if (closeup) it.take(1) else it }.filter { (it.bone in anim.far) == far }
        for (d in bells) dumbbellBack(d, j, s, pose)
        drawPath(sil, if (far) gradFar else grad)
        clipPath(sil) {
            // Working-muscle glow, rising and falling with effort.
            if (!far && effort > 0f) for (g in anim.glow) glow(g, j, s, effort, side, bend = bend)
            // Shadow side: each chain minus itself shifted up-left leaves a band on its lower-right edge; cross-hatch it.
            val shade = union(layer.map { minus(it, it.shifted(Offset(-0.16f * s, -0.11f * s))) })
            clipPath(shade) { hatch(sil, s, if (far) 0.5f else 1f) }
            // Rim light on the lit upper-left edges, strongest at the shoulders.
            val rim = union(layer.map { minus(it, it.shifted(Offset(0.035f * s, 0.045f * s))) })
            drawPath(rim, Brush.verticalGradient(listOf(Ivory.copy(alpha = 0.75f), Ivory.copy(alpha = 0.3f), Ivory.copy(alpha = 0.12f)), topY, botY))
            // The torso lines are front-view anatomy (sternum, pecs, abs); a profile, or a torso hinged toward us (the chest
            // faces the floor), keeps only the limb lines.
            val chest = !side && foreK(j, Bone.SPINE, s) > 0.8f
            for (c in contours) if ((c.bone in anim.far) == far && (chest || c.bone != Bone.SPINE)) contour(c, j, s, side, bend)
            // Where a limb lies over another chain, carve its edge so the two stay readable (not at the shoulder seam).
            if (layer.size > 1) for ((i, p) in layer.withIndex()) if (i > 0 || far) {
                val under = minus(union(layer.filterIndexed { k, _ -> k != i }), shoulders)
                clipPath(under) { drawPath(p, Bronze.copy(alpha = 0.9f), style = Stroke(0.02f * s)) }
            }
        }
        drawPath(sil, Bronze, style = Stroke(0.02f * s))
        if (!far && effort > 0f) for (g in anim.glow) glow(g, j, s, effort * 0.22f, side, bloom = 1.5f, bend = bend) // soft spill past the edge
        for (d in bells) dumbbellFront(d, j, s, pose)
        if (!far) for (prop in anim.props) if (prop is PilatesRing) pilatesRing(prop, j, s)
    }
    if (!closeup) halo(j.getValue(Joint.HEAD), headUp, s)
}

private fun DrawScope.glow(g: Glow, j: Map<Joint, Offset>, s: Float, effort: Float, side: Boolean, bloom: Float = 1f, bend: Float = 0f) {
    val a = j.getValue(g.bone.from); val u = (j.getValue(g.bone.to) - a).unit()
    val c = (a + u * (g.along * s * foreK(j, g.bone, s)) + lateral(g.bone, u, side) * (g.across * s)).let { if (g.bone == Bone.SPINE) bow(j, bend, it) else it }
    val r = g.radius * s * bloom
    drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.9f * effort), GlowGold.copy(alpha = 0.6f * effort), Color.Transparent), c, r), r, c)
}

private fun DrawScope.hatch(sil: Path, s: Float, k: Float) {
    val b = sil.getBounds(); val step = 0.07f * s; val w = 0.009f * s
    var x = b.left - b.height
    while (x < b.right) {
        drawLine(BronzeLine.copy(alpha = 0.55f * k), Offset(x, b.bottom), Offset(x + b.height, b.top), w) // "/"
        drawLine(BronzeLine.copy(alpha = 0.35f * k), Offset(x, b.top), Offset(x + b.height, b.bottom), w) // "\"
        x += step
    }
}

private fun DrawScope.contour(c: Contour, j: Map<Joint, Offset>, s: Float, side: Boolean, bend: Float) {
    val a = j.getValue(c.bone.from); val u = (j.getValue(c.bone.to) - a).unit(); val n = lateral(c.bone, u, side); val fk = foreK(j, c.bone, s)
    fun p(q: Pair<Float, Float>) = (a + u * (q.first * s * fk) + n * (q.second * s)).let { if (c.bone == Bone.SPINE) bow(j, bend, it) else it }
    val p0 = p(c.p0); val k = p(c.c); val p1 = p(c.p1)
    drawPath(Path().apply { moveTo(p0.x, p0.y); quadraticTo(k.x, k.y, p1.x, p1.y) }, BronzeLine.copy(alpha = 0.8f),
        style = Stroke(0.014f * s, cap = StrokeCap.Round))
}

/** The small halo: a thin gold ring floating above the head, tilted with it; a lying head keeps it close and small, off the floor. */
private fun DrawScope.halo(c: Offset, up: Offset, s: Float) {
    val deg = Math.toDegrees(atan2(up.x, -up.y).toDouble()).toFloat()
    val flat = ((kotlin.math.abs(up.x) - 0.75f) * 4f).coerceIn(0f, 1f) // 0 = head within ~50° of upright, 1 = head level (lying)
    rotate(deg, c) {
        val w = (0.62f - 0.17f * flat) * s; val h = 0.16f * s; val y = c.y - (0.82f - 0.12f * flat) * s
        drawOval(Palette.Gold.copy(alpha = 0.25f), Offset(c.x - w, y - h), Size(2 * w, 2 * h), style = Stroke(0.07f * s))
        drawOval(GoldHi.copy(alpha = 0.85f), Offset(c.x - w, y - h), Size(2 * w, 2 * h), style = Stroke(0.025f * s))
    }
}

private class Bell(val grip: Offset, val axis: Offset, val k: Float)
private fun bell(d: Dumbbell, j: Map<Joint, Offset>, s: Float, pose: Pose): Bell {
    val to = j.getValue(d.bone.to); val bd = to - j.getValue(d.bone.from)
    val boneDeg = Math.toDegrees(atan2(bd.x, bd.y).toDouble()).toFloat()
    var axis = dir(d.angle + if (d.relative) boneDeg else 0f) * (d.reach / 2 * s)
    // Turning the grip swings the handle from its declared direction through "across the fist, in our plane".
    var behind = false; var twisted = false // past edge-on the declared near plate is the far one: keep drawing whichever plate faces us in front
    pose[Twist(d.bone)]?.let { t -> val r = t * PI.toFloat() / 180; axis = axis * cos(r) + dir(boneDeg + 90f) * (HANDLE / 2 * s * sin(r)); behind = cos(r) < 0f; twisted = true }
    val grip0 = to - bd.unit() * (d.bone.length / 2 * s) - axis * d.hold
    val reach = axis.getDistance() / (HANDLE / 2 * s)
    // Gripped half a fist short of the bone's end: the middle of a closed hand, the fingertips of an opened one (Fore < 0).
    return Bell(grip0, if (behind) -axis else axis, sqrt(1f - reach.coerceAtMost(if (twisted) 0.937f else 0.95f) /* twisted plates keep >= 35% width */.let { r -> r * r }))
}

/** Far plate and handle: drawn before the body, so the hand closes over the handle. */
private fun DrawScope.dumbbellBack(d: Dumbbell, j: Map<Joint, Offset>, s: Float, pose: Pose) = bell(d, j, s, pose).run {
    plate(grip - axis, axis, k, s)
    drawLine(LilacDark, grip - axis, grip + axis, 0.12f * s, StrokeCap.Round)
    drawLine(Lilac, grip - axis, grip + axis, 0.075f * s, StrokeCap.Round)
}

private fun DrawScope.dumbbellFront(d: Dumbbell, j: Map<Joint, Offset>, s: Float, pose: Pose) = bell(d, j, s, pose).run { plate(grip + axis, axis, k, s) }

/** One dumbbell plate seen at an angle: an ellipse across the handle axis, with a rim, a lit edge and a hub. */
private fun DrawScope.plate(c: Offset, axis: Offset, k: Float, s: Float) {
    val r = 0.27f * s
    val deg = Math.toDegrees(atan2(axis.y, axis.x).toDouble()).toFloat() + 90f
    rotate(deg, c) {
        val tl = Offset(c.x - r, c.y - r * k); val sz = Size(2 * r, 2 * r * k)
        drawOval(Brush.linearGradient(listOf(LilacLight, Lilac, LilacDark), tl, tl + Offset(sz.width, sz.height)), tl, sz)
        drawOval(LilacDark, Offset(c.x - r * 0.62f, c.y - r * k * 0.62f), Size(r * 1.24f, r * k * 1.24f), style = Stroke(0.018f * s))
        drawOval(LilacDark, Offset(c.x - r * 0.2f, c.y - r * k * 0.2f), Size(r * 0.4f, r * k * 0.4f))
        drawOval(LilacDark, tl, sz, style = Stroke(0.03f * s))
    }
}

// shortcut: props are minimal placeholders (flat shapes in the house colours); give them engraving when a batch uses them.
private fun DrawScope.wallPad(w: WallPad, px: (Offset) -> Offset, s: Float) {
    val top = px(Offset(w.x, -4.4f)); val bottom = px(Offset(w.x, FLOOR))
    drawLine(Palette.Border, top, bottom, 0.035f * s)
    val c = px(Offset(w.x, w.y)); val half = Size(w.w * s, w.h * s)
    drawRoundRect(Lilac, Offset(c.x - half.width, c.y - half.height / 2), Size(half.width, half.height), CornerRadius(0.1f * s))
    drawRoundRect(LilacDark, Offset(c.x - half.width, c.y - half.height / 2), Size(half.width, half.height), CornerRadius(0.1f * s), style = Stroke(0.025f * s))
}

private fun DrawScope.box(b: Box, px: (Offset) -> Offset, s: Float) {
    val tl = px(Offset(b.x, b.y)); val size = Size(b.w * s, b.h * s)
    drawRoundRect(LilacDark, tl, size, CornerRadius(0.05f * s))
    drawRoundRect(GoldMid, tl, size, CornerRadius(0.05f * s), style = Stroke(0.03f * s))
}

private fun DrawScope.pilatesRing(r: PilatesRing, j: Map<Joint, Offset>, s: Float) {
    val a = (j.getValue(r.a.from) + j.getValue(r.a.to)) / 2f; val b = (j.getValue(r.b.from) + j.getValue(r.b.to)) / 2f
    val c = (a + b) / 2f; val rad = (b - a).getDistance() / 2f
    drawCircle(Bronze, rad, c, style = Stroke(0.08f * s))
    drawCircle(GoldMid, rad, c, style = Stroke(0.05f * s))
    for (h in listOf(a, b)) drawCircle(Lilac, 0.12f * s, h)
}
