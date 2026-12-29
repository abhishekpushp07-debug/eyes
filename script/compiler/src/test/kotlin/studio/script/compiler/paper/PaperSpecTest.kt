package studio.script.compiler.paper

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.bind.BindingBlock
import studio.script.compiler.read.TomlSource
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
import studio.script.model.story.PaperTable
import studio.script.model.story.TornEdge
import studio.script.model.story.TypeHabits
import java.nio.file.Files
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Synthetic sheets.
internal class PaperSpecTest {
    private val files = setOf("first", "second", "third").map(::AssetId).toSet()

    @Test
    fun aGoodBlockOfEachKindGivesItsSheet() {
        val box = PaperBox(0.1, 0.2, 0.3, 0.04)
        val ink = PaperLayer("ink", PaperLayer.Kind.SECOND_INK, AssetId("inside"), "Paid", box, 40, 80)
        val dents = listOf(PaperDent("sum", "Forty", box, listOf(PaperLight.TOP)), PaperDent("day", "Monday", box))
        val stills = PaperLight.entries.associateWith { AssetId("lit-${it.name.lowercase()}") }
        val sheet =
            PaperSheet(
                size = PaperSize(148, 210),
                features =
                    listOf(
                        PaperFeature("tail", "The tail", "It closes", "loop", listOf(box, box.copy(y = 0.5))),
                    ),
                machine = TypeHabits(margin = 14, sinks = "e", numbers = "1)"),
                relief = PaperRelief(AssetId("dents"), stills, dents),
                layers = PaperLayers(listOf(ink)),
                torn = TornEdge(TornEdge.Side.TOP, tear(1.0)),
                folds = PaperFolds(listOf(0.5)),
            )
        val read = read(FULL + "teeth = ${tear(1.0)}")
        assertEquals(mapOf(AssetId("first") to sheet), read.getOrNull(), "${read.problemsOrEmpty()}")
        assertEquals(read.getOrNull(), PaperTable.read(PaperSpec.table(read.getOrNull().orEmpty())))
        assertEquals(emptyMap(), read("").getOrNull())
    }

    @Test
    fun aPaperLiesOnAFileOfItsEpisode() {
        val unknown = "\n[[paper]]\nfile = \"first\"\n[[paper]]\nfile = \"fourth\"\n[[paper]]\nenvelope = true"
        assertProblems(unknown, ProblemCode.BIND_PAPER_UNKNOWN, 4 to "\"fourth\"", 6 to "\"\"")
    }

    @Test
    fun aBrokenPartIsNamedWithItsFileAndLine() {
        for ((part, word) in BROKEN) {
            assertProblems("\n\n[[paper]]\nfile = \"first\"\n$part", ProblemCode.BIND_PAPER_INVALID, 3 to word)
        }
        val twice = "[[paper]]\nfile = \"first\"\n[[paper]]\nfile = \"first\""
        assertProblems(twice, ProblemCode.BIND_PAPER_INVALID, 3 to "twice")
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
        assertProblems(fair + torn("third", "top", half), ProblemCode.STORY_PAPER_FALSE_FIT, 9 to "third")
        for (stranger in listOf(near, aside)) {
            assertProblems(upper + torn("second", "top", stranger), ProblemCode.STORY_PAPER_FALSE_FIT, 5 to "second")
        }
    }

    @Test
    fun traitsThatDifferAreNotDescribedAlike() {
        fun sheet(
            file: String,
            look: String,
            value: String,
        ) = "[[paper]]\nfile = \"$file\"\n[[paper.feature]]\nid = \"tail\"\nname = \"A\"\nlook = \"$look\"\n" +
            "value = \"$value\"\nplaces = [$PLACE]\n"
        val closed = sheet("first", "It closes", "loop")
        assertProblems(closed + sheet("second", "it  closes", "open"), ProblemCode.BIND_PAPER_INVALID, 9 to "tail")
        assertSound(closed + sheet("second", "It closes", "loop") + sheet("third", "It stays open", "open"))
    }

    @Test
    fun aFoldedLetterGoesIntoSomeEnvelope() {
        val letter = "[[paper]]\nfile = \"first\"\n[paper.folds]\nacross = [0.5]\n"
        val small = "[[paper]]\nfile = \"second\"\nsize = [162, 114]\nenvelope = true\n"
        val large = "[[paper]]\nfile = \"third\"\nsize = [229, 162]\nenvelope = true\n"
        assertProblems(letter + small, ProblemCode.BIND_PAPER_INVALID, 1 to "210 by 149 mm")
        assertSound(letter)
        assertSound(letter + small + large)
    }

    private fun assertSound(
        toml: String,
        why: String = toml,
    ) = assertEquals(emptyList(), read(toml).problemsOrEmpty(), why)

    private fun assertProblems(
        toml: String,
        code: ProblemCode,
        vararg expected: Pair<Int, String>,
    ) {
        val problems = read(toml).problemsOrEmpty()
        assertEquals(expected.map { it.first }, problems.map { it.ref?.line }, "$toml\n$problems")
        assertEquals(setOf(code), problems.map { it.code }.toSet())
        for ((problem, line) in problems.zip(expected)) {
            assertTrue(line.second in problem.message, "${line.second}: ${problem.message}")
        }
    }

    private fun read(toml: String): Outcome<Map<AssetId, PaperSheet>> {
        val path = Files.createTempFile("paper", ".toml")
        try {
            Files.writeString(path, toml)
            val source = checkNotNull(TomlSource.read(path).getOrNull()) { toml }
            val blocks =
                (source.data["paper"] as? JsonArray).orEmpty().mapIndexed { index, block ->
                    BindingBlock(block as JsonObject, SourceRef("episode.toml", source.line("paper[$index]")))
                }
            return PaperSpec.read(blocks, files)
        } finally {
            Files.delete(path)
        }
    }

    /** Four lines each, so that the line of a problem says which piece it means. */
    private fun torn(
        file: String,
        side: String,
        teeth: List<Double>,
    ) = "[[paper]]\nfile = \"$file\"\ntorn = { side = \"$side\", teeth = $teeth }\n\n"

    private fun tear(seed: Double): List<Double> =
        List(33) { 0.03 * sin(it / (3 + seed)) + 0.02 * sin(it * (1.7 + seed)) }

    private companion object {
        const val TAIL = "[[paper.feature]]\nid = \"tail\"\nname = \"A\"\nlook = \"B\"\nvalue = \"C\"\n"
        const val PLACE = "[0.1, 0.2, 0.3, 0.04]"
        val BROKEN =
            listOf(
                "size = [5, 5]" to "size",
                "size = [5]" to "[width, height]",
                "colour = \"red\"" to "colour",
                "[paper.machine]\nsinks = \"th\"" to "paper.machine",
                "[paper.machine]\nmargins = 9" to "margins",
                "[paper.folds]\nacross = [0.6, 0.3]" to "paper.folds",
                "[paper.torn]\nside = \"top\"\nteeth = [0.1, 0.2]" to "paper.torn",
                "[paper.torn]\nside = \"under\"\nteeth = [0.1, 0.2]" to "under",
                "[paper.light]\nmap = \"dents\"" to "left",
                "${TAIL}places = [[0.9, 0.2, 0.3, 0.1]]" to "paper.feature",
                "${TAIL}places = [[0.1, 0.2, 0.3]]" to "[x, y, width, height]",
                "${TAIL}places = [$PLACE]\n${TAIL}places = [$PLACE]" to "paper.feature",
                "[[paper.layer]]\nid = \"ink\"\nkind = \"back\"\npicture = \"inside\"\ntext = \" \"\nplace = $PLACE" to
                    "paper.layer",
            )
        const val FULL =
            """
[[paper]]
file = "first"
size = [148, 210]
[[paper.feature]]
id = "tail"
name = "The tail"
look = "It closes"
value = "loop"
places = [[0.1, 0.2, 0.3, 0.04], [0.1, 0.5, 0.3, 0.04]]
[paper.machine]
margin = 14
sinks = "e"
numbers = "1)"
[paper.light]
map = "dents"
left = "lit-left"
top = "lit-top"
right = "lit-right"
[[paper.light.dent]]
id = "sum"
text = "Forty"
place = $PLACE
sides = ["top"]
[[paper.light.dent]]
id = "day"
text = "Monday"
place = $PLACE
[[paper.layer]]
id = "ink"
kind = "second-ink"
picture = "inside"
text = "Paid"
place = $PLACE
from = 40
clear = 80
[paper.folds]
across = [0.5]
[paper.torn]
side = "top"
"""
    }
}
