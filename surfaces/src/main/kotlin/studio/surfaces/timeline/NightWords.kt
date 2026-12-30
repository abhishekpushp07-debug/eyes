package studio.surfaces.timeline

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.AnnotatedString.Range
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import studio.kernel.StoryClock
import kotlin.math.floor

/** Every word of the night is measured once and drawn a thousand times. [width] is the room beside a thread in px. */
internal class NightWords(
    private val night: Night,
    private val measurer: TextMeasurer,
    private val letters: NightLetters,
    val width: Int,
    private val alone: Boolean,
) {
    private val titles = arrayOfNulls<TextLayoutResult>(night.notes.size)
    private val places = arrayOfNulls<TextLayoutResult>(night.notes.size)
    private val talls = arrayOfNulls<TextLayoutResult>(night.notes.size)
    private val unders = arrayOfNulls<TextLayoutResult>(night.notes.size)
    private val clocks = arrayOfNulls<TextLayoutResult>(DAY)
    private val vague = arrayOfNulls<TextLayoutResult>(DAY)
    private val lengths = HashMap<Pair<Int, Boolean>, TextLayoutResult>()
    private val days = HashMap<Long, TextLayoutResult>()

    /** How many texts have been laid out. It stands still while the night only moves. */
    var measured: Int = NONE
        private set

    val dash: TextLayoutResult = lay("–", letters.time)

    /** Alone on the screen a thread has room for the words of the paper; beside others the place is enough. */
    fun title(index: Int): TextLayoutResult =
        titles[index] ?: lay(night.notes[index].title(), letters.words).also { titles[index] = it }

    /** The same words on two lines, for where they do not fit on one. */
    fun tall(index: Int): TextLayoutResult {
        val one = title(index)
        if (!one.hasVisualOverflow) return one
        return talls[index] ?: lay(night.notes[index].title(), letters.words, TWO_LINES).also { talls[index] = it }
    }

    /** The name of the place, for one strand of two. */
    fun place(index: Int): TextLayoutResult =
        places[index] ?: lay(night.notes[index].let { it.place ?: it.words }, letters.words).also { places[index] = it }

    /** The place again, small, for the line under the words. */
    fun under(index: Int): TextLayoutResult =
        unders[index] ?: lay(night.notes[index].place.orEmpty(), letters.time).also { unders[index] = it }

    fun clock(minute: Double): TextLayoutResult {
        val of = floor(minute).toLong().mod(DAY)
        return clocks[of] ?: lay(StoryClock(of).format(), letters.time).also { clocks[of] = it }
    }

    /** Only about right. Beside other threads there may be no room for the word, but never does the time stand bare. */
    fun about(minute: Double): TextLayoutResult {
        val of = floor(minute).toLong().mod(DAY)
        vague[of]?.let { return it }
        val clock = StoryClock(of).format()
        val said = lay(night.speech.about(clock), letters.time)
        return (if (said.hasVisualOverflow) lay(ABOUT + clock, letters.time) else said).also { vague[of] = it }
    }

    fun day(minute: Double): TextLayoutResult {
        val at = floor(minute).toLong()
        return days.getOrPut(at.floorDiv(DAY.toLong())) {
            lay(night.day(minute), letters.day)
        }
    }

    /**
     * `19 minutes`: the number large, its unit as quiet as any other word. Where ten minutes need two lines nine do too,
     * so that nothing hops while the number runs.
     */
    fun length(
        minutes: Int,
        sure: Boolean = true,
    ): TextLayoutResult =
        lengths[minutes to sure] ?: run {
            val narrow = sure && minutes < TWO_DIGITS && length(TWO_DIGITS).lineCount > ONE_LINE
            val length = night.speech.length(minutes)
            val said = if (sure) length.breaks(narrow) else night.speech.about(length)
            val large =
                digits
                    .findAll(
                        said,
                    ).map { Range(letters.number.toSpanStyle(), it.range.first, it.range.last.inc()) }
            lay(AnnotatedString(said, large.toList()), letters.words.copy(lineHeight = TextUnit.Unspecified), TWO_LINES)
                .also { lengths[minutes to sure] = it }
        }

    /** Measures a few texts before they are needed. False when there is nothing left to do. */
    fun warm(few: Int): Boolean {
        val next = titles.indices.filter { titles[it] == null }.take(few)
        next.forEach(::tall)
        return next.isNotEmpty()
    }

    private fun String.breaks(narrow: Boolean): String = if (narrow) replace(" ", "\n") else this

    private fun NightNote.title(): String = if (alone) words else place ?: words

    private fun lay(
        text: String,
        style: TextStyle,
        lines: Int = ONE_LINE,
    ): TextLayoutResult = lay(AnnotatedString(text), style, lines)

    private fun lay(
        text: AnnotatedString,
        style: TextStyle,
        lines: Int,
    ): TextLayoutResult {
        measured++
        return measurer.measure(
            text,
            style,
            overflow = TextOverflow.Ellipsis,
            maxLines = lines,
            constraints = Constraints(maxWidth = width),
            skipCache = true,
        )
    }

    private companion object {
        val digits = Regex("\\d+")
        const val ABOUT = "~"
        const val NONE = 0
        const val DAY = 1_440
        const val ONE_LINE = 1
        const val TWO_LINES = 2
        const val TWO_DIGITS = 10
    }
}
