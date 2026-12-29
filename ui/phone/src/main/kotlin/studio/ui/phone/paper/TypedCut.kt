package studio.ui.phone.paper

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import studio.script.model.story.TypeHabits
import studio.script.model.story.WrittenLetters
import studio.ui.kit.Studio

/** The words of the page that show the habit best, or null when the page never comes to it. */
public fun TypedPaper.cut(trait: String): String? {
    val written = lines.filter(String::isNotBlank)
    val first = written.firstOrNull()?.trim() ?: return null
    return when (trait) {
        TypeHabits.SINKS -> {
            written.word(sought.sinks)
        }

        TypeHabits.WORN -> {
            written.word(sought.worn)
        }

        TypeHabits.AFTER_STOP -> {
            written.firstNotNullOfOrNull(String::roundTheStop)
        }

        TypeHabits.LEADING -> {
            written.take(ROWS).joinToString("\n") { it.trim().letters(SHORT) }.takeIf {
                written.size >
                    ONE
            }
        }

        TypeHabits.NUMBERS -> {
            first.letters(SHORT).takeIf { habits.numbers != null }
        }

        else -> {
            first.letters(SHORT)
        }
    }
}

/** A long word tells more than a short one: the letter has neighbours that stand straight. */
private fun List<String>.word(letter: String?): String? {
    if (letter == null) return null
    val words = flatMap { it.split(' ') }.map(String::bare).filter { letter in it }
    return words.firstOrNull { WrittenLetters.of(it).size in SHORTEST..SHORT } ?: words.maxByOrNull(String::length)
}

/** The word without the marks around it. A vowel sign at its end is no mark. */
private fun String.bare(): String =
    WrittenLetters
        .of(this)
        .dropWhile { !it.first().isLetterOrDigit() }
        .dropLastWhile { !it.first().isLetterOrDigit() }
        .joinToString("")

private fun String.letters(count: Int): String = WrittenLetters.of(this).take(count).joinToString("")

/** The end of one sentence and the beginning of the next. */
private fun String.roundTheStop(): String? {
    val room = MachineText().places(TypeHabits.AFTER_STOP, this).firstOrNull() ?: return null
    val before = WrittenLetters.of(take(room.min).substringAfterLast(' ')).takeLast(BESIDE.inc())
    return before.joinToString("") + " " + drop(room.max).substringBefore(' ').letters(BESIDE)
}

/** One habit cut out of the page and held close. Cuts of two pages have the same scale and can be laid side by side. */
@Composable
public fun TypedCut(
    paper: TypedPaper,
    trait: String,
    height: Dp,
    modifier: Modifier = Modifier,
) {
    val habits = paper.habits
    val machine = remember(habits) { MachineText(habits) }
    val text = remember(paper, trait) { paper.cut(trait) }
    val leading = SINGLE * habits.leading / WHOLE
    val margin = trait == TypeHabits.MARGIN
    val type = if (margin) SMALL else SIZE
    val style =
        TextStyle(
            color = Studio.colors.onPaper,
            fontFamily = FontFamily.Monospace,
            fontSize = type.sp,
            lineHeight = (type * leading).sp,
        )
    // The page of this scale, so that a margin has its true width beside the letters.
    val edge = if (margin) (type / TYPE * habits.margin / WHOLE).dp else SIDE.dp
    Box(
        modifier
            .height(height)
            .background(Studio.colors.paper)
            .clipToBounds()
            .padding(start = edge),
        Alignment.CenterStart,
    ) {
        if (text != null) {
            Row {
                if (trait == TypeHabits.NUMBERS) machine.count(ONE)?.let { BasicText("$it ", style = style) }
                TypedLine(text, machine, style, wraps = false)
            }
        }
    }
}

private const val ONE = 1
private const val ROWS = 2
private const val SHORTEST = 5
private const val SHORT = 14
private const val WHOLE = 100
private const val SINGLE = 1.15f
private const val SIZE = 19
private const val SIDE = 8

/** A margin is judged from the edge of the paper, so more of the page has to be seen. */
private const val SMALL = 11
private const val BESIDE = 8
