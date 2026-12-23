package studio.apps.chat

import studio.apps.chat.list.RowOption
import studio.apps.chat.thread.MembershipKind
import studio.apps.chat.thread.MembershipLine
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
class ChatStringsTest {
    @Test
    fun everyChatKeyHasADefault() {
        val keys =
            LexKeys::class.java.fields
                .filter { it.name.startsWith("CHAT_") }
                .map { it.get(null) as String }
        assertEquals(50, keys.size)
        for (key in keys) {
            val value = Lexicons.defaults.text(key)
            assertTrue(value.isNotBlank())
            assertNotEquals("<$key>", value)
        }
        val words = ChatStrings(Lexicons.defaults)
        assertEquals("1 new message", words.divider(1))
        assertEquals("7 new messages", words.divider(7))
        assertEquals("Search in this chat", words.option(RowOption.SEARCH))
        assertEquals("A, B", words.header.members(listOf("A", "B")))
    }

    @Test
    fun titleControlsGrammarAndArgumentOrder() {
        val overrides = mapOf(LexKeys.CHAT_MEMBER_REMOVED to "{target} ← {actor}")
        val layered = Lexicons.layered(overrides)
        assertTrue(layered.warnings.isEmpty())
        val words = ChatStrings(layered.value)
        assertEquals("B ← A", words.membership.text(MembershipLine(MembershipKind.REMOVED, "A", "B")))
        assertEquals("typing…", words.typing)
        val row = sampleRow(1).copy(unread = 2)
        assertEquals("Contact 1, body, 2 unread", words.row(row, "body"))
    }
}
