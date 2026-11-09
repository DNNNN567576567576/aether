package com.mushka.aether.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.mushka.aether.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class Mood { Idle, Happy, Sleep, Tired }
enum class ReactionKind { FistBump, Shake }

/** Give a new [id] each time so the same reaction can fire again. */
data class MascotReaction(val kind: ReactionKind, val id: Int)

// Head position in angel.webp, as fractions of the image (measured on the processed 353x640 art).
private const val HEAD_X = 0.508f
private const val HEAD_Y = 0.155f
private const val HEAD_W = 0.21f           // hair width / image width
private val NimbusGold = Color(0xFFCDA349)

/**
 * The app's pet: a six-winged angel with a flat gold nimbus behind its head, an optional violet aura
 * and a floor shadow. Idle breathes; Happy flares the nimbus and rises; Sleep is dim and slow (a tap brightens it briefly);
 * Tired is dim, lowered and heavy. [reaction] and taps flare the nimbus.
 * The footprint is 46 x 73 units of [scale] device pixels, with the angel fitted bottom-centered.
 */
@Composable
fun Mascot(
    scale: Int,
    modifier: Modifier = Modifier,
    aura: Boolean = true,
    mood: Mood = Mood.Idle,
    reaction: MascotReaction? = null,
    tappable: Boolean = true,
) {
    val angel = ImageBitmap.imageResource(R.drawable.angel)
    val flare = remember { Animatable(0f) }   // nimbus flare burst 0..1..0
    val rise = remember { Animatable(0f) }    // small lift during a burst
    val sway = remember { Animatable(0f) }    // -1..1 horizontal sway
    var awake by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current

    fun burst() {
        scope.launch { flare.animateTo(1f, tween(120)); flare.animateTo(0f, tween(480, easing = FastOutSlowInEasing)) }
        scope.launch { rise.animateTo(1f, tween(150)); rise.animateTo(0f, tween(450, easing = FastOutSlowInEasing)) }
    }
    LaunchedEffect(reaction?.id) {
        val r = reaction ?: return@LaunchedEffect
        if (mood != Mood.Idle) return@LaunchedEffect
        when (r.kind) {
            ReactionKind.FistBump -> burst()
            ReactionKind.Shake -> {
                repeat(2) { sway.animateTo(-1f, tween(110)); sway.animateTo(1f, tween(110)) }
                sway.animateTo(0f, tween(110))
            }
        }
    }

    val m = if (mood == Mood.Sleep && awake) Mood.Idle else mood   // a tap brightens the sleeper for a moment
    val glow by animateFloatAsState(when (m) { Mood.Happy -> 1f; Mood.Idle -> 0.75f; Mood.Tired -> 0.5f; Mood.Sleep -> 0.3f }, tween(500), label = "glow")
    val dim by animateFloatAsState(when (m) { Mood.Sleep -> 0.6f; Mood.Tired -> 0.85f; else -> 1f }, tween(500), label = "dim")
    val nimbusSize by animateFloatAsState(if (m == Mood.Happy) 1.15f else 1f, tween(500), label = "nimbusSize")
    val lift by animateFloatAsState(when (m) { Mood.Happy -> 4f; Mood.Tired -> -3f; else -> 0f }, tween(600, easing = FastOutSlowInEasing), label = "lift")

    val breathe by rememberInfiniteTransition(label = "breathe").animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(when (m) { Mood.Sleep -> 6500; Mood.Tired -> 5200; else -> 4000 }, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breathe",
    )
    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        0f, 1f, infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulse",
    )

    val density = LocalDensity.current
    val w = with(density) { (46 * scale).toDp() }
    val h = with(density) { (73 * scale).toDp() }
    val angelH = with(density) { (71 * scale).toDp() }
    val angelW = angelH * (angel.width.toFloat() / angel.height)
    val dimFilter = remember(dim) { ColorFilter.colorMatrix(ColorMatrix().apply { setToScale(dim, dim, dim, 1f) }) }

    Box(
        modifier.size(w, h).drawBehind {
            if (aura) drawCircle(
                Brush.radialGradient(listOf(Palette.Glow.copy(alpha = (if (mood == Mood.Sleep) 0.14f else 0.30f) + 0.18f * breathe), Color.Transparent), center, size.width * 1.25f),
                radius = size.width * 1.25f,
            )
        }.then(
            if (!tappable) Modifier else Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                burst()
                if (mood == Mood.Sleep) scope.launch { awake = true; delay(1500); awake = false }
            },
        ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Canvas(Modifier.size(w * 0.5f, with(density) { (scale * 2).toDp() })) {
            drawOval(Color.Black.copy(alpha = 0.4f), size = Size(size.width * (1f - 0.1f * rise.value), size.height))
        }
        Box(
            Modifier.size(angelW, angelH).graphicsLayer {
                scaleY = 1f + (if (m == Mood.Tired) 0.02f else 0.015f) * breathe
                transformOrigin = TransformOrigin(0.5f, 1f)
                translationY = -(lift + 3f * rise.value).dp.toPx()
                translationX = sway.value * 2.dp.toPx()
            },
        ) {
            Canvas(Modifier.matchParentSize()) {   // nimbus: flat gold disc and two rings, behind the head
                val d = size.width * HEAD_W * 2.4f * nimbusSize * (1f + 0.12f * flare.value)
                val c = Offset(size.width * HEAD_X, size.height * HEAD_Y)
                val k = glow / 0.75f * (0.92f + 0.16f * pulse) + 0.8f * flare.value   // 1 = idle
                val sw = (1.6.dp.toPx() * size.width / 123.dp.toPx()).coerceAtLeast(1.3f)
                val r = d / 2
                drawCircle(Brush.radialGradient(listOf(NimbusGold.copy(alpha = (0.12f * k).coerceAtMost(0.4f)), Color.Transparent), c, r * 1.2f), r * 1.2f, c)
                drawCircle(Brush.radialGradient(listOf(NimbusGold.copy(alpha = (0.40f * k).coerceAtMost(0.7f)), NimbusGold.copy(alpha = (0.22f * k).coerceAtMost(0.5f))), c, r), r, c)
                drawCircle(NimbusGold.copy(alpha = k.coerceIn(0f, 1f)), r - sw / 2, c, style = Stroke(sw))
                drawCircle(NimbusGold.copy(alpha = (0.6f * k).coerceIn(0f, 1f)), d * 0.43f, c, style = Stroke(sw * 0.6f))
            }
            Image(angel, null, Modifier.matchParentSize(), colorFilter = dimFilter, filterQuality = FilterQuality.High)
        }
    }
}
