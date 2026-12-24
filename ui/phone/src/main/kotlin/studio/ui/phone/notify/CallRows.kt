package studio.ui.phone.notify

import androidx.compose.runtime.Immutable
import studio.engine.world.Item
import studio.kernel.StoryClock
import studio.kernel.ThreadId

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
    val missed: Boolean get() = status is CallStatus.Missed

    val detail: String
        get() =
            when (status) {
                is CallStatus.Missed -> {
                    if (status.count > SINGLE_CALL) "${status.count} missed voice calls" else "Missed voice call"
                }

                CallStatus.Dialing -> {
                    "Calling…"
                }

                is CallStatus.Ended -> {
                    duration(status.durationSeconds.coerceAtLeast(MIN_SECONDS))
                }
            }

    fun pill(target: ThreadId): String? = if (thread == target) "$detail · ${time.format()}" else null

    private fun duration(total: Long): String {
        val minutes = total / SECONDS_PER_MINUTE
        val seconds = (total % SECONDS_PER_MINUTE).toString().padStart(TWO_DIGITS, '0')
        return "$minutes:$seconds"
    }
}

/** Format a revealed event in its owning thread with the same wording and clock as the lock screen. */
public fun Item.Pill.callLabel(thread: ThreadId): String? = callRow(thread, "")?.pill(thread)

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
