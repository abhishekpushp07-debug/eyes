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
import studio.script.model.ir.OpContext
import studio.surfaces.forSearch

internal class SearchChat(
    val id: ThreadId,
    val title: String,
    val kind: ThreadKind,
    val archive: String? = null,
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
            .groupByTo(mutableMapOf()) { (it.source as FileContent.OldChat).id }
    val chats = mutableListOf<SearchChat>()
    for (row in rows) {
        if (row.kind == ThreadKind.ARCHIVE) continue
        if (row.id in books && !frame.hasLiveRow(row.id)) continue
        val shown = row.forSearch(anonymous)
        val archive =
            books
                .remove(row.id)
                ?.singleOrNull()
                ?.details
                ?.name
        chats.add(SearchChat(shown.id, shown.title, shown.kind, archive))
    }
    for ((thread, files) in books) {
        val name = files.singleOrNull()?.details?.name ?: continue
        chats.add(SearchChat(thread, name, ThreadKind.ARCHIVE, name))
    }
    return chats.toPersistentList()
}

private fun SessionState.hasLiveRow(thread: ThreadId): Boolean =
    view.items(OpContext.InThread(thread)).lastOrNull()?.let { it.seq >= FIRST_LIVE } == true

internal fun Item.Bubble.archived(): Boolean = seq < FIRST_LIVE && body is Body.Text && at != null

private const val FIRST_LIVE = 0
