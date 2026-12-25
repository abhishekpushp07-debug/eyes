package studio.script.model.pack

import studio.kernel.ContactId
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InfoPage
import studio.script.model.ir.InfoTarget
import studio.script.model.ir.PastMember
import studio.script.model.ir.PinnedEntry
import studio.script.model.ir.Target

private const val INITIAL_REVEAL = 0L
private val address = Regex("[a-z0-9]+(-[a-z0-9]+)*")

/** Check only authored rows. Reveal timing belongs to the director, including event-generated rows. */
internal fun EpisodePack.validInfoPages(cast: Cast): Boolean {
    val pages = infoIndex(cast) ?: return false
    return interactions.all { interaction ->
        interaction.options.all { it.targets.haveInfoRows(pages) }
    }
}

private fun EpisodePack.infoIndex(cast: Cast): Map<ThreadId, Set<String>>? {
    if (infoPages.isEmpty()) return emptyMap()
    val contacts = cast.contacts.mapTo(mutableSetOf()) { it.id }
    val registered = pins.mapTo(mutableSetOf()) { it.id }
    val pages = mutableMapOf<ThreadId, Set<String>>()
    for (page in infoPages) {
        // Season resolution can introduce threads outside the title's original cast declaration.
        if (page.thread in pages || ThreadId.of(page.thread.value).getOrNull() == null) return null
        pages[page.thread] = page.checkedRows(contacts, registered) ?: return null
    }
    return pages
}

private fun InfoPage.checkedRows(
    contacts: Set<ContactId>,
    pins: Set<PinId>,
): Set<String>? {
    if (visibleFrom < INITIAL_REVEAL || createdBy !in contacts) return null
    val rows = mutableSetOf("created", "description")
    for (entry in pinnedEntries) {
        if (!rows.register(entry.row) || !entry.valid(pins)) return null
    }
    for (record in pastMembers) {
        if (!rows.register(record.row) || !record.valid(contacts)) return null
    }
    if (description.isBlank()) rows.remove("description")
    return rows
}

private fun PinnedEntry.valid(pins: Set<PinId>): Boolean = text.isNotBlank() && (pin == null || pin in pins)

private fun PastMember.valid(contacts: Set<ContactId>): Boolean =
    member in contacts && (added?.let { it <= removed } ?: !addedDated)

private fun MutableSet<String>.register(row: String): Boolean =
    !row.startsWith("event-") && address.matches(row) && add(row)

private fun List<Target>.haveInfoRows(pages: Map<ThreadId, Set<String>>): Boolean =
    all { target ->
        when (target) {
            is InfoTarget -> target.row in pages[target.thread].orEmpty()
            is Target.Against -> listOf(target.target).haveInfoRows(pages)
            is Target.Sequence -> target.items.haveInfoRows(pages)
            else -> true
        }
    }
