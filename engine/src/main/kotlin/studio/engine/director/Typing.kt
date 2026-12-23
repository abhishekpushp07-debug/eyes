package studio.engine.director

import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentMapOf
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.ir.SysEvent

/** Owned by the reveal loop. Scripted dots survive intervening items until the matching stop. */
internal class TypingTrack(
    private val cast: Cast,
    private val pacing: PacingMath,
) {
    var active: PersistentMap<Ctx, Typing> = persistentMapOf()
        private set

    private var automatic: Ctx? = null

    /** Returns a NORMAL duration. Only the reveal loop converts delays to the current pace. */
    fun begin(
        context: Ctx,
        item: Item,
    ): Long {
        if (item is Item.Pill && item.event.kind == STOP && context in active) return pacing.profile.minTypingMs
        if (item !is Item.Bubble || context in active) return NONE
        val duration = pacing.typingFor(item)
        if (duration > NONE) {
            automatic = context
            active = active.putting(context, Typing(context, item.from))
        }
        return duration
    }

    fun reveal(
        context: Ctx,
        item: Item,
    ) {
        if (automatic == context && item is Item.Bubble) {
            automatic = null
            active = active.removing(context)
        }
        val event = (item as? Item.Pill)?.event ?: return
        when (event.kind) {
            START -> {
                val sender = cast.eventContact(event) ?: return
                active = active.putting(context, Typing(context, sender))
            }

            STOP -> {
                active = active.removing(context)
            }
        }
    }

    private companion object {
        const val START = "typing.start"
        const val STOP = "typing.stop"
        const val NONE = 0L
    }
}

internal fun Cast.eventContact(event: SysEvent): ContactId? {
    val fields = event.fields
    val name = fields["target"] ?: fields["member"] ?: fields["contact"] ?: fields["who"] ?: return null
    val sender = resolve(name.trim()) ?: contacts.firstOrNull { it.id.value == name.trim() }
    return sender?.takeUnless { it.kind == ContactKind.ME }?.id
}
