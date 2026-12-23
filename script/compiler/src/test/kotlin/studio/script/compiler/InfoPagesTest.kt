package studio.script.compiler

import kotlinx.serialization.json.Json
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.PinId
import studio.kernel.ProblemCode
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.compiler.bind.InfoPages
import studio.script.model.CanonicalJson
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.InfoPage
import studio.script.model.ir.InfoTarget
import studio.script.model.ir.Membership
import studio.script.model.ir.reveal
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Dates and sequence positions are fixed points on a synthetic timeline.
@Suppress("MagicNumber")
internal class InfoPagesTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val thread = ThreadId("room")
    private val author = ContactId("a")
    private val returning = ContactId("b")
    private val cast =
        Cast(
            listOf(Contact(author, "A"), Contact(returning, "B"), Contact(ContactId("c"), "C")),
            listOf(ThreadDef(thread, "Room", ThreadKind.GROUP, "Room", AppId("inbox"))),
        )
    private val pages = InfoPages(cast, mapOf(PinId("P1") to "Schedule"))
    private val source =
        """
        [[info]]
        thread = "room"
        createdBy = "a"
        createdOn = "1 Feb 2025"
        description = "Group"
        visibleFrom = 4
        pinnedEntries = [
          { row = "one", text = "Schedule", pin = "P1" },
          { row = "two", text = "Rules" },
        ]
        pastMembers = [
          { row = "past-b", member = "b", added = "2 Feb 2025", removed = "3 Feb 2025 · 14:19" },
          { row = "past-c", member = "c", added = "4 Feb 2025", removed = "5 Feb 2025" },
        ]
        """.trimIndent()

    private fun read(value: String = source) = pages.read(Files.writeString(temp.newFile().toPath(), value))

    @Test
    fun authoredStampsAndStableTargetsSurviveCanonicalEncoding() {
        val page = assertNotNull(read().getOrNull()?.get(thread))
        assertEquals(author, page.createdBy)
        assertEquals("1 Feb 2025", page.createdOn.date.format())
        assertEquals(2, page.pinnedEntries.size)
        assertEquals(2, page.pastMembers.size)
        assertEquals(
            "14:19",
            page.pastMembers
                .first()
                .removed.clock
                .format(),
        )
        assertTrue(page.pastMembers.all { it.added < it.removed })
        for (row in listOf("created", "description", "one", "two", "past-b", "past-c")) {
            assertNull(page.target(row, 3))
            assertEquals(InfoTarget(thread, row), page.target(row, 4))
        }
        assertNull(page.target("missing", 4))
        val bytes = CanonicalJson.encode(InfoPage.serializer(), page)
        assertEquals(page, Json.decodeFromString<InfoPage>(bytes.decodeToString()))
    }

    @Test
    fun additionsAndRemovalsAreVisibleOnlyOnTheirOwnThreadAfterReveal() {
        val page = assertNotNull(read().getOrNull()?.get(thread))
        val add = Membership(thread, returning, StoryInstant(100), 6, joined = true)
        val remove = add.copy(at = StoryInstant(101), seq = 7, joined = false)
        val other = add.copy(thread = ThreadId("other"), seq = 5)
        val events = listOf(remove, add, other, remove)

        fun reveal(through: Long) = page.reveal(through, emptyMap(), events)
        assertNull(reveal(3))
        assertTrue(assertNotNull(reveal(5)).members.isEmpty())
        val joined = assertNotNull(reveal(6))
        assertEquals(mapOf(returning to add.at), joined.members)
        assertEquals(listOf(add), joined.changes)
        assertNull(joined.target("event-7"))
        val gone = assertNotNull(reveal(7))
        assertTrue(gone.members.isEmpty())
        assertEquals(3, gone.previous.size)
        assertEquals(add.at, gone.previous.last().added)
        assertEquals(remove.at, gone.previous.last().removed)
        assertEquals(InfoTarget(thread, "event-7"), gone.target("event-7"))
    }

    @Test
    fun mismatchIsAWarningButUnknownSourcesAndDuplicateRowsAreErrors() {
        val mismatch = read(source.replace("Schedule", "Changed"))
        assertNotNull(mismatch.getOrNull())
        assertEquals(ProblemCode.BIND_INFO_PIN_MISMATCH, mismatch.problemsOrEmpty().single().code)
        val unknown = read(source.replace("P1", "P2"))
        assertNull(unknown.getOrNull())
        assertEquals(ProblemCode.SEMANTIC_PIN_UNDEFINED, unknown.problemsOrEmpty().single().code)
        val broken =
            listOf(
                source.replace("two", "one"),
                source.replace("two", "event-7"),
                source.replace("3 Feb", "1 Feb"),
                source.replace("room", "missing"),
                source.replace("visibleFrom = 4", "visibleFrom = false"),
                source.replace("visibleFrom = 4", "visibleFrom = -1"),
                source + "\n" + source,
            )
        for (text in broken) assertNull(read(text).getOrNull())
        assertEquals(emptyMap(), read("[other]\nvalue=1").getOrNull())
    }
}
