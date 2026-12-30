package studio.script.compiler.check

import studio.kernel.ContactId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.resolve.means
import studio.script.compiler.resolve.people
import studio.script.compiler.sem.EventKinds
import studio.script.compiler.sem.STOPS
import studio.script.compiler.sem.straight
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
                said.any { it.speaks(turn.holder) } || foreign(op, said, cast, turn.holder) -> listOf(guest(ref))
                said.any { it.comesNow() && cast.shows(it, turn.holder) } -> listOf(seen(ref))
                else -> emptyList()
            }
        }
    }

    /** What came long ago lies in the chat under the name of whoever wrote it. */
    private fun Op.speaks(who: ContactId): Boolean = this is Op.Say && from == who && !meta.dated

    /** In a chat without them the words of a guest are no message at all: they would be told as a line of the story. */
    private fun foreign(
        op: Op,
        said: List<Op>,
        cast: Cast,
        who: ContactId,
    ): Boolean {
        val names = cast.contacts.find { it.id == who }?.let { it.aliases + it.name }
        if (op !is Op.Ask || names == null) return false
        val speech = Regex("(?:^|[$STOPS] )(?:${names.joinToString("|", transform = Regex::escape)}): \"")
        return said.filterIsInstance<Op.Narrate>().any { row ->
            row.beats.any { speech.containsMatchIn(it.straight()) }
        }
    }

    /** What somebody does on a phone in this minute. Who came into a group, left it or rang up may be older than this. */
    private fun Op.comesNow(): Boolean = this is Op.Lock || (this is Op.Sys && event.kind in now)

    private val now =
        setOf(
            EventKinds.TYPING_START,
            EventKinds.PRESENCE_ONLINE,
            EventKinds.MSG_MEDIA,
            EventKinds.MSG_PRIVATE,
            EventKinds.RIDE_SHARED,
        )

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
            "On this phone its owner is ME, and this line shows them as only others see them. Take it out, or let ME " +
                "write it as a message: '09:05 ME: ...'.",
            ref,
        )

    private fun guest(ref: SourceRef) =
        fault(
            ProblemCode.STORY_PHONE_UNSURE,
            "Whoever holds this phone speaks as ME on it, because the player holds it. Write ME in place of the name.",
            ref,
        )

    private fun seen(ref: SourceRef) =
        fault(
            ProblemCode.STORY_PHONE_UNSURE,
            "Whoever holds this phone is the player, so it cannot show them typing, online or sending something. " +
                "Take the line out, or let ME write it as a message: '09:05 ME: ...'.",
            ref,
        )
}
