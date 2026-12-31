package studio.engine.vm

import studio.engine.phone.appendAway
import studio.engine.world.AttemptState
import studio.engine.world.Ctx
import studio.engine.world.Cursor
import studio.engine.world.Item
import studio.engine.world.World
import studio.engine.world.advance
import studio.engine.world.append
import studio.kernel.PinId
import studio.kernel.StoryInstant
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op

/** One call owns this accumulator. Its inputs and published results are immutable. */
internal class Execution(
    val pack: EpisodePack,
    val start: World,
    mode: Mode = Mode.LIVE,
    /** Only a finished episode writes here directly. Live rows are folded from the emits of accepted steps. */
    val story: StoryRows.Builder? = null,
) {
    enum class Mode { LIVE, REPLAY_PREFIX, HISTORY }

    val publish: Boolean = mode == Mode.LIVE
    val groupDeliveries: Boolean = mode == Mode.HISTORY

    // Private replays keep one cast for the entire journal. Live steps are short and need no index.
    private val speakers = if (publish) null else start.cast.contacts.mapTo(HashSet()) { it.id }

    /** What it is given comes from a journal, not from a hand. */
    var recorded = true

    var world = start
    val emits = mutableListOf<Emit>()
    val visited = mutableListOf<Int>()
    var block: Block? = null
    var origin: Int? = null
    var resumeContext: Ctx? = null
    var exhaustedProof: Int? = null
    var deliveredAfterSend: Int = NO_DELIVERIES

    fun knownSpeaker(op: Op.Say): Boolean = speakers?.contains(op.from) ?: world.cast.contacts.any { it.id == op.from }

    fun item(
        value: Item,
        mediaOrigin: MediaOrigin? = null,
        next: Cursor = world.cursor,
        answer: Input.Choose? = world.cursor.frame?.let { Input.Choose(it.interaction, it.option) },
    ) {
        world = if (away == null) world.append(value, next) else world.appendAway(value, next)
        story?.row(value, origin, answer)
        if (publish) emits.add(Emit.ItemAdded(world.context, value, origin, mediaOrigin, answer))
    }

    /** Dispatched lines consume their instruction. A generated proof reply keeps the waiting cursor. */
    fun bubble(
        op: Op.Say,
        consume: Boolean = false,
    ) {
        // A replayed send comes here without passing the dispatch.
        if (consume && world.cursor.frame == null) {
            origin = world.cursor.pc
            story?.play(world.cursor.pc)
        }
        val message = composed(op).message(world.nextSeq, minute)
        val next = if (consume) world.cursor.advance(pack) else world.cursor
        item(message, if (publish) mediaOrigin(op) else null, next)
    }

    /** A reply outcome has its own cursor. Its parent operation cannot name the reply's artwork. */
    private fun mediaOrigin(op: Op.Say): MediaOrigin? {
        val cursor = world.cursor
        if (op.body !is Body.Media || cursor.frame != null || pack.header.contentHash.isBlank()) return null
        if (pack.ops.getOrNull(cursor.pc) !== op) return null
        return MediaOrigin(world.episode, cursor.pc, pack.header.contentHash)
    }

    fun attempt(
        index: Int,
        option: Int?,
        pin: PinId? = null,
    ) {
        val pending = world.pending
        val previous = pending.attempt(index)
        val next =
            previous.copy(
                tries = previous.tries.inc(),
                tried = if (option == null) previous.tried else previous.tried.adding(option),
                pins = if (pin == null) previous.pins else previous.pins.adding(pin),
                fell = option,
            )
        world = world.copy(pending = pending.update(index, next))
    }

    fun close(
        interaction: Int,
        reason: CloseReason,
        option: Int? = null,
    ) {
        val pending = world.pending
        val state =
            when (reason) {
                CloseReason.CHOSEN -> AttemptState.RESOLVED
                CloseReason.EXHAUSTED -> AttemptState.EXHAUSTED
                CloseReason.EXPIRED -> AttemptState.EXPIRED
                CloseReason.TIMED_OUT -> AttemptState.TIMED_OUT
            }
        val record = pending.attempt(interaction).copy(state = state, settled = option)
        val next =
            pending.update(interaction, record).copy(
                interaction = pending.interaction?.takeUnless { it == interaction },
                optional = pending.optional.removing(interaction),
            )
        world = world.copy(pending = next)
        if (publish) emits.add(Emit.Closed(interaction, reason))
    }
}

internal fun Op.Say.message(
    seq: Int,
    clock: StoryInstant?,
): Item.Bubble = Item.Bubble(seq, at ?: clock, from, body, meta)

internal const val NO_DELIVERIES = 0
