package studio.engine.search

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.query.Selectors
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

public typealias MessageMatch = Selectors.MessageMatch

/** Own one instance per active save. A restart invalidates the prior instance even if sequence numbers repeat. */
public typealias PhoneSearch = Selectors.PhoneSearch

internal class BoundPhoneSearch(
    private val session: TitleSession,
    title: TitlePack,
) : PhoneSearch {
    private var index: SessionSearch? = SessionSearch(session, title) { session.fileProjection(session.state.value) }

    override suspend fun prepareHistory() {
        val search = synchronized(this) { index?.takeUnless { it.hasEarlier() } } ?: return
        val frame = session.state.value
        val earlier = search.readEarlier(frame) ?: return
        synchronized(this) {
            if (index === search && session.state.value === frame) search.includeEarlier(earlier)
        }
    }

    @Synchronized
    override fun query(
        text: String,
        from: StoryInstant?,
        to: StoryInstant?,
        thread: ThreadId?,
    ): PersistentList<MessageMatch> {
        val search = index ?: return persistentListOf()
        val frame = session.state.value
        if (!search.ready()) return persistentListOf()
        val contexts = if (thread == null) emptySet() else setOf<Ctx>(OpContext.InThread(thread))
        val query = Query(text, from, to, SearchFilters(contexts))
        val matches = search.displayedMatches(query)
        return if (session.state.value === frame) matches else persistentListOf()
    }

    private fun SessionSearch.displayedMatches(request: Query<Ctx>): PersistentList<MessageMatch> {
        val matches = persistentListOf<MessageMatch>().builder()
        for (hit in query(request)) {
            val location = hit.entry.location
            val context = location.context as? OpContext.InThread ?: continue
            val previous = previous(location)
            if (location.field == SearchField.HISTORY && previous == null) continue
            val spoken = transcript(location)
            if (location.field == SearchField.TRANSCRIPT && (request.terms.isBlank() || spoken == null)) continue
            val offsets = hit.offsets.toPersistentList()
            matches.add(MessageMatch(context.id, location.seq.toInt(), offsets, previous, spoken))
        }
        return matches.build()
    }

    /** The time strip can sample a window without parsing, ranking or allocating a result list. */
    @Synchronized
    override fun countBetween(
        from: StoryInstant,
        to: StoryInstant,
    ): Int {
        val search = index ?: return NONE
        return if (search.ready()) search.countBetween(from, to) else NONE
    }

    /** Expose a kind, never a subset of eligible answers or the contents of the target table. */
    @Synchronized
    override fun acceptsMessages(frame: SessionState): Boolean {
        if (session.state.value !== frame || index?.ready() != true) return false
        val open = frame.interaction ?: return false
        if (open.present != Presentation.TOOL && open.present != Presentation.ACTION) return false
        val definition =
            frame.view.pack
                ?.interactions
                ?.getOrNull(open.index) ?: return false
        return definition.options.any { option -> option.targets.any { it is Target.Message } }
    }

    /** Resolve only on confirmation. An unrelated row is a UI miss and never reaches the journal. */
    @Synchronized
    override fun confirm(
        frame: SessionState,
        thread: ThreadId,
        seq: Int,
        miss: () -> Unit,
        completed: (Boolean) -> Unit,
    ): Boolean {
        if (!acceptsMessages(frame)) return false
        val address = Location<Ctx>(OpContext.InThread(thread), seq.toLong(), SearchField.MESSAGE)
        val input = index?.messageAnswer(address) { true } ?: return false
        val definition =
            frame.view.pack
                ?.interactions
                ?.getOrNull(input.interaction) ?: return false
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
