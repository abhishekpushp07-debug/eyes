package studio.engine.director

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import studio.engine.edit.changedThreads
import studio.engine.phone.inHand
import studio.engine.query.DayBreaks
import studio.engine.query.InteractionView
import studio.engine.query.collectIncomingMessages
import studio.engine.query.interactionView
import studio.engine.vm.Input
import studio.engine.vm.StoryRows
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.engine.world.PinOffer
import studio.engine.world.Status
import studio.engine.world.World
import studio.kernel.FlagId
import studio.kernel.PinId
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation

private const val START = 0
private const val HALF = 2
private val NO_FACTS = IntArray(START)

public class ItemsPrefix internal constructor(
    private val source: PersistentList<Item>,
    private val revealed: Int,
    private val facts: IntArray = NO_FACTS,
    private val told: ItemsPrefix? = null,
) : AbstractList<Item>() {
    /** What came line by line. It differs from these rows where a message was changed afterwards. */
    internal val lines: ItemsPrefix get() = told ?: this

    private val played =
        run {
            var low = START
            var high = source.size
            while (low < high) {
                val mid = low + (high - low) / HALF
                if (source[mid].seq <= revealed) low = mid.inc() else high = mid
            }
            low
        }

    override val size: Int = played - facts.count { it < played }

    /** Resolve each marker on demand. The unrevealed tail cannot contribute even its date. */
    public fun dayBreak(index: Int): StoryDate? {
        val item = getOrNull(index) ?: return null
        val date = item.at?.date ?: return null
        val previous = getOrNull(index.dec())?.at?.date
        return DayBreaks.before(previous, date, item.seq.toLong())?.date
    }

    override fun get(index: Int): Item {
        if (index !in indices) throw IndexOutOfBoundsException(index.toString())
        return source[position(index)]
    }

    /** Whether playback stayed on this timeline from the given row until now. Silent facts are part of the stay. */
    public fun unbrokenFrom(index: Int): Boolean {
        val seq = get(index).seq
        if (told != null) return told.unbrokenFrom(told.binarySearchBy(seq) { it.seq })
        return revealed - seq == played.dec() - position(index)
    }

    private fun position(index: Int): Int {
        var position = index
        for (fact in facts) if (fact <= position) position++
        return position
    }
}

/** Where story facts stand in a timeline. Facts happen in live play only, so the walk never enters history. */
private fun PersistentList<Item>.facts(): IntArray? {
    val live = binarySearchBy(START) { it.seq }.inv()
    val found = (live until size).filter { this[it].silent }
    return if (found.isEmpty()) null else found.toIntArray()
}

public class RevealedWorld internal constructor(
    @get:JvmSynthetic internal val raw: World,
    public val revealed: Int,
    @get:JvmSynthetic internal val pack: EpisodePack?,
    private val story: StoryRows,
) {
    public constructor(
        raw: World,
        revealed: Int,
        pack: EpisodePack? = null,
    ) : this(raw, revealed, pack, StoryRows.EMPTY)

    init {
        require(revealed in START..raw.seq)
    }

    /** Only a preview of the first typed page can leave the revealed projection. */
    public data class DocumentPreview(
        public val template: String,
        public val pageCount: Int,
        public val firstLines: String,
    )

    /** Every row the phone may show. Story facts share the numbering, but no screen, list or reader ever meets one. */
    public fun items(ctx: Ctx): ItemsPrefix {
        val source = if (ctx is OpContext.InThread) raw.threads[ctx.id]?.items else raw.timelines[ctx]
        return ItemsPrefix(source ?: persistentListOf(), revealed, facts[ctx] ?: NO_FACTS)
    }

    private val facts: Map<Ctx, IntArray> by lazy {
        buildMap {
            for ((id, thread) in raw.threads) thread.items.facts()?.let { put(OpContext.InThread(id), it) }
            for ((ctx, items) in raw.timelines) items.facts()?.let { put(ctx, it) }
        }
    }

    /** The main operation behind a row. Null for a seed, for a line of an answer and for a row not seen yet. */
    internal fun pcOf(seq: Int): Int? = if (seq > revealed) null else story.pcOf(seq)

    /** The main operation behind the row that comes next. Only for the row whose first parts are on the screen already. */
    internal val arriving: Int? get() = story.pcOf(revealed.inc())

    /** The question and the option whose answer this row belongs to, the player's own line included. */
    internal fun answerOf(seq: Int): Input.Choose? = if (seq > revealed) null else story.answerOf(seq)

    /** Whether he has read all that an answer brought. Its rows stand in one piece, so the next row knows. */
    internal fun isTold(answer: Input.Choose): Boolean = story.answerOf(revealed.inc()) != answer

    /** The row that an operation came with, or the first one after it. Null until then, and for a branch not taken. */
    internal fun playedAt(pc: Int): Int? = story.playedAt(pc)?.takeIf { it <= revealed }

    /** Every pill of one kind that the player has passed, in order. */
    internal fun pills(kind: String): List<Item.Pill> {
        val all = story.pills(kind)
        return if (all.isEmpty() || all.last().seq <= revealed) all else all.filter { it.seq <= revealed }
    }

    /** The main operation of the last visible row, or of the last one before it that has any. */
    internal val reached: Int? get() = story.reached(revealed)

    internal fun same(item: Item): Item = story.same(item)

    /** The row after which a flag counts, zero for one that was carried in. */
    internal fun setAt(flag: FlagId): Int? =
        if (flag in raw.flags) (story.setAt(flag) ?: START).takeIf { it <= revealed } else null

    public val interaction: InteractionView?
        get() {
            if (revealed < raw.seq || pack == null) return null
            val index = raw.pending.interaction ?: raw.pending.optional.firstOrNull() ?: return null
            return raw.interactionView(pack, index)
        }

    /** A tool that stays open while something else is asked. He may answer with a thing he lays down. */
    internal val window: InteractionView?
        get() {
            if (revealed < raw.seq || pack == null || raw.pending.interaction == null) return null
            return raw.pending.optional
                .mapNotNull { raw.interactionView(pack, it) }
                .firstOrNull { it.present == Presentation.TOOL }
        }

    public val offers: PersistentMap<PinId, PinOffer>
        get() = if (revealed == raw.seq) raw.pending.offers else persistentMapOf()

    public val ended: Boolean get() = revealed == raw.seq && raw.status == Status.ENDED

    /** On every phone. Only what the player may see is [incomingInHand]. */
    internal val incoming by lazy { collectIncomingMessages() }
    internal val incomingInHand by lazy { inHand(incoming) }

    internal val changed by lazy { changedThreads() }

    private val time by lazy { clockView() }

    /** The first non-archive minute of this run, including a restored run. Never expose a future item. */
    public val firstStoryTime: StoryInstant? by lazy {
        if (time.clock == null) null else RevealedWorld(raw, START).nextTimed
    }

    /** Opening metadata is available even before the first visible item. Untimed packs have no minute. */
    public val episodeDate: StoryDate? get() = pack?.header?.date
    public val openingMinute: StoryInstant? get() = pack?.firstAuthoredTime

    public val storyClock: StoryInstant? get() = time.clock
    public val storyDate: StoryDate? get() = time.clock?.date
    public val nextTimed: StoryInstant? get() = time.nextTimed
}
