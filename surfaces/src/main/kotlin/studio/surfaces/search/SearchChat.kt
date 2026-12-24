package studio.surfaces.search

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.query.ThreadRow
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.FileContent
import studio.surfaces.forSearch

internal class SearchChat(
    val id: ThreadId,
    val title: String,
    val kind: ThreadKind,
)

/** A saved chat contributes only the name on a unique visible file. Never expose the archive's cast title. */
internal fun TitleSession.searchChats(
    frame: SessionState,
    rows: List<ThreadRow>,
    anonymous: Set<ThreadId>,
): ImmutableList<SearchChat> {
    val books =
        revealedFiles(frame)
            ?.files
            .orEmpty()
            .filter { it.source is FileContent.OldChat }
            .groupBy { (it.source as FileContent.OldChat).id }
    val chats = mutableListOf<SearchChat>()
    for (row in rows) {
        if (row.kind == ThreadKind.ARCHIVE || row.id in books) continue
        val shown = row.forSearch(anonymous)
        chats.add(SearchChat(shown.id, shown.title, shown.kind))
    }
    for ((thread, files) in books) {
        val file = files.singleOrNull() ?: continue
        chats.add(SearchChat(thread, file.details.name, ThreadKind.ARCHIVE))
    }
    return chats.toPersistentList()
}

internal fun Item.Bubble.archived(): Boolean = seq < FIRST_LIVE && body is Body.Text && at != null

private const val FIRST_LIVE = 0
