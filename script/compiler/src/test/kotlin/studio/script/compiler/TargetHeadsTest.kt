package studio.script.compiler

import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.SourceRef
import studio.script.compiler.bind.Binder
import studio.script.compiler.bind.TargetHeads
import studio.script.compiler.bind.TargetScope
import studio.script.model.ir.ContactTarget
import studio.script.model.ir.Control
import studio.script.model.ir.ControlTarget
import studio.script.model.ir.Moment
import studio.script.model.ir.Nothing
import studio.script.model.ir.Phrase
import studio.script.model.ir.RegionAt
import studio.script.model.ir.SetOf
import studio.script.model.ir.SpanTarget
import studio.script.model.ir.Stretch
import studio.script.model.ir.Target
import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber")
class TargetHeadsTest {
    private val scope = TargetScope(firstAnchors, bindingFile(""), firstAnchors.tree.apps)
    private val ref = SourceRef("a.toml", 1)
    private val message = """message(rhea-dmello,11.41,"[voice note")"""

    private fun read(raw: String): Target? = scope.target(raw, ref)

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
        for (raw in listOf("detail(receipt, made)", "clauses(came, ~alone, left)", "post(beach)", "comment(beach-3)")) {
            assertNotNull(read(raw), raw)
        }
    }

    @Test
    fun wordsStandInTheirMessageAndASetSaysHowMany() {
        val phrase = assertIs<Phrase>(read("""phrase($message, "Voice NOTE")"""))
        assertIs<Target.Message>(phrase.of)
        assertNull(read("""phrase($message, "never said")"""))
        assertNull(read("""phrase($message, "oice no")"""))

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
        assertContains(scope.advice("strech(clip, 3, 9)"), "stretch(clip, 310, 420, 4)")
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
