package studio.ui.hub

import studio.engine.query.Decision

/** Title-page projection. A null slot adds no view, padding or accessibility node. */
internal class DecisionsSheet private constructor(val rows: List<Row>) {
    class Row(decision: Decision) {
        val at = decision.at
        val secondaryPrompt = decision.prompt
        val primaryChoice = decision.chosen
        val shareSlot: Nothing? get() = null
    }

    class Selection(val owner: TitleHistory.Done, val decisions: List<Decision>)

    companion object {
        /** The host returns the current title snapshot, or null everywhere outside that title page. */
        fun open(
            shown: TitleHistory.Row,
            currentTitle: () -> TitleHistory?,
            select: (Int) -> Selection?,
        ): DecisionsSheet? {
            val page = currentTitle() ?: return null
            val request = page.open(shown) ?: return null
            val selected = select(request.number) ?: return null
            if (selected.owner !== shown) return null
            val rows = buildList {
                for (decision in selected.decisions) add(Row(decision))
            }
            return if (currentTitle() === page) DecisionsSheet(rows) else null
        }
    }
}
