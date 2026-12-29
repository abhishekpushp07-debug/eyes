package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Target
import studio.script.model.story.Clash
import studio.script.model.story.Gap
import studio.script.model.story.LaneFact
import studio.script.model.story.LaneId
import studio.script.model.story.TimelineTable
import studio.script.model.story.TimelineTable.Clock
import studio.script.model.story.TimelineTable.Lane
import studio.script.model.story.clashes
import studio.script.model.story.gaps

/** The night as the player can lay it: only what he holds, only at the times he has read. */
public class Timelines private constructor(
    private val table: TimelineTable,
    private val pack: EpisodePack,
) {
    /** One thing on a thread: its words, where it came from, and the clock that printed its time. */
    public class Entry internal constructor(
        internal val fact: TimelineTable.Fact,
        public val text: String,
        public val from: String,
    ) {
        public val source: Target get() = fact.source
        public val clock: String? get() = fact.clock
    }

    public class Board internal constructor(
        private val table: TimelineTable,
        public val lanes: PersistentList<Lane>,
        public val entries: PersistentList<Entry>,
        /** Clocks whose error the player has read. */
        public val clocks: PersistentList<Clock>,
    ) {
        /** One fact for each entry, in the same order, with the clocks in [set] turned to the right time. */
        public fun facts(set: Set<String> = emptySet()): PersistentList<LaneFact> {
            val offsets = clocks.filter { it.id in set }.associate { it.id to it.offset }
            return entries.map { it.fact.laid(offsets[it.clock] ?: RIGHT) }.toPersistentList()
        }

        public fun gaps(set: Set<String> = emptySet()): PersistentList<Gap> =
            facts(set).gaps(table.shortest).toPersistentList()

        public fun clashes(set: Set<String> = emptySet()): PersistentList<Clash> =
            facts(set).clashes(table.ways).toPersistentList()
    }

    /** Empty when the frame has passed. The writer's word about a message replaces what the message says by itself. */
    public fun board(
        session: TitleSession,
        frame: SessionState,
    ): Board = board(session, frame, all = false)

    /** False when nothing was handed in: the frame has passed, or what he marks does not stand on his own line. */
    public fun answer(
        session: TitleSession,
        frame: SessionState,
        input: Input.Submit,
        miss: (SessionState) -> Unit,
        send: (Input.Submit) -> Unit,
    ): Boolean = session.answerOnLine(frame, input, miss, send)

    /**
     * The clocks he has read about and not turned, when his answer would have been right with them. The tool names them
     * after a miss and says no more.
     */
    public fun forgotten(
        session: TitleSession,
        frame: SessionState,
        marked: Gap,
        set: Set<String>,
    ): PersistentList<Clock> = session.forgottenClocks(frame, marked, set).toPersistentList()

    /** With [all] the line as it would be if he had kept everything he can read. The list of last resort needs it. */
    internal fun board(
        session: TitleSession,
        frame: SessionState,
        all: Boolean,
    ): Board {
        if (frame !== session.state.value || frame.view.pack?.header != pack.header) return EMPTY
        val kept = KeptThings(session, frame, pack, all)
        val stated =
            table.facts.mapNotNull { fact ->
                kept.find(fact.source)?.let { it to Entry(fact.copy(source = it.source), it.text, it.from) }
            }
        val used = stated.mapNotNullTo(mutableSetOf()) { it.first.sent }
        val own = kept.messages.filter { it.sent !in used }.mapNotNull { frame.sentBy(it) }
        val entries = stated.map { it.second } + own.map { it.second }
        val known = (table.lanes + own.map { it.first }).distinctBy { it.id }
        val taken = entries.mapTo(mutableSetOf()) { it.fact.lane }
        val clocks = table.clocks.filter { clock -> clock.told?.let(kept::readable) != false }
        return Board(
            table,
            known.filter { it.id in taken }.toPersistentList(),
            entries.toPersistentList(),
            clocks.toPersistentList(),
        )
    }

    /** A message vouches for its sender at its own minute. A number without a name keeps its own thread. */
    private fun SessionState.sentBy(message: Kept): Pair<Lane, Entry>? {
        val sent = message.sent ?: return null
        val lane =
            if (senderName(sent.thread, sent.by) == null) {
                Lane(LaneId(NAMELESS + sent.thread.value), name = message.from)
            } else {
                table.lanes.firstOrNull { it.contact == sent.by } ?: Lane(LaneId(sent.by.value), sent.by)
            }
        return lane to Entry(TimelineTable.Fact(message.source, lane.id, sent.at), message.text, message.from)
    }

    public companion object {
        private const val RIGHT = 0

        /** No line of the book is called so, not even by accident: it would tell whose number this is. */
        private const val NAMELESS = "? "
        private val NOTHING = TimelineTable(emptyList(), emptyList())
        internal val EMPTY = Board(NOTHING, persistentListOf(), persistentListOf(), persistentListOf())

        /** Null when the title keeps no timeline in this episode. */
        public fun of(pack: EpisodePack): Timelines? = TimelineTable.TABLE.of(pack)?.let { Timelines(it, pack) }
    }
}
