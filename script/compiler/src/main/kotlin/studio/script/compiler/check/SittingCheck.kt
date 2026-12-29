package studio.script.compiler.check

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import studio.kernel.FlagExpr
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.bind.BoundSitting
import studio.script.compiler.bind.SittingScope
import studio.script.compiler.bind.voices
import studio.script.compiler.bind.written
import studio.script.model.ContactKind
import studio.script.model.ir.Op
import studio.script.model.ir.Resolution
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.ir.parts
import studio.script.model.story.Sitting
import studio.script.model.story.Sitting.MoveKind

/**
 * A sitting that cannot be won, lost or left. All of it needs the finished episode: where a line stands, what the player can
 * hold by then and which outcome comes first.
 */
internal class SittingCheck(
    private val scope: SittingScope,
) {
    private val roads = PaperRoads(scope.anchors, scope.episode)

    fun check(sittings: List<BoundSitting>): List<Problem> = overlaps(sittings) + sittings.flatMap { Room(it).check() }

    private fun overlaps(sittings: List<BoundSitting>): List<Problem> =
        sittings
            .sortedBy { it.sitting.from }
            .zipWithNext()
            .filter { (one, next) ->
                next.sitting.from <
                    one.sitting.until
            }.map { (one, next) ->
                next.refuse("${next.id} begins before ${one.id} is over. Two sittings cannot share a line")
            }

    private inner class Room(
        private val bound: BoundSitting,
    ) {
        private val sitting = bound.sitting
        private val seated = sitting.seats.map { it.who }
        private val voices = scope.voices(bound)

        fun check(): List<Problem> =
            sitting.moves.flatMap(::move) + floors() + outcomes() +
                sitting.moves.flatMap { move -> papers(move) + secrets(move) }

        private fun move(move: Sitting.Move): List<Problem> {
            val name = quoted(move)
            val stands = roads.ask(move.ask) in sitting.from until sitting.until
            val strangers = move.answers.map { it.by }.filter { it !in seated }
            return listOfNotNull(
                "$name is asked outside the sitting. Move from or until, or take the move away".takeIf { !stands },
                objection(move)?.let { "$name is an objection. $it" },
                "$name asks which paper to sign and offers only one. Give it a second".takeIf {
                    move.kind == MoveKind.PLEA && options(move).size < PAIR
                },
                strangers.firstOrNull()?.let {
                    "$name: $it answers with a paper and has no seat. Add [[sitting.seat]]"
                },
                (
                    "$name can never be answered: the story runs on to its until without waiting for the player. " +
                        "Put a question or a line of his own before it"
                ).takeIf { passesBy(move) },
            ).map { bound.refuse(it) }
        }

        /** The breath between question and answer needs an end, and what happens when nobody speaks. */
        private fun objection(move: Sitting.Move): String? {
            if (move.kind != MoveKind.OBJECTION) return null
            val direction =
                scope.episode.pack.direction["choice.${roads.ask(move.ask)}"]
                    .orEmpty()
            val passed = (direction["onTimeout"] as? JsonPrimitive)?.intOrNull
            return when {
                direction["deadline"] == null -> "Give it a deadline in [[choice]], or she never gets to answer"
                passed == null -> "Say what happens when it passes: onTimeout = true at the option that lets her answer"
                passed in move.strikes -> "Silence must not strike. Give onTimeout to the option that lets her answer"
                else -> null
            }
        }

        private fun floors(): List<Problem> =
            sitting.floors.filter { it.who !in seated }.map {
                bound.refuse(
                    "${it.who} gets the floor and has no seat. Add [[sitting.seat]] or give it to somebody else",
                )
            }

        private fun outcomes(): List<Problem> {
            val degrees = sitting.degrees
            val last = degrees.lastOrNull() ?: return listOf(bound.refuse("no outcome. Add [[sitting.degree]]"))
            val hidden =
                degrees.withIndex().firstOrNull { (place, degree) ->
                    !free(degree.terms(), degrees.take(place).map { it.terms() })
                }
            val lost =
                hidden?.value?.let {
                    val name = "${it.id} can never be the outcome"
                    if (it.whenever != null) return@let "$name: one above it always holds first. Move it up"
                    "$name: those above it leave nothing over. Take it away, and the when of the one before it"
                }
            val open = "${last.id} is the last outcome and still has a condition. Take away its when"
            return listOfNotNull(open.takeIf { last.whenever != null }, lost).map { bound.refuse(it) }
        }

        private fun papers(move: Sitting.Move): List<Problem> =
            options(
                move,
            ).flatMap { it.targets }.flatMap(::proofs).distinct().filterNot { roads.holds(it, move.ask) }.map {
                val text = "${quoted(move)} asks for ${it.written()}, and no road brings it to the player in time"
                bound.refuse(text, ProblemCode.STORY_ANSWER_ABSENT)
            }

        /** True in the story, and nobody in the room can know it. */
        private fun secrets(move: Sitting.Move): List<Problem> {
            val sets = options(move).flatMap { it.targets }.flatMap { it.parts() }.filterIsInstance<SetOf>()
            val pairs = sets.flatMap { set -> set.items.map { it to voices.of(it) }.pairs() }.distinct()
            return pairs.filter { (one, other) -> one.second.person == other.second.person }.map { (one, other) ->
                val proofs = "${one.first.written()} and ${other.first.written()}"
                val text = "${quoted(move)} counts $proofs as two voices, and both are ${one.second.person}"
                bound.refuse(
                    "$text. Leave it if that is the secret",
                    ProblemCode.STORY_PROOF_SAME_SOURCE,
                    Severity.WARNING,
                )
            }
        }
    }

    private fun options(move: Sitting.Move) =
        scope.episode.pack.interactions[move.ask]
            .options

    private fun quoted(move: Sitting.Move) = "\"${scope.episode.pack.interactions[move.ask].prompt}\""

    /** An open table is over as soon as the story reaches its end, and the story stops only where the player has to act. */
    private fun passesBy(move: Sitting.Move): Boolean {
        val pack = scope.episode.pack
        val ask = roads.ask(move.ask)
        val question = pack.interactions[move.ask]
        val end = question.closesAt.takeIf { question.resolve == Resolution.OPTIONAL } ?: return false
        val player =
            scope.cast.contacts
                .first { it.kind == ContactKind.ME }
                .id
        return (ask + NEXT until end).none { pc ->
            val stops =
                when (val op = pack.ops[pc]) {
                    is Op.Say -> op.from == player
                    is Op.Ask -> pack.interactions[op.interaction].resolve != Resolution.OPTIONAL
                    is Op.Page -> true
                    else -> false
                }
            stops && roads.meets(ask, pc)
        }
    }

    private companion object {
        const val PAIR = 2
        const val NEXT = 1

        fun proofs(target: Target): List<Target> =
            if (target is Target.Against || target is SetOf || target is Target.Sequence) {
                target.parts().flatMap(::proofs)
            } else {
                listOf(target)
            }

        fun <T> List<T>.pairs(): List<Pair<T, T>> =
            flatMapIndexed { place, one -> drop(place + NEXT).map { one to it } }

        fun Sitting.Degree.terms(): Set<FlagExpr.Term> = whenever?.terms.orEmpty().toSet()

        /** Whether these flags can stand together while none of [earlier] holds. */
        fun free(
            held: Set<FlagExpr.Term>,
            earlier: List<Set<FlagExpr.Term>>,
        ): Boolean {
            val first = earlier.firstOrNull() ?: return true
            return first.filter { it !in held }.any { free(held + it.copy(negated = !it.negated), earlier.drop(NEXT)) }
        }

        fun BoundSitting.refuse(
            text: String,
            code: ProblemCode = ProblemCode.BIND_SITTING_INVALID,
            severity: Severity = Severity.ERROR,
        ): Problem = Problem(code, severity, "$id: $text", block.ref)
    }
}
