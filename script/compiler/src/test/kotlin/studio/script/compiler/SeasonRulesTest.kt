package studio.script.compiler

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SeasonId
import studio.kernel.SourceRef
import studio.script.compiler.bind.BindingFile
import studio.script.compiler.bind.SeedBinding
import studio.script.compiler.bind.StoryTables
import studio.script.compiler.bind.WriterTable
import studio.script.compiler.bind.invalid
import studio.script.compiler.check.SeasonCheck
import studio.script.compiler.check.SeasonRules
import studio.script.compiler.check.TableMaker
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleSource
import studio.script.model.ir.Op
import studio.script.model.pack.StructureHash
import studio.script.model.story.StoryLine
import studio.script.model.story.StoryTable
import studio.script.model.story.WriterOnly
import studio.testkit.Fixtures
import java.nio.file.Path
import kotlin.io.path.appendText
import kotlin.io.path.createDirectories
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@Serializable
internal data class Shelf(
    val name: String,
    val at: StoryLine,
    @property:WriterOnly val truth: String = "",
)

@Serializable
internal data class Cellar(
    val shelf: List<Shelf>,
)

@Suppress("MagicNumber")
internal class SeasonRulesTest {
    @get:Rule val temporary = TemporaryFolder()

    private val cellar = StoryTable("cellar", Cellar.serializer())
    private val labels = StoryTable("labels", Cellar.serializer())
    private val shelf = Shelf("made", StoryLine(SeasonId("s1"), 2, 0))

    private fun title(book: String?): Path {
        val root = temporary.newFolder().toPath()
        val mini = Fixtures.repoRoot().resolve("titles/_fixtures/mini")
        check(mini.toFile().copyRecursively(root.toFile(), true))
        if (book != null) {
            root
                .resolve("book")
                .createDirectories()
                .resolve("cellar.toml")
                .writeText(book)
        }
        return root
    }

    private fun read(root: Path): TitleSource = assertNotNull(ManifestReader.read(root).getOrNull())

    private fun finish(
        root: Path,
        rules: SeasonRules = SeasonRules(emptyList(), emptyList()),
    ): List<CheckedSeason> {
        val source = read(root)
        val trees = source.manifest.seasons.map { bindSeason(source, it, false) }
        val seeds = SeedBinding.compileTitle(source, trees)
        return finishSeasons(
            source,
            trees.map { checkBoundSeason(source, it, seeds) },
            listOf(WriterTable(cellar)),
            rules,
        )
    }

    private fun List<CheckedSeason>.faults(): List<Problem> =
        flatMap { it.problems }.filter { it.ref?.file?.startsWith("book/") == true }

    @Test
    fun aBookPointsIntoTheScriptOfAnyEpisode() {
        val book =
            """
            [[shelf]]
            name = "left"
            at = "e1 pin(P01)"
            truth = "Empty."

            [[shelf]]
            name = "right"
            at = "e1 Reply"
            """.trimIndent()
        val season = finish(title(book)).single()
        assertEquals(emptyList(), listOf(season).faults())
        val read = assertNotNull(season.books.of(cellar))
        val (left, right) = read.value.shelf
        val ops =
            season.episodes
                .first()
                .pack.ops
        assertIs<Op.Grant>(ops[left.at.pc])
        assertIs<Op.Ask>(ops[right.at.pc])
        assertEquals("Empty.", left.truth)
        assertEquals(
            SourceRef("book/cellar.toml", book.lines().indexOf("name = \"right\"").inc()),
            read.at("shelf[1].name"),
        )
        val packed = Json.decodeFromJsonElement(cellar.format, season.books.packed.getValue("cellar"))
        assertEquals(listOf(left.copy(truth = ""), right), packed.shelf)
        assertFalse("Empty." in season.books.packed.toString())
    }

    @Test
    fun aLineOfALaterEpisodeIsFoundInThatEpisode() {
        val season = finish(title("[[shelf]]\nname = \"late\"\nat = \"e2 pin(P04)\"\n")).single()
        val books = assertNotNull(season.books.of(cellar))
        val at =
            books.value.shelf
                .single()
                .at
        val last = season.episodes.last().pack
        assertEquals(last.header.episode, at.episode)
        assertIs<Op.Grant>(last.ops[at.pc])
    }

    @Test
    fun aFaultInABookHasItsLineAndSaysWhatToWrite() {
        fun fault(at: String): Problem = finish(title("[[shelf]]\nname = \"left\"\nat = '$at'\n")).faults().single()
        val alone = fault("pin(P01)")
        assertEquals(SourceRef("book/cellar.toml", 3), alone.ref)
        assertContains(alone.message, "'e2 pin(P01)'")
        assertContains(fault("e9 pin(P01)").message, "no episode 9")
        assertContains(fault("s4 e1 pin(P01)").message, "No season 's4'")
        assertEquals(ProblemCode.BIND_ANCHOR_NOT_FOUND, fault("e1 pin(P99)").code)
    }

    @Test
    fun aFileNobodyReadsIsRefused() {
        val root = title("shelf = []\n")
        root.resolve("book/celar.toml").writeText("shelf = []\n")
        val fault = finish(root).faults().single()
        assertEquals("book/celar.toml", fault.ref?.file)
        assertContains(fault.message, "'cellar'")
    }

    @Test
    fun withTwoSeasonsTheLineNamesItsSeason() {
        val line = "[[shelf]]\nname = \"left\"\nat = "
        val root = title("$line\"s2 e1 pin(P01)\"\n")
        val manifest = root.resolve("title.toml")
        val (before, season, after) =
            Regex(
                "(?s)(.*)(\\[\\[seasons]].*?)(\n\\[vocab].*)",
            ).matchEntire(manifest.readText()).let(::checkNotNull).destructured
        manifest.writeText(
            before + season + season.replace("\"s1\"", "\"s2\"").replace("{id=\"", "{id=\"late-") + after,
        )
        check(root.resolve("seasons/s1").toFile().copyRecursively(root.resolve("seasons/s2").toFile()))
        val at =
            finish(root)
                .last()
                .books
                .of(cellar)
                ?.value
                ?.shelf
                ?.single()
                ?.at
        assertEquals(SeasonId("s2"), assertNotNull(at).season)
        root.resolve("book/cellar.toml").writeText("$line\"e1 pin(P01)\"\n")
        assertContains(finish(root).faults().first().message, "Name the season too")
    }

    @Test
    fun aRuleSpeaksWithItsLineAndABrokenRuleIsNamed() {
        val here = SourceRef("e1.story", 4)
        val speaks = SeasonCheck { listOf(invalid(here, "episodes ${it.episodes.size}")) }
        val breaks = SeasonCheck { it.episodes[it.episodes.size].let { emptyList() } }
        val problems = finish(title(null), SeasonRules(listOf(breaks, speaks), emptyList())).single().problems
        assertTrue(problems.any { it.ref == here && it.message == "episodes 2" })
        val broken = problems.single { it.code == ProblemCode.STORY_RULE_FAILED }
        assertContains(broken.message, "SeasonRulesTest.kt:")
        assertContains(broken.message, "IndexOutOfBounds")
    }

    /** Somebody has begun his rule and not ended it. That is told, and what the others find is told too. */
    @Test
    fun aRuleThatIsStillToBeWrittenStopsNobodyElses() {
        val here = SourceRef("e1.story", 4)
        val begun = SeasonCheck { TODO("the rest of the rule") }
        val speaks = SeasonCheck { listOf(invalid(here, "read")) }
        val problems = finish(title(null), SeasonRules(listOf(begun, speaks), emptyList())).single().problems
        assertTrue(problems.any { it.ref == here && it.message == "read" })
        assertContains(problems.single { it.code == ProblemCode.STORY_RULE_FAILED }.message, "NotImplementedError")
    }

    @Test
    fun aTableThatIsWorkedOutStandsBesideTheWrittenOnes() {
        val glow = StoryTable("glow", Cellar.serializer(), picture = true)
        val maker =
            TableMaker { _, into ->
                into.put(2, labels, Cellar(listOf(shelf)))
                into.put(2, glow, Cellar(emptyList()))
            }
        val (first, second) = finish(title(null), SeasonRules(emptyList(), listOf(maker))).single().episodes
        assertEquals(emptyMap(), first.pack.tables)
        assertEquals(listOf(shelf), labels.of(second.pack)?.shelf)
        assertEquals(setOf("labels"), second.pack.tables.keys)
        assertEquals(Cellar(emptyList()), glow.of(second.pack))

        val seen = mutableListOf<Cellar?>()
        val reader =
            SeasonCheck { input ->
                emptyList<Problem>().also { seen += labels.of(input.episodes.last().pack) }
            }
        finish(title(null), SeasonRules(listOf(reader), listOf(maker)))
        assertEquals(listOf<Cellar?>(Cellar(listOf(shelf))), seen, "a rule sees what was worked out")

        val twice = SeasonRules(emptyList(), listOf(maker, maker))
        val broken = finish(title(null), twice).single()
        assertEquals(
            emptyMap(),
            broken.episodes
                .last()
                .pack.tables,
        )
        assertTrue(broken.problems.any { it.code == ProblemCode.STORY_RULE_FAILED })
    }

    /** What was worked out is story like a written table, so an episode in the middle of it begins again. A picture is not. */
    @Test
    fun aTableThatIsWorkedOutProtectsTheSavedGamesOfItsEpisodeOnly() {
        val glow = StoryTable("glow", Cellar.serializer(), picture = true)

        fun shapes(table: StoryTable<Cellar>?): List<String> {
            val maker = TableMaker { _, into -> table?.let { into.put(2, it, Cellar(listOf(shelf))) } }
            return finish(
                title(null),
                SeasonRules(emptyList(), listOf(maker)),
            ).single().episodes.map { StructureHash.of(it.pack) }
        }
        val plain = shapes(null)
        val made = shapes(labels)
        assertEquals(plain.first(), made.first())
        assertNotEquals(plain.last(), made.last())
        assertEquals(plain, shapes(glow))
    }

    @Test
    fun rulesWaitUntilEveryEpisodeCanBeRead() {
        val root = title(null)
        root.resolve("seasons/s1/e2.bind.toml").appendText("\n[[nothing]]\nid = 1\n")
        val never = SeasonCheck { error("asked too early") }
        val problems = finish(root, SeasonRules(listOf(never), emptyList())).single().problems
        assertTrue(problems.isNotEmpty())
        assertTrue(problems.none { it.code == ProblemCode.STORY_RULE_FAILED })
    }

    @Test
    fun everyTableAndEveryWordAtTheTopOfAFileIsTakenOnce() {
        val all = StoryTables.all
        val names = (all.episode + all.title).map { it.table.name }
        assertEquals(names, names.distinct())
        val words = all.episode.flatMap { it.keys } + BindingFile.keys.keys
        assertEquals(words, words.distinct())
    }
}
