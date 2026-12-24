package studio.apps.chat.timeline

import studio.kernel.ContactId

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
        val raw = web.matchAt(text, index)?.value ?: phone.matchAt(text, index)?.value ?: return null
        val visible = raw.trimEnd { it in TRAILING }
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
    }
}
