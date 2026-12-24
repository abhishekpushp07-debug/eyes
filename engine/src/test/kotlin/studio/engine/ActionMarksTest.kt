package studio.engine

import studio.engine.vm.Emit
import studio.engine.vm.Execution
import studio.engine.vm.enter
import studio.engine.vm.narrate
import studio.engine.vm.playerLine
import studio.engine.world.Item
import studio.engine.world.World
import studio.script.model.ir.ActionGlyph
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

internal class ActionMarksTest {
    @Test
    fun glyphsBelongToSilentActsAndForwardCountsBelongToBoundThreadNarration() {
        val (title, pack) = sample()
        val run = Execution(pack, World.start(title, pack))
        run.enter(
            OpContext.InThread(
                title.cast.threads
                    .first()
                    .id,
            ),
        )
        run.playerLine(OptionDef("Open", glyph = ActionGlyph.OPENED))
        run.playerLine(OptionDef("Reply", say = "Hello"))
        run.narrate(Op.Narrate(listOf("Forwarded"), forwardedCount = COUNT))
        run.narrate(Op.Narrate(listOf("Forwarded")))
        val items = run.emits.filterIsInstance<Emit.ItemAdded>().map { it.item }
        val (act, marked, plain) = items
        assertEquals(ActionGlyph.OPENED, assertIs<Item.PlayerAction>(act).glyph)
        assertEquals(COUNT, assertIs<Item.Narration>(marked).forwardedCount)
        assertNull(assertIs<Item.Narration>(plain).forwardedCount)
        assertEquals(plain.seq, items.last().seq)
    }

    @Test
    fun hiddenActionsRetainNarrationWithoutAForwardCard() {
        val (title, pack) = sample()
        val run = Execution(pack, World.start(title, pack).copy(showActions = false))
        run.enter(
            OpContext.InThread(
                title.cast.threads
                    .first()
                    .id,
            ),
        )
        run.playerLine(OptionDef("Open", glyph = ActionGlyph.OPENED))
        run.narrate(Op.Narrate(listOf("Visible"), forwardedCount = COUNT))
        val row =
            assertIs<Item.Narration>(
                run.emits
                    .filterIsInstance<Emit.ItemAdded>()
                    .single()
                    .item,
            )
        assertEquals(listOf("Visible"), row.beats)
        assertNull(row.forwardedCount)
    }

    private companion object {
        const val COUNT = 2
    }
}
