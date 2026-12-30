package studio.app.walk

import org.junit.Test
import org.robolectric.annotation.Config
import studio.kernel.TitleId
import studio.sim.walk.Road

/** Phase 62 on the real screens: a place, a side, an hour and a room, each after every wrong answer, by the words alone. */
@Config(application = SoundWalkTest.App::class)
internal class SoundWalkTest : WalkCase() {
    @Test fun `the bench is answered by its words as the engine says`() =
        stage { it.play(it.season(Road.WrongFirst), atStop = listOf(WalkSave(it.player))) }

    /** Nobody touches the glass here: everything is done by its name, as a screen reader does it. */
    @Test fun `the same by names alone`() =
        stage(HeldPhone("by names", spoken = true)) { it.play(it.season(Road.WrongFirst)) }

    internal class App : WalkApp(TitleId("p62"))
}
