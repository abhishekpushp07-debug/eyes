package studio.ui.phone.paper

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.unit.em
import studio.kernel.Graphemes
import studio.script.model.story.PaperBar
import studio.script.model.story.TypeHabits

/**
 * What one certain machine does to a text. Its habits change how letters stand and never which letters stand there, so a line
 * can be selected, searched and answered with as the script wrote it. Without habits only black bars are left to draw.
 */
@Immutable
public class MachineText(
    private val habits: TypeHabits? = null,
) {
    /** Parts of the sheet's width and of the letter's height. Null leaves both to the page. */
    public val margin: Float? get() = habits?.let { it.margin / WHOLE }
    public val leading: Float? get() = habits?.let { SINGLE * it.leading / WHOLE }

    /** Every place on the line that shows the habit [trait]: sunken letters, pale letters, the room after a full stop. */
    public fun places(
        trait: String,
        text: String,
    ): List<TextRange> =
        when (trait) {
            TypeHabits.SINKS -> text.each(habits?.sinks)
            TypeHabits.WORN -> text.each(habits?.worn)
            TypeHabits.AFTER_STOP -> STOP.findAll(text).map { TextRange(it.range.last, it.range.last.inc()) }.toList()
            else -> emptyList()
        }

    /**
     * A black bar is ink over letters nobody knows. Its cells are kept, but there is no letter in them to be read. They are those of
     * a machine in every face, or the same bar would cover two letters on one page and four on another.
     */
    public fun print(
        text: String,
        ink: Color,
    ): AnnotatedString =
        buildAnnotatedString {
            append(text.replace(PaperBar.BLOCK, CELL))
            for (bar in PaperBar.of(listOf(text))) bar.range().let { addStyle(CELLS, it.min, it.max) }
            for (place in places(TypeHabits.SINKS, text)) addStyle(SUNK, place.min, place.max)
            for (place in places(
                TypeHabits.WORN,
                text,
            )) {
                addStyle(SpanStyle(ink.copy(alpha = PALE)), place.min, place.max)
            }
            val more = (habits?.afterStop ?: ONE) - ONE
            if (more > NONE) {
                val room = SpanStyle(letterSpacing = (more * ADVANCE).em)
                for (place in places(TypeHabits.AFTER_STOP, text)) addStyle(room, place.min, place.max)
            }
        }

    /** How this machine counts a paragraph, or null when it does not. */
    public fun count(paragraph: Int): String? = habits?.numbers?.replace(SAMPLE, "$paragraph")

    /** The whole written letter carries the habit. A vowel sign that is left behind would stand alone on a dotted circle. */
    private fun String.each(letter: String?): List<TextRange> {
        if (letter == null) return emptyList()
        var end = NONE
        return Graphemes
            .split(this)
            .map { written -> TextRange(end, end + written.length).also { end = it.max } }
            .filter { letter in substring(it.min, it.max) }
    }

    public companion object {
        /** One letter of a typewriter in parts of its size. */
        internal const val ADVANCE = 0.6f
        private const val CELL = '\u00a0'
        private const val NONE = 0
        private const val ONE = 1
        private const val SAMPLE = "1"
        private const val PALE = 0.55f
        private const val TWELFTH = 1f / 12
        private const val WHOLE = 100f
        private const val SINGLE = 1.15f

        private val CELLS = SpanStyle(fontFamily = FontFamily.Monospace)
        private val SUNK = SpanStyle(baselineShift = BaselineShift(-TWELFTH))

        /** A full stop that ends a sentence. "3.45" has none, and neither has "12. " where a paragraph is counted. */
        private val STOP = Regex("(?<!^\\d{1,3})[.!?।] ")
    }
}
