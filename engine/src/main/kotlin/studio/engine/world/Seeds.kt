package studio.engine.world

import studio.engine.query.ListPreviewKind
import studio.engine.query.RevealedActivity
import studio.engine.query.ThreadPreview
import studio.kernel.Fold
import studio.kernel.ThreadId
import studio.script.model.ir.SeedEntry
import studio.script.model.ir.SeedHistory

private const val START = 0L
private const val NONE = 0

/** Read-only history. Seeding has no clock or event sink and cannot emit an arrival. */
internal class Seeds private constructor(
    history: SeedHistory,
) {
    private val bySequence = history.entries.filter { it.seq < START }.associateBy { it.seq }
    private val byThread = bySequence.values.sortedBy { it.seq }.groupBy { it.thread }
    private val earlier = history.earlier

    fun earlierCount(thread: ThreadId): Int = earlier.getOrDefault(thread, NONE).coerceAtLeast(NONE)

    fun entries(thread: ThreadId): List<SeedEntry> = byThread[thread].orEmpty()

    fun anchor(
        thread: ThreadId,
        seq: Long,
    ): SeedEntry? = bySequence[seq]?.takeIf { it.thread == thread }

    fun search(
        thread: ThreadId,
        query: String,
    ): List<SeedEntry> {
        val key = Fold.normalize(query)
        if (key.isEmpty()) return emptyList()
        return entries(thread).filter { key in Fold.normalize(it.text) }
    }

    fun activities(thread: ThreadId): List<RevealedActivity> =
        entries(thread).map {
            val text = ThreadPreview(ListPreviewKind.TEXT, it.text)
            RevealedActivity(it.seq, it.at, text, countsAsUnread = false)
        }

    companion object {
        fun start(
            history: SeedHistory,
            inherited: Seeds? = null,
        ): Seeds = inherited ?: Seeds(history)
    }
}
