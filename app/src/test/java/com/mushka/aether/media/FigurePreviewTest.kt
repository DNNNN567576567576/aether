package com.mushka.aether.media

import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.mushka.aether.media.Bone.*
import com.mushka.aether.ui.Palette
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders every demo (plus the engine samples below) to build/figure-previews/<id>.png: 5 frames (480x270, the phone card) side by side, evenly
 * spaced over the loop, drawn by the app's own drawFigure on real Skia. No device needed:
 *   gradlew.bat testDebugUnitTest --tests "*FigurePreviewTest*"
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class FigurePreviewTest {
    @Test fun renderContactSheets() {
        val out = File("build/figure-previews").apply { mkdirs() }
        val w = 480; val h = 270 // the phone card is 16:9
        val top = 34; val n = 5
        val label = Paint().apply { color = android.graphics.Color.WHITE; textSize = 18f; isAntiAlias = true }
        for ((id, anim) in ExerciseAnimations + samples) {
            val bmp = Bitmap.createBitmap(w * n, h + top, Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(bmp).apply { drawColor(Palette.Bg.toArgb()) }
            val trails = trailsOf(anim)
            for (i in 0 until n) {
                val t = anim.duration * i / n
                c.save(); c.translate(i * w.toFloat(), top.toFloat()); c.clipRect(0, 0, w, h)
                CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(c), Size(w.toFloat(), h.toFloat())) { drawFigure(anim, t, trails) }
                c.restore()
                c.drawText("$id  t=%.2fs".format(t), i * w + 8f, 24f, label)
            }
            File(out, "$id.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    /** Not registered exercises: one sample per engine feature (closeup, props, lying), so their look stays checked. */
    private val samples: Map<String, ExerciseAnimation> = run {
        val grip = pose(UPPER_ARM_R to -6f, FOREARM_R to -80f, HAND_R to -80f)
        val curled = pose(UPPER_ARM_R to -6f, FOREARM_R to -80f, HAND_R to -120f)
        val ring = pose(UPPER_ARM_R to -30f, FOREARM_R to 120f, HAND_R to 115f)
        val ringIn = pose(UPPER_ARM_R to -26f, FOREARM_R to 108f, HAND_R to 100f)
        // Wall push-up: feet planted, body a straight lean toward the wall at screen right, hands on the pad.
        val lean = sidePose(SPINE to 160f, HEAD to 160f, THIGH_R to -20f, SHIN_R to -20f, FOOT_R to 70f, UPPER_ARM_R to 80f, FOREARM_R to 85f, HAND_R to 160f)
        val leanIn = sidePose(SPINE to 150f, HEAD to 150f, THIGH_R to -30f, SHIN_R to -30f, FOOT_R to 60f, UPPER_ARM_R to 40f, FOREARM_R to 120f, HAND_R to 170f)
        // Glute bridge: on the back, head to screen left (SPINE -90), knees up, feet flat; hips lift (SPINE -70).
        // Root.X shifts the body right so the head (3.4 heads left of the pelvis) stays in the frame.
        val lying = planted(sidePose(SPINE to -90f, HEAD to -90f, UPPER_ARM_R to 90f, FOREARM_R to 90f, HAND_R to 90f, THIGH_R to 125f, SHIN_R to 10f, FOOT_R to 90f)) + (Root.X to 1f)
        val bridge = planted(sidePose(SPINE to -68f, HEAD to -84f, UPPER_ARM_R to 92f, FOREARM_R to 90f, HAND_R to 90f, THIGH_R to 100f, SHIN_R to 18f, FOOT_R to 90f)) + (Root.X to 1f)
        // Push-up top / high plank: face down, head right; the body slopes so straight arms and toes both reach the floor.
        val plank = planted(sidePose(SPINE to 115f, HEAD to 110f, UPPER_ARM_R to 0f, FOREARM_R to 0f, HAND_R to 90f, THIGH_R to -65f, SHIN_R to -65f, FOOT_R to 10f)) + (Root.X to -0.6f)
        val wallKeys = listOf(lean, leanIn, lean).map { planted(it) + (Root.X to -1.3f) } // shift left: the wall needs room
        val hand = solve(wallKeys[0], View.SIDE).getValue(Joint.HAND_R) // the pad goes where the extended arm's hand lands
        mapOf(
            "sample-closeup" to ExerciseAnimation(View.HAND_CLOSEUP, listOf(Key(0f, grip), Key(1.5f, curled, effort = 1f), Key(3f, grip)),
                dumbbells = listOf(Dumbbell(HAND_R, -90f, 0.5f)), glow = Forearms),
            "sample-ring" to ExerciseAnimation(View.FRONT, listOf(Key(0f, ring), Key(1.5f, ringIn, effort = 1f), Key(3f, ring)),
                props = listOf(PilatesRing(HAND_R, HAND_L))),
            "sample-wallpad" to ExerciseAnimation(View.SIDE, listOf(Key(0f, wallKeys[0]), Key(1.5f, wallKeys[1], effort = 1f), Key(3f, wallKeys[2])),
                props = listOf(WallPad(hand.x, hand.y))),
            "sample-lying" to ExerciseAnimation(View.SIDE, listOf(Key(0f, lying), Key(1.5f, bridge, effort = 1f), Key(3f, lying)),
                glow = listOf(Glow(SPINE, -0.1f, -0.5f, 0.6f))),
            "sample-plank" to ExerciseAnimation(View.SIDE, listOf(Key(0f, plank, effort = 0.8f), Key(3f, plank, effort = 0.8f))),
        )
    }
}
