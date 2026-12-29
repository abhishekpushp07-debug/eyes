package studio.apps.ledger.book

import studio.engine.query.NotebookPage as Archive
import studio.engine.world.EpisodeKey

/** One serial writer. Begin before requesting any readings, even for the same edition. */
internal class NotebookHost {
    private var selected: Visit? = null

    fun withdraw() {
        selected?.withdraw()
        selected = null
    }

    fun begin(): Visit {
        withdraw()
        return Visit().also { selected = it }
    }

    class Visit internal constructor() {
        private var retired = false
        private var requested = false
        private var book: SignedNotebook? = null

        fun withdraw() {
            retired = true
            book?.withdraw()
            book = null
        }

        /** Consume the visit before a callback can reenter. A failed read requires a fresh selection. */
        fun publish(
            key: EpisodeKey,
            originals: List<Archive>,
            live: List<Archive>,
            history: Map<EpisodeKey, () -> List<Archive>?>,
            current: () -> Boolean,
        ): SignedNotebook? {
            if (retired || requested) return null
            requested = true
            val next = SignedNotebook.corrected(key, originals, live, history) {
                !retired && current() && !retired
            }
            book = next
            return next
        }
    }
}
