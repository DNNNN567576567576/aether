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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.mushka.aether.ui.Palette
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Code-drawn exercise demos: a skeleton of fixed-length bones posed by angles, keyframed over a loop and painted in
 * the app's gold-on-violet style. Exercises are pure data (FigurePoses.kt); this file is the engine and the painter.
 *
 * Units: one head height = 1, the figure is ~7.5 tall, y grows downward, origin at the pelvis.
 * Angles: degrees, absolute (not relative to the parent bone): 0 = straight down, 90 = toward screen right, 180 = up.
 * Absolute angles keep pose data readable ("upper arm at -90 = horizontal"). Bones never stretch because joint
 * positions are always rebuilt from the fixed lengths, whatever the angles are.
 */

enum class View { FRONT, SIDE }

enum class Joint {
    PELVIS, NECK, HEAD,
    SHOULDER_R, ELBOW_R, WRIST_R, HAND_R, SHOULDER_L, ELBOW_L, WRIST_L, HAND_L,
    HIP_R, KNEE_R, ANKLE_R, TOE_R, HIP_L, KNEE_L, ANKLE_L, TOE_L,
}

/** Bones in parent-first order. R = the figure's right (screen left in FRONT view). r0/r1: half-width at each end. */
enum class Bone(val from: Joint, val to: Joint, val length: Float, val r0: Float = 0f, val r1: Float = 0f) {
    SPINE(Joint.PELVIS, Joint.NECK, 2.55f), // drawn as the torso shape
    HEAD(Joint.NECK, Joint.HEAD, 0.85f, 0.15f, 0.13f),
    CLAVICLE_R(Joint.NECK, Joint.SHOULDER_R, 0.82f),
    UPPER_ARM_R(Joint.SHOULDER_R, Joint.ELBOW_R, 1.55f, 0.19f, 0.125f),
    FOREARM_R(Joint.ELBOW_R, Joint.WRIST_R, 1.3f, 0.125f, 0.08f),
    HAND_R(Joint.WRIST_R, Joint.HAND_R, 0.3f, 0.1f, 0.1f),
    CLAVICLE_L(Joint.NECK, Joint.SHOULDER_L, 0.82f),
    UPPER_ARM_L(Joint.SHOULDER_L, Joint.ELBOW_L, 1.55f, 0.19f, 0.125f),
    FOREARM_L(Joint.ELBOW_L, Joint.WRIST_L, 1.3f, 0.125f, 0.08f),
    HAND_L(Joint.WRIST_L, Joint.HAND_L, 0.3f, 0.1f, 0.1f),
    PELVIS_R(Joint.PELVIS, Joint.HIP_R, 0.45f),
    THIGH_R(Joint.HIP_R, Joint.KNEE_R, 1.75f, 0.3f, 0.19f),
    SHIN_R(Joint.KNEE_R, Joint.ANKLE_R, 1.55f, 0.19f, 0.1f),
    FOOT_R(Joint.ANKLE_R, Joint.TOE_R, 0.34f, 0.1f, 0.075f),
    PELVIS_L(Joint.PELVIS, Joint.HIP_L, 0.45f),
    THIGH_L(Joint.HIP_L, Joint.KNEE_L, 1.75f, 0.3f, 0.19f),
    SHIN_L(Joint.KNEE_L, Joint.ANKLE_L, 1.55f, 0.19f, 0.1f),
    FOOT_L(Joint.ANKLE_L, Joint.TOE_L, 0.34f, 0.1f, 0.075f);

    val mirror: Bone get() = when (name.last()) { 'R' -> valueOf(name.dropLast(1) + "L"); 'L' -> valueOf(name.dropLast(1) + "R"); else -> this }
}

typealias Pose = Map<Bone, Float>

val EaseInOut: (Float) -> Float = { 0.5f - 0.5f * cos(PI.toFloat() * it) }
/** Halves of EaseInOut: chaining EaseIn then EaseOut through a midpoint key keeps the motion one smooth sweep. */
val EaseIn: (Float) -> Float = { 1f - cos(PI.toFloat() / 2 * it) }
val EaseOut: (Float) -> Float = { sin(PI.toFloat() / 2 * it) }

/** The figure reaches [pose] at [at] seconds, easing in from the previous key with [ease]. */
class Key(val at: Float, val pose: Pose, val ease: (Float) -> Float = EaseInOut)

/**
 * A dumbbell gripped at the middle of [bone]. [angle]: on-screen direction of the handle toward its near plate.
 * [reach]: on-screen handle length; shorter = pointing more toward the viewer (plates turn rounder).
 */
class Dumbbell(val bone: Bone, val angle: Float, val reach: Float = HANDLE)

class ExerciseAnimation(
    val view: View,
    val keys: List<Key>,
    val dumbbells: List<Dumbbell> = emptyList(),
    /** Bones whose grip point leaves a faint path, to show where the hands travel. */
    val trail: List<Bone> = emptyList(),
) {
    val duration = keys.last().at

    fun poseAt(time: Float): Pose {
        val t = ((time % duration) + duration) % duration
        val i = keys.indexOfLast { it.at <= t }.coerceIn(0, keys.size - 2)
        val a = keys[i]; val b = keys[i + 1]
        val f = b.ease(((t - a.at) / (b.at - a.at)).coerceIn(0f, 1f))
        return a.pose.mapValues { (bone, v) -> v + ((b.pose[bone] ?: v) - v) * f }
    }
}

private const val HANDLE = 0.62f // full dumbbell handle length, plate to plate
private const val FLOOR = 3.62f // below the pelvis, standing

fun dir(deg: Float): Offset = (deg * PI / 180).let { Offset(sin(it).toFloat(), cos(it).toFloat()) }

/** Forward kinematics: joint positions in figure units. */
fun solve(pose: Pose): Map<Joint, Offset> {
    val p = HashMap<Joint, Offset>(Joint.entries.size)
    p[Joint.PELVIS] = Offset.Zero
    for (b in Bone.entries) p[b.to] = p.getValue(b.from) + dir(pose[b] ?: 0f) * b.length
    return p
}

private fun Offset.unit() = this / getDistance().coerceAtLeast(1e-6f)
private fun Offset.normal() = Offset(-y, x)

// --- Painter ---------------------------------------------------------------------------------------------------------

private val limbRoots = setOf(Joint.SHOULDER_R, Joint.SHOULDER_L, Joint.HIP_R, Joint.HIP_L)
private val GoldLight = Color(0xFFEBD08F)
private val GoldDeep = Color(0xFF8F6A2B)
private val LilacDeep = Color(0xFF6E5699)
private val LilacMid = Color(0xFF9A82C4)

/** The looping demo, drawn to fill [modifier]'s bounds on a transparent background. */
@Composable
fun FigureDemo(anim: ExerciseAnimation, modifier: Modifier = Modifier) {
    val t by rememberInfiniteTransition(label = "figure").animateFloat(
        0f, anim.duration, infiniteRepeatable(tween((anim.duration * 1000).toInt(), easing = LinearEasing)), label = "t",
    )
    val trails = remember(anim) {
        anim.trail.map { bone -> List(121) { i -> solve(anim.poseAt(anim.duration * i / 120)).let { (it.getValue(bone.from) + it.getValue(bone.to)) / 2f } } }
    }
    Canvas(modifier) { drawFigure(anim, anim.poseAt(t), trails) } // t is read while drawing: frames redraw, no recomposition
}

private fun DrawScope.drawFigure(anim: ExerciseAnimation, pose: Pose, trails: List<List<Offset>>) {
    val s = size.height * 0.8f / 7.5f // px per head: the figure is 80% of the frame height
    val origin = Offset(size.width / 2, size.height / 2 + 0.17f * s) // pelvis, so head top..floor is centred
    fun px(p: Offset) = origin + p * s
    val j = solve(pose).mapValues { px(it.value) }
    val floorY = origin.y + FLOOR * s

    // Glow, floor and its shadow.
    drawCircle(Brush.radialGradient(listOf(Palette.Violet.copy(alpha = 0.55f), Color.Transparent), px(Offset(0f, -1f)), 4.6f * s), 4.6f * s, px(Offset(0f, -1f)))
    drawOval(Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent), Offset(origin.x, floorY), 1.6f * s),
        Offset(origin.x - 1.6f * s, floorY - 0.28f * s), Size(3.2f * s, 0.56f * s))
    drawLine(Brush.horizontalGradient(listOf(Color.Transparent, Palette.Border, Palette.Border, Color.Transparent), origin.x - 3.4f * s, origin.x + 3.4f * s),
        Offset(origin.x - 3.4f * s, floorY), Offset(origin.x + 3.4f * s, floorY), 0.035f * s)

    for (path in trails) drawPath(
        Path().apply { path.forEachIndexed { i, p -> px(p).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } } },
        Palette.Gold.copy(alpha = 0.16f), style = Stroke(0.05f * s, cap = StrokeCap.Round),
    )

    val body = Brush.verticalGradient(listOf(GoldLight, Palette.Gold, GoldDeep), origin.y - 3.9f * s, floorY)
    // shortcut: SIDE view reuses the FRONT torso outline and only dims the far (left) limbs; give it a profile torso
    // when the first side-view exercise is added.
    val side = anim.view == View.SIDE
    val order = if (side) listOf(Bone.THIGH_L, Bone.SHIN_L, Bone.FOOT_L, Bone.UPPER_ARM_L, Bone.FOREARM_L, Bone.HAND_L,
        Bone.THIGH_R, Bone.SHIN_R, Bone.FOOT_R, Bone.SPINE, Bone.HEAD, Bone.UPPER_ARM_R, Bone.FOREARM_R, Bone.HAND_R)
    else listOf(Bone.THIGH_R, Bone.SHIN_R, Bone.FOOT_R, Bone.THIGH_L, Bone.SHIN_L, Bone.FOOT_L, Bone.SPINE, Bone.HEAD,
        Bone.UPPER_ARM_R, Bone.FOREARM_R, Bone.HAND_R, Bone.UPPER_ARM_L, Bone.FOREARM_L, Bone.HAND_L)
    for (b in order) {
        val a = j.getValue(b.from); val e = j.getValue(b.to)
        val alpha = if (side && b.name.endsWith("_L")) 0.55f else 1f
        val bell = anim.dumbbells.firstOrNull { it.bone == b }
        val grip = (a + e) / 2f
        val axis = bell?.let { dir(it.angle) * (it.reach / 2 * s) }
        val plateK = bell?.let { sqrt(1f - (it.reach / HANDLE).coerceAtMost(0.95f).let { r -> r * r }) } ?: 0f
        if (bell != null) { plate(grip - axis!!, axis, plateK, s, LilacDeep); drawLine(LilacMid, grip - axis, grip + axis, 0.1f * s, StrokeCap.Round) }
        when (b) {
            Bone.SPINE -> torso(j, s, body)
            Bone.HEAD -> {
                limb(a, a + (e - a) * 0.55f, b.r0, b.r1, s, body, alpha) // neck
                head(e, pose.getValue(Bone.HEAD), s)
            }
            else -> limb(a, e, b.r0, b.r1, s, body, alpha, cut = b.from in limbRoots)
        }
        if (bell != null) plate(grip + axis!!, axis, plateK, s, Palette.Accent)
    }
}

/**
 * A tapered stroke with round ends: a thin dark cut line where a limb meets the body (so overlapping parts stay
 * readable), gold, then a soft highlight. Segments further down a limb join seamlessly ([cut] = false).
 */
private fun DrawScope.limb(a: Offset, b: Offset, r0: Float, r1: Float, s: Float, body: Brush, alpha: Float, cut: Boolean = true) {
    if (cut) capsule(a, b, (r0 + 0.04f) * s, (r1 + 0.04f) * s, SolidColor(Palette.Bg), alpha)
    capsule(a, b, r0 * s, r1 * s, body, alpha)
    val n = (b - a).unit().normal() * (minOf(r0, r1) * 0.3f * s)
    drawLine(Palette.Text.copy(alpha = 0.32f * alpha), a - n, b - n, minOf(r0, r1) * 0.45f * s, StrokeCap.Round)
}

private fun DrawScope.capsule(a: Offset, b: Offset, r0: Float, r1: Float, brush: Brush, alpha: Float) {
    val u = (b - a).unit(); val n = u.normal()
    val d = (b - a).getDistance()
    val sn = ((r0 - r1) / d).coerceIn(-0.99f, 0.99f); val cs = sqrt(1 - sn * sn)
    val v1 = n * cs + u * sn; val v2 = -n * cs + u * sn // outer tangent directions
    drawPath(Path().apply {
        (a + v1 * r0).let { moveTo(it.x, it.y) }; (b + v1 * r1).let { lineTo(it.x, it.y) }
        (b + v2 * r1).let { lineTo(it.x, it.y) }; (a + v2 * r0).let { lineTo(it.x, it.y) }; close()
    }, brush, alpha)
    drawCircle(brush, r0, a, alpha); drawCircle(brush, r1, b, alpha)
}

/** Torso: a smooth tapered outline (trapezius, shoulders, waist, hips) laid out along the spine. */
private fun DrawScope.torso(j: Map<Joint, Offset>, s: Float, body: Brush) {
    val pel = j.getValue(Joint.PELVIS); val up = (j.getValue(Joint.NECK) - pel).unit(); val n = up.normal()
    fun p(along: Float, across: Float) = pel + up * (along * s) + n * (across * s)
    val shR = j.getValue(Joint.SHOULDER_R) + up * (0.13f * s); val shL = j.getValue(Joint.SHOULDER_L) + up * (0.13f * s)
    val pts = listOf(
        p(2.45f, -0.2f), shR, p(1.8f, -0.7f), p(0.9f, -0.5f), p(0.1f, -0.64f), p(-0.2f, -0.46f), p(-0.3f, 0f),
        p(-0.2f, 0.46f), p(0.1f, 0.64f), p(0.9f, 0.5f), p(1.8f, 0.7f), shL, p(2.45f, 0.2f),
    )
    val outline = smoothClosed(pts)
    drawPath(outline, Palette.Bg, style = Stroke(0.08f * s))
    drawPath(outline, body)
    // A faint sternum line gives the torso form without detail.
    drawLine(Palette.Text.copy(alpha = 0.2f), p(2.25f, 0f), p(1.15f, 0f), 0.035f * s, StrokeCap.Round)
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

/** Ivory oval head, tilted with the neck, behind it a faint gold halo. */
private fun DrawScope.head(c: Offset, angle: Float, s: Float) {
    val tilt = angle - 180f
    rotate(-tilt, c) {
        drawOval(Palette.Gold.copy(alpha = 0.3f), Offset(c.x - 0.62f * s, c.y - 0.68f * s - 0.62f * s * 0.3f), Size(1.24f * s, 1.24f * s * 0.3f), style = Stroke(0.03f * s))
        val tl = Offset(c.x - 0.36f * s, c.y - 0.5f * s); val sz = Size(0.72f * s, 1f * s)
        drawOval(Palette.Bg, tl - Offset(0.04f * s, 0.04f * s), Size(sz.width + 0.08f * s, sz.height + 0.08f * s))
        drawOval(Brush.radialGradient(listOf(Palette.Text, Palette.Text.copy(alpha = 0.7f), Color(0xFFB9A98A)), c - Offset(0.1f * s, 0.15f * s), 0.6f * s), tl, sz)
        drawOval(Palette.Gold, tl, sz, style = Stroke(0.04f * s))
    }
}

/** One dumbbell plate seen at an angle: an ellipse across the handle axis, with a rim and hub. */
private fun DrawScope.plate(c: Offset, axis: Offset, k: Float, s: Float, color: Color) {
    val r = 0.27f * s
    val deg = Math.toDegrees(atan2(axis.y, axis.x).toDouble()).toFloat() + 90f
    rotate(deg, c) {
        val tl = Offset(c.x - r, c.y - r * k); val sz = Size(2 * r, 2 * r * k)
        drawOval(Palette.Bg, tl - Offset(0.03f * s, 0.03f * s), Size(sz.width + 0.06f * s, sz.height + 0.06f * s))
        drawOval(color, tl, sz)
        drawOval(Palette.Text.copy(alpha = 0.35f), Offset(c.x - r * 0.62f, c.y - r * k * 0.62f), Size(r * 1.24f, r * k * 1.24f), style = Stroke(0.025f * s))
    }
}
