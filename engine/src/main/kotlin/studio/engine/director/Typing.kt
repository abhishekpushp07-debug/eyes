package studio.engine.director

import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentMapOf
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent

/** Owned by the reveal loop. Scripted dots last until a message from that person or an explicit stop. */
internal class TypingTrack(
    private val cast: Cast,
    private val pacing: PacingMath,
) {
    var active: PersistentMap<Ctx, Typing> = persistentMapOf()
        private set

    private var automatic: Ctx? = null
    private val lines = cast.threads.filter { it.kind == ThreadKind.CALL }.map { OpContext.InThread(it.id) }

    /** A NORMAL duration, known before the dots begin. Only the reveal loop converts delays to the current pace. */
    fun duration(
        context: Ctx,
        item: Item,
    ): Long =
        when {
            item is Item.Pill && item.event.kind == STOP && context in active -> pacing.profile.minTypingMs
            item !is Item.Bubble || context in active || context in lines -> NONE
            else -> pacing.typingFor(item)
        }

    fun begin(
        context: Ctx,
        item: Item,
    ): Long {
        val duration = duration(context, item)
        if (item is Item.Bubble && duration > NONE) {
            automatic = context
            active = active.putting(context, Typing(context, item.from))
        }
        return duration
    }

    fun finishAutomatic(context: Ctx) {
        if (automatic == context) {
            automatic = null
            active = active.removing(context)
        }
    }

    fun reveal(
        context: Ctx,
        item: Item,
    ) {
        if (item is Item.Bubble) {
            val dots = active[context] ?: return
            when (item.from) {
                dots.contact -> {
                    if (automatic == context) automatic = null
                    val second = dots.second
                    active =
                        if (second == null) {
                            active.removing(context)
                        } else {
                            active.putting(context, Typing(context, second))
                        }
                }

                dots.second -> {
                    active = active.putting(context, dots.copy(second = null))
                }
            }
            return
        }
        val event = (item as? Item.Pill)?.event ?: return
        when (event.kind) {
            START -> start(context, event)
            STOP -> active = active.removing(context)
        }
    }

    private fun start(
        context: Ctx,
        event: SysEvent,
    ) {
        val sender = cast.eventSpeaker(event)?.takeIf { it.canShowTyping() }?.id ?: return
        val previous = active[context]
        if (previous?.contact == sender || previous?.second == sender) return
        val group =
            context is OpContext.InThread && cast.threads.any { it.id == context.id && it.kind == ThreadKind.GROUP }
        // Keep the two latest distinct starts in order. A direct conversation has only one slot.
        val next =
            if (group && previous != null) {
                Typing(context, previous.second ?: previous.contact, sender)
            } else {
                Typing(context, sender)
            }
        active = active.putting(context, next)
    }

    private companion object {
        const val START = "typing.start"
        const val STOP = "typing.stop"
        const val NONE = 0L
    }
}

internal fun Contact.canShowTyping(): Boolean = kind == ContactKind.PERSON && typing.indicator

internal fun Cast.eventContact(event: SysEvent): ContactId? = eventSpeaker(event)?.id

private fun Cast.eventSpeaker(event: SysEvent): Contact? {
    val fields = event.fields
    val name = fields["target"] ?: fields["member"] ?: fields["contact"] ?: fields["who"] ?: return null
    val sender = resolve(name.trim()) ?: contacts.firstOrNull { it.id.value == name.trim() }
    return sender?.takeUnless { it.kind == ContactKind.ME }
}
