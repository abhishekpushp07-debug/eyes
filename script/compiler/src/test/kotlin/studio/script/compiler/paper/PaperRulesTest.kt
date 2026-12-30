package studio.script.compiler.paper

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.AssetId
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.bind.Anchors
import studio.script.compiler.bind.BindingBlock
import studio.script.compiler.bind.BindingFile
import studio.script.compiler.bind.TargetScope
import studio.script.compiler.bind.checkComparison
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
import studio.script.model.story.PaperTable
import studio.script.model.story.TornEdge
import studio.script.model.story.TypeHabits
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** The sheets of a whole title: typed by a writer, checked over the season and read back from the pack. */
@Suppress("MagicNumber") // Synthetic sheets.
internal class PaperRulesTest {
    private val bench = PaperBench()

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
        val season = bench.check(FULL + "teeth = ${tear(1.0)}")
        assertEquals(emptyList(), season.errors())
        assertEquals(mapOf(AssetId("first") to sheet), PAPERS.of(season.episodes.first().pack))
    }

    @Test
    fun aPaperLiesOnAPageOfItsEpisode() {
        val table = "\n[papers.first]\n[papers.fourth]\nenvelope = true"
        bench.assertProblems(table, ProblemCode.BIND_PAPER_UNKNOWN, 3 to "\"fourth\"")
    }

    @Test
    fun aBrokenPartIsNamedAtItsOwnLine() {
        for ((part, word) in BROKEN) {
            bench.assertProblems("\n[papers.first]\n$part", ProblemCode.BIND_PAPER_INVALID, 3 to word)
        }
    }

    /** The small title asks "What do you do with the receipt?", and the first option is "Save the time". */
    @Test
    fun aLookDoesNotSayAnOptionOfItsQuestion() {
        fun ask(paper: String) =
            "[[choice]]\nat = \"What do you do with\"\ntool = \"compare\"\nform = \"hand\"\n$paper\n"

        fun sheet(look: String) = "\n[papers.first]\n${TAIL}places = [$PLACE]\n".replace("\"B\"", "\"$look\"")
        val saying = sheet("Loops that save  the TIME, all of them")
        for (paper in listOf("earlier = \"first\"", "later = \"first\"")) {
            val told = 2 to "tail says \"Save the time\""
            bench.assertProblems(saying + ask(paper), ProblemCode.BIND_PAPER_INVALID, told)
            bench.assertSound(sheet("Loops that save the times") + ask(paper))
        }
        bench.assertSound(saying + ask("earlier = \"third\""))
    }

    @Test
    fun theHeadsTakeTheirPlacesFromTheSheets() {
        val habits = "[papers.first.machine]\nsinks = \"e\"\nmargin = 14\n[papers.second.machine]\nmargin = 12\n"
        val line = SourceRef("e1.bind.toml", 1)
        val scope = scope(bench.title(habits))
        val apart = scope.target("apart(first, second, 2)", line) as? Target.Against
        val places = listOf("margin", "sinks").map { Target.Hotspot(AssetId("second"), it) }.toSet()
        assertEquals(SetOf(places, 2), apart?.target)
        val same = scope.target("same(first, second, 2)", line) as? Target.Against
        assertEquals(
            setOf("leading", "after-stop"),
            (same?.target as? SetOf)
                ?.items
                ?.map {
                    (it as Target.Hotspot).region
                }?.toSet(),
        )
        val few = scope.target("same(first, second, 3)", line) as? Target.Against
        assertEquals(Target.File(AssetId("second")), few?.target, "The season rule tells why")
        assertEquals(Target.Hotspot(AssetId("pad"), "day"), scope.target("paper(pad, day)", line))
        for (words in listOf("first, second", "first, third, 2", "first, 2", "First, second, 2", "2", "")) {
            assertEquals(null, scope.target("same($words)", line), words)
        }
        for (words in listOf("pad", "pad,", "Pad, day", "")) {
            assertEquals(null, scope.target("paper($words)", line), words)
        }
    }

    /** The tool `compare` was there before paper. Its check lets our questions by, and nothing it does not know. */
    @Test
    fun aQuestionAboutPaperIsAComparison() {
        val scope = scope(bench.title(""))
        for (form in PaperTable.FORMS + "smell") {
            val question = BindingBlock(JsonObject(mapOf("form" to JsonPrimitive(form))), SourceRef("e1.bind.toml", 1))
            val told = question.checkComparison(emptyMap(), scope.file, scope.anchors)?.message
            assertEquals("Expected overlay or pick".takeIf { form == "smell" }, told, form)
        }
    }

    private fun scope(source: TitleSource): TargetScope {
        val tree = SeasonAssembler.assemble(source, source.manifest.seasons.first(), false)
        val file = source.titleDir.resolve("seasons/s1/e1.bind.toml")
        return TargetScope(
            Anchors(tree, tree.episodes.first()),
            assertNotNull(BindingFile.read(file).getOrNull()),
            emptySet(),
        )
    }

    private companion object {
        const val OUTSIDE = "{ x = 0.9, y = 0.2, width = 0.3, height = 0.1 }"
        const val TAIL = "[[papers.first.features]]\nid = \"tail\"\nname = \"A\"\nlook = \"B\"\nvalue = \"C\"\n"
        val BROKEN =
            listOf(
                "size = { width = 5, height = 5 }" to "size",
                "machine = { sinks = \"th\" }" to "machine",
                "folds = { across = [0.6, 0.3] }" to "folds",
                "torn = { side = \"top\", teeth = [0.1, 0.2] }" to "torn",
                "${TAIL}places = [$OUTSIDE]" to "features",
                "${TAIL}places = [$PLACE]".replace("tail", "margin") to "features",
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
