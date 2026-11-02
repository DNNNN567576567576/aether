package com.mushka.aether.media

import android.content.Context
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.widget.ImageView
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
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
import java.io.File

/**
 * Demonstration for an exercise: the GIF (or video) bundled as assets/media/<exerciseId>.<ext>.
 * Exercises without a file show a "no demonstration" note.
 */
data class Clip(val video: Boolean, val assetPath: String)

object ExerciseMedia {
    private val video = setOf("mp4", "webm", "3gp", "mkv")
    private val image = setOf("webp", "gif", "png", "jpg", "jpeg")
    private var assetNames: Set<String>? = null

    private fun assets(ctx: Context) = assetNames ?: (ctx.assets.list("media")?.toSet() ?: emptySet()).also { assetNames = it }

    suspend fun find(ctx: Context, e: Exercise): Clip? = withContext(Dispatchers.IO) {
        assets(ctx).firstOrNull { it.substringBeforeLast('.') == e.id && it.substringAfterLast('.').lowercase().let { x -> x in video || x in image } }
            ?.let { Clip(it.substringAfterLast('.').lowercase() in video, "media/$it") }
    }

    /** VideoView can't read from assets, so bundled videos are copied to cache once. */
    fun playableFile(ctx: Context, c: Clip): File = File(ctx.cacheDir, c.assetPath.substringAfter('/')).also { out ->
        if (!out.exists()) ctx.assets.open(c.assetPath).use { input -> out.outputStream().use { input.copyTo(it) } }
    }

    fun decode(ctx: Context, assetPath: String): Drawable? = runCatching {
        ImageDecoder.decodeDrawable(ImageDecoder.createSource(ctx.assets, assetPath))
    }.getOrNull()
}

private val frame = Modifier.fillMaxWidth().aspectRatio(16f / 9f)

/** Loads the demonstration for an exercise and shows it, with loading and missing states. */
@Composable
fun ExerciseMediaView(e: Exercise, missing: @Composable () -> Unit) {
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
            // one look for every clip: dark stone frame, a violet tint, faint scanlines and a vignette
            frame.background(Color(0xFF1A0B30)).border(4.dp, Color(0xFF050208)).padding(4.dp).border(2.dp, Color(0xFF7B3FE4)).padding(2.dp)
                .background(Color.Black).drawWithContent {
                    drawContent()
                    drawRect(Color(0xFF7A3CFF).copy(alpha = 0.20f))
                    val step = 4.dp.toPx(); var y = 0f
                    while (y < size.height) { drawRect(Color.Black.copy(alpha = 0.16f), Offset(0f, y), Size(size.width, 1.6.dp.toPx())); y += step }
                    drawRect(Brush.radialGradient(listOf(Color.Transparent, Color(0xAA12061F)), center, size.maxDimension * 0.72f))
                },
        ) {
            if (clip.video) {
                val file = produceState<File?>(null, clip) { value = withContext(Dispatchers.IO) { ExerciseMedia.playableFile(ctx, clip) } }.value
                if (file != null) AndroidView(
                    factory = { c ->
                        VideoView(c).apply {
                            setOnPreparedListener { it.isLooping = true; it.setVolume(0f, 0f); start() }
                            setVideoPath(file.path)
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            } else GifView(clip.assetPath, Modifier.fillMaxSize())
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
