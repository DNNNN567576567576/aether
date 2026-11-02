package com.mushka.aether.ui

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/** Phone tilt in -1..1 on both axes, smoothed; read it inside draw lambdas so tilting only redraws, never recomposes. */
@Composable
fun rememberTilt(): State<Offset> {
    val ctx = LocalContext.current
    val tilt = remember { mutableStateOf(Offset.Zero) }
    DisposableEffect(Unit) {
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                val x = (-e.values[0] / 6f).coerceIn(-1f, 1f)
                val y = (e.values[1] / 9f - 0.9f).coerceIn(-1f, 1f)
                tilt.value = Offset(tilt.value.x * 0.92f + x * 0.08f, tilt.value.y * 0.92f + y * 0.08f)
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) {}
        }
        if (sensor != null) sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm?.unregisterListener(listener) }
    }
    return tilt
}

private val brickColors = listOf(Color(0xFF2B1352), Color(0xFF33175F), Color(0xFF3A1B6B), Color(0xFF26104A), Color(0xFF301558))

private fun DrawScope.brickWall(shift: Offset) {
    val bw = 34.dp.toPx(); val bh = 17.dp.toPx(); val gap = 2.dp.toPx()
    val rows = (size.height / bh).toInt() + 3
    val cols = (size.width / bw).toInt() + 3
    for (r in -1 until rows) {
        val off = if (r % 2 == 0) 0f else bw / 2f
        for (c in -1 until cols) {
            val h = ((r * 73856093) xor (c * 19349663)).let { it * it }.ushr(8)
            val color = brickColors[h % brickColors.size]
            val x = c * bw + off + shift.x
            val y = r * bh + shift.y
            drawRect(color.copy(alpha = 0.55f), Offset(x, y), Size(bw - gap, bh - gap))
            drawRect(Color.White.copy(alpha = 0.035f), Offset(x, y), Size(bw - gap, 2.dp.toPx())) // lit top edge
        }
    }
}

/** A wall torch: iron bracket, banded handle, a bowl, and an enchanted violet flame that sways and flickers. [phase] runs 0..1 every few seconds. */
private fun DrawScope.torch(cx: Float, cy: Float, phase: Float, seed: Int) {
    val cell = 5.dp.toPx()
    val tt = (phase * 2 * PI).toFloat()
    val flick = 0.82f + 0.18f * sin(tt * 3 + seed) * cos(tt * 5 + seed * 2f)
    // light spilled on the wall: a wide soft glow and a hot core right around the flame
    drawCircle(Brush.radialGradient(listOf(Color(0xFFB378FF).copy(alpha = 0.40f * flick), Color(0xFF7A3CFF).copy(alpha = 0.14f * flick), Color.Transparent), Offset(cx, cy - cell * 5), size.width * 0.78f * flick), size.width * 0.78f * flick, Offset(cx, cy - cell * 5))
    drawCircle(Brush.radialGradient(listOf(Color(0xFFE4C8FF).copy(alpha = 0.45f * flick), Color.Transparent), Offset(cx, cy - cell * 5), cell * 9f), cell * 9f, Offset(cx, cy - cell * 5))

    val ink = Color(0xFF05020A); val dark = Color(0xFF2A1F40); val iron = Color(0xFF4A3A66); val light = Color(0xFF7C6AA0)
    fun px(x: Int, y: Int, w: Int, h: Int, c: Color) = drawRect(c, Offset(cx + x * cell, cy + y * cell), Size(w * cell, h * cell))
    // wall bracket with rivets
    px(-4, 9, 9, 4, ink); px(-3, 10, 7, 2, iron); px(-3, 10, 7, 1, light); px(-2, 11, 1, 1, ink); px(2, 11, 1, 1, ink)
    // handle with metal bands
    px(-2, 2, 5, 14, ink); px(-1, 3, 3, 12, dark); px(-1, 3, 1, 12, iron)
    for (y in intArrayOf(5, 9, 13)) { px(-2, y, 5, 1, ink); px(-1, y, 3, 1, light) }
    // bowl: wide rim, tapering down
    px(-5, 0, 11, 2, ink); px(-4, 0, 9, 1, light); px(-4, 1, 9, 1, iron)
    px(-4, 2, 9, 1, ink); px(-3, 2, 7, 1, dark)
    // flame: a teardrop built row by row; each frame flickers in height, width and lean
    val rows = (11 + 2 * sin(tt * 4 + seed)).toInt().coerceIn(9, 13)
    for (r in 0 until rows) {
        val t = r / (rows - 1f)                                   // 0 at the bowl, 1 at the tip
        val wob = 1f + 0.22f * sin(tt * 6 + r * 0.9f + seed)
        val half = (4.4f * (1f - t).coerceAtLeast(0f).let { Math.pow(it.toDouble(), 0.65).toFloat() } * wob).roundToInt().coerceAtLeast(if (r == rows - 1) 0 else 1)
        val lean = (sin(tt * 2 + seed * 1.7f) * 2.2f * t * t + sin(tt * 7 + r) * 0.6f * t).roundToInt()
        val y = -1 - r
        px(-half + lean - 1, y, half * 2 + 3, 1, Color(0xFF05020A).copy(alpha = 0f))
        px(-half + lean, y, half * 2 + 1, 1, Color(0xFF7A3CFF))                                  // outer violet
        if (half >= 2) px(-half + 1 + lean, y, half * 2 - 1, 1, Color(0xFFB378FF))               // middle
        if (half >= 3 && t < 0.72f) px(-half + 2 + lean, y, half * 2 - 3, 1, Color(0xFFE4C8FF))  // hot core
        if (half >= 3 && t < 0.4f) px(-half + 3 + lean, y, half * 2 - 5, 1, Color.White)
    }
}
/** The dungeon: brick wall (slow parallax), purple-flame torches on both sides and rising embers. */
@Composable
fun DungeonBackdrop(tilt: State<Offset>, modifier: Modifier = Modifier) {
    val phase by rememberInfiniteTransition(label = "dungeon").animateFloat(0f, 1f, infiniteRepeatable(tween(6000, easing = LinearEasing)), label = "dungeon")
    val embers = remember { val r = Random(3); List(26) { floatArrayOf(r.nextFloat(), r.nextFloat(), 0.4f + r.nextFloat() * 0.8f, r.nextFloat(), if (r.nextBoolean()) 0f else 1f) } }
    Canvas(modifier.fillMaxSize()) {
        val t = tilt.value
        brickWall(Offset(-t.x * 10.dp.toPx(), -t.y * 8.dp.toPx()))
        torch(size.width * 0.075f - t.x * 22.dp.toPx(), size.height * 0.30f - t.y * 14.dp.toPx(), phase, 0)
        torch(size.width * 0.925f - t.x * 22.dp.toPx(), size.height * 0.30f - t.y * 14.dp.toPx(), phase, 2)
        val cell = 3.dp.toPx()
        embers.forEach { (x, y0, speed, jitter, side) ->
            val p = (y0 + phase * speed * 3f) % 1f
            val fromTorch = jitter < 0.55f
            val bx = if (fromTorch) (if (side == 0f) size.width * 0.075f else size.width * 0.925f) + sin((p * 6 + jitter * 9).toFloat()) * 14.dp.toPx() else x * size.width
            val by = if (fromTorch) size.height * 0.30f - p * size.height * 0.28f else size.height * (1f - p * 0.9f)
            val a = (sin(p * PI).toFloat()).coerceIn(0f, 1f) * 0.85f
            drawRect(
                (if (jitter > 0.8f) Color(0xFFFF6FB5) else Color(0xFFD6AAFF)).copy(alpha = a),
                Offset(floor((bx - t.x * 24.dp.toPx()) / cell) * cell, floor(by / cell) * cell), Size(cell, cell),
            )
        }
    }
}

/** Plays once when the app opens: a swirling pixel portal, and the pet scales up out of it. Returns the pet's scale. */
object Intro { var played = false }

@Composable
fun rememberIntroProgress(): State<Float> {
    val p = remember { Animatable(if (Intro.played) 1f else 0f) }
    LaunchedEffect(Unit) { if (!Intro.played) { Intro.played = true; p.animateTo(1f, tween(1900, easing = LinearEasing)) } }
    return remember { derivedStateOf { p.value } }
}

fun DrawScope.portal(center: Offset, progress: Float) {
    if (progress >= 0.98f) return
    val open = (progress / 0.25f).coerceIn(0f, 1f)                         // ring grows in
    val close = ((progress - 0.72f) / 0.28f).coerceIn(0f, 1f)               // then fades away
    val r = size.width * 0.34f * FastOutSlowInEasing.transform(open) * (1f - 0.25f * close)
    val a = (1f - close)
    if (r < 2f || a <= 0f) return
    val cell = 6.dp.toPx()
    drawCircle(Brush.radialGradient(listOf(Color(0xFF05020A).copy(alpha = 0.9f * a), Color(0xFF7A3CFF).copy(alpha = 0.55f * a), Color.Transparent), center, r * 1.35f), r * 1.35f, center)
    for (ring in 0..2) {
        val rr = r * (1f - ring * 0.22f)
        val n = 26 - ring * 5
        for (i in 0 until n) {
            val ang = 2 * PI * i / n + progress * (7 - ring * 3) * (if (ring == 1) -1 else 1)
            val lit = ((i + (progress * 18).toInt()) % 3 != 0)
            if (!lit) continue
            val c = if (ring == 0) Color(0xFFE4C8FF) else if (ring == 1) Color(0xFFB378FF) else Color(0xFF7A3CFF)
            val x = center.x + (rr * cos(ang)).toFloat(); val y = center.y + (rr * 0.8f * sin(ang)).toFloat()
            drawRect(c.copy(alpha = a), Offset(floor(x / cell) * cell, floor(y / cell) * cell), Size(cell, cell))
        }
    }
}

/** Scale for the pet during the intro: nothing until the portal is open, then a bouncy pop. */
fun introScale(progress: Float): Float {
    val t = ((progress - 0.28f) / 0.34f).coerceIn(0f, 1f)
    if (t <= 0f) return 0f
    val s = 1f - kotlin.math.exp(-6f * t) * cos(11f * t)                   // damped overshoot
    return s.coerceAtLeast(0f)
}

/** A cover of dark violet blocks that dissolves away at random, drawn over a screen that just appeared. */
@Composable
fun PixelDissolve(key: Any?, modifier: Modifier = Modifier) {
    val p = remember(key) { Animatable(1f) }
    LaunchedEffect(key) { p.animateTo(0f, tween(520, easing = LinearEasing)) }
    val thresholds = remember { val r = Random(9); FloatArray(14 * 32) { r.nextFloat() } }
    if (p.value <= 0.001f) return
    Canvas(modifier.fillMaxSize()) {
        val cols = 14; val rows = 32
        val bw = size.width / cols; val bh = size.height / rows
        for (r in 0 until rows) for (c in 0 until cols) {
            if (thresholds[r * cols + c] < p.value) drawRect(Color(0xFF12061F), Offset(c * bw, r * bh), Size(bw + 1f, bh + 1f))
        }
    }
}
