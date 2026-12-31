package studio.app.walk

import studio.app.walk.hands.ActHand
import studio.app.walk.hands.ClaimHand
import studio.app.walk.hands.ClockHand
import studio.app.walk.hands.CompareHand
import studio.app.walk.hands.CrossHand
import studio.app.walk.hands.OptionHand
import studio.app.walk.hands.PageHand
import studio.app.walk.hands.PlaceHand
import studio.app.walk.hands.ProofHand
import studio.app.walk.hands.SearchHand
import studio.app.walk.hands.SendHand
import studio.app.walk.hands.SilenceHand
import studio.app.walk.hands.UnlockHand
import studio.app.walk.hands.WaitHand
import studio.app.walk.hands.aside
import studio.app.walk.hands.name
import studio.app.walk.hands.targets
import studio.engine.vm.Input
import studio.script.model.ir.Nothing
import studio.script.model.ir.Target
import studio.script.model.words.P64Words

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

    /**
     * A question whose answers point at nothing in the phone is answered in the list under its bar, whatever tool it
     * names. A story that nobody has bound yet asks all its questions so, and it must still come to its end.
     */
    fun play(
        glass: Glass,
        asked: Asked,
    ) {
        glass.sayHowTimeRuns(asked)
        if (asked.input is Input.Submit && asked.targets.first() == Nothing) return SilenceHand.play(glass, asked)
        val hand = of(asked.way)
        if (!hand.showsOptions && asked.input is Input.Submit && asked.targets.first() is Target.Pick) {
            glass.aside(asked)
            OptionHand.choose(glass, asked, asked.name)
        } else {
            hand.play(glass, asked)
        }
    }

    /** Beside the first clock of a title the phone asks him how time shall run for him. He takes it as the story has it. */
    private fun Glass.sayHowTimeRuns(asked: Asked) {
        if (asked.frame.director.deadline == null) return
        pause(ASKED)
        val runs = asked.words.text(P64Words.CLOCK_STANDARD).substringBefore('{')
        shown.firstOrNull { it.tells(runs) && Can.PRESS in it.can }?.let(::press) ?: return
        pause(ASKED)
    }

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
                    PlaceHand,
                    WaitHand,
                    ClaimHand,
                ),
            )
        private const val ONE = 1
        private const val ASKED = 416L
    }
}
