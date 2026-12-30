package studio.script.compiler.book

import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.AssetId
import studio.kernel.ProblemCode
import studio.kernel.ThreadId
import studio.script.compiler.CheckedSeason
import studio.script.compiler.CompileOptions
import studio.script.compiler.book.BookPapersTest.Companion.fact
import studio.script.compiler.check.SeasonRules
import studio.script.compiler.check.TableMaker
import studio.script.compiler.checkSeason
import studio.script.compiler.emit.Emitter
import studio.script.compiler.finishSeasons
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleSource
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Target
import studio.script.model.pack.PackCodec
import studio.script.model.story.StoryTable
import studio.script.model.story.TimelineTable
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The book lies in a title like any other file, and the compiler alone does the rest. */
internal class TimelineStepTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val folder: Path by lazy { temp.root.toPath() }

    @Test
    fun aCompiledPackHoldsTheTableAndItsPapers() {
        val source = title(NIGHT, CALLS + fact(SAID, "place = \"Yard\"") + road(TWO), CallRecordBookTest.FILES)
        val prepared = Emitter.prepare(source, CompileOptions())
        assertEquals(emptyList(), prepared.compilation.problems)
        val pack = assertNotNull(PackCodec.V1.decode(prepared.files.getValue("s1/e01.pack")).getOrNull())
        val table = assertNotNull(TimelineTable.TABLE.of(pack))
        val call = LogRowTarget(AssetId("red-list"), ONE)
        assertEquals(listOf(Target.Message(ThreadId("nell"), "Good night."), call), table.facts.map { it.source })
        assertEquals("Yard", pack.places[assertNotNull(table.facts.first().place)])
        val checked = checked(source).episodes.single().pack
        assertEquals(table, TimelineTable.TABLE.of(checked))
    }

    @Test
    fun aMistakeIsToldOnceAtItsLine() {
        for (book in listOf(fact(SAID.replace("night", "day")), "[[fact]]\nsource =\n")) {
            val prepared = Emitter.prepare(title(NIGHT, book), CompileOptions())
            val told = prepared.compilation.problems.map { it.ref?.file to it.ref?.line }
            assertEquals(listOf<Pair<String?, Int?>>(TimelineBook.FILE to TWO), told)
            assertEquals(emptySet(), prepared.files.keys)
        }
    }

    /** The last step puts all tables of an episode into the pack anew. One that it does not know of would be lost. */
    @Test
    fun theTableStaysBesideTheTablesOfOtherPhases() {
        val source = title(NIGHT, fact(SAID))
        val lamps = StoryTable("lamps", MapSerializer(String.serializer(), Int.serializer()))
        val other =
            SeasonRules(
                emptyList(),
                listOf(
                    TableMaker {
                        _,
                        into,
                        ->
                        into.put(ONE, lamps, mapOf("hall" to TWO))
                    },
                ),
            )
        val (done) = finishSeasons(source, listOf(checked(source)), rules = other)
        val pack = done.episodes.single().pack
        assertEquals(setOf("lamps"), pack.tables.keys)
        assertNotNull(TimelineTable.TABLE.of(pack))
    }

    /** What a script with a mistake says about its own lines is enough for one day. */
    @Test
    fun theBookWaitsForTheScript() {
        val prepared = Emitter.prepare(title("$NIGHT% IF\n", "[[fact]]\nwhere = 3"), CompileOptions())
        assertTrue(prepared.compilation.problems.isNotEmpty())
        assertEquals(emptyList(), prepared.compilation.problems.filter { it.ref?.file == TimelineBook.FILE })
    }

    @Test
    fun theCheckOfTwoPlacesReadsTheBook() {
        fun warnings(book: String) =
            checked(title("* 21:20 · You are at Yard · Nell: \"Hello.\"\n$NIGHT", book))
                .problems
                .count { it.code == ProblemCode.STORY_TWO_PLACES }
        val stated = fact(SAID, "place = \"West Library\"")
        assertEquals(ONE, warnings(stated))
        assertEquals(NONE, warnings(stated + road(NONE)))
    }

    /** Both seasons have an episode 1. The fact belongs to the second season, whichever of them is compiled. */
    @Test
    fun aFactMayStandInAnySeasonOfTheTitle() {
        title(NIGHT, fact("message(nell, 23:00, \"The camera\")"))
        val more = "[[seasons]]\nid = \"s2\"\nname = \"Later\"\nepisodes = [{id=\"n1\", number=1, file=\"n1.story\"}]"
        write("title.toml", Files.readString(folder.resolve("title.toml")).replace("[vocab]", "$more\n\n[vocab]"))
        write("seasons/s2/n1.story", "$HEAD@ Nell\n23:00 Nell: The camera was slow.\n$END")
        val source = assertNotNull(ManifestReader.read(folder).getOrNull())
        val counts =
            source.manifest.seasons.map { season ->
                val done = checkSeason(source, season)
                assertEquals(emptyList(), done.problems.filter { it.ref?.file == TimelineBook.FILE })
                TimelineTable.TABLE
                    .of(done.episodes.single().pack)
                    ?.facts
                    ?.size
            }
        assertEquals(listOf(null, ONE), counts)
    }

    private fun title(
        script: String,
        book: String,
        files: String? = null,
    ): TitleSource {
        SmallTitle(folder, listOf(HEAD + script + END), files = files)
        write(TimelineBook.FILE, book)
        return assertNotNull(ManifestReader.read(folder).getOrNull())
    }

    private fun write(
        name: String,
        text: String,
    ) {
        val path = folder.resolve(name)
        Files.createDirectories(path.parent)
        Files.writeString(path, text)
    }

    private fun checked(source: TitleSource): CheckedSeason = checkSeason(source, source.manifest.seasons.first())

    private fun road(minutes: Int) = "[[road]]\nfrom = \"West Library\"\nto = \"Yard\"\nminutes = $minutes\n"

    private companion object {
        const val NONE = 0
        const val ONE = 1
        const val TWO = 2
        const val HEAD =
            "= EP 1 | A quiet evening | 28 Feb 2028 | A library closes while nobody counts the returns at all.\n" +
                "* 20:00 · You are at West Library · the lamps go out\n"
        const val NIGHT = "@ Nell\n21:20 Nell: Good night.\n"
        const val END = "! 23:20 · Catalogue · Nothing is due.\n"
        const val SAID = "message(nell, 21:20, \"Good night\")"
        const val CALLS = """[[lane]]
id = "red-phone"
name = "The red phone"
[[calls]]
id = "red-calls"
of = "red-phone"
places = { "Tower 1" = "West Library" }
rows = [{ time = "21:05", way = "out", number = "+44 001", length = "4:32", tower = "Tower 1" }]
"""
    }
}
