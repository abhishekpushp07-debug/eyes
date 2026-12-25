package studio.script.compiler

import kotlinx.serialization.json.Json
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.EpisodeId
import studio.kernel.PinId
import studio.kernel.ProblemCode
import studio.kernel.SeasonId
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.bind.Binder
import studio.script.compiler.bind.BindingFile
import studio.script.compiler.bind.InfoPages
import studio.script.compiler.resolve.FlagRegistry
import studio.script.compiler.resolve.PinRegistry
import studio.script.compiler.resolve.ResolveEpisodes
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.compiler.resolve.SeasonRegistries
import studio.script.compiler.resolve.SeasonTree
import studio.script.model.CanonicalJson
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.EpisodeRef
import studio.script.model.SeasonDef
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.InfoPage
import studio.script.model.ir.InfoTarget
import studio.script.model.ir.Membership
import studio.script.model.ir.reveal
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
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
        assertTrue(page.createdDated)
        assertEquals(2, page.pinnedEntries.size)
        assertEquals(2, page.pastMembers.size)
        val removed = page.pastMembers.first().removed
        assertEquals("14:19", removed.clock.format())
        assertTrue(page.pastMembers.all { assertNotNull(it.added) < it.removed })
        assertTrue(page.pastMembers.first().addedDated)
        assertFalse(page.pastMembers.first().removedDated)
        assertTrue(page.pastMembers.last().removedDated)
        val midnight = assertNotNull(read(source.replace("1 Feb 2025", "1 Feb 2025 · 00:00")).getOrNull()?.get(thread))
        assertEquals(page.createdOn, midnight.createdOn)
        assertFalse(midnight.createdDated)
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

    private val contactsOnly = Cast(cast.contacts)

    /** Resolve an undeclared thread from actual AST headings, then let Binder consume the TOML. */
    private fun bind(vararg entries: String): SeasonTree {
        val refs = entries.indices.map { EpisodeRef(EpisodeId("e$it"), it.inc(), "episode-$it.story") }
        val season = SeasonDef(SeasonId("test"), "Season", refs)
        val manifest = TitleManifest(TitleId("sample"), "Sample", 1, 1, seasons = listOf(season))
        val asts =
            refs.map { entry ->
                val items =
                    buildList {
                        add(Item.ThreadSwitch("Room", SourceRef(entry.file, 1)))
                        if (entry.number == 1) add(Item.Pin(PinId("P1"), "Title", "Schedule", SourceRef(entry.file, 2)))
                    }
                EpisodeAst(entry.number, "Sample", StoryDate(2025, 2, 1), "", items)
            }
        val resolved = ResolveEpisodes.resolve(asts, manifest, contactsOnly)
        val pins = PinRegistry.build(asts, resolved.contexts)
        val tables = SeasonRegistries(pins, FlagRegistry.build(asts, emptyList()))
        val episodes = refs.zip(asts) { ref, ast -> SeasonEpisode(ref, ast, emptyList()) }
        val tree = SeasonTree(season, episodes, resolved, tables, emptyList())
        return Binder.apply(tree, entries.indices.associate { it.inc() to bindingFile(entries[it]) })
    }

    @Test
    fun typedBlocksProjectPerEpisodeFromTheResolvedTreeWithoutAnotherFileRead() {
        val changed = source.replace("Group", "Updated").replace("visibleFrom = 4", "visibleFrom = 5000000000")
        val tree = bind(source, changed)
        assertTrue(tree.problems.isEmpty())
        assertTrue(contactsOnly.threads.isEmpty())
        val first = tree.episodes.first()
        val second = tree.episodes.last()
        val result = InfoPages.forEpisode(contactsOnly, tree, first)
        assertTrue(result.problemsOrEmpty().isEmpty())
        val page = assertNotNull(result.getOrNull()?.get(thread))
        assertEquals(read().getOrNull()?.get(thread), page)
        val keys =
            InfoPages.rows(
                first.bindings.overrides.documents
                    .single()
                    .block,
            )
        assertEquals(setOf("created", "description", "one", "two", "past-b", "past-c"), keys)
        assertTrue(keys.all { page.target(it, 4) != null })
        val other = assertNotNull(InfoPages.forEpisode(contactsOnly, tree, second).getOrNull()?.get(thread))
        assertEquals("Updated", other.description)
        assertNull(other.target("one", 4))
        assertNotNull(other.target("one", 5_000_000_000L))
    }

    @Test
    fun legacyDocumentsRemainReadableWithoutInventingAFormerMemberOrCreationTime() {
        val legacy =
            """
            [[info]]
            thread = "room"
            created = "1 February 2025"
            pinned = ["Schedule", "Rules"]
            members = [{ name = "B", removed = "14:19" }]
            """.trimIndent()
        assertNull(read(legacy.replace("room", "missing")).getOrNull())
        assertNull(read(legacy.replace("name = \"B\", ", "")).getOrNull())
        val tree = bind(legacy)
        val episode = tree.episodes.single()
        assertTrue(tree.problems.isEmpty())
        val document =
            episode.bindings.overrides.documents
                .single()
        assertEquals(listOf("Schedule", "Rules"), document.block.strings("pinned"))
        assertTrue(InfoPages.rows(document.block).isEmpty())
        assertEquals(emptyMap(), InfoPages.forEpisode(contactsOnly, tree, episode).getOrNull())
        val upgraded =
            legacy
                .replace("removed =", """added = "2 Feb 2025", removed =""")
                .replace("14:19", "3 Feb 2025 · 14:19") + "\ncreatedBy = 'a'"
        val bound = bind(upgraded)
        assertTrue(bound.problems.isEmpty())
        val info = InfoPages.forEpisode(contactsOnly, bound, bound.episodes.single())
        val page = assertNotNull(info.getOrNull()?.get(thread))
        assertEquals(author, page.createdBy)
        assertEquals(returning, page.pastMembers.single().member)
        assertEquals("1 Feb 2025", page.createdOn.date.format())
        assertNotNull(page.target("pinned-2", 0))
        assertNotNull(page.target("member-1", 0))
        assertNull(page.target("description", 0))
    }

    @Test
    fun invalidTypesAndAmbiguousLayoutsFailBeforeEmission() {
        val invalidTypes =
            listOf(
                source.replace("visibleFrom = 4", "visibleFrom = '4'"),
                source.replace("visibleFrom = 4", "visibleFrom = 4.0"),
                source.replace("visibleFrom = 4", "visibleFrom = -1"),
                source.replace("row = ", "other = "),
                source.replace("row = \"one\"", "row = 1"),
                source.replace("pastMembers = [", "pastMembers = ['not a table',"),
            )
        for (case in invalidTypes) {
            val file = Files.writeString(temp.newFile().toPath(), case)
            assertNull(BindingFile.read(file).getOrNull())
        }
        val invalidRows =
            listOf(
                source + "\ncreated = '1 Feb 2025'",
                source + "\npinned = ['Rules']",
                source + "\nmembers = []",
                source.replace("createdBy = \"a\"", ""),
                source.replace("two", "created"),
                source.replace("past-c", "two"),
                source.replace("past-c", "event-9"),
                source.replace("3 Feb", "1 Feb"),
            )
        for (case in invalidRows) {
            val tree = bind(case)
            assertEquals(ProblemCode.BIND_INVALID, tree.problems.single().code)
            assertTrue(
                tree.episodes
                    .single()
                    .bindings.overrides.documents
                    .isEmpty(),
            )
        }
    }

    @Test
    fun pageIssuesRetainTheirBindingLocationAndPinSeverity() {
        fun project(text: String) = bind(text).let { InfoPages.forEpisode(contactsOnly, it, it.episodes.single()) }

        val mismatch = project(source.replace("Schedule", "Different"))
        assertNotNull(mismatch.getOrNull())
        val warning = mismatch.problemsOrEmpty().single()
        assertEquals(ProblemCode.BIND_INFO_PIN_MISMATCH, warning.code)
        assertEquals(1, warning.ref?.line)
        val unknown = project(source.replace("P1", "P2"))
        assertNull(unknown.getOrNull())
        assertEquals(ProblemCode.SEMANTIC_PIN_UNDEFINED, unknown.problemsOrEmpty().single().code)
        assertNull(project(source.replace("createdBy = \"a\"", "createdBy = 'absent'")).getOrNull())
        assertNull(project(source.replace("member = \"b\"", "member = 'absent'")).getOrNull())
        // Binding and standalone projection must both retain the duplicate block’s location.
        val repeated = "$source\n$source"
        val tree = bind(repeated)
        val issue = tree.problems.single()
        assertEquals(ProblemCode.BIND_DUPLICATE_KEY, issue.code)
        assertEquals(Severity.ERROR, issue.severity)
        val projected = InfoPages.forEpisode(contactsOnly, tree, tree.episodes.single())
        assertNull(projected.getOrNull())
        assertEquals(issue, projected.problemsOrEmpty().single())
        val duplicate = read(repeated)
        assertNull(duplicate.getOrNull())
        assertEquals(ProblemCode.BIND_DUPLICATE_KEY, duplicate.problemsOrEmpty().single().code)
    }
}
