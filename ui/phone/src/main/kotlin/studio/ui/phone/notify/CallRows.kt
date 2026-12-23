package studio.ui.phone.notify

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
