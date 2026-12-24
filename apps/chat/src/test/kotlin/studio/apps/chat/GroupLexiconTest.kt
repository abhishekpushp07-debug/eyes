package studio.apps.chat

import studio.apps.chat.info.GroupLexicon
import studio.kernel.StoryInstant
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import kotlin.test.Test
import kotlin.test.assertEquals

private const val MIDNIGHT = 0L

internal class GroupLexiconTest {
    @Test
    fun labelsRespectTitleOrderAndTimestamps() {
        val lexicon = Lexicons.layered(mapOf(LexKeys.CHAT_GROUP_CREATED to "{date} / {actor}")).value
        val words = GroupLexicon(lexicon) { it.clock.format() }
        val at = StoryInstant(MIDNIGHT)
        assertEquals("00:00 / You", words.created(words.you, at))
        assertEquals("A · admin", words.admin("A"))
        assertEquals("📌 Text", words.pin("Text"))
        assertEquals("Added 00:00", words.added(at))
        assertEquals("Removed 00:00", words.removed(at))
    }
}
