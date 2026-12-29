package studio.engine.sitting

import studio.engine.director.silent
import studio.engine.query.releasingBeats
import studio.engine.session.SessionState
import studio.engine.world.Answered
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.engine.world.Status
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.story.Sitting
import java.util.IdentityHashMap

/** The instruction a row belongs to. A row of an outcome belongs to its question, and names the option that brought it. */
internal data class Origin(
    val pc: Int,
    val ask: Int? = null,
    val option: Int? = null,
)

/**
 * A row carries no instruction. It is known by the very object it was made from, as in the media index,
 * so equal lines of two branches are never taken for each other. One of these serves a whole pack.
 */
internal class Origins(
    pack: EpisodePack,
) {
    private val places = IdentityHashMap<Any, Origin>()

    /** Where each question is asked for the first time. */
    val asks: Map<Int, Int> =
        pack.ops.indices
            .reversed()
            .mapNotNull { pc -> (pack.ops[pc] as? Op.Ask)?.let { it.interaction to pc } }
            .toMap()

    init {
        pack.ops.forEachIndexed { pc, op -> op.source()?.let { places[it] = Origin(pc) } }
        for ((question, pc) in asks) {
            val options = pack.interactions.getOrNull(question)?.options ?: continue
            for ((index, option) in options.withIndex()) {
                val origin = Origin(pc, question, index)
                option.outcome.mapNotNull(Op::source).associateWithTo(places) { origin }
            }
        }
    }

    fun of(item: Item): Origin? = item.source()?.let(places::get)
}

private fun Op.source(): Any? =
    when (this) {
        is Op.Say -> body
        is Op.Sys -> event
        is Op.Narrate -> beats.firstOrNull()
        is Op.Scene -> beats.firstOrNull()
        else -> null
    }

private fun Item.source(): Any? =
    when (this) {
        is Item.Bubble -> body
        is Item.Pill -> event
        is Item.Narration -> beats.firstOrNull()
        else -> null
    }

/** [seen] is true for a row whose first beats are already on the screen, although the row itself is not complete. */
internal class Row(
    val context: Ctx,
    val item: Item,
    val origin: Origin?,
    val seen: Boolean,
)

/** The revealed rows of one sitting. It is [over] with its last row, and [left] as soon as the story has gone on. */
internal class Proceedings(
    val rows: List<Row>,
    private val coming: Set<Origin>,
    val over: Boolean,
    val left: Boolean,
) {
    /** The place right after everything an answer brought about, or null while some of it has still to be seen. */
    fun after(
        ask: Int,
        answer: Answered,
    ): Int? {
        fun Origin?.caused() = this != null && this.ask == ask && option == answer.option
        if (coming.any { it.caused() }) return null
        return rows
            .lastOrNull { it.origin.caused() }
            ?.item
            ?.seq
            ?.inc() ?: answer.seq
    }
}

/** Null until the first row of the sitting has been seen. Nothing here tells how far the machine is ahead. */
internal fun SessionState.proceedings(
    sitting: Sitting,
    origins: Origins,
): Proceedings? {
    val rest = rows(origins).dropWhile { it.origin == null || it.origin.pc !in sitting.from.pc until sitting.until.pc }
    if (rest.firstOrNull()?.seen != true) return null
    val inside = rest.takeWhile { it.origin == null || it.origin.pc < sitting.until.pc }
    val world = view.raw
    val coming = inside.filter { it.item.seq > view.revealed }.mapNotNullTo(mutableSetOf()) { it.origin }
    val passed = inside.size < rest.size || world.cursor.pc >= sitting.until.pc || world.status == Status.ENDED
    val over = passed && coming.isEmpty()
    // The rest of an outcome in which he still has a line to send.
    world.cursor.frame?.let { coming.add(Origin(world.cursor.pc, it.interaction, it.option)) }
    return Proceedings(inside.filter { it.seen }, coming, over, rest.getOrNull(inside.size)?.seen == true)
}

/** A silent fact has a number of its own but is never on the screen, so it neither opens nor closes anything here. */
private fun SessionState.rows(origins: Origins): List<Row> {
    val chats = view.raw.threads.map { (id, state) -> OpContext.InThread(id) to state.items }
    return (chats + view.raw.timelines.toList())
        .flatMap { (context, items) ->
            items.filter { it.seq >= FIRST_LIVE && !it.silent }.map { row(context, it, origins) }
        }.sortedBy { it.item.seq }
}

private fun SessionState.row(
    context: Ctx,
    item: Item,
    origins: Origins,
): Row {
    val origin = origins.of(item)
    val next = item is Item.Narration && item.seq == view.revealed.inc()
    val beats = if (next) beatsOnScreen(context) else emptyList()
    if (beats.isEmpty()) return Row(context, item, origin, item.seq <= view.revealed)
    return Row(context, Item.Narration(item.seq, item.at, beats), origin, seen = true)
}

/** The beats of one narration come one by one. The row is revealed with the last, the record takes each as it falls. */
internal fun SessionState.beatsOnScreen(context: Ctx): List<String> =
    when (context) {
        is OpContext.InThread -> releasingBeats(context)
        OpContext.InScene -> director.scene?.partialBeats
        is OpContext.InApp -> null
    }.orEmpty()

private const val FIRST_LIVE = 1
