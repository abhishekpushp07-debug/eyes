package studio.engine.query

import studio.kernel.AssetId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind

private val breaks = Regex("[\\r\\n\\u0085\\u2028\\u2029]+")
private const val NONE = 0

internal fun String.previewLine(): String = breaks.replace(this, " ")

internal enum class ListPreviewKind { TEXT, MEDIA, PILL }

internal enum class ListReceipt { SENT, DELIVERED, READ }

// Ownership is distinct from the receipt, which may not have arrived yet.
@Suppress("LongParameterList")
internal data class ThreadPreview(
    val kind: ListPreviewKind,
    val text: String,
    val sender: String? = null,
    val playerReceipt: ListReceipt? = null,
    val glyph: String? = null,
    val fromPlayer: Boolean = false,
)

/** A null preview represents a revealed narration or action. Media text is resolved by the title lexicon. */
internal data class RevealedActivity(
    val seq: Long,
    val at: StoryInstant?,
    val preview: ThreadPreview?,
    val countsAsUnread: Boolean,
    val dated: Boolean = false,
)

internal data class ThreadSelection(
    val definition: ThreadDef,
    val avatar: AssetId?,
    val activities: List<RevealedActivity>,
    val readThrough: Long,
    val typing: Boolean = false,
)

internal data class ListActivity(
    val seq: Long?,
    val time: String,
    val preview: ThreadPreview?,
    val unread: Int,
    val typing: Boolean,
)

internal data class ThreadRowData(
    val thread: ThreadDef,
    val avatar: AssetId?,
    val activity: ListActivity,
    val at: StoryInstant? = null,
) {
    val id: ThreadId get() = thread.id
}

internal object ThreadRows {
    fun project(
        threads: List<ThreadSelection>,
        now: StoryInstant?,
        unread: (ThreadSelection) -> Int = ::countUnread,
    ): List<ThreadRowData> = threads.mapNotNull { project(it, now, unread) }.sortedByDescending { it.activity.seq }

    private fun countUnread(state: ThreadSelection): Int =
        state.activities.count { it.seq >= NONE && it.countsAsUnread && it.seq > state.readThrough }

    private fun project(
        state: ThreadSelection,
        now: StoryInstant?,
        count: (ThreadSelection) -> Int,
    ): ThreadRowData? {
        val last = state.activities.maxByOrNull { it.seq }
        if (last == null && !state.definition.preexisting) return null
        val time = last?.at
        val stamp =
            when {
                time == null -> ""
                !last.dated && (now == null || time.date == now.date) -> time.clock.format()
                else -> time.date.format()
            }
        val archive = state.definition.kind == ThreadKind.ARCHIVE
        val unread = if (archive) NONE else count(state)
        val latest =
            state.activities
                .asSequence()
                .filter { it.preview != null }
                .maxByOrNull { it.seq }
                ?.preview
        val preview = latest?.copy(text = latest.text.previewLine())
        val activity = ListActivity(last?.seq, stamp, preview, unread, state.typing && !archive)
        return ThreadRowData(state.definition, state.avatar, activity, time)
    }
}
