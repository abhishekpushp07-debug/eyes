package studio.apps.chat.live

import studio.apps.chat.live.DayBoundaries.Item
import studio.apps.chat.live.DayBoundaries.Opening
import studio.apps.chat.live.DayBoundaries.Position
import studio.kernel.ContactId
import studio.kernel.StoryDate
import studio.kernel.ThreadId

/** One ordinary opening. Replace the entire instance when the authorized route, pack or read snapshot changes. */
internal class ConversationVisit<T>(
    episode: Int,
    thread: ThreadId,
    members: Map<ThreadId, List<ContactId>>,
    firstDay: StoryDate,
    history: List<History<T>>,
    live: List<Item<T>>,
    through: Position? = null,
    allUnreadFit: Boolean = false,
) {
    /** One finished episode supplies either its fitted conversation or its single dated ending. */
    data class History<T>(val episode: Int, val lines: List<Item<T>> = emptyList(), val closed: Item<T>? = null)

    private val opening: Opening<T>? = run {
        val items = mutableListOf<Item<T>>()
        var previous = 0
        for ((prior, lines, closed) in history) {
            if (prior <= previous || prior >= episode || (closed == null) == lines.isEmpty()) return@run null
            for (line in if (closed == null) lines else listOf(closed)) {
                if (line.key.episode != prior) return@run null
                items.add(line.copy(countsAsUnread = false))
            }
            previous = prior
        }
        for (line in live) {
            if (line.key.episode != episode) return@run null
            if (line.countsAsUnread && line.key.seq > 0 &&
                compareValuesBy(line.date, firstDay, StoryDate::year, StoryDate::month, StoryDate::day) < 0
            ) return@run null
            items.add(line)
        }
        DayBoundaries.open(episode, thread, members, items, through, allUnreadFit)
    }

    /** Call under the single writer, including for delayed work. Equal keys do not imply the same visit. */
    fun open(selected: ConversationVisit<T>?): Opening<T>? = opening.takeIf { selected === this }
}
