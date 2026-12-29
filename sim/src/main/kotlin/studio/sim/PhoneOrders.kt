package studio.sim

import studio.engine.vm.Input
import studio.engine.world.World
import studio.kernel.FlagId
import studio.kernel.PhoneId
import studio.kernel.Rng
import studio.script.model.ir.Anchor
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.script.model.ir.Target
import studio.script.model.ir.parts
import studio.script.model.pack.TitlePack
import studio.script.model.story.PhoneTurns
import studio.script.model.story.PhonesTable
import studio.script.model.story.StoryEvents

/**
 * On several phones an episode is a row of pieces, one for each time a phone is taken up. Two pieces that need nothing
 * of each other may be read in either order, and the player has to know the same at the end.
 */
internal class PhoneOrders(
    private val title: TitlePack,
    private val pack: EpisodePack,
    private val start: World,
    private val seed: Rng,
) {
    private val turns = checkNotNull(PhoneTurns.TABLE.of(pack)) { "An episode on one phone has one order" }
    private val ops = pack.ops
    private val phones = PhonesTable.TABLE.of(title)

    /** A road and an open question belong to one piece, whatever phones they go over. */
    private val spans =
        ops.mapIndexedNotNull { pc, op ->
            when (op) {
                is Op.JumpUnless -> pc..op.to
                is Op.Ask -> pack.interactions[op.interaction].closesAt?.let { pc..it }
                else -> null
            }
        }
    private val starts = listOf(FIRST) + ops.indices.filter(::changesPhone)
    private val ends = starts.drop(ONE) + ops.lastIndex
    private val links = starts.zip(ends, ::links)

    /** Every order that keeps a piece behind what it needs, and the pieces of one phone in their time. */
    val permitted: Sequence<List<Int>> = orders(emptyList())

    /** What the player knows at the end, with the same replies in every order. */
    fun facts(order: List<Int>): Set<FlagId> = play(order).world.flags

    fun agree(orders: Sequence<List<Int>> = permitted): Boolean {
        val known = orders.take(MOST_ORDERS).map(::play).mapTo(mutableSetOf()) { it.stop to it.world.flags }
        return known.singleOrNull()?.first == Stop.ENDED
    }

    private fun play(order: List<Int>): RunTrace<World, Input> =
        VmRun(arranged(order), title.manifest.vocab).play(start, SameReplies(seed), seed)

    private fun changesPhone(pc: Int): Boolean =
        ops[pc] == Op.Enter(OpContext.InScene) && handOver(pc.inc()) != null &&
            spans.none { pc > it.first && pc < it.last }

    private fun handOver(pc: Int): SysEvent? =
        (ops.getOrNull(pc) as? Op.Sys)?.event?.takeIf { it.kind == StoryEvents.HANDOVER }

    private fun orders(done: List<Int>): Sequence<List<Int>> =
        sequence {
            val left = starts.indices - done.toSet()
            if (left.isEmpty()) yield(done)
            for (piece in left) {
                if (left.none { it < piece && links[it].binds(links[piece]) }) yieldAll(orders(done + piece))
            }
        }

    /** The same pieces in [order]. The first one gets the hand-over that it never needed. */
    fun arranged(order: List<Int>): EpisodePack {
        val places = IntArray(ops.size)
        val rows = mutableListOf<Op>()
        for (piece in order) {
            if (piece == FIRST) rows += beginning()
            for (pc in starts[piece] until ends[piece]) {
                places[pc] = rows.size
                rows += ops[pc]
            }
        }
        rows += ops.last()

        // The row it leads to may open another piece, the one before it is always in its own.
        fun moved(end: Int) = places[end.dec()].inc()
        rows.replaceAll { if (it is Op.JumpUnless) it.copy(to = moved(it.to)) else it }
        val questions =
            pack.interactions.map {
                InteractionDef(
                    it.present,
                    it.tool,
                    it.resolve,
                    it.prompt,
                    it.anchor,
                    it.options,
                    it.closesAt?.let(::moved),
                )
            }
        val tables = pack.tables + (PhoneTurns.TABLE.name to PhoneTurns.TABLE.encode(moved(places)))
        return with(pack) {
            EpisodePack(header, rows, questions, pages, pins, this.places, assets, direction, infoPages, tables)
        }
    }

    private fun beginning(): List<Op> {
        val hand = mapOf("phone" to turns.phone.value, "holder" to turns.holder.value)
        return listOf(Op.Enter(OpContext.InScene), Op.Sys(SysEvent(StoryEvents.HANDOVER, hand)))
    }

    private fun moved(places: IntArray): PhoneTurns =
        turns.copy(
            away = turns.away.map { it.copy(from = places[it.from], to = places[it.to]) },
            copies =
                turns.copies.map {
                    val (first, again) = listOf(places[it.first], places[it.again]).sorted()
                    PhoneTurns.Copy(first, again)
                },
        )

    private fun links(
        from: Int,
        to: Int,
    ): Links {
        val gives = mutableSetOf<Any>()
        val needs = mutableSetOf<Any>()
        if (from == FIRST) gives.add(turns.phone)
        for (pc in from until to) {
            when (val op = ops[pc]) {
                is Op.Grant -> gives.add(op.pin)
                is Op.JumpUnless -> needs.addAll(op.expr.flags)
                is Op.Ask -> pack.interactions[op.interaction].link(gives, needs)
                is Op.Sys -> handOver(pc)?.let { gives.add(PhoneId(it.fields.getValue("phone"))) }
                else -> Unit
            }
        }
        return Links(gives, needs + gives.filterIsInstance<PhoneId>())
    }

    private fun InteractionDef.link(
        gives: MutableSet<Any>,
        needs: MutableSet<Any>,
    ) {
        options.forEach { option ->
            // One way to the option is enough: a message on two phones is found on the one in the hand.
            val ways = option.pins.map(::setOf) + option.targets.map { it.needs().toSet() }
            if (ways.none(gives::containsAll)) needs.addAll(ways.flatten())
            gives.addAll(option.flags)
        }
        val on =
            when (val place = anchor) {
                is Anchor.ByText -> place.thread
                is Anchor.LastFromContact -> place.thread
                null -> return
            }
        phones?.deviceOf(on)?.let { needs.add(it.id) }
    }

    private fun Target.needs(): List<Any> =
        when (this) {
            is Target.Pin -> listOf(id)
            is Target.Message -> listOfNotNull(phones?.deviceOf(thread)?.id)
            else -> parts().flatMap { it.needs() }
        }

    private class Links(
        val gives: Set<Any>,
        val needs: Set<Any>,
    ) {
        fun binds(other: Links): Boolean = gives.any(other.needs::contains) || other.gives.any(needs::contains)
    }

    private companion object {
        const val FIRST = 0
        const val ONE = 1
        const val MOST_ORDERS = 500
    }
}

/** The same question gets the same reply, whenever it is asked. */
private class SameReplies(
    private val seed: Rng,
) : Policy<Input> {
    override fun choose(
        moves: List<Move<Input>>,
        history: List<Input>,
        rng: Rng,
    ): Move<Input> =
        moves
            .filter { it.input !in history && (it.right != false || it.kind == MoveKind.CHOOSE) }
            .ifEmpty { moves }
            .minBy { seed.fork("${it.key} ${it.kind}").state }
}
