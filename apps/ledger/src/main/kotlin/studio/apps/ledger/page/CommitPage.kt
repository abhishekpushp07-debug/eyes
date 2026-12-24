package studio.apps.ledger.page

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Owned by a single page. Cancel on pointer exit, release, or leaving the page. */
@Stable
internal class CommitPage(
    private val draft: FillState,
    private val submit: (List<String>) -> Unit,
) {
    private data class Hold(
        val startMs: Long,
        val values: List<String?>,
    )

    private var hold: Hold? = null
    var signed by mutableStateOf<List<String>?>(null)
        private set
    val canSign: Boolean
        get() = signed == null && draft.values.isNotEmpty() && null !in draft.values

    fun press(nowMs: Long) {
        if (canSign && hold == null) hold = Hold(nowMs, draft.values)
    }

    fun cancel() {
        hold = null
    }

    fun advance(nowMs: Long) {
        val current = hold ?: return
        if (current.values !== draft.values || !canSign || nowMs < current.startMs) {
            cancel()
        } else if (nowMs - current.startMs >= HOLD_MS) {
            val words = current.values.requireNoNulls()
            cancel()
            signed = words
            submit(words)
        }
    }

    companion object {
        const val HOLD_MS = 600L
    }
}
