package studio.engine.sitting

import studio.engine.session.SessionState
import studio.engine.vm.searchableText
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.script.model.ir.asItStands

/** A message and the chat it stands in. */
internal class Sent(
    val place: OpContext.InThread,
    val bubble: Item.Bubble,
)

/** Who wrote first what others pass on, as far as he has seen it. Chats of the past count once they are [opened]. */
internal class Forwards(
    frame: SessionState,
    opened: Set<ThreadId>,
) {
    private val written by lazy {
        frame.view.raw.cast.threads
            .filter { it.kind != ThreadKind.ARCHIVE || it.id in opened }
            .map { OpContext.InThread(it.id) }
            .flatMap { place ->
                frame.view
                    .items(place)
                    .filterIsInstance<Item.Bubble>()
                    .map { Sent(place, it) }
            }.filterNot { it.bubble.isPassedOn() }
            .sortedWith(compareBy({ it.bubble.at }, { it.bubble.seq }))
    }

    /** The oldest message that says the same and was not passed on itself. */
    fun first(copy: Item.Bubble): Sent? =
        copy.thing().let { thing -> written.firstOrNull { it.bubble.thing() == thing } }
}

internal fun Item.Bubble.isPassedOn(): Boolean = meta.forwarded || body is Body.Forward

/** What is passed on: the words, or the picture itself, for what stands under it may change on the way. */
internal fun Item.Bubble.thing(): String =
    (body as? Body.Media)
        ?.assets
        .orEmpty()
        .joinToString { it.value }
        .ifEmpty { searchableText().asItStands() }
