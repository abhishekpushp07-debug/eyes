package studio.engine.files

import kotlinx.collections.immutable.PersistentList
import studio.engine.query.filePage
import studio.engine.query.hasPinRoom
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.session.ViewState
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.LogRowTarget

/** Several rows of a register in one act: all of them or none. A row that is there already takes no second place. */
internal fun SessionState.editRows(
    files: FileDirectory,
    rows: Collection<LogRowTarget>,
    saved: Boolean,
): ViewState? {
    val kept = viewState.player.rowPins
    val changed = rows.toSet().filter { saved != (it in kept) }
    if (changed.isEmpty()) return null
    if (!saved) return holding(kept.removingAll(changed)).viewState
    if (!shows(files, changed)) return null
    // When all the others lie there, one place has to be left for the last.
    if (!holding(kept.addingAll(changed.drop(LAST))).hasPinRoom()) return null
    return holding(kept.addingAll(changed)).viewState
}

/** Whether all of [rows] can be kept in one act. A screen asks before it offers it. */
public fun TitleSession.canKeepRows(
    frame: SessionState,
    rows: PersistentList<LogRowTarget>,
): Boolean = revealedFiles(frame)?.let { frame.editRows(it, rows, saved = true) } != null

private fun SessionState.holding(rows: PersistentList<LogRowTarget>): SessionState =
    copy(viewState = viewState.copy(player = viewState.player.copy(rowPins = rows)))

/** Reads each paper once, however many of its rows are asked for. */
private fun SessionState.shows(
    files: FileDirectory,
    rows: List<LogRowTarget>,
): Boolean =
    rows.groupBy { it.file }.all { (id, asked) ->
        val page = files.files.singleOrNull { it.id == id }?.let { view.pack?.filePage(it) }
        val shown = page?.passages.orEmpty().mapTo(mutableSetOf()) { it.first }
        shown.containsAll(asked)
    }

private const val LAST = 1
