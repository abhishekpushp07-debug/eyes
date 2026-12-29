package studio.engine.files

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.query.filePage
import studio.engine.query.hasPinRoom
import studio.engine.session.SessionState
import studio.engine.session.TitleSession.SavedLine
import studio.engine.session.ViewState
import studio.kernel.AssetId
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.LogRowTarget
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
    val lines = viewState.linePins.edited(line, saved, hasPinRoom()) ?: return null
    if (!shows(files, line.file, line.number, line)) return null
    return viewState.copy(player = viewState.player.copy(linePins = lines))
}

internal fun SessionState.editRow(
    files: FileDirectory,
    row: LogRowTarget,
    saved: Boolean,
): ViewState? {
    val rows = viewState.player.rowPins.edited(row, saved, hasPinRoom()) ?: return null
    if (!shows(files, row.file, row.number, row)) return null
    return viewState.copy(player = viewState.player.copy(rowPins = rows))
}

private fun <T> PersistentList<T>.edited(
    pin: T,
    saved: Boolean,
    room: Boolean,
): PersistentList<T>? =
    when {
        saved == (pin in this) -> null
        saved -> if (room) adding(pin) else null
        else -> removing(pin)
    }

/** Only a document has lines and only a register has rows, so the found [address] also proves the kind of file. */
private fun SessionState.shows(
    files: FileDirectory,
    id: AssetId,
    number: Int,
    address: Target,
): Boolean {
    val file = files.files.singleOrNull { it.id == id } ?: return false
    val passages = view.pack?.filePage(file)?.passages ?: return false
    return passages.getOrNull(number.dec())?.first == address
}
