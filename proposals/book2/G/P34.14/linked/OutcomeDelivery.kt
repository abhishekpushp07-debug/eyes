package studio.engine.vm

import studio.engine.world.Cursor
import studio.script.model.ir.OutcomePoint

/** Retain the cursor before execute. Record only after successful live dispatch, before the next op. */
public data class OutcomeDelivery(val emittedCount: Int, val point: OutcomePoint) {
    internal companion object {
        fun completed(before: Cursor, after: Cursor, emittedCount: Int): OutcomeDelivery? {
            val frame = before.frame ?: return null
            if (after.frame != null || after.pc != before.pc) return null
            val point = OutcomePoint(frame.interaction, frame.option, frame.index, before.pc)
            return OutcomeDelivery(emittedCount, point)
        }
    }
}
