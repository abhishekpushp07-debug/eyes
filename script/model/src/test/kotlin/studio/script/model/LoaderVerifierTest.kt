package studio.script.model

import studio.kernel.FlagExpr
import studio.kernel.PinId
import studio.kernel.ProblemCode
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.IrVerifier
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PackHeader
import studio.script.model.ir.PinDef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

internal class LoaderVerifierTest {
    private val header =
        PackHeader(TitleId("sample"), SeasonId("s1"), FIRST, "Entry", StoryDate(YEAR, FIRST, FIRST), "Hook")
    private val enter = Op.Enter(OpContext.InScene)
    private val end = Op.Lock("End", true)
    private val pin = PinDef(PinId("P01"), "Ticket", "A ticket")
    private val grant = Op.Grant(pin.id)

    @Test
    fun loadedPackIsIndependentOfMutableInputs() {
        val input = mutableListOf<Op>(enter, grant, end)
        val pack = EpisodePack(header, input, pins = listOf(pin))
        input.clear()
        val loaded = assertNotNull(EpisodePack.decode(pack.encode()).getOrNull())
        assertEquals(listOf(enter, grant, end), loaded.ops)
        assertEquals(emptyList(), IrVerifier.verify(loaded, Cast(emptyList())))
    }

    @Test
    fun aCorruptedBranchIsRejectedAfterDecoding() {
        val cond = assertNotNull(FlagExpr.parse("A").getOrNull())
        val branch = Op.JumpUnless(cond, END_INDEX)
        val original = EpisodePack(header, listOf(enter, grant, branch, grant, end), pins = listOf(pin))
        val loaded = assertNotNull(EpisodePack.decode(original.encode()).getOrNull())
        val failure = IrVerifier.verify(loaded, Cast(emptyList())).single()
        assertEquals(ProblemCode.PACK_INVARIANT, failure.code)
        assertEquals("grant", failure.message)
    }

    private companion object {
        const val YEAR = 2028
        const val FIRST = 1
        const val END_INDEX = 4
    }
}
