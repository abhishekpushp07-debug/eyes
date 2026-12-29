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
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import studio.engine.paper.Papers
import studio.kernel.Lexicon
import studio.script.model.ir.Target
import studio.script.model.story.PaperFolds
import studio.script.model.words.P59Words
import studio.surfaces.answer.answerAction
import studio.surfaces.answer.answerBar
import studio.surfaces.compare.CompareKit
import studio.surfaces.compare.CompareScene
import studio.ui.kit.Studio

/** A letter is folded along its own creases and pushed into envelopes of true size. The paper says what fits, no word does. */
@Composable
internal fun CompareKit.foldSurface(
    scene: CompareScene,
    question: Papers.Question,
    folds: PaperFolds,
) {
    val envelopes = question.others.map { drawn(it) }
    val table = remember(scene.key) { FoldTable(FoldedSheet(question.held.size, folds)) }
    var chosen by rememberSaveable(scene.key) { mutableStateOf<String?>(null) }
    val envelope = envelopes.firstOrNull { it.sheet.file.value == chosen }
    val hands = rememberCoroutineScope()
    val time = foldTime()
    val lex = Studio.lexicon
    val body = Studio.type.body.copy(color = Studio.colors.onSurfaceHigh)

    LaunchedEffect(table, envelope?.sheet) { envelope?.let { table.lay(it.sheet.size) } }
    paperTable(scene.request.interaction.prompt) {
        foldStage(
            table,
            drawn(question.held),
            envelopes.map { it.sheet.size },
            image,
            Modifier.weight(FILL).fillMaxWidth(),
        )
        paperTray(envelopes, chosen, { chosen = it }) { paper ->
            val size = paper.sheet.size
            paper.Face(
                image,
                Modifier.semantics { contentDescription = paper.title }.size(
                    THUMB.dp,
                    THUMB.dp * size.height / size.width,
                ),
            )
        }
        when {
            envelope == null -> Unit
            table.stopped -> met(table, envelope) { scene.submit(this@foldSurface, Target.File(envelope.sheet.file)) }
            else -> answerAction(lex.text(P59Words.SLIDE_IN), body) { hands.launch { table.slideIn(time) } }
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
private const val THUMB = 84
