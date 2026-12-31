package studio.script.compiler

import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.PinId
import studio.kernel.SourceRef
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.compiler.bind.Anchors
import studio.script.compiler.bind.Binder
import studio.script.compiler.bind.TargetHeads
import studio.script.compiler.bind.TargetScope
import studio.script.compiler.bind.fileDeclarations
import studio.script.model.ir.ClaimId
import studio.script.model.ir.ClauseTarget
import studio.script.model.ir.CommentTarget
import studio.script.model.ir.ContactTarget
import studio.script.model.ir.Control
import studio.script.model.ir.ControlTarget
import studio.script.model.ir.DetailTarget
import studio.script.model.ir.Details
import studio.script.model.ir.InfoTarget
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Moment
import studio.script.model.ir.Nothing
import studio.script.model.ir.Phrase
import studio.script.model.ir.PostTarget
import studio.script.model.ir.RegionAt
import studio.script.model.ir.SetOf
import studio.script.model.ir.SpanTarget
import studio.script.model.ir.Stretch
import studio.script.model.ir.Target
import studio.script.model.story.Order
import studio.script.model.story.SoundBench
import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The title in which every example of the guide names something. */
internal val headsScope by lazy {
    val source = storySource("_fixtures/heads")
    val tree = bindSeason(source, source.manifest.seasons.single(), false)
    val episode = tree.episodes.single()
    assertNotNull(episode.bindings.overrides.file, "${tree.problems}")
    val typed = Files.readString(source.titleDir.resolve("seasons/s1/e1.bind.toml"))
    TargetScope(Anchors(tree, episode, source.fileDeclarations().getOrNull()), bindingFile(typed + PHASES), tree.apps)
}

private val FILMS = setOf("moment", "stretch", "thing", "camera")

/** Rows some answers point into. Whole recordings, rooms and papers stand in the titles of their phases. */
private const val PHASES = """
[[bench]]
note = "attic"
[[bench]]
note = "stair"
[[place]]
id = "storeroom"
names = [{ id = "crate" }, { id = "hatch-a" }, { id = "hatch-b" }]
[papers.note.machine]
margin = 14
sinks = "e"
worn = "t"
[papers.letter.machine]
margin = 12
[[film]]
id = "yard"
size = { frames = 300, fps = 10 }
things = [{ id = "door", path = [{ at = 3 }, { at = 9 }] }]
[[wall]]
id = "depot-wall"
cameras = [{ id = "gate" }]
"""

@Suppress("MagicNumber")
class TargetHeadsTest {
    private val scope = TargetScope(firstAnchors, bindingFile(""), firstAnchors.tree.apps)
    private val ref = SourceRef("a.toml", 1)
    private val message = """message(rhea-dmello,11.41,"[voice note")"""

    private fun read(raw: String): Target? = scope.target(raw, ref)

    private val slip = Target.Pin(PinId("P01"))
    private val receipt = AssetId("receipt")
    private val yard = AssetId("yard")
    private val said = Target.Message(ThreadId("contact"), "I found it")
    private val night = StoryInstant(StoryDate(2028, 2, 28), StoryClock(23 * 60 + 49))
    private val both = SetOf(setOf(slip, Target.Pin(PinId("P02")), Target.File(receipt)), 2)
    private val attic = AssetId("attic")
    private val letter = AssetId("letter")

    private fun on(
        picture: AssetId,
        vararg places: String,
    ): Set<Target> = places.mapTo(mutableSetOf()) { Target.Hotspot(picture, it) }

    private val expected =
        mapOf(
            "sequence" to Target.Sequence(listOf(slip, Target.File(receipt)), true),
            "against" to Target.Against(ClaimId("arrival"), slip),
            "message" to said,
            "text" to Target.Text("early"),
            "hotspot" to Target.Hotspot(AssetId("note-photo"), "folder"),
            "time" to Target.Time(StoryClock(6 * 60), StoryClock(6 * 60 + 5)),
            "pin" to slip,
            "info" to InfoTarget(ThreadId("contact"), "notice"),
            "thread" to Target.Thread(ThreadId("contact")),
            "app" to Target.App(AppId("files")),
            "file" to Target.File(receipt),
            "line" to Target.Line(receipt, 2),
            "row" to LogRowTarget(AssetId("calls"), 2),
            "phrase" to Phrase(said, "found it"),
            "set" to both,
            "nothing" to Nothing,
            "details" to Details(Target.File(receipt)),
            "detail" to DetailTarget(receipt, "made"),
            "control" to ControlTarget(Control.RecorderStop),
            "clauses" to ClauseTarget(listOf("came", "~alone", "left")),
            "contact" to ContactTarget(ContactId("anna")),
            "post" to PostTarget("beach"),
            "comment" to CommentTarget("beach-3"),
            "moment" to Moment(yard, 124, 5),
            "stretch" to Stretch(yard, 120, 155, 5),
            "thing" to RegionAt(yard, 30, "door", 90),
            "camera" to Target.Hotspot(AssetId("depot-wall"), "gate"),
            "span" to SpanTarget(night, night + 21L, "anna"),
            "heard" to Moment(attic, SoundBench.frameAt(8_200), SoundBench.frameAt(500)),
            "side" to Target.Hotspot(attic, "left"),
            "recording" to Target.File(AssetId("stair")),
            "same" to Target.Against(ClaimId("same"), Target.File(letter)),
            "apart" to Target.Against(ClaimId("apart"), SetOf(on(letter, "margin", "sinks", "worn"), 3)),
            "paper" to Target.Hotspot(AssetId("pad"), "number"),
            "spot" to Target.Hotspot(AssetId("storeroom"), "crate"),
            "length" to SetOf(on(AssetId("storeroom"), "hatch-a", "hatch-b")),
            "order" to Order(listOf(Order.Move("gate", "one"), Order.Move("yard", "two"))).target(),
        )

    @Test
    fun everyAnswerHasItsRowInTheGuide() {
        val guide = Fixtures.read("docs/bindings/targets.md")
        for (head in TargetHeads.all.values) assertContains(guide, "`${head.example}`")
        val shown = Regex("`([a-z]+)\\(").findAll(guide.substringBefore("**For a crew.**")).map { it.groupValues[1] }
        assertEquals(TargetHeads.all.keys, shown.toSet())
    }

    @Test
    fun theFormsReadAsTheyAreShown() {
        val clip = AssetId("clip")
        assertEquals(Moment(clip, 310, 4), read("moment(clip, 310, 4)"))
        assertEquals(Moment(clip, 310), read("moment(clip, 310)"))
        assertEquals(Stretch(clip, 310, 420), read("stretch(clip, 310, 420)"))
        assertEquals(RegionAt(clip, 310, "door", 420), read("thing(clip, door, 310, 420)"))
        assertEquals(RegionAt(clip, 310, "door"), read("thing(clip, door, 310)"))
        assertEquals(ControlTarget(Control.RecorderStop), read("control(recorder-stop)"))
        assertEquals(Nothing, read("nothing()"))
        val span = assertIs<SpanTarget>(read("""span("28 Feb 2028, 23.49", "29 Feb 2028, 00.10", anna)"""))
        assertEquals("anna", span.lane)
        assertEquals(21, span.to - span.from)
    }

    /** They need films, recordings, rooms and papers, so `:sim` gives them in the titles of 54, 59, 62 and 68. */
    private val inTheirPhase = setOf("heard", "side", "recording", "same", "apart", "paper", "spot", "length") + FILMS

    /** Each example whole, in the title where everything it names exists. `:sim` plays the same title and gives each answer. */
    @Test
    fun everyExampleIsReadToTheLastWord() {
        for ((word, head) in TargetHeads.all) assertEquals(expected[word], headsScope.target(head.example, ref), word)
        assertEquals(TargetHeads.all.keys, expected.keys)
        val tree = headsScope.anchors.tree
        val written =
            tree.episodes
                .single()
                .bindings.overrides.file
        val rows =
            written
                ?.blocks("choice")
                ?.single()
                ?.children("option")
                .orEmpty()
        val played = TargetHeads.all.filterKeys { it !in inTheirPhase }.values
        val given = rows.flatMap { it.strings("targets") }.filter { it.substringBefore('(') !in FILMS }
        assertEquals(played.map { it.example }, given)
    }

    @Test
    fun wordsStandInTheirMessageAndASetSaysHowMany() {
        val phrase = assertIs<Phrase>(read("""phrase($message, "Voice NOTE")"""))
        assertIs<Target.Message>(phrase.of)
        assertNull(read("""phrase($message, "never said")"""))
        assertNull(read("""phrase($message, "oice note")"""))
        assertNull(read("""phrase($message, "Voice no")"""))

        val person = firstAnchors.tree.contacts.first()
        val two = "nothing(), contact($person)"
        assertEquals(SetOf(setOf(Nothing, ContactTarget(ContactId(person.value)))), read("set($two)"))
        assertEquals(1, assertIs<SetOf>(read("set(1 of $two)")).enough)
        assertNotNull(read("details(set($two))"))
        for (raw in listOf(
            "set(3 of $two)",
            "set(0 of $two)",
            "set(nothing(), nothing())",
            "set()",
            "contact(nobody-here)",
        )) {
            assertNull(read(raw), raw)
        }
    }

    @Test
    fun commasInQuotesAndInBracketsBelongToTheirArgument() {
        val person = firstAnchors.tree.contacts.first()
        val asked = assertIs<Phrase>(read("""phrase(details(set(nothing(), contact($person))), "wait, (what")"""))
        assertEquals("wait, (what", asked.words)
        assertNull(read("phrase(nothing(), wait, what)"))
    }

    @Test
    fun anOpenChainHasTwoLinksAndNothingNestsForEver() {
        assertNull(read("sequence(nothing(), *)"))
        assertNotNull(read("sequence(nothing(), nothing(), *)"))

        fun nested(times: Int) = "details(".repeat(times) + "nothing()" + ")".repeat(times)
        assertNotNull(read(nested(16)))
        assertNull(read(nested(17)))
    }

    @Test
    fun aNearMissIsRefusedAndNeverBreaks() {
        val wrong =
            listOf(
                "moment(clip)",
                "moment(clip, 3.5)",
                "moment(clip, -1)",
                "moment(clip, 1, 2, 3)",
                "moment(clip, 99999999999)",
                "stretch(clip, 420, 310)",
                "stretch(clip, 310)",
                "thing(clip, 310)",
                "thing(clip, door, 420, 310)",
                """span("29 Feb 2028, 00.10", "28 Feb 2028, 23.49")""",
                """span("28 Feb 2028", "29 Feb 2028")""",
                """span("28 Feb 2028, 23.49", "29 Feb 2028, 00.10", "two words")""",
                "control(explode)",
                "clauses()",
                "clauses(a, ~a)",
                "nothing(x)",
                "detail(receipt)",
                "post()",
                "details(receipt)",
                "phrase(text(\"a\"), a)",
            )
        for (raw in wrong) {
            assertNull(read(raw), raw)
            assertContains(scope.advice(raw), TargetHeads.all.getValue(raw.substringBefore('(')).example)
        }
        assertContains(scope.advice("strech(yard, 3, 9)"), "stretch(yard, 12, 15.5)")
    }

    @Test
    fun aNearMissStandsAtTheLineOfItsAnswer() {
        val source = storySource("_fixtures/mini")
        val lines = Files.readAllLines(source.titleDir.resolve("seasons/s1/e1.bind.toml"))
        val rows = lines.indices.filter { lines[it].startsWith("targets = ") }
        assertTrue(rows.size > 3)
        for (row in rows) {
            val text = lines.toMutableList().also { it[row] = "targets = [\"tme(23:58,23:58)\"]" }.joinToString("\n")
            val bound = Binder.apply(storyTree(source), mapOf(1 to bindingFile(text)))
            val problem = bound.problems.single { "tme(" in it.message }
            val answer = lines.take(row).indexOfLast { it.startsWith("[[choice.") }
            assertEquals(answer.inc(), problem.ref?.line)
        }
    }
}
