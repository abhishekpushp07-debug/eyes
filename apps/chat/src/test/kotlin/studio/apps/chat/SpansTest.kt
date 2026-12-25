package studio.apps.chat

import studio.apps.chat.timeline.MessageSpan
import studio.apps.chat.timeline.Spans
import studio.apps.chat.timeline.mentionNames
import studio.apps.chat.timeline.mentions
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// The asserted endpoints are UTF-16 offsets in the synthetic messages.
@Suppress("MagicNumber")
class SpansTest {
    private val player = ContactId("player")
    private val other = ContactId("other")
    private val members = mapOf("Ari" to player, "Ari Lee" to other)
    private val parser = Spans(members, player, true, "link, not available")

    @Test
    fun laterPlayerIsMentionedInGroupsWithoutAddingUnrelatedContacts() {
        val me = Contact(player, "Ari", listOf("Ari Lee"), ContactKind.ME)
        val peer = Contact(other, "Kay")
        val guest = Contact(ContactId("later"), "Sam", listOf("Sunny"))
        val people = listOf(me, peer, guest).associateBy { it.id }

        fun thread(kind: ThreadKind) = ThreadDef(ThreadId("room"), "Room", kind, "Room", AppId("chat"), listOf(other))

        val group = thread(ThreadKind.GROUP)
        val names = group.mentionNames(people)
        assertEquals(mapOf("Kay" to other, "Ari" to player, "Ari Lee" to player), names)
        val recognizer = Spans(names, player, true, "disabled")
        assertTrue(recognizer.collect("@Ari Lee").mentions(player))
        assertEquals(listOf(other), group.members)
        assertEquals(mapOf("Kay" to other), thread(ThreadKind.CHAT).mentionNames(people))
    }

    @Test
    fun groupPlayerAliasAndLongestExactName() {
        assertEquals(MessageSpan.Mention(0, 4, player, true), parser.collect("@Ari hello").single())
        assertEquals(MessageSpan.Mention(3, 12, other, false), parser.collect("🙂 @~Ari Lee.").single())
        assertTrue(parser.collect("@ @Ariel @~ @Unknown").isEmpty())
        val direct = Spans(members, player, false, "unavailable")
        assertFalse((direct.collect("@ari").single() as MessageSpan.Mention).bold)
    }

    @Test
    fun linksHaveOnlyAnUnavailableLabelAndNeverContainNestedMentions() {
        val expected = listOf("guest@Ari.test", "+1 (202) 555-0140", "https://example.test/@Ari", "example.test")
        val text = expected.joinToString(", ") + "."
        val spans = parser.collect(text).map { it as MessageSpan.InertLink }
        assertEquals(expected, spans.map { text.substring(it.start, it.endExclusive) })
        assertTrue(spans.all { it.label == "link, not available" })
        assertTrue(parser.collect("2024 @").isEmpty())
    }

    @Test
    fun calendarDatesAndBareFilenamesStayPlainText() {
        assertTrue(parser.collect("Dates: 29.02.2024 and 2026-08-09.").isEmpty())
        assertTrue(parser.collect("Attachments: 3.pdf and report.FINAL.PDF").isEmpty())
        val links = listOf("202-555-0140", "https://example.test/3.pdf", "www.example.zip")
        val text = links.joinToString(", ")
        assertEquals(links, parser.collect(text).map { text.substring(it.start, it.endExclusive) })
    }

    @Test
    fun aliasesInBareWebAddressesStayInsideTheInertLink() {
        val addresses = listOf("example.test?to=@Ari", "example.test#@Ari", "example.test:8080/@Ari")
        for (address in addresses) {
            val text = "$address, @Ari"
            assertEquals(
                listOf(
                    MessageSpan.InertLink(0, address.length, "link, not available"),
                    MessageSpan.Mention(address.length + 2, text.length, player, true),
                ),
                parser.collect(text),
            )
        }
    }
}
