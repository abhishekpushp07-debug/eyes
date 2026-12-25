package studio.script.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

private const val LIVE_KEYS = 28

internal class LiveLexiconTest {
    @Test
    fun everyLiveControlAndAnnouncementHasAnOverridableDefault() {
        val keys =
            LexKeys::class.java.fields
                .filter { it.name.startsWith("LIVE_") }
                .map { it.get(null) as String }
        assertEquals(LIVE_KEYS, keys.distinct().size)
        assertEquals("Add", Lexicons.defaults.text(LexKeys.LIVE_ADD))
        assertEquals("Block", Lexicons.defaults.text(LexKeys.LIVE_BLOCK))
        for (key in keys) {
            val value = Lexicons.defaults.text(key)
            assertTrue(value.isNotBlank())
            assertNotEquals("<$key>", value)
        }
        assertTrue(Lexicons.layered(keys.associateWith { "Translation" }).warnings.isEmpty())
        val deleted = Lexicons.defaults.text(LexKeys.LIVE_DRAFT_DELETED, "body" to "Draft")
        assertEquals("Typed, then deleted, Draft", deleted)
        assertEquals("Dismiss quote", Lexicons.defaults.text(LexKeys.LIVE_QUOTE_DISMISS))
        val timed = Lexicons.defaults.text(LexKeys.LIVE_DRAFT_DELETED_AT, "draft" to deleted, "time" to "01:12")
        assertEquals("Typed, then deleted, Draft · 01:12", timed)
        val pair = Lexicons.defaults.text(LexKeys.LIVE_TYPING_PAIR, "first" to "A", "second" to "B")
        assertEquals("A and B are typing…", pair)
    }

    @Test
    fun delayedTimesAndSpokenBodiesUseTheTitleOrder() {
        val words =
            Lexicons
                .layered(
                    mapOf(
                        LexKeys.LIVE_DELAYED to "{sent} ← {typed} ({count})",
                        LexKeys.LIVE_ANNOUNCE to "{body} / {sender}",
                    ),
                ).value
        val delayed = words.text(LexKeys.LIVE_DELAYED, "count" to "2", "typed" to "23:59", "sent" to "00:01")
        assertEquals("00:01 ← 23:59 (2)", delayed)
        assertEquals("Hi / A", words.text(LexKeys.LIVE_ANNOUNCE, "sender" to "A", "body" to "Hi"))
    }
}
