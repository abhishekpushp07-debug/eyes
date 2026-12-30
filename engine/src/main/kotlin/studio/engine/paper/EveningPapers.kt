package studio.engine.paper

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.DirectorState
import studio.engine.director.RevealedWorld
import studio.engine.files.filesAt
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.sitting.SittingBook
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileVisibility
import studio.script.model.pack.TitlePack

/** Everything his road has written in one episode, as far as he has seen it, the newest first. */
internal fun SessionState.papers(
    book: SittingBook,
    files: FileDirectory?,
): PersistentList<WrittenPaper> =
    (book.records(this, files) + view.signatures() + speeches())
        .sortedByDescending { (row) -> row }
        .map { (_, paper) -> paper }
        .toPersistentList()

/** The same for a finished episode at its end. The pack has to be whole: a record needs its operations, pins and notes. */
internal fun RevealedWorld.papers(
    title: TitlePack,
    kept: Set<FileVisibility> = emptySet(),
): PersistentList<WrittenPaper> {
    val whole = pack ?: return persistentListOf()
    val end = SessionState(this, DirectorState(revealed = revealed, locked = false), SessionStatus.EPISODE_ENDED)
    return end.papers(SittingBook(whole, title.manifest.locale), title.filesAt(this, kept))
}
