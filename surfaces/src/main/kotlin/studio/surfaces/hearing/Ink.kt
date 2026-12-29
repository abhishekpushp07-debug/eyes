package studio.surfaces.hearing

import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp

/** The newest measured text of one line. Measuring comes before drawing, so nobody has to be told. */
internal class WrittenText {
    var layout: TextLayoutResult? = null
}

/** Where the letters stand, read once from the layout: drawing must not allocate. A line typed long ago needs only its end. */
private class LetterPlaces(
    layout: TextLayoutResult,
    letters: Int,
    from: Int,
) {
    val lines = IntArray(letters + ONE)
    val ends = FloatArray(letters + ONE)
    val tops = FloatArray(layout.lineCount + ONE)
    val bases = FloatArray(layout.lineCount)

    init {
        for (line in bases.indices) {
            tops[line] = layout.getLineTop(line)
            bases[line] = layout.getLineBaseline(line)
        }
        tops[bases.size] = layout.getLineBottom(bases.lastIndex)
        for (letter in from.coerceAtLeast(ONE)..letters) {
            lines[letter] = layout.getLineForOffset(letter - ONE)
            val wraps = letter == layout.getLineEnd(lines[letter])
            val line = lines[letter]
            ends[letter] = if (wraps) layout.getLineRight(line) else layout.getHorizontalPosition(letter, true)
        }
    }
}

/** The strokes through a struck line, one for each row of its text. */
internal class StrikePlaces(
    layout: TextLayoutResult,
    lift: Float,
) {
    val from = FloatArray(layout.lineCount) { layout.getLineLeft(it) }
    val to = FloatArray(layout.lineCount) { layout.getLineRight(it) }
    val at = FloatArray(layout.lineCount) { layout.getLineBaseline(it) - lift }
}

/** Letters as far as they are typed, the cursor behind the last one, and the stroke through what was struck. */
internal fun Modifier.inkedBy(
    row: RecordRow,
    pen: RecordPen,
    ink: RecordInk,
    written: WrittenText,
    ruled: () -> Float,
): Modifier =
    drawWithCache {
        val layout = written.layout ?: return@drawWithCache onDrawWithContent { drawContent() }
        val pace = TypingPace(row.words, row.spokenMs)
        val count = layout.layoutInput.text.length
        val past = Snapshot.withoutReadObservation { pen.isWritten(row.number) }
        val letters = LetterPlaces(layout, count, from = if (past) count else ONE)
        val letterHeight =
            layout.layoutInput.style.fontSize
                .toPx()
        val strike = if (row.struck) StrikePlaces(layout, letterHeight * WAIST) else null
        val stroke = STROKE.dp.toPx()
        onDrawWithContent {
            val shown = pen.letters(row.number, pace).coerceAtMost(count)
            if (shown == count) drawContent() else drawLetters(letters, shown)
            if (pen.showsCursor(row.number)) drawCursor(letters, shown, letterHeight, ink)
            if (strike != null) drawStrike(strike, ruled(), stroke, ink)
        }
    }

private fun ContentDrawScope.drawLetters(
    places: LetterPlaces,
    shown: Int,
) {
    val line = places.lines[shown]
    val top = places.tops[line]
    if (top > START) clipRect(bottom = top) { this@drawLetters.drawContent() }
    clipRect(top = top, right = places.ends[shown], bottom = places.tops[line + ONE]) { this@drawLetters.drawContent() }
}

private fun ContentDrawScope.drawCursor(
    places: LetterPlaces,
    shown: Int,
    letterHeight: Float,
    ink: RecordInk,
) {
    val x = places.ends[shown] + CURSOR_GAP.dp.toPx()
    val top = places.bases[places.lines[shown]] - letterHeight * TALL
    drawRect(ink.own, Offset(x, top), Size(CURSOR.dp.toPx(), letterHeight))
}

private fun ContentDrawScope.drawStrike(
    places: StrikePlaces,
    ruled: Float,
    stroke: Float,
    ink: RecordInk,
) {
    for (line in places.at.indices) {
        val part = (ruled * places.at.size - line).coerceIn(START, END)
        val from = places.from[line]
        val to = from + (places.to[line] - from) * part
        if (part > START) drawLine(ink.words, Offset(from, places.at[line]), Offset(to, places.at[line]), stroke)
    }
}

internal const val START = 0f
internal const val END = 1f
internal const val WAIST = 0.32f
private const val STROKE = 1.5f
private const val CURSOR = 2
private const val CURSOR_GAP = 2
private const val TALL = 0.86f
