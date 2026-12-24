package studio.engine.search

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.files.RevealedFiles
import studio.engine.session.TitleSession
import studio.engine.world.Ctx
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack

/** A revealed address and folded token offsets. Resolve the bubble again in the current view before rendering. */
public class MessageMatch internal constructor(
    public val thread: ThreadId,
    public val seq: Int,
    public val offsets: PersistentList<Int>,
)

/** Own one instance per active save. A restart invalidates the prior instance even if sequence numbers repeat. */
public class PhoneSearch(
    private val session: TitleSession,
    title: TitlePack,
) : AutoCloseable {
    private val directory = RevealedFiles.start(title)
    private var index: SessionSearch? = SessionSearch(session, title) { directory }

    @Synchronized
    public fun query(
        text: String,
        from: StoryInstant? = null,
        to: StoryInstant? = null,
        thread: ThreadId? = null,
    ): PersistentList<MessageMatch> {
        val search = index ?: return persistentListOf()
        val frame = session.state.value
        if (!search.ready()) return persistentListOf()
        val contexts = if (thread == null) emptySet() else setOf<Ctx>(OpContext.InThread(thread))
        val query = Query(text, from, to, SearchFilters(contexts))
        val matches = persistentListOf<MessageMatch>().builder()
        for (hit in search.query(query)) {
            val location = hit.entry.location
            val context = location.context as? OpContext.InThread ?: continue
            matches.add(MessageMatch(context.id, location.seq.toInt(), hit.offsets.toPersistentList()))
        }
        return if (session.state.value === frame) matches.build() else persistentListOf()
    }

    /** The time strip can sample a window without parsing, ranking or allocating a result list. */
    @Synchronized
    public fun countBetween(
        from: StoryInstant,
        to: StoryInstant,
    ): Int {
        val search = index ?: return NONE
        return if (search.ready()) search.countBetween(from, to) else NONE
    }

    @Synchronized
    override fun close() {
        index = null
    }

    private companion object {
        const val NONE = 0
    }
}
