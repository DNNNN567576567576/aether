package com.mushka.aether.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Icons drawn from tiny pixel grids so they match the rest of the art (X marks a filled pixel). */
enum class PixelGlyph(val rows: List<String>) {
    Close(listOf("XX...XX", "XXX.XXX", ".XXXXX.", "..XXX..", ".XXXXX.", "XXX.XXX", "XX...XX")),
    Back(listOf("....X....", "...XX....", "..XXX....", ".XXXXXXXX", "XXXXXXXXX", ".XXXXXXXX", "..XXX....", "...XX....", "....X....")),
    Play(listOf("X.....", "XX....", "XXX...", "XXXX..", "XXXXX.", "XXXXXX", "XXXXX.", "XXXX..", "XXX...", "XX....", "X.....")),
    Pause(listOf("XXX.XXX", "XXX.XXX", "XXX.XXX", "XXX.XXX", "XXX.XXX", "XXX.XXX", "XXX.XXX")),
    More(listOf("XX", "XX", "..", "XX", "XX", "..", "XX", "XX")),
    Warn(listOf("...X...", "..XXX..", "..XXX..", ".XX.XX.", ".XX.XX.", "XXXXXXX", "XX.X.XX", "XXXXXXX")),
    Sound(listOf("...X.....", "..XX..X..", "XXXX...X.", "XXXX.X.X.", "XXXX.X.X.", "XXXX.X.X.", "XXXX...X.", "..XX..X..", "...X.....")),
    Muted(listOf("...X.....", "..XX.X..X", "XXXX..XX.", "XXXX...X.", "XXXX..XX.", "XXXX.X..X", "XXXX.....", "..XX.....", "...X.....")),
    Heart(listOf(".XX.XX.", "XXXXXXX", "XXXXXXX", "XXXXXXX", ".XXXXX.", "..XXX..", "...X...")),
    Star(listOf("...X...", "...X...", "XXXXXXX", ".XXXXX.", "..XXX..", ".XX.XX.", ".X...X.")),
}

@Composable
fun PixelIcon(glyph: PixelGlyph, size: Dp = 24.dp, tint: Color = Color.White, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val rows = glyph.rows
        val cols = rows.maxOf { it.length }
        val cell = minOf(this.size.width / cols, this.size.height / rows.size)
        val ox = (this.size.width - cell * cols) / 2f
        val oy = (this.size.height - cell * rows.size) / 2f
        rows.forEachIndexed { y, row ->
            row.forEachIndexed { x, c ->
                if (c == 'X') drawRect(tint, Offset(ox + x * cell, oy + y * cell), Size(cell + 0.5f, cell + 0.5f))
            }
        }
    }
}

/** A pixel icon button with the same springy press as the other buttons. */
@Composable
fun PixelIconButton(glyph: PixelGlyph, contentDescription: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, tint: Color = Color.White, size: Dp = 22.dp) {
    val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) 0.8f else 1f, spring(dampingRatio = 0.45f, stiffness = 700f), label = "iconPress")
    Box(
        modifier.size(48.dp).graphicsLayer { scaleX = s; scaleY = s }
            .clickable(source, null, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { PixelIcon(glyph, size, if (enabled) tint else tint.copy(alpha = 0.35f)) }
}

/** One square per set: a filled one is done, the current one blinks, the rest are empty. */
@Composable
fun SetPips(total: Int, done: Int, modifier: Modifier = Modifier) {
    val blink by androidx.compose.animation.core.rememberInfiniteTransition(label = "pip").animateFloat(
        0.35f, 1f, androidx.compose.animation.core.infiniteRepeatable(tween(600), androidx.compose.animation.core.RepeatMode.Reverse), label = "pip",
    )
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(total) { i ->
            val filled = i < done
            val current = i == done
            val pop = remember { Animatable(1f) }
            LaunchedEffect(filled) { if (filled) { pop.snapTo(1.5f); pop.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 500f)) } }
            Box(
                Modifier.size(22.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value }
                    .background(if (filled) Px.White else if (current) Px.Glow.copy(alpha = blink * 0.45f) else Color.Transparent)
                    .border(3.dp, if (filled) Px.White else if (current) Px.Glow else Px.DoneBorder.copy(alpha = 0.7f)),
            )
        }
    }
}

/** A bar split into one block per set of the whole workout; finished blocks are lit. */
@Composable
fun SegmentBar(total: Int, done: Int, modifier: Modifier = Modifier) {
    Row(modifier.height(14.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        repeat(total) { i ->
            val lit by animateFloatAsState(if (i < done) 1f else 0f, tween(350), label = "seg")
            Box(
                Modifier.weight(1f).fillMaxHeight()
                    .background(androidx.compose.ui.graphics.lerp(MaterialTheme.colorScheme.surfaceContainerHighest, Px.White, lit))
                    .border(2.dp, Px.Outline),
            )
        }
    }
}

/** A pixel dialog box with a typewriter effect; [line] changes restart the typing. */
@Composable
fun SpeechBubble(line: String, modifier: Modifier = Modifier) {
    var shown by remember(line) { mutableStateOf(0) }
    LaunchedEffect(line) { shown = 0; while (shown < line.length) { delay(32); shown++ } }
    Box(
        modifier.background(Color(0xFF12061F)).border(3.dp, Px.Glow).padding(horizontal = 12.dp, vertical = 9.dp),
    ) {
        // a hidden copy of the full line keeps the box from resizing while it types
        Text(line, style = MaterialTheme.typography.titleMedium, color = Color.Transparent)
        Text(line.take(shown) + if (shown < line.length) "\u258C" else "", style = MaterialTheme.typography.titleMedium, color = Px.White)
    }
}

object Lines {
    private val start = listOf("Let's go.", "Time to get strong.", "No excuses today.", "Show me what you've got.")
    private val after = listOf("Nice. {n} more.", "Good. {n} to go.", "Keep it up. {n} left.", "Easy. {n} more.")
    private val last = listOf("Last one. Finish it.", "Final set. Give it all.")
    private val next = listOf("New exercise. Focus.", "Next up. Stay sharp.", "Switch. Breathe in.")
    private val skip = listOf("Skipping? Really?", "Running away, huh.", "Fine. Moving on.")
    private val done = listOf("Quest complete!", "Victory!", "You crushed it.")
    fun forSet(setNumber: Int, setCount: Int, exerciseNumber: Int, doneSets: Int, remainingTotal: Int): String = when {
        doneSets == 0 -> start.random()
        setNumber == 1 -> next.random()
        remainingTotal <= 1 -> last.random()
        else -> after.random().replace("{n}", remainingTotal.toString())
    }
    fun skipped() = skip.random()
    fun finished() = done.random()
}


