package dev.zoltex.reelease.ui.theme

import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.zoltex.reelease.R

object Palette {
    val Bg = Color(0xFF262624)
    val Surface = Color(0xFF30302E)
    val SurfaceActive = Color(0xFF393937)
    val Line = Color(0xFF3E3E3A)
    val Text = Color(0xFFFAF9F5)
    val TextSecondary = Color(0xFF9C9A92)
    val TextSoft = Color(0xFFC2C0B6)
    val Cream = Color(0xFFEDE3CF)
    val OnCream = Color(0xFF14120F)
    val Well = Color(0xFF24221E)
    val ToggleOff = Color(0xFF2C2A26)
    val KnobOff = Color(0xFF6B655C)
    val Bar = Color(0xFF4A4945)
    val Placeholder = Color(0xFF5A554D)
    val Scrim = Color(0xB8141312)
    val HoldFill = Color(0xFF3A2F2F)
}

val Lora = FontFamily(
    Font(R.font.lora_medium, FontWeight.Medium),
    Font(R.font.lora_semibold, FontWeight.SemiBold),
)

val Manrope = FontFamily(
    Font(R.font.manrope_medium, FontWeight.Medium),
    Font(R.font.manrope_semibold, FontWeight.SemiBold),
    Font(R.font.manrope_bold, FontWeight.Bold),
)

private val trimmed = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

fun serif(size: Int, weight: FontWeight = FontWeight.SemiBold, color: Color = Palette.Text, lineHeight: Float = 1.2f) = TextStyle(
    fontFamily = Lora,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = (size * lineHeight).sp,
    letterSpacing = (-0.01).em,
    color = color,
    lineHeightStyle = trimmed,
)

fun sans(size: Int, weight: FontWeight = FontWeight.SemiBold, color: Color = Palette.Text, lineHeight: Float = 1.35f) = TextStyle(
    fontFamily = Manrope,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = (size * lineHeight).sp,
    color = color,
    lineHeightStyle = trimmed,
)

@Composable
fun ReeleaseTheme(content: @Composable () -> Unit) {
    val colors = darkColorScheme(
        primary = Palette.Cream,
        onPrimary = Palette.OnCream,
        background = Palette.Bg,
        onBackground = Palette.Text,
        surface = Palette.Surface,
        onSurface = Palette.Text,
        outline = Palette.Line,
    )
    MaterialTheme(colorScheme = colors) {
        CompositionLocalProvider(
            LocalTextSelectionColors provides TextSelectionColors(Palette.Cream, Palette.Cream.copy(alpha = 0.3f)),
            content = content,
        )
    }
}
