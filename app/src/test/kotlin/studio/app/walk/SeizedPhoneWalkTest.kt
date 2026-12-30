package studio.app.walk

import org.junit.Test
import org.robolectric.annotation.Config
import studio.kernel.TitleId

/** Phase 58 on the real screens: a picture's details, a phone in a bag, its lock, a log, a folder, and back in time. */
@Config(application = SeizedPhoneWalkTest.App::class)
internal class SeizedPhoneWalkTest : WalkCase() {
    @Test fun `a phone out of a bag is opened and read as the engine says`() =
        stage { it.play(it.season(), atStop = listOf(WalkSave(it.player))) }

    internal class App : WalkApp(TitleId("p58"))
}
