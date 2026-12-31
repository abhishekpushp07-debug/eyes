package studio.script.compiler.check

import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.report.BranchMap
import studio.script.compiler.report.RoadStates
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution

/** The [roads] to a question on which nothing answers it yet, each as short as it can be said. An empty one is every road. */
internal class Unanswered(
    val roads: List<String>,
    /** How many flags the question hangs on, if they were too many to follow. Then such a road may not be there at all. */
    val tooMany: Int?,
)

/**
 * The roads to a question on which nothing answers it yet. Each thing that answers becomes a mark beside the flags of the
 * story: the line that brings it sets the mark, so [RoadStates] can tell the roads that have passed it from the others.
 */
internal class RoadsWithout(
    private val episodes: List<LoweredEpisode>,
    private val player: ContactId,
) {
    private val related = mutableMapOf<FlagExpr, List<FlagId>>()

    /**
     * Null when the question is fair. What [RoadStates] does not follow counts as possible, so with too many flags it still
     * proves most questions fair, and only what is left over is not known.
     */
    fun find(
        question: Spot,
        ways: List<List<Thing>>,
    ): Unanswered? {
        if (ways.any { way -> way.all { has(it, question) } }) return null
        val things = ways.flatten().distinct()
        val spots = things.flatMap { it.from }.filter { it.before(question) } + question
        val conditions = spots.flatMap { episodes[it.episode].around(it.pc) }.distinct()
        val asked = conditions.flatMap { it.flags }.distinct()
        // The empty one brings the conditions around the ends of the episodes.
        val flags = (asked + (conditions + FlagExpr(emptyList())).flatMap(::related)).distinct()
        if (things.size > BITS) return Unanswered(listOf(""), flags.size + things.size)
        val followed = flags.take(minOf(MOST.dec(), BITS - things.size))
        val tooMany = flags.size.takeIf { it > followed.size }
        val sides = sides(asked.take(NAMED))
        val lacks = sides.map { side -> ways.oneOfEach().map { side + it.map { thing -> thing.mark(things, true) } } }
        val has = sides.map { side -> ways.map { way -> side + way.map { it.mark(things, false) } } }
        val probes = (lacks + has).flatten()
        val open = Walk(question, things, followed).open(probes)
        val answer = probes.zip(open).toMap()
        val without = sides.indices.map { at -> lacks[at].any(answer::getValue) }
        val with = sides.indices.map { at -> has[at].any(answer::getValue) }
        return shortest(sides, without, with).takeIf { it.isNotEmpty() }?.let { Unanswered(it, tooMany) }
    }

    /** Whether this is so on every road, without a look at the flags. */
    fun has(
        thing: Thing,
        question: Spot,
    ): Boolean = !thing.absent && thing.from.any { it.surely(question) }

    private fun related(condition: FlagExpr): List<FlagId> =
        related.getOrPut(condition) { BranchMap.related(condition, episodes, player, Int.MAX_VALUE) }

    /** A line outside every condition is passed on every road. */
    private fun Spot.surely(question: Spot) =
        option == null && before(question) && episodes[episode].around(pc).isEmpty()

    private fun Spot.before(question: Spot) =
        episode < question.episode || (episode == question.episode && pc < episodes[episode].closes(question.pc))

    /** Every mix of the flags that stand in a condition around the question or around something that answers it. */
    private fun sides(flags: List<FlagId>): List<List<FlagExpr.Term>> =
        flags.fold(listOf(emptyList())) { all, flag ->
            all.flatMap { side -> listOf(false, true).map { side + FlagExpr.Term(flag, it) } }
        }

    private fun List<List<Thing>>.oneOfEach(): List<List<Thing>> =
        fold(listOf(emptyList())) { all, way ->
            all.flatMap { some -> way.map { (some + it).distinct() } }.distinctBy { it.toSet() }
        }

    private fun Thing.mark(
        things: List<Thing>,
        missing: Boolean,
    ) = FlagExpr.Term(mark(things.indexOf(this)), missing != absent)

    /** Takes away every word of a road that makes no difference, then the roads that another one already says. */
    private fun shortest(
        sides: List<List<FlagExpr.Term>>,
        without: List<Boolean>,
        with: List<Boolean>,
    ): List<String> {
        val left = sides.indices.filterTo(mutableListOf()) { without[it] }
        val roads = mutableListOf<List<FlagExpr.Term>>()
        while (left.isNotEmpty()) {
            var road = sides[left.first()]
            for (term in road) {
                val wider = road - term
                if (sides.indices.none { with[it] && sides[it].containsAll(wider) }) road = wider
            }
            roads.add(road)
            left.removeAll { sides[it].containsAll(road) }
        }
        return roads.map { if (it.isEmpty()) "" else "IF " + FlagExpr(it) }
    }

    /** The season up to the question, asked which of a few conditions can hold there. */
    private inner class Walk(
        private val question: Spot,
        private val things: List<Thing>,
        flags: List<FlagId>,
    ) {
        private val states = RoadStates(flags + things.indices.map(::mark) + reached, player)

        fun open(probes: List<List<FlagExpr.Term>>): List<Boolean> {
            for (index in episodes.indices.take(question.episode)) play(index, episodes[index].pack.ops, emptyList())
            val end = episodes[question.episode].closes(question.pc)
            val open = mutableMapOf<Int, Boolean>()
            val asks = probes.map { FlagExpr(it + FlagExpr.Term(reached, false)) }
            play(question.episode, episodes[question.episode].pack.ops.take(end), asks) { pc, holds ->
                if (pc >= end) open[pc - end] = holds
            }
            return probes.indices.map(open::getValue)
        }

        private fun play(
            episode: Int,
            ops: List<Op>,
            probes: List<FlagExpr>,
            seen: (Int, Boolean) -> Unit = { _, _ -> },
        ) {
            val marks = things.flatMapIndexed { at, thing -> thing.from.map { it to mark(at) } } + (question to reached)
            val here =
                marks.filter { it.first.episode == episode }.groupBy({ it.first.pc }, {
                    it.first.option to
                        it.second
                })
            val interactions = episodes[episode].pack.interactions.toMutableList()
            val far = ops.size + probes.size.inc()
            val marked =
                ops.mapIndexed { pc, op ->
                    val set = here[pc].orEmpty()
                    val whole = set.filter { it.first == null }.map { it.second }
                    when {
                        whole.isNotEmpty() -> Op.Ask(interactions.size).also { interactions.add(setting(whole)) }
                        set.isNotEmpty() -> op.also { interactions.mark((op as Op.Ask).interaction, set) }
                        op is Op.JumpUnless && op.to > ops.size -> op.copy(to = far)
                        else -> op
                    }
                }
            val asks = probes.mapIndexed { at, probe -> Op.JumpUnless(probe, ops.size + at.inc()) }
            states.play(
                marked + asks,
                interactions,
                episodes[episode].pack.direction,
            ) { pc, reach -> seen(pc, reach.holds) }
        }

        private fun MutableList<InteractionDef>.mark(
            index: Int,
            set: List<Pair<Int?, FlagId>>,
        ) {
            val def = this[index]
            val options =
                def.options.mapIndexed { at, option ->
                    val marks = set.filter { it.first == at }.map { it.second }
                    OptionDef(option.label, result = option.result, flags = option.flags + marks)
                }
            this[index] = InteractionDef(def.present, def.tool, def.resolve, "", null, options, def.closesAt)
        }

        private fun setting(marks: List<FlagId>) =
            InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "", null, listOf(OptionDef("", flags = marks)))
    }

    private companion object {
        /** So many flags in one question are too many to tell every mix apart. */
        const val MOST = 14

        /** A state is a number: a bit for each flag and each thing, beside the one that the question itself sets. */
        const val BITS = 30
        const val NAMED = 6
        val reached = FlagId("@")

        fun mark(index: Int) = FlagId("@$index")
    }
}

private fun LoweredEpisode.around(pc: Int): List<FlagExpr> =
    pack.ops.mapIndexedNotNull { at, op -> (op as? Op.JumpUnless)?.takeIf { pc in at..<it.to }?.expr }

/** A question that may wait can still be answered by what comes before it closes. */
private fun LoweredEpisode.closes(pc: Int): Int {
    val def = pack.interactions[(pack.ops[pc] as Op.Ask).interaction]
    return if (def.resolve == Resolution.OPTIONAL) def.closesAt ?: pack.ops.size else pc.inc()
}
