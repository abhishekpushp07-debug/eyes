package studio.script.compiler.check

import studio.kernel.ContactId
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.Resolution
import studio.script.model.story.EndingTable
import studio.script.model.story.Sitting
import studio.script.model.story.Sitting.MoveKind

/**
 * A question of the room as he comes to it. He acts where the story waits for him. A paper he lays only while nobody else has
 * the floor, and only against a sentence that is on the record by then: the engine looks for a claim nowhere else.
 */
internal class TableHours(
    private val ground: SittingGround,
    private val sitting: Sitting,
    private val move: Sitting.Move,
    val question: InteractionDef,
) {
    private val pack = ground.pack
    private val number = pack.header.episode
    private val testimony by lazy { Testimony(ground, sitting) }
    private val quotes = pack.claims(move.at.pc)
    val place = Fact.Passed(number, move.at.pc)

    /** He can leave it and come back, until it is over. */
    val open = question.resolve == Resolution.OPTIONAL

    /** He stands before it until he has answered. A clock would let him go on. */
    val holds = !open && !pack.direction["choice.${move.at.pc}"].hasClock()

    /** Where the story waits for him while the question is open, whoever has the floor there. */
    private val halts: List<Int> =
        (place.op.inc() until (question.closesAt ?: pack.ops.size)).filter {
            open && pack.waits(it, ground.player) && ground.roads.meets(place.op, it)
        }

    /** Where he can answer an open question. */
    val stops: List<Int> = halts.filter { move.kind !in TABLES || isHis(it) }

    /** Who has the floor whenever the story waits. Null when he can answer, or when it never waits at all. */
    val taken: ContactId? get() = if (stops.isEmpty()) halts.firstOrNull()?.let(::floor) else null

    /** Whatever he lays has to be there before this line. */
    val last: Int = if (open) stops.lastOrNull() ?: place.op else place.op

    /** A question of the room is his to answer, whatever the table says. */
    private fun isHis(pc: Int): Boolean = pack.ops[pc] is Op.Ask || floor(pc).let { it == null || it == ground.player }

    private fun floor(pc: Int): ContactId? =
        sitting.floors
            .filter { it.from.pc < pc }
            .maxByOrNull { it.from.pc }
            ?.who

    /** The words that the claim of this name stands on. */
    fun quote(claim: String): String? = quotes[claim]

    /** Where the words of a claim are said in time. Null: whoever is asked has heard them, or hears them and is asked again. */
    fun said(claim: String): List<Source>? {
        val all = testimony.holding(quotes[claim].orEmpty())
        if (all.any { it.pc == place.op && isAskedAgain(it) }) return null
        return all.filter { it.pc < last && it.pc != place.op && meets(it.pc) }.map(::source)
    }

    private fun isAskedAgain(stretch: Testimony.Stretch): Boolean =
        question.resolve == Resolution.RETRY && stretch.option?.let(question::settles) == false

    private fun meets(pc: Int): Boolean = ground.roads.meets(minOf(pc, place.op), maxOf(pc, place.op))

    private fun source(stretch: Testimony.Stretch): Source {
        val passed = Fact.Passed(number, stretch.pc)
        val ask = (pack.ops[stretch.pc] as? Op.Ask)?.interaction
        val option = stretch.option?.takeIf { ask != null && pack.interactions[ask].settles(it) }
        val chosen = option?.let { Fact.Chose(EndingTable.Settled(number, checkNotNull(ask), it)) }
        return Source(chosen ?: passed, passed, pack.guard(stretch.pc))
    }

    companion object {
        val TABLES = setOf(MoveKind.EXHIBIT, MoveKind.CHAIN)
    }
}
