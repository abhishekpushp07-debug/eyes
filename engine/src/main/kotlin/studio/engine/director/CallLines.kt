package studio.engine.director

import studio.engine.phone.Phones
import studio.engine.world.Ctx
import studio.kernel.ContactId
import studio.kernel.PhoneId
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ThreadKind
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack

/**
 * Where a call with this person is. Who was never spoken to on the phone has a line as well, so that it can ring.
 * Two people may both have a line to the same third one: then it is the line on this [phone].
 */
internal fun Cast.lineTo(
    contact: ContactId,
    phone: PhoneId?,
): Ctx {
    val lines = threads.filter { it.kind == ThreadKind.CALL && it.members.singleOrNull() == contact }
    val line = if (phone == null) lines.firstOrNull() else lines.firstOrNull { phone.holds(it.id) }
    val name = listOfNotNull(phone?.value, "call", contact.value).joinToString("-")
    return OpContext.InThread(line?.id ?: ThreadId(name))
}

/** The id of a conversation begins with the phone it lies on, up to the first hyphen. */
private fun PhoneId.holds(thread: ThreadId): Boolean = thread.value.substringBefore('-') == value

/** Every line of a title with the person at its other end. */
internal class CallLines(
    title: TitlePack,
) {
    private val phones = Phones.all(title).map { it.id }
    private val people: Map<Ctx, ContactId> =
        phones
            .ifEmpty { listOf(null) }
            .flatMap { phone -> title.cast.contacts.map { title.cast.lineTo(it.id, phone) to it.id } }
            .toMap()

    fun other(line: Ctx?): ContactId? = people[line]

    /** Null for a title that is one phone, and for what lies on no phone. */
    fun phoneOf(context: Ctx?): PhoneId? =
        (context as? OpContext.InThread)?.let { thread -> phones.firstOrNull { it.holds(thread.id) } }
}
