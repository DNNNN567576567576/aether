package com.mushka.aether.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import com.mushka.aether.R
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.Flow

/** Purple, gold, black and ivory; gold is for lines, borders and small caps labels. */
object Palette {
    val Bg = Color(0xFF08050E)
    val Violet = Color(0xFF4B1C86)
    val Glow = Violet
    val Accent = Color(0xFFB79BE0)
    val Border = Color(0xFF3A2A5E)
    val Gold = Color(0xFFCDA349)
    val White = Color(0xFFFFFFFF)
    val Text = Color(0xFFF1E8D4)
    val Secondary = Color(0xFFD9CCEB)
    val Surface = Color(0xFF12081F)
    val Surface2 = Color(0xFF1A0B2E)
    val Track = Color(0xFF241638)
    val End = Color(0xFFE7A1B8)
}

val Colors = darkColorScheme(
    primary = Palette.Accent,
    onPrimary = Palette.Text,
    primaryContainer = Palette.Surface2,
    onPrimaryContainer = Palette.Text,
    secondary = Palette.Accent,
    onSecondary = Palette.Bg,
    secondaryContainer = Palette.Surface,
    onSecondaryContainer = Palette.Text,
    tertiary = Palette.Gold,
    background = Palette.Bg,
    onBackground = Palette.Text,
    surface = Palette.Surface,
    onSurface = Palette.Text,
    surfaceVariant = Palette.Track,
    onSurfaceVariant = Palette.Secondary,
    surfaceContainerLowest = Palette.Bg,
    surfaceContainerLow = Palette.Surface,
    surfaceContainer = Palette.Surface,
    surfaceContainerHigh = Palette.Surface2,
    surfaceContainerHighest = Palette.Surface2,
    outline = Palette.Border,
    outlineVariant = Palette.Border,
    error = Color(0xFFFF5470),
)

// Variable font files, instanced per weight.
@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private fun vf(res: Int, w: FontWeight, style: FontStyle = FontStyle.Normal) = Font(res, w, style, variationSettings = FontVariation.Settings(FontVariation.weight(w.weight)))
val Cinzel = FontFamily(vf(R.font.cinzel, FontWeight.Normal), vf(R.font.cinzel, FontWeight.SemiBold), vf(R.font.cinzel, FontWeight.Bold))
val Garamond = FontFamily(
    vf(R.font.eb_garamond, FontWeight.Normal), vf(R.font.eb_garamond, FontWeight.Medium), vf(R.font.eb_garamond, FontWeight.SemiBold), vf(R.font.eb_garamond, FontWeight.Bold),
    vf(R.font.eb_garamond_italic, FontWeight.Normal, FontStyle.Italic), vf(R.font.eb_garamond_italic, FontWeight.Medium, FontStyle.Italic),
)

/** Cinzel for display/headline styles and big numbers; EB Garamond (runs small, so sizes are bumped) for everything else. */
private val Type = Typography().let { t ->
    fun TextStyle.cz() = copy(fontFamily = Cinzel)
    fun TextStyle.gm(sp: Int) = copy(fontFamily = Garamond, fontSize = sp.sp)
    t.copy(
        displayLarge = t.displayLarge.cz(), displayMedium = t.displayMedium.cz(), displaySmall = t.displaySmall.cz(),
        headlineLarge = t.headlineLarge.cz(), headlineMedium = t.headlineMedium.cz(), headlineSmall = t.headlineSmall.cz(),
        titleLarge = t.titleLarge.gm(24), titleMedium = t.titleMedium.gm(18), titleSmall = t.titleSmall.gm(16),
        bodyLarge = t.bodyLarge.gm(18), bodyMedium = t.bodyMedium.gm(17), bodySmall = t.bodySmall.gm(16),
        labelLarge = t.labelLarge.gm(17), labelMedium = t.labelMedium.gm(15), labelSmall = t.labelSmall.gm(13),
    )
}

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp), small = RoundedCornerShape(10.dp), medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(16.dp), extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun WorkoutTheme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = Colors, typography = Type, shapes = AppShapes) {
    // A surface sets the default text colour; without it, text outside a Card/Scaffold would be black on the dark background.
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground, content = content)
}

/** Collects a Room flow, re-creating it only when [key] changes. */
@Composable
fun <T> rememberFlow(key: Any?, initial: T, flow: () -> Flow<T>): T =
    remember(key) { flow() }.collectAsStateWithLifecycle(initial).value

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) =
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = modifier.padding(vertical = 8.dp))

@Composable
fun ConfirmDialog(title: String, text: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = { Text(text) },
    confirmButton = { TextButton(onClick = { onDismiss(); onConfirm() }) { Text(confirm) } },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
)

fun formatDuration(ms: Long): String {
    val s = ms / 1000
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
}

