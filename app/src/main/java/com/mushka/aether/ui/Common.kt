package com.mushka.aether.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mushka.aether.R
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.Flow
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.mushka.aether.data.toDate

/** Pixel-dungeon palette from the design board: deep purples, one glowing violet, white highlights, near-black outlines. */
object Px {
    val Outline = Color(0xFF050208)
    val Violet = Color(0xFF8A3FFC)
    val Glow = Color(0xFFB378FF)
    val DoneBorder = Color(0xFF7B3FE4)
    val White = Color(0xFFFFFFFF)
}

val Colors = darkColorScheme(
    primary = Px.Violet,
    onPrimary = Px.White,
    primaryContainer = Color(0xFF4F2490),
    onPrimaryContainer = Color(0xFFF8F4FF),
    secondary = Px.Glow,
    onSecondary = Px.Outline,
    secondaryContainer = Color(0xFF1A0B30),
    onSecondaryContainer = Color(0xFFF8F4FF),
    tertiary = Color(0xFFE5D4FF),
    background = Color(0xFF1C0C33),
    onBackground = Color(0xFFF8F4FF),
    surface = Color(0xFF1C0C33),
    onSurface = Color(0xFFF8F4FF),
    surfaceVariant = Color(0xFF3A1D60),
    onSurfaceVariant = Color(0xFFC1A8E6),
    surfaceContainerLowest = Color(0xFF140826),
    surfaceContainerLow = Color(0xFF241044),
    surfaceContainer = Color(0xFF2E1654),
    surfaceContainerHigh = Color(0xFF3A1D66),
    surfaceContainerHighest = Color(0xFF4C2680),
    outline = Px.DoneBorder,
    outlineVariant = Color(0xFF4C2680),
    error = Color(0xFFFF5470),
)

// One bold-looking pixel face for every weight, so Compose never fakes a bold on top of it.
private val Jersey = FontFamily(
    Font(R.font.jersey_10, FontWeight.Normal), Font(R.font.jersey_10, FontWeight.Medium),
    Font(R.font.jersey_10, FontWeight.SemiBold), Font(R.font.jersey_10, FontWeight.Bold),
)

/** Jersey 10 renders small for its point size, so scale it up; its digits are unambiguous (Pixelify's 5 read as an S). */
private fun TextStyle.pixel() = copy(fontFamily = Jersey, fontSize = fontSize * 1.28f, lineHeight = lineHeight * 1.2f)

/** Pixel font for headings, buttons and numbers; the system font stays for body text and inputs so small text remains readable. */
private val Type = Typography().let { t ->
    t.copy(
        displayLarge = t.displayLarge.pixel(), displayMedium = t.displayMedium.pixel(), displaySmall = t.displaySmall.pixel(),
        headlineLarge = t.headlineLarge.pixel(), headlineMedium = t.headlineMedium.pixel(), headlineSmall = t.headlineSmall.pixel(),
        titleLarge = t.titleLarge.pixel(), titleMedium = t.titleMedium.pixel(), titleSmall = t.titleSmall.pixel(),
        labelLarge = t.labelLarge.pixel(), labelMedium = t.labelMedium.pixel(), labelSmall = t.labelSmall.pixel(),
    )
}

private val PixelShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp), small = RoundedCornerShape(6.dp), medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(10.dp), extraLarge = RoundedCornerShape(12.dp),
)

@Composable
fun WorkoutTheme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = Colors, typography = Type, shapes = PixelShapes) {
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

private val dateFmt = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.getDefault())
private val shortDateFmt = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())
fun Long.formatDate(): String = toDate().format(dateFmt)
fun Long.formatShortDate(): String = toDate().format(shortDateFmt)
fun Double.kg(): String = if (this % 1.0 == 0.0) "%.0f".format(this) else "%.1f".format(this)
fun formatDuration(ms: Long): String {
    val s = ms / 1000
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
}

const val UNIT = "kg"
