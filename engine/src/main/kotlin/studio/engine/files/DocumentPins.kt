package studio.engine.files

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.query.filePage
import studio.engine.query.hasPinRoom
import studio.engine.session.SessionState
import studio.engine.session.TitleSession.SavedLine
import studio.engine.session.ViewState
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.Target

/** Resolve each document once, even when a player has saved several lines on the same page. */
internal fun SessionState.documentBookmarks(files: FileDirectory): PersistentList<SavedLine> {
    val lines = viewState.linePins
    if (lines.isEmpty()) return persistentListOf()
    val pack = view.pack ?: return persistentListOf()
    val wanted = lines.mapTo(mutableSetOf()) { it.file }
    val documents =
        files.files
            .filter { it.id in wanted && it.source is FileContent.Document }
            .associate { it.id to pack.filePage(it) }
    return lines
        .mapNotNull { line ->
            val document = documents[line.file] ?: return@mapNotNull null
            val row = document.passages.getOrNull(line.number.dec()) ?: return@mapNotNull null
            if (row.first != line) return@mapNotNull null
            SavedLine(line, document.file.details.name, row.second)
        }.toPersistentList()
}

/** Validate the exact one-based address under the mailbox before accepting it. */
internal fun SessionState.editLine(
    files: FileDirectory,
    line: Target.Line,
    saved: Boolean,
): ViewState? {
    val lines = viewState.linePins
    if (saved == (line in lines) || (saved && !hasPinRoom())) return null
    val file = files.files.singleOrNull { it.id == line.file } ?: return null
    if (file.source !is FileContent.Document) return null
    val document = view.pack?.filePage(file) ?: return null
    if (document.passages.getOrNull(line.number.dec())?.first != line) return null
    val changed = if (saved) lines.adding(line) else lines.removing(line)
    return viewState.copy(player = viewState.player.copy(linePins = changed))
}
