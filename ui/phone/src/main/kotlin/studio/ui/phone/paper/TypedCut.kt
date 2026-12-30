package studio.ui.phone.paper

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import studio.kernel.Graphemes
import studio.script.model.story.TypeHabits
import studio.script.model.words.P59Words
import studio.ui.kit.Studio

/** What a cut of this habit shows, or null when the page has nothing to measure it by. */
@Composable
public fun TypedPaper.shown(trait: String): String? =
    if (trait == TypeHabits.LEADING) twoRows()?.text else remember(this, trait) { cut(trait) }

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
            written.map(String::trim).firstRows()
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
    return words.firstOrNull { Graphemes.count(it) in SHORTEST..SHORT } ?: words.maxByOrNull(String::length)
}

/** The word without the marks around it. A vowel sign at its end is no mark. */
private fun String.bare(): String =
    Graphemes
        .split(this)
        .dropWhile { !it.first().isLetterOrDigit() }
        .dropLastWhile { !it.first().isLetterOrDigit() }
        .joinToString("")

/** The beginning of two rows that follow each other, or null when there is only one. */
internal fun List<String>.firstRows(): String? =
    if (size < ROWS) null else take(ROWS).joinToString("\n") { it.letters(SHORT) }

private fun String.letters(count: Int): String = Graphemes.take(this, count)

/** The end of one sentence and the beginning of the next. */
private fun String.roundTheStop(): String? {
    val room = MachineText().places(TypeHabits.AFTER_STOP, this).firstOrNull() ?: return null
    val before = Graphemes.split(take(room.min).substringAfterLast(' ')).takeLast(BESIDE.inc())
    return before.joinToString("") + " " + drop(room.max).substringBefore(' ').letters(BESIDE)
}

/**
 * One habit cut out of the page and held close. Cuts of two pages have the same scale and can be laid side by side: each is as
 * high as the one [beside] it, and both are high enough for their rows, however large somebody needs his letters.
 */
@Composable
public fun TypedCut(
    paper: TypedPaper,
    trait: String,
    modifier: Modifier = Modifier,
    beside: TypedPaper = paper,
) {
    val habits = paper.habits
    val machine = remember(habits) { MachineText(habits) }
    val text = paper.shown(trait)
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
            .heightIn(min = maxOf(paper.height(trait), beside.height(trait)))
            .background(Studio.colors.paper)
            .clipToBounds()
            .padding(start = edge),
        Alignment.CenterStart,
    ) {
        if (text == null) {
            BasicText(Studio.lexicon.text(P59Words.HABIT_UNSEEN), style = Studio.type.meta.copy(style.color))
        } else {
            Row {
                if (trait == TypeHabits.NUMBERS) machine.count(ONE)?.let { BasicText("$it ", style = style) }
                TypedLine(text, machine, style, wraps = false)
            }
        }
    }
}

/** The first row is as high as its letters, and every other one stands as far below it as this machine turns its roller. */
@Composable
private fun TypedPaper.height(trait: String): Dp {
    val row = with(LocalDensity.current) { SIZE.sp.toDp() } * SINGLE
    return if (trait == TypeHabits.LEADING) {
        maxOf(TALL.dp, row + row * habits.leading / WHOLE + AROUND.dp)
    } else {
        maxOf(LOW.dp, row + AROUND.dp)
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
private const val AROUND = 16
private const val LOW = 40
private const val TALL = 72

/** A margin is judged from the edge of the paper, so more of the page has to be seen. */
private const val SMALL = 11
private const val BESIDE = 8
