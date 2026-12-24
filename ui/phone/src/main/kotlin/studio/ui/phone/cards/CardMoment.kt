package studio.ui.phone.cards

internal data class EarnedCard<Series>(
    val series: Series,
    val number: Int,
    val text: String,
)

internal enum class CardMoment {
    FLIP,
    NOTICE,
}

/** Initialise with the already revealed cards, before subscribing to new reveals. */
internal class CardMoments<Series>(
    restored: Iterable<EarnedCard<Series>>,
) {
    private val earned = restored.associateByTo(linkedMapOf()) { it.series to it.number }

    fun reveal(
        card: EarnedCard<Series>,
        conversationOpen: Boolean,
    ): CardMoment? {
        if (earned.putIfAbsent(card.series to card.number, card) != null) return null
        return if (conversationOpen) CardMoment.FLIP else CardMoment.NOTICE
    }

    fun shelf(series: Series): List<EarnedCard<Series>> =
        earned.values.filter { it.series == series }.sortedBy { it.number }
}
