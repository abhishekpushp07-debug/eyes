package studio.ui.phone.shell

/** Status-row content. The host supplies elapsed call time, including between updates. */
internal class CallChip(
    val contact: String,
    val elapsedMs: Long,
    val onTap: () -> Unit,
) {
    fun timeAt(callMs: Long = elapsedMs): String {
        val seconds = maxOf(0L, elapsedMs, callMs) / 1_000L
        return (seconds / 60).toString().padStart(2, '0') + ":" +
            (seconds % 60).toString().padStart(2, '0')
    }
}
