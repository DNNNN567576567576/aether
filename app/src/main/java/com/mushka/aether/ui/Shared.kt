@file:OptIn(ExperimentalMaterial3Api::class)

package com.mushka.aether.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.launch
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.mushka.aether.R
import com.mushka.aether.back
import com.mushka.aether.data.Exercise
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun BackButton(nav: NavHostController) = PixelIconButton(PixelGlyph.Back, "Back", { nav.back() })

/** Fades and slides its content in from slightly below; [order] staggers siblings so they arrive one after another. */
@Composable
fun Appear(visible: Boolean, order: Int, content: @Composable () -> Unit) = AnimatedVisibility(
    visible,
    enter = fadeIn(tween(420, delayMillis = order * 70)) +
        slideInVertically(tween(420, delayMillis = order * 70, easing = FastOutSlowInEasing)) { it / 3 },
) { content() }

/** Floating pixel sparks that twinkle, for the cinematic backdrop. */
@Composable
fun Sparkles(modifier: Modifier = Modifier) {
    val phase by rememberInfiniteTransition(label = "sparks").animateFloat(
        0f, 1f, infiniteRepeatable(tween(5200, easing = LinearEasing)), label = "sparks",
    )
    val seeds = remember { val r = Random(11); List(34) { Triple(r.nextFloat(), r.nextFloat(), r.nextFloat()) } }
    val colors = listOf(Color.White, Px.Glow, Color(0xFFFF6FB5), Px.Glow)
    Canvas(modifier) {
        val cell = 3.dp.toPx()
        seeds.forEachIndexed { i, (x, y, s) ->
            val tw = (sin(((phase * (1 + i % 3)) + s) * 2.0 * PI).toFloat() + 1f) / 2f
            val side = if (i % 6 == 0) cell * 2 else cell
            drawRect(
                colors[i % colors.size].copy(alpha = 0.12f + 0.7f * tw),
                Offset(floor(x * size.width / cell) * cell, floor(y * size.height / cell) * cell), Size(side, side),
            )
        }
    }
}

@Composable
fun EmptyCard(text: String) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Mascot(scale = 3, aura = false)
            Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun MissingCard(text: String, buttonLabel: String? = null, onButton: () -> Unit = {}) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PixelIcon(PixelGlyph.Warn, 24.dp, MaterialTheme.colorScheme.tertiary)
                Spacer(Modifier.width(8.dp))
                Text("No demonstration", fontWeight = FontWeight.SemiBold)
            }
            Text(text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
            if (buttonLabel != null) OutlinedButton(onClick = onButton, Modifier.padding(top = 12.dp).fillMaxWidth()) { Text(buttonLabel) }
        }
    }
}

/** Written technique for an exercise; sections the plan left empty are skipped. */
@Composable
fun Technique(e: Exercise) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Section("Overview", e.summary)
        Section("Starting position", e.startPosition)
        Section("Ending position", e.endPosition)
        Section("Step-by-step technique", e.steps, numbered = true)
        Section("Breathing", e.breathing)
        Section("Common mistakes", e.mistakes, bullets = true)
    }
}

@Composable
private fun Section(title: String, body: String, numbered: Boolean = false, bullets: Boolean = false) {
    if (body.isBlank()) return
    Column {
        SectionTitle(title)
        if (!numbered && !bullets) Text(body, style = MaterialTheme.typography.bodyLarge)
        else body.lines().filter { it.isNotBlank() }.forEachIndexed { i, line ->
            Row(Modifier.padding(vertical = 3.dp)) {
                Text(if (numbered) "${i + 1}." else "\u2022", color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(28.dp))
                Text(line, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

