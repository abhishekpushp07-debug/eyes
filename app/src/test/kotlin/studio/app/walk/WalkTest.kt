package studio.app.walk

import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.app.ActivityFrames
import studio.app.SliceAudio
import studio.app.walk.hands.OptionHand
import studio.engine.vm.Input
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** The practice title on the real screens, as the machine for every other title. */
@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [Config.NEWEST_SDK],
    application = NamedWalkApp::class,
    qualifiers = "w412dp-h915dp-mdpi",
    shadows = [SliceAudio::class],
)
internal class WalkTest {
    @get:Rule val frames = ActivityFrames()

    @Test fun `the season of the practice title on its best road is the engine's season`() =
        WalkStage(frames).use { stage -> stage.play(stage.season()) }

    /** At every answer another one of them: a new process, a turned phone, half a window, large writing, the night, an hour asleep. */
    @Test fun `an evening that is interrupted at every answer ends where the quiet one ends`() =
        WalkStage(frames).use { stage -> stage.play(stage.season(), atStop = listOf(Interrupted(stage.player))) }

    /** Each answer is on the disc before the next is given, and the second evening finds what the first has left. */
    @Test fun `after every answer the disc gives the same evening back`() =
        WalkStage(frames).use { stage -> stage.play(stage.season(), atStop = listOf(WalkSave(stage.player))) }

    @Test fun `every stop of the practice title is a screen that a player can use`() =
        WalkStage(frames).use { stage ->
            val finding = StopFinding(stage.player)
            stage.play(stage.season(), atStop = listOf(finding))
            assertEquals(emptyList(), finding.found())
        }

    @Test fun `a button that sends the other option is named at its answer`() =
        WalkStage(frames).use { stage ->
            val parting =
                assertFailsWith<Parting> { stage.walk(Hands.standard.with(CrossedWire)).play(stage.season().first()) }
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
