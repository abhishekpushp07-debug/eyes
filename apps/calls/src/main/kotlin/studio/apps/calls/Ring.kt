package studio.apps.calls

import studio.engine.director.TimePolicy
import studio.engine.query.callOptions
import studio.engine.session.CallState
import studio.engine.session.SessionState
import studio.engine.session.call
import studio.engine.session.callLine
import studio.engine.session.callScript
import studio.kernel.ThreadId
import studio.script.model.CallRole
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ir.AssetRef
import studio.script.model.pack.TitlePack
import studio.ui.phone.clock.burning
import studio.ui.phone.clock.passable
import studio.ui.phone.plugin.PhoneImage
import studio.ui.phone.plugin.maskedNumber

/** Who is on the other end, as the player knows them. A stranger is a masked number without a face. */
internal data class Caller(
    val contact: Contact,
    val photo: PhoneImage? = null,
)

/** A ringing phone as the story has told it so far. [line] is where the call will be heard. */
internal data class Ring(
    val caller: Caller,
    val video: Boolean,
    val offer: RingOffer,
    val line: ThreadId? = null,
    val time: CallTime = CallTime(),
)

/** The time of the question on the line. [runs] by itself, or [waits] for his hand where he has switched the clocks off. */
internal data class CallTime(
    val runs: TimePolicy.Deadline? = null,
    val waits: TimePolicy.Deadline? = null,
)

internal fun SessionState.ring(title: TitlePack): Ring? {
    val ringing = call as? CallState.Ringing ?: return null
    val contact = title.cast.contacts.firstOrNull { it.id == ringing.from } ?: return null
    return Ring(title.caller(contact), ringing.video, ringOffer(), callScript?.call?.thread, callTime())
}

/**
 * Without a choice only one thing can happen to a ring that has words behind it: somebody picks up. Where the story asks
 * about it on an ordinary sheet, the sheet decides and not the hand.
 */
private fun SessionState.ringOffer(): RingOffer {
    val acts = CallRole.entries.associateWith { role -> callOptions(role).map { RingAct(role, it) } }
    if (acts.values.all { it.isEmpty() }) {
        val asked = interaction?.context
        val free = callScript != null && (asked == null || asked == callLine)
        return RingOffer(answer = RingAct(CallRole.Answer).takeIf { free })
    }
    return RingOffer(
        interaction?.index,
        acts[CallRole.Answer]?.firstOrNull(),
        acts[CallRole.Decline]?.firstOrNull(),
        acts[CallRole.Message].orEmpty(),
    )
}

internal fun SessionState.callTime(): CallTime {
    val here = { time: TimePolicy.Deadline -> time.interaction == interaction?.index }
    return CallTime(director.burning?.takeIf(here), director.passable?.takeIf(here))
}

internal fun TitlePack.caller(contact: Contact): Caller {
    if (contact.kind == ContactKind.UNKNOWN_NUMBER) {
        return Caller(Contact(contact.id, maskedNumber(contact.name), kind = contact.kind))
    }
    val photo =
        contact.avatar?.let { id ->
            assets[id.value]?.takeIf { it.isNotBlank() }?.let { AssetRef(id.value, "image", false, hash = it) }
        }
    return Caller(contact, photo?.let(::PhoneImage))
}
