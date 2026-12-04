package com.mushka.aether.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.mushka.aether.App
import com.mushka.aether.Sfx
import com.mushka.aether.media.ExerciseAnimations
import com.mushka.aether.media.FigureDemo
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import java.util.Optional

internal class WarmupMove(val id: String, val name: String, val dose: String, val cue: String)

private const val MOVE_MS = 30_000L

private val ArmCircles = WarmupMove("arm-circles", "Arm circles", "30 seconds", "Arms straight out. Small circles growing bigger, reverse halfway.")
private val Squats = WarmupMove("bodyweight-squat", "Bodyweight squats", "10 reps", "Full depth, chest up, knees track the toes. Steady tempo.")

private val PushWarmup = listOf(
    ArmCircles,
    WarmupMove("arm-swings", "Arm swings", "30 seconds", "Swing the arms wide, then hug across the chest. Loose and easy."),
    WarmupMove("push-up", "Push-ups", "10 reps", "Easy reps, body in one line. Stop well before it gets hard."),
)
private val PullWarmup = listOf(
    WarmupMove("shoulder-rolls", "Shoulder rolls", "30 seconds", "Big slow circles, roll back, then forward."),
    WarmupMove("cat-cow", "Cat-cow", "10 reps", "Round the back, then arch. Move with the breath."),
    WarmupMove("torso-twist", "Torso twists", "10 per side", "Hips square, rotate through the upper back."),
)
private val LegsWarmup = listOf(
    WarmupMove("leg-swings", "Leg swings", "10 per side", "Tall and braced. Swing forward and back, then switch legs."),
    Squats,
    WarmupMove("bodyweight-reverse-lunge", "Reverse lunges", "10 per side", "Step back, drop the knee, drive up through the front heel."),
)
private val FullBodyWarmup = listOf(
    WarmupMove("march-in-place", "March in place", "30 seconds", "Knees high, swing the arms. Get the heart rate up."),
    ArmCircles,
    Squats,
)

/** Three bodyweight moves for the muscles of the routine being started, matched by name prefix. */
internal fun warmupFor(routineName: String): List<WarmupMove> = when {
    routineName.startsWith("Push") -> PushWarmup
    routineName.startsWith("Pull") -> PullWarmup
    routineName.startsWith("Legs") -> LegsWarmup
    else -> FullBodyWarmup
}

/** Guided 90-second bodyweight warm-up before the workout (3 moves x 30 s) for that day's muscles. Not stored; killing the app mid-way resumes at the workout. */
@Composable
fun WarmupScreen(nav: NavHostController) {
    val loaded = rememberFlow(Unit, null) { App.dao.activeSession().map { Optional.ofNullable(it) } } ?: return
    WarmupPlayer(nav, warmupFor(loaded.map { it.name }.orElse("")))
}

@Composable
private fun WarmupPlayer(nav: NavHostController, WarmupMoves: List<WarmupMove>) {
    val haptics = LocalHapticFeedback.current
    val view = LocalView.current
    DisposableEffect(Unit) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }

    var index by rememberSaveable { mutableIntStateOf(0) }
    var leftMs by rememberSaveable { mutableLongStateOf(MOVE_MS) }
    var paused by rememberSaveable { mutableStateOf(false) }
    var leaving by remember { mutableStateOf(false) }
    val last = WarmupMoves.lastIndex

    fun leave() {
        if (leaving) return
        leaving = true
        nav.navigate("workout") { popUpTo("warmup") { inclusive = true } }
    }
    fun next(natural: Boolean) {
        if (natural) { Sfx.restEnd(); haptics.performHapticFeedback(HapticFeedbackType.LongPress) } else Sfx.skip()
        if (index >= last) { if (natural) Sfx.done(); leave() } else { index++; leftMs = MOVE_MS }
    }

    LaunchedEffect(paused) {
        if (paused) return@LaunchedEffect
        var t = System.nanoTime()
        while (true) {
            delay(200)
            val n = System.nanoTime()
            leftMs -= (n - t) / 1_000_000
            t = n
        }
    }
    LaunchedEffect(index, leftMs <= 0) { if (leftMs <= 0 && !leaving) next(true) }

    val move = WarmupMoves[index]
    val secs = ((leftMs.coerceAtLeast(0) + 999) / 1000).toInt()
    val totalLeft = (last - index) * MOVE_MS + leftMs.coerceAtLeast(0)

    Box(Modifier.fillMaxSize().background(Palette.Bg)) {
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 24.dp)) {
            Box(Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.Center) {
                Text(formatDuration(totalLeft) + " left", Modifier.align(Alignment.CenterStart), fontSize = 16.sp, color = Palette.Secondary)
                Text("Warm-up · ${index + 1} of ${WarmupMoves.size}", fontSize = 14.sp, color = Palette.Secondary)
            }
            ProgressLine(((index * MOVE_MS + (MOVE_MS - leftMs.coerceIn(0, MOVE_MS))) / 1000).toInt(), (WarmupMoves.size * MOVE_MS / 1000).toInt())
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(14.dp))
                ToneDownedMedia {
                    ExerciseAnimations[move.id]?.let { FigureDemo(it, Modifier.fillMaxWidth().aspectRatio(16f / 9f)) }
                        ?: Spacer(Modifier.fillMaxWidth().aspectRatio(16f / 9f))
                }
                Spacer(Modifier.height(20.dp))
                Text(move.dose.uppercase(), fontSize = 13.sp, letterSpacing = 2.sp, color = Palette.Accent)
                Spacer(Modifier.height(6.dp))
                Text(
                    move.name.uppercase(), style = MaterialTheme.typography.headlineMedium, fontSize = 28.sp, fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp, textAlign = TextAlign.Center, color = Palette.Text,
                )
                Spacer(Modifier.height(12.dp))
                GoldLine(40.dp)
                Text(
                    secs.toString(), style = MaterialTheme.typography.displayLarge, fontSize = 112.sp, fontWeight = FontWeight.SemiBold,
                    color = Palette.Text, maxLines = 1,
                )
                Text("seconds", fontSize = 16.sp, color = Palette.Secondary)
                Text(move.cue, Modifier.padding(top = 10.dp, bottom = 8.dp), fontSize = 15.sp, color = Palette.Accent, textAlign = TextAlign.Center)
            }
            Column(Modifier.padding(top = 8.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PrimaryButton({ paused = !paused }, Modifier.weight(1f)) { BtnText(if (paused) "Resume" else "Pause", 3) }
                    OutlinedPrimaryButton({ next(false) }, Modifier.weight(1f)) { BtnText(if (index >= last) "Finish" else "Next", 3) }
                }
                OutlinedPrimaryButton({ leave() }, Modifier.fillMaxWidth()) { BtnText("Skip warm-up", 3) }
            }
        }
    }
}
