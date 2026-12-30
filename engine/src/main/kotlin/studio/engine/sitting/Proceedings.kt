package studio.engine.sitting

import studio.engine.director.silent
import studio.engine.query.releasingBeats
import studio.engine.session.SessionState
import studio.engine.vm.Input
import studio.engine.world.Answered
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.engine.world.Status
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.story.Sitting

/** A row on the screen and its place in the script. A line of an outcome has the place of its question. */
internal class Row(
    val context: Ctx,
    val item: Item,
    val pc: Int?,
    val answer: Input.Choose? = null,
)

/** The revealed rows of one sitting. It is [over] with its last row, and [left] as soon as the story has gone on. */
internal class Proceedings(
    val rows: List<Row>,
    private val coming: Coming,
    val over: Boolean,
    val left: Boolean,
) {
    /** The place right after everything an answer brought about, or null while some of it has still to be seen. */
    fun after(
        ask: Int,
        answer: Answered,
    ): Int? {
        if (coming.belongsTo(ask, answer.option)) return null
        val last = rows.lastOrNull { it.answer == Input.Choose(ask, answer.option) }
        return last?.item?.seq?.inc() ?: answer.seq
    }
}

/**
 * What the machine has written and nobody has seen. The index of rows is cut at the screen, so a row is known here by the
 * very object it was made from. Nothing of it leaves this class but whether something is still to come.
 */
internal class Coming(
    private val pack: EpisodePack,
    private val items: List<Item>,
) {
    fun within(stretch: IntRange): Boolean = items.any { writer(it, stretch) != null }

    fun belongsTo(
        ask: Int,
        option: Int,
    ): Boolean = items.any { pack.wrote(ask, option, it) }

    fun writer(
        item: Item,
        among: IntRange = pack.ops.indices,
    ): Int? {
        val asked = answer(item)?.interaction
        return among.firstOrNull { pc ->
            val op = pack.ops[pc]
            op.wrote(item) || (op is Op.Ask && op.interaction == asked)
        }
    }

    /** The answer that brought it about, if one did. */
    fun answer(item: Item): Input.Choose? =
        pack.interactions.indices.firstNotNullOfOrNull { ask ->
            val options = pack.interactions[ask].options.indices
            options.firstOrNull { pack.wrote(ask, it, item) }?.let { Input.Choose(ask, it) }
        }

    private fun EpisodePack.wrote(
        ask: Int,
        option: Int,
        item: Item,
    ): Boolean = interactions[ask].options[option].outcome.any { it.wrote(item) }

    private fun Op.wrote(item: Item): Boolean =
        when (this) {
            is Op.Say -> item is Item.Bubble && item.body === body
            is Op.Sys -> item is Item.Pill && item.event === event
            is Op.Narrate -> item is Item.Narration && item.beats.first() === beats.firstOrNull()
            is Op.Scene -> item is Item.Narration && item.beats.first() === beats.firstOrNull()
            else -> false
        }
}

/** Null until the first row of the sitting has been seen. Nothing here tells how far the machine is ahead. */
internal fun SessionState.proceedings(
    sitting: Sitting,
    asks: Map<Int, Int> = view.pack?.asks().orEmpty(),
): Proceedings? = proceedings(sitting.from.pc until sitting.until.pc, asks)

/** The same for any stretch of the script. */
internal fun SessionState.proceedings(
    stretch: IntRange,
    asks: Map<Int, Int>,
): Proceedings? {
    val world = view.raw
    val (seen, ahead) = rows(asks).partition { it.item.seq <= view.revealed }
    val coming = Coming(view.pack ?: return null, ahead.map { it.item })
    val rows =
        (seen + listOfNotNull(falling(ahead.firstOrNull(), coming))).dropWhile {
            it.pc == null ||
                it.pc !in stretch
        }
    if (rows.isEmpty()) return null
    val inside = rows.takeWhile { it.pc == null || it.pc <= stretch.last }
    val passed = world.cursor.pc > stretch.last || world.status == Status.ENDED
    return Proceedings(inside, coming, passed && !coming.within(stretch), inside.size < rows.size)
}

/** Where each question is asked for the first time. */
internal fun EpisodePack.asks(): Map<Int, Int> =
    ops.indices
        .reversed()
        .mapNotNull { pc -> (ops[pc] as? Op.Ask)?.let { it.interaction to pc } }
        .toMap()

/** A silent fact has a number of its own but is never on the screen, so it neither opens nor closes anything here. */
private fun SessionState.rows(asks: Map<Int, Int>): List<Row> {
    val chats = view.raw.threads.map { (id, state) -> OpContext.InThread(id) to state.items }
    return (chats + view.raw.timelines.toList())
        .flatMap { (context, items) ->
            items.filter { it.seq >= FIRST_LIVE && !it.silent }.map { item ->
                val answer = view.answerOf(item.seq)
                Row(context, item, view.pcOf(item.seq) ?: answer?.let { asks[it.interaction] }, answer)
            }
        }.sortedBy { it.item.seq }
}

/** The next row, as soon as the first of its beats are on the screen. */
private fun SessionState.falling(
    next: Row?,
    coming: Coming,
): Row? {
    val beats = if (next?.item is Item.Narration) beatsOnScreen(next.context) else emptyList()
    if (next == null || beats.isEmpty()) return null
    val falling = Item.Narration(next.item.seq, next.item.at, beats)
    return Row(next.context, falling, coming.writer(next.item), coming.answer(next.item))
}

/** The beats of one narration come one by one. The row is revealed with the last, the record takes each as it falls. */
internal fun SessionState.beatsOnScreen(context: Ctx): List<String> =
    when (context) {
        is OpContext.InThread -> releasingBeats(context)
        OpContext.InScene -> director.scene?.partialBeats
        is OpContext.InApp -> null
    }.orEmpty()

private const val FIRST_LIVE = 1
