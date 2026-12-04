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
import com.mushka.aether.media.ExerciseAnimations
import com.mushka.aether.media.FigureDemo
import kotlinx.coroutines.flow.map
import java.util.Optional

internal class WarmupMove(val id: String, val name: String, val dose: String, val cue: String)

private val ArmCircles = WarmupMove("arm-circles", "Arm circles", "10 each way", "Arms straight out. Small circles growing bigger, then reverse.")
private val ArmSwings = WarmupMove("arm-swings", "Arm swings", "10 reps", "Swing the arms wide, then hug across the chest. Loose and easy.")
private val Squats = WarmupMove("bodyweight-squat", "Bodyweight squats", "10 reps", "Full depth, chest up, knees track the toes. Steady tempo.")

private val PushWarmup = listOf(
    ArmCircles,
    ArmSwings,
    WarmupMove("push-up", "Push-ups", "10 reps", "Easy reps, body in one line. Stop well before it gets hard."),
)
private val PullWarmup = listOf(
    WarmupMove("shoulder-rolls", "Shoulder rolls", "10 each way", "Big slow circles, roll back, then forward."),
    ArmSwings,
    WarmupMove("torso-twist", "Torso twists", "10 per side", "Hips square, rotate through the upper back."),
)
private val LegsWarmup = listOf(
    WarmupMove("leg-swings", "Leg swings", "10 per side", "Tall and braced. Swing forward and back, then switch legs."),
    Squats,
    WarmupMove("bodyweight-reverse-lunge", "Reverse lunges", "10 per side", "Step back, drop the knee, drive up through the front heel."),
)
private val FullBodyWarmup = listOf(
    WarmupMove("march-in-place", "March in place", "20 per leg", "Knees high, swing the arms. Get the heart rate up."),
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

/** Guided bodyweight warm-up before the workout (3 moves, fixed reps, tap Next) for that day's muscles. Not stored; killing the app mid-way resumes at the workout. */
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
    var leaving by remember { mutableStateOf(false) }
    val last = WarmupMoves.lastIndex

    fun leave() {
        if (leaving) return
        leaving = true
        nav.navigate("workout") { popUpTo("warmup") { inclusive = true } }
    }
    fun next() {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        if (index >= last) leave() else index++
    }

    val move = WarmupMoves[index]
    Box(Modifier.fillMaxSize().background(Palette.Bg)) {
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 24.dp)) {
            Box(Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.Center) {
                Text("Warm-up · ${index + 1} of ${WarmupMoves.size}", fontSize = 14.sp, color = Palette.Secondary)
            }
            ProgressLine(index, WarmupMoves.size)
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(14.dp))
                ToneDownedMedia {
                    ExerciseAnimations[move.id]?.let { FigureDemo(it, Modifier.fillMaxWidth().aspectRatio(16f / 9f)) }
                        ?: Spacer(Modifier.fillMaxWidth().aspectRatio(16f / 9f))
                }
                Spacer(Modifier.height(20.dp))
                Text(
                    move.name.uppercase(), style = MaterialTheme.typography.headlineMedium, fontSize = 28.sp, fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp, textAlign = TextAlign.Center, color = Palette.Text,
                )
                Spacer(Modifier.height(12.dp))
                GoldLine(40.dp)
                Text(
                    move.dose, style = MaterialTheme.typography.displayLarge, fontSize = 48.sp, fontWeight = FontWeight.SemiBold,
                    color = Palette.Text, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 16.dp),
                )
                Text(move.cue, Modifier.padding(top = 10.dp, bottom = 8.dp), fontSize = 15.sp, color = Palette.Accent, textAlign = TextAlign.Center)
            }
            Column(Modifier.padding(top = 8.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryButton({ next() }, Modifier.fillMaxWidth()) { BtnText(if (index >= last) "Start workout" else "Next", 3) }
                OutlinedPrimaryButton({ leave() }, Modifier.fillMaxWidth()) { BtnText("Skip warm-up", 3) }
            }
        }
    }
}
