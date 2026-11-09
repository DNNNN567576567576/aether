package com.mushka.aether.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Shadows material3.Card inside this package (same-package declarations beat the star import): calm rounded surface with a hairline. */
@Composable
fun Card(
    modifier: Modifier = Modifier,
    colors: CardColors = CardDefaults.cardColors(containerColor = Palette.Surface),
    content: @Composable ColumnScope.() -> Unit,
) = androidx.compose.material3.Card(modifier, shape = MaterialTheme.shapes.large, colors = colors, border = BorderStroke(1.dp, Palette.Border), content = content)

/** Button label: Cinzel SemiBold caps, widely spaced. */
@Composable
fun BtnText(text: String, spacing: Int = 6) =
    Text(text.uppercase(), fontFamily = Cinzel, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, letterSpacing = spacing.sp, maxLines = 1, softWrap = false)

/** The app's 60dp, 4dp-radius button: deep purple with a thin gold outline. */
@Composable
fun PrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.buttonColors(containerColor = Palette.Surface2, contentColor = Palette.Text, disabledContainerColor = Palette.Surface, disabledContentColor = Palette.Border),
    content: @Composable RowScope.() -> Unit,
) = androidx.compose.material3.Button(onClick, modifier.height(60.dp), enabled, RoundedCornerShape(4.dp), colors, border = BorderStroke(1.dp, if (enabled) Palette.Gold else Palette.Border), content = content)

@Composable
fun OutlinedPrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    borderColor: Color = Palette.Border,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) = androidx.compose.material3.OutlinedButton(
    onClick, modifier.height(60.dp), shape = RoundedCornerShape(4.dp), border = BorderStroke(1.dp, borderColor),
    colors = ButtonDefaults.outlinedButtonColors(contentColor = Palette.Accent), contentPadding = contentPadding, content = content,
)
