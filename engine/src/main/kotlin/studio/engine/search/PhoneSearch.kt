package studio.engine.search

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import studio.engine.query.Selectors
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.matchingOption
import studio.engine.vm.selection
import studio.engine.world.Ctx
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import java.lang.ref.WeakReference

public typealias MessageMatch = Selectors.MessageMatch

/** Own one instance per active save. A restart invalidates the prior instance even if sequence numbers repeat. */
public typealias PhoneSearch = Selectors.PhoneSearch

internal class BoundPhoneSearch(
    private val session: TitleSession,
    title: TitlePack,
) : PhoneSearch {
    private var index: SessionSearch? = SessionSearch(session, title) { session.fileProjection(session.state.value) }

    @Volatile
    private var dates: DateIndex? = null

    /** The strip requests dates only on opening. Scrubbing then performs two bounds checks, without a text query. */
    override suspend fun days(): PersistentList<StoryDate> {
        val frame = session.state.value
        val context = currentCoroutineContext()
        context.ensureActive()
        dates?.takeIf { it.current(frame) }?.let { return it.days }
        prepareHistory()
        val times = synchronized(this) { index?.times(frame) } ?: return persistentListOf()
        val minutes = ArrayList<Long>()
        for (time in times) {
            context.ensureActive()
            minutes.add(time.epochMinute)
        }
        val result = DateIndex(frame, minutes.toLongArray().apply { sort() })
        context.ensureActive()
        return synchronized(this) {
            if (index?.visible(frame) != true) return@synchronized persistentListOf()
            dates = result
            result.days
        }
    }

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
        val includeTranscripts = request.terms.isNotBlank()
        query(request).mapNotNullTo(matches) { displayed(it, includeTranscripts) }
        return matches.build()
    }

    private fun SessionSearch.displayed(
        hit: Hit<Ctx>,
        includeTranscripts: Boolean,
    ): MessageMatch? {
        val location = hit.entry.location
        val context = location.context as? OpContext.InThread ?: return null
        val previous = previous(location)
        if (location.field == SearchField.HISTORY && previous == null) return null
        val spoken = transcript(location)
        if (location.field == SearchField.TRANSCRIPT && (!includeTranscripts || spoken == null)) return null
        return MessageMatch(context.id, location.seq.toInt(), hit.offsets.toPersistentList(), previous, spoken)
    }

    /** The time strip can sample a window without parsing, ranking or allocating a result list. */
    override fun countBetween(
        from: StoryInstant,
        to: StoryInstant,
    ): Int {
        val calendar = dates
        if (calendar != null) {
            return if (calendar.current(session.state.value)) calendar.count(from, to) else NONE
        }
        return synchronized(this) {
            val search = index ?: return@synchronized NONE
            if (search.ready()) search.countBetween(from, to) else NONE
        }
    }

    /** Expose a kind, never a subset of eligible answers or the contents of the target table. */
    @Synchronized
    override fun acceptsMessages(frame: SessionState): Boolean {
        if (index?.visible(frame) != true) return false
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
        if (!acceptsMessages(frame) || index?.ready() != true) return false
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
        dates = null
    }

    private class DateIndex(
        frame: SessionState,
        private val minutes: LongArray,
    ) {
        private val source = WeakReference(frame)
        val days =
            buildList {
                var previous = Long.MIN_VALUE
                for (minute in minutes) {
                    val day = minute.floorDiv(MINUTES_PER_DAY)
                    if (day != previous) add(StoryInstant(minute).date)
                    previous = day
                }
            }.toPersistentList()

        fun current(frame: SessionState): Boolean = source.get() === frame

        fun count(
            from: StoryInstant,
            to: StoryInstant,
        ): Int = if (to < from) NONE else bound(to.epochMinute, true) - bound(from.epochMinute, false)

        private fun bound(
            minute: Long,
            inclusive: Boolean,
        ): Int {
            var low = NONE
            var high = minutes.size
            while (low < high) {
                val middle = (low + high) ushr HALF_SHIFT
                val value = minutes[middle]
                if (value < minute || (inclusive && value == minute)) low = middle.inc() else high = middle
            }
            return low
        }
    }

    private companion object {
        const val MINUTES_PER_DAY = 1_440L
        const val HALF_SHIFT = 1
        const val NONE = 0
    }
}
