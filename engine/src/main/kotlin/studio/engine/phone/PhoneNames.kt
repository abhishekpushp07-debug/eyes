package studio.engine.phone

import studio.kernel.ContactId
import studio.kernel.PhoneId
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.pack.TitlePack
import studio.script.model.story.PhonesTable

/**
 * The title as this phone shows it: everybody stands under the name that is saved there. Whatever draws a name reads the
 * cast, so the list, the header, a notice, a call and a quote agree without asking. The name of the script stays an alias,
 * because the instructions go on using it. A private conversation is headed by the other person and follows that name.
 * The engine itself keeps the cast as it was written.
 */
public fun TitlePack.on(phone: PhoneId): TitlePack {
    val names =
        PhonesTable.TABLE
            .of(this)
            ?.device(phone)
            ?.names
            .orEmpty()
    if (names.isEmpty()) return this
    val people = cast.contacts.associateBy { it.id }
    val threads =
        cast.threads.map { thread ->
            val other = thread.members.mapNotNull(people::get).singleOrNull { it.kind != ContactKind.ME }
            thread.saved(names[other?.id], other)
        }
    return copy(cast = Cast(cast.contacts.map { it.saved(names[it.id]) }, threads))
}

/** What [phone] calls somebody. Null for a person the title does not have. */
public fun Phones.nameOf(
    title: TitlePack,
    phone: PhoneId,
    contact: ContactId,
): String? =
    PhonesTable.TABLE
        .of(title)
        ?.device(phone)
        ?.names
        ?.get(contact)
        ?: title.cast.contacts
            .find { it.id == contact }
            ?.name

/** Only where the heading is a name of [other]. A title that the writer chose for a conversation stays. */
private fun ThreadDef.saved(
    name: String?,
    other: Contact?,
): ThreadDef =
    if (name == null || other == null || (title != other.name && title !in other.aliases)) {
        this
    } else {
        ThreadDef(id, written, kind, name, host, members, preexisting)
    }

private fun Contact.saved(name: String?): Contact =
    if (name == null || name == this.name) {
        this
    } else {
        val written = (aliases + this.name - name).distinct()
        Contact(id, name, written, kind, typing, brushOffs, exhausted, avatar, colourSeed)
    }
