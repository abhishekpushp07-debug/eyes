package studio.apps.files.archive

import studio.apps.files.list.FilesList
import studio.engine.vm.Input
import studio.kernel.AssetId
import studio.kernel.Fold
import studio.kernel.StoryDate
import studio.kernel.ThreadId
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.SeedEntry
import java.time.DateTimeException

/** The host supplies a stable revealed inventory for one save and replaces it on every reveal or slot change. */
internal class RevealedArchive private constructor(
    private val active: () -> Boolean,
    private val thread: ThreadId,
    private val entries: List<SeedEntry>,
) {
    private val grouped = ArchiveThread(entries) { it.at.date }

    val days: List<ArchiveDay<StoryDate, SeedEntry>>
        get() = if (active()) grouped.days else emptyList()

    fun search(text: String): List<Long> {
        if (!active()) return emptyList()
        val normalized = Fold.normalize(text)
        if (normalized.isBlank()) return emptyList()
        return entries.filter { normalized in Fold.normalize(it.text) }.map { it.seq }
    }

    /** An answer uses the existing negative sequence, never the message text or a list position. */
    fun answer(
        seq: Long,
        interaction: Int,
    ): Input.Submit? = index(seq)?.let { Input.Submit(interaction, thread, it) }

    fun save(seq: Long): Input.SavePin? = index(seq)?.let { Input.SavePin(thread, it) }

    private fun index(seq: Long): Int? {
        if (!active()) return null
        if (entries.binarySearchBy(seq, selector = SeedEntry::seq) < START) return null
        return seq.toInt()
    }

    companion object {
        private const val START = 0

        fun open(
            file: AssetId,
            visible: () -> FilesList<AssetId, FileDef>,
            history: (ThreadId) -> List<SeedEntry>,
        ): RevealedArchive? {
            val scope = visible()
            val source = scope.find(file)?.source as? FileContent.OldChat ?: return null
            val entries = history(source.id).toList()
            if (visible() !== scope || !entries.validFor(source.id)) return null
            return try {
                RevealedArchive({ visible() === scope }, source.id, entries)
            } catch (_: DateTimeException) {
                null
            }
        }

        /** The global archive can interleave other threads, so a thread's sequences need not be contiguous. */
        private fun List<SeedEntry>.validFor(thread: ThreadId): Boolean {
            var previous: SeedEntry? = null
            for (item in this) {
                if (item.thread != thread || item.seq !in Int.MIN_VALUE.toLong() until START.toLong()) return false
                if (previous != null && (item.seq <= previous.seq || item.at < previous.at)) return false
                previous = item
            }
            return true
        }
    }
}
