package studio.app.walk

import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.app.ActivityFrames
import studio.app.SliceAudio
import studio.kernel.TitleId

/** Phase 58 on the real screens: a picture's details, a phone in a bag, its lock, a log, a folder, and back in time. */
@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [Config.NEWEST_SDK],
    application = SeizedPhoneWalkTest.App::class,
    qualifiers = "w412dp-h915dp-mdpi",
    shadows = [SliceAudio::class],
)
internal class SeizedPhoneWalkTest {
    @get:Rule val frames = ActivityFrames()

    @Test fun `a phone out of a bag is opened and read as the engine says`() =
        WalkStage(frames).use { stage -> stage.play(stage.season(), atStop = listOf(WalkSave(stage.player))) }

    internal class App : WalkApp(TitleId("p58"))
}
