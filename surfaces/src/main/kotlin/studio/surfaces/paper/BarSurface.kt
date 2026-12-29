package studio.surfaces.paper

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import studio.engine.paper.Papers
import studio.kernel.Lexicon
import studio.script.model.ir.ClaimId
import studio.script.model.ir.Target
import studio.script.model.story.PaperBar
import studio.script.model.words.P59Words
import studio.surfaces.answer.answerBar
import studio.surfaces.compare.CompareKit
import studio.surfaces.compare.CompareScene
import studio.ui.kit.Studio

/** Which bar is touched, on which copy, and which word lies over it. Only names are kept, so it survives a closed screen. */
@Stable
internal class BarChoice(
    copy: Int = FIRST,
    bar: String? = null,
    word: String? = null,
) {
    var copy by mutableStateOf(copy)
        private set
    var bar by mutableStateOf(bar)
        private set
    var word by mutableStateOf(word)

    fun touch(
        copy: Int,
        bar: PaperBar,
    ) {
        this.copy = copy
        this.bar = bar.id
    }

    companion object {
        const val FIRST = 0
        val Saver =
            listSaver<BarChoice, String?>({ listOf("${it.copy}", it.bar, it.word) }) { (copy, bar, word) ->
                BarChoice(copy?.toIntOrNull() ?: FIRST, bar, word)
            }
    }
}

/** What the open question takes: the bar itself, or a word together with the bar it was laid over. */
internal fun Papers.Question.covered(choice: BarChoice): Target? {
    val copy = copies().getOrNull(choice.copy) ?: return null
    val bar = copy.bars.firstOrNull { it.id == choice.bar } ?: return null
    val place = Target.Hotspot(copy.file, bar.id)
    if (words.isEmpty()) return place
    val claim = words.firstOrNull { it.first.value == choice.word }?.first ?: return null
    return Target.Against(claim, place)
}

internal fun Papers.Question.copies(): List<Papers.Sheet> = listOf(held) + others.take(SECOND)

/** Black ink hides a word and gives away how long it is. Two copies of one paper show which bars came later. */
@Composable
internal fun CompareKit.barSurface(scene: CompareScene) {
    val question = paperQuestion(scene)
    if (question == null || question.held.bars.isEmpty()) {
        fallback.Surface(scene.request, scene.host)
        return
    }
    val choice = rememberSaveable(scene.key, saver = BarChoice.Saver) { BarChoice() }
    val word = question.words.firstOrNull { it.first.value == choice.word }?.second
    val copies = question.copies()
    val lex = Studio.lexicon
    val body = Studio.type.body.copy(color = Studio.colors.onSurfaceHigh)
    paperTable(scene.request.interaction.prompt) {
        coveredPages(copies, choice, word)
        if (question.words.isNotEmpty()) wordTray(question.words, choice)
        val bar = copies.getOrNull(choice.copy)?.bars?.firstOrNull { it.id == choice.bar } ?: return@paperTable
        BasicText(bar.says(word, lex), Modifier.semantics { liveRegion = LiveRegionMode.Polite }, body)
        val target = question.covered(choice) ?: return@paperTable
        answerBar(word ?: bar.says(null, lex), lex.text(P59Words.THIS_BAR), body) {
            scene.submit(this@barSurface, target)
        }
    }
}

private fun PaperBar.says(
    word: String?,
    lex: Lexicon,
): String {
    if (word == null) return lex.text(P59Words.COVERED, "count" to "$letters")
    val over = word.trim().length - letters
    val key =
        when {
            over > BarChoice.FIRST -> P59Words.WORD_LONG
            over < BarChoice.FIRST -> P59Words.WORD_SHORT
            else -> return lex.text(P59Words.WORD_FITS, "word" to word)
        }
    return lex.text(key, "word" to word, "count" to "${maxOf(over, -over)}")
}

/** The copies run in step: the same line of both lies one under the other. */
@Composable
private fun ColumnScope.coveredPages(
    copies: List<Papers.Sheet>,
    choice: BarChoice,
    word: String?,
) {
    val lex = Studio.lexicon
    val label = Studio.type.meta.copy(color = Studio.colors.onSurfaceMedium)
    for (copy in copies) {
        Row(horizontalArrangement = Arrangement.spacedBy(PAD.dp)) {
            BasicText(copy.source.file.details.name, style = label)
            BasicText(lex.text(P59Words.BARS, "count" to "${copy.bars.size}"), style = label)
        }
    }
    val pages = copies.map { copy -> copy.source.passages.map { it.second } }
    Column(
        Modifier.weight(FILL).fillMaxWidth().verticalScroll(rememberScrollState()),
        Arrangement.spacedBy(BETWEEN.dp),
    ) {
        for (row in BarChoice.FIRST until pages.maxOf { it.size }) {
            Column {
                copies.forEachIndexed { index, copy ->
                    val line = pages[index].getOrNull(row) ?: return@forEachIndexed
                    val bars = copy.bars.filter { it.line == row.inc() }
                    val laid = BarsOnLine(bars, choice.bar.takeIf { index == choice.copy }, word)
                    barLine(line, laid, second = index > BarChoice.FIRST) { choice.touch(index, it) }
                }
            }
        }
    }
}

@Composable
private fun wordTray(
    words: List<Pair<ClaimId, String>>,
    choice: BarChoice,
) {
    val style = Studio.type.body.copy(color = Studio.colors.onSurfaceHigh)
    FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(BETWEEN.dp), Arrangement.spacedBy(BETWEEN.dp)) {
        for ((claim, word) in words) {
            val here = choice.word == claim.value
            BasicText(
                word,
                Modifier
                    .sizeIn(minWidth = TOUCH.dp, minHeight = TOUCH.dp)
                    .background(if (here) Studio.colors.surface3 else Studio.colors.surface1)
                    .semantics { selected = here }
                    .clickable(role = Role.Button) { choice.word = if (here) null else claim.value }
                    .padding(PAD.dp),
                style,
            )
        }
    }
}

private const val SECOND = 1
private const val FILL = 1f
private const val BETWEEN = 8
private const val PAD = 12
private const val TOUCH = 48
