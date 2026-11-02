package com.mushka.aether.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.mushka.aether.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

enum class Mood { Idle, Happy, Sleep, Tired }
enum class Gaze { Center, Left, Right, Up, Down }
enum class ReactionKind { FistBump, Shake, Cheer }

/** Give a new [id] each time so the same reaction can fire again. */
data class MascotReaction(val kind: ReactionKind, val id: Int)

private enum class Face { Open, LookL, LookR, LookU, LookD, Blink, Happy, Yawn, Tired }
private enum class Pose { Rest, Flex, Wave, Stretch, FistBump, Knees }

/** Top-left of the left and right hand sprites in art pixels (the imp canvas is 46 x 66). */
private fun handTargets(p: Pose, waveUp: Boolean): FloatArray = when (p) {
    // only the second value is used: the top row of the BARBELL (plates + bar, held with both hands, so it moves as one piece)
    Pose.Rest -> floatArrayOf(0f, 52f, 0f, 52f)
    Pose.Flex -> floatArrayOf(0f, 47f, 0f, 47f)                         // curl: the bar in front of the chest
    Pose.Wave -> floatArrayOf(0f, if (waveUp) 47f else 52f, 0f, 52f)    // quick repeated curls
    Pose.Stretch -> floatArrayOf(0f, 2f, 0f, 2f)                        // press overhead
    Pose.FistBump -> floatArrayOf(0f, 47f, 0f, 47f)
    Pose.Knees -> floatArrayOf(0f, 57f, 0f, 57f)                        // tired: the bar hangs low
}

/**
 * The app's pet: the pixel imp, free-standing, with a violet aura and a floor shadow. Its two hands float beside it.
 * Idle: breathes and fidgets at random (blinks, looks around, yawns and stretches, flexes, waves); [gaze] makes the eyes
 * follow something. Happy: bounces and cheers. Sleep: slow breathing with floating Zs, a tap wakes it. Tired: heavy
 * breathing with sweat. [reaction] triggers a one-off reaction. [scale] is device pixels per art pixel.
 */
@Composable
fun Mascot(
    scale: Int,
    modifier: Modifier = Modifier,
    aura: Boolean = true,
    mood: Mood = Mood.Idle,
    gaze: Gaze = Gaze.Center,
    reaction: MascotReaction? = null,
    tappable: Boolean = true,
) {
    val body = ImageBitmap.imageResource(R.drawable.imp_body)
    val faces = mapOf(
        Face.Open to body,
        Face.LookL to ImageBitmap.imageResource(R.drawable.imp_look_l), Face.LookR to ImageBitmap.imageResource(R.drawable.imp_look_r),
        Face.LookU to ImageBitmap.imageResource(R.drawable.imp_look_u), Face.LookD to ImageBitmap.imageResource(R.drawable.imp_look_d),
        Face.Blink to ImageBitmap.imageResource(R.drawable.imp_blink), Face.Happy to ImageBitmap.imageResource(R.drawable.imp_happy),
        Face.Yawn to ImageBitmap.imageResource(R.drawable.imp_yawn), Face.Tired to ImageBitmap.imageResource(R.drawable.imp_tired),
    )
    val handL = ImageBitmap.imageResource(R.drawable.hand_l)   // his ORIGINAL hands, cut from the art
    val handR = ImageBitmap.imageResource(R.drawable.hand_r)
    val plateL = ImageBitmap.imageResource(R.drawable.plate_left)
    val plateR = ImageBitmap.imageResource(R.drawable.plate_right)

    var face by remember { mutableStateOf(Face.Open) }
    var pose by remember { mutableStateOf(Pose.Rest) }
    var waveUp by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var awake by remember { mutableStateOf(false) } // a tap wakes the sleeping imp for a moment
    val hop = remember { Animatable(0f) }
    val shake = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current

    suspend fun doHop(power: Float = 1f) {
        hop.animateTo(power, tween(110, easing = FastOutSlowInEasing))
        hop.animateTo(0f, spring(dampingRatio = 0.35f, stiffness = 400f))
    }

    // Idle fidgets: every few seconds it does something different.
    LaunchedEffect(mood) {
        if (mood != Mood.Idle) return@LaunchedEffect
        while (true) {
            delay(2200L + Random.nextLong(2400))
            if (busy) continue
            busy = true
            when (Random.nextInt(8)) {
                0, 1, 2 -> { face = Face.Blink; delay(140); face = Face.Open; if (Random.nextBoolean()) { delay(130); face = Face.Blink; delay(130); face = Face.Open } }
                3 -> { face = Face.LookL; delay(650); face = Face.LookR; delay(650); face = Face.Open }
                4 -> { face = Face.Yawn; pose = Pose.Stretch; delay(1200); pose = Pose.Rest; face = Face.Blink; delay(220); face = Face.Open }
                5 -> { pose = Pose.Flex; face = Face.Happy; delay(900); pose = Pose.Rest; face = Face.Open }
                6 -> { pose = Pose.Wave; repeat(6) { waveUp = !waveUp; delay(170) }; pose = Pose.Rest }
                else -> { face = Face.LookU; delay(600); face = Face.LookD; delay(500); face = Face.Open }
            }
            busy = false
        }
    }
    // Happy: cheers with its arms up and down.
    LaunchedEffect(mood) {
        if (mood != Mood.Happy) return@LaunchedEffect
        while (true) { pose = Pose.Flex; delay(420); pose = Pose.Stretch; delay(420) }
    }
    // One-off reactions to what the user just did.
    LaunchedEffect(reaction?.id) {
        val r = reaction ?: return@LaunchedEffect
        if (mood != Mood.Idle) return@LaunchedEffect
        busy = true
        when (r.kind) {
            ReactionKind.FistBump -> { face = Face.Happy; pose = Pose.FistBump; launch { doHop(0.7f) }; delay(560); pose = Pose.Rest; face = Face.Open }
            ReactionKind.Shake -> {
                repeat(3) { face = Face.LookL; shake.animateTo(-1f, tween(70)); face = Face.LookR; shake.animateTo(1f, tween(70)) }
                shake.animateTo(0f, tween(70)); face = Face.Open
            }
            ReactionKind.Cheer -> { face = Face.Happy; pose = Pose.Flex; launch { doHop() }; delay(700); pose = Pose.Stretch; delay(500); pose = Pose.Rest; face = Face.Open }
        }
        busy = false
    }

    val bob by rememberInfiniteTransition(label = "bob").animateFloat(
        0f, 1f,
        infiniteRepeatable(
            tween(when (mood) { Mood.Happy -> 360; Mood.Sleep -> 2600; Mood.Tired -> 650; else -> 1500 }, easing = FastOutSlowInEasing), RepeatMode.Reverse,
        ),
        label = "bob",
    )
    val phase by rememberInfiniteTransition(label = "fx").animateFloat(
        0f, 1f, infiniteRepeatable(tween(4200, easing = LinearEasing)), label = "fx",
    )

    val lookFace = when (gaze) { Gaze.Left -> Face.LookL; Gaze.Right -> Face.LookR; Gaze.Up -> Face.LookU; Gaze.Down -> Face.LookD; else -> Face.Open }
    val effFace = when {
        mood == Mood.Sleep -> if (awake) Face.Open else Face.Blink
        mood == Mood.Tired -> Face.Tired
        mood == Mood.Happy -> Face.Happy
        !busy && gaze != Gaze.Center -> lookFace
        else -> face
    }
    val effPose = when (mood) { Mood.Sleep -> Pose.Rest; Mood.Tired -> Pose.Knees; else -> pose }
    val target = handTargets(effPose, waveUp)
    val lx by animateFloatAsState(target[0], tween(170, easing = FastOutSlowInEasing), label = "lx")
    val ly by animateFloatAsState(target[1], tween(170, easing = FastOutSlowInEasing), label = "ly")
    val rx by animateFloatAsState(target[2], tween(170, easing = FastOutSlowInEasing), label = "rx")
    val ry by animateFloatAsState(target[3], tween(if (effPose == Pose.Wave) 110 else 170, easing = FastOutSlowInEasing), label = "ry")

    val density = LocalDensity.current
    val w = with(density) { (body.width * scale).toDp() }
    val h = with(density) { (body.height * scale).toDp() }
    val amplitude = when (mood) { Mood.Happy -> 5; Mood.Sleep -> 1; Mood.Tired -> 1; else -> 2 }
    val lift = with(density) { (scale * (amplitude * bob + 6 * hop.value)).toDp() }
    val sway = with(density) { (shake.value * 2 * scale).toDp() }
    val room = with(density) { (scale * 7).toDp() }
    val asleep = mood == Mood.Sleep && !awake

    Box(
        modifier.size(w, h + room).drawBehind {
            if (aura) drawCircle(
                Brush.radialGradient(
                    listOf(Px.Glow.copy(alpha = (if (mood == Mood.Sleep) 0.14f else 0.30f) + 0.18f * bob), Color.Transparent), center, size.width * 1.25f,
                ),
                radius = size.width * 1.25f,
            )
        }.then(
            if (!tappable) Modifier else Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                scope.launch { doHop() }
                if (mood == Mood.Sleep) scope.launch { awake = true; delay(1500); awake = false }
                else if (mood == Mood.Idle && !busy) scope.launch { busy = true; face = Face.Happy; pose = Pose.Flex; delay(700); pose = Pose.Rest; face = Face.Open; busy = false }
            },
        ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Canvas(Modifier.size(w * 0.78f, with(density) { (scale * 2).toDp() })) {
            val air = (amplitude * bob + 6 * hop.value) / 12f
            drawOval(Color.Black.copy(alpha = (0.40f - 0.2f * air).coerceAtLeast(0.1f)), size = Size(size.width * (1f - 0.18f * air), size.height))
        }
        Box(
            Modifier.size(w, h).offset(x = sway, y = -lift).graphicsLayer {
                // sleeping: the whole body swells and settles with each breath
                if (asleep) { scaleY = 1f + 0.045f * bob; scaleX = 1f - 0.012f * bob; transformOrigin = TransformOrigin(0.5f, 1f) }
            },
        ) {
            fun DrawScope.art(img: ImageBitmap, x: Float, y: Float) = drawImage(
                img, dstOffset = IntOffset(x.roundToInt() * scale, y.roundToInt() * scale),
                dstSize = IntSize(img.width * scale, img.height * scale), filterQuality = FilterQuality.None,
            )
            // One barbell held with both hands. At rest the bar hides behind the body (plates show at his sides, as in the
            // original art). Raised, the barbell comes in front of him, a whole hand grips the bar on each side, and an arm
            // reaches from each shoulder up to its hand (the arms are drawn behind the body, so they never cover his face).
            fun DrawScope.arm(sx: Float, sy: Float, hx: Float, hy: Float) {
                val steps = (kotlin.math.abs(hy - sy) + kotlin.math.abs(hx - sx)).toInt().coerceAtLeast(1) * 2
                fun blocks(r: Int, c: Color) {
                    for (i in 0..steps) {
                        val k = i / steps.toFloat()
                        val x = (sx + (hx - sx) * k).roundToInt(); val y = (sy + (hy - sy) * k).roundToInt()
                        drawRect(c, Offset((x - r) * scale.toFloat(), (y - r) * scale.toFloat()), Size((2 * r + 1) * scale.toFloat(), (2 * r + 1) * scale.toFloat()))
                    }
                }
                blocks(2, Color(0xFF05020A)); blocks(1, Color(0xFF6E3874))
            }
            fun DrawScope.barbell() {
                val y = ly.roundToInt()
                drawRect(Color(0xFF9654E8), Offset(9f * scale, (y + 4f) * scale), Size(28f * scale, scale.toFloat()))
                drawRect(Color(0xFF763EC8), Offset(9f * scale, (y + 5f) * scale), Size(28f * scale, scale.toFloat()))
                art(plateL, 4f, y.toFloat()); art(plateR, 37f, y.toFloat())
            }
            // He always has both hands on the bar (at his sides while it hangs low), so nothing ever pops in: arms and bar
            // are drawn behind the body, the hands in front, and all of it rises and falls as one piece.
            Canvas(Modifier.fillMaxSize()) {
                if (ly < 51f) { arm(16f, 49f, 16f, ly + 3f); arm(30f, 49f, 30f, ly + 3f) }
                if (ly >= 50f) barbell()    // hanging low: the bar passes behind his body, as in the original art
            }
            Image(bitmap = faces.getValue(effFace), contentDescription = null, filterQuality = FilterQuality.None, modifier = Modifier.fillMaxSize())
            Canvas(Modifier.fillMaxSize()) {
                if (ly < 50f) barbell()     // raised: the whole barbell comes in front of him
                val y = ly.roundToInt().toFloat() - 1f; art(handL, 14f, y); art(handR, 29f, y)   // his own hands, always on the bar
            }
        }
        if (asleep) Canvas(Modifier.matchParentSize()) {
            val cell = scale.toFloat()
            val z = listOf(0 to 0, 1 to 0, 2 to 0, 2 to 1, 1 to 2, 0 to 3, 0 to 4, 1 to 4, 2 to 4) // a pixel "Z", 3 x 5 cells
            for (i in 0..2) {
                val p = (phase + i / 3f) % 1f
                val a = sin(p * PI).toFloat().coerceIn(0f, 1f)
                val px = cell * (0.55f + 0.5f * p + 0.25f * i)
                val ox = size.width * 0.70f + p * cell * 7 + i * cell * 1.5f + sin(p * 2 * PI).toFloat() * cell * 1.5f
                val oy = size.height * 0.20f - p * cell * 16
                z.forEach { (cx, cy) -> drawRect(Color(0xFFD6AAFF).copy(alpha = 0.9f * a), Offset(ox + cx * px, oy + cy * px), Size(px, px)) }
            }
        }
        if (mood == Mood.Tired) Canvas(Modifier.matchParentSize()) {
            val cell = scale.toFloat()
            val drop = listOf(1 to 0, 0 to 1, 1 to 1, 2 to 1, 0 to 2, 1 to 2, 2 to 2, 1 to 3) // a pixel sweat drop
            for (i in 0..1) {
                val p = (phase * 2 + i * 0.5f) % 1f
                val a = (1f - p).coerceIn(0f, 1f)
                val ox = cell * (36f + i * 4)
                val oy = cell * (26f + i * 4) + p * cell * 16
                drop.forEach { (cx, cy) -> drawRect(Color(0xFFBFD4FF).copy(alpha = a), Offset(ox + cx * cell, oy + cy * cell), Size(cell, cell)) }
            }
        }
    }
}

