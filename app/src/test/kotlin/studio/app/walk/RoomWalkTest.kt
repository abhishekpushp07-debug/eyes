package studio.app.walk

import org.junit.Test
import org.robolectric.annotation.Config
import studio.kernel.TitleId
import studio.sim.walk.Road

/** Phase 68 on the real screens: a thing, a stand and a length, each after every wrong answer, by the list of the room. */
@Config(application = RoomWalkTest.App::class)
internal class RoomWalkTest : WalkCase() {
    @Test fun `the room is answered by its list as the engine says`() =
        stage { it.play(it.season(Road.WrongFirst), atStop = listOf(WalkSave(it.player))) }

    /** Nobody touches the glass here: everything is done by its name, as a screen reader does it. */
    @Test fun `the same by names alone`() =
        stage(HeldPhone("by names", spoken = true)) { it.play(it.season(Road.WrongFirst)) }

    internal class App : WalkApp(TitleId("p68"))
}
