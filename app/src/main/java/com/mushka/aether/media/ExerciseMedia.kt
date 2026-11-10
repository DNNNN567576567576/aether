package com.mushka.aether.media

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.mushka.aether.data.Exercise

private val frame = Modifier.fillMaxWidth().aspectRatio(16f / 9f)

/** Shows the code-drawn demonstration for an exercise, or [missing] when it has none. */
@Composable
fun ExerciseMediaView(e: Exercise, missing: @Composable () -> Unit) {
    val figure = ExerciseAnimations[e.id]
    if (figure != null) FigureDemo(figure, frame) else missing()
}
