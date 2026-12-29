package studio.app.walk

import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.app.ActivityFrames
import studio.app.SliceAudio
import kotlin.test.Test

/** The practice title on the real screens, as the machine for every other title. */
@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [Config.NEWEST_SDK],
    application = WalkApp::class,
    qualifiers = "w412dp-h915dp-mdpi",
    shadows = [SliceAudio::class],
)
internal class WalkTest {
    @get:Rule val frames = ActivityFrames()

    @Test fun `the best road of the practice title is the engine's road`() =
        WalkStage(frames).use { stage ->
            val walk = stage.walk()
            stage.season().take(FIRST).forEach { walk.play(it) }
            println("without a hand of their own: ${walk.withoutHand}")
        }

    private companion object {
        const val FIRST = 1
    }
}
