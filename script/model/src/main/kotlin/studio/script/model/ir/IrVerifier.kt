package studio.script.model.ir

import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.PinId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.model.Cast

/** The loader and the compiler use the same checks. Outcomes have a separate address space. */
public object IrVerifier {
    private const val LAST_COUNT = 1
    private const val FIRST = 0

    public fun verify(
        pack: EpisodePack,
        cast: Cast,
    ): List<Problem> {
        val pins = pack.pins.map { it.id }.toSet()
        val speakers = cast.contacts.map { it.id }.toSet()
        val options = pack.interactions.flatMap { it.options }
        val outcomes = options.flatMap { it.outcome }
        val ops = pack.ops
        return buildList {
            invariant("jump-target", validJumps(ops))
            invariant(
                "interaction-reference",
                unique(
                    ops.filterIsInstance<Op.Ask>().map {
                        it.interaction
                    },
                    pack.interactions.indices,
                ),
            )
            invariant("page-reference", unique(ops.filterIsInstance<Op.Page>().map { it.page }, pack.pages.indices))
            invariant("grant", validGrants(pack, pins) && pins.size == pack.pins.size)
            invariant("option-pin", options.all { pins.containsAll(it.pins) && it.targets.knownPins(pins) })
            invariant("outcome-op", outcomes.all(::allowed))
            invariant("ending-lock", ending(ops))
            invariant("say-sender", (ops + outcomes).filterIsInstance<Op.Say>().all { it.from in speakers })
            invariant("enter-first", entered(ops))
        }
    }

    private fun MutableList<Problem>.invariant(
        name: String,
        valid: Boolean,
    ) {
        if (!valid) add(Problem(ProblemCode.PACK_INVARIANT, Severity.ERROR, name))
    }

    private fun List<Target>.knownPins(pins: Set<PinId>): Boolean =
        all { target ->
            when (target) {
                is Target.Pin -> target.id in pins
                is Target.Against -> listOf(target.target).knownPins(pins)
                is Target.Sequence -> target.items.knownPins(pins)
                else -> true
            }
        }

    private fun allowed(op: Op) = op is Op.Say || op is Op.Sys || op is Op.Narrate || op is Op.Hold

    private fun unique(
        references: List<Int>,
        expected: IntRange,
    ) = references.sorted() == expected.toList()

    private fun ending(ops: List<Op>): Boolean =
        (ops.lastOrNull() as? Op.Lock)?.endsEpisode == true &&
            ops.dropLast(LAST_COUNT).none { it is Op.Lock && it.endsEpisode }

    private fun Op.destination(): Int? =
        when (this) {
            is Op.Jump -> to
            is Op.JumpUnless -> to
            else -> null
        }

    private fun validJumps(ops: List<Op>): Boolean {
        val targets = BooleanArray(ops.size)
        var afterBlock = FIRST
        for ((pc, op) in ops.withIndex()) {
            if (pc < afterBlock && (targets[pc] || op is Op.JumpUnless)) return false
            val target = op.destination() ?: continue
            if (target !in pc.inc()..ops.lastIndex) return false
            targets[target] = true
            if (op is Op.JumpUnless) afterBlock = target
        }
        return true
    }

    /** Only paths that have not yet entered a context need to be explored. */
    private fun entered(ops: List<Op>): Boolean {
        val waiting = BooleanArray(ops.size.inc())
        waiting[FIRST] = true
        for ((pc, op) in ops.withIndex()) {
            if (!waiting[pc]) continue
            when (op) {
                is Op.Enter -> {
                    continue
                }

                is Op.Jump -> {
                    waiting.mark(op.to)
                }

                is Op.JumpUnless -> {
                    waiting.mark(op.to)
                    waiting[pc.inc()] = true
                }

                is Op.Hold -> {
                    waiting[pc.inc()] = true
                }

                else -> {
                    return false
                }
            }
        }
        return true
    }

    private fun BooleanArray.mark(target: Int) {
        if (target in indices) this[target] = true
    }

    private fun validGrants(
        pack: EpisodePack,
        registered: Set<PinId>,
    ): Boolean {
        if (pack.ops.filterIsInstance<Op.Grant>().any { it.pin !in registered }) return false
        return uniqueGrants(pack)
    }

    /** The false edge of a guard still runs when a jump skips the rest of its true path. */
    private fun reachable(
        ops: List<Op>,
        start: Int,
    ): BooleanArray {
        val paths = BooleanArray(ops.size.inc())
        paths[start] = true
        for (pc in start..ops.lastIndex) {
            if (!paths[pc]) continue
            val op = ops[pc]
            if (op is Op.JumpUnless) paths.mark(op.to)
            paths.mark(if (op is Op.Jump) op.to else pc.inc())
        }
        return paths
    }

    private data class Guard(
        val pc: Int,
        val op: Op.JumpUnless,
    )

    private data class GrantSite(
        val pc: Int,
        val guard: Guard?,
    )

    private fun uniqueGrants(pack: EpisodePack): Boolean {
        val conditions = mutableMapOf<PinId, MutableList<GrantSite>>()
        val paths = reachable(pack.ops, FIRST)
        var active: Guard? = null
        for ((pc, op) in pack.ops.withIndex()) {
            if (!paths[pc]) continue
            active = active?.takeIf { it.op.to > pc }
            if (op is Op.JumpUnless) active = Guard(pc, op)
            if (op is Op.Grant) {
                val previous = conditions.getOrPut(op.pin) { mutableListOf() }
                val current = GrantSite(pc, active)
                if (previous.any { canRepeat(pack, it, current) }) return false
                previous.add(current)
            }
        }
        return true
    }

    private fun canRepeat(
        pack: EpisodePack,
        previous: GrantSite,
        current: GrantSite,
    ): Boolean {
        val paths = reachable(pack.ops, previous.pc)
        if (!paths[current.pc]) return false
        val first = previous.guard ?: return true
        val last = current.guard ?: return true
        val changed = pack.possibleChanges(first.pc.inc() until last.pc, previous.pc, paths)
        return compatible(first.op.expr, last.op.expr, changed)
    }

    private fun EpisodePack.possibleChanges(
        between: IntRange,
        previous: Int,
        paths: BooleanArray,
    ): Set<FlagId> {
        val changed = mutableSetOf<FlagId>()
        for (pc in between) {
            val ask = ops[pc] as? Op.Ask ?: continue
            if (pc > previous && !paths[pc]) continue
            val question = interactions.getOrNull(ask.interaction) ?: continue
            question.options.flatMapTo(changed) { it.flags }
        }
        return changed
    }

    /** A choice can set a previously absent flag. It cannot clear a flag that was present. */
    private fun compatible(
        left: FlagExpr,
        right: FlagExpr,
        changed: Set<FlagId>,
    ): Boolean =
        left.terms.none { term ->
            val fixed = !term.negated || term.flag !in changed
            fixed && right.terms.any { it.flag == term.flag && it.negated != term.negated }
        }
}
