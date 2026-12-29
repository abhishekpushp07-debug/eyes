package studio.script.compiler.road

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import studio.kernel.FlagId
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution

/** Where an episode's roads part and meet. Every jump leads forward, so one pass in order sees them all. */
internal class EpisodeMap(
    val pack: EpisodePack,
) {
    val number: Int = pack.header.episode
    val end: Int = pack.ops.size
    private val meets = IntArray(end.inc()) { end }

    init {
        for (pc in pack.ops.indices.reversed()) meets[pc] = next(pc).reduce(::meeting)
    }

    /** The first operation after [pc] that every road through [pc] comes to. */
    fun meeting(pc: Int): Int = meets[pc]

    /** Where the road goes on; at a guard the last is where it goes when the guard does not hold. */
    fun next(pc: Int): List<Int> =
        when (val op = pack.ops[pc]) {
            is Op.Jump -> listOf(op.to.after(pc))
            is Op.JumpUnless -> listOf(pc.inc(), op.to.after(pc))
            is Op.Lock -> listOf(if (op.endsEpisode) end else pc.inc())
            else -> listOf(pc.inc())
        }

    /** The verifier reports a broken jump. Here it only must not lead back. */
    private fun Int.after(pc: Int): Int = coerceIn(pc.inc(), end)

    private fun meeting(
        one: Int,
        other: Int,
    ): Int {
        var a = one
        var b = other
        while (a != b) if (a < b) a = meets[a] else b = meets[b]
        return a
    }

    fun question(pc: Int): Question? {
        val index = (pack.ops[pc] as? Op.Ask)?.interaction ?: return null
        val deadline = pack.direction["choice.$pc"]?.get("deadline") as? JsonPrimitive
        return pack.interactions.getOrNull(index)?.let { Question(index, it, lapses = deadline?.intOrNull != null) }
    }
}

/** [lapses] when time may run out on it before anybody has answered. */
internal class Question(
    val index: Int,
    val def: InteractionDef,
    val lapses: Boolean,
) {
    private val proof = def.present == Presentation.PROOF && def.resolve != Resolution.COMMIT
    private val retry = def.resolve == Resolution.RETRY && !proof

    /** It can be set aside and answered later, or never. */
    val lingers: Boolean get() = proof || def.resolve == Resolution.OPTIONAL

    /** Every way to settle it that [flags] can tell apart: the misses that leave something behind, then what closes it. */
    fun answers(flags: Set<FlagId>): List<List<Int>> {
        val (open, closing) = def.options.indices.partition { leavesOpen(def.options[it].result) }
        val telling = open.filter { retry && def.options[it].flags.any(flags::contains) }
        val misses = telling.fold(listOf(emptyList<Int>())) { all, miss -> all + all.map { it + miss } }
        return misses.flatMap { first -> closing.map { first + it } }.distinctBy { effect(it) intersect flags }
    }

    private fun leavesOpen(result: ChoiceResult): Boolean =
        if (proof) result != ChoiceResult.RIGHT else retry && result == ChoiceResult.WRONG

    fun effect(taken: List<Int>): Set<FlagId> = taken.flatMapTo(mutableSetOf()) { def.options[it].flags }
}
