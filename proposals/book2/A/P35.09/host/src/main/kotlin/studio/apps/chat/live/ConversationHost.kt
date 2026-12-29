package studio.apps.chat.live

import studio.apps.chat.live.ConversationVisit.History
import studio.apps.chat.live.DayBoundaries.Item
import studio.apps.chat.live.DayBoundaries.Opening
import studio.apps.chat.live.DayBoundaries.Position
import studio.engine.session.Intent
import studio.kernel.ContactId
import studio.kernel.StoryDate
import studio.kernel.ThreadId

/** One ordinary thread slot, owned by the session writer. A replacement always retires the previous handle. */
internal class ConversationHost<T> {
    private var selected: Visit? = null

    inner class Visit internal constructor(
        private val playback: Long,
        private val episode: Int,
        private val thread: ThreadId,
        private val through: Int,
        private val opening: Opening<T>,
    ) {
        fun view(currentPlayback: Long): Opening<T>? =
            opening.takeIf { selected === this && currentPlayback == playback }

        /** Only after dwell. The engine checks focus, monotonicity and reveal again at delivery. */
        fun read(currentPlayback: Long, key: Position): Intent.Read? {
            val rows = view(currentPlayback)?.items ?: return null
            if (key.episode != episode || key.seq <= through || key.seq > Int.MAX_VALUE) return null
            if (rows.binarySearchBy(key) { it.key } < 0) return null
            return Intent.Read(thread, key.seq.toInt(), playback)
        }

        fun leave() {
            if (selected === this) selected = null
        }
    }

    /** Use the read map and revealed incoming index from the very same session publication. */
    fun replace(
        playback: Long,
        episode: Int,
        thread: ThreadId,
        members: Map<ThreadId, List<ContactId>>,
        firstDay: StoryDate,
        history: List<History<T>>,
        live: List<Item<T>>,
        readThrough: Map<ThreadId, Int>,
        incoming: Map<ThreadId, List<Int>>,
        allUnreadFit: Boolean = false,
    ): Visit? {
        selected = null
        val roster = members[thread] ?: return null
        if (roster.toSet().size != roster.size) return null
        val through = readThrough[thread] ?: 0
        if (through < 0) return null
        val ids = incoming[thread] ?: if (live.isEmpty()) emptyList() else return null
        var index = 0
        var foundMark = through == 0
        val rows = live.map { line ->
            val seq = line.key.seq
            if (seq !in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) return null
            if (seq == through.toLong()) foundMark = true
            val received = seq > 0 && ids.getOrNull(index)?.toLong() == seq
            if (received) index++
            line.copy(countsAsUnread = received)
        }
        if (!foundMark || index != ids.size) return null
        val visit = ConversationVisit(
            episode, thread, members, firstDay, history, rows, Position(episode, through), allUnreadFit,
        )
        val opening = visit.open(visit) ?: return null
        return Visit(playback, episode, thread, through, opening).also { selected = it }
    }
}
