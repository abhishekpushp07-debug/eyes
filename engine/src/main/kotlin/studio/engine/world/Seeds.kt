package studio.engine.world

import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentMap
import kotlinx.collections.immutable.toPersistentSet
import studio.engine.query.ListPreviewKind
import studio.engine.query.RevealedActivity
import studio.engine.query.ThreadPreview
import studio.kernel.Fold
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.SeedEntry
import studio.script.model.ir.SeedHistory
import studio.script.model.pack.TitlePack

private const val NONE = 0

/** Read-only history. Seeding has no clock or event sink and cannot emit an arrival. */
internal class Seeds private constructor(
    history: SeedHistory,
) {
    private val byThread = history.entries.groupBy { it.thread }
    private val earlier = history.earlier

    fun earlierCount(thread: ThreadId): Int = earlier.getOrDefault(thread, NONE).coerceAtLeast(NONE)

    fun entries(thread: ThreadId): List<SeedEntry> = byThread[thread].orEmpty()

    fun anchor(
        thread: ThreadId,
        seq: Long,
    ): SeedEntry? {
        val rows = entries(thread)
        return rows.getOrNull(rows.binarySearchBy(seq) { it.seq })
    }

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
        ): Seeds = inherited ?: Seeds(history.ordered())

        fun from(title: TitlePack): Seeds? = title.seeds?.takeIf { it.validFor(title.cast) }?.let(::Seeds)
    }
}

// Standalone search may receive unordered input. Never let duplicate keys replace an earlier row.
private fun SeedHistory.ordered(): SeedHistory {
    val sorted = entries.sortedBy { it.seq }
    return SeedHistory(if (sorted.validOrder()) sorted else emptyList(), earlier)
}

// A compiler-produced history is globally ordered, with contiguous IDs from -size through -1.
// Validate before narrowing Long to Int so malformed input cannot alias live rows or date dividers.
private fun List<SeedEntry>.validOrder(): Boolean {
    for ((index, entry) in withIndex()) {
        if (entry.seq != index.toLong() - size) return false
        if (index > NONE && entry.at < get(index.dec()).at) return false
    }
    return true
}

private fun SeedHistory.validFor(cast: Cast): Boolean {
    if (!entries.validOrder()) return false
    val contacts = cast.contacts.mapTo(mutableSetOf()) { it.id }
    val threads = cast.threads.associateBy { it.id }
    if (earlier.any { (id, count) -> count <= NONE || threads[id]?.preexisting != true }) return false
    for (entry in entries) {
        val thread = threads[entry.thread] ?: return false
        if (!thread.preexisting && thread.kind != ThreadKind.ARCHIVE) return false
        if (entry.sender !in contacts || entry.text.isBlank()) return false
    }
    return true
}

/** Rebuild the immutable title prefix once per episode. Carry holds decisions, never live rows. */
internal fun TitlePack.startingThreads(now: Cast = cast): PersistentMap<ThreadId, ThreadState> {
    val history = Seeds.from(this)
    return buildMap {
        for ((thread, known) in cast.threads.zip(now.threads)) {
            val entries = history?.entries(thread.id).orEmpty()
            if (!thread.preexisting && entries.isEmpty()) continue
            val items = entries.map { Item.Bubble(it.seq.toInt(), it.at, it.sender, Body.Text(it.text)) }
            put(thread.id, ThreadState(items.toPersistentList(), known.members.toPersistentSet()))
        }
    }.toPersistentMap()
}
