package studio.script.model.story

import studio.kernel.ContactId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.story.VideoCall.Piece

/**
 * The film of one call along every road of the story. A looping piece is the face that waits: it stays from its place on
 * until another one replaces it, and every spoken piece falls back to it by itself.
 */
public class CallReel(
    private val pack: EpisodePack,
    private val call: CallScript,
    private val me: ContactId,
) {
    private val pieces: Map<Int, Piece> =
        call.video
            ?.pieces
            .orEmpty()
            .filter { it.at in call.opensAt..call.endsAt }
            .associateBy { it.at }

    public fun at(pc: Int): Piece? = pieces[pc]

    /** The first piece on each road that leaves [pc]. Make these ready while the player thinks. */
    public fun ahead(pc: Int): List<Piece> = reach(pc).mapNotNull(pieces::get)

    /** What follows her words by itself, before he has had his turn. Usually nothing: then the face waits. */
    public fun behind(piece: Piece): List<Piece> = reach(piece.at) { !playersTurn(it) }.mapNotNull(pieces::get)

    /** Everything the story can come to from [pc], up to a piece or to a place it does not pass. */
    private fun reach(
        pc: Int,
        passes: (Int) -> Boolean = { true },
    ): Set<Int> {
        val seen = sortedSetOf<Int>()
        val open = ArrayDeque(roads(pc))
        while (open.isNotEmpty()) {
            val next = open.removeFirst()
            if (seen.add(next) && next !in pieces && passes(next)) open += roads(next)
        }
        return seen
    }

    /** The face that waits at [pc], for a call that is restored in the middle. Null when the roads to it disagree. */
    public fun face(pc: Int): Piece? = faces(pc).singleOrNull()

    /** Whether some face waits at [pc], whatever road the player took. */
    public fun isFaced(pc: Int): Boolean = null !in faces(pc)

    private fun faces(pc: Int): Set<Piece?> {
        val faces = mutableMapOf<Int, Set<Piece?>>(call.opensAt to setOf(null))
        for (at in call.opensAt..pc) {
            val here = pieces[at]?.takeIf { it.loop }?.let(::setOf) ?: faces[at] ?: continue
            faces[at] = here
            roads(at).forEach { faces[it] = faces[it].orEmpty() + here }
        }
        return faces[pc].orEmpty()
    }

    /** The lines spoken in [piece]: hers, up to the next piece, a fork, or the player's turn. */
    public fun lines(piece: Piece): List<Int> =
        generateSequence(piece.at) { pc -> roads(pc).singleOrNull()?.takeIf { it !in pieces } }
            .takeWhile { !playersTurn(it) }
            .filter { pack.ops[it] is Op.Say }
            .toList()

    /** Her lines behind a fork in [piece]. It ends at the fork, so on some road she would speak them without a film. */
    public fun lost(piece: Piece): List<Int> =
        reach(piece.at) { !playersTurn(it) }
            .filter { pack.ops[it] is Op.Say && !playersTurn(it) && it !in pieces } - lines(piece).toSet()

    /** The spoken film on the shortest and on the longest road through the call. Faces wait and do not count. */
    public fun spokenMs(): LongRange {
        val sums = mutableMapOf(call.opensAt to listOf(NOTHING))
        val ends = mutableListOf<Long>()
        for (at in call.opensAt..call.endsAt) {
            val own = pieces[at]?.takeIf { !it.loop }?.lengthMs ?: NOTHING
            val here = sums[at]?.map { it + own } ?: continue
            val next = roads(at)
            if (next.isEmpty()) ends += here
            next.forEach { sums[it] = (sums[it].orEmpty() + here).let { all -> listOf(all.min(), all.max()) } }
        }
        return if (ends.isEmpty()) NOTHING..NOTHING else ends.min()..ends.max()
    }

    /** Where she has to wait for him: a question, or a line that is his to say. */
    public fun playersTurn(pc: Int): Boolean =
        when (val op = pack.ops[pc]) {
            is Op.Ask -> true
            is Op.Say -> op.from == me
            else -> false
        }

    private fun roads(pc: Int): List<Int> =
        when (val op = pack.ops[pc]) {
            is Op.Jump -> listOf(op.to)
            is Op.JumpUnless -> listOf(pc.inc(), op.to)
            is Op.Lock -> if (op.endsEpisode) emptyList() else listOf(pc.inc())
            else -> listOf(pc.inc())
        }.filter { it in pc.inc()..call.endsAt }

    private companion object {
        const val NOTHING = 0L
    }
}
