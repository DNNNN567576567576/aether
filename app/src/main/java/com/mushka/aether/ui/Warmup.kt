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
import com.mushka.aether.Sfx
import com.mushka.aether.media.ExerciseAnimations
import com.mushka.aether.media.FigureDemo
import kotlinx.coroutines.delay

private class WarmupMove(val id: String, val name: String, val gear: String, val cue: String)

private const val MOVE_MS = 30_000L

private const val BW = "Bodyweight"
private const val LIGHT = "Light dumbbells"

private val WarmupMoves = listOf(
    WarmupMove("arm-circles", "Arm circles", BW, "Arms straight out. Small circles growing bigger, reverse halfway."),
    WarmupMove("leg-swings", "Leg swings", BW, "Tall and braced. Swing forward and back, switch legs halfway."),
    WarmupMove("bodyweight-squat", "Bodyweight squats", BW, "Full depth, chest up, knees track the toes. Steady tempo."),
    WarmupMove("push-up", "Push-ups", BW, "Easy reps, body in one line. Stop well before it gets hard."),
    WarmupMove("shrugs", "Shrugs", LIGHT, "Lift straight up, pause one second at the top, lower slowly."),
    WarmupMove("wide-upright-row", "Wide upright rows", LIGHT, "Lead with the elbows to chest height. Smooth and controlled."),
    WarmupMove("hammer-curl", "Hammer curls", LIGHT, "Elbows pinned, palms facing in. Wake up the arms and grip."),
    WarmupMove("goblet-squat", "Goblet squats", LIGHT, "One bell at the chest. Sit deep, drive up through the heels."),
    WarmupMove("romanian-deadlift", "Romanian deadlifts", LIGHT, "Hips back, flat back, bells close to the legs. Feel the hamstrings."),
    WarmupMove("overhead-press", "Overhead press", LIGHT, "Brace the core, press to lockout. Last move, you're ready."),
)

/** Guided 5-minute warm-up before the workout (10 moves x 30 s): mobility, bodyweight, then light dumbbells to wake the muscles. Not stored; killing the app mid-way resumes at the workout. */
@Composable
fun WarmupScreen(nav: NavHostController) {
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
                Text(move.gear.uppercase(), fontSize = 13.sp, letterSpacing = 2.sp, color = Palette.Accent)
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
