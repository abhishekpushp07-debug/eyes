package studio.apps.chat.media

import studio.script.model.ir.DocMeta
import studio.script.model.ir.Document
import studio.script.model.ir.FileId
import studio.script.model.ir.Page
import studio.script.model.ir.Para

/** The typed email branch supplies exact source lines and the literal list tokens identified by its binder. */
internal class MailCard private constructor(
    val event: String,
    val sender: String,
    val date: String,
    val forwarded: String,
    val preview: List<String>,
    private val document: Document,
) {
    data class Line(val source: String, val number: String? = null)
    enum class Surface { CARD, DOCUMENT }
    enum class Action { SAVE, ANSWER }
    data class Target(val event: String, val file: FileId, val surface: Surface)

    val bubbleTail = false

    fun matchesAddress(query: String): Boolean = query.isNotBlank() && sender.contains(query.trim(), ignoreCase = true)

    fun open(show: (Document) -> Unit) = show(document)

    /** The active viewer checks eligibility and attempt lifetime at dispatch on either surface. */
    fun perform(surface: Surface, action: Action, dispatch: (Target, Action) -> Boolean): Boolean =
        dispatch(Target(event, document.id, surface), action)

    companion object {
        /** A malformed event stays with the original pill renderer. Never infer or repair a number. */
        fun bind(
            event: String,
            file: FileId,
            sender: String,
            date: String,
            forwarded: String,
            body: List<Line>,
        ): MailCard? {
            if (event.isBlank() || file.isBlank() || sender.isBlank() || date.isBlank() || forwarded.isBlank()) {
                return null
            }
            val blocks = body.map { (source, number) ->
                if ('\n' in source || '\r' in source) return null
                if (number != null && (number.isBlank() || number == "auto" || !source.startsWith(number))) return null
                Para(listOf(source.drop(number?.length ?: 0)), number)
            }
            val document = Document(file, "mail", listOf(Page(blocks)), DocMeta(sender = sender, received = date))
            return MailCard(event, sender, date, forwarded, body.take(2).map { it.source }, document)
        }
    }
}
