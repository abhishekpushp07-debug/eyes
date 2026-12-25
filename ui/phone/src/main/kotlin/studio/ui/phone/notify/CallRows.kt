package studio.ui.phone.notify

import androidx.compose.runtime.Immutable
import studio.engine.world.Item
import studio.kernel.Lexicon
import studio.kernel.StoryClock
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.Lexicons

private const val SINGLE_CALL = 1
private const val MIN_SECONDS = 0L
private const val SECONDS_PER_MINUTE = 60
private const val TWO_DIGITS = 2

internal sealed interface CallStatus {
    data class Missed(
        val count: Int,
    ) : CallStatus

    data object Dialing : CallStatus

    data class Ended(
        val durationSeconds: Long,
    ) : CallStatus
}

@Immutable
internal data class CallRow(
    val thread: ThreadId,
    val contact: String,
    val time: StoryClock,
    val status: CallStatus,
) {
    fun detail(words: Lexicon): String =
        when (status) {
            is CallStatus.Missed -> {
                val key = if (status.count > SINGLE_CALL) LexKeys.CALL_MISSED_COUNT else LexKeys.CALL_MISSED
                words.text(key, "count" to status.count.toString())
            }

            CallStatus.Dialing -> {
                words.text(LexKeys.CALL_DIALING)
            }

            is CallStatus.Ended -> {
                duration(status.durationSeconds.coerceAtLeast(MIN_SECONDS))
            }
        }

    fun pill(
        target: ThreadId,
        words: Lexicon,
    ): String? = if (thread == target) "${detail(words)} · ${time.format()}" else null

    private fun duration(total: Long): String {
        val minutes = total / SECONDS_PER_MINUTE
        val seconds = (total % SECONDS_PER_MINUTE).toString().padStart(TWO_DIGITS, '0')
        return "$minutes:$seconds"
    }
}

/** Format a revealed event in its owning thread with the same wording and clock as the lock screen. */
public fun Item.Pill.callLabel(
    thread: ThreadId,
    words: Lexicon = Lexicons.defaults,
): String? = callRow(thread, "")?.pill(thread, words)

internal fun Item.Pill.callRow(
    thread: ThreadId,
    name: String,
): CallRow? {
    val clock = at?.clock ?: return null
    val status =
        when (event.kind) {
            "call.missed" -> {
                CallStatus.Missed(event.fields["n"]?.toIntOrNull()?.coerceAtLeast(SINGLE_CALL) ?: SINGLE_CALL)
            }

            "call.dialing" -> {
                CallStatus.Dialing
            }

            "call.ended" -> {
                CallStatus.Ended(durationSeconds(event.fields["dur"]) ?: return null)
            }

            else -> {
                return null
            }
        }
    return CallRow(thread, name, clock, status)
}

private fun durationSeconds(value: String?): Long? {
    if (value == null || !value.endsWith(" sec")) return null
    val minutes = value.substringBefore(" min ").toIntOrNull() ?: return null
    val seconds = value.substringAfter(" min ").removeSuffix(" sec").toIntOrNull() ?: return null
    return minutes.toLong() * SECONDS_PER_MINUTE + seconds
}
