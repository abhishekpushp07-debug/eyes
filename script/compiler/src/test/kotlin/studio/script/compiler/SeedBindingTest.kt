package studio.script.compiler

import kotlinx.serialization.json.Json
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.ProblemCode
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.compiler.ast.Item
import studio.script.compiler.bind.SeedBinding
import studio.script.compiler.resolve.ResolveEpisodes
import studio.script.model.CanonicalJson
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.SeedHistory
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

// Boundary counts and negative sequence numbers are the expected wire values.
@Suppress("MagicNumber")
internal class SeedBindingTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val sender = ContactId("speaker")
    private val thread = ThreadId("old")
    private val archive = ThreadId("archive")
    private val app = AppId("inbox")
    private val cast =
        Cast(
            listOf(Contact(sender, "Speaker", kind = ContactKind.ME)),
            listOf(
                ThreadDef(thread, "Earlier", ThreadKind.CHAT, "Earlier", app, preexisting = true),
                ThreadDef(archive, "ARCHIVE · Old", ThreadKind.ARCHIVE, "Old", app),
            ),
        )
    private val title = TitleManifest(TitleId("sample"), "Sample", 1, 1, seasons = emptyList())

    private fun bind(toml: String) =
        SeedBinding.compile(
            Files.writeString(temp.newFile().toPath(), toml),
            cast,
            emptyList(),
            ResolveEpisodes.resolve(emptyList(), title, cast),
        )

    @Test
    fun chronologicalStableNegativeSequencesAndCanonicalRoundTrip() {
        val toml =
            """
            [[seed]]
            thread = "old"
            messages = [
              {date = "3 Apr 2025", time = "13:05", sender = "speaker", text = "Later"},
              {date = "2 Apr 2025", time = "07:15", sender = "Speaker", text = "First"},
              {date = "2 Apr 2025", time = "07:15", sender = "speaker", text = "Second"},
            ]
            """.trimIndent()
        val history = assertNotNull(bind(toml).getOrNull()).history
        assertEquals(listOf(-3L, -2L, -1L), history.entries.map { it.seq })
        assertEquals(listOf("First", "Second", "Later"), history.entries.map { it.text })
        assertTrue(history.entries.all { it.thread == thread && it.sender == sender })
        val bytes = CanonicalJson.encode(SeedHistory.serializer(), history)
        assertEquals(history, Json.decodeFromString<SeedHistory>(bytes.decodeToString()))
    }

    @Test
    fun countsDoNotExpandIntoInventedLines() {
        val history = assertNotNull(bind("[[seed]]\nthread='old'\ncount=212").getOrNull()).history
        assertEquals(mapOf(thread to 212), history.earlier)
        assertTrue(history.entries.isEmpty())
        assertEquals(history, Json.decodeFromString<SeedHistory>(Json.encodeToString(history)))
    }

    @Test
    fun unknownThreadIsLocatedAndBadValuesAreRejected() {
        val error = bind("[[seed]]\nthread='missing'\ncount=1").problemsOrEmpty().single()
        assertEquals(ProblemCode.BIND_SEED_THREAD_UNKNOWN, error.code)
        assertEquals(2, error.ref?.line)
        for (field in listOf("count=-1", "count=2147483648", "messages=[]", "count=3\nmessages=[]", "messages=[{}]")) {
            val bad = bind("[[seed]]\nthread='old'\n$field")
            assertEquals(ProblemCode.BIND_SEED_INVALID, bad.problemsOrEmpty().single().code)
        }
    }

    @Test
    fun datedArchiveIsConsumedExactlyOnceAndLiveMessagesAreExcluded() {
        val script =
            """
            = EP 1 | Sample | 2 Apr 2025 | Start
            @ ARCHIVE · Old
            1 Jan 2024 ME: History
            @ Earlier
            08:00 ME: Current
            """.trimIndent()
        val episode = assertNotNull(AstFixture.parse(script).getOrNull())
        val episodes = listOf(episode)
        val resolved = ResolveEpisodes.resolve(episodes, title, cast, strict = true)
        assertTrue(resolved.problems.isEmpty(), resolved.problems.toString())
        val result = assertNotNull(SeedBinding.compile(null, cast, episodes, resolved).getOrNull())
        val first = episode.items.filterIsInstance<Item.Message>().first()
        assertEquals(mapOf(first.ref to -1L), result.archives)
        assertEquals(
            "History",
            result.history.entries
                .single()
                .text,
        )
        assertEquals(
            archive,
            result.history.entries
                .single()
                .thread,
        )
    }

    @Test
    fun branchHistoryCannotLeakIntoTheInitialView() {
        val input =
            """
            = EP 1 | Sample | 2 Apr 2025 | Start
            @ ARCHIVE · Old
            % IF A | Alternate
            1 Jan 2024 ME: Conditional
            % END
            """.trimIndent()
        val episodes = listOf(assertNotNull(AstFixture.parse(input).getOrNull()))
        val resolved = ResolveEpisodes.resolve(episodes, title, cast)
        val result = SeedBinding.compile(null, cast, episodes, resolved)
        assertEquals(ProblemCode.BIND_SEED_INVALID, result.problemsOrEmpty().single().code)
    }

    @Test
    fun inferredArchiveIdsCannotOutliveTheCompilerRegistry() {
        fun rejected(
            thread: String,
            name: String,
        ): ProblemCode {
            val input =
                """
                = EP 1 | Sample | 2 Apr 2025 | Start
                @ ARCHIVE · $thread
                1 Jan 2024 $name: Old
                """.trimIndent()
            val episodes = listOf(assertNotNull(AstFixture.parse(input).getOrNull()))
            val resolved = ResolveEpisodes.resolve(episodes, title, cast, strict = false)
            return SeedBinding
                .compile(null, cast, episodes, resolved)
                .problemsOrEmpty()
                .single()
                .code
        }
        assertEquals(ProblemCode.BIND_SEED_INVALID, rejected("Old", "Unknown"))
        assertEquals(ProblemCode.BIND_SEED_THREAD_UNKNOWN, rejected("Unknown", "ME"))
    }
}
