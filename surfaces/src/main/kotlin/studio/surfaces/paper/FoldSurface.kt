package studio.surfaces.paper

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.DpSize
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch
import studio.kernel.Lexicon
import studio.script.model.ir.Target
import studio.script.model.story.PaperFolds
import studio.script.model.words.P59Words
import studio.surfaces.answer.answerAction
import studio.surfaces.answer.answerBar
import studio.ui.kit.Studio

/** A letter is folded along its own creases and pushed into envelopes of true size. The paper says what fits, no word does. */
@Composable
internal fun PaperDesk.foldSurface(
    folds: PaperFolds,
    opened: FoldOpening = FoldOpening(),
) {
    val envelopes = question.others.map { drawn(it) }.toImmutableList()
    var chosen by rememberSaveable(key) { mutableStateOf(opened.envelope) }
    val envelope = envelopes.firstOrNull { it.sheet.file.value == chosen }
    val sheet = remember(key) { FoldedSheet(question.held.size, folds) }
    val table =
        rememberSaveable(key, saver = FoldTable.saver(sheet, envelope?.sheet?.size)) {
            FoldTable(sheet, opened, envelope?.sheet?.size)
        }
    val hands = rememberCoroutineScope()
    val time = foldTime()
    val lex = Studio.lexicon
    val body = Studio.type.body.copy(color = Studio.colors.onSurfaceHigh)

    LaunchedEffect(table, envelope?.sheet) { envelope?.let { table.lay(it.sheet.size) } }
    paperTable {
        foldStage(
            table,
            drawn(question.held),
            envelopes.map { it.sheet.size }.toImmutableList(),
            image,
            Modifier.weight(FILL).fillMaxWidth(),
        )
        paperTray(envelopes, chosen, { chosen = it }) { paper, scale ->
            val size = paper.sheet.size.run { DpSize(scale * width, scale * height) }
            paper.Face(image, Modifier.semantics { contentDescription = paper.title }.size(size))
        }
        answerPlace {
            when {
                envelope == null -> BasicText(lex.text(P59Words.START_FOLD), style = body)
                table.stopped -> met(table, envelope) { submit(Target.File(envelope.sheet.file)) }
                else -> answerAction(lex.text(P59Words.SLIDE_IN), body) { hands.launch { table.slideIn(time) } }
            }
        }
    }
}

/** What the hands know now, and the way to say: this one. */
@Composable
private fun met(
    table: FoldTable,
    envelope: DrawnPaper,
    submit: () -> Unit,
) {
    val lex = Studio.lexicon
    val body = Studio.type.body.copy(color = Studio.colors.onSurfaceHigh)
    val slot = table.slot ?: return
    BasicText(slot.word(lex), Modifier.semantics { liveRegion = LiveRegionMode.Polite }, body)
    answerBar(envelope.title, lex.text(P59Words.THIS_ENVELOPE), body, submit)
}

private fun PacketSlot.word(lex: Lexicon): String =
    when {
        goesIn -> lex.text(P59Words.GOES_IN)
        wide > NONE -> lex.text(P59Words.TOO_WIDE, "count" to wide.toString())
        else -> lex.text(P59Words.STANDS_OUT, "count" to tall.toString())
    }

private const val NONE = 0
private const val FILL = 1f
