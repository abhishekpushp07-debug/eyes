package studio.engine

import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.WorldHash
import studio.kernel.ProblemCode
import studio.script.model.ir.PagePart
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class ResolvePageTest {
    private val fixture = sample(referenceId)
    private val pack = fixture.second
    private val page = pack.pages.first()
    private val blanks = page.lines.flatten().filterIsInstance<PagePart.Blank>()
    private val correct = blanks.map { page.bank.indexOf(it.answer) }
    private val step = episodeOneAt { it.block == Block.NeedsPage(FIRST) }

    @Test
    fun anEightBlankPageCommitsTheActualEntriesAndOneScore() {
        assertEquals(TOTAL, blanks.size)
        val values = correct.mapIndexed { index, answer -> if (index < RIGHT) answer else other(answer) }
        val input = Input.Fill(FIRST, values)
        val done = validStep(pack, step.world, input)
        val result = assertNotNull(done.world.pages[FIRST])
        assertEquals(values, result.values.toList())
        assertEquals(RIGHT, result.correctCount)
        assertEquals(TOTAL, result.total)
        assertEquals(Emit.PageCommitted(FIRST, RIGHT, TOTAL), done.emits.first())
        assertNotEquals(step.block, done.block)
        val repeat = CheckedVm.apply(pack, done.world, input)
        assertEquals(ProblemCode.ENGINE_INPUT_INVALID, repeat.problemsOrEmpty().single().code)
    }

    @Test
    fun invalidEntriesLeaveThePageOpenAndUnchanged() {
        val before = WorldHash.of(step.world)
        val tooShort = correct.dropLast(ONE)
        for (values in listOf(tooShort, tooShort + page.bank.size, correct + FIRST)) {
            val result = CheckedVm.apply(pack, step.world, Input.Fill(FIRST, values))
            assertEquals(ProblemCode.ENGINE_INPUT_INVALID, result.problemsOrEmpty().single().code)
            assertEquals(before, WorldHash.of(step.world))
        }
    }

    @Test
    fun unknownIsAnOrdinaryBankEntry() {
        val unknown = assertNotNull(fixture.first.manifest.vocab.unknownToken)
        val value = page.bank.indexOf(unknown)
        assertTrue(value in page.bank.indices)
        val input = Input.Fill(FIRST, List(TOTAL) { value })
        val done = validStep(pack, step.world, input)
        assertEquals(blanks.count { it.answer == unknown }, done.world.pages[FIRST]?.correct)
    }

    private fun other(answer: Int) = answer.inc().mod(page.bank.size)

    private companion object {
        const val FIRST = 0
        const val ONE = 1
        const val RIGHT = 5
        const val TOTAL = 8
    }
}
