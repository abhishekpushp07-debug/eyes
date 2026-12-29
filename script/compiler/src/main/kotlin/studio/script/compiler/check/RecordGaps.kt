package studio.script.compiler.check

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.model.ir.Op
import studio.script.model.story.RoomSpeech
import studio.script.model.story.RoomSpeeches
import studio.script.model.story.Sitting
import studio.script.model.story.place
import studio.script.model.story.places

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
    private val speeches = RoomSpeeches(ground.cast)
    private val spoken = lines.flatMap { pc -> stretches(pc).map { pc to hear(it) } }

    fun check(): List<Problem> = beside() + unnamed() + unseated()

    /** The first line of every conversation that is left out. One floor there takes all of it in. */
    private fun beside(): List<Problem> {
        val kept = ground.pack.places(sitting)
        val heard = sitting.seats.filter { it.side != Sitting.Side.OURS }.map { it.who }
        val left =
            lines.filter { pc ->
                ground.pack.place(pc) !in kept &&
                    stretches(pc).flatten().any { it is Op.Say && it.from in heard }
            }
        return left.distinctBy(ground.pack::place).map { pc ->
            val text = "This line is not on the record: \"${sitting.name}\" has nothing in this conversation"
            warning(pc, "$text. Let a floor or a move stand in it, or leave it if it is said under the table")
        }
    }

    /** What sounds like speech and is nobody's. The clerk of the engine hears with the same ears. */
    private fun unnamed(): List<Problem> =
        spoken.flatMap { (pc, heard) -> heard.lost.map { pc to it } }.map { (pc, words) ->
            val advice = "If somebody of the cast says it, put Name: right before it, on every new line"
            warning(pc, "$words is not on the record. $advice")
        }

    /** The clerk takes down only who has a seat. The first line of everybody else says so for all of them. */
    private fun unseated(): List<Problem> {
        val seated = sitting.seats.map { it.who }
        val others =
            spoken
                .flatMap { (pc, heard) ->
                    heard.said.map { pc to it }
                }.filter { (_, it) -> it.who !in seated }
        return others.distinctBy { (_, speech) -> speech.who }.map { (pc, speech) ->
            val text = "\"${speech.called}\" speaks here without a seat, so it is not on the record"
            warning(pc, "$text. Add who = \"${speech.who}\" to seats, or leave it if nobody writes it down")
        }
    }

    /** Within one answer a speech goes on from line to line. A message ends it. */
    private fun hear(stretch: List<Op>): Heard {
        val heard = Heard()
        speeches.startAnew()
        for (op in stretch) {
            if (op is Op.Say) speeches.startAnew()
            beats(op).flatMapTo(heard.said) { speeches.hear(it, heard.lost::add) }
        }
        return heard
    }

    private class Heard {
        val said = mutableListOf<RoomSpeech>()
        val lost = mutableListOf<String>()
    }

    /** The line itself, or what each answer to it brings about. */
    private fun stretches(pc: Int): List<List<Op>> {
        val question = (ops[pc] as? Op.Ask)?.let { ground.pack.interactions[it.interaction] }
        return question?.options?.map { it.outcome } ?: listOf(listOf(ops[pc]))
    }

    private fun beats(op: Op): List<String> =
        when (op) {
            is Op.Narrate -> op.beats
            is Op.Scene -> op.beats
            else -> emptyList()
        }

    private fun warning(
        pc: Int,
        text: String,
    ): Problem = Problem(ProblemCode.BIND_SITTING_INVALID, Severity.WARNING, text, ground.line(pc))
}
