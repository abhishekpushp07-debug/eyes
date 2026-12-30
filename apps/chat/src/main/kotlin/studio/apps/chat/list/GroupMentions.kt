package studio.apps.chat.list

import studio.apps.chat.chatPlayback
import studio.apps.chat.timeline.Spans
import studio.apps.chat.timeline.mentionNames
import studio.apps.chat.timeline.mentions
import studio.engine.edit.worded
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.ui.phone.plugin.AppPluginHost

private const val BEFORE_LIVE_MESSAGES = 0

/** Resolve mentions only in unread, revealed incoming text. The row preview can be a later message. */
internal class GroupMentions(
    private val host: AppPluginHost,
) {
    private val people =
        host.title.cast.contacts
            .associateBy { it.id }
    private val me = people.values.singleOrNull { it.kind == ContactKind.ME }
    private val recognizers = mutableMapOf<ThreadId, Spans>()

    fun player(thread: ThreadId): String? {
        val player = me ?: return null
        val active = host.chatPlayback() ?: return null
        val frame = active.session.state.value
        if (!active.owns(frame)) return null
        val read = frame.readThrough[thread] ?: BEFORE_LIVE_MESSAGES
        val rows = frame.view.worded(OpContext.InThread(thread))
        for (index in rows.indices.reversed()) {
            val item = rows[index]
            if (item.seq <= read) break
            if (item.addresses(thread, player.id)) return player.name
        }
        return null
    }

    private fun Item.addresses(
        thread: ThreadId,
        player: ContactId,
    ): Boolean {
        if (this !is Item.Bubble || from == player) return false
        val text = (body as? Body.Text)?.text ?: return false
        if ('@' !in text) return false
        val spans =
            recognizers.getOrPut(thread) {
                val group =
                    host.title.cast.threads
                        .single { it.id == thread }
                Spans(group.mentionNames(people), player, true, host.lex.text(LexKeys.CHAT_LINK_DISABLED))
            }
        return spans.collect(text).mentions(player)
    }
}
