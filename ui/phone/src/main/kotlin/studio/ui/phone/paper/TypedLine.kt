package studio.ui.phone.paper

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import studio.kernel.Lexicon
import studio.script.model.story.PaperBar
import studio.script.model.words.P59Words
import studio.ui.kit.Studio

/** One typed line. Every letter is equally wide, so its black bars show how many letters they cover. [marks] lie over it. */
@Suppress("LongParameterList") // The last three are for one caller each.
@Composable
public fun TypedLine(
    text: String,
    machine: MachineText,
    style: TextStyle,
    modifier: Modifier = Modifier,
    marks: List<AnnotatedString.Range<SpanStyle>> = emptyList(),
    wraps: Boolean = true,
    placed: (TextLayoutResult) -> Unit = {},
) {
    val lex = Studio.lexicon
    val ink = style.color
    val line =
        remember(text, machine, ink, marks) {
            machine.print(text, ink).let { AnnotatedString(it.text, it.spanStyles + marks) }
        }
    val bars = remember(text) { PaperBar.of(listOf(text)) }
    val aloud =
        remember(bars, lex) {
            if (bars.isEmpty()) return@remember Modifier
            val spoken = text.aloud(lex)
            Modifier.clearAndSetSemantics { this.text = AnnotatedString(spoken) }
        }
    var layout by remember(line) { mutableStateOf<TextLayoutResult?>(null) }
    BasicText(
        line,
        modifier
            .drawBehind {
                val shown = layout ?: return@drawBehind
                for (bar in bars) {
                    for (box in shown.inkBoxes(bar.range())) drawRect(ink, box.topLeft, box.size)
                }
            }.then(aloud),
        style,
        onTextLayout = {
            layout = it
            placed(it)
        },
        softWrap = wraps,
    )
}

/** The letters of a run without the empty room between the lines. A run that wraps gives one box for each line. */
public fun TextLayoutResult.inkBoxes(run: TextRange): List<Rect> {
    val size = with(layoutInput.density) { layoutInput.style.fontSize.toPx() }
    val last = layoutInput.text.length
    return (run.min until minOf(run.max, last)).groupBy(::getLineForOffset).map { (line, letters) ->
        val base = getLineBaseline(line)
        val left = getHorizontalPosition(letters.first(), usePrimaryDirection = true)
        val end = letters.last()
        val right = getBoundingBox(end).right
        Rect(left, base - size * ABOVE, right, base + size * BELOW)
    }
}

public fun PaperBar.range(): TextRange = TextRange(start, start + letters)

/** The line as a reader says it. Of a black bar he says how many letters it covers. */
internal fun String.aloud(lex: Lexicon): String =
    PaperBar.of(listOf(this)).asReversed().fold(this) { line, bar ->
        val covered = lex.text(P59Words.COVERED, "count" to "${bar.letters}")
        line.replaceRange(bar.start, bar.start + bar.letters, "($covered)")
    }

private const val ABOVE = 0.78f
private const val BELOW = 0.2f
