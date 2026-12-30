package studio.apps.chat

import studio.apps.chat.list.RowOption
import studio.kernel.ContactId
import studio.kernel.StoryDate
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.Words
import studio.script.model.ir.SysEvent
import studio.script.model.membershipText
import studio.script.model.words.P53Words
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
        assertEquals(57, keys.size)
        assertEquals(keys.size, keys.toSet().size, "Chat keys must be unique")
        assertEquals("Latest messages", ChatStrings(Lexicons.defaults).latest)
        assertEquals("Removed", Lexicons.defaults.text(LexKeys.CHAT_REMOVED))
        assertEquals("Link, not available", Lexicons.defaults.text(LexKeys.CHAT_LINK_DISABLED))
        assertEquals("Conversation options", Lexicons.defaults.text(LexKeys.CHAT_MORE))
        assertEquals("Earlier message", Lexicons.defaults.text(LexKeys.CHAT_EARLIER_MESSAGE))
        assertEquals("Today", Lexicons.defaults.text(LexKeys.CHAT_TODAY))
        assertEquals("Yesterday", Lexicons.defaults.text(LexKeys.CHAT_YESTERDAY))
        for (key in keys) {
            val value = Lexicons.defaults.text(key)
            assertTrue(value.isNotBlank())
            assertNotEquals("<$key>", value)
        }
        val words = ChatStrings(Lexicons.defaults)
        val start = StoryDate(2028, 1, 1)
        assertEquals("Today", words.dateLabel(start, start))
        assertEquals("Yesterday", words.dateLabel(StoryDate(2027, 12, 31), start))
        assertEquals(start.format(), words.dateLabel(start, null))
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
        val cast = Cast(listOf(Contact(ContactId("a"), "A"), Contact(ContactId("b"), "B")))
        val event = SysEvent("group.removed", mapOf("actor" to "A", "target" to "B"))
        assertEquals("B ← A", cast.membershipText(event, layered.value))
        assertEquals("typing…", words.typing)
        val row = sampleRow(1).copy(unread = 2)
        assertEquals("Contact 1, body, 2 unread", words.row(row, "body"))
    }

    /** What waits for him is no message, so no number is said. One that is there comes first. */
    @Test
    fun aRowThatWaitsForHimSaysSoInEachLanguage() {
        val waits = sampleRow(1).copy(unread = 0, waits = true)
        val chosen = Words.of("hi-Latn").text(P53Words.ROW_WAITS).substringAfterLast("}, ")
        val said =
            mapOf(
                "en" to "Contact 1, Hi, waiting for you",
                "hi-Latn" to "Contact 1, Hi, $chosen",
                "hi" to "Contact 1, Hi, आपका इंतज़ार है",
            )
        for ((language, line) in said) assertEquals(line, ChatStrings(Words.of(language)).row(waits, "Hi"))
        assertEquals("Contact 1, Hi, 2 unread", ChatStrings(Words.of("en")).row(waits.copy(unread = 2), "Hi"))
    }
}
