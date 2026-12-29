package studio.surfaces.paper

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.toImmutableList
import studio.engine.paper.Papers
import studio.script.model.ir.Target
import studio.script.model.words.P59Words
import studio.surfaces.compare.CompareKit
import studio.surfaces.compare.CompareScene
import studio.ui.kit.Studio
import studio.ui.phone.paper.TypedPaper
import studio.ui.phone.paper.TypedSheet

/** Null for a sheet that no machine wrote. */
private fun Papers.Sheet.typed(): TypedPaper? =
    machine?.let { habits -> TypedPaper(source.passages.map { it.second }.toImmutableList(), size, habits) }

/** Two typed pages. The player keeps the habits that prove his point and says whether one machine wrote both. */
@Composable
internal fun CompareKit.machineSurface(scene: CompareScene) {
    val question = paperQuestion(scene)
    val later = question?.others?.firstOrNull()
    val pages = remember(question) { listOfNotNull(question?.held?.typed(), later?.typed()) }
    if (question == null || later == null || pages.size != BOTH) {
        fallback.Surface(scene.request, scene.host)
        return
    }
    val rows = remember(pages) { HabitRow.of(pages.first(), pages.last()) }
    var shown by rememberSaveable(scene.key) { mutableStateOf<String?>(null) }
    var kept by rememberSaveable(scene.key) { mutableStateOf(emptyList<String>()) }
    paperTable(scene.request.interaction.prompt) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(GAP.dp)) {
            for ((page, sheet) in pages.zip(listOf(question.held, later))) {
                val name = sheet.source.file.details.name
                TypedSheet(page, Modifier.weight(FILL).semantics { contentDescription = name }, shown)
            }
        }
        LazyColumn(Modifier.weight(FILL), verticalArrangement = Arrangement.spacedBy(GAP.dp)) {
            items(rows, HabitRow::id) { row ->
                habitRow(row, row.id == shown, row.id in kept, { shown = row.id }) { keep ->
                    shown = row.id
                    kept = if (keep) kept + row.id else kept - row.id
                }
            }
        }
        val proof = kept.map { Target.Hotspot(later.file, it) }
        verdict(question, proof, P59Words.ONE_MACHINE, P59Words.TWO_MACHINES) { scene.submit(this@machineSurface, it) }
    }
}

private const val BOTH = 2
private const val FILL = 1f
private const val GAP = 8
