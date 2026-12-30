package studio.surfaces.hearing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import studio.ui.kit.Studio
import studio.ui.kit.tokens.ColorTokens
import studio.ui.kit.tokens.TypeTokens

/** Inks that can be read on the paper of any title. The page stays paper in the dark, so a night accent is darkened first. */
@Immutable
internal class RecordInk(
    colors: ColorTokens,
) {
    val paper: Color = colors.paper
    val words: Color = colors.onPaper
    val quiet: Color = colors.onPaper.copy(alpha = QUIET).compositeOver(paper)
    val hair: Color = colors.onPaper.copy(alpha = HAIR)
    val own: Color = colors.accent.inkOn(paper, colors.onPaper)
    val stamp: Color = colors.link.inkOn(paper, colors.onPaper)
    val held: Color = own.copy(alpha = WASH)

    /** The ink of a marker: the colour of a kept thing, as bright as a marker is on paper. The words stay readable through it. */
    val flag: Color = colors.pin.glowing()
    val marker: Color = flag.copy(alpha = STROKE)

    private fun Color.glowing(): Color {
        val most = maxOf(red, green, blue)
        val grey = minOf(red, green, blue) * GREY
        val glow = most - grey
        return if (glow < PALE) this else Color((red - grey) / glow, (green - grey) / glow, (blue - grey) / glow)
    }

    private fun Color.inkOn(
        paper: Color,
        fallback: Color,
    ): Color {
        var ink = this
        repeat(COATS) {
            if ((paper.luminance() + FLARE) / (ink.luminance() + FLARE) >= READABLE) return ink
            ink = Color(ink.red * COAT, ink.green * COAT, ink.blue * COAT)
        }
        return fallback
    }

    private companion object {
        const val QUIET = 0.74f
        const val HAIR = 0.2f
        const val WASH = 0.1f
        const val STROKE = 0.55f
        const val GREY = 0.8f
        const val PALE = 0.2f
        const val READABLE = 5f
        const val FLARE = 0.05f
        const val COAT = 0.92f
        const val COATS = 24
    }
}

@Immutable
internal class RecordLook(
    val ink: RecordInk,
    type: TypeTokens,
    /** Room for a time of day and a number, wider when the letters are. */
    val margin: Dp,
) {
    private val typed = type.mono.copy(color = ink.words)
    private val written = type.body.copy(color = ink.words)
    private val typedStruck = typed.copy(color = ink.quiet)
    private val writtenStruck = written.copy(color = ink.quiet)
    val who: TextStyle = type.meta.copy(color = ink.quiet, fontWeight = FontWeight.Medium)
    val own: TextStyle = who.copy(color = ink.own)
    val number: TextStyle = type.meta.copy(color = ink.quiet, textAlign = TextAlign.End)
    val stamp: TextStyle = type.meta.copy(color = ink.stamp, fontWeight = FontWeight.Bold)
    val title: TextStyle = type.narration.copy(color = ink.words)
    val sheet: TextStyle = type.label.copy(color = ink.words)

    /** What he noted himself between the lines. */
    val pencil: TextStyle = type.bodySmall.copy(color = ink.quiet, fontStyle = FontStyle.Italic)

    /** A typed record is monospaced. No phone has such letters for Devanagari: those stand in the reading size instead. */
    fun words(
        words: String,
        struck: Boolean = false,
    ): TextStyle =
        when {
            words.any { it in DEVANAGARI } -> if (struck) writtenStruck else written
            else -> if (struck) typedStruck else typed
        }
}

@Composable
internal fun recordLook(): RecordLook {
    val colors = Studio.colors
    val type = Studio.type
    // Android lets large letters grow less than small ones, so the margin is counted in the letters that stand in it.
    val margin = with(LocalDensity.current) { type.meta.fontSize.toDp() } * TIME + GUTTER.dp
    return remember(colors, type, margin) { RecordLook(RecordInk(colors), type, margin) }
}

/** The height of one line. It grows with its letters, not with the number it was given. */
internal fun Density.lineOf(style: TextStyle): Dp =
    style.fontSize.toDp() * (style.lineHeight.value / style.fontSize.value)

private val DEVANAGARI = '\u0900'..'\u097F'
private const val TIME = 2.7f
private const val GUTTER = 14
