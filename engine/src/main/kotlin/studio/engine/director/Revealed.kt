package studio.engine.director

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import studio.engine.query.DayBreaks
import studio.engine.query.InteractionView
import studio.engine.query.collectIncomingMessages
import studio.engine.query.interactionView
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.engine.world.PinOffer
import studio.engine.world.Status
import studio.engine.world.World
import studio.kernel.PinId
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext

private const val START = 0
private const val HALF = 2

public class ItemsPrefix internal constructor(
    private val source: PersistentList<Item>,
    revealed: Int,
) : AbstractList<Item>() {
    override val size: Int =
        run {
            var low = START
            var high = source.size
            while (low < high) {
                val mid = low + (high - low) / HALF
                if (source[mid].seq <= revealed) low = mid.inc() else high = mid
            }
            low
        }

    /** Resolve each marker on demand. The unrevealed tail cannot contribute even its date. */
    public fun dayBreak(index: Int): StoryDate? {
        val item = getOrNull(index) ?: return null
        val date = item.at?.date ?: return null
        val previous = getOrNull(index.dec())?.at?.date
        return DayBreaks.before(previous, date, item.seq.toLong())?.date
    }

    override fun get(index: Int): Item {
        if (index !in indices) throw IndexOutOfBoundsException(index.toString())
        return source[index]
    }
}

public class RevealedWorld(
    @get:JvmSynthetic internal val raw: World,
    public val revealed: Int,
    @get:JvmSynthetic internal val pack: EpisodePack? = null,
) {
    init {
        require(revealed in START..raw.seq)
    }

    /** Only a preview of the first typed page can leave the revealed projection. */
    public data class DocumentPreview(
        public val template: String,
        public val pageCount: Int,
        public val firstLines: String,
    )

    public fun items(ctx: Ctx): ItemsPrefix {
        val source = if (ctx is OpContext.InThread) raw.threads[ctx.id]?.items else raw.timelines[ctx]
        return ItemsPrefix(source ?: persistentListOf(), revealed)
    }

    public val interaction: InteractionView?
        get() {
            if (revealed < raw.seq || pack == null) return null
            val index = raw.pending.interaction ?: raw.pending.optional.firstOrNull() ?: return null
            return raw.interactionView(pack, index)
        }

    public val offers: PersistentMap<PinId, PinOffer>
        get() = if (revealed == raw.seq) raw.pending.offers else persistentMapOf()

    public val ended: Boolean get() = revealed == raw.seq && raw.status == Status.ENDED

    internal val incoming by lazy { collectIncomingMessages() }

    private val time by lazy { clockView() }

    /** The first non-archive minute of this run, including a restored run. Never expose a future item. */
    public val firstStoryTime: StoryInstant? by lazy {
        if (time.clock == null) null else RevealedWorld(raw, START).nextTimed
    }

    /** The day stands in the head of the episode, also before any line has a time. */
    public val openingDate: StoryDate? get() = pack?.header?.date

    /** The first time written in the script, for an episode that begins with a question. Midnight stands for none. */
    public val openingMinute: StoryInstant? by lazy {
        pack
            ?.ops
            ?.asSequence()
            ?.mapNotNull { it.writtenAt() }
            ?.firstOrNull { it.clock.minuteOfDay != MIDNIGHT }
    }

    public val storyClock: StoryInstant? get() = time.clock
    public val storyDate: StoryDate? get() = time.clock?.date
    public val nextTimed: StoryInstant? get() = time.nextTimed
}

private fun Op.writtenAt(): StoryInstant? =
    when (this) {
        is Op.Say -> at
        is Op.Sys -> at
        is Op.Narrate -> at
        is Op.Scene -> at
        is Op.Lock -> at
        else -> null
    }

private const val MIDNIGHT = 0
