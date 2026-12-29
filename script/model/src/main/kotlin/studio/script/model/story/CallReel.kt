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
    public fun ahead(pc: Int): List<Piece> {
        val found = sortedMapOf<Int, Piece>()
        val seen = mutableSetOf<Int>()
        val open = ArrayDeque(roads(pc))
        while (open.isNotEmpty()) {
            val next = open.removeFirst()
            if (!seen.add(next)) continue
            val piece = pieces[next]
            if (piece == null) open += roads(next) else found[next] = piece
        }
        return found.values.toList()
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
        }.filter { it <= call.endsAt }
}
