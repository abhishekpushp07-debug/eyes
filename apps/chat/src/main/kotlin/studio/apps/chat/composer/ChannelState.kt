package studio.apps.chat.composer

import studio.engine.query.Watch
import studio.engine.session.SessionState
import studio.kernel.Lexicon
import studio.kernel.ThreadId
import studio.script.model.ir.Target
import studio.script.model.words.P53Words

private const val HERE = 1
private const val NONE = 0

/** The writer's words stand in the composer of one of the conversations they can go to. [others] is how many more ways there are. */
internal data class ChannelField(
    val words: String,
    val here: Target.Thread,
    val others: Int,
)

/** Null when these words cannot be sent from [thread]: then the question is asked on the sheet alone. */
internal fun SessionState.channelField(thread: ThreadId): ChannelField? {
    val channel = Watch.channel(this) ?: return null
    val here = Target.Thread(thread)
    if (here !in channel.ways) return null
    return ChannelField(channel.words, here, channel.ways.size - HERE)
}

/** What is spoken instead of "Send". The other button is not there when nothing stands behind it. */
internal fun ChannelField.send(
    lexicon: Lexicon,
    name: String,
): String = lexicon.text(P53Words.SEND_HERE, "name" to name)

internal fun ChannelField.another(lexicon: Lexicon): String? =
    if (others > NONE) lexicon.text(P53Words.SEND_ANOTHER, "count" to "$others") else null

/** The words are sent and wait here only for the story. The director types nobody's message a second time. */
internal fun SessionState.sentTo(thread: ThreadId): ComposerState.Ready? =
    Watch.onTheWay(this)?.takeIf { it.thread == thread }?.let { ComposerState.Ready(it.words) }
