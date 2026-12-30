package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.phone.Phones
import studio.engine.phone.on
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.Lexicon
import studio.script.model.Cast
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
import studio.script.model.words.CallWords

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
        /** As the writer wrote it. */
        public val place: String? = null,
        private val call: List<String>? = null,
    ) {
        public val source: Target get() = fact.source
        public val clock: String? get() = fact.clock

        /** The same in the words of his phone: a row of an operator's list says in a word of the file how the call went. */
        public fun text(words: Lexicon): String = call?.let { CallWords.line(it, words) } ?: text
    }

    /** A sentence he has read, and where. */
    public class Told internal constructor(
        public val text: String,
        public val from: String,
    )

    /** Every line has the name that his phone shows. */
    public class Board internal constructor(
        private val table: TimelineTable,
        public val lanes: PersistentList<Lane>,
        public val entries: PersistentList<Entry>,
        /** Clocks whose error the player has read. */
        public val clocks: PersistentList<Clock>,
        private val told: Map<String, Told> = emptyMap(),
    ) {
        /** The words that told him of [clock]. Null when he has known it since an earlier episode. */
        public fun told(clock: Clock): Told? = told[clock.id]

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
                kept.find(fact.source)?.let { it to frame.stated(fact.copy(source = it.source), it) }
            }
        val used = stated.mapNotNullTo(mutableSetOf()) { it.first.sent }
        val own = kept.messages.filter { it.sent !in used }.mapNotNull { frame.sentBy(it) }
        val laid = stated.map { it.second } + own
        val entries = laid.map { it.second }
        val known = (table.lanes + laid.mapNotNull { it.first }).distinctBy { it.id }
        val taken = entries.mapTo(mutableSetOf()) { it.fact.lane }
        val told = table.clocks.mapNotNull { clock -> clock.told?.let(kept::read)?.let { clock.id to it } }.toMap()
        val clocks = table.clocks.filter { it.told == null || it.id in told }
        val cast = Phones.inHand(frame)?.let { session.title.on(it.phone).cast } ?: frame.view.raw.cast
        return Board(
            table,
            known.filter { it.id in taken }.map { it.named(cast) }.toPersistentList(),
            entries.toPersistentList(),
            clocks.toPersistentList(),
            told,
        )
    }

    /** Where the writer has laid it. Only what a number says of itself stays with the number. */
    private fun SessionState.stated(
        fact: TimelineTable.Fact,
        kept: Kept,
    ): Pair<Lane?, Entry> {
        val his = kept.sent != null && table.lanes.any { it.id == fact.lane && it.contact == kept.sent.by }
        val lane = if (his) nameless(kept.sent) else null
        return lane to entry(if (lane == null) fact else fact.copy(lane = lane.id), kept)
    }

    /** A message vouches for its sender at its own minute. */
    private fun SessionState.sentBy(message: Kept): Pair<Lane, Entry>? {
        val sent = message.sent ?: return null
        val lane =
            nameless(sent) ?: table.lanes.firstOrNull { it.contact == sent.by } ?: Lane(LaneId(sent.by.value), sent.by)
        return lane to entry(TimelineTable.Fact(message.source, lane.id, sent.at), message)
    }

    /**
     * A number without a name has a lane of its own in each chat, and two of them in one chat are two people. What the
     * player writes to it is still his own.
     */
    private fun SessionState.nameless(sent: Sent): Lane? {
        if (sent.by == view.raw.player || senderName(sent.thread, sent.by) != null) return null
        val members =
            view.raw.cast.threads
                .find { it.id == sent.thread }
                ?.members
                .orEmpty()
        return Lane(LaneId("$NAMELESS${sent.thread} ${members.indexOf(sent.by)}"), name = ANONYMOUS)
    }

    private fun entry(
        fact: TimelineTable.Fact,
        kept: Kept,
    ) = Entry(fact, kept.text, kept.from, fact.place?.let(pack.places::get), kept.call)

    /** As the phone in hand calls that person. A line that the writer has given a name keeps it. */
    private fun Lane.named(cast: Cast): Lane = copy(name = name ?: contact?.let(cast::shownName))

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
