package studio.script.model.ir

import studio.kernel.ContactId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.frozenList
import studio.script.model.frozenMap

/** The director provides only actual events on the chosen path. */
public data class Membership(
    val thread: ThreadId,
    val member: ContactId,
    val at: StoryInstant,
    val seq: Long,
    val joined: Boolean,
)

public class VisibleInfo internal constructor(
    public val page: InfoPage,
    members: Map<ContactId, StoryInstant?>,
    previous: List<PastMember>,
    changes: List<Membership>,
) {
    public val members: Map<ContactId, StoryInstant?> = members.frozenMap()
    public val previous: List<PastMember> = previous.frozenList()
    public val changes: List<Membership> = changes.frozenList()

    public fun target(row: String): InfoTarget? =
        page.target(row, page.visibleFrom)
            ?: previous.find { it.row == row }?.let { InfoTarget(page.thread, row) }
}

/** Initial members may predate the page. Do not infer an earlier join time from a removal event. */
public fun InfoPage.reveal(
    through: Long,
    initial: Map<ContactId, StoryInstant?>,
    events: List<Membership>,
): VisibleInfo? {
    if (through < visibleFrom) return null
    val active = initial.toMutableMap()
    val previous = pastMembers.toMutableList()
    val visible = events.filter { it.thread == thread && it.seq <= through }.sortedBy { it.seq }.distinctBy { it.seq }
    for (event in visible) {
        if (event.joined) {
            if (event.member !in active) active[event.member] = event.at
        } else if (event.member in active) {
            val joined = active.remove(event.member)
            previous.add(PastMember("event-${event.seq}", event.member, joined, event.at))
        }
    }
    return VisibleInfo(this, active, previous, visible)
}
