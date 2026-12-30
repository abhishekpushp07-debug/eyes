package studio.apps.chat.timeline

import studio.apps.chat.chatPlayback
import studio.apps.chat.gesture.MessageTarget
import studio.engine.edit.worded
import studio.engine.query.fileAnswers
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.ui.phone.plugin.AppPluginHost

/** Matching text or sequence numbers in another conversation cannot authorize a reply. */
internal class MessageAnswer(
    private val host: AppPluginHost,
    private val thread: ThreadId,
    private val row: Item.Bubble,
) {
    /** As the story stands now. He may have thought about his yes while it published. */
    fun available(): Boolean {
        val owner = host.chatPlayback()?.session ?: return false
        val now = owner.state.value
        val context = OpContext.InThread(thread)
        if (now.director.focus != context || owner.fileAnswers(now)?.message != true) return false
        val rows = now.view.worded(context)
        return rows.getOrNull(rows.binarySearchBy(row.seq) { it.seq }) == row
    }

    fun preview(): String =
        when (val body = row.body) {
            is Body.Text -> body.text
            is Body.Forward -> body.what
            is Body.Doc -> body.name
            is Body.Media -> body.caption.ifBlank { host.lex.text(LexKeys.SEARCH_MEDIA) }
        }

    fun handIn(
        target: MessageTarget,
        question: Int,
    ): Input.Submit? =
        Input
            .Submit(question, thread, row.seq)
            .takeIf { target == MessageTarget(thread, row.seq.toLong()) && available() }
}
