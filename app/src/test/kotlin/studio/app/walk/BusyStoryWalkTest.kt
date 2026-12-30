package studio.app.walk

import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.kernel.TitleId
import studio.script.model.ir.Presentation
import studio.sim.walk.Road
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The story is in the middle of something each time he touches a tool: somebody writes, a line is told, he was called away.
 * What he gives is taken as soon as it listens again, and he never has to give it twice (decision 144).
 */
internal class BusyStoryWalkTest : WalkCase() {
    @Config(application = MiniApp::class)
    @Test
    fun `the clock, two pictures, the search and the board of claims`() =
        busy(Road.WrongFirst, "clock", "compare", "search", "cross")

    @Config(application = SeizedPhoneWalkTest.App::class)
    @Test
    fun `the lock of a phone`() = busy(Road.Best, "search", "unlock")

    @Config(application = SoundWalkTest.App::class)
    @Test
    fun `the bench`() = busy(Road.WrongFirst, "bench")

    @Config(application = RoomWalkTest.App::class)
    @Test
    fun `the room`() = busy(Road.WrongFirst, "place")

    private fun busy(
        road: Road,
        vararg tools: String,
    ) = stage(camera = WalkCamera(File("$PICTURES/busy/${tools.joinToString("-")}"))) { stage ->
        val met = mutableSetOf<String>()
        val hands = Hands.standard.through { BusyGlass(it, stage) }
        val meets =
            AtStop { _, _ ->
                stage.player.state.interaction
                    ?.takeIf { it.present == Presentation.TOOL }
                    ?.let { met += it.way }
            }
        stage.play(stage.season(road), hands, listOf(meets))
        assertEquals(tools.toSet(), met, "Whatever is not here was not tried")
    }

    internal class MiniApp : WalkApp(TitleId("mini"))
}

/**
 * The story stands still in the middle of something while his finger is on the glass at a question of a tool, and goes on when
 * it is off again. A card has no page that could keep an answer: it steps aside until the story listens. The list of the
 * papers steps aside too, and [Glass.go] loses him nothing there: he taps the paper once more.
 */
private class BusyGlass(
    private val glass: Glass,
    private val stage: WalkStage,
) : Glass by glass {
    override fun press(it: Seen) = meanwhile { glass.press(it) }

    override fun hold(it: Seen) = meanwhile { glass.hold(it) }

    override fun act(
        it: Seen,
        name: String,
    ) = meanwhile { glass.act(it, name) }

    override fun drag(
        from: Seen,
        to: Seen,
    ) = meanwhile { glass.drag(from, to) }

    private fun meanwhile(touch: () -> Unit) {
        val session = stage.player.session
        val question = session.state.value.interaction
        if (question?.present != Presentation.TOOL) return touch()
        session.intent(Intent.Pause)
        touch()
        session.intent(Intent.Resume)
        glass.pause(FRAME)
    }
}
