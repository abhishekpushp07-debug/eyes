package studio.script.compiler.bind

import studio.script.compiler.bind.ForeseenBinding.Invalid
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.Resolution

/** The implied option is already resolved in pack order by the choice binding. */
internal data class AnsweredBy(val earlier: String, val labelStart: String, val later: String, val implied: Int)

/** A verified pack has linear option outcomes. Only top-level jumps can bypass a mandatory Ask. */
internal fun ForeseenBinding.lower(
    pack: EpisodePack,
    rules: List<AnsweredBy>,
    publication: String,
): ForeseenBinding.Result {
    val ops = pack.ops
    val asks = mutableMapOf<Int, Int>()
    val order = orderFor(ops, asks, pack.interactions.indices) ?: return Invalid("BIND_FORESEEN_MAP")
    val sites = mutableListOf<ForeseenBinding.Site>()
    val names = mutableMapOf<String, String>()
    val anchors = rules.flatMap { listOf(it.earlier, it.later) }.distinct()
    for (anchor in anchors) {
        if (anchor.isBlank()) return Invalid("BIND_ANCHOR_NOT_FOUND")
        val matches = pack.interactions.indices.filter { pack.interactions[it].prompt.startsWith(anchor) }
        if (matches.isEmpty()) return Invalid("BIND_ANCHOR_NOT_FOUND")
        val id = matches.singleOrNull() ?: return Invalid("BIND_ANCHOR_AMBIGUOUS")
        names[anchor] = id.toString()
        if (sites.any { it.interaction == id }) continue
        val pc = asks[id] ?: return Invalid("BIND_FORESEEN_ORDER")
        val choice = pack.interactions[id]
        if (choice.resolve != Resolution.COMMIT || choice.closesAt != null) return Invalid("BIND_FORESEEN_ORDER")
        val options = choice.options.mapIndexed { index, option ->
            ForeseenBinding.Option(index.toString(), option.label, option.result == ChoiceResult.WRONG)
        }
        sites.add(ForeseenBinding.Site(id.toString(), pc, id, options))
    }
    val requests = rules.map {
        ForeseenBinding.Request(
            names.getValue(it.earlier), it.labelStart, names.getValue(it.later), it.implied.toString(),
        )
    }
    return bind(pack.header.contentHash, order, sites, requests, publication)
}

private fun orderFor(ops: List<Op>, asks: MutableMap<Int, Int>, ids: IntRange): DeliveryOrder? {
    val edges = ops.mapIndexed { pc, op ->
        when (op) {
            is Op.Jump -> listOf(op.to)
            is Op.JumpUnless -> listOf(pc + 1, op.to)
            is Op.Lock -> if (op.endsEpisode) emptyList() else listOf(pc + 1)
            is Op.Ask -> {
                if (op.interaction !in ids) return null
                if (asks.put(op.interaction, pc) != null) return null
                listOf(pc + 1)
            }
            else -> listOf(pc + 1)
        }
    }
    // The cursor may jump to the exit just beyond the last instruction.
    return DeliveryOrder.build(0, edges + listOf(emptyList<Int>()))
}
