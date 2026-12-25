package studio.apps.chat.timeline

import studio.kernel.ContactId
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind

internal sealed interface MessageSpan {
    val start: Int
    val endExclusive: Int

    data class Mention(
        override val start: Int,
        override val endExclusive: Int,
        val member: ContactId,
        val bold: Boolean,
    ) : MessageSpan

    /** No URI, phone intent or click callback is ever attached to this range. */
    data class InertLink(
        override val start: Int,
        override val endExclusive: Int,
        val label: String,
    ) : MessageSpan
}

/** One recogniser per membership snapshot. Offsets use the original String's UTF-16 coordinates. */
internal class Spans(
    members: Map<String, ContactId>,
    private val player: ContactId,
    private val group: Boolean,
    private val linkLabel: String,
) {
    private val aliases = members.filterKeys { it.isNotBlank() }.entries.sortedByDescending { it.key.length }

    fun collect(text: String): List<MessageSpan> =
        buildList {
            var cursor = START
            while (cursor < text.length) {
                val span =
                    when {
                        !boundary(text, cursor - STEP) -> null
                        text[cursor] == '@' -> mention(text, cursor)
                        else -> link(text, cursor)
                    }
                if (span == null) {
                    cursor++
                } else {
                    add(span)
                    cursor = span.endExclusive
                }
            }
        }

    private fun mention(
        text: String,
        index: Int,
    ): MessageSpan.Mention? {
        val at = if (text.getOrNull(index + STEP) == '~') index + PREFIX else index + STEP
        for ((alias, id) in aliases) {
            val end = at + alias.length
            if (text.regionMatches(at, alias, START, alias.length, ignoreCase = true) && boundary(text, end)) {
                return MessageSpan.Mention(index, end, id, group && id == player)
            }
        }
        return null
    }

    private fun link(
        text: String,
        index: Int,
    ): MessageSpan.InertLink? {
        val address = web.matchAt(text, index)?.value
        val raw = address ?: phone.matchAt(text, index)?.value ?: return null
        val visible = raw.trimEnd { it in TRAILING }
        val plainText = if (address == null) date else bareFile
        if (plainText.matches(visible)) return null
        val end = index + visible.length
        return MessageSpan.InertLink(index, end, linkLabel)
    }

    private fun boundary(
        text: String,
        index: Int,
    ): Boolean {
        val c = text.getOrNull(index) ?: return true
        return c != '_' && !c.isLetterOrDigit() && c.category != CharCategory.NON_SPACING_MARK
    }

    private companion object {
        const val START = 0
        const val STEP = 1
        const val PREFIX = 2
        const val TRAILING = ".,;:!?)]}"
        val web =
            Regex(
                """(?i)(?:https?://|www\.)[^\s<>]+|(?:[\w.+-]++@)?(?:[\w-]++\.)+[a-z]{2,}(?!\w)""" +
                    """(?::\d{1,5}(?!\d))?(?:[/?#][^\s<>]*)?""",
            )
        val phone = Regex("""\+?\d(?:[ ().-]{0,3}\d){6,14}(?!\w)""")
        val date = Regex("""(?:\d{1,2}([.-])\d{1,2}\1\d{4}|\d{4}([.-])\d{1,2}\2\d{1,2})""")
        val bareFile = Regex("""(?i)(?!www\.)[\w.-]+\.(?:pdf|docx?|xlsx?|pptx?|txt|csv|jpe?g|png|webp|zip)""")
    }
}

/** The list and bubbles must resolve the same aliases, including names with spaces. */
internal fun ThreadDef.mentionNames(people: Map<ContactId, Contact>): Map<String, ContactId> =
    buildMap {
        for (id in members) {
            val contact = people[id]?.takeUnless { it.kind == ContactKind.UNKNOWN_NUMBER } ?: continue
            addNames(contact)
        }
        // Opening membership can omit the player until a later join event.
        if (kind == ThreadKind.GROUP) {
            people.values.singleOrNull { it.kind == ContactKind.ME }?.let { addNames(it) }
        }
    }

private fun MutableMap<String, ContactId>.addNames(contact: Contact) {
    put(contact.name, contact.id)
    for (alias in contact.aliases) put(alias, contact.id)
}

internal fun List<MessageSpan>.mentions(player: ContactId): Boolean =
    any { it is MessageSpan.Mention && it.member == player && it.bold }
