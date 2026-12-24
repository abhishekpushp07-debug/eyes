package studio.engine.director

import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentMapOf
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent

/** The reveal loop owns these countdowns. No timer can inspect an unrevealed reply or presence change. */
internal class ReceiptTrack(
    private val cast: Cast,
    private val pacing: PacingMath,
    initial: PersistentMap<Int, Receipt> = persistentMapOf(),
) {
    var states: PersistentMap<Int, Receipt> = initial
        private set

    private val player = cast.contacts.first { it.kind == ContactKind.ME }.id
    private val threads = cast.threads.associateBy { OpContext.InThread(it.id) }
    private val members = threads.mapValues { it.value.members.toMutableSet() }
    private val gone = mutableSetOf<ContactId>()
    private val online = mutableMapOf<Ctx, ContactId>()
    private val pending = mutableMapOf<Int, ReceiptCountdown>()

    val nextDelayMs: Long?
        get() {
            var next: Long? = null
            for (timer in pending.values) {
                val delivery = timer.delivery
                val read = timer.read
                if (delivery == null && read == null) continue
                val due = minOf(delivery ?: Long.MAX_VALUE, read ?: Long.MAX_VALUE)
                next = next?.let { minOf(it, due) } ?: due
            }
            return next
        }

    fun elapse(ms: Long) {
        require(ms >= NONE)
        val iterator = pending.iterator()
        while (iterator.hasNext()) {
            val (seq, timer) = iterator.next()
            val read = timer.read
            if (read != null && ms >= read) {
                states = states.putting(seq, Receipt.READ)
                iterator.remove()
            } else {
                timer.read = read?.minus(ms)
                timer.delivery = timer.delivery?.minus(ms)
                val delivery = timer.delivery
                if (delivery != null && delivery <= NONE) {
                    states = states.putting(seq, Receipt.DELIVERED)
                    timer.delivery = null
                }
            }
        }
    }

    fun typing(
        context: Ctx,
        contact: ContactId,
    ) {
        if (!group(context)) reply(context, contact)
    }

    fun reveal(
        context: Ctx,
        item: Item,
        pace: Pace = Pace.NORMAL,
    ) {
        when (item) {
            is Item.Bubble -> {
                if (item.from == player) sent(context, item.seq, pace) else reply(context, item.from)
            }

            is Item.Pill -> {
                event(context, item.event, pace)
            }

            else -> {
                return
            }
        }
    }

    private fun sent(
        context: Ctx,
        seq: Int,
        pace: Pace,
    ) {
        val status = states[seq] ?: Receipt.SENT
        if (status == Receipt.READ) return
        val delivery = if (status == Receipt.SENT) pacing.scale(pacing.profile.minReadMs, pace) else null
        val read = if (context in online) pacing.scale(pacing.profile.maxReadMs, pace) else null
        pending[seq] = ReceiptCountdown(context, delivery, read)
        states = states.putting(seq, status)
    }

    private fun reply(
        context: Ctx,
        contact: ContactId,
    ) {
        if (!eligible(context, contact)) return
        val iterator = pending.iterator()
        while (iterator.hasNext()) {
            val (seq, timer) = iterator.next()
            if (timer.context == context) {
                states = states.putting(seq, Receipt.READ)
                iterator.remove()
            }
        }
    }

    private fun event(
        context: Ctx,
        event: SysEvent,
        pace: Pace,
    ) {
        val sender = cast.eventContact(event) ?: return
        when (event.kind) {
            "typing.start" -> {
                typing(context, sender)
            }

            "presence.online" -> {
                if (!group(context) && eligible(context, sender)) {
                    online[context] = sender
                    setReadDelay(context, pacing.scale(pacing.profile.maxReadMs, pace))
                }
            }

            "presence.seen" -> {
                offline(context, sender)
            }

            "presence.gone", "contact.gone" -> {
                gone.add(sender)
                online.filterValues { it == sender }.keys.forEach { offline(it, sender) }
            }

            else -> {
                membership(context, event, sender)
            }
        }
    }

    private fun membership(
        context: Ctx,
        event: SysEvent,
        sender: ContactId,
    ) {
        val current = members[context] ?: return
        when (event.kind) {
            "group.added", "group.joined" -> {
                current.add(sender)
            }

            "group.removed", "group.left" -> {
                current.remove(sender)
                offline(context, sender)
            }

            "group.created" -> {
                current.clear()
                current.add(sender)
                event.fields["members"]?.split(',')?.mapNotNullTo(current) { cast.resolve(it.trim())?.id }
            }
        }
    }

    private fun offline(
        context: Ctx,
        sender: ContactId,
    ) {
        if (online[context] == sender) {
            online.remove(context)
            setReadDelay(context, null)
        }
    }

    private fun setReadDelay(
        context: Ctx,
        ms: Long?,
    ) {
        for (timer in pending.values) {
            if (timer.context == context) timer.read = ms
        }
    }

    private fun group(context: Ctx): Boolean = threads[context]?.kind == ThreadKind.GROUP

    private fun eligible(
        context: Ctx,
        sender: ContactId,
    ): Boolean = sender != player && sender !in gone && members[context]?.contains(sender) != false

    private companion object {
        const val NONE = 0L
    }
}

internal class ReceiptCountdown(
    val context: Ctx,
    var delivery: Long?,
    var read: Long?,
)
