// Host fixtures for the fields Beats reads. Excluded from module source sets.
package studio.script.model

import studio.kernel.ContactId
import studio.kernel.ThreadId

class TitleManifest
enum class ContactKind { ME, PERSON }
enum class ThreadKind { GROUP, DIRECT }
class Contact(
    val id: ContactId,
    val name: String,
    val aliases: List<String> = emptyList(),
    val kind: ContactKind = ContactKind.PERSON,
)
class ThreadDef(val id: ThreadId, val kind: ThreadKind, val members: List<ContactId>)
class Cast(val contacts: List<Contact>, val threads: List<ThreadDef>) {
    fun resolve(name: String) = contacts.find { name == it.name || name in it.aliases }
    fun thread(name: String) = threads.find { it.id.value == name }
}
