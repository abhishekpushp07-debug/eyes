package studio.engine.vm

import kotlinx.collections.immutable.toPersistentSet
import studio.engine.phone.Phones
import studio.engine.world.CardKey
import studio.engine.world.Cursor
import studio.engine.world.Item
import studio.engine.world.ThreadState
import studio.engine.world.advance
import studio.kernel.CardId
import studio.kernel.ContactId
import studio.kernel.PhoneId
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.script.model.Cast
import studio.script.model.groupContact
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.script.model.story.StoryEvents

internal fun Execution.enter(
    context: OpContext,
    next: Cursor = world.cursor,
) {
    world = world.copy(context = context, cursor = next)
    if (publish) emits.add(Emit.ContextEntered(context))
}

internal fun Execution.narrate(
    op: Op.Narrate,
    next: Cursor = world.cursor,
) {
    item(narration(op, world.nextSeq, world.clock), next = next)
}

internal fun Execution.narration(
    op: Op.Narrate,
    seq: Int,
    clock: StoryInstant?,
): Item.Narration {
    val count = op.forwardedCount?.takeIf { world.showActions && world.context is OpContext.InThread }
    return Item.Narration(seq, op.at ?: clock, op.beats, count)
}

internal fun Execution.scene(op: Op.Scene) {
    if (world.context != OpContext.InScene) enter(OpContext.InScene)
    world = world.copy(scene = op.place)
    item(Item.SceneHeader(world.nextSeq, op.at ?: world.clock, op.place))
    if (op.beats.isNotEmpty()) item(Item.Narration(world.nextSeq, world.clock, op.beats))
}

internal fun Execution.system(op: Op.Sys) {
    val event = op.event
    item(Item.Pill(world.nextSeq, op.at ?: world.clock, event))
    when (event.kind) {
        "card" -> return earn(event).also { advance() }
        StoryEvents.HANDOVER -> return handOver(op).also { advance() }
    }
    val id = (world.context as? OpContext.InThread)?.id ?: return advance()
    val current = world.threads[id] ?: return advance()
    val next = update(current, event)
    val threads = if (next === current) world.threads else world.threads.putting(id, next)
    world = world.copy(threads = threads, cursor = world.cursor.advance(pack))
}

/** A damaged row leaves the phone where it is. */
private fun Execution.handOver(op: Op.Sys) {
    val phone = PhoneId.of(op.event.fields["phone"].orEmpty()).getOrNull() ?: return
    val holder = ContactId.of(op.event.fields["holder"].orEmpty()).getOrNull() ?: return
    val hand = Phones.Hand(phone, holder, world.seq, op.at ?: world.clock)
    world = world.copy(hands = world.hands.adding(hand))
}

private fun Execution.earn(event: SysEvent) {
    val series = event.fields["series"] ?: return
    val number = event.fields["n"]?.toIntOrNull() ?: return
    val key = CardKey(CardId(series), number)
    if (key in world.cards) return
    world = world.copy(cards = world.cards.adding(key))
    val text = event.fields["text"].orEmpty()
    item(Item.CardEarned(world.nextSeq, world.clock, key.series, key.n, text))
}

/** The person a system line is about. */
internal fun Cast.contact(event: SysEvent): ContactId? {
    val fields = event.fields
    val label = fields["target"] ?: fields["who"] ?: fields["member"] ?: fields["contact"] ?: return null
    if (event.kind.startsWith("group.")) return groupContact(label)?.id
    val name = label.trim()
    return resolve(name)?.id ?: contacts.find { it.id.value == name }?.id
}

private fun Execution.update(
    current: ThreadState,
    event: SysEvent,
): ThreadState {
    val fields = event.fields
    if (event.kind == "group.created") {
        val people = fields["members"].orEmpty().split(',') + fields["who"].orEmpty()
        val members = people.mapNotNull { world.cast.groupContact(it)?.id }.toPersistentSet()
        return if (members.isEmpty()) current else current.copy(members = members)
    }
    val id = world.cast.contact(event) ?: return current
    return current.update(event, id, world.clock)
}

private fun ThreadState.update(
    event: SysEvent,
    id: ContactId,
    at: StoryInstant?,
): ThreadState =
    when (event.kind) {
        "group.added", "group.joined" -> copy(members = members.adding(id))
        "group.removed", "group.left" -> copy(members = members.removing(id), online = online.removing(id))
        "presence.online" -> copy(online = online.adding(id))
        "presence.seen" -> seen(id, at, event.fields["when"])
        else -> this
    }

private fun ThreadState.seen(
    id: ContactId,
    at: StoryInstant?,
    label: String?,
): ThreadState {
    val clock = label?.let { StoryClock.parse(it).getOrNull() }
    val time = if (at != null && clock != null) at + (clock.minuteOfDay - at.clock.minuteOfDay).toLong() else at
    val seen = if (time == null) lastSeen else lastSeen.putting(id, time)
    return copy(online = online.removing(id), lastSeen = seen)
}
