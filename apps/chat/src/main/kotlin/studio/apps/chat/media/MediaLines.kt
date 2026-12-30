package studio.apps.chat.media

import androidx.compose.ui.graphics.Color
import studio.apps.chat.ChatStrings
import studio.apps.chat.list.ThreadRowData
import studio.apps.chat.timeline.QuotedLine
import studio.engine.director.RevealedWorld
import studio.engine.query.mediaPreview
import studio.engine.world.Item
import studio.kernel.Lexicon
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ir.OpContext
import studio.ui.phone.media.mediaSender

/** Keep the skin's glyph separate from the text announced by a screen reader. */
internal class WithMediaGlyph<out T>(
    val glyph: String,
    val model: T,
)

/** Bind these projections to one displayed snapshot. A rewind replaces the snapshot and its projections. */
internal class MediaLines(
    private val view: RevealedWorld,
    private val cast: Cast,
    private val words: Lexicon,
) {
    private val kinds by lazy(LazyThreadSafetyMode.NONE) { ChatStrings(words).kinds }

    fun quote(
        thread: ThreadId,
        item: Item,
        accent: Color,
    ): WithMediaGlyph<QuotedLine>? {
        val media = view.mediaPreview(thread, item, words) ?: return null
        val quote = QuotedLine(item.seq.toLong(), sender(thread, item).orEmpty(), media.text, accent)
        return WithMediaGlyph(media.glyph, quote)
    }

    /** Preserve the host's timestamp, badge and receipts. A newer ordinary message ends the search. */
    fun row(base: ThreadRowData): WithMediaGlyph<ThreadRowData>? {
        val thread = base.label.id
        val items = view.items(OpContext.InThread(thread))
        for (index in items.indices.reversed()) {
            val item = items[index]
            val media = view.mediaPreview(thread, item, words)
            if (media != null) {
                val row = base.copy(preview = media.text)
                val decorated = kinds.decorate(row, sender(thread, item))
                return WithMediaGlyph(media.glyph, decorated)
            }
            if (hasOrdinaryPreview(item)) return null
        }
        return null
    }

    private fun sender(
        thread: ThreadId,
        item: Item,
    ): String? {
        val id =
            when (item) {
                is Item.Bubble -> {
                    item.from
                }

                is Item.Pill -> {
                    item.event.fields["who"]
                        ?.let(cast::resolve)
                        ?.id
                }

                else -> {
                    null
                }
            }
        return cast.mediaSender(thread, id)
    }

    private fun hasOrdinaryPreview(item: Item): Boolean =
        when (item) {
            is Item.Bubble, is Item.Deleted -> true
            is Item.Pill -> "label" in item.event.fields || "text" in item.event.fields
            else -> false
        }
}
