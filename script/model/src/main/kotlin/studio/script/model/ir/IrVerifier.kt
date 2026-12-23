package studio.script.model.ir

import studio.kernel.FlagExpr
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
            invariant("grant", validGrants(ops, pins) && pins.size == pack.pins.size)
            invariant("option-pin", options.all { pins.containsAll(it.pins) })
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

    private fun allowed(op: Op) = op is Op.Say || op is Op.Sys || op is Op.Narrate || op is Op.Hold

    private fun unique(
        references: List<Int>,
        expected: IntRange,
    ) = references.sorted() == expected.toList()

    private fun ending(ops: List<Op>): Boolean =
        (ops.lastOrNull() as? Op.Lock)?.endsEpisode == true &&
            ops.dropLast(LAST_COUNT).none { it is Op.Lock && it.endsEpisode }

    private fun validJumps(ops: List<Op>): Boolean {
        val regions = mutableListOf<IntRange>()
        for ((pc, op) in ops.withIndex()) {
            val target =
                when (op) {
                    is Op.Jump -> op.to
                    is Op.JumpUnless -> op.to
                    else -> continue
                }
            if (target !in pc.inc()..ops.lastIndex || regions.any { target in it }) return false
            if (op is Op.JumpUnless) {
                if (regions.any { pc in it }) return false
                regions.add(pc.inc() until target)
            }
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
        ops: List<Op>,
        registered: Set<PinId>,
    ): Boolean {
        if (ops.filterIsInstance<Op.Grant>().any { it.pin !in registered }) return false
        return uniqueGrants(ops)
    }

    private fun uniqueGrants(ops: List<Op>): Boolean {
        val conditions = mutableMapOf<PinId, MutableList<FlagExpr?>>()
        var active: Op.JumpUnless? = null
        var skipUntil = FIRST
        for ((pc, op) in ops.withIndex()) {
            if (pc < skipUntil) continue
            active = active?.takeIf { it.to > pc }
            when (op) {
                is Op.JumpUnless -> {
                    active = op
                }

                is Op.Jump -> {
                    skipUntil = op.to
                }

                is Op.Grant -> {
                    val previous = conditions.getOrPut(op.pin) { mutableListOf() }
                    val condition = active?.expr
                    if (seen(previous, condition)) return false
                    previous.add(condition)
                }

                else -> {
                    continue
                }
            }
        }
        return true
    }

    private fun seen(
        previous: List<FlagExpr?>,
        condition: FlagExpr?,
    ) = previous.any { compatible(it, condition) }

    private fun compatible(
        left: FlagExpr?,
        right: FlagExpr?,
    ): Boolean =
        left == null || right == null ||
            left.terms.none { term ->
                right.terms.any { it.flag == term.flag && it.negated != term.negated }
            }
}
