package studio.ui.hub.account

internal enum class ShareSurface { TitlePage, FinishedDecisions, InProgress, Phone, Ending, Notification }

internal class ShareSlot private constructor(percent: Int) {
    val secondaryText = "$percent% chose this too"
    val sentenceAfterDecision = "$percent percent chose this too."

    companion object {
        // The app supplies a local read for this row only. Null takes no space or accessibility focus.
        fun select(
            surface: ShareSurface,
            usageGranted: Boolean,
            titleAllowsShares: Boolean,
            ownPercentage: () -> Int?
        ): ShareSlot? {
            if (surface != ShareSurface.FinishedDecisions || !usageGranted || !titleAllowsShares) return null
            val percent = ownPercentage() ?: return null
            if (percent !in 0..100 || percent % 5 != 0) return null
            return ShareSlot(percent)
        }
    }
}
