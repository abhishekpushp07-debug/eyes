package studio.engine.search

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import studio.engine.edit.strayEdits
import studio.engine.session.HistoryItem
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.social.Social
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.engine.world.PlayerPin
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext

/** Season-wide addresses for finished episodes never share a posting field with local sequence numbers. */
internal class EarlierMessages private constructor(
    private val threads: Map<ThreadId, List<HistoryItem>>,
    val edits: Int,
    val past: Social.Past = Social.Past.None,
) {
    /** The same without lines that a feed took away since. */
    fun without(gone: Set<PlayerPin>): EarlierMessages =
        EarlierMessages(
            threads.mapValues { (thread, rows) ->
                rows.filter { PlayerPin(thread, it.item.seq, it.episode) !in gone }
            },
            edits,
            past,
        )

    fun at(location: Location<Ctx>): HistoryItem? {
        if (location.field != SearchField.HISTORY) return null
        val context = location.context as? OpContext.InThread ?: return null
        val rows = threads[context.id] ?: return null
        return rows.getOrNull(rows.binarySearchBy(location.seq) { it.seq.toLong() })
    }

    fun only(on: (ThreadId) -> Boolean): EarlierMessages =
        if (threads.keys.all(on)) this else EarlierMessages(threads.filterKeys(on), edits, past)

    fun times(): Sequence<StoryInstant> =
        threads.values
            .asSequence()
            .flatten()
            .mapNotNull { (it.item as Item.Bubble).at }

    fun entries(): Sequence<Pair<SearchEntry<Ctx>, String>> =
        sequence {
            for ((thread, rows) in threads) {
                val context = OpContext.InThread(thread)
                for (row in rows) {
                    val bubble = row.item as Item.Bubble
                    val where = Location<Ctx>(context, row.seq.toLong(), SearchField.HISTORY)
                    yield(SearchEntry(where, bubble.at, bubble.from) to bubble.body.shownText())
                }
            }
        }

    companion object {
        suspend fun read(
            session: TitleSession,
            frame: SessionState,
            eligible: Set<ThreadId>,
        ): EarlierMessages? {
            val rows = mutableMapOf<ThreadId, List<HistoryItem>>()
            val episode = frame.episode.episode
            if (episode <= FIRST_EPISODE) return EarlierMessages(rows, frame.view.strayEdits)
            for (thread in eligible) {
                currentCoroutineContext().ensureActive()
                if (session.state.value !== frame) return null
                val past = session.history(thread).filter { it.earlierThan(episode) }
                if (past.isNotEmpty()) rows[thread] = past
            }
            val past = Social.Past(session.pastEpisodes(frame))
            return EarlierMessages(rows, frame.view.strayEdits, past).takeIf { session.state.value === frame }
        }

        private fun HistoryItem.earlierThan(current: Int): Boolean =
            history && episode in FIRST_EPISODE until current && item.seq >= FIRST_ITEM && item is Item.Bubble

        private const val FIRST_EPISODE = 1
        private const val FIRST_ITEM = 1
    }
}

internal fun Body.shownText(): String =
    when (this) {
        is Body.Text -> text
        is Body.Doc -> name
        is Body.Forward -> what
        is Body.Media -> caption
    }
