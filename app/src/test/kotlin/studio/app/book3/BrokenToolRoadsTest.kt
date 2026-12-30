@file:Suppress("MagicNumber") // The numbers are those of the story, its papers and its evenings.

package studio.app.book3

import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.app.ActivityFrames
import studio.app.Disturbance
import studio.app.InterruptionApp
import studio.app.SliceAudio
import studio.app.SlicePlayer
import studio.app.disturb
import studio.engine.session.SessionStatus
import kotlin.test.assertEquals

/** Where the work on his table is lost (decision 133). These are red until it is mended. */
@RunWith(RobolectricTestRunner::class)
@Config(
    shadows = [SliceAudio::class],
    sdk = [Config.NEWEST_SDK],
    application = InterruptionApp::class,
    qualifiers = "w360dp-h740dp-mdpi",
)
internal class BrokenToolRoadsTest {
    @get:Rule val frames = ActivityFrames()

    /** From the second evening on. He begins it when the first one is over, and in between he goes to the library. */
    @Test
    @Config(application = SecondEveningApp::class)
    fun onTheSecondEveningTheLibraryTakesNothingOffTheTable() =
        onTheSecondEvening { player, laid ->
            player.leave()
            player.openParcel()
            player.openTable(FIRST_NOTE)
            assertEquals(laid, player.strip())
        }

    @Test
    @Config(application = SecondEveningApp::class)
    fun onTheSecondEveningTheEndOfTheAppTakesNothingOffTheTable() =
        onTheSecondEvening { player, laid ->
            player.disturb(Disturbance.RECREATE) {}
            player.openTable(FIRST_NOTE)
            assertEquals(laid, player.strip())
        }

    @Test
    @Config(application = AgainApp::class)
    fun aWrongAnswerThatMayBeTriedAgainLeavesTheLettersOnTheTable() =
        frames.atTheNotes { player ->
            val laid = player.lay("Lean of the tall", "Joins between")
            val before = player.state.committedInputs
            player.say("Two hands")
            player.goOn("the same question") {
                player.state.run { interaction?.index == 0 && committedInputs > before }
            }
            player.openTable(FIRST_NOTE)
            assertEquals(laid, player.strip())
        }

    private fun onTheSecondEvening(game: (SlicePlayer, List<String>) -> Unit) =
        SlicePlayer(frames).use { player ->
            player.openParcel()
            player.goOn("the end of the first evening") { player.state.status == SessionStatus.EPISODE_ENDED }
            player.leave()
            player.toTheNotes()
            assertEquals(2, player.state.episode.episode)
            game(player, player.lay())
        }
}
