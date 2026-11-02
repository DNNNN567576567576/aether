package com.mushka.aether.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.graphicsLayer
import com.mushka.aether.Sfx
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import kotlin.math.abs
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.mushka.aether.App
import com.mushka.aether.data.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** Today's quest and one big button. Another routine can be picked in case a day was missed. */
@Composable
fun HomeScreen(nav: NavHostController) {
    val dao = App.dao
    val routines = rememberFlow(Unit, emptyList()) { dao.routines() }
    val items = rememberFlow(Unit, emptyList()) { dao.allItems() }
    val exercises = rememberFlow(Unit, emptyList()) { dao.exercises() }.associateBy { it.id }
    val active = rememberFlow(Unit, null) { dao.activeSession() }
    val scope = rememberCoroutineScope()
    val today = LocalDate.now()
    var picked by rememberSaveable { mutableStateOf<Long?>(null) }
    var menu by remember { mutableStateOf(false) }
    val selected = routines.firstOrNull { it.id == picked } ?: routines.firstOrNull { it.on(today.dayOfWeek) } ?: routines.firstOrNull()
    val list = items.filter { it.routineId == selected?.id }
    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        0f, 1f, infiniteRepeatable(tween(1200), RepeatMode.Reverse), label = "pulse",
    )
    // Everything below the pet slides in one piece after another when the screen opens.
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val tilt = rememberTilt()
    val intro = rememberIntroProgress()
    var muted by remember { mutableStateOf(Sfx.muted) }
    // The pet's eyes follow a finger that is pressed or dragging anywhere on the screen (watched without consuming it).
    var touch by remember { mutableStateOf<Offset?>(null) }
    var petCenter by remember { mutableStateOf(Offset.Zero) }
    val gaze = touch?.let { p ->
        val dx = p.x - petCenter.x; val dy = p.y - petCenter.y
        when {
            abs(dx) < 90f && abs(dy) < 90f -> Gaze.Center
            abs(dx) > abs(dy) -> if (dx < 0) Gaze.Left else Gaze.Right
            else -> if (dy < 0) Gaze.Up else Gaze.Down
        }
    } ?: Gaze.Center

    Box(
        Modifier.fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull()
                        touch = if (change != null && change.pressed) change.position else null
                    }
                }
            }
            .background(Brush.verticalGradient(0f to Color(0xFF44196F), 0.45f to Color(0xFF28114D), 1f to Color(0xFF180B2E)))
            // spotlight behind the pet
            .drawBehind {
                drawRect(Brush.radialGradient(listOf(Px.Violet.copy(alpha = 0.55f), Color.Transparent), Offset(size.width / 2, size.height * 0.17f), size.width * 1.0f))
                drawRect(Brush.verticalGradient(listOf(Color.Transparent, Px.Violet.copy(alpha = 0.28f)), startY = size.height * 0.62f, endY = size.height))
            },
    ) {
        DungeonBackdrop(tilt)
        Sparkles(Modifier.fillMaxSize())
        Canvas(Modifier.fillMaxSize()) { portal(petCenter, intro.value) }
        PixelIconButton(
            if (muted) PixelGlyph.Muted else PixelGlyph.Sound, if (muted) "Sound off" else "Sound on",
            { muted = !muted; Sfx.muted = muted; if (!muted) Sfx.pop() },
            Modifier.align(Alignment.TopEnd).systemBarsPadding().padding(end = 6.dp, top = 4.dp), size = 26.dp,
        )
        Column(
            Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Mascot(
                scale = 8, gaze = gaze,
                modifier = Modifier.onGloballyPositioned { petCenter = it.boundsInRoot().center }
                    .graphicsLayer { val s = introScale(intro.value); scaleX = s; scaleY = s },
            )
            Appear(shown, 0) {
                Text(
                    "Aether",
                    style = MaterialTheme.typography.displaySmall.copy(shadow = Shadow(Px.Glow, Offset.Zero, 20f + 24f * pulse)),
                    fontSize = 40.sp, fontWeight = FontWeight.Bold, color = Px.White, maxLines = 1,
                )
            }
            Appear(shown, 1) {
                Text(
                    "${today.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())} · ${today.format(DateTimeFormatter.ofPattern("d MMMM"))}",
                    style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (selected == null) {
                Spacer(Modifier.height(24.dp))
                EmptyCard("No quests yet.")
                return@Column
            }

            Spacer(Modifier.height(16.dp))
            Appear(shown, 2) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("TODAY'S QUEST", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                    Text(
                        selected.name, style = MaterialTheme.typography.headlineLarge.copy(shadow = Shadow(Px.Glow.copy(alpha = 0.7f), Offset.Zero, 12f + 10f * pulse)),
                        fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, color = Px.White,
                    )
                    Text(
                        "${list.size} exercises · ${list.sumOf { it.sets }} sets",
                        style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color(0xC83C1C6C)),
            ) {
                Column(Modifier.heightIn(max = 340.dp).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    list.forEachIndexed { i, item ->
                        Appear(shown, 3 + i) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(exercises[item.exerciseId]?.name ?: item.exerciseId, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                Text("${item.sets} × ${item.reps}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.secondary)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            if (active != null) Text("Quest in progress: ${active.name}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(bottom = 8.dp))
            Button(
                onClick = { if (active != null) nav.navigate("workout") else scope.launch { App.startSession(selected); nav.navigate("workout") } },
                enabled = active != null || list.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().height(104.dp).glow(radius = (10 + 14 * pulse).dp),
            ) {
                PixelIcon(PixelGlyph.Play, 40.dp, modifier = Modifier.offset(x = (pulse * 8).dp))
                Spacer(Modifier.width(10.dp))
                Text(if (active != null) "RESUME" else "START", fontSize = 40.sp, fontWeight = FontWeight.Bold)
            }
            if (active == null && routines.size > 1) Box {
                TextButton(onClick = { menu = true }) { Text("Different quest today?") }
                DropdownMenu(menu, { menu = false }) {
                    routines.forEach { r -> DropdownMenuItem(text = { Text(r.name) }, onClick = { picked = r.id; menu = false }) }
                }
            }
        }
    }
}

