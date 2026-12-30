package studio.surfaces.hearing

import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp

/** The newest measured text of one line. Measuring comes before drawing, so nobody has to be told. */
internal class WrittenText {
    var layout: TextLayoutResult? = null
}

/**
 * Where the written letters stand, read once from the layout: drawing must not allocate. [until] is where each of them ends.
 * A row is cut [hang] below its own foot: signs under its letters are still above that, the marks over the next row are below.
 */
private class LetterPlaces(
    layout: TextLayoutResult,
    until: IntArray,
    hang: Float,
) {
    val lines = IntArray(until.size + ONE)
    val ends = FloatArray(until.size + ONE)
    val bases = FloatArray(layout.lineCount) { layout.getLineBaseline(it) }
    val cuts = FloatArray(layout.lineCount + ONE) { if (it == NONE) -hang else bases[it - ONE] + hang }

    init {
        for (letter in until.indices) {
            val end = until[letter]
            val line = layout.getLineForOffset(end - ONE)
            lines[letter + ONE] = line
            val wraps = end == layout.getLineEnd(line)
            ends[letter + ONE] = if (wraps) layout.getLineRight(line) else layout.getHorizontalPosition(end, true)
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

/** Written letters as far as they are typed, the cursor behind the last one, and the stroke through what was struck. */
internal fun Modifier.inkedBy(
    row: RecordRow,
    pen: RecordPen,
    ink: RecordInk,
    written: WrittenText,
    ruled: () -> Float,
): Modifier =
    drawWithCache {
        val layout = written.layout ?: return@drawWithCache onDrawWithContent { drawContent() }
        val words = layout.layoutInput.text.text
        val past = Snapshot.withoutReadObservation { pen.isWritten(row.number) }
        // A line typed long ago is one piece: only its end is still needed.
        val until = if (past && words.isNotEmpty()) intArrayOf(words.length) else letterEnds(words)
        val pace = TypingPace(words, row.spokenMs, until)
        val letterHeight =
            layout.layoutInput.style.fontSize
                .toPx()
        val letters = LetterPlaces(layout, until, letterHeight * HANG)
        val strike = if (row.struck) StrikePlaces(layout, letterHeight * WAIST) else null
        val stroke = STROKE.dp.toPx()
        onDrawWithContent {
            val shown = pen.letters(row.number, pace).coerceAtMost(until.size)
            if (shown == until.size) drawContent() else drawLetters(letters, shown)
            if (pen.showsCursor(row.number)) drawCursor(letters, shown, letterHeight, ink)
            if (strike != null) drawStrike(strike, ruled(), stroke, ink.words)
        }
    }

private fun ContentDrawScope.drawLetters(
    places: LetterPlaces,
    shown: Int,
) {
    val line = places.lines[shown]
    val top = places.cuts[line]
    if (line > NONE) clipRect(top = places.cuts[NONE], bottom = top) { this@drawLetters.drawContent() }
    clipRect(top = top, right = places.ends[shown], bottom = places.cuts[line + ONE]) { this@drawLetters.drawContent() }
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

internal fun ContentDrawScope.drawStrike(
    places: StrikePlaces,
    ruled: Float,
    stroke: Float,
    ink: Color,
) {
    for (line in places.at.indices) {
        val part = (ruled * places.at.size - line).coerceIn(START, END)
        val from = places.from[line]
        val to = from + (places.to[line] - from) * part
        if (part > START) drawLine(ink, Offset(from, places.at[line]), Offset(to, places.at[line]), stroke)
    }
}

internal const val START = 0f
internal const val END = 1f
internal const val WAIST = 0.32f
private const val HANG = 0.42f
private const val STROKE = 1.5f
private const val CURSOR = 2
private const val CURSOR_GAP = 2
private const val TALL = 0.86f
