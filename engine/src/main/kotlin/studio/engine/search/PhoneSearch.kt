package studio.engine.search

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.files.RevealedFiles
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.matchingOption
import studio.engine.vm.selection
import studio.engine.world.Ctx
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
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

    /** Expose a kind, never a subset of eligible answers or the contents of the target table. */
    @Synchronized
    public fun acceptsMessages(frame: SessionState): Boolean {
        if (session.state.value !== frame || index?.ready() != true) return false
        val open = frame.interaction ?: return false
        if (open.present != Presentation.TOOL && open.present != Presentation.ACTION) return false
        val definition = frame.view.pack?.interactions?.getOrNull(open.index) ?: return false
        return definition.options.any { option -> option.targets.any { it is Target.Message } }
    }

    /** Resolve only on confirmation. An unrelated row is a UI miss and never reaches the journal. */
    @Synchronized
    public fun confirm(
        frame: SessionState,
        thread: ThreadId,
        seq: Int,
        miss: () -> Unit,
        completed: (Boolean) -> Unit,
    ): Boolean {
        if (!acceptsMessages(frame)) return false
        val address = Location<Ctx>(OpContext.InThread(thread), seq.toLong(), SearchField.MESSAGE)
        val input = index?.messageAnswer(address) { true } ?: return false
        val definition = frame.view.pack?.interactions?.getOrNull(input.interaction) ?: return false
        val selected = frame.view.raw.selection(input.target, seq) ?: return false
        if (session.state.value !== frame) return false
        if (definition.matchingOption(selected) == null) {
            miss()
        } else {
            session.playFrom(frame, input) { accepted, _ -> completed(accepted) }
        }
        return true
    }

    @Synchronized
    override fun close() {
        index = null
    }

    private companion object {
        const val NONE = 0
    }
}
