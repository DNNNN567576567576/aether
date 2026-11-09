package com.mushka.aether.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mushka.aether.Sfx
import com.mushka.aether.data.SetLog

/** A calm scene between sets: a gold countdown ring around the angel, the time left, and what comes next. */
@Composable
fun RestView(leftMs: Long, totalMs: Long, next: SetLog, setCount: Int) {
    val frac = (leftMs.toFloat() / totalMs.coerceAtLeast(1)).coerceIn(0f, 1f)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(16.dp))
        Text("REST", fontSize = 13.sp, letterSpacing = 3.sp, color = Palette.Accent)
        Spacer(Modifier.height(12.dp))
        Box(Modifier.size(250.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
                val inset = stroke.width / 2
                val arcSize = Size(size.width - 2 * inset, size.height - 2 * inset)
                drawArc(Palette.Track, 0f, 360f, false, Offset(inset, inset), arcSize, style = stroke)
                drawArc(Palette.Gold, -90f, 360f * frac, false, Offset(inset, inset), arcSize, style = stroke)
            }
            Mascot(scale = artScale(170f), mood = Mood.Tired, tappable = false, modifier = Modifier.graphicsLayer { alpha = 0.85f; compositingStrategy = CompositingStrategy.ModulateAlpha })
        }
        Spacer(Modifier.height(8.dp))
        Text(formatDuration(leftMs + 999), style = MaterialTheme.typography.displaySmall, fontSize = 56.sp, fontWeight = FontWeight.SemiBold, color = Palette.Text)
        Spacer(Modifier.height(8.dp))
        GoldLine(40.dp)
        Spacer(Modifier.height(12.dp))
        Text("NEXT", fontSize = 13.sp, letterSpacing = 3.sp, color = Palette.Secondary)
        Spacer(Modifier.height(4.dp))
        Text(next.exerciseName, style = MaterialTheme.typography.headlineSmall, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, color = Palette.Text)
        val target = next.targetReps.trim().let { if (it.all(Char::isDigit)) "$it reps" else it }
        Text("set ${next.setNumber} of $setCount · $target", fontSize = 16.sp, color = Palette.Accent, modifier = Modifier.padding(top = 4.dp))
    }
}

/** Workout complete: the angel in a warm gold light, with the words fading in beneath. The Finish button is in the bottom bar. */
@Composable
fun WorkoutComplete(doneSets: Int, totalSets: Int, elapsedMs: Long) {
    val fade = remember { Animatable(0f) }
    LaunchedEffect(Unit) { Sfx.clear(); fade.animateTo(1f, tween(1600)) }
    Column(Modifier.fillMaxWidth().padding(top = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(360.dp).graphicsLayer { alpha = fade.value }) {
                drawCircle(Brush.radialGradient(listOf(Palette.Gold.copy(alpha = 0.22f), Palette.Gold.copy(alpha = 0.06f), Color.Transparent), center, size.width / 2), size.width / 2)
            }
            Mascot(scale = artScale(260f), mood = Mood.Happy)
        }
        Spacer(Modifier.height(16.dp))
        Column(Modifier.graphicsLayer { alpha = fade.value }, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "WORKOUT COMPLETE", style = MaterialTheme.typography.headlineMedium, fontSize = 26.sp, fontWeight = FontWeight.Bold,
                letterSpacing = 3.sp, textAlign = TextAlign.Center, color = Palette.Text,
            )
            Spacer(Modifier.height(16.dp))
            GoldLine(56.dp)
            Spacer(Modifier.height(16.dp))
            Text("$doneSets of $totalSets sets · ${formatDuration(elapsedMs)}", fontSize = 16.sp, color = Palette.Secondary)
        }
    }
}
