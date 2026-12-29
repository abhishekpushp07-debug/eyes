package studio.script.compiler.check

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.story.Sitting

/**
 * Words he hears in a sitting and does not find on its record. The record is kept in the room, and in every conversation where
 * the sitting begins, gives somebody the floor or puts a question. Only warnings: a word under the table can be the point.
 */
internal class RecordGaps(
    private val ground: SittingGround,
    private val sitting: Sitting,
) {
    private val ops = ground.pack.ops
    private val lines = sitting.from.pc until sitting.until.pc

    fun check(): List<Problem> = beside() + unnamed()

    /** The first line of every conversation that is left out. One floor there takes all of it in. */
    private fun beside(): List<Problem> {
        val anchors = sitting.floors.map { it.from } + sitting.moves.map { it.at } + sitting.from
        val kept = anchors.map { place(it.pc) }
        val heard = sitting.seats.filter { it.side != Sitting.Side.OURS }.map { it.who }
        val left = lines.filter { pc -> place(pc) !in kept && played(pc).any { it is Op.Say && it.from in heard } }
        return left.distinctBy(::place).map { pc ->
            val text = "This line is not on the record: \"${sitting.name}\" has nothing in this conversation"
            warning(pc, "$text. Let a floor or a move stand in it, or leave it if it is said under the table")
        }
    }

    /** `Name: "words"` is speech, at the start of a beat or after a whole sentence. A bare quotation at the start goes on. */
    private fun unnamed(): List<Problem> =
        lines.flatMap { pc -> played(pc).flatMap(::beats).flatMap(::loose).map { pc to it } }.map { (pc, words) ->
            warning(pc, "$words is not on the record. If somebody says it, give it its own Name: in front")
        }

    private fun loose(beat: String): List<String> =
        QUOTED
            .findAll(beat)
            .filterNot { spoken.containsMatchIn(beat.take(it.range.first)) }
            .map { it.value }
            .toList()

    private val spoken =
        ground.cast.contacts
            .flatMap { it.aliases + it.name }
            .plus(PLAYER)
            .joinToString(
                "|",
                prefix = "^\\s*$|(?:^|[.!?…।\"”]\\s)\\s*(?:",
                postfix = ")\\s*:\\s*$",
            ) { Regex.escape(it) }
            .toRegex()

    /** The line itself, and everything an answer to it brings about. */
    private fun played(pc: Int): List<Op> {
        val question = (ops[pc] as? Op.Ask)?.let { ground.pack.interactions[it.interaction] }
        return question?.options?.flatMap { it.outcome } ?: listOf(ops[pc])
    }

    private fun beats(op: Op): List<String> =
        when (op) {
            is Op.Narrate -> op.beats
            is Op.Scene -> op.beats
            else -> emptyList()
        }

    /** Every block of the script enters its place anew, so the last way in before a line is right on every road. */
    private fun place(pc: Int): OpContext =
        (pc downTo ops.indices.first).firstNotNullOfOrNull { (ops[it] as? Op.Enter)?.context } ?: OpContext.InScene

    private fun warning(
        pc: Int,
        text: String,
    ): Problem = Problem(ProblemCode.BIND_SITTING_INVALID, Severity.WARNING, text, ground.line(pc))

    private companion object {
        /** How the script calls the player. */
        const val PLAYER = "You"
        val QUOTED = Regex("\"[^\"]+\"?|“[^”]+”?")
    }
}
