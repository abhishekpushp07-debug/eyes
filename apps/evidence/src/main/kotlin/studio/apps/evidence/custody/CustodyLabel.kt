package studio.apps.evidence.custody

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import studio.apps.evidence.detail.EvidenceActions
import studio.engine.query.Ledgers
import studio.engine.vm.Input
import studio.kernel.Lexicon
import studio.kernel.PinId
import studio.script.model.LexKeys
import studio.script.model.ir.Target
import studio.script.model.words.P61Words
import studio.ui.kit.Studio
import studio.ui.kit.components.PaperGaps
import studio.ui.kit.components.PaperLines
import studio.ui.kit.components.PaperMargin
import studio.ui.kit.components.PrimaryButton
import studio.ui.phone.plugin.rememberAnswerPrompt
import studio.ui.phone.shell.rememberAsked
import studio.ui.phone.shell.rememberSubmission

/** What hangs on a thing that he keeps. Nothing, until he can open the paper. */
@Composable
internal fun mountedLabel(
    links: EvidenceActions?,
    pin: PinId?,
) {
    val owner = links?.bookmarks?.owner ?: return
    if (pin == null) return
    val frame = owner.state.collectAsState().value
    val label = key(pin) { owner.rememberAsked(frame) { LabelState.of(this, pin) } } ?: return
    val asked = label.asked?.question
    val send = owner.rememberSubmission(frame)
    var marked by rememberSaveable(asked) { mutableStateOf<Int?>(null) }
    custodyLabel(label, marked, { marked = it }) { gap ->
        send?.invoke { question -> Input.Submit(question, gap).takeIf { question == asked } }
    }
}

/**
 * The form with one ruled line for each hand. It says what was written. That two lines do not meet is for him to see.
 * [marked] is the line above the space he has taken, and a second touch gives it back.
 */
@Composable
internal fun custodyLabel(
    label: LabelState,
    marked: Int?,
    mark: (Int?) -> Unit,
    answer: (Target.Time) -> Unit,
) {
    val lexicon = Studio.lexicon
    val spoken = { at: Int -> label.between(at)?.let { lexicon.text(P61Words.PAPER_BETWEEN, *it.ends()) } }
    val gaps = label.asked?.let { PaperGaps(marked, spoken) { at -> mark(at.takeIf { it != marked }) } }
    val gap = marked?.let(label::between)
    Column(
        Modifier
            .fillMaxWidth()
            .background(Studio.colors.paper, Studio.shapes.card)
            .padding(top = Studio.dimens.space12, end = Studio.dimens.space12, bottom = Studio.dimens.space8),
    ) {
        BasicText(
            label.name,
            Modifier.padding(start = PaperMargin).semantics { heading() },
            Studio.type.header.copy(color = Studio.colors.onPaper),
        )
        PaperLines(label.page.lines.size, gaps) { at ->
            hand(label.page, label.page.lines[at], gap != null && at in marked..marked.inc())
        }
    }
    if (gap != null) answerWith(gap, answer)
}

@Composable
private fun answerWith(
    gap: Target.Time,
    answer: (Target.Time) -> Unit,
) = key(gap) {
    val prompt = rememberAnswerPrompt()
    val hours = Studio.lexicon.text(LexKeys.CLOCK_RANGE, *gap.ends())
    val view = remember { BringIntoViewRequester() }
    LaunchedEffect(view) { view.bringIntoView() }
    Box(Modifier.bringIntoViewRequester(view)) {
        if (prompt.visible) {
            prompt.Show()
        } else {
            PrimaryButton(Studio.lexicon.text(LexKeys.EVIDENCE_USE), { prompt.select(hours) { answer(gap) } })
        }
    }
}

private fun Target.Time.ends(): Array<Pair<String, String>> = arrayOf("start" to from.format(), "end" to to.format())

/** Minute and day stand first, beside the bracket that takes this line. [held] makes the minute bold. */
@Composable
private fun hand(
    page: Ledgers.Page,
    line: Ledgers.Line,
    held: Boolean,
) {
    val print = Studio.type.meta.copy(color = Studio.colors.onPaper.copy(PALE))
    val ink = Studio.type.narration.copy(color = Studio.colors.onPaper, fontFamily = FontFamily.Cursive)
    val pen = ink.copy(lineHeight = Studio.type.body.lineHeight)
    val stamp = with(LocalDensity.current) { print.fontSize.toDp() } * STAMP_EM
    val spoken = page.spoken(line, Studio.lexicon)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = Studio.dimens.space4)
            .clearAndSetSemantics { contentDescription = spoken },
        Arrangement.spacedBy(Studio.dimens.space12),
        Alignment.Top,
    ) {
        Column(Modifier.widthIn(min = stamp)) {
            BasicText(line.at.clock.format(), style = if (held) pen.copy(fontWeight = FontWeight.Bold) else pen)
            BasicText(line.at.date.format(), style = print)
        }
        Column {
            cell(line.cells.first(), pen)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space12)) {
                for ((head, cell) in page.filled(line)) {
                    // Where large letters leave no room behind the printed head, the hand goes on below it.
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space4),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        BasicText(head, style = print)
                        cell(cell, pen)
                    }
                }
            }
        }
    }
}

@Composable
private fun cell(
    cell: Ledgers.Cell,
    pen: TextStyle,
) {
    val words = cell.words
    if (words == null) scrawl(cell.hand, pen) else BasicText(words, style = pen)
}

/** What was filled in behind each printed head. */
private fun Ledgers.Page.filled(line: Ledgers.Line): List<Pair<String, Ledgers.Cell>> =
    columns.zip(line.cells.drop(HEAD))

private fun Ledgers.Page.spoken(
    line: Ledgers.Line,
    lexicon: Lexicon,
): String {
    val hands = filled(line).map { (head, cell) -> "$head: ${cell.spoken(lexicon)}" }
    val first = "${line.at.date.format()}, ${line.at.clock.format()}, ${line.cells.first().spoken(lexicon)}"
    return (listOf(first) + hands).joinToString(". ")
}

/** Whoever hears the page knows a hand again as well as the one who sees it. */
private fun Ledgers.Cell.spoken(lexicon: Lexicon): String =
    words ?: lexicon.text(P61Words.PAPER_UNREAD, "hand" to "${hand.inc()}")

private const val PALE = 0.7f
private const val STAMP_EM = 6f
private const val HEAD = 1
