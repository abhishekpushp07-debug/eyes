package studio.app.walk

import studio.app.walk.hands.OptionHand
import studio.app.walk.hands.PageHand
import studio.app.walk.hands.SendHand

/** Every hand there is, one line for each. A crew that brings a tool brings its hand and adds its line. */
internal class Hands(
    private val all: List<Hand>,
) {
    init {
        val twice =
            all
                .flatMap { it.answers }
                .groupBy { it }
                .filterValues { it.size > ONE }
                .keys
        require(twice.isEmpty()) { "Two hands for $twice" }
    }

    val known: Set<String> = all.flatMap { it.answers }.toSet()

    /** A tool without a hand is answered from the list of options, which every tool has, and the walk says so. */
    fun of(way: String): Hand = all.singleOrNull { way in it.answers } ?: OptionHand

    companion object {
        val standard: Hands = Hands(listOf(SendHand, OptionHand, PageHand))
        private const val ONE = 1
    }
}
