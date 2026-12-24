package studio.engine.search

import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.script.model.ir.Body

/** Only display text explicitly acknowledged by the renderer. Bind it to one immutable item instance. */
internal class DisplayedText private constructor(
    val context: Ctx,
    val source: Item,
    val field: SearchField,
    val text: String,
) {
    companion object {
        fun narration(
            context: Ctx,
            row: Item.Narration,
            shownBeats: Int,
        ): DisplayedText? {
            if (shownBeats !in FIRST_BEAT..row.beats.size) return null
            return DisplayedText(context, row, SearchField.NARRATION, row.beats.take(shownBeats).joinToString(" "))
        }

        fun transcript(
            context: Ctx,
            row: Item.Bubble,
        ): DisplayedText? {
            val text = (row.body as? Body.Media)?.transcript ?: return null
            return DisplayedText(context, row, SearchField.TRANSCRIPT, text)
        }

        fun pill(
            context: Ctx,
            row: Item.Pill,
            label: String,
        ): DisplayedText = DisplayedText(context, row, SearchField.PILL, label)

        fun pin(
            context: Ctx,
            row: Item.PinDrop,
            title: String,
            description: String,
        ): List<DisplayedText> =
            listOf(
                DisplayedText(context, row, SearchField.PIN_TITLE, title),
                DisplayedText(context, row, SearchField.PIN_DESCRIPTION, description),
            )

        private const val FIRST_BEAT = 1
    }
}
