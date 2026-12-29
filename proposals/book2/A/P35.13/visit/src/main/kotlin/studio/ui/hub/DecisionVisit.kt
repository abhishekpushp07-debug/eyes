package studio.ui.hub

/** One finished-row tap and one selector lifetime, on the title writer. A null read withdraws the sheet. */
internal class DecisionVisit(
    private val title: TitleHistory,
    private val shown: TitleHistory.Row,
    private val current: () -> DecisionVisit?,
    private val select: (Int) -> DecisionsSheet.Selection?,
    private val retireSource: () -> Unit,
) {
    private var sheet: DecisionsSheet? = null
    private var busy = false
    private var retired = false

    fun retire() {
        if (retired) return
        retired = true
        sheet = null
        retireSource()
    }

    private fun currentTitle(): TitleHistory? {
        if (retired) return null
        return if (current() === this && !retired) title else null
    }

    /** Recheck even cached rows before rendering. Never expose the previous frame during a callback. */
    fun rows(): List<DecisionsSheet.Row>? {
        if (retired || busy) return null
        busy = true
        var visible: DecisionsSheet? = null
        try {
            val cached = sheet
            visible = when {
                cached == null -> DecisionsSheet.open(shown, ::currentTitle, select)
                currentTitle() != null -> cached
                else -> null
            }
            sheet = visible
            return visible?.rows
        } finally {
            busy = false
            if (visible == null) retire()
        }
    }
}
