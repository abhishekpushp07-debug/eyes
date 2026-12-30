package studio.apps.chat.gesture

import androidx.compose.runtime.Immutable
import studio.apps.chat.timeline.Selection
import studio.apps.chat.timeline.SelectionAction
import studio.kernel.Lexicon
import studio.kernel.ThreadId
import studio.script.model.LexKeys

@Immutable
internal data class MessageTarget(
    val thread: ThreadId,
    val seq: Long,
)

internal class MessageActions(
    val save: (MessageTarget) -> Boolean,
    val pinCue: () -> Unit,
    val submit: (MessageTarget) -> Unit,
    val info: (MessageTarget) -> Unit,
    val acceptsMessage: () -> Boolean,
)

internal class MessageMenu(
    private val thread: ThreadId,
    private val selection: Selection,
    private val words: Lexicon,
    private val actions: MessageActions,
) {
    fun offered(): List<SelectionAction> = selection.actions(actions.acceptsMessage())

    fun label(action: SelectionAction): String =
        when (action) {
            SelectionAction.SAVE_EVIDENCE -> {
                words.text(
                    LexKeys.LIVE_MENU_SAVE,
                    "evidence" to words.text(LexKeys.EVIDENCE_TITLE),
                )
            }

            SelectionAction.USE_AS_ANSWER -> {
                words.text(LexKeys.LIVE_MENU_USE)
            }

            SelectionAction.INFO -> {
                words.text(LexKeys.LIVE_MENU_INFO)
            }
        }

    fun canChoose(
        key: Long,
        action: SelectionAction,
    ): Boolean = key == selection.key && action in offered()

    /** He has been asked already. When the story takes nothing at this moment, his yes waits, it is not refused. */
    fun handIn(key: Long) {
        if (key != selection.key) return
        selection.clear()
        actions.submit(MessageTarget(thread, key))
    }

    fun choose(
        key: Long,
        action: SelectionAction,
    ): Boolean {
        if (!canChoose(key, action)) return false
        val target = MessageTarget(thread, key)
        selection.clear()
        when (action) {
            SelectionAction.SAVE_EVIDENCE -> if (actions.save(target)) actions.pinCue()
            SelectionAction.USE_AS_ANSWER -> actions.submit(target)
            SelectionAction.INFO -> actions.info(target)
        }
        return true
    }
}
