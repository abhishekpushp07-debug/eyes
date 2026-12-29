package studio.apps.chat

import studio.apps.chat.media.MailCard
import studio.apps.chat.media.MailCard.Action
import studio.apps.chat.media.MailCard.Line
import studio.apps.chat.media.MailCard.Surface
import studio.script.model.ir.Document

/** Test-only chat adapter. Keep MailCard internal and expose its actual preview and operations. */
public class MailFixture(event: String, file: String) {
    private val card = requireNotNull(MailCard.bind(
        event, file, "desk@example.invalid", "2000-01-01", "Transféré",
        listOf(Line("01. A", "01."), Line(""), Line("(b) B", "(b)"), Line("01. A", "01.")),
    ))
    public val forwarded: String = card.forwarded
    public val sender: String = card.sender
    public val date: String = card.date
    public val preview: List<String> = card.preview
    public val sent: MutableList<List<String>> = mutableListOf()

    public fun open(show: (Document) -> Unit): Unit = card.open(show)
    public fun save(): Boolean = perform(Action.SAVE)
    public fun answer(): Boolean = perform(Action.ANSWER)

    private fun perform(action: Action) = card.perform(Surface.CARD, action) { target, command ->
        sent.add(listOf(target.event, target.file, target.surface.name, command.name))
    }
}
