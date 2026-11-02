package com.mushka.aether.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mushka.aether.Sfx
import com.mushka.aether.data.Exercise
import com.mushka.aether.data.SetLog
import com.mushka.aether.media.ExerciseMediaView
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.random.Random

/** A calm scene between sets: a pixel countdown ring, the imp catching its breath, and what comes next. */
@Composable
fun RestScene(leftMs: Long, totalMs: Long, next: SetLog, nextEx: Exercise?, setCount: Int, onAdd15: () -> Unit) {
    val frac = (leftMs.toFloat() / totalMs.coerceAtLeast(1)).coerceIn(0f, 1f)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("REST", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(top = 4.dp))
        Box(Modifier.size(218.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val n = 44
                val r = size.minDimension / 2f - 12.dp.toPx()
                val block = 12.dp.toPx()
                val lit = (frac * n).toInt()
                for (i in 0 until n) {
                    val a = -PI / 2 + 2 * PI * i / n
                    val c = Offset(size.width / 2 + (r * cos(a)).toFloat(), size.height / 2 + (r * sin(a)).toFloat())
                    val on = i < lit
                    drawRect(Px.Outline, Offset(c.x - block / 2 - 2, c.y - block / 2 - 2), Size(block + 4, block + 4))
                    drawRect(if (on) Px.White else Color(0xFF3C1D6E), Offset(c.x - block / 2, c.y - block / 2), Size(block, block))
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Mascot(scale = 3, mood = Mood.Tired, tappable = false)
                Text(formatDuration(leftMs + 999), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, color = Px.White)
            }
        }
        OutlinedButton(onClick = onAdd15, contentPadding = PaddingValues(horizontal = 18.dp)) { Text("+15s") }
        Spacer(Modifier.height(14.dp))
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("NEXT UP", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                Text(next.exerciseName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Spacer(Modifier.height(6.dp))
                if (nextEx != null) Box(Modifier.fillMaxWidth(0.62f)) { ExerciseMediaView(nextEx) {} }
                Spacer(Modifier.height(8.dp))
                SetPips(setCount, next.setNumber - 1)
                Text(next.targetReps, style = MaterialTheme.typography.titleLarge, color = Px.White, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

/** LEVEL CLEAR: the banner slams in, the screen shakes once, confetti rains, the imp cheers. */
@Composable
fun LevelClear(doneSets: Int, totalSets: Int) {
    val slam = remember { Animatable(3.2f) }
    val shake = remember { Animatable(0f) }
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        Sfx.clear()
        launch { alpha.animateTo(1f, tween(120)) }
        slam.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 380f))
    }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(260)
        repeat(6) { shake.animateTo(if (it % 2 == 0) 1f else -1f, tween(45)) }
        shake.animateTo(0f, tween(60))
    }
    val t by rememberInfiniteTransition(label = "confetti").animateFloat(0f, 1f, infiniteRepeatable(tween(3600, easing = LinearEasing)), label = "confetti")
    val pieces = remember { val r = Random(5); List(46) { floatArrayOf(r.nextFloat(), r.nextFloat(), 0.5f + r.nextFloat(), r.nextInt(4).toFloat()) } }
    val colors = listOf(Px.White, Px.Glow, Color(0xFFFF6FB5), Color(0xFFFFD166))
    Box(Modifier.fillMaxWidth().graphicsLayer { translationX = shake.value * 14.dp.toPx() }) {
        Canvas(Modifier.matchParentSize()) {
            val cell = 5.dp.toPx()
            pieces.forEach { (x, y0, speed, c) ->
                val y = ((y0 + t * speed) % 1f)
                val sway = sin((t * 2 * PI * speed + x * 9).toFloat()) * cell * 2
                drawRect(colors[c.toInt()].copy(alpha = 0.9f), Offset(floor(x * size.width / cell) * cell + sway, floor(y * size.height / cell) * cell), Size(cell, cell * (if (c > 1f) 2f else 1f)))
            }
        }
        Column(Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                "LEVEL CLEAR", style = MaterialTheme.typography.displayMedium, fontSize = 52.sp, fontWeight = FontWeight.Bold, color = Px.White, textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer { scaleX = slam.value; scaleY = slam.value; this.alpha = alpha.value }
                    .background(Color(0xFF4F2490)).border(4.dp, Px.White).padding(horizontal = 18.dp, vertical = 8.dp),
            )
            Mascot(scale = 7, mood = Mood.Happy)
            Text("$doneSets of $totalSets sets done", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
