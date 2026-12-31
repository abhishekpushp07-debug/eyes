package studio.surfaces.paper

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.toImmutableList
import studio.engine.paper.Papers
import studio.script.model.ir.Target
import studio.script.model.words.P59Words
import studio.ui.kit.Studio
import studio.ui.phone.paper.TypedPaper
import studio.ui.phone.paper.TypedSheet

/** Null for a sheet that no machine wrote. */
private fun Papers.Sheet.typed(): TypedPaper? =
    machine?.let { habits -> TypedPaper(source.passages.map { it.second }.toImmutableList(), size, habits) }

/** Both pages, each knowing what is looked for on the other one. */
internal fun Papers.Question.pages(): List<TypedPaper> {
    val written = listOfNotNull(held.typed(), others.first().typed())
    return written.zip(written.reversed()) { page, other -> page.beside(other) }
}

/** Two typed pages. The player keeps the habits that prove his point and says whether one machine wrote both. */
@Composable
internal fun PaperDesk.machineSurface(opened: List<String> = emptyList()) {
    val lex = Studio.lexicon
    val later = question.others.first()
    val pages = remember(question) { question.pages() }
    val rows = remember(pages) { HabitRow.of(pages.first(), pages.last()) }
    var shown by rememberSaveable(key) { mutableStateOf(opened.lastOrNull()) }
    var kept by rememberSaveable(key) { mutableStateOf(opened) }
    paperTable {
        Row(Modifier.weight(PAGES, fill = false), Arrangement.spacedBy(GAP.dp)) {
            for ((page, sheet) in pages.zip(listOf(question.held, later))) {
                val says = remember(page, lex) { page.spoken(sheet.source.file.details.name, lex) }
                // One stop for each page. Line by line a reader would go from one page to the other and back.
                val pose = rememberSaveable(key, sheet, saver = SheetPose.Saver) { SheetPose() }
                val window = Modifier.weight(FILL).clearAndSetSemantics { contentDescription = says }.clipToBounds()
                Box(window.sheetHands(pose)) { TypedSheet(page, Modifier.hangs(pose).brought(pose), shown) }
            }
        }
        // Six rows at most. A reader goes on from the last one in sight, and the list moves with him.
        Column(Modifier.weight(FILL).verticalScroll(rememberScrollState()), Arrangement.spacedBy(GAP.dp)) {
            for (row in rows) {
                habitRow(row, row.id == shown, row.id in kept, { shown = row.id }) { keep ->
                    shown = row.id
                    kept = if (keep) kept + row.id else kept - row.id
                }
            }
        }
        // An update of the title may have taken a habit away that he had kept.
        val proof =
            kept
                .filter { habit ->
                    rows.any { it.id == habit }
                }.map { Target.Hotspot(later.file, it) }
                .toImmutableList()
        verdict(proof, P59Words.ONE_MACHINE, P59Words.TWO_MACHINES, P59Words.START_MACHINE)
    }
}

/** The page is as wide as its window and hangs from the top. What is below is a finger away, and two fingers make it larger. */
private fun Modifier.hangs(pose: SheetPose): Modifier =
    layout { sheet, window ->
        val page = sheet.measure(window.copy(minHeight = NOTHING, maxHeight = Constraints.Infinity))
        val height = window.constrainHeight(page.height)
        pose.lie(Size(page.width.toFloat(), height.toFloat()), page.width.toFloat() / page.height)
        layout(page.width, height) { page.place(NOTHING, NOTHING) }
    }

private const val NOTHING = 0
private const val FILL = 1f
private const val PAGES = 0.75f
private const val GAP = 8
