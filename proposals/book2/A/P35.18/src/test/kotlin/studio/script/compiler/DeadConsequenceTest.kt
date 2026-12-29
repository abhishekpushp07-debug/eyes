package studio.script.compiler

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test
import studio.script.compiler.check.DeadConsequence
import studio.script.compiler.check.DeadConsequence.Block
import studio.script.compiler.check.DeadConsequence.Choice
import studio.script.compiler.check.DeadConsequence.Item
import studio.script.compiler.check.DeadConsequence.Kind
import studio.script.compiler.check.DeadConsequence.Option
import studio.script.compiler.check.DeadConsequence.Pattern
import studio.script.compiler.check.DeadConsequence.Site
import studio.script.compiler.check.DeadConsequence.Warning

class DeadConsequenceTest {
    private val text = Item(Kind.TEXT, "speaker", "Alpha")
    private val note = Item(Kind.NOTE, "n")
    private val cue = Item(Kind.CUE, "sound")
    private val yes = Block(Site(1, 2), 4, "a", mapOf("A" to false), listOf(text))
    private val no = Block(Site(1, 6), 8, "a", mapOf("A" to true), listOf(text.copy(text = "alpha")))
    private val empty = Block(Site(2, 5), 6, "b", mapOf("B" to false), emptyList())
    private val set = Choice(Site(3, 2), listOf(
        Option(Site(3, 3, 1), setOf("C", "D")),
        Option(Site(3, 3, 2), setOf("D")),
    ))
    private val late = Block(Site(4, 5), 7, "b", mapOf("C" to true, "E" to false), listOf(note))

    private fun inspect(vararg blocks: Block, choices: List<Choice> = emptyList()) =
        DeadConsequence.inspect(blocks.toList(), choices) { it.trim().lowercase() }

    @Test fun foldedComplementNamesBothOpeningsAndNeverLeaksBodyText() {
        val report = inspect(no, yes)
        assertEquals(listOf(Warning(Pattern.IDENTICAL, "A", listOf(yes.open, no.open))), report.warnings)
        assertEquals("Warnings: 1\nWARNING IDENTICAL flag=A E1/L2 E1/L6\n", report.sheet)
        assertFalse(report.sheet.contains("alpha", ignoreCase = true))
    }

    @Test fun joinAllOppositePairsExactlyOnce() {
        val again = yes.copy(open = Site(1, 10), endLine = 12)
        val result = inspect(again, no, yes)
        assertEquals(listOf(listOf(yes.open, no.open), listOf(no.open, again.open)), result.warnings.map { it.sites })
    }

    @Test fun differentFlagsSignsContextsEpisodesAndCompoundGuardsDoNotPair() {
        for (other in listOf(no.copy(negated = mapOf("B" to true)), no.copy(context = "b"),
            no.copy(open = Site(2, 6)), no.copy(negated = yes.negated))) {
            assertEquals(0, inspect(yes, other).count)
        }
        val guarded = yes.copy(negated = yes.negated + ("B" to false))
        for (otherSign in listOf(false, true)) {
            assertEquals(0, inspect(guarded, no.copy(negated = no.negated + ("B" to otherSign))).count)
        }
    }

    @Test fun preserveItemOrderKindIdentityAndBoundaries() {
        for (body in listOf(listOf(text.copy(identity = "other")), listOf(text.copy(kind = Kind.NOTE)),
            listOf(text.copy(text = "al"), text.copy(text = "pha")), listOf(text, cue))) {
            assertEquals(0, inspect(yes, no.copy(body = body)).count)
        }
        assertEquals(0, inspect(yes.copy(body = listOf(text, cue)), no.copy(body = listOf(cue, text))).count)
    }

    @Test fun emptyUsesBothDelimitersAndNoteIsNonempty() {
        assertEquals(listOf(Warning(Pattern.EMPTY, null, listOf(empty.open, Site(2, 6)))),
            inspect(empty, late).warnings)
    }

    @Test fun allInvisibleReadsIncludeNegatedCompoundTermsAndLocalReads() {
        val local = Block(Site(3, 6), 8, "c", mapOf("C" to false), listOf(text.copy(text = "  ")))
        val report = inspect(late, local, choices = listOf(set))
        assertEquals(Warning(Pattern.IMPERCEPTIBLE, "C", listOf(Site(3, 3, 1), local.open, late.open)),
            report.warnings.single { it.pattern == Pattern.IMPERCEPTIBLE })
    }

    @Test fun orphansPromisesAndLocalsAreNeverClassifiedAsCarried() {
        val local = late.copy(open = Site(3, 5))
        assertEquals(0, inspect(late).count)
        assertEquals(1, inspect(choices = listOf(set)).count)
        assertEquals(listOf(Pattern.EVERY_OPTION), inspect(local, choices = listOf(set)).warnings.map { it.pattern })
    }

    @Test fun onePerceptibleReadAnywhereSuppressesFlagWarning() {
        for (visible in listOf(text, cue, text.copy(text = "!"))) {
            val local = late.copy(open = Site(3, 5), body = listOf(note, visible))
            val far = local.copy(open = Site(6, 5))
            for (other in listOf(local, far)) {
                assertEquals(listOf(Pattern.EVERY_OPTION),
                    inspect(late, other, choices = listOf(set)).warnings.map { it.pattern })
            }
        }
    }

    @Test fun bothTermsOfCompoundGuardCanBeCarried() {
        val guard = late.copy(negated = mapOf("C" to false, "D" to true))
        val rows = inspect(guard, choices = listOf(set)).warnings.filter { it.pattern == Pattern.IMPERCEPTIBLE }
        assertEquals(listOf("C", "D"), rows.map { it.flag })
    }

    @Test fun sameLineOptionsStayDistinct() {
        val row = inspect(choices = listOf(set)).warnings.single()
        assertEquals(Warning(Pattern.EVERY_OPTION, "D", listOf(set.site, Site(3, 3, 1), Site(3, 3, 2))), row)
    }

    @Test fun commonFlagsRemainDistinctInStableOrder() {
        val shared = set.copy(options = set.options.map { it.copy(flags = linkedSetOf("D", "C")) })
        val reversed = shared.copy(options = shared.options.reversed().map { it.copy(flags = sortedSetOf("C", "D")) })
        val result = inspect(choices = listOf(shared))
        assertEquals(listOf("C", "D"), result.warnings.map { it.flag })
        assertEquals(result.sheet, inspect(choices = listOf(reversed)).sheet)
    }

    @Test fun emptySingletonOrMissingMiddleOptionCannotTriggerAllOptions() {
        for (options in listOf(emptyList(), set.options.take(1),
            listOf(set.options.first(), Option(Site(3, 4, 3), emptySet()), set.options.last()))) {
            assertEquals(0, inspect(choices = listOf(set.copy(options = options))).count)
        }
    }

    @Test fun oneCountPerWarningAcrossSixSyntheticEpisodesIncludingZero() {
        val last = late.copy(open = Site(6, 5))
        val fifth = yes.copy(open = Site(5, 2))
        val result = inspect(yes, no, empty, late, fifth, last, choices = listOf(set))
        assertEquals(4, result.count)
        assertEquals(listOf(
            "Warnings: 4",
            "WARNING IDENTICAL flag=A E1/L2 E1/L6",
            "WARNING EMPTY E2/L5 E2/L6",
            "WARNING EVERY_OPTION flag=D E3/L2 E3/L3/O1 E3/L3/O2",
            "WARNING IMPERCEPTIBLE flag=C E3/L3/O1 E4/L5 E6/L5",
        ), result.sheet.trim().lines())
        assertEquals("Warnings: 0\n", inspect(yes, fifth).sheet)
    }

    @Test fun rejectDuplicatedAndForeignOptionLocationsBeforeInferringCarry() {
        val first = set.options.first()
        for (other in listOf(first, first.copy(site = Site(2, 3, 2)), first.copy(site = Site(3, 1, 2)))) {
            assertThrows(IllegalArgumentException::class.java) {
                inspect(late, choices = listOf(set.copy(options = listOf(first, other))))
            }
        }
    }

    @Test fun exactFlagNamesMatterEvenIfAnInputSetHasAWeakerComparator() {
        val byLength = compareBy<String> { it.length }
        val first = set.options.first().copy(flags = sortedSetOf(byLength, "AA"))
        val last = set.options.last().copy(flags = sortedSetOf(byLength, "BB"))
        assertEquals(0, inspect(choices = listOf(set.copy(options = listOf(first, last)))).count)
    }

    @Test fun emptyReadStillCountsInAnImperceptibleCarry() {
        val block = late.copy(body = emptyList())
        val warnings = inspect(block, choices = listOf(set)).warnings
        assertEquals(listOf(Pattern.EVERY_OPTION, Pattern.IMPERCEPTIBLE, Pattern.EMPTY), warnings.map { it.pattern })
    }

    @Test fun reportSnapshotSurvivesAttemptedMutation() {
        val report = inspect(yes, no)
        assertThrows(UnsupportedOperationException::class.java) {
            (report.warnings.single().sites as MutableList)[0] = Site(1, 99)
        }
        assertEquals(yes.open, report.warnings.single().sites.first())
    }
}
