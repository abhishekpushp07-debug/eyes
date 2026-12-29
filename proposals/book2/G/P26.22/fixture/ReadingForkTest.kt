package studio.sim

import kotlin.test.*
import studio.engine.vm.*
import studio.engine.world.*
import studio.kernel.Outcome
import studio.kernel.Rng
import studio.script.model.ir.*
import studio.script.model.ir.Target
import studio.kernel.AssetId
import studio.sim.moves.ReadingMoves
import studio.sim.moves.ReadingMoves.Visible

internal class ReadingForkTest {
    private val item = Target.File(AssetId("item"))
    private val other = Target.File(AssetId("other"))
    private val first = Step(World(Pending(0)), emptyList(), Block.NeedsChoice(0))
    private val question = InteractionDef(Presentation.TOOL, null, Resolution.RETRY, "", null,
        listOf(OptionDef("pick", targets = listOf(Details(item)))))
    private val rows = Visible(emptyList(), emptyList(), 0, listOf(item, other))

    @Test fun probeUsesCurrentForkAndDoesNotSpendAnOption() {
        var calls = 0
        val pack = EpisodePack(listOf(question)) { world, input ->
            assertSame(first.world, world)
            assertEquals(Input.Submit(0, Details(other)), input)
            calls++
            Outcome.Ok(first)
        }
        val batch = assertNotNull(ReadingMoves.inspect(pack, first, Rng(7)) { rows })
        assertEquals(1, calls)
        assertEquals(1, batch.probes)
        assertEquals(OptionKey(0, 0), batch.moves.first().key)
        val tried = first.copy(world = World(Pending(0, mapOf(0 to Attempt(setOf(0))))))
        assertTrue(assertNotNull(ReadingMoves.inspect(pack, tried, Rng(7)) { rows }).moves.isEmpty())
        assertEquals(1, calls)
    }

    @Test fun aMissCannotCloseChangeOrSpendTheQuestion() {
        for (bad in listOf(first.copy(block = Block.Ended), first.copy(block = Block.Faulted),
            first.copy(world = World(Pending(1))),
            first.copy(world = World(Pending(0, mapOf(0 to Attempt(setOf(0)))))))) {
            val pack = EpisodePack(listOf(question)) { _, _ -> Outcome.Ok(bad) }
            assertNull(ReadingMoves.inspect(pack, first, Rng(7)) { rows })
        }
    }

    @Test fun staleCursorAndAmbiguousOrWithdrawnEvidenceNeverDispatch() {
        val pack = EpisodePack(listOf(question)) { _, _ -> error("unexpected dispatch") }
        for (block in listOf(Block.Ended, Block.NeedsChoice(1))) {
            assertNull(ReadingMoves.inspect(pack, first.copy(block = block), Rng(7)) { error("unexpected read") })
        }
        for (panels in listOf(listOf(item, item, other), listOf(other))) {
            val batch = assertNotNull(ReadingMoves.inspect(pack, first, Rng(7)) { rows.copy(panels = panels) })
            assertEquals(1, batch.unavailable)
            assertTrue(batch.moves.isEmpty())
        }
    }
}
