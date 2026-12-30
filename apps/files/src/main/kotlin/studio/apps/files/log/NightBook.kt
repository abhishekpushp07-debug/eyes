package studio.apps.files.log

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import kotlinx.collections.immutable.ImmutableList
import kotlinx.serialization.json.JsonPrimitive
import studio.apps.files.evidenceButton
import studio.apps.files.readerColumn
import studio.apps.files.rememberAnswer
import studio.kernel.AssetId
import studio.kernel.StoryClock
import studio.script.model.LexKeys
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Target
import studio.script.model.story.recordIn
import studio.script.model.words.P61Words
import studio.ui.kit.Studio
import studio.ui.kit.components.PaperGaps
import studio.ui.kit.components.PaperLines
import studio.ui.kit.components.PaperMargin
import studio.ui.kit.components.Text
import studio.ui.phone.plugin.LocalArgumentLinks

/** The writer says of a register that a person kept it: `form = "book"`. Lists of machines keep the printed form. */
internal fun EpisodePack.isBook(register: FileContent.Log): Boolean =
    direction[register.recordIn(header)]?.get("form") == JsonPrimitive("book")

/**
 * A register that somebody kept by hand, one page for each night. The page shows what was written: an hour that nobody
 * walked is an ordinary distance between two lines, as it is in a real book. The answers are those of the printed form.
 */
@Composable
internal fun nightBook(
    file: AssetId,
    rows: ImmutableList<LogEntry>,
    headers: ImmutableList<String>,
    answers: LogAnswers = LogAnswers(),
) {
    // Where a line and a space are both answers one finger cannot tell them apart on a ruled page.
    if (answers.gap != null && answers.row != null) return logScreen(file, rows, LogFace(headers), answers)
    val marks = remember(file, rows) { BookMarks(rows) }
    val pages = remember(rows) { rows.pages() }
    val lexicon = Studio.lexicon
    val between = { at: Int ->
        rows.between(at)?.let { lexicon.text(P61Words.PAPER_BETWEEN, "start" to "${it.from}", "end" to "${it.to}") }
    }
    val gaps = answers.gap?.let { PaperGaps(marks.space, between) { marks.space = it } }
    readerColumn(Modifier.fillMaxSize().background(Studio.colors.paper)) {
        PaperLines(
            rows.size,
            gaps,
            Modifier.weight(WHOLE).verticalScroll(rememberScrollState()),
            above = { if (it in pages) pageHead(headers, turned = it > FIRST) },
        ) { index ->
            if (gaps == null) {
                val press = Modifier.semantics { selected = index == marks.line }.clickable { marks.line = index }
                bookLine(rows[index], index == marks.line, index == marks.found, press)
            } else {
                val held = marks.space.let { index == it || index == it?.inc() }
                bookLine(rows[index], held, index == marks.found, Modifier.semantics(mergeDescendants = true) {})
            }
        }
        if (gaps == null) lineBar(file, marks, answers.row) else spaceBar(marks, answers.gap)
    }
}

/** What he has touched. A search leads to the line it has found. */
@Stable
private class BookMarks(
    val rows: ImmutableList<LogEntry>,
) {
    val found: Int? = rows.indexOfFirst { it.matched }.takeIf { it >= FIRST }
    var line by mutableStateOf(found)
    var space by mutableStateOf<Int?>(null)
}

@Composable
private fun lineBar(
    file: AssetId,
    marks: BookMarks,
    submit: ((Target) -> Unit)?,
) {
    val line = marks.line ?: return
    val row = marks.rows[line]
    answerBar("${row.time}", row.text, LogRowTarget(file, line.inc()), submit) { marks.line == line }
}

@Composable
private fun spaceBar(
    marks: BookMarks,
    submit: ((Target) -> Unit)?,
) {
    val space = marks.space ?: return
    val gap = marks.rows.between(space) ?: return
    val words = Studio.lexicon.text(LexKeys.CLOCK_RANGE, "start" to "${gap.from}", "end" to "${gap.to}")
    answerBar(words, words, gap, submit) { marks.space == space }
}

/** The stretch after line [at]. Null when both were written in one minute. */
private fun List<LogEntry>.between(at: Int): Target.Time? =
    Target.Time(get(at).time, get(at.inc()).time).takeIf { it.from != it.to }

/** The lines at the top of a page. A night goes from noon to noon. */
internal fun List<LogEntry>.pages(): Set<Int> =
    indices.filterTo(mutableSetOf()) { it == FIRST || get(it).time.sinceNoon() < get(it.dec()).time.sinceNoon() }

private fun StoryClock.sinceNoon(): Int = (minuteOfDay - NOON).mod(DAY)

@Composable
private fun pageHead(
    headers: ImmutableList<String>,
    turned: Boolean,
) {
    Column {
        if (turned) {
            Spacer(Modifier.fillMaxWidth().height(Studio.dimens.space12).background(Studio.colors.surface0))
        }
        cells(headers, Studio.type.label.copy(color = Studio.colors.onPaper), Modifier.padding(start = PaperMargin))
    }
}

@Composable
private fun bookLine(
    row: LogEntry,
    held: Boolean,
    found: Boolean,
    modifier: Modifier = Modifier,
) {
    val view = remember { BringIntoViewRequester() }
    if (found) LaunchedEffect(view) { view.bringIntoView() }
    val hand = Studio.type.narration.copy(color = Studio.colors.onPaper, fontFamily = FontFamily.Cursive)
    val style = if (held) hand.copy(fontWeight = FontWeight.Bold) else hand
    cells(row.fields(), style, modifier.bringIntoViewRequester(view))
}

@Composable
private fun cells(
    cells: ImmutableList<String>,
    style: TextStyle,
    modifier: Modifier,
) {
    Row(
        modifier.fillMaxWidth().padding(top = Studio.dimens.space8, end = Studio.dimens.space12),
        horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space12),
    ) {
        cells.forEachIndexed { index, value ->
            BasicText(value, Modifier.weight(if (index == ROUND) WIDE else WHOLE), style)
        }
    }
}

@Composable
private fun answerBar(
    shown: String,
    preview: String,
    target: Target,
    submit: ((Target) -> Unit)?,
    current: () -> Boolean,
) {
    Row(Modifier.fillMaxWidth().background(Studio.colors.surface2).padding(Studio.dimens.space12)) {
        Text(shown, Modifier.weight(WHOLE), Studio.type.mono)
        keepButton(target)
        val attach = if (target is LogRowTarget) LocalArgumentLinks.current?.offer(target) else null
        evidenceButton(attach, rememberAnswer(target, submit), preview, current)
    }
}

private const val FIRST = 0
private const val ROUND = 1
private const val WHOLE = 1f
private const val WIDE = 2f
private const val NOON = 720
private const val DAY = 1_440
