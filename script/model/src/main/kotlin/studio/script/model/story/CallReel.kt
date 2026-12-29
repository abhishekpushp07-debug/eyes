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
    public fun ahead(pc: Int): List<Piece> = first(pc) { true }

    /** What follows her words by itself, before he has had his turn. Usually nothing: then the face waits. */
    public fun behind(piece: Piece): List<Piece> = first(piece.at) { !playersTurn(it) }

    private fun first(
        pc: Int,
        passes: (Int) -> Boolean,
    ): List<Piece> {
        val found = sortedMapOf<Int, Piece>()
        val seen = mutableSetOf<Int>()
        val open = ArrayDeque(roads(pc))
        while (open.isNotEmpty()) {
            val next = open.removeFirst()
            if (!seen.add(next)) continue
            val piece = pieces[next]
            if (piece != null) {
                found[next] = piece
            } else if (passes(next)) {
                open += roads(next)
            }
        }
        return found.values.toList()
    }

    /** The face that waits at [pc], for a call that is restored in the middle. Null when the roads to it disagree. */
    public fun face(pc: Int): Piece? {
        val faces = mutableMapOf<Int, Set<Piece?>>(call.opensAt to setOf(null))
        for (at in call.opensAt..pc) {
            val here = pieces[at]?.takeIf { it.loop }?.let(::setOf) ?: faces[at] ?: continue
            faces[at] = here
            roads(at).forEach { faces[it] = faces[it].orEmpty() + here }
        }
        return faces[pc]?.singleOrNull()
    }

    /** The lines spoken in [piece]: hers, up to the next piece, a fork, or the player's turn. */
    public fun lines(piece: Piece): List<Int> =
        generateSequence(piece.at) { pc -> roads(pc).singleOrNull()?.takeIf { it !in pieces } }
            .takeWhile { !playersTurn(it) }
            .filter { pack.ops[it] is Op.Say }
            .toList()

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
}
