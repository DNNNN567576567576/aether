package com.mushka.aether.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/** Near-black with a soft purple glow centred [glowY] of the way down, where the hero sits. */
@Composable
fun HeavenBackdrop(modifier: Modifier = Modifier, glowY: Float = 0.34f) {
    Canvas(modifier.fillMaxSize()) {
        drawRect(Palette.Bg)
        drawRect(Brush.radialGradient(listOf(Palette.Violet.copy(alpha = 0.40f), Palette.Violet.copy(alpha = 0.12f), Color.Transparent), Offset(size.width / 2, size.height * glowY), size.width * 1.0f))
    }
}
