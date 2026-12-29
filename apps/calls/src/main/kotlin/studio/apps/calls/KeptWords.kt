package studio.apps.calls

import androidx.compose.runtime.Immutable
import studio.engine.query.CallLog
import studio.engine.session.HistoryItem
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.SpeechProfile
import studio.script.model.ir.Body

/** A line of a call that was kept. [seq] is its number in the episode, as a pin knows it. It began at [atSec]. */
@Immutable
internal data class KeptLine(
    val seq: Int,
    val text: String,
    val mine: Boolean,
    val atSec: Int,
)

/**
 * The words of this call from its first to its last, each at the second at which it was said. Speech is laid out over
 * the written length, as the clock of the call did it. A call that nobody kept has none.
 */
internal fun CallLog.Entry.words(
    rows: List<HistoryItem>,
    me: ContactId,
    speech: SpeechProfile = SpeechProfile(),
): List<KeptLine> {
    if (kept == null) return emptyList()
    val said =
        rows
            .filter { it.episode == episode && it.item.seq in this.rows }
            .mapNotNull { row ->
                (row.item as? Item.Bubble)?.let { line ->
                    (line.body as? Body.Text)?.let {
                        line to
                            it.text
                    }
                }
            }
    val lengths = said.map { (_, text) -> speech.durationMs(text) }
    val all = lengths.sum().coerceAtLeast(SHORTEST)
    val total = seconds?.times(SECOND_MS) ?: all
    val begins = lengths.runningFold(NOTHING, Long::plus)
    return said.mapIndexed { index, (line, text) ->
        KeptLine(line.seq, text, line.from == me, (total * begins[index] / all / SECOND_MS).toInt())
    }
}

/** The call that a pin or a link means: the one with line [at] of this [episode], or else the last one that was kept. */
internal fun CallLog.kept(
    thread: ThreadId,
    episode: Int,
    at: Int?,
): CallLog.Entry? {
    val calls = calls.filter { it.kept == thread }
    return calls.firstOrNull { it.episode == episode && at != null && at in it.rows } ?: calls.lastOrNull()
}

/** 0:09, 1:06, 12:40. An hour stays in minutes, as a phone counts a call. */
internal fun clock(seconds: Int): String =
    "${seconds / MINUTE_SEC}:${(seconds % MINUTE_SEC).toString().padStart(TWO, '0')}"

private const val SECOND_MS = 1_000L
private const val SHORTEST = 1L
private const val NOTHING = 0L
private const val MINUTE_SEC = 60
private const val TWO = 2
