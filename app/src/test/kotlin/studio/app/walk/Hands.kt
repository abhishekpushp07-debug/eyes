package studio.app.walk

import studio.app.walk.hands.ActHand
import studio.app.walk.hands.ClaimHand
import studio.app.walk.hands.ClockHand
import studio.app.walk.hands.CompareHand
import studio.app.walk.hands.CrossHand
import studio.app.walk.hands.OptionHand
import studio.app.walk.hands.PageHand
import studio.app.walk.hands.ProofHand
import studio.app.walk.hands.SearchHand
import studio.app.walk.hands.SendHand
import studio.app.walk.hands.UnlockHand
import studio.app.walk.hands.WaitHand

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

    fun of(way: String): Hand =
        all.singleOrNull { way in it.answers } ?: throw Lost("Nobody has brought a hand for \"$way\"")

    /** The same hands with [other] in the place of whoever answered that. */
    fun with(other: Hand): Hands = Hands(all.filter { hand -> hand.answers.none { it in other.answers } } + other)

    companion object {
        val standard: Hands =
            Hands(
                listOf(
                    SendHand,
                    OptionHand,
                    ActHand,
                    PageHand,
                    ProofHand,
                    ClockHand,
                    CompareHand,
                    SearchHand,
                    UnlockHand,
                    CrossHand,
                    WaitHand,
                    ClaimHand,
                ),
            )
        private const val ONE = 1
    }
}
