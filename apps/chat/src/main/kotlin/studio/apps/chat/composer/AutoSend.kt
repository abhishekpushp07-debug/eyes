package studio.apps.chat.composer

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

private const val START = 0L
private const val BASE = 0f
private const val FULL = 1f

/** Time comes entirely from the director's active clock. No second wall-clock timer runs in the UI. */
@Stable
internal class AutoSend(
    private val send: () -> Unit,
) {
    private var readyAt by mutableStateOf<Long?>(null)
    private var delayMs by mutableLongStateOf(START)

    fun ready(
        nowMs: Long,
        delay: Long,
        enabled: Boolean,
    ) {
        readyAt = if (enabled) nowMs else null
        delayMs = delay.coerceAtLeast(START)
    }

    fun cancel() {
        readyAt = null
    }

    fun progress(nowMs: Long): Float {
        val start = readyAt ?: return BASE
        if (nowMs < start) return BASE
        if (delayMs == START) return FULL
        return ((nowMs - start).toFloat() / delayMs).coerceIn(BASE, FULL)
    }

    fun advance(nowMs: Long) {
        if (progress(nowMs) >= FULL) sendEarly()
    }

    fun sendEarly() {
        if (readyAt == null) return
        cancel()
        send()
    }
}

internal fun pacedDuration(
    durationMs: Long,
    speed: Float,
): Long {
    val factor = if (speed.isFinite() && speed > BASE) speed else FULL
    return (durationMs.coerceAtLeast(START).toDouble() / factor).toLong()
}

internal fun conversationTap(
    state: ComposerState,
    onControl: Boolean,
    hurry: () -> Unit,
) {
    if (!onControl && state !is ComposerState.Ghost) hurry()
}
