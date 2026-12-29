package studio.ui.hub

/** One title writer. Replace even on an equal-looking page, rollback or departure to the phone. */
internal class TitleSheets {
    class Binding(val title: TitleHistory)

    private var current: Binding? = null
    private var active: DecisionVisit? = null

    /** Capture the returned binding with each row when rendered, even if the same page is reused. */
    fun replace(next: TitleHistory?): Binding? {
        val binding = next?.let(::Binding)
        current = binding
        active?.retire()
        return binding.takeIf { current === it }
    }

    /** Transfer one fresh selector per tap. The returned visit owns its dismissal, never a later one. */
    fun open(
        binding: Binding,
        shown: TitleHistory.Row,
        selected: () -> Boolean,
        select: (Int) -> DecisionsSheet.Selection?,
        retireSource: () -> Unit,
    ): DecisionVisit? {
        val title = binding.title
        if (current !== binding || title.open(shown) == null) {
            retireSource()
            return null
        }
        lateinit var visit: DecisionVisit
        visit = DecisionVisit(title, shown, { if (selected()) active else null }, select) {
            if (active === visit) active = null
            retireSource()
        }
        // A retiring selector may synchronously replace the page or open a newer sheet.
        val old = active
        active = visit
        try {
            old?.retire()
        } catch (failure: Throwable) {
            visit.retire()
            throw failure
        }
        return visit.takeIf { active === it }
    }
}
