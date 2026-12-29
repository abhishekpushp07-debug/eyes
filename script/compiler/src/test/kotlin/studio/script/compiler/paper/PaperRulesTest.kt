package studio.script.compiler.paper

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.AssetId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.CheckedSeason
import studio.script.compiler.bind.Anchors
import studio.script.compiler.bind.BindingFile
import studio.script.compiler.bind.TargetCall
import studio.script.compiler.bind.TargetScope
import studio.script.compiler.checkSeason
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleSource
import studio.script.compiler.resolve.SeasonAssembler
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.story.PAPERS
import studio.script.model.story.PaperBox
import studio.script.model.story.PaperDent
import studio.script.model.story.PaperFeature
import studio.script.model.story.PaperFolds
import studio.script.model.story.PaperLayer
import studio.script.model.story.PaperLayers
import studio.script.model.story.PaperLight
import studio.script.model.story.PaperRelief
import studio.script.model.story.PaperSheet
import studio.script.model.story.PaperSize
import studio.script.model.story.TornEdge
import studio.script.model.story.TypeHabits
import studio.testkit.Fixtures
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The sheets of a whole title: typed by a writer, checked over the season and read back from the pack. */
@Suppress("MagicNumber") // Synthetic sheets.
internal class PaperRulesTest {
    @get:Rule val folder = TemporaryFolder()

    /** Lines of the binding file before the first line a test writes. */
    private var before = 0

    @Test
    fun aGoodSheetReachesThePackAsItWasTyped() {
        val box = PaperBox(0.1, 0.2, 0.3, 0.04)
        val ink = PaperLayer("ink", PaperLayer.Kind.SECOND_INK, AssetId("inside"), "Paid", box, 40, 80)
        val dents = listOf(PaperDent("sum", "Forty", box, listOf(PaperLight.TOP)), PaperDent("day", "Monday", box))
        val stills = PaperLight.entries.associateWith { AssetId("lit-${it.name.lowercase()}") }
        val sheet =
            PaperSheet(
                size = PaperSize(148, 210),
                features =
                    listOf(PaperFeature("tail", "The tail", "It closes", "loop", listOf(box, box.copy(y = 0.5)))),
                machine = TypeHabits(margin = 14, sinks = "e", numbers = "1)"),
                relief = PaperRelief(AssetId("dents"), stills, dents),
                layers = PaperLayers(listOf(ink)),
                torn = TornEdge(TornEdge.Side.TOP, tear(1.0)),
                folds = PaperFolds(listOf(0.5)),
            )
        val season = check(FULL + "teeth = ${tear(1.0)}")
        assertEquals(emptyList(), season.faults())
        assertEquals(mapOf(AssetId("first") to sheet), PAPERS.of(season.episodes.first().pack))
    }

    @Test
    fun aPaperLiesOnAPageOfItsEpisode() {
        val table = "\n[papers.first]\n[papers.fourth]\nenvelope = true"
        assertProblems(table, ProblemCode.BIND_PAPER_UNKNOWN, 3 to "\"fourth\"")
    }

    @Test
    fun aBrokenPartIsNamedAtItsOwnLine() {
        for ((part, word) in BROKEN) {
            assertProblems("\n[papers.first]\n$part", ProblemCode.BIND_PAPER_INVALID, 3 to word)
        }
    }

    @Test
    fun onlyOnePieceMayCloseOnAnother() {
        val half = tear(1.0)
        val near = half.mapIndexed { at, tooth -> tooth + 0.015 * sin(at * 2.0) }
        val aside = List(half.size) { half[(it - 2).coerceAtLeast(0)] }
        val upper = torn("first", "bottom", half)
        val fair = upper + torn("second", "top", half)
        assertSound(fair + torn("third", "top", tear(2.0)))
        assertSound(upper + torn("second", "bottom", half), "Two upper halves never meet")
        assertProblems(fair + torn("third", "top", half), ProblemCode.STORY_PAPER_FALSE_FIT, 5 to "third")
        for (stranger in listOf(near, aside)) {
            assertProblems(upper + torn("second", "top", stranger), ProblemCode.STORY_PAPER_FALSE_FIT, 3 to "second")
        }
    }

    @Test
    fun traitsThatDifferAreNotDescribedAlike() {
        fun sheet(
            file: String,
            look: String,
            value: String,
        ) = "[papers.$file]\n[[papers.$file.features]]\nid = \"tail\"\nname = \"A\"\nlook = \"$look\"\n" +
            "value = \"$value\"\nplaces = [$PLACE]\n"
        val closed = sheet("first", "It closes", "loop")
        assertProblems(closed + sheet("second", "it  closes", "open"), ProblemCode.BIND_PAPER_INVALID, 8 to "tail")
        assertSound(closed + sheet("second", "It closes", "loop") + sheet("third", "It stays open", "open"))
    }

    /** On the page stands "The third page". */
    @Test
    fun aSpoiledLetterStandsOnItsPage() {
        val spoiled = "[papers.third]\n[papers.third.machine]\n"
        assertSound(spoiled + "sinks = \"e\"\nworn = \"T\"")
        for (habit in listOf("sinks", "worn")) {
            assertProblems("$spoiled$habit = \"E\"", ProblemCode.BIND_PAPER_INVALID, 1 to "\"E\"")
        }
    }

    @Test
    fun aFoldedLetterGoesIntoSomeEnvelope() {
        val letter = "[papers.first]\nfolds = { across = [0.5] }\n"
        val small = "[papers.second]\nsize = { width = 162, height = 114 }\nenvelope = true\n"
        val large = "[papers.third]\nsize = { width = 229, height = 162 }\nenvelope = true\n"
        assertProblems(letter + small, ProblemCode.BIND_PAPER_INVALID, 1 to "210 by 149 mm")
        assertSound(letter)
        assertSound(letter + small + large)
    }

    @Test
    fun theHeadsTakeTheirPlacesFromTheSheets() {
        val habits = "[papers.first.machine]\nsinks = \"e\"\nmargin = 14\n[papers.second.machine]\nmargin = 12\n"
        val scope = scope(title(habits))
        val apart = PaperHeads.apart(call("apart(first, second, 2)", scope)) as? Target.Against
        val places = listOf("margin", "sinks").map { Target.Hotspot(AssetId("second"), it) }.toSet()
        assertEquals(SetOf(places, 2), apart?.target)
        val same = PaperHeads.same(call("same(first, second, 2)", scope)) as? Target.Against
        assertEquals(
            setOf("leading", "after-stop"),
            (same?.target as? SetOf)
                ?.items
                ?.map {
                    (it as Target.Hotspot).region
                }?.toSet(),
        )
        val few = PaperHeads.same(call("same(first, second, 3)", scope)) as? Target.Against
        assertEquals(Target.File(AssetId("second")), few?.target, "The season rule tells why")
        assertEquals(Target.Hotspot(AssetId("pad"), "day"), PaperHeads.paper(call("paper(pad, day)", scope)))
        for (words in listOf("first, second", "first, third, 2", "first, 2", "First, second, 2", "2", "")) {
            assertEquals(null, PaperHeads.same(call("same($words)", scope)), words)
        }
        for (words in listOf("pad", "pad,", "Pad, day", "")) {
            assertEquals(null, PaperHeads.paper(call("paper($words)", scope)), words)
        }
    }

    private fun call(
        raw: String,
        scope: TargetScope,
    ) = TargetCall(raw, SourceRef("e1.bind.toml", 1), scope, 0)

    private fun scope(source: TitleSource): TargetScope {
        val tree = SeasonAssembler.assemble(source, source.manifest.seasons.first(), false)
        val file = source.titleDir.resolve("seasons/s1/e1.bind.toml")
        return TargetScope(
            Anchors(tree, tree.episodes.first()),
            assertNotNull(BindingFile.read(file).getOrNull()),
            emptySet(),
        )
    }

    private fun assertSound(
        toml: String,
        why: String = toml,
    ) = assertEquals(emptyList(), check(toml).faults(), why)

    private fun assertProblems(
        toml: String,
        code: ProblemCode,
        vararg expected: Pair<Int, String>,
    ) {
        val problems = check(toml).faults()
        assertEquals(expected.map { it.first }, problems.map { it.ref?.line?.minus(before) }, "$toml\n$problems")
        assertEquals(setOf(code), problems.map { it.code }.toSet())
        for ((problem, line) in problems.zip(expected)) {
            assertTrue(line.second in problem.message, "${line.second}: ${problem.message}")
        }
    }

    private fun check(papers: String): CheckedSeason =
        title(papers).let { checkSeason(it, it.manifest.seasons.first()) }

    /** Any fault of the season counts, or a title that never got as far as this rule would pass for a sound one. */
    private fun CheckedSeason.faults(): List<Problem> = problems.filter { it.severity == Severity.ERROR }

    /** The small title with a directory of three pages and one table of papers. */
    private fun title(papers: String): TitleSource {
        val root = folder.newFolder().toPath()
        check(
            Fixtures
                .repoRoot()
                .resolve("titles/_fixtures/mini")
                .toFile()
                .copyRecursively(root.toFile(), true),
        )
        val ids = listOf("first", "second", "third")
        val desk = "[[folder]]\nid = \"desk\"\nname = \"Desk\"\n"
        root.resolve("files.toml").writeText(ids.joinToString("", desk, transform = ::file))
        val binding = root.resolve("seasons/s1/e1.bind.toml")
        val pages =
            ids.joinToString(
                "",
            ) { "\n[[doc]]\nid = \"$it-page\"\ntemplate = \"plain\"\npages = [\"The $it page\"]\n" }
        val text = binding.readText().trimEnd() + "\n" + pages
        before = text.lines().size.dec()
        binding.writeText(text + papers)
        return assertNotNull(ManifestReader.read(root).getOrNull())
    }

    private fun file(id: String) =
        "[[file]]\nid = \"$id\"\nfolder = \"desk\"\nname = \"$id\"\nkind = \"document\"\n" +
            "date = \"29 Feb 2024\"\ndoc = \"$id-page\"\nvisibleFrom = \"always\"\n"

    private fun torn(
        file: String,
        side: String,
        teeth: List<Double>,
    ) = "[papers.$file]\ntorn = { side = \"$side\", teeth = $teeth }\n"

    private fun tear(seed: Double): List<Double> =
        List(33) { 0.03 * sin(it / (3 + seed)) + 0.02 * sin(it * (1.7 + seed)) }

    private companion object {
        const val PLACE = "{ x = 0.1, y = 0.2, width = 0.3, height = 0.04 }"
        const val OUTSIDE = "{ x = 0.9, y = 0.2, width = 0.3, height = 0.1 }"
        const val TAIL = "[[papers.first.features]]\nid = \"tail\"\nname = \"A\"\nlook = \"B\"\nvalue = \"C\"\n"
        val BROKEN =
            listOf(
                "size = { width = 5, height = 5 }" to "size",
                "machine = { sinks = \"th\" }" to "machine",
                "folds = { across = [0.6, 0.3] }" to "folds",
                "torn = { side = \"top\", teeth = [0.1, 0.2] }" to "torn",
                "${TAIL}places = [$OUTSIDE]" to "features",
                "[[papers.first.layers.layers]]\nid = \"ink\"\nkind = \"back\"\npicture = \"inside\"\n" +
                    "text = \" \"\nplace = $PLACE" to "layers",
            )
        const val FULL =
            """
[papers.first]
size = { width = 148, height = 210 }
[[papers.first.features]]
id = "tail"
name = "The tail"
look = "It closes"
value = "loop"
places = [$PLACE, { x = 0.1, y = 0.5, width = 0.3, height = 0.04 }]
[papers.first.machine]
margin = 14
sinks = "e"
numbers = "1)"
[papers.first.relief]
map = "dents"
left = "lit-left"
top = "lit-top"
right = "lit-right"
[[papers.first.relief.dents]]
id = "sum"
text = "Forty"
place = $PLACE
sides = ["top"]
[[papers.first.relief.dents]]
id = "day"
text = "Monday"
place = $PLACE
[[papers.first.layers.layers]]
id = "ink"
kind = "second-ink"
picture = "inside"
text = "Paid"
place = $PLACE
from = 40
clear = 80
[papers.first.folds]
across = [0.5]
[papers.first.torn]
side = "top"
"""
    }
}
