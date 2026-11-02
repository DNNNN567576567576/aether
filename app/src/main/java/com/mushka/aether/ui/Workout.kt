@file:OptIn(ExperimentalMaterial3Api::class)

package com.mushka.aether.ui

import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.ui.draw.alpha
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.mushka.aether.App
import com.mushka.aether.R
import com.mushka.aether.Sfx
import com.mushka.aether.back
import com.mushka.aether.data.*
import com.mushka.aether.media.ExerciseMediaView
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.Optional

/**
 * Set-by-set workout player: each set is its own window with one big button. Everything is written to Room as it
 * happens (sets, current exercise, rest end time, stopwatch start, pause state), so rotation, a phone call, the app
 * being killed or the phone restarting resumes on the same set.
 */
@Composable
fun WorkoutScreen(nav: NavHostController) {
    // null = still loading, empty = no workout in progress
    val loaded = rememberFlow(Unit, null) { App.dao.activeSession().map { Optional.ofNullable(it) } }
    val session = loaded?.orElse(null)
    val view = LocalView.current
    DisposableEffect(Unit) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }

    if (session == null) {
        if (loaded != null) Scaffold(topBar = { TopAppBar(title = { Text("Workout") }, navigationIcon = { BackButton(nav) }) }) { pad ->
            Box(Modifier.padding(pad).padding(16.dp)) { EmptyCard("No workout in progress. Start one from the home screen.") }
        }
        return
    }
    WorkoutPlayer(nav, session)
}

@Composable
private fun WorkoutPlayer(nav: NavHostController, session: Session) {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val sets = rememberFlow(session.id, emptyList()) { App.dao.sets(session.id) }
    val exercises = rememberFlow(Unit, emptyList()) { App.dao.exercises() }.associateBy { it.id }
    if (sets.isEmpty()) return

    val groups = sets.groupBy { it.exerciseIndex }.toSortedMap().values.toList()
    val index = session.currentIndex.coerceIn(0, groups.lastIndex)
    val group = groups[index]
    val current = group.firstOrNull { !it.done } // the set this window is for
    val nextIndex = (index + 1..groups.lastIndex).firstOrNull { i -> groups[i].any { !it.done } }
    val complete = current == null && nextIndex == null
    val lastDone = sets.lastOrNull { it.done }
    val restLeftNow = session.restEndsAt?.let { it - (session.pausedAt ?: System.currentTimeMillis()) }

    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(200) } }
    val clock = session.pausedAt ?: now // frozen while paused
    var guardUntil by remember { mutableLongStateOf(0L) } // blocks a second tap right after a set, so a double tap can't skip one
    var menu by remember { mutableStateOf(false) }
    var confirmEnd by remember { mutableStateOf(false) }
    var confirmSkip by remember { mutableStateOf(false) }
    var justSkipped by remember { mutableStateOf(false) } // the imp reacts to a skip until the next set is completed

    fun go(i: Int) = App.write { setHoldStart(session.id, null); setIndex(session.id, i) }
    fun finish() {
        scope.launch {
            App.write { delete(session) }   // finishing just closes the workout; nothing is saved
            nav.back()
        }
    }
    fun completeSet(s: SetLog, value: Int? = null) {
        val t = System.currentTimeMillis()
        val lastOfWorkout = nextIndex == null && group.count { !it.done } == 1
        App.write {
            if (value != null) setReps(s.id, value)
            setDone(s.id, true)
            setHoldStart(session.id, null)
            if (lastOfWorkout) setRestEnd(session.id, null) // nothing left to rest for
            else if (s.restSec > 0) setRestEnd(session.id, t + s.restSec * 1000L)
        }
        guardUntil = t + 900
        justSkipped = false
        Sfx.done()
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }
    /** Undo: reopens the set that was done last, on its own exercise. */
    fun undo(l: SetLog) = App.write { setDone(l.id, false); setIndex(session.id, l.exerciseIndex); setRestEnd(session.id, null); setHoldStart(session.id, null) }

    // The exercise's last set is done: go straight to the next exercise that still has sets.
    LaunchedEffect(index, current == null) { if (current == null && nextIndex != null) go(nextIndex) }

    // Rest timer end: vibrate and clear.
    val restLeft = session.restEndsAt?.let { it - clock }
    LaunchedEffect(session.restEndsAt, (restLeft ?: 1) <= 0) {
        if (session.restEndsAt != null && restLeft != null && restLeft <= 0) {
            Sfx.restEnd()
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            App.write { setRestEnd(session.id, null) }
        }
    }

    val resting = !complete && restLeft != null && restLeft > 0
    val shown = current ?: group.first()
    val unit = repUnit(shown.targetReps)
    val timed = unit != "reps"
    val holdMs = session.holdStartedAt?.let { (clock - it).coerceAtLeast(0) }
    val target = firstRep(shown.targetReps)
    val reached = holdMs != null && target != null && holdMs >= target * if (unit == "min") 60_000L else 1000L
    LaunchedEffect(reached) { if (reached) haptics.performHapticFeedback(HapticFeedbackType.LongPress) }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                TopAppBar(
                    navigationIcon = { PixelIconButton(PixelGlyph.Close, "End workout", { confirmEnd = true }) },
                    title = {
                        Column {
                            Text(session.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                            Text(formatDuration(session.elapsed(now)), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                    actions = {
                        TextButton(onClick = { App.write { pause(session.id, System.currentTimeMillis()) } }) { Text("Pause") }
                        if (!complete) Box {
                            PixelIconButton(PixelGlyph.More, "More", { menu = true })
                            DropdownMenu(menu, { menu = false }) {
                                DropdownMenuItem(text = { Text("Skip this exercise") }, onClick = { menu = false; confirmSkip = true })
                            }
                        }
                    },
                )
            },
            bottomBar = {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, tonalElevation = 3.dp) {
                    Column(Modifier.navigationBarsPadding().padding(16.dp, 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (holdMs != null && current != null) HoldBar(current, holdMs, reached)
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(onClick = { lastDone?.let(::undo) }, enabled = lastDone != null, modifier = Modifier.height(88.dp)) {
                                PixelIcon(PixelGlyph.Back, 30.dp, if (lastDone != null) Px.White else Px.White.copy(alpha = 0.35f))
                            }
                            val label: String
                            val action: () -> Unit
                            when {
                                complete -> { label = "FINISH"; action = { finish() } }
                                resting -> { label = "SKIP REST"; action = { App.write { setRestEnd(session.id, null) } } }
                                timed && holdMs == null -> { label = "START"; action = { App.write { setHoldStart(session.id, System.currentTimeMillis()) } } }
                                timed -> {
                                    label = "DONE · ${formatDuration(holdMs!!)}"
                                    action = { completeSet(current!!, if (unit == "min") ((holdMs + 30_000) / 60_000).toInt().coerceAtLeast(1) else (holdMs / 1000).toInt()) }
                                }
                                else -> { label = "DONE"; action = { completeSet(current!!) } }
                            }
                            Button(
                                onClick = action, enabled = resting || now >= guardUntil, modifier = Modifier.weight(1f).height(88.dp),
                                colors = if (complete) ButtonDefaults.buttonColors(containerColor = Px.White, contentColor = Px.Outline) else ButtonDefaults.buttonColors(),
                            ) { Text(label, fontWeight = FontWeight.Bold, fontSize = if (resting) 30.sp else 38.sp, textAlign = TextAlign.Center) }
                        }
                    }
                }
            },
        ) { pad ->
            Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
                // Each new set slides in from the right as the old one slides out, so a tap on DONE visibly moves you on.
                AnimatedContent(
                    targetState = if (complete) -1L else if (resting) -2L else shown.id,
                    transitionSpec = {
                        (slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { it / 3 } + fadeIn(tween(320))) togetherWith
                            (slideOutHorizontally(tween(240)) { -it / 3 } + fadeOut(tween(200)))
                    },
                    label = "set",
                ) { id ->
                    Column {
                        if (id == -1L) LevelClear(sets.count { it.done }, sets.size)
                        else if (id == -2L) RestScene(
                            (restLeft ?: 0L).coerceAtLeast(0L), maxOf(restLeft ?: 0L, (lastDone?.restSec ?: 30) * 1000L), shown, exercises[shown.exerciseId],
                            sets.count { it.exerciseIndex == shown.exerciseIndex }, onAdd15 = { App.write { setRestEnd(session.id, session.restEndsAt!! + 15_000) } },
                        )
                        else {
                            val s = sets.firstOrNull { it.id == id } ?: shown
                            SetWindow(
                                s, exercises[s.exerciseId], exerciseNumber = s.exerciseIndex.let { e -> groups.indexOfFirst { g -> g.first().exerciseIndex == e } + 1 },
                                exerciseCount = groups.size, setCount = sets.count { it.exerciseIndex == s.exerciseIndex },
                                doneSets = sets.count { it.done }, totalSets = sets.size, justSkipped = justSkipped,
                            )
                        }
                    }
                }
            }
        }
        AnimatedVisibility(session.pausedAt != null, enter = fadeIn(tween(300)), exit = fadeOut(tween(200))) {
            PausedOverlay(session, now, onEnd = { confirmEnd = true })
        }
    }

    if (confirmEnd) AlertDialog(
        onDismissRequest = { confirmEnd = false },
        title = { Text("End workout?") },
        text = { Text("Save what you've done so far, or discard this workout entirely.") },
        confirmButton = { TextButton(onClick = { confirmEnd = false; finish() }) { Text("Save & finish") } },
        dismissButton = {
            Row {
                TextButton(onClick = { confirmEnd = false; App.write { delete(session) }; nav.back() }) { Text("Discard", color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = { confirmEnd = false }) { Text("Keep going") }
            }
        },
    )
    if (confirmSkip) ConfirmDialog(
        "Skip ${group.first().exerciseName}?", "Its unfinished sets won't be logged.", if (nextIndex == null) "Skip & finish" else "Skip",
        onConfirm = { justSkipped = true; Sfx.skip(); if (nextIndex != null) go(nextIndex) else finish() }, onDismiss = { confirmSkip = false },
    )
}

/** One set: what exercise, how it looks, and the target number. The big button lives in the bottom bar. */
@Composable
private fun SetWindow(
    set: SetLog, ex: Exercise?, exerciseNumber: Int, exerciseCount: Int, setCount: Int, doneSets: Int, totalSets: Int, justSkipped: Boolean,
) {
    val unit = repUnit(set.targetReps)
    val side = perSide(set.targetReps)
    val word = Regex("""^\s*\d+\s+([A-Za-z]+)\s*$""").find(set.targetReps)?.groupValues?.get(1) // "20 steps": big 20, label STEPS
   SegmentBar(totalSets, doneSets, Modifier.fillMaxWidth().padding(vertical = 8.dp))
    // The imp talks: a fresh line per set, a fist bump after DONE, a head shake if you skipped.
    val line = remember(set.id) {
        if (justSkipped) Lines.skipped() else Lines.forSet(set.setNumber, setCount, exerciseNumber, doneSets, totalSets - doneSets)
    }
    val reaction = remember(set.id) {
        when {
            justSkipped -> MascotReaction(ReactionKind.Shake, set.id.toInt())
            doneSets > 0 -> MascotReaction(ReactionKind.FistBump, set.id.toInt())
            else -> null
        }
    }
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Mascot(scale = 2, aura = false, reaction = reaction, tappable = false)
        SpeechBubble(line, Modifier.weight(1f))
    }
    val uriHandler = LocalUriHandler.current
    if (ex != null) ExerciseMediaView(ex) {
        // No bundled GIF: offer a web search instead of copying someone else's media.
        MissingCard("No GIF for this exercise. Follow the written technique below.", "FIND A DEMO") {
            uriHandler.openUri("https://www.youtube.com/results?search_query=" + Uri.encode("${ex.name} exercise"))
        }
    } else MissingCard("This exercise was removed from your plan.")
    Spacer(Modifier.height(6.dp))
    Text(set.exerciseName, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(8.dp))
    Card(
        Modifier.fillMaxWidth().glow(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        border = BorderStroke(3.dp, Px.White),
    ) {
        Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            SetPips(setCount, set.setNumber - 1)
            Spacer(Modifier.height(6.dp))
            // the target number pops in with a little bounce each time a set opens
            val pop = remember(set.id) { Animatable(0.55f) }
            LaunchedEffect(set.id) { pop.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 260f)) }
            Text(
                when { word != null -> set.targetReps.trim().substringBefore(' '); side != null -> set.targetReps.substringBefore('/').trim(); else -> set.targetReps },
                style = MaterialTheme.typography.displayLarge, fontSize = 84.sp, fontWeight = FontWeight.Bold, color = Px.White,
                modifier = Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value },
            )
            Text(
                when {
                    word != null -> word.uppercase()
                    side != null -> "REPS PER ${side.uppercase()}"
                    else -> when (unit) { "s" -> "TIME"; "min" -> "DURATION"; else -> "REPS" }
                },
                style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (side != null) Text("Both ${side}s, then tap DONE", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.tertiary, modifier = Modifier.padding(top = 6.dp))
        }
    }
    if (ex != null) {
        SectionTitle("How to do it", Modifier.padding(top = 12.dp))
        Technique(ex)
    }
}

@Composable
private fun HoldBar(set: SetLog, ms: Long, reached: Boolean) {
    val color = if (reached) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest
    Card(colors = CardDefaults.cardColors(containerColor = color)) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Set ${set.setNumber} · target ${set.targetReps}" + if (reached) " · reached" else "", style = MaterialTheme.typography.labelLarge)
                Text(formatDuration(ms), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = { App.write { setHoldStart(set.sessionId, null) } }) { Text("Reset") }
        }
    }
}

@Composable
private fun PausedOverlay(session: Session, now: Long, onEnd: () -> Unit) {
    val pulse by rememberInfiniteTransition(label = "pause").animateFloat(
        0f, 1f, infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pause",
    )
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background.copy(alpha = 0.97f)).clickable {}, Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Mascot(scale = 6, mood = Mood.Sleep)
            Text("Paused", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, modifier = Modifier.alpha(0.6f + 0.4f * pulse))
            Text(formatDuration(session.elapsed(now)), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = { App.write { resume(session.id, System.currentTimeMillis()) } }, Modifier.height(64.dp).widthIn(min = 220.dp).glow(radius = (6 + 14 * pulse).dp)) {
                PixelIcon(PixelGlyph.Play, 22.dp); Spacer(Modifier.width(10.dp)); Text("RESUME", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
            TextButton(onClick = onEnd) { Text("End workout") }
        }
    }
}

