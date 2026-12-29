package studio.script.compiler

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.kernel.FlagExpr
import studio.kernel.MeterId
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.kernel.StoryDate
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.ast.Option
import studio.script.compiler.bind.RecordBinding
import studio.script.compiler.bind.RecordBinding.Bound
import studio.script.compiler.bind.RecordBinding.Input
import studio.script.compiler.bind.RecordBinding.Reason
import studio.script.compiler.bind.RecordBinding.Warning
import studio.script.compiler.parse.OptionKind
import studio.script.compiler.parse.OptionResult
import studio.script.model.MeterDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution

class RecordBindingTest {
    private fun ref(n: Int) = SourceRef("private", n)
    private fun choice(n: Int, vararg flags: String, prompt: String = "Question"): Item.Choice {
        val first = Option(OptionKind.OK, emptyList(), OptionResult.RIGHT, "label", "", emptyList(), ref(n + 1))
        val other = first.copy(tokens = flags.toList(), ref = ref(n + 2))
        return Item.Choice(prompt, listOf(first, other), ref(n))
    }

    private fun input(vararg items: Item, episode: Int = 1): Input {
        val ast = EpisodeAst(episode, "", StoryDate(2025, 1, 1), "", items.toList())
        return Input(ast, items.filterIsInstance<Item.Choice>().mapIndexed { i, choice ->
            Bound(choice, i, Presentation.CARD, Resolution.COMMIT)
        })
    }

    private fun read(n: Int, expr: String) = arrayOf(
        Item.BranchOpen(checkNotNull(FlagExpr.parse(expr).getOrNull()), "", ref(n)),
        Item.BranchClose(ref(n + 1)),
    )
    private fun list(input: Input) = checkNotNull(RecordBinding.build(listOf(input)).getOrNull()).single()

    @Test fun onlyCommitChoicesWithCarriedOrPromiseFlagsAppearByDefault() {
        val first = input(choice(1, "A"), choice(4, "B", "C"), choice(7, "D"), choice(10, "E"), *read(14, "D"))
        val second = input(*read(2, "-B"), episode = 2)
        val adjusted = first.copy(choices = first.choices.map {
            if (it.index == 3) it.copy(resolve = Resolution.RETRY) else it
        })
        val listings = checkNotNull(RecordBinding.build(listOf(second, adjusted)).getOrNull())
        assertEquals(listOf(1, 2), listings.map { it.episode })
        assertEquals(listOf(0, 1), listings.first().entries.map { it.index })
        assertEquals(listOf(Reason.PROMISE, Reason.CARRIED), listings.first().entries.map { it.reason })
        assertEquals(Warning.NONE_LISTED, listings.last().warning)
    }

    @Test fun overridesRemoveAndAddWithoutRenumbering() {
        val data = input(choice(2, "PROMISE"), choice(5))
        val hidden = data.choices.first().copy(record = false)
        val explicit = data.choices.last().copy(record = true, index = 12, present = Presentation.DIALOG)
        val entry = list(data.copy(choices = listOf(hidden, explicit))).entries.single()
        assertEquals(12, entry.index)
        assertEquals(5, entry.line)
        assertEquals(Reason.OVERRIDE, entry.reason)
    }

    @Test fun explicitTrueStillRespectsSelectorEligibility() {
        val data = input(choice(1, "F"))
        for (mode in Resolution.entries) {
            for (form in Presentation.entries) {
                val bound = data.choices.single().copy(record = true, resolve = mode, present = form)
                val valid = mode == Resolution.COMMIT && form.name in setOf("CARD", "DIALOG", "REPLY")
                assertEquals(valid, list(data.copy(choices = listOf(bound))).entries.isNotEmpty())
            }
        }
    }

    @Test fun replyUsesLatestVisibleIncomingOnlyBeforeThePrompt() {
        fun incoming(n: Int) = Item.Message("", "", "incoming", false, ref(n))
        val data = input(incoming(1), incoming(2), incoming(3).copy(me = true), incoming(4).copy(text = " "),
            choice(5, "F", prompt = "  Reply "), incoming(8), choice(9, "G"))
        val listing = list(data)
        val reply = listing.entries.first()
        assertEquals(2, reply.incomingLine((1..9).toSet()))
        assertEquals(1, reply.incomingLine(setOf(1, 3, 4, 8)))
        assertNull(reply.incomingLine(setOf(3, 4, 8)))
        assertNull(listing.entries.last().incomingLine(setOf(8)))
        assertFalse(Regex("private|incoming|Question|label|Reply").containsMatchIn(listing.report))
    }

    @Test fun explicitShorthandDoesNotBorrowFromAnotherEpisode() {
        val first = input(Item.Message("", "", "context", false, ref(1)))
        val second = input(choice(4, "F"), episode = 2)
        val custom = second.copy(choices = listOf(second.choices.single().copy(shorthand = true)))
        val listing = checkNotNull(RecordBinding.build(listOf(first, custom)).getOrNull()).last()
        assertNull(listing.entries.single().incomingLine(setOf(1)))
    }

    @Test fun warningBoundariesAndReasonsRemainInTheReport() {
        for (count in listOf(0, 1, 8, 9)) {
            val data = input(*(0 until count).map { choice(1 + 3 * it, "F") }.toTypedArray())
            val listing = list(data)
            val expected = when (count) {
                0 -> Warning.NONE_LISTED
                9 -> Warning.MORE_THAN_EIGHT
                else -> null
            }
            assertEquals(expected, listing.warning)
            assertEquals(count, listing.report.lines().count { "reason=PROMISE" in it })
            assertEquals(expected != null, "warning=" in listing.report)
        }
    }

    @Test fun rejectStaleMissingDuplicateAndOutOfOrderMappings() {
        val data = input(choice(1, "A"), choice(4, "B"))
        val (a, b) = data.choices
        for (bindings in listOf(
            listOf(a.copy(source = a.source.copy()), b), listOf(a), listOf(b, a), listOf(a, b, b),
            listOf(a, b.copy(index = 0)), listOf(a.copy(index = -1), b),
        )) {
            val result = RecordBinding.build(listOf(data.copy(choices = bindings)))
            assertNull(result.getOrNull())
            assertEquals(ProblemCode.BIND_INVALID, result.problemsOrEmpty().single().code)
        }
    }

    @Test fun oneOrphanBlocksEveryListing() {
        val valid = input(choice(1, "A"))
        val invalid = input(*read(1, "UNKNOWN"), episode = 2)
        val result = RecordBinding.build(listOf(valid, invalid))
        assertNull(result.getOrNull())
        assertEquals(ProblemCode.SEMANTIC_FLAG_NEVER_SET, result.problemsOrEmpty().single().code)
    }

    @Test fun aMeterTokenThatLooksLikeAFlagCannotQualify() {
        val meter = MeterDef(MeterId("gauge"), "UP", "DOWN", 0, -1, 1)
        val result = RecordBinding.build(listOf(input(choice(1, "UP"))), listOf(meter))
        assertTrue(checkNotNull(result.getOrNull()).single().entries.isEmpty())
    }
}
