package studio.apps.files.log

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.collections.immutable.persistentListOf
import studio.apps.files.list.FileHit
import studio.script.model.LexKeys
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.ui.kit.Studio

/** What a machine has written down is printed. What a person has written down is a book. */
@Composable
internal fun register(
    hit: FileHit,
    pack: EpisodePack,
    content: FileContent.Log,
    answers: LogAnswers,
) {
    val table = remember(content) { LogTable.of(pack, content) }
    val rows = remember(table, hit.line) { table.rows.withMatch(hit.line) }
    val words = Studio.lexicon
    val headers =
        persistentListOf(words.text(LexKeys.SEARCH_TIME), words.text(LexKeys.FILES_ENTRY)).addingAll(table.columns)
    keepsRows(pack) {
        if (pack.isBook(content)) {
            nightBook(hit.file.id, rows, headers, answers)
        } else {
            logScreen(hit.file.id, rows, LogFace(headers, table.kind), answers)
        }
    }
}
