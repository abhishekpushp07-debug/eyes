package studio.script.compiler.check

import studio.kernel.ContactId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.resolve.means
import studio.script.compiler.resolve.people
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.ir.Op

/** Whoever holds a phone is ME on it. No line there may show the owner, or the guest who holds it, as somebody else. */
internal object PhoneOwner {
    fun check(
        input: SeasonInput,
        scene: PhoneScene,
        lowered: LoweredEpisode,
    ): List<Problem> {
        val cast = input.source.written
        val player = cast.contacts.find { it.kind == ContactKind.ME }?.id
        return scene.rows(lowered) { turn, ref, op ->
            val said = said(lowered, op)
            val owner = turn.device.owner
            when {
                owner == player -> emptyList()
                said.any { cast.shows(it, owner) } -> listOf(shown(ref))
                scene.isAway(ref) || turn.holder == owner -> emptyList()
                said.any { it is Op.Say && it.from == turn.holder } -> listOf(guest(ref))
                else -> emptyList()
            }
        }
    }

    private fun Cast.shows(
        op: Op,
        owner: ContactId,
    ): Boolean =
        when (op) {
            is Op.Say -> {
                op.from == owner
            }

            is Op.Sys -> {
                op.event.fields
                    .people()
                    .any { means(it, owner) }
            }

            is Op.Lock -> {
                resolve(op.text.substringBefore(": ", ""))?.id == owner
            }

            else -> {
                false
            }
        }

    /** The row itself, or everything that the answers to a question say. */
    private fun said(
        lowered: LoweredEpisode,
        op: Op,
    ): List<Op> =
        if (op is Op.Ask) {
            lowered.pack.interactions[op.interaction]
                .options
                .flatMap { it.outcome }
        } else {
            listOf(op)
        }

    private fun shown(ref: SourceRef) =
        fault(
            ProblemCode.STORY_PHONE_UNSURE,
            "On this phone its owner is ME, and this line shows them as somebody else. Write ME or You, or take it out.",
            ref,
        )

    private fun guest(ref: SourceRef) =
        fault(
            ProblemCode.STORY_PHONE_UNSURE,
            "Whoever holds this phone speaks as ME on it, because the player holds it. Write ME in place of the name.",
            ref,
        )
}
