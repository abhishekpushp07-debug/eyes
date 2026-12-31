package studio.app.book3

import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.app.ActivityFrames
import studio.app.SliceAudio
import studio.app.SlicePlayer
import kotlin.test.assertTrue

/**
 * A table gets its papers from the wiring of the tools, and Files from another one. Whoever plays by words alone never
 * notices that a sheet is blank. Only [FilmApp] opens pictures in a test.
 */
@RunWith(RobolectricTestRunner::class)
@Config(
    shadows = [SliceAudio::class],
    sdk = [Config.NEWEST_SDK],
    application = FilmApp::class,
    qualifiers = "w360dp-h740dp-mdpi",
)
internal class PaperOnTheTableTest {
    @get:Rule val frames = ActivityFrames()

    @Test
    fun aNoteOnTheTableShowsItsWriting() =
        SlicePlayer(frames).use { player ->
            player.openParcel()
            player.reachDecision()
            player.openTable(NOTE)
            // The picture comes from the disk of this computer, and nobody knows in which frame.
            val ink =
                List(LOOKS) {
                    player.settle(WHILE)
                    player.ink(NOTE)
                }.max()
            assertTrue(ink > WRITTEN, "The note is blank: $ink")
        }

    private companion object {
        const val NOTE = "Note without a name"
        const val WHILE = 40
        const val LOOKS = 5
    }
}
