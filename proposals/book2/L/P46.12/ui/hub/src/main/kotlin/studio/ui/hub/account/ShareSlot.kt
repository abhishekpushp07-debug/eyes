package studio.ui.hub.account

internal enum class ShareSurface { TitlePage, FinishedDecisions, InProgress, Phone, Ending, Notification }

internal class ShareSlot private constructor(percent: Int) {
    val secondaryText = "$percent% chose this too"
    val sentenceAfterDecision = "$percent percent chose this too."

    // Capture the existing immutable inputs of the local result. Rendering never calls the reader.
    class Snapshot<Grant : Any, Page : Any, Decision : Any>(
        private val grant: Grant,
        private val page: Page,
        private val decision: Decision,
        private val ownPercentage: Int?
    ) {
        fun select(
            surface: ShareSurface,
            titleAllowsShares: Boolean,
            currentGrant: Grant?,
            currentPage: Page,
            currentDecision: Decision
        ): ShareSlot? {
            if (surface != ShareSurface.FinishedDecisions || !titleAllowsShares) return null
            if (currentGrant !== grant || currentPage !== page || currentDecision !== decision) return null
            val percent = ownPercentage ?: return null
            if (percent !in 0..100 || percent % 5 != 0) return null
            return ShareSlot(percent)
        }
    }
}
