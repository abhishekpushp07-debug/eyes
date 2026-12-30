package studio.engine.query

import studio.engine.phone.holds
import studio.engine.session.SessionState
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext

/** The pill gives a conversation away. Until it is on the screen there is nothing to open, whoever asks. */
internal fun Watching.seen(pill: Int): Watch.Seen? {
    val fields =
        frame.view
            .pills("watch.seen")
            .firstOrNull { it.seq == pill }
            ?.event
            ?.fields ?: return null
    val reader = rules.firstOrNull { it.id == fields["rule"] }?.reader ?: return null
    val thread =
        frame.view.raw.cast.threads
            .firstOrNull { it.id.value == fields["thread"] && frame.view.holds(OpContext.InThread(it.id)) }
            ?.id ?: return null
    return Watch.Seen(
        thread,
        frame.view.items(OpContext.InThread(thread)),
        windows(thread).filter {
            it.rule.reader ==
                reader
        },
    )
}
