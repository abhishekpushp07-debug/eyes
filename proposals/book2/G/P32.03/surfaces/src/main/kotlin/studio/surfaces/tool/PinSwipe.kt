package studio.surfaces.tool

/** One lowered pin aim. C includes instruction, thread and kind, never just the displayed caption. */
internal class PinSwipe<C : Any>(
    private val proof: Int,
    private val message: C,
    private val grant: C,
    private val pin: String,
) {
    class Row<C>(val card: C, val renderedPin: String? = null)

    /** Mount a new inventory for every proof visit or replacement, even for identical rows. */
    inner class Inventory(private val question: Int, visible: List<Row<C>>) {
        private val rows = visible.toList()

        fun begin(row: Row<C>, current: () -> Inventory?): ((Row<C>) -> Row<C>?)? {
            if (question != proof || rows.singleOrNull { it.card == row.card } !== row) return null
            when (row.card) {
                message -> if (row.renderedPin != null) return null
                grant -> if (row.renderedPin != pin) return null
                else -> return null
            }
            if (current() !== this) return null
            var used = false
            return lift@{ end ->
                if (used) return@lift null
                used = true
                row.takeIf { end === row && current() === this }
            }
        }
    }
}
