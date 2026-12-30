package studio.script.compiler

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.ast.Item
import studio.script.compiler.bind.Corner
import studio.script.compiler.bind.Pointed
import studio.script.compiler.bind.PointedAt
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleSource
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Moment
import studio.script.model.ir.Phrase
import studio.script.model.ir.Stretch
import studio.script.model.ir.Target
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** A hand points at something in a copy of the little title, and the file it leaves behind is compiled. */
@Suppress("MagicNumber")
class PointedAtTest {
    @get:Rule
    val temporary = TemporaryFolder()

    private val root: Path by lazy {
        val copy = temporary.newFolder().toPath()
        check(
            Fixtures
                .repoRoot()
                .resolve("titles/_fixtures/mini")
                .toFile()
                .copyRecursively(copy.toFile(), true),
        )
        Files.writeString(copy.resolve("files.toml"), FILES)
        copy.resolve(BINDING).toFile().appendText(PAPERS)
        copy
    }
    private val source: TitleSource by lazy { assertNotNull(ManifestReader.read(root).getOrNull()) }
    private val season by lazy { bindSeason(source, source.manifest.seasons.single(), false) }
    private val hand by lazy { PointedAt(source, season, FIRST) }
    private val text by lazy { Files.readString(root.resolve(BINDING)) }
    private val gate = AssetId("return-gate")

    private val items by lazy { assertNotNull(season.episodes.first().ast).items }

    private fun option(label: String): SourceRef =
        items
            .filterIsInstance<Item.Choice>()
            .flatMap { it.options }
            .single { it.label.startsWith(label) }
            .ref

    private fun message(start: String): SourceRef =
        items.filterIsInstance<Item.Message>().single { it.text.startsWith(start) }.ref

    /** The answers the compiler reads from the file after the hand has pointed. */
    private fun bound(
        option: SourceRef,
        pointed: Pointed,
    ): List<Target> {
        val outcome = hand.answer(text, option, pointed)
        val stroke = assertNotNull(outcome.getOrNull(), outcome.problemsOrEmpty().joinToString { it.message })
        val written = assertNotNull(stroke.on(text).getOrNull())
        assertEquals(text, stroke.undo(written).getOrNull())
        Files.writeString(root.resolve(BINDING), written)
        val checked = checkSeason(source, source.manifest.seasons.single())
        assertEquals(emptyList(), checked.problems.filter { it.severity == Severity.ERROR })
        Files.writeString(root.resolve(BINDING), text)
        return checked.tree.episodes
            .first()
            .bindings.overrides.targets
            .getValue(option)
    }

    /** The new lines of the file, without the line that was there before them. */
    private fun added(
        option: SourceRef,
        pointed: Pointed,
        beside: Boolean = false,
    ): String {
        val outcome = hand.answer(text, option, pointed, beside)
        val written = assertNotNull(outcome.getOrNull(), outcome.problemsOrEmpty().joinToString { it.message }).on(text)
        val known = text.lines().toMutableList()
        return written
            .getOrNull()
            .orEmpty()
            .lines()
            .filterNot(known::remove)
            .joinToString("\n")
            .trim()
    }

    private fun refused(
        words: String,
        option: SourceRef,
        pointed: Pointed,
        code: ProblemCode = ProblemCode.BIND_INVALID,
    ) {
        val problem = assertIs<Outcome.Err>(hand.answer(text, option, pointed)).problems.first()
        assertContains(problem.message, words)
        assertEquals(code, problem.code)
    }

    private fun box(
        left: Double,
        top: Double,
        right: Double,
        bottom: Double,
        name: String = "Lower door",
    ) = Pointed.Place(gate, listOf(Corner(right, top), Corner(left, bottom)), name)

    @Test
    fun aPlaceInAPictureAWordAMomentAndALineAreBound() {
        val save = option("Save")
        assertEquals(listOf(Target.Hotspot(gate, "lower-door")), bound(save, box(0.05, 0.7, 0.3, 0.9)))
        val outline =
            Pointed.Place(
                gate,
                listOf(0.02 to 0.62, 0.3 to 0.65, 0.31 to 0.95, 0.04 to 0.9).map { (x, y) ->
                    Corner(x, y)
                },
                "Mat",
            )
        assertEquals(listOf(Target.Hotspot(gate, "mat")), bound(save, outline))
        val slip = AssetId("slip")
        assertEquals(listOf(Target.Line(slip, 3)), bound(save, Pointed.Paper(slip, 3)))
        assertEquals(listOf(Phrase(Target.Line(slip, 2), "Slot B")), bound(save, Pointed.Paper(slip, 2, " Slot B, ")))
        val comma = "Slot B, 23.58"
        assertEquals(listOf(Phrase(Target.Line(slip, 2), comma)), bound(save, Pointed.Paper(slip, 2, comma)))
        assertEquals(listOf(LogRowTarget(AssetId("doors"), 1)), bound(save, Pointed.Paper(AssetId("doors"), 1)))
        val clip = AssetId("hall")
        assertEquals(listOf(Moment(clip, 310, 4)), bound(save, Pointed.Film(clip, 310)))
        assertEquals(listOf(Stretch(clip, 310, 420, 4)), bound(save, Pointed.Film(clip, 420, 310)))
        val target = assertIs<Target.Message>(bound(save, Pointed.Line(message("Please tell me"))).single())
        assertEquals("Please tell me you still have the key.", target.fragment)
        assertEquals(
            listOf(Phrase(target, "the key")),
            bound(save, Pointed.Line(message("Please tell me"), "the key.")),
        )
        val pin = items.filterIsInstance<Item.Pin>().first()
        assertEquals(listOf(Target.Pin(pin.id)), bound(save, Pointed.Line(pin.ref)))
    }

    @Test
    fun theFileSaysItAsAPersonWould() {
        val hall = AssetId("hall")
        val question = "[[choice]]\nat = \"What\"\n[[choice.option]]\nat = \"Save\"\ntargets = [\"moment(hall, 9, 4)\"]"
        assertEquals(question, added(option("Save"), Pointed.Film(hall, 9)))
        val nobody = Pointed.Line(message("Nobody"))
        assertEquals("targets = ['message(desk, \"Nobody\")']", added(option("hatch"), nobody))
        assertEquals(
            "targets = ['text(\"hatch\")', 'message(desk, \"Nobody\")']",
            added(option("hatch"), nobody, true),
        )
        // The place stays where it was. The pen only notes that no picture was there to look at.
        assertEquals(
            "cut = \"none\"",
            added(option("Hatch 104"), Pointed.Place(gate, HATCH, "Hatch 104")).lines().drop(1).joinToString(),
        )
    }

    @Test
    fun aPlaceGetsRoomForAThumbAndLeavesItsNeighboursAlone() {
        val save = option("Save")
        // Between the hatch, which ends at 0.38, and the cart, which begins at 0.58.
        val between = added(save, box(0.405, 0.2, 0.559, 0.6))
        assertContains(
            between,
            "[[art.regions]]\nid = \"lower-door\"\nshape = \"rect\"\ncoords = [0.38, 0.17, 0.2, 0.46]",
        )
        assertContains(between, "altLabel = \"Lower door\"")
        assertContains(added(save, box(-0.2, 0.85, 0.2, 1.4)), "coords = [0.0, 0.82, 0.23, 0.18]")
        val round =
            (0 until 60).map { it * Math.PI / 30 }.map {
                Corner(
                    0.2 + 0.12 * Math.cos(it),
                    0.8 + 0.15 * Math.sin(it),
                )
            }
        val outline = added(save, Pointed.Place(gate, round, "Mat"))
        assertContains(outline, "shape = \"polygon\"")
        assertTrue(
            outline
                .substringAfter("coords = [")
                .substringBefore(']')
                .split(", ")
                .size <= 2 * 16,
            outline,
        )
        val moved = added(save, box(0.1, 0.18, 0.4, 0.5, "Hatch 104"))
        assertFalse("[[art" in moved, moved)
        assertContains(moved, "coords = [0.07, 0.15, 0.36, 0.38]")
        val taken = added(save, Pointed.Place(gate, emptyList(), "Hatch 104"))
        assertContains(taken, "targets = [\"hotspot(return-gate, hatch)\"]")
        assertFalse("coords" in taken, "The place that is there already stays as it is")
    }

    @Test
    fun theShelfHoldsWhatCanBePointedAt() {
        val shelf = assertNotNull(hand.shelf(text).getOrNull())
        assertEquals(listOf("return-slip" to 0, "return-gate" to 2), shelf.pictures.map { it.id to it.places.size })
        assertEquals(mapOf("Slip" to 3, "Doors" to 1), shelf.papers.associate { it.name to it.lines.size })
        assertEquals(listOf("hotspot(return-gate, hatch)"), hand.said(text, option("Hatch 104")))
    }

    @Test
    fun whatAThumbCannotHitOrTellApartIsRefusedWithTheReason() {
        val save = option("Save")
        val small = "On a small phone this is 36 by 43 dp. A thumb needs 48 by 48"
        refused(small, save, box(0.02, 0.8, 0.07, 0.9), ProblemCode.BIND_REGION_BOUNDS)
        val line = Pointed.Place(gate, listOf(Corner(0.0, 0.6), Corner(0.3, 0.95), Corner(0.31, 0.95)), "Rope")
        refused("A thumb needs", save, line, ProblemCode.BIND_REGION_BOUNDS)
        refused("over the place 'Cart B'", save, box(0.6, 0.4, 0.8, 0.7), ProblemCode.BIND_REGION_OVERLAP)
        refused("a name to read aloud", save, box(0.0, 0.7, 0.3, 0.9, " "))
        refused("Bind the picture 'lost' to its message first", save, Pointed.Place(AssetId("lost"), HATCH, "Door"))
        refused("files.toml has no paper 'gone'", save, Pointed.Paper(AssetId("gone"), 1))
        refused("This paper has 3 lines", save, Pointed.Paper(AssetId("slip"), 4))
        refused("do not stand in line 2", save, Pointed.Paper(AssetId("slip"), 2, "Slot" + " C"))
        refused("Unknown or malformed target", save, Pointed.Paper(AssetId("slip"), 3, "104\", blue"))
        refused("Only a message or a clue", save, Pointed.Line(save))
        refused("is no answer", message("Please"), Pointed.Film(gate, 1))
        refused("begins with frame 0", save, Pointed.Film(gate, -1))
    }

    @Test
    fun twoAnswersOfOneQuestionStayApartInTime() {
        val clip = AssetId("hall")
        val first =
            assertNotNull(
                hand
                    .answer(text, option("Save"), Pointed.Film(clip, 310))
                    .getOrNull()
                    ?.on(text)
                    ?.getOrNull(),
            )

        fun next(frame: Int) = hand.answer(first, option("Leave"), Pointed.Film(clip, frame))
        assertContains(assertNotNull(next(319).getOrNull()).new, "moment(hall, 319, 4)")
        assertContains(assertNotNull(next(316).getOrNull()).new, "moment(hall, 316, 1)")
        assertContains(assertNotNull(next(315).getOrNull()).new, "moment(hall, 315)")
        assertContains(next(314).problemsOrEmpty().single().message, "Another answer already takes this moment")
    }

    private companion object {
        const val FIRST = 1
        const val BINDING = "seasons/s1/e1.bind.toml"
        val HATCH = listOf(Corner(0.12, 0.2), Corner(0.36, 0.55))
        val FILES =
            """
            [[folder]]
            id = "desk"
            name = "Desk"
            [[file]]
            id = "slip"
            folder = "desk"
            name = "Slip"
            kind = "document"
            date = "28 Feb 2028"
            doc = "slip-text"
            visibleFrom = "always"
            [[file]]
            id = "doors"
            folder = "desk"
            name = "Doors"
            kind = "log"
            date = "28 Feb 2028"
            log = "door-log"
            visibleFrom = "always"
            """.trimIndent()
        val PAPERS =
            """

            [[doc]]
            id = "slip-text"
            template = "typed"
            pages = ["West Library\nReturned at Slot B, 23.58", "Card \"104\", blue"]
            [[log]]
            id = "door-log"
            rows = [{ time = "23:40", text = "Gate shut" }]

            """.trimIndent()
    }
}
