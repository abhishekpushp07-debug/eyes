package studio.apps.chat.timeline

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

internal enum class SelectionAction { SAVE_EVIDENCE, USE_AS_ANSWER, INFO }

/** A new arrival has no effect on the selected sequence. Only explicit dismissal or leaving the window clears it. */
@Stable
internal class Selection(
    private val tick: () -> Unit,
    private val changed: (Long?) -> Unit = {},
) {
    // A new selection of the same message must not revive a retained menu action.
    class Pick(
        val key: Long?,
    )

    var pick by mutableStateOf(Pick(null))
        private set
    val key: Long? get() = pick.key

    fun longPress(seq: Long) {
        if (key == seq) return
        pick = Pick(seq)
        changed(seq)
        tick()
    }

    fun actions(toolWaiting: Boolean): List<SelectionAction> =
        when {
            key == null -> emptyList()
            toolWaiting -> SelectionAction.entries
            else -> standard
        }

    fun windowChanged(nearby: (Long) -> Boolean) {
        val selected = key ?: return
        if (!nearby(selected)) clear()
    }

    /** true consumes back. A second press may leave the conversation. */
    fun clear(): Boolean {
        if (key == null) return false
        pick = Pick(null)
        changed(null)
        return true
    }

    private companion object {
        val standard = listOf(SelectionAction.SAVE_EVIDENCE, SelectionAction.INFO)
    }
}
