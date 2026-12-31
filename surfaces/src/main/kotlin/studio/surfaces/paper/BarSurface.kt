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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import studio.engine.paper.Papers
import studio.kernel.Graphemes
import studio.kernel.Lexicon
import studio.script.model.ir.ClaimId
import studio.script.model.ir.Target
import studio.script.model.story.PaperBar
import studio.script.model.words.P59Words
import studio.surfaces.answer.answerBar
import studio.ui.kit.Studio
import studio.ui.phone.shell.writtenList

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

    /** Without a bar [under] it a name waits for one, or lies on the bar that was touched before. */
    fun lay(
        word: String,
        under: BarSpot?,
    ) {
        this.word = word
        under?.let { touch(it.copy, it.bar) }
    }

    companion object {
        const val FIRST = 0
        val Saver =
            writtenList<BarChoice>({ listOf("${it.copy}", it.bar, it.word) }) { kept ->
                val (copy, bar, word) = List(PARTS) { kept.getOrNull(it) as? String }
                BarChoice(copy?.toIntOrNull() ?: FIRST, bar, word)
            }
        private const val PARTS = 3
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

/** Where there is only one bar, a name has only one place to go. */
private fun List<Papers.Sheet>.only(): BarSpot? =
    flatMapIndexed { copy, sheet -> sheet.bars.map { BarSpot(copy, it) } }.singleOrNull()

/** Black ink hides a word and gives away how long it is. Two copies of one paper show which bars came later. */
@Composable
internal fun PaperDesk.barSurface(opened: BarChoice = BarChoice()) {
    val choice = rememberSaveable(key, saver = BarChoice.Saver) { opened }
    val word = question.words.firstOrNull { it.first.value == choice.word }?.second
    val copies = question.copies()
    val lex = Studio.lexicon
    val body = Studio.type.body.copy(color = Studio.colors.onSurfaceHigh)
    val spots = remember(key) { BarSpots() }
    paperTable {
        coveredPages(copies, choice, word, spots)
        if (question.words.isNotEmpty()) wordTray(question.words, choice, spots, copies.only())
        answerPlace {
            val copy = copies.getOrNull(choice.copy) ?: return@answerPlace
            val bar = copy.bars.firstOrNull { it.id == choice.bar }
            val told = bar?.let { copies.sheet(choice.copy).tell(it.says(word, lex)) } ?: lex.text(P59Words.START_BAR)
            BasicText(told, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, body)
            val target = question.covered(choice) ?: return@answerPlace
            answerBar(word ?: copy.source.file.details.name, lex.text(P59Words.THIS_BAR), body) { submit(target) }
        }
    }
}

private fun PaperBar.says(
    word: String?,
    lex: Lexicon,
): String {
    if (word == null) return lex.text(P59Words.COVERED, "count" to "$letters")
    val over = Graphemes.count(word.trim()) - letters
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
    spots: BarSpots,
) {
    Column { copies.forEachIndexed { index, copy -> head(copy, copies.sheet(index)) } }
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
                    barLine(line, laid, copies.sheet(index), { spots.mark(index, it) }) { choice.touch(index, it) }
                }
            }
        }
    }
}

private fun List<Papers.Sheet>.sheet(index: Int): BarSheet =
    if (size == SECOND) {
        BarSheet()
    } else {
        BarSheet(
            get(index)
                .source.file.details.name,
            later = index > BarChoice.FIRST,
        )
    }

/** A copy's name and its bars. Of two copies each has them on its own paper, in the order in which the lines lie. */
@Composable
private fun head(
    copy: Papers.Sheet,
    sheet: BarSheet,
) {
    val ink = if (sheet.alone) Studio.colors.onSurfaceMedium else Studio.colors.onPaper
    val label = Studio.type.meta.copy(color = ink)
    val place = if (sheet.alone) Modifier else sheet.lay().padding(PAD.dp, HEAD.dp)
    Row(place.semantics(mergeDescendants = true) { }, Arrangement.spacedBy(PAD.dp)) {
        BasicText(copy.source.file.details.name, if (sheet.alone) Modifier else Modifier.weight(FILL), label)
        BasicText(Studio.lexicon.text(P59Words.BARS, "count" to "${copy.bars.size}"), style = label)
    }
}

/** The names on their slips. One can be touched, or dragged to where the finger lets it go. */
@Composable
private fun wordTray(
    words: List<Pair<ClaimId, String>>,
    choice: BarChoice,
    spots: BarSpots,
    only: BarSpot?,
) {
    val reach = with(LocalDensity.current) { FINGER.dp.toPx() }
    val style = Studio.type.body.copy(color = Studio.colors.onSurfaceHigh)
    FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(BETWEEN.dp), Arrangement.spacedBy(BETWEEN.dp)) {
        for ((claim, word) in words) {
            val here = choice.word == claim.value
            BasicText(
                word,
                Modifier
                    .slip { finger -> choice.lay(claim.value, spots.under(finger, reach) ?: only) }
                    .sizeIn(minWidth = TOUCH.dp, minHeight = TOUCH.dp)
                    .background(if (here) Studio.colors.surface3 else Studio.colors.surface1)
                    .semantics { selected = here }
                    .clickable(role = Role.Button) { if (here) choice.word = null else choice.lay(claim.value, only) }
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
private const val HEAD = 6
private const val TOUCH = 48
