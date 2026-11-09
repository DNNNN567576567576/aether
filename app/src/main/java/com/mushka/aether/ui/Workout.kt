@file:OptIn(ExperimentalMaterial3Api::class)

package com.mushka.aether.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.mushka.aether.App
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

    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(200) } }
    val clock = session.pausedAt ?: now // frozen while paused
    var guardUntil by remember { mutableLongStateOf(0L) } // blocks a second tap right after a set, so a double tap can't skip one
    var confirmEnd by remember { mutableStateOf(false) }
    var confirmSkip by remember { mutableStateOf(false) }
    var muted by remember { mutableStateOf(Sfx.muted) }
    val paused = session.pausedAt != null // the workout menu is open exactly while the workout is paused

    fun go(i: Int) = App.write { setHoldStart(session.id, null); setIndex(session.id, i) }
    fun pause() = App.write { pause(session.id, System.currentTimeMillis()) }
    fun resume() = App.write { resume(session.id, System.currentTimeMillis()) }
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

    // Back opens the workout menu (which pauses); with the menu open the sheet itself handles back.
    BackHandler(enabled = !paused) { pause() }

    Box(Modifier.fillMaxSize().background(Palette.Bg)) {
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 24.dp)) {
            TopRow(formatDuration(session.elapsed(now)), "Exercise ${index + 1} of ${groups.size}", onMenu = ::pause)
            ProgressLine(sets.count { it.done }, sets.size)
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
                // Each new set slides in from the right as the old one slides out, so a tap on DONE visibly moves you on.
                AnimatedContent(
                    targetState = if (complete) -1L else if (resting) -2L else shown.id,
                    transitionSpec = {
                        (slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { it / 3 } + fadeIn(tween(320))) togetherWith
                            (slideOutHorizontally(tween(240)) { -it / 3 } + fadeOut(tween(200)))
                    },
                    label = "set",
                ) { id ->
                    when (id) {
                        -1L -> WorkoutComplete(sets.count { it.done }, sets.size, session.elapsed(now))
                        -2L -> RestView(
                            (restLeft ?: 0L).coerceAtLeast(0L), maxOf(restLeft ?: 0L, (lastDone?.restSec ?: 60) * 1000L), shown,
                            sets.count { it.exerciseIndex == shown.exerciseIndex },
                        )
                        else -> {
                            val s = sets.firstOrNull { it.id == id } ?: shown
                            SetView(s, exercises[s.exerciseId], sets.count { it.exerciseIndex == s.exerciseIndex })
                        }
                    }
                }
            }
            Column(Modifier.padding(top = 8.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when {
                    complete -> PrimaryButton({ finish() }, Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Palette.Gold, contentColor = Palette.Bg)) {
                        BtnText("Finish")
                    }
                    resting -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedPrimaryButton({ App.write { setRestEnd(session.id, null) } }, Modifier.weight(1f)) {
                            BtnText("Skip rest", 3)
                        }
                    }
                    else -> {
                        if (holdMs != null && current != null) HoldBar(holdMs, reached) { App.write { setHoldStart(session.id, null) } }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconButton({ lastDone?.let(::undo) }, Modifier.size(52.dp), enabled = lastDone != null) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Undo last set", Modifier.size(26.dp), tint = if (lastDone != null) Palette.Secondary else Palette.Track)
                            }
                            val label: String
                            val action: () -> Unit
                            when {
                                timed && holdMs == null -> { label = "Start"; action = { App.write { setHoldStart(session.id, System.currentTimeMillis()) } } }
                                timed -> {
                                    label = "Done · ${formatDuration(holdMs!!)}"
                                    action = { completeSet(current!!, if (unit == "min") ((holdMs + 30_000) / 60_000).toInt().coerceAtLeast(1) else (holdMs / 1000).toInt()) }
                                }
                                else -> { label = "Done"; action = { completeSet(current!!) } }
                            }
                            PrimaryButton(action, Modifier.weight(1f), enabled = now >= guardUntil) {
                                BtnText(label)
                            }
                        }
                    }
                }
            }
        }
        if (paused) {
            PausedBackdrop(formatDuration(session.elapsed(now)))
            MenuSheet(
                muted = muted,
                onResume = ::resume,
                onSkip = if (complete) null else ({ confirmSkip = true }),
                onSound = { muted = !muted; Sfx.muted = muted },
                onEnd = { confirmEnd = true },
            )
        }
    }

    if (confirmEnd) AlertDialog(
        onDismissRequest = { confirmEnd = false },
        title = { Text("End workout?") },
        text = { Text("This workout won't be kept.") },
        confirmButton = { TextButton(onClick = { confirmEnd = false; finish() }) { Text("End", color = Palette.End) } },
        dismissButton = { TextButton(onClick = { confirmEnd = false }) { Text("Keep going") } },
    )
    if (confirmSkip) ConfirmDialog(
        "Skip ${group.first().exerciseName}?", "Its unfinished sets won't be logged.", if (nextIndex == null) "Skip & finish" else "Skip",
        onConfirm = { Sfx.skip(); resume(); if (nextIndex != null) go(nextIndex) else finish() }, onDismiss = { confirmSkip = false },
    )
}

@Composable
private fun TopRow(elapsed: String, label: String, onMenu: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.Center) {
        Text(elapsed, Modifier.align(Alignment.CenterStart), fontSize = 16.sp, color = Palette.Secondary, style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"))
        Text(label, fontSize = 14.sp, color = Palette.Secondary)
        IconButton(onMenu, Modifier.align(Alignment.CenterEnd)) { Icon(Icons.Default.MoreVert, "Workout menu", Modifier.rotate(90f), tint = Palette.Accent) }
    }
}

/** One thin line for the whole workout: sets done over sets total. */
@Composable
private fun ProgressLine(done: Int, total: Int) {
    val frac by animateFloatAsState(done.toFloat() / total.coerceAtLeast(1), tween(350), label = "progress")
    Box(Modifier.fillMaxWidth().height(2.dp).background(Palette.Track)) { Box(Modifier.fillMaxWidth(frac).fillMaxHeight().background(Palette.Gold)) }
}

/** The demo, toned down to sit in the dark design: a translucent wash and an edge vignette drawn over it from outside. */
@Composable
internal fun ToneDownedMedia(content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        Modifier.fillMaxWidth().clip(shape).background(Palette.Bg).border(1.dp, Palette.Border, shape).drawWithContent {
            drawContent()
            drawRect(Palette.Bg.copy(alpha = 0.2f))
            val r = size.maxDimension * 0.62f
            drawRect(Brush.radialGradient(0.55f to Color.Transparent, 1f to Palette.Bg.copy(alpha = 0.85f), center = Offset(size.width / 2, size.height / 2), radius = r))
        },
    ) { content() }
}

/** One set: what exercise, how it looks, and the target number. The big button lives in the bottom bar. */
@Composable
private fun SetView(set: SetLog, ex: Exercise?, setCount: Int) {
    val unit = repUnit(set.targetReps)
    val side = perSide(set.targetReps)
    val word = Regex("""^\s*\d+\s+([A-Za-z]+)\s*$""").find(set.targetReps)?.groupValues?.get(1) // "20 steps": big 20, label steps
    val uriHandler = LocalUriHandler.current
    var how by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(14.dp))
        if (ex != null) ToneDownedMedia {
            ExerciseMediaView(ex) {
                // No bundled GIF: offer a web search instead of copying someone else's media.
                MissingCard("No GIF for this exercise. Follow the written technique below.", "Find a demo") {
                    uriHandler.openUri("https://www.youtube.com/results?search_query=" + Uri.encode("${ex.name} exercise"))
                }
            }
        } else MissingCard("This exercise was removed from your plan.")
        Spacer(Modifier.height(20.dp))
        Text(
            set.exerciseName.uppercase(), style = MaterialTheme.typography.headlineMedium, fontSize = 28.sp, fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp, textAlign = TextAlign.Center, color = Palette.Text,
        )
        Spacer(Modifier.height(12.dp))
        GoldLine(40.dp)
        Text(
            when { word != null -> set.targetReps.trim().substringBefore(' '); side != null -> set.targetReps.substringBefore('/').trim(); else -> set.targetReps },
            style = MaterialTheme.typography.displayLarge, fontSize = 112.sp, fontWeight = FontWeight.SemiBold, color = Palette.Text, maxLines = 1,
        )
        Text(
            when {
                word != null -> word.lowercase()
                side != null -> "reps per $side"
                else -> when (unit) { "s" -> "seconds"; "min" -> "minutes"; else -> "reps" }
            } + " · set ${set.setNumber} of $setCount",
            fontSize = 16.sp, color = Palette.Secondary,
        )
        if (side != null) Text("Both ${side}s, then tap Done", fontSize = 14.sp, color = Palette.Accent, modifier = Modifier.padding(top = 6.dp))
        if (ex != null) {
            TextButton({ how = !how }, Modifier.padding(top = 8.dp).heightIn(min = 48.dp)) {
                Text("How to do it", color = Palette.Accent)
                Icon(if (how) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown, null, Modifier.size(20.dp), tint = Palette.Accent)
            }
            AnimatedVisibility(how) { Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) { Technique(ex) } }
        }
    }
}

/** Running hold time for a timed set; the exercise and target are already on screen. */
@Composable
private fun HoldBar(ms: Long, reached: Boolean, onReset: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            formatDuration(ms), style = MaterialTheme.typography.headlineMedium, fontSize = 32.sp, fontWeight = FontWeight.Bold,
            color = if (reached) Palette.Gold else Palette.Text, modifier = Modifier.weight(1f),
        )
        if (reached) Text("reached", fontSize = 14.sp, color = Palette.Gold)
        TextButton(onClick = onReset) { Text("Reset", color = Palette.Secondary) }
    }
}

/** The paused state behind the menu sheet: dark, the angel dimmed and the stopped clock. */
@Composable
private fun PausedBackdrop(elapsed: String) {
    Column(Modifier.fillMaxSize().background(Color(0xFF0B0616)).clickable(enabled = false) {}.systemBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(48.dp))
        Mascot(scale = artScale(190f), tappable = false, modifier = Modifier.graphicsLayer { alpha = 0.55f; compositingStrategy = CompositingStrategy.ModulateAlpha })
        Spacer(Modifier.height(16.dp))
        Text("PAUSED", style = MaterialTheme.typography.headlineMedium, fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp, color = Color(0xFFC9B8EE))
        Text(elapsed, fontSize = 16.sp, color = Palette.Secondary, modifier = Modifier.padding(top = 6.dp))
    }
}

/** The workout menu: opening it paused the workout; Resume (or dismissing the sheet) continues. */
@Composable
private fun MenuSheet(muted: Boolean, onResume: () -> Unit, onSkip: (() -> Unit)?, onSound: () -> Unit, onEnd: () -> Unit) {
    val shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
    ModalBottomSheet(
        onDismissRequest = onResume, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = shape, containerColor = Palette.Surface, scrimColor = Color.Transparent, contentWindowInsets = { WindowInsets(0) },
        dragHandle = { Box(Modifier.padding(top = 10.dp, bottom = 14.dp).size(36.dp, 4.dp).background(Palette.Border, RoundedCornerShape(2.dp))) },
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 16.dp)) {
            PrimaryButton(onResume, Modifier.fillMaxWidth()) {
                Icon(Icons.Default.PlayArrow, null, Modifier.size(26.dp)); Spacer(Modifier.width(8.dp))
                BtnText("Resume")
            }
            Spacer(Modifier.height(8.dp))
            if (onSkip != null) {
                MenuRow("Skip this exercise", onSkip) { Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = Palette.Accent) }
                HorizontalDivider(color = Palette.Border)
            }
            MenuRow("Sound", onSound, trailing = if (muted) "Off" else "On") {}
            HorizontalDivider(color = Palette.Border)
            MenuRow("End workout", onEnd, color = Palette.End) { Icon(Icons.Default.Close, null, tint = Palette.End) }
        }
    }
}

@Composable
private fun MenuRow(text: String, onClick: () -> Unit, color: Color = Palette.Text, trailing: String? = null, icon: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().height(56.dp).clickable(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        Text(text, fontSize = 16.sp, color = color, modifier = Modifier.weight(1f))
        if (trailing != null) Text(trailing, fontSize = 16.sp, color = Palette.Accent) else icon()
    }
}
