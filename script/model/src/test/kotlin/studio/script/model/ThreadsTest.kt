package studio.script.model

import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.ThreadId
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class ThreadsTest {
    @Test
    fun everyThreadKindUsesTheTitlesWords() {
        val rows = File("src/test/fixtures/thread-names.tsv").readLines()
        assertEquals(ThreadKind.entries.size, rows.size)
        val vocab = Vocab(appNames = setOf("Files"))
        for (row in rows) {
            val (written, kind, title) = row.split('\t')
            val result = ThreadNames.classify(written, vocab)
            assertEquals(ThreadName(ThreadKind.valueOf(kind), title), result.value)
            assertTrue(result.warnings.isEmpty())
        }
    }

    @Test
    fun onlyUnrecognizedKeywordsWarn() {
        val vocab = Vocab(groupPrefix = "CLUB")
        val result = ThreadNames.classify("@ DIFFERENT · X", vocab)
        assertEquals(ThreadName(ThreadKind.CHAT, "DIFFERENT · X"), result.value)
        assertEquals(ProblemCode.SEMANTIC_THREAD_PREFIX_UNKNOWN, result.warnings.single().code)
        assertEquals(Severity.WARNING, result.warnings.single().severity)
        assertEquals(ThreadName(ThreadKind.GROUP, "X"), ThreadNames.classify("CLUB · X", vocab).value)
        assertTrue(ThreadNames.classify("Office · X", vocab).warnings.isEmpty())
        assertEquals(ThreadKind.CHAT, ThreadNames.classify("+?12", vocab).value.kind)
    }

    @Test
    fun writtenNamesIdentifyThreadsAndRetainMembers() {
        val player = Contact(ContactId("player"), "Player", kind = ContactKind.ME)
        val members = mutableListOf(player.id)
        val thread = ThreadDef(ThreadId("desk"), "Desk", ThreadKind.CHAT, "Desk", AppId("chat"), members)
        members.clear()
        val cast = Cast(listOf(player), listOf(thread))
        assertEquals(thread, cast.thread("@ Desk"))
        assertEquals(listOf(player.id), thread.members)
        assertNull(cast.thread("Missing"))
        assertEquals(cast, cast.validate().getOrNull())
    }
}
