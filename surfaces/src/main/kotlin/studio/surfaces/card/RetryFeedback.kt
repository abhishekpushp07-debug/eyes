package studio.surfaces.card

internal data class RetryFeedback(
    val strikeThrough: Boolean,
    val hintVisible: Boolean,
) {
    companion object {
        private const val LINK_AFTER = 2

        fun forOption(
            tried: Boolean,
            attempts: Int,
            hintsAvailable: Boolean,
        ): RetryFeedback = RetryFeedback(tried, hintsAvailable && attempts >= LINK_AFTER)
    }
}
