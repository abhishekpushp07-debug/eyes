package studio.engine

import kotlinx.collections.immutable.persistentListOf
import studio.engine.vm.Block
import studio.engine.vm.CloseReason
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.world.PageResult
import studio.engine.world.Status
import studio.engine.world.World
import studio.kernel.ProblemCode
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PageDef
import studio.script.model.ir.PagePart
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class OpsBlockTest {
    private val fixture = sample()
    private val header = fixture.second.header
    private val page = PageDef(listOf(listOf(PagePart.Blank("blue"))), listOf("pink", "blue"))

    private fun pack(until: Int? = null): EpisodePack {
        val choice =
            InteractionDef(Presentation.CARD, null, Resolution.OPTIONAL, "Pick", null, listOf(OptionDef("One")), until)
        val ops = listOf(Op.Ask(FIRST), Op.Lock("Pause", false), Op.Hold(MINUTES), Op.Page(FIRST), Op.Lock("End", true))
        return EpisodePack(header, ops, listOf(choice), pages = listOf(page))
    }

    @Test
    fun onlyPageBlocksAndEndingReturnsFlags() {
        val pack = pack()
        val step = CheckedVm.run(pack, World.start(fixture.first, pack))
        assertEquals(Block.NeedsPage(FIRST), step.block)
        assertEquals(Status.RUNNING, step.world.status)
        assertEquals(
            FIRST,
            step.world.pending.optional
                .single(),
        )
        val expected =
            listOf(Emit.Opened(FIRST), Emit.Locked("Pause", false), Emit.Held(MINUTES), Emit.PageOpened(FIRST))
        assertEquals(expected, step.emits.toList())
        val input = Input.Fill(FIRST, listOf(page.bank.lastIndex))
        val done = assertNotNull(CheckedVm.apply(pack, step.world, input).getOrNull())
        assertEquals(Block.Ended, done.block)
        assertEquals(Status.ENDED, done.world.status)
        assertEquals(done.world.flags, assertNotNull(done.world.result).flags)
        assertEquals(PageResult(ONE, ONE, input.values, persistentListOf("")), done.world.pages[FIRST])
        assertTrue(Emit.Closed(FIRST, CloseReason.EXPIRED) in done.emits)
        assertIs<Emit.Ended>(done.emits.last())
    }

    @Test
    fun expiryAndBankValidation() {
        val pack = pack(ONE)
        val step = CheckedVm.run(pack, World.start(fixture.first, pack))
        assertTrue(
            step.world.pending.optional
                .isEmpty(),
        )
        for (values in listOf(emptyList(), listOf(page.bank.size))) {
            val result = CheckedVm.apply(pack, step.world, Input.Fill(FIRST, values))
            assertEquals(ProblemCode.ENGINE_INPUT_INVALID, result.problemsOrEmpty().single().code)
        }
    }

    @Test
    fun brokenReferencesAndMissingLocksFault() {
        for (ops in listOf(emptyList(), listOf(Op.Ask(FIRST)), listOf(Op.Page(FIRST)))) {
            val pack = EpisodePack(header, ops)
            val step = CheckedVm.run(pack, World.start(fixture.first, pack))
            assertEquals(ProblemCode.ENGINE_OP_INVALID, step.world.fault?.code)
        }
    }

    private companion object {
        const val FIRST = 0
        const val ONE = 1
        const val MINUTES = 4
    }
}
