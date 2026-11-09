@file:OptIn(ExperimentalMaterial3Api::class)

package com.mushka.aether.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.mushka.aether.back
import com.mushka.aether.data.Exercise

@Composable
fun BackButton(nav: NavHostController) = IconButton({ nav.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }

/** Fades and slides its content in from slightly below; [order] staggers siblings so they arrive one after another. */
@Composable
fun Appear(visible: Boolean, order: Int, content: @Composable () -> Unit) = AnimatedVisibility(
    visible,
    enter = fadeIn(tween(420, delayMillis = order * 70)) +
        slideInVertically(tween(420, delayMillis = order * 70, easing = FastOutSlowInEasing)) { it / 3 },
) { content() }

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
                Icon(Icons.Default.Warning, null, tint = MaterialTheme.colorScheme.tertiary)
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
                Text(if (numbered) "${i + 1}." else "\u2022", color = Palette.Accent, modifier = Modifier.width(28.dp))
                Text(line, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

