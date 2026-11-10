package com.mushka.aether.media

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.mushka.aether.data.Exercise

private val frame = Modifier.fillMaxWidth().aspectRatio(16f / 9f)

/** Shows the code-drawn demonstration for an exercise (PlanFileTest checks every plan id has one). */
@Composable
fun ExerciseMediaView(e: Exercise) {
    ExerciseAnimations[e.id]?.let { FigureDemo(it, frame) }
}
