package studio.app.walk

import org.junit.Test
import studio.app.walk.hands.OptionHand
import studio.engine.vm.Input
import kotlin.test.assertContains
import kotlin.test.assertFailsWith

internal class PartingTest : WalkCase() {
    @Test fun `a button that sends the other option is named at its answer`() =
        stage {
            val parting =
                assertFailsWith<Parting> { it.walk(Hands.standard.with(CrossedWire)).play(it.season().first()) }
            assertContains(parting.message.orEmpty(), "answer 1 of ")
        }

    /** What a wrong wire in the app would do: the finger presses one option, and another one arrives. */
    private object CrossedWire : Hand {
        override val answers = OptionHand.answers

        override fun play(
            glass: Glass,
            asked: Asked,
        ) {
            val input = asked.input as Input.Choose
            val other = asked.question.options.first { it.index != input.option }
            val crossed =
                Asked(input.copy(option = other.index), asked.frame, asked.title, asked.pack, asked.words, asked.goTo)
            OptionHand.play(glass, crossed)
        }
    }
}
