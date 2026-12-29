package studio.engine.vm

import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.script.model.ir.decodeReadingPack
import studio.kernel.AssetId
import studio.kernel.ThreadId
import studio.script.model.ir.ClaimId
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.readingPackMinor
import studio.script.model.ir.Details
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Phrase
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import studio.script.model.ir.Nothing as NoAnswer

internal class ReadingTargetsTest {
    private val message = Target.Message(ThreadId("room"), "red door")
    private val file = Target.File(AssetId("notice"))
    private val line = Target.Line(file.id, FIRST)
    private val row = LogRowTarget(file.id, FIRST)

    @Test
    fun aPhraseIsTheExactFoldedRunOnOneItem() {
        for (source in listOf(message, line, row)) {
            val exact = Phrase(source, "red door")
            val selected = Phrase(source, "  RED\t  Door ")
            assertEquals(exact, selected)
            assertEquals(exact.hashCode(), selected.hashCode())
            assertTrue(exact.matches(selected))
            assertEquals("  RED\t  Door ", selected.words)
            for (other in listOf("the red door", "red", "door red", "red door now")) {
                assertFalse(exact.matches(exact.copy(words = other)))
            }
        }
        assertNotEquals(Phrase(line, "red"), Phrase(row, "red"))
        val longer = message.copy(fragment = "the red door")
        assertTrue(message.matches(longer))
        assertFalse(Phrase(message, "red").matches(Phrase(longer, "red")))
    }

    @Test
    fun aSetIsAnImmutableUnorderedSelection() {
        val source = linkedSetOf<Target>(message, line, row)
        val expected = SetOf(source)
        source.clear()
        val reversed = SetOf(setOf(row, line, message))
        assertEquals(expected, reversed)
        assertEquals(expected.hashCode(), reversed.hashCode())
        assertTrue(expected.matches(reversed))
        assertFalse(expected.matches(SetOf(setOf(message, line))))
        assertFalse(expected.matches(Target.Sequence(listOf(message, line, row))))
        assertEquals(SetOf(setOf(message)), SetOf(listOf(message, message)))
    }

    @Test
    fun setMembershipUsesPhraseEquality() {
        val one = Phrase(line, "RED DOOR")
        val two = Phrase(line, "red  door")
        assertEquals(SetOf(setOf(one, file)), SetOf(setOf(file, two)))
        assertEquals(setOf<Target>(one), SetOf(listOf(one, two)).items)
    }

    @Test
    fun panelsAreSeparateFromTheItemsTheyDescribe() {
        val panel = Details(message)
        assertTrue(panel.matches(Details(message)))
        assertFalse(panel.matches(message))
        assertFalse(message.matches(panel))
        assertFalse(panel.matches(Details(file)))
        assertFalse(panel.matches(Details(message.copy(fragment = "the red door"))))
    }

    @Test
    fun nothingIsAnExplicitAnswer() {
        assertTrue(NoAnswer.matches(NoAnswer))
        assertFalse(NoAnswer.matches(SetOf(emptySet())))
        assertFalse(NoAnswer.matches(Target.Text("")))
        assertFalse(message.matches(NoAnswer))
    }

    private fun question(vararg targets: Target) = InteractionDef(
        Presentation.PROOF, null, Resolution.COMMIT, "select", null,
        listOf(OptionDef("one"), OptionDef("two", targets = targets.toList())),
    )

    @Test
    fun legacyTargetsKeepTheirOriginalMinor() {
        assertEquals(0, emptyList<InteractionDef>().readingPackMinor())
        val closed = Target.Sequence(listOf(row, message, line))
        assertEquals(0, listOf(question(closed)).readingPackMinor())
        assertEquals(1, listOf(question(closed, Target.Sequence(listOf(file), true))).readingPackMinor())
        assertEquals(1, listOf(question(Target.Against(ClaimId("a"), closed))).readingPackMinor())
    }

    @Test
    fun anyNestedReadingTargetRequiresTheNewMinor() {
        val old = question(Target.Sequence(listOf(line), true))
        for (answer in listOf(Phrase(row, "red"), SetOf(listOf(file)), NoAnswer, Details(message))) {
            val nested = Target.Against(ClaimId("a"), Target.Sequence(listOf(message, answer)))
            assertEquals(2, listOf(old, question(file, nested)).readingPackMinor())
            assertEquals(2, listOf(question(answer), old).readingPackMinor())
        }
    }

    @Test
    fun futureMinorRefusesBeforeTargetDispatch() {
        for (token in listOf("2", "3", "99999999999999999999")) {
            val result = decodeReadingPack<Unit>(token, 1, { emptyList() }) { error("decoded a newer pack") }
            assertEquals(ProblemCode.PACK_FORMAT_TOO_NEW, result.problemsOrEmpty().single().code)
        }
    }

    @Test
    fun malformedDeclarationsCannotMasqueradeAsAbsent() {
        for (token in listOf("", "null", "true", "\"2\"", "02", "-1", "+1", "2.0", "2e0", " 2")) {
            val result = decodeReadingPack<Unit>(token, interactions = { emptyList() }) { error("decoded bad minor") }
            assertEquals(ProblemCode.PACK_INVARIANT, result.problemsOrEmpty().single().code)
        }
    }

    @Test
    fun onlyTheRequiredMinorRoundTrips() {
        val cases = listOf(question(line), question(Target.Sequence(listOf(file), true)),
            question(Target.Against(ClaimId("x"), Details(file))))
        for ((required, definition) in cases.withIndex()) {
            val pack = Outcome.Ok(listOf(definition))
            for (token in listOf(null, "0", "1", "2")) {
                val result = decodeReadingPack(token, interactions = { it }) { pack }
                if ((token ?: "0").toInt() == required) {
                    assertTrue(result === pack)
                } else {
                    assertEquals(ProblemCode.PACK_INVARIANT, result.problemsOrEmpty().single().code)
                }
            }
        }
    }

    @Test
    fun targetDecodeErrorsAreNotConvertedToVersionErrors() {
        val failure = decodeReadingPack<Unit>("4", interactions = { emptyList() }) { error("unexpected dispatch") }
        val result = decodeReadingPack("1", interactions = { error("no decoded value") }) { failure }
        assertTrue(result === failure)
    }

    private companion object {
        const val FIRST = 1
    }
}
