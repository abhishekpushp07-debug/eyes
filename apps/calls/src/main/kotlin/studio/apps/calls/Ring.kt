package studio.apps.calls

import studio.engine.director.DirectorMode
import studio.engine.director.TimePolicy
import studio.engine.query.callOptions
import studio.engine.session.CallState
import studio.engine.session.SessionState
import studio.engine.session.call
import studio.engine.session.callScript
import studio.kernel.ThreadId
import studio.script.model.CallRole
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ir.AssetRef
import studio.script.model.pack.TitlePack
import studio.ui.phone.plugin.PhoneImage
import studio.ui.phone.plugin.maskedNumber
import kotlin.math.floor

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
    val fuse: RingFuse? = null,
)

/** The part of a ring that is gone, and the time that is left. Without [leftMs] it stands still. */
internal data class RingFuse(
    val spent: Float,
    val leftMs: Long?,
) {
    fun after(ms: Long): Float =
        if (leftMs ==
            null
        ) {
            spent
        } else {
            (spent + (FULL - spent) * ms / leftMs.coerceAtLeast(SHORTEST)).coerceIn(EMPTY, FULL)
        }

    companion object {
        const val DOTS = 3
        private const val EMPTY = 0f
        private const val FULL = 1f
        private const val SHORTEST = 1L

        fun of(
            totalMs: Long,
            leftMs: Long,
        ) = RingFuse((FULL - leftMs.toFloat() / totalMs.coerceAtLeast(SHORTEST)).coerceIn(EMPTY, FULL), leftMs)

        /** Three dots, one after another. [whole]: a dot is full or it is not. */
        fun dot(
            index: Int,
            spent: Float,
            whole: Boolean,
        ): Float = (spent * DOTS - index).coerceIn(EMPTY, FULL).let { if (whole) floor(it) else it }
    }
}

internal fun SessionState.ring(title: TitlePack): Ring? {
    val ringing = call as? CallState.Ringing ?: return null
    val contact = title.cast.contacts.firstOrNull { it.id == ringing.from } ?: return null
    return Ring(title.caller(contact), ringing.video, ringOffer(), callScript?.call?.thread, ringFuse())
}

/** Without a choice only one thing can happen to a ring that has words behind it: somebody picks up. */
private fun SessionState.ringOffer(): RingOffer {
    val acts = CallRole.entries.associateWith { role -> callOptions(role).map { RingAct(role, it) } }
    if (acts.values.all { it.isEmpty() }) {
        return RingOffer(answer = callScript?.let { RingAct(CallRole.Answer) })
    }
    return RingOffer(
        interaction?.index,
        acts[CallRole.Answer]?.firstOrNull(),
        acts[CallRole.Decline]?.firstOrNull(),
        acts[CallRole.Message].orEmpty(),
    )
}

/** No fuse when nothing runs out: the story waits, or the player has switched the clocks off. */
internal fun SessionState.ringFuse(): RingFuse? {
    val deadline = director.deadline?.takeIf { it.interaction == interaction?.index } ?: return null
    if (director.timePolicy == TimePolicy.Untimed) return null
    val left = deadline.remainingMs.takeUnless { director.mode == DirectorMode.PAUSED }
    return RingFuse.of(deadline.totalMs, deadline.remainingMs).copy(leftMs = left)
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
