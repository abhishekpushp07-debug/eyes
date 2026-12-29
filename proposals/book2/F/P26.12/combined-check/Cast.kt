package studio.script.model

import studio.kernel.ContactId
import studio.kernel.ThreadId

class TitleManifest
enum class ContactKind { ME, OTHER }
enum class ThreadKind { GROUP, DIRECT }
class Contact(val id: ContactId, val name: String, val kind: ContactKind, val aliases: List<String> = emptyList())
class Thread(val id: ThreadId, val members: Set<ContactId>, val kind: ThreadKind)
class Cast(val contacts: List<Contact>, val threads: List<Thread>) {
    fun resolve(name: String) = contacts.singleOrNull { it.name == name || name in it.aliases }
    fun thread(name: String) = threads.singleOrNull { it.id.toString() == name }
}
