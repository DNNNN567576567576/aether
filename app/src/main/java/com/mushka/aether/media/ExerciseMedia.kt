package com.mushka.aether.media

import android.content.Context
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.widget.ImageView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.mushka.aether.data.Exercise
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Demonstration for an exercise: the animated WebP (or GIF/still) bundled as assets/media/<exerciseId>.<ext>.
 * Exercises without a file show a "no demonstration" note.
 */
data class Clip(val assetPath: String)

object ExerciseMedia {
    private val image = setOf("webp", "gif", "png", "jpg", "jpeg")
    private var assetNames: Set<String>? = null

    private fun assets(ctx: Context) = assetNames ?: (ctx.assets.list("media")?.toSet() ?: emptySet()).also { assetNames = it }

    suspend fun find(ctx: Context, e: Exercise): Clip? = withContext(Dispatchers.IO) {
        assets(ctx).firstOrNull { it.substringBeforeLast('.') == e.id && it.substringAfterLast('.').lowercase().let { x -> x in image } }
            ?.let { Clip("media/$it") }
    }

    fun decode(ctx: Context, assetPath: String): Drawable? = runCatching {
        ImageDecoder.decodeDrawable(ImageDecoder.createSource(ctx.assets, assetPath))
    }.getOrNull()
}

private val frame = Modifier.fillMaxWidth().aspectRatio(16f / 9f)

/** Loads the demonstration for an exercise and shows it, with loading and missing states. */
@Composable
fun ExerciseMediaView(e: Exercise, missing: @Composable () -> Unit) {
    ExerciseAnimations[e.id]?.let { FigureDemo(it, frame); return } // code-drawn demo wins over a media file
    val ctx = LocalContext.current
    val state = produceState<Pair<Boolean, Clip?>>(false to null, e.id) { value = true to ExerciseMedia.find(ctx, e) }.value
    val clip = state.second
    when {
        !state.first -> Box(frame.clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh), Alignment.Center) {
            CircularProgressIndicator()
        }
        clip == null -> missing()
        // key(): a new exercise must get a fresh player; an AndroidView's factory only runs once per composition.
        else -> key(clip.assetPath) { Box(
            frame.clip(RoundedCornerShape(14.dp)).background(Color.Black).border(1.dp, Color(0xFF3A2A5E), RoundedCornerShape(14.dp)),
        ) {
            GifView(clip.assetPath, Modifier.fillMaxSize())
        } }
    }
}

/** GIF / animated WebP play natively via ImageDecoder; still images just display. */
@Composable
private fun GifView(assetPath: String, modifier: Modifier) {
    val ctx = LocalContext.current
    val result = produceState<Pair<Boolean, Drawable?>>(false to null, assetPath) {
        value = true to withContext(Dispatchers.IO) { ExerciseMedia.decode(ctx, assetPath) }
    }.value
    val drawable = result.second
    when {
        !result.first -> Box(modifier, Alignment.Center) { CircularProgressIndicator() }
        drawable == null -> Box(modifier, Alignment.Center) { Text("Couldn't load this image", color = MaterialTheme.colorScheme.error) }
        else -> AndroidView(
            factory = { c -> ImageView(c).apply { scaleType = ImageView.ScaleType.FIT_CENTER; setImageDrawable(drawable); (drawable as? AnimatedImageDrawable)?.start() } },
            modifier = modifier,
        )
    }
}
