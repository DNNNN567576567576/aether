package com.mushka.aether.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * Pixel-dungeon building blocks. These deliberately shadow the Material 3 Card/Button/OutlinedButton inside this package
 * (same-package declarations beat the `material3.*` star import), so every screen picks up the chunky outlined look
 * without touching its call sites.
 */

private val PixelRadius = 8.dp
private val PixelOutline = 3.dp

/** The hard dark "ledge" under a pixel card or button. */
private fun Modifier.ledge(edge: Dp = 4.dp) = drawBehind {
    drawRoundRect(Px.Outline, topLeft = Offset(0f, edge.toPx()), size = size, cornerRadius = CornerRadius(PixelRadius.toPx()))
}

/** Violet energy glow; only for things that are active or the one main action on a screen. */
fun Modifier.glow(color: Color = Px.Glow, radius: Dp = 14.dp): Modifier =
    shadow(radius, androidx.compose.foundation.shape.RoundedCornerShape(PixelRadius), clip = false, ambientColor = color, spotColor = color)

@Composable
fun Card(
    modifier: Modifier = Modifier,
    colors: CardColors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    border: BorderStroke? = null,
    content: @Composable ColumnScope.() -> Unit,
) = androidx.compose.material3.Card(
    modifier.ledge(),
    shape = MaterialTheme.shapes.medium,
    colors = colors,
    border = border ?: BorderStroke(PixelOutline, Px.Outline),
    content = content,
)

/** Springs the whole button (glow and ledge included) down a little while it is pressed. */
@Composable
private fun pressScale(source: MutableInteractionSource): Modifier {
    val pressed by source.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) 0.93f else 1f, spring(dampingRatio = 0.45f, stiffness = 700f), label = "press")
    return Modifier.graphicsLayer { scaleX = s; scaleY = s }
}

@Composable
fun Button(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    androidx.compose.material3.Button(
        onClick,
        pressScale(source).then(if (enabled) modifier.glow(radius = 10.dp).ledge() else modifier.ledge()).defaultMinSize(minHeight = 48.dp),
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        colors = colors,
        border = BorderStroke(PixelOutline, Px.Outline),
        contentPadding = contentPadding,
        interactionSource = source,
        content = content,
    )
}

@Composable
fun OutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    androidx.compose.material3.Button(
        onClick,
        pressScale(source).then(modifier.ledge()).defaultMinSize(minHeight = 48.dp),
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh, contentColor = MaterialTheme.colorScheme.onSurface,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainer, disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        border = BorderStroke(PixelOutline, Px.Outline),
        contentPadding = contentPadding,
        interactionSource = source,
        content = content,
    )
}
