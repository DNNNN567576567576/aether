package com.mushka.aether.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.mushka.aether.App
import com.mushka.aether.data.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

/** Mascot scale (device px per art unit) that makes the angel [heightDp] tall. */
@Composable
fun artScale(heightDp: Float): Int = (heightDp * LocalDensity.current.density / 73f).roundToInt().coerceAtLeast(2)

@Composable
fun GoldLine(width: Dp) = Box(Modifier.width(width).height(1.dp).background(Palette.Gold))

// KJV, Monday to Sunday.
private val Verses = listOf(
    "They shall mount up with wings as eagles; they shall run, and not be weary." to "Isaiah 40:31",
    "I can do all things through Christ which strengtheneth me." to "Philippians 4:13",
    "It is God that girdeth me with strength, and maketh my way perfect." to "Psalm 18:32",
    "He giveth power to the faint; and to them that have no might he increaseth strength." to "Isaiah 40:29",
    "Be strong and of a good courage." to "Joshua 1:9",
    "The joy of the LORD is your strength." to "Nehemiah 8:10",
    "I have fought a good fight, I have finished my course, I have kept the faith." to "2 Timothy 4:7",
)

/** Pointed church-arch path (equilateral ogive) with straight sides; [topOnly] gives just the curve, left to right over the apex. */
private fun archPath(x0: Float, top: Float, w: Float, bottom: Float, topOnly: Boolean = false) = Path().apply {
    val sy = top + w * 0.866f   // spring line: where the straight sides end
    if (topOnly) moveTo(x0, sy) else { moveTo(x0, bottom); lineTo(x0, sy) }
    arcTo(Rect(x0, sy - w, x0 + 2 * w, sy + w), 180f, 60f, false)
    arcTo(Rect(x0 - w, sy - w, x0 + w, sy + w), 300f, 60f, false)
    if (!topOnly) { lineTo(x0 + w, bottom); close() }
}

/** The framed icon panel: gold-edged arch, the angel standing inside. */
@Composable
private fun ArchPanel(height: Dp) {
    val s = height.value / 370f
    Box(Modifier.size(220.dp * s, height), contentAlignment = Alignment.BottomCenter) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = 1.4.dp.toPx(); val w = size.width; val h = size.height
            val outer = archPath(sw / 2, sw / 2, w - sw, h - sw / 2)
            drawPath(outer, Brush.radialGradient(listOf(Palette.Violet.copy(alpha = 0.9f), Palette.Surface), Offset(w / 2, h * 0.34f), h * 0.7f))
            drawPath(outer, Palette.Gold, style = Stroke(sw))
            val i = 9.dp.toPx() * s
            drawPath(archPath(i, i, w - 2 * i, h - i), Palette.Gold.copy(alpha = 0.6f), style = Stroke(0.6.dp.toPx()))
        }
        Mascot(scale = artScale(230f * s), modifier = Modifier.padding(bottom = 38.dp * s))
    }
}

/** The chosen day's workout (today by default), a blessing for the day and one big button. */
@Composable
fun HomeScreen(nav: NavHostController) {
    val dao = App.dao
    val routines = rememberFlow(Unit, emptyList()) { dao.routines() }
    val items = rememberFlow(Unit, emptyList()) { dao.allItems() }
    val active = rememberFlow(Unit, null) { dao.activeSession() }
    val scope = rememberCoroutineScope()
    // Shown day (0 = Monday); not persisted, so reopening the app shows today again.
    var dayIdx by rememberSaveable { mutableIntStateOf(LocalDate.now().dayOfWeek.ordinal) }
    val day = DAYS[dayIdx]
    val selected = routines.firstOrNull { it.on(day) } ?: routines.firstOrNull()
    val hasItems = items.any { it.routineId == selected?.id }
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val fade by animateFloatAsState(if (shown) 1f else 0f, tween(1200), label = "fade")
    val (verse, ref) = Verses[dayIdx]

    Box(Modifier.fillMaxSize()) {
        HeavenBackdrop()
        BoxWithConstraints(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 32.dp)) {
            // A tall panel normally; it shrinks on short screens so it never overlaps the verse or the button.
            val mh = maxHeight
            val panel = minOf(370.dp, mh * 0.45f)
            Column(Modifier.fillMaxSize().padding(bottom = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(minOf(60.dp, mh * 0.06f)))
                Text("AETHER", fontFamily = Cinzel, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 10.sp, color = Palette.Text, maxLines = 1)
                Spacer(Modifier.height(28.dp))
                Box(Modifier.graphicsLayer { alpha = fade; compositingStrategy = CompositingStrategy.ModulateAlpha }) { ArchPanel(panel) }
                if (selected == null) {
                    Spacer(Modifier.height(24.dp))
                    EmptyCard("No workouts yet.")
                } else {
                    Spacer(Modifier.height(30.dp))
                    Appear(shown, 2) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { dayIdx = (dayIdx + 6) % 7 }, modifier = Modifier.size(48.dp)) {
                                    Text("‹", Modifier.semantics { contentDescription = "Previous day" }, fontFamily = Garamond, fontSize = 28.sp, color = Palette.Gold)
                                }
                                Text(
                                    day.getDisplayName(TextStyle.FULL, Locale.getDefault()), Modifier.widthIn(min = 120.dp).pointerInput(Unit) { detectTapGestures(onDoubleTap = { dayIdx = LocalDate.now().dayOfWeek.ordinal }) }, textAlign = TextAlign.Center,
                                    fontFamily = Garamond, fontStyle = FontStyle.Italic, fontSize = 22.sp, color = Palette.Accent,
                                )
                                IconButton(onClick = { dayIdx = (dayIdx + 1) % 7 }, modifier = Modifier.size(48.dp)) {
                                    Text("›", Modifier.semantics { contentDescription = "Next day" }, fontFamily = Garamond, fontSize = 28.sp, color = Palette.Gold)
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                selected.name, fontFamily = Cinzel, fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center, color = Palette.Text,
                            )
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                if (selected != null) {
                    Text(
                        "“$verse”", Modifier.widthIn(max = 290.dp), fontFamily = Garamond, fontStyle = FontStyle.Italic,
                        fontSize = 17.sp, color = Palette.Secondary, textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(ref.uppercase(), fontFamily = Cinzel, fontSize = 11.sp, letterSpacing = 3.sp, color = Palette.Gold)
                    Spacer(Modifier.height(22.dp))
                    PrimaryButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { if (active != null) nav.navigate("workout") else scope.launch { App.startSession(selected); nav.navigate("warmup") } },
                        enabled = active != null || hasItems,
                    ) { BtnText(if (active != null) "Resume" else "Begin") }
                    Spacer(Modifier.height(10.dp))
                    OutlinedPrimaryButton({ nav.navigate("exercises") }, Modifier.fillMaxWidth()) { BtnText("Exercises") }
                }
            }
        }
    }
}
