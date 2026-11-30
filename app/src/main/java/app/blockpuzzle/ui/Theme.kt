package app.blockpuzzle.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.blockpuzzle.R
import app.blockpuzzle.domain.Accent

/** PRD 9. */
object Palette {
    val Ground = Color(0xFFFFF0F5)
    val Ink = Color(0xFF3D1029)
    val SecondaryText = Color(0xFF5C2A44)
    val SoftLine = Color(0xFFC99BB0)
    val PalePink = Color(0xFFF8DCE7)
    val Strong = Color(0xFFFFD166)
    val SoftBorder = Color(0xFFF3A9C4)
    val Petal = Color(0xFFEE7FA8)
    val White = Color(0xFFFFFFFF)
    val Scrim = Ink.copy(alpha = 0.6f)
}

val Accent.color: Color
    get() = when (this) {
        Accent.Rose -> Color(0xFFA8245F)
        Accent.Plum -> Color(0xFF6E2A7F)
        Accent.Lavender -> Color(0xFF5B4A9E)
    }

val LocalAccent = staticCompositionLocalOf { Accent.Rose.color }

/**
 * Converts mockup pixels (PRD 4) to real sizes: `factor = min(width, height) / 890` of the area the
 * screen is drawn in. [sp] is a fixed size because [BlockPuzzleTheme] pins the font scale to 1.
 */
@Immutable
data class Scale(val factor: Float) {
    fun dp(px: Number): Dp = (px.toFloat() * factor).dp
    fun sp(px: Number): TextUnit = (px.toFloat() * factor).sp

    companion object {
        fun of(width: Dp, height: Dp) = Scale(minOf(width.value, height.value) / 890f)
    }
}

val LocalScale = staticCompositionLocalOf { Scale(1f) }

private fun nunito(weight: Int) = Font(
    R.font.nunito,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

/** Nunito 700 and 900 from the bundled variable font. Devanagari falls back to the system font. */
val Nunito: FontFamily = FontFamily(nunito(700), nunito(900))

/** A text style in mockup pixels; [lineHeight] is a multiple of the font size, as in the mockup. */
fun Scale.text(px: Number, weight: Int = 900, color: Color = Palette.Ink, lineHeight: Float = 1.15f) = TextStyle(
    fontFamily = Nunito,
    fontWeight = FontWeight(weight),
    fontSize = sp(px),
    lineHeight = sp(px.toFloat() * lineHeight),
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
    platformStyle = PlatformTextStyle(includeFontPadding = false),
    color = color,
)

/** Provides the accent colour and a density whose font scale is 1, so sizes never follow the system text size. */
@Composable
fun BlockPuzzleTheme(accent: Accent, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val fixed = remember(density.density) { Density(density.density, fontScale = 1f) }
    val colors = remember(accent) {
        lightColorScheme(
            primary = accent.color,
            onPrimary = Palette.White,
            background = Palette.Ground,
            onBackground = Palette.Ink,
            surface = Palette.White,
            onSurface = Palette.Ink,
            onSurfaceVariant = Palette.SecondaryText,
            outline = Palette.SoftLine,
        )
    }
    CompositionLocalProvider(LocalDensity provides fixed, LocalAccent provides accent.color) {
        MaterialTheme(colorScheme = colors, content = content)
    }
}
