package studio.app.walk

import org.junit.Test
import studio.sim.walk.Road

/** Every tool of the practice title, answered wrongly as often as it can be before the right answer comes. */
internal class SpokenRoadTest : WalkCase() {
    @Test fun `each wrong answer once and then the right one`() = stage { it.play(it.season(Road.WrongFirst)) }

    /** Nobody touches the glass here: everything is done by its name, as a screen reader does it. */
    @Test fun `the same by names alone`() =
        WalkStage(frames, HeldPhone("spoken", spoken = true)).use { it.play(it.season(Road.WrongFirst)) }
}
