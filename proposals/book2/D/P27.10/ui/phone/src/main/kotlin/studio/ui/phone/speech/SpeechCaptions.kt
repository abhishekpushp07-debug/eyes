package studio.ui.phone.speech

import studio.engine.query.RecordingRow
import studio.kernel.ContactId
import kotlin.math.ceil

/** The host supplies only the authorized current line, on Speaking. Elapsed time excludes app pauses. */
internal class SpeakingState(
    val contact: ContactId,
    val text: String,
    val mine: Boolean,
    val durationMs: Long,
    val elapsedMs: () -> Long,
) {
    init {
        require(text.isNotBlank() && durationMs >= 0L)
    }
}

/** Name above body. A static marker has no name and uses the phone's label. */
internal class CaptionLine(val name: String?, val text: String, val alignEnd: Boolean)

/** Prepare on row or speaker changes. Replacement of a live line by its committed row preserves list size. */
internal class CaptionLayout(
    rows: List<RecordingRow>,
    private val speaking: SpeakingState?,
    names: (ContactId?) -> String,
    notificationLabel: String,
) {
    val lines = buildList {
        for (row in rows) {
            if (row.isNotification) add(CaptionLine(null, notificationLabel, false))
            else add(CaptionLine(names(row.speaker), row.text, row.mine))
        }
        if (speaking != null) {
            val name = names(speaking.contact.takeUnless { speaking.mine })
            add(CaptionLine(name, speaking.text, speaking.mine))
        }
    }

    private val meter = speaking?.let { MeterBars(it.contact) }

    // UTF-16 offsets into the original layout, including inter-word spacing. Only the live line moves.
    private val wordEnds = speaking?.text?.let { text ->
        buildList {
            for (i in text.indices) {
                if (!text[i].isWhitespace() && (i == text.lastIndex || text[i + 1].isWhitespace())) {
                    add(i + 1)
                }
            }
        }.toIntArray()
    }

    /** Clip the final body to this exclusive end. Read once during draw and feed the same sample to the bars. */
    inline fun drawLast(reduceMotion: Boolean, bar: (index: Int, count: Int, height: Float) -> Unit): Int {
        if (speaking == null || meter == null || wordEnds == null) return lines.lastOrNull()?.text?.length ?: 0
        val duration = speaking.durationMs
        val still = reduceMotion || duration == 0L
        val elapsed = if (still) duration else speaking.elapsedMs().coerceIn(0L, duration)
        meter.draw(still, { elapsed }, bar)
        if (elapsed == duration) return speaking.text.length
        if (elapsed == 0L) return 0
        val words = elapsed.toDouble() * wordEnds.size / duration
        return wordEnds[ceil(words).toInt() - 1]
    }
}

/** Sample scrollability before appending. After an append even a previously pinned list can scroll. */
internal fun captionScrollTarget(
    oldCount: Int,
    newCount: Int,
    couldScrollForward: Boolean,
): Int? = if (newCount > oldCount && !couldScrollForward) newCount - 1 else null
