package studio.ui.hub

/** Title page for one selection. The host supplies metadata and stored results in hub order. */
internal class TitleHistory private constructor(val rows: List<Row>, val playSeconds: Long) {
    // A new selection, save revision or profile gets a fresh snapshot, even with equal counts.
    class Snapshot(
        val finishedEpisodes: Int,
        val currentEpisode: Int?,
        val playSeconds: Long,
        val unreadable: Boolean = false,
    )

    data class Episode(val name: String, val storyDate: String?)
    data class Finished(val snapshot: Snapshot, val number: Int, val lastLine: String?)

    sealed interface Row {
        val number: Int
    }

    data class Locked(override val number: Int) : Row
    data class Reached(override val number: Int, val episode: Episode, val inProgress: Boolean) : Row
    data class Done(override val number: Int, val episode: Episode, val notificationLine: String?) : Row
    data class WhatYouDid(val number: Int)

    fun open(shown: Row): WhatYouDid? {
        if (shown !is Done || rows.getOrNull(shown.number - 1) !== shown) return null
        return WhatYouDid(shown.number)
    }

    companion object {
        /** Null leaves the base page in control if progress or any result cannot be trusted. */
        fun from(
            count: Int,
            snapshot: Snapshot,
            episode: (Int) -> Episode,
            result: (Int) -> Finished?,
        ): TitleHistory? {
            val done = snapshot.finishedEpisodes
            val current = snapshot.currentEpisode
            if (snapshot.unreadable || snapshot.playSeconds < 0 || done !in 0..count) return null
            if (current != null && (done == count || current != done + 1)) return null
            val rows = buildList<Row> {
                for (number in 1..count) {
                    when {
                        number <= done -> {
                            val stored = result(number) ?: return null
                            if (stored.snapshot !== snapshot || stored.number != number) return null
                            add(Done(number, episode(number), stored.lastLine?.takeIf { it.isNotBlank() }))
                        }
                        number == done + 1 -> add(Reached(number, episode(number), current != null))
                        else -> add(Locked(number))
                    }
                }
            }
            return TitleHistory(rows, snapshot.playSeconds)
        }
    }
}
