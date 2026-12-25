package studio.apps.chat.info

import androidx.compose.runtime.Stable
import studio.apps.chat.list.ThreadLabel
import studio.kernel.ContactId
import studio.kernel.StoryInstant
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import studio.script.model.ir.VisibleInfo
import studio.ui.phone.plugin.maskedNumber

/** Localize at the projection boundary so a language change rebuilds the whole page consistently. */
internal interface GroupWords {
    val pins: String
    val current: String
    val past: String
    val you: String
    val removed: String

    fun pin(text: String): String

    fun admin(name: String): String

    fun created(
        name: String,
        at: StoryInstant,
        dated: Boolean = false,
    ): String

    fun added(
        at: StoryInstant,
        dated: Boolean = false,
    ): String

    fun removed(
        at: StoryInstant,
        dated: Boolean = false,
    ): String
}

@Stable
internal class GroupProjection(
    private val words: GroupWords,
    contacts: List<Contact>,
    private val player: ContactId,
) {
    private val speakers = contacts.associateBy { it.id }

    fun render(
        group: ThreadLabel,
        info: VisibleInfo,
        admins: Set<ContactId>,
    ): GroupInfo? {
        val page = info.page
        if (page.thread != group.id || group.kind != ThreadKind.GROUP) return null
        val pinned =
            page.pinnedEntries.map { entry ->
                InfoLine(words.pin(entry.text), target = InfoTarget(entry.row))
            }
        val members =
            info.members.keys.map { member ->
                val display = label(member)
                val label = if (member in admins) words.admin(display) else display
                InfoLine(label, bookmark = InfoTarget("member:${member.value}"))
            }
        val past =
            info.previous.map { member ->
                val added = member.added
                val dates =
                    if (added == null) {
                        listOf(words.removed)
                    } else {
                        listOf(
                            words.added(added, member.addedDated),
                            words.removed(member.removed, member.removedDated),
                        )
                    }
                InfoLine(label(member.member), dates, InfoTarget(member.row))
            }
        return GroupInfo(
            group,
            words.created(label(page.createdBy), page.createdOn, page.createdDated),
            page.description.takeIf { it.isNotBlank() },
            listOf(InfoSection(words.pins, pinned), InfoSection(words.current, members), InfoSection(words.past, past)),
            HeaderTargets(
                InfoTarget("created"),
                page.description.takeIf { it.isNotBlank() }?.let { InfoTarget("description") },
            ),
        )
    }

    private fun label(member: ContactId): String {
        if (member == player) return words.you
        val contact = speakers[member] ?: return maskedNumber("")
        return if (contact.kind == ContactKind.UNKNOWN_NUMBER) maskedNumber(contact.name) else contact.name
    }
}
