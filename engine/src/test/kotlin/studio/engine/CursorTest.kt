package studio.engine

import studio.engine.world.Cursor
import studio.engine.world.OutcomeFrame
import studio.engine.world.advance
import studio.engine.world.current
import studio.engine.world.outcome
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class CursorTest {
    private val outcome = listOf(Op.Hold(FIRST), Op.Narrate(listOf("note")))
    private val main =
        listOf(Op.Enter(OpContext.InScene), Op.Hold(ASK), Op.Ask(ZERO), Op.Hold(RESUME), Op.Lock("end", true))
    private val interaction =
        InteractionDef(
            Presentation.REPLY,
            null,
            Resolution.COMMIT,
            "Choose",
            null,
            listOf(OptionDef("yes", outcome = outcome), OptionDef("no")),
        )
    private val pack = EpisodePack(sample().second.header, main, listOf(interaction))

    @Test fun selectedOutcomeReturnsToTheFollowingInstruction() {
        val expected =
            listOf(
                Cursor(),
                Cursor(FIRST),
                Cursor(ASK),
                Cursor(RESUME, OutcomeFrame(ZERO, ZERO)),
                Cursor(RESUME, OutcomeFrame(ZERO, ZERO, FIRST)),
                Cursor(RESUME),
                Cursor(LAST),
            )
        var cursor = Cursor()
        val visited = mutableListOf<Op>()
        for (position in expected) {
            assertEquals(position, cursor)
            val op = checkNotNull(cursor.current(pack))
            visited.add(op)
            cursor = if (op is Op.Ask) cursor.outcome(pack, op.interaction, ZERO) else cursor.advance(pack)
        }
        assertEquals(main.take(RESUME) + outcome + main.drop(RESUME), visited)
        assertNull(cursor.current(pack))
    }

    @Test fun emptyOutcomesAndOptionalAnswersDoNotSkipLaterOps() {
        assertEquals(Cursor(RESUME), Cursor(ASK).outcome(pack, ZERO, FIRST))
        assertEquals(Cursor(LAST), Cursor(LAST).outcome(pack, ZERO, FIRST))
        val invalid = Cursor(ASK).outcome(pack, ZERO, LAST)
        assertNull(invalid.current(pack))
    }

    private companion object {
        const val ZERO = 0
        const val FIRST = 1
        const val ASK = 2
        const val RESUME = 3
        const val LAST = 4
    }
}
