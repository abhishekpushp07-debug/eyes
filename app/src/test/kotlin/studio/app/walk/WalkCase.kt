package studio.app.walk

import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.app.ActivityFrames
import studio.app.SliceAudio
import java.io.File

/** A test that walks through the real screens. It names a title of its own with `@Config(application = ...)`. */
@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [Config.NEWEST_SDK],
    application = NamedWalkApp::class,
    qualifiers = "w412dp-h915dp-mdpi",
    shadows = [SliceAudio::class],
)
internal abstract class WalkCase {
    @get:Rule val frames = ActivityFrames()

    /** Pictures of this test lie in a folder of its own. */
    protected fun stage(
        held: HeldPhone = HeldPhone("in the hand"),
        play: (WalkStage) -> Unit,
    ) = WalkStage(frames, held, WalkCamera(File("build/walk/${javaClass.simpleName}/${held.name}"))).use(play)
}
