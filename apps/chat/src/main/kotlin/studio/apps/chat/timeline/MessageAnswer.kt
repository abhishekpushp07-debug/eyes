package studio.apps.chat.timeline

import studio.apps.chat.chatPlayback
import studio.apps.chat.gesture.MessageTarget
import studio.engine.edit.worded
import studio.engine.query.fileAnswers
import studio.engine.query.submitAnswer
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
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
    private val frame: SessionState,
    private val thread: ThreadId,
    private val row: Item.Bubble,
) {
    fun available(): Boolean = current() != null

    fun preview(): String =
        when (val body = row.body) {
            is Body.Text -> body.text
            is Body.Forward -> body.what
            is Body.Doc -> body.name
            is Body.Media -> body.caption.ifBlank { host.lex.text(LexKeys.SEARCH_MEDIA) }
        }

    fun submit(
        target: MessageTarget,
        miss: (SessionState) -> Unit,
    ) {
        if (target.thread != thread || target.seq != row.seq.toLong()) return
        val owner = current() ?: return
        val question = frame.interaction ?: return
        owner.submitAnswer(frame, Input.Submit(question.index, thread, row.seq), miss)
    }

    private fun current(): TitleSession? {
        val owner = host.chatPlayback()?.session ?: return null
        val context = OpContext.InThread(thread)
        if (frame.director.focus != context || owner.fileAnswers(frame)?.message != true) return null
        val rows = frame.view.worded(context)
        val index = rows.binarySearchBy(row.seq) { it.seq }
        return owner.takeIf { rows.getOrNull(index) === row }
    }
}
